package com.cincomeses.proxima;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Las fotos: las 9 de "Cinco meses", que vienen con la app, y las que ustedes agreguen desde la galería. */
final class Fotos {
    static final class Foto {
        final int recurso;   // 0 si es una foto agregada
        final File archivo;  // null si viene con la app
        final String nota, frase;
        Foto(int recurso, File archivo, String nota, String frase) { this.recurso = recurso; this.archivo = archivo; this.nota = nota; this.frase = frase; }
        boolean agregada() { return archivo != null; }
        String clave() { return agregada() ? archivo.getName() : "r" + recurso; }
    }

    private static final int[] RECURSOS = { R.drawable.foto_1, R.drawable.foto_2, R.drawable.foto_3, R.drawable.foto_4, R.drawable.foto_5,
            R.drawable.foto_6, R.drawable.foto_7, R.drawable.foto_8, R.drawable.foto_9 };
    private static final String[] NOTAS = { "donde empezó todo", "nuestro frío", "contigo a donde sea", "mi independencia",
            "perdernos juntos", "mi llanera", "mi Quijote y su Sancho", "mi Pastusita", "cinco meses" };
    private static final String[] FRASES = {
            "Crucé medio continente para estudiar… y la mejor lección fuiste tú.",
            "Tunja era puro frío, hasta que me tocó tu ladito, Chinina.",
            "No importa a dónde vayamos: mi lugar favorito siempre es a tu lado.",
            "En el Puente de Boyacá se ganó una independencia… y ahí mismo yo perdí la mía: desde entonces soy tuyo.",
            "Contigo, Pequeña Fiho, hasta perdernos en el camino es parte del plan.",
            "Frente al Lago de Tota entendí que mi paisaje favorito siempre vas a ser tú, mi llanera.",
            "A veces se me sale lo camba, a veces lo tunjano… pero siempre se me sale un te amo.",
            "Iza tiene los postres más dulces de Boyacá… pero nada tan dulce como mi Pastusita.",
            "Cinco meses después, sigo eligiéndote cada mañana como el primer día. Te amo, te amito, te amo muchito." };
    private static final String[] FRASES_NUEVAS = {
            "Un día menos para volver a estar a tu ladito.",
            "Cada foto es una promesa: vamos a tener muchas más.",
            "Mi lugar favorito en el mundo sigue siendo a tu lado." };

    private Fotos() {}

    static File carpeta(Context ctx) {
        File c = new File(ctx.getFilesDir(), "fotos");
        if (!c.exists()) c.mkdirs();
        return c;
    }

    static List<Foto> todas(Context ctx) {
        List<Foto> lista = new ArrayList<>();
        for (int i = 0; i < RECURSOS.length; i++) lista.add(new Foto(RECURSOS[i], null, NOTAS[i], FRASES[i]));
        File[] archivos = carpeta(ctx).listFiles((d, n) -> n.endsWith(".jpg"));
        if (archivos != null) {
            Arrays.sort(archivos, (a, b) -> a.getName().compareTo(b.getName()));
            SimpleDateFormat fecha = new SimpleDateFormat("d MMM yyyy", new Locale("es"));
            for (int i = 0; i < archivos.length; i++) {
                File f = archivos[i];
                lista.add(new Foto(0, f, fecha.format(new Date(f.lastModified())), FRASES_NUEVAS[i % FRASES_NUEVAS.length]));
            }
        }
        return lista;
    }

    /** La foto, con su lado mayor cerca de `lado` píxeles, sin recortar. */
    static Bitmap cargar(Context ctx, Foto f, int lado) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        if (f.agregada()) BitmapFactory.decodeFile(f.archivo.getPath(), o); else BitmapFactory.decodeResource(ctx.getResources(), f.recurso, o);
        int mayor = Math.max(o.outWidth, o.outHeight), muestra = 1;
        while (mayor / (muestra * 2) >= lado) muestra *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = muestra;
        o.inScaled = false;
        Bitmap b = f.agregada() ? BitmapFactory.decodeFile(f.archivo.getPath(), o) : BitmapFactory.decodeResource(ctx.getResources(), f.recurso, o);
        if (b == null) return Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888);
        float k = (float) lado / Math.max(b.getWidth(), b.getHeight());
        if (k >= 1f) return b;
        Bitmap s = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        if (s != b) b.recycle();
        return s;
    }

    /** Copia una foto de la galería dentro de la app (girada como se tomó, de 1600 px como máximo). */
    static void importar(Context ctx, Uri uri, int orden) throws IOException {
        guardar(ctx, leer(ctx, uri, 1600), orden);
    }

    /** Lee una foto elegida, derecha como se tomó y con su lado mayor de `max` píxeles como máximo. */
    static Bitmap leer(Context ctx, Uri uri, int max) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
        int mayor = Math.max(o.outWidth, o.outHeight), muestra = 1;
        while (mayor / (muestra * 2) >= max) muestra *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = muestra;
        Bitmap b;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) { b = BitmapFactory.decodeStream(in, null, o); }
        if (b == null) throw new IOException("No es una imagen");

        int giro = 0;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            int e = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            giro = e == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : e == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : e == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (Exception ignorada) { }
        float k = Math.min(1f, (float) max / Math.max(b.getWidth(), b.getHeight()));
        if (k == 1f && giro == 0) return b;
        Matrix m = new Matrix();
        m.postScale(k, k);
        m.postRotate(giro);
        Bitmap final_ = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (final_ != b) b.recycle();
        return final_;
    }

    /** Guarda la foto entre «Nuestras fotos» (y la libera). */
    static File guardar(Context ctx, Bitmap b, int orden) throws IOException {
        File destino = new File(carpeta(ctx), System.currentTimeMillis() + "_" + orden + ".jpg");
        try (OutputStream out = new FileOutputStream(destino)) { b.compress(Bitmap.CompressFormat.JPEG, 88, out); }
        b.recycle();
        return destino;
    }
}
