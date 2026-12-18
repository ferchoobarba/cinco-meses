package com.cincomeses.proxima;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * La conexión entre los dos teléfonos.
 *
 * Los dos comparten un código de pareja (p. ej. K7Q2-M9XP-4TRA). De él salen, en cada teléfono y sin
 * enviarse nunca, un buzón (un «tema» de ntfy.sh, un servicio libre de notificaciones) y una clave AES-256.
 * Todo lo que pasa por el buzón va cifrado con esa clave: el servidor solo ve letras sin sentido.
 * ntfy.sh guarda los mensajes 12 horas y las fotos 3 horas; la app los copia al llegar.
 */
final class Enlace {
    static final String SERVIDOR = "https://ntfy.sh";
    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom AZAR = new SecureRandom();
    private static SecretKey clave;
    private static String claveDe;

    private Enlace() {}

    static SharedPreferences prefs(Context ctx) { return ctx.getSharedPreferences("enlace", Context.MODE_PRIVATE); }

    static boolean conectado(Context ctx) { return codigo(ctx) != null; }
    static String codigo(Context ctx) { return prefs(ctx).getString("codigo", null); }
    static String miNombre(Context ctx) { return prefs(ctx).getString("nombre", ""); }
    static String suNombre(Context ctx) { return prefs(ctx).getString("pareja", ""); }

    /** Un id al azar de este teléfono, para reconocer los mensajes propios cuando vuelven del buzón. */
    static String yo(Context ctx) {
        String id = prefs(ctx).getString("yo", null);
        if (id == null) { id = UUID.randomUUID().toString(); prefs(ctx).edit().putString("yo", id).apply(); }
        return id;
    }

    static String nuevoCodigo() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) s.append('-');
            s.append(LETRAS.charAt(AZAR.nextInt(LETRAS.length())));
        }
        return s.toString();
    }

    /** Deja solo letras y números, en mayúsculas, y vuelve a poner los guiones. Null si no tiene 12. */
    static String limpiar(String codigo) {
        String c = codigo.toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (c.length() != 12) return null;
        return c.substring(0, 4) + "-" + c.substring(4, 8) + "-" + c.substring(8);
    }

    static void conectar(Context ctx, String codigo, String nombre) {
        prefs(ctx).edit().putString("codigo", codigo).putString("nombre", nombre.trim()).remove("ultimoTs").remove("vistos").apply();
        clave = null;
    }

    static void desconectar(Context ctx) {
        prefs(ctx).edit().remove("codigo").remove("pareja").remove("ultimoTs").remove("vistos").apply();
        clave = null;
    }

    static String tema(String codigo) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(("un-dia-menos/tema/" + codigo).getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder("udm_");
            for (int i = 0; i < 14; i++) s.append(String.format("%02x", h[i]));
            return s.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static synchronized SecretKey clave(String codigo) throws Exception {
        if (clave != null && codigo.equals(claveDe)) return clave;
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] k = f.generateSecret(new PBEKeySpec(codigo.toCharArray(), "un-dia-menos/clave/v1".getBytes(StandardCharsets.UTF_8), 20000, 256)).getEncoded();
        clave = new SecretKeySpec(k, "AES");
        claveDe = codigo;
        return clave;
    }

    static byte[] cifrar(String codigo, byte[] datos) throws Exception {
        byte[] iv = new byte[12];
        AZAR.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, clave(codigo), new GCMParameterSpec(128, iv));
        byte[] cifrado = c.doFinal(datos);
        byte[] todo = new byte[12 + cifrado.length];
        System.arraycopy(iv, 0, todo, 0, 12);
        System.arraycopy(cifrado, 0, todo, 12, cifrado.length);
        return todo;
    }

    static byte[] descifrar(String codigo, byte[] todo) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, clave(codigo), new GCMParameterSpec(128, todo, 0, 12));
        return c.doFinal(todo, 12, todo.length - 12);
    }

    private static String sellar(String codigo, JSONObject o) throws Exception {
        return Base64.encodeToString(cifrar(codigo, o.toString().getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    }

    // ── Enviar ──

    /** Publica un mensaje cifrado; si trae foto (ya en JPEG), va cifrada como adjunto del mismo mensaje. */
    static void publicar(Context ctx, JSONObject mensaje, byte[] fotoJpeg) throws Exception {
        String codigo = codigo(ctx);
        if (codigo == null) throw new IOException("Sin conectar");
        mensaje.put("de", yo(ctx));
        mensaje.put("nombre", miNombre(ctx));
        String sobre = sellar(codigo, mensaje);
        HttpURLConnection h = (HttpURLConnection) new URL(SERVIDOR + "/" + tema(codigo)).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setDoOutput(true);
        h.setRequestProperty("Cache", "yes");
        byte[] cuerpo;
        if (fotoJpeg != null) {
            h.setRequestMethod("PUT");
            h.setRequestProperty("Filename", "nota.bin");
            h.setRequestProperty("Message", sobre);
            cuerpo = cifrar(codigo, fotoJpeg);
        } else {
            h.setRequestMethod("POST");
            cuerpo = sobre.getBytes(StandardCharsets.US_ASCII);
        }
        h.setFixedLengthStreamingMode(cuerpo.length);
        try (OutputStream out = h.getOutputStream()) { out.write(cuerpo); }
        int estado = h.getResponseCode();
        h.disconnect();
        if (estado == 429) throw new IOException("Demasiados envíos seguidos; espera un momento");
        if (estado == 413) throw new IOException("La foto es muy grande");
        if (estado / 100 != 2) throw new IOException("El buzón respondió " + estado);
    }

    // ── Recibir ──

    /** Un mensaje del buzón ya descifrado. `adjunto` es la dirección de la foto cifrada, si trae. */
    static final class Recibido {
        final String idBuzon; final JSONObject datos; final String adjunto;
        Recibido(String idBuzon, JSONObject datos, String adjunto) { this.idBuzon = idBuzon; this.datos = datos; this.adjunto = adjunto; }
    }

    /**
     * Trae los mensajes nuevos del buzón (los de las últimas 12 horas la primera vez). Ignora los que no descifran.
     * ntfy guarda en tandas y el orden dentro de un mismo segundo no es fijo, así que se pide desde un minuto
     * antes del último visto y se descartan los que ya se procesaron, por su id.
     */
    static List<Recibido> traer(Context ctx) throws Exception {
        String codigo = codigo(ctx);
        List<Recibido> lista = new ArrayList<>();
        if (codigo == null) return lista;
        SharedPreferences pr = prefs(ctx);
        long ultimo = pr.getLong("ultimoTs", 0);
        String desde = ultimo == 0 ? "12h" : String.valueOf(ultimo - 60);
        java.util.LinkedHashSet<String> vistos = new java.util.LinkedHashSet<>(java.util.Arrays.asList(pr.getString("vistos", "").split(",")));
        HttpURLConnection h = (HttpURLConnection) new URL(SERVIDOR + "/" + tema(codigo) + "/json?poll=1&since=" + desde).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        if (h.getResponseCode() / 100 != 2) { h.disconnect(); throw new IOException("El buzón respondió " + h.getResponseCode()); }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = r.readLine()) != null) {
                if (linea.isEmpty()) continue;
                JSONObject m = new JSONObject(linea);
                if (!"message".equals(m.optString("event"))) continue;
                String id = m.optString("id");
                ultimo = Math.max(ultimo, m.optLong("time"));
                if (!vistos.add(id)) continue;
                try {
                    byte[] claro = descifrar(codigo, Base64.decode(m.optString("message"), Base64.DEFAULT));
                    JSONObject datos = new JSONObject(new String(claro, StandardCharsets.UTF_8));
                    JSONObject adj = m.optJSONObject("attachment");
                    lista.add(new Recibido(id, datos, adj != null ? adj.optString("url", null) : null));
                } catch (Exception ajeno) { /* no es nuestro o está dañado */ }
            }
        } finally { h.disconnect(); }
        List<String> recientes = new ArrayList<>(vistos);
        if (recientes.size() > 300) recientes = recientes.subList(recientes.size() - 300, recientes.size());
        pr.edit().putLong("ultimoTs", ultimo).putString("vistos", android.text.TextUtils.join(",", recientes)).apply();
        Collections.sort(lista, (a, b) -> Long.compare(a.datos.optLong("ts"), b.datos.optLong("ts")));
        return lista;
    }

    /** Descarga y descifra la foto de un mensaje. Null si ya expiró en el buzón (3 horas). */
    static byte[] bajarFoto(Context ctx, String url) {
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(60000);
            if (h.getResponseCode() / 100 != 2) { h.disconnect(); return null; }
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            } finally { h.disconnect(); }
            return descifrar(codigo(ctx), b.toByteArray());
        } catch (Exception e) { return null; }
    }
}
