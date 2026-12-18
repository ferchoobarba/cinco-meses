package com.cincomeses.proxima;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Las notas que se mandan: texto, una foto o las dos. Se guardan en el teléfono (las enviadas y las recibidas)
 * y la última recibida y vigente se muestra en el widget en lugar de las fotos.
 */
final class Notas {
    static final String HORA = "hora", DIA = "dia", VISTA = "vista";
    private static final int MAXIMO = 60;
    private static final Object CANDADO = new Object();

    static final class Nota {
        String id, nombre, texto, dura, foto;
        long ts;
        boolean mia, vista;

        JSONObject json() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("nombre", nombre); o.put("texto", texto); o.put("dura", dura);
                o.put("foto", foto); o.put("ts", ts); o.put("mia", mia); o.put("vista", vista);
            } catch (Exception ignorada) { }
            return o;
        }

        static Nota de(JSONObject o) {
            Nota n = new Nota();
            n.id = o.optString("id"); n.nombre = o.optString("nombre"); n.texto = o.optString("texto");
            n.dura = o.optString("dura", DIA); n.foto = o.isNull("foto") ? null : o.optString("foto", null);
            n.ts = o.optLong("ts"); n.mia = o.optBoolean("mia"); n.vista = o.optBoolean("vista");
            return n;
        }

        File archivo(Context ctx) { return foto == null ? null : new File(carpeta(ctx), foto); }

        /** Si se sigue mostrando en el widget de quien la recibió. */
        boolean vigente(long ahora) {
            if (mia) return false;
            if (VISTA.equals(dura)) return !vista && ahora - ts < 7 * Cuenta.DIA;
            return ahora - ts < (HORA.equals(dura) ? 3_600_000L : Cuenta.DIA);
        }

        String deQuien() { return nombre == null || nombre.isEmpty() ? "tu amor" : nombre; }
    }

    private Notas() {}

    static File carpeta(Context ctx) {
        File f = new File(ctx.getFilesDir(), "notas");
        if (!f.exists()) f.mkdirs();
        return f;
    }

    private static File indice(Context ctx) { return new File(ctx.getFilesDir(), "notas.json"); }

    /** Todas, de la más nueva a la más vieja. */
    static List<Nota> todas(Context ctx) {
        synchronized (CANDADO) {
            List<Nota> lista = new ArrayList<>();
            try {
                File f = indice(ctx);
                if (!f.exists()) return lista;
                JSONArray a = new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                for (int i = 0; i < a.length(); i++) lista.add(Nota.de(a.getJSONObject(i)));
            } catch (Exception ignorada) { }
            Collections.sort(lista, (x, y) -> Long.compare(y.ts, x.ts));
            return lista;
        }
    }

    private static void guardar(Context ctx, List<Nota> lista) {
        synchronized (CANDADO) {
            Collections.sort(lista, (x, y) -> Long.compare(y.ts, x.ts));
            while (lista.size() > MAXIMO) {
                Nota vieja = lista.remove(lista.size() - 1);
                File a = vieja.archivo(ctx);
                if (a != null) a.delete();
            }
            JSONArray a = new JSONArray();
            for (Nota n : lista) a.put(n.json());
            try (OutputStream out = new FileOutputStream(indice(ctx))) { out.write(a.toString().getBytes(StandardCharsets.UTF_8)); }
            catch (Exception ignorada) { }
        }
    }

    /** La nota que hoy le toca al widget, o null. */
    static Nota vigente(Context ctx) {
        long ahora = System.currentTimeMillis();
        for (Nota n : todas(ctx)) if (n.vigente(ahora)) return n;
        return null;
    }

    // ── Enviar ──

    /** Manda una nota (en un hilo de fondo). La foto, si hay, también queda entre «Nuestras fotos». */
    static Nota enviar(Context ctx, String texto, Bitmap foto, String dura) throws Exception {
        Nota n = new Nota();
        n.id = UUID.randomUUID().toString();
        n.nombre = Enlace.miNombre(ctx);
        n.texto = texto;
        n.dura = dura;
        n.ts = System.currentTimeMillis();
        n.mia = true;
        byte[] jpeg = null;
        if (foto != null) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            foto.compress(Bitmap.CompressFormat.JPEG, 82, b);
            jpeg = b.toByteArray();
        }
        JSONObject m = new JSONObject();
        m.put("t", "nota"); m.put("id", n.id); m.put("texto", texto); m.put("dura", dura); m.put("ts", n.ts);
        Enlace.publicar(ctx, m, jpeg);
        if (jpeg != null) {
            n.foto = n.id + ".jpg";
            Files.write(n.archivo(ctx).toPath(), jpeg);
            Fotos.guardar(ctx, foto, 0);
        }
        List<Nota> lista = todas(ctx);
        lista.add(n);
        guardar(ctx, lista);
        return n;
    }

    /** Avisa a la otra persona que ya vimos sus notas. */
    static void marcarVistas(Context ctx) {
        List<Nota> lista = todas(ctx);
        JSONArray ids = new JSONArray();
        for (Nota n : lista) if (!n.mia && !n.vista) { n.vista = true; ids.put(n.id); }
        if (ids.length() == 0) return;
        guardar(ctx, lista);
        new Thread(() -> {
            try { JSONObject m = new JSONObject(); m.put("t", "visto"); m.put("ids", ids); m.put("ts", System.currentTimeMillis()); Enlace.publicar(ctx, m, null); }
            catch (Exception ignorada) { }
        }).start();
        ProximaWidget.actualizar(ctx);
    }

    static void saludar(Context ctx) {
        new Thread(() -> {
            try { JSONObject m = new JSONObject(); m.put("t", "hola"); m.put("ts", System.currentTimeMillis()); Enlace.publicar(ctx, m, null); }
            catch (Exception ignorada) { }
        }).start();
    }

    // ── Recibir ──

    /** Revisa el buzón. Devuelve cuántas notas nuevas llegaron. Solo una revisión a la vez. */
    static int sincronizar(Context ctx) {
        if (!Enlace.conectado(ctx)) return 0;
        synchronized (Notas.class) {
            List<Enlace.Recibido> llegados;
            try { llegados = Enlace.traer(ctx); } catch (Exception e) { return 0; }
            if (llegados.isEmpty()) return 0;
            String yo = Enlace.yo(ctx);
            List<Nota> lista = todas(ctx);
            List<Nota> nuevas = new ArrayList<>();
            boolean cambio = false;
            for (Enlace.Recibido r : llegados) {
                JSONObject d = r.datos;
                if (yo.equals(d.optString("de"))) continue;
                String nombre = d.optString("nombre");
                boolean primeraVez = Enlace.suNombre(ctx).isEmpty();
                if (!nombre.isEmpty() && !nombre.equals(Enlace.suNombre(ctx))) Enlace.prefs(ctx).edit().putString("pareja", nombre).apply();
                switch (d.optString("t")) {
                    case "nota": {
                        String id = d.optString("id");
                        boolean ya = false;
                        for (Nota n : lista) if (n.id.equals(id)) { ya = true; break; }
                        if (ya) break;
                        Nota n = new Nota();
                        n.id = id; n.nombre = nombre; n.texto = d.optString("texto"); n.dura = d.optString("dura", DIA);
                        n.ts = Math.min(System.currentTimeMillis(), d.optLong("ts", System.currentTimeMillis()));
                        if (r.adjunto != null) {
                            byte[] jpeg = Enlace.bajarFoto(ctx, r.adjunto);
                            if (jpeg != null) {
                                try {
                                    n.foto = id + ".jpg";
                                    Files.write(n.archivo(ctx).toPath(), jpeg);
                                    Bitmap b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                                    if (b != null) Fotos.guardar(ctx, b, 1);
                                } catch (Exception e) { n.foto = null; }
                            } else if (n.texto.isEmpty()) n.texto = "Te mandé una foto, pero ya expiró en el camino ♥";
                        }
                        lista.add(n);
                        nuevas.add(n);
                        cambio = true;
                        break;
                    }
                    case "visto": {
                        JSONArray ids = d.optJSONArray("ids");
                        if (ids == null) break;
                        for (int i = 0; i < ids.length(); i++)
                            for (Nota n : lista) if (n.mia && n.id.equals(ids.optString(i)) && !n.vista) { n.vista = true; cambio = true; }
                        break;
                    }
                    case "hola":
                        if (primeraVez) avisar(ctx, "hola", (nombre.isEmpty() ? "Tu amor" : nombre) + " se conectó ♥", "Ya pueden mandarse notas", null);
                        break;
                    default:
                }
            }
            if (cambio) guardar(ctx, lista);
            for (Nota n : nuevas) {
                Bitmap foto = null;
                if (n.foto != null) foto = BitmapFactory.decodeFile(n.archivo(ctx).getPath());
                avisar(ctx, n.id, "💌 " + n.deQuien() + " te dejó una nota", n.texto.isEmpty() ? "Te mandó una foto" : n.texto, foto);
            }
            if (cambio) ProximaWidget.actualizar(ctx);
            return nuevas.size();
        }
    }

    // ── Avisos ──

    static void crearCanal(Context ctx) {
        NotificationChannel c = new NotificationChannel("notas", "Notas de tu amor", NotificationManager.IMPORTANCE_HIGH);
        c.setDescription("Cuando te llega una nota o una foto");
        c.enableLights(true);
        c.setLightColor(Corazon.ROJO);
        ctx.getSystemService(NotificationManager.class).createNotificationChannel(c);
    }

    private static void avisar(Context ctx, String id, String titulo, String texto, Bitmap foto) {
        try {
            crearCanal(ctx);
            Intent abrir = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("notas", true);
            Notification.Builder b = new Notification.Builder(ctx, "notas")
                    .setSmallIcon(R.drawable.ic_nota)
                    .setColor(Corazon.ROJO)
                    .setContentTitle(titulo)
                    .setContentText(texto)
                    .setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(ctx, id.hashCode(), abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            if (foto != null) b.setLargeIcon(foto).setStyle(new Notification.BigPictureStyle().bigPicture(foto).setSummaryText(texto));
            else b.setStyle(new Notification.BigTextStyle().bigText(texto));
            ctx.getSystemService(NotificationManager.class).notify(id.hashCode(), b.build());
        } catch (SecurityException sinPermiso) { /* el aviso es opcional; la nota ya está guardada */ }
    }
}
