package com.cincomeses.proxima;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.TextPaint;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Todo lo que se cuenta y se dibuja: la fecha del reencuentro, la ruta con el avión y la foto como polaroid. */
final class Cuenta {
    static final long META = Instant.parse("2027-02-01T05:00:00Z").toEpochMilli();    // 1 feb 2027, 00:00 en Colombia
    static final long SALIDA = Instant.parse("2026-06-24T16:00:00Z").toEpochMilli();  // 24 jun 2026, 11:00 en Tunja
    static final long DIA = 86_400_000L, MEDIA_HORA = 1_800_000L;
    static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    static final LocalDate DIA_META = LocalDate.of(2027, 2, 1);

    static final int ORO = 0xFFD4AD62, CREMA = 0xFFF6ECDC, MARCO = 0xFFFAF3E6, NOCHE = 0xFF1A060D, TINTA = 0xFF7A2A3D;

    private Cuenta() {}

    static boolean contando(long ahora) { return META - ahora > 0; }
    static long dias(long ahora) { return Math.floorDiv(META - ahora, DIA); }
    /** Lo que queda del día de cuenta en curso, en ms (para horas, minutos y segundos). */
    static long resto(long ahora) { return META - dias(ahora) * DIA - ahora; }
    static boolean esHoy(long ahora) { return Instant.ofEpochMilli(ahora).atZone(BOGOTA).toLocalDate().equals(DIA_META); }
    /** Parte de la espera ya pasada, de 0 a 1; avanza cada media hora, como el avión del widget. */
    static float avance(long ahora) {
        long tramo = Math.floorDiv(ahora, MEDIA_HORA) * MEDIA_HORA;
        return Math.max(0f, Math.min(1f, (float) (tramo - SALIDA) / (META - SALIDA)));
    }
    static int porcentaje(long ahora) {
        float a = avance(ahora);
        if (a <= 0f) return 0;
        if (a >= 1f) return 100;
        return Math.max(1, Math.min(99, Math.round(a * 100)));
    }
    static int indiceFoto(long ahora, int total) { return (int) (Math.floorDiv(ahora, MEDIA_HORA) % Math.max(1, total)); }
    static long proximaMediaHora(long ahora) { return (Math.floorDiv(ahora, MEDIA_HORA) + 1) * MEDIA_HORA + 1000; }

    // ── La ruta, en unidades de 300 x 100 ──
    private static final float[] A = { 16, 84 }, B = { 150, -14 }, C = { 284, 84 };
    private static final float[][] AVION = { {0,-10},{1.6f,-8},{1.6f,-3},{10,2},{10,4},{1.6f,1.5f},{1.6f,6},{4.5f,8.5f},{4.5f,10},{0,9},
            {-4.5f,10},{-4.5f,8.5f},{-1.6f,6},{-1.6f,1.5f},{-10,4},{-10,2},{-1.6f,-3},{-1.6f,-8} };

    private static float q(float t, int i) { return (1 - t) * (1 - t) * A[i] + 2 * (1 - t) * t * B[i] + t * t * C[i]; }

    /** Dibuja la ruta: el arco punteado, el tramo hecho en oro y el avión. `pulso` (0 a 1) agranda el halo del avión. */
    static void dibujarRuta(Canvas c, float hecho, float pulso) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(ORO);

        Path arco = new Path();
        arco.moveTo(A[0], A[1]);
        arco.quadTo(B[0], B[1], C[0], C[1]);
        p.setAlpha(115);
        p.setStrokeWidth(1.5f);
        p.setPathEffect(new DashPathEffect(new float[] { 2, 7 }, 0));
        c.drawPath(arco, p);
        p.setPathEffect(null);

        if (hecho > 0) {
            Path recorrido = new Path();
            recorrido.moveTo(A[0], A[1]);
            for (int i = 1; i <= 40; i++) { float t = hecho * i / 40f; recorrido.lineTo(q(t, 0), q(t, 1)); }
            p.setAlpha(255);
            p.setStrokeWidth(2.5f);
            c.drawPath(recorrido, p);
        }

        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (float[] punto : new float[][] { A, C }) {
            f.setColor(ORO);
            c.drawCircle(punto[0], punto[1], 4.5f, f);
            p.setStrokeWidth(1);
            p.setAlpha(100);
            c.drawCircle(punto[0], punto[1], 10, p);
        }

        float px = q(hecho, 0), py = q(hecho, 1);
        f.setColor(ORO); f.setAlpha(Math.round(40 * (1 - pulso))); c.drawCircle(px, py, 20 + 14 * pulso, f);
        f.setAlpha(56); c.drawCircle(px, py, 19, f);
        f.setColor(NOCHE); f.setAlpha(255); c.drawCircle(px, py, 15, f);
        p.setAlpha(255); p.setStrokeWidth(1.2f); c.drawCircle(px, py, 15, p);

        float dx = 2 * (1 - hecho) * (B[0] - A[0]) + 2 * hecho * (C[0] - B[0]);
        float dy = 2 * (1 - hecho) * (B[1] - A[1]) + 2 * hecho * (C[1] - B[1]);
        Path avion = new Path();
        for (int i = 0; i < AVION.length; i++) {
            float x = AVION[i][0] * 1.15f, y = AVION[i][1] * 1.15f;
            if (i == 0) avion.moveTo(x, y); else avion.lineTo(x, y);
        }
        avion.close();
        c.save();
        c.translate(px, py);
        c.rotate((float) Math.toDegrees(Math.atan2(dy, dx)) + 90);
        f.setColor(CREMA);
        c.drawPath(avion, f);
        c.restore();
    }

    static Bitmap ruta(float hecho, int ancho) {
        float k = ancho / 300f;
        Bitmap bmp = Bitmap.createBitmap(ancho, Math.round(100 * k), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.scale(k, k);
        dibujarRuta(c, hecho, 0.4f);
        return bmp;
    }

    /**
     * La foto entera como polaroid: marco crema de su misma forma, con más margen abajo para su nota,
     * un poco inclinada y con una sombra suave. Nunca se recorta.
     */
    static Bitmap polaroid(Context ctx, Fotos.Foto foto, int lado, float giro) {
        Bitmap original = Fotos.cargar(ctx, foto, lado);
        int w = original.getWidth(), h = original.getHeight();
        float borde = Math.max(6, lado * 0.04f), pie = borde * 3.6f, radio = borde * 0.5f;
        float fw = w + 2 * borde, fh = h + borde + pie;

        double rad = Math.toRadians(Math.abs(giro));
        float sombra = borde * 1.4f;
        int bw = (int) Math.ceil(fw * Math.cos(rad) + fh * Math.sin(rad) + 2 * sombra);
        int bh = (int) Math.ceil(fw * Math.sin(rad) + fh * Math.cos(rad) + 2 * sombra);
        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.translate(bw / 2f, bh / 2f);
        c.rotate(giro);
        c.translate(-fw / 2f, -fh / 2f);

        Paint marco = new Paint(Paint.ANTI_ALIAS_FLAG);
        marco.setColor(MARCO);
        marco.setShadowLayer(sombra * 0.8f, 0, sombra * 0.35f, 0x66000000);
        c.drawRoundRect(new RectF(0, 0, fw, fh), radio * 2, radio * 2, marco);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(original, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(borde, borde);
        shader.setLocalMatrix(m);
        p.setShader(shader);
        c.drawRoundRect(new RectF(borde, borde, borde + w, borde + h), radio, radio, p);

        TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(TINTA);
        t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC));
        t.setTextSize(pie * 0.42f);
        t.setTextAlign(Paint.Align.CENTER);
        CharSequence nota = TextUtils.ellipsize(foto.nota, t, fw - 2 * borde, TextUtils.TruncateAt.END);
        c.drawText(nota.toString(), fw / 2f, borde + h + pie * 0.62f, t);
        original.recycle();
        return bmp;
    }

    static float giroDe(int indice) { return indice % 2 == 0 ? -2.5f : 2f; }
}
