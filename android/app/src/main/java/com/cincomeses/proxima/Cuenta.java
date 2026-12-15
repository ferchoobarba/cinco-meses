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

    // ── La ruta, en unidades de 300 de ancho por `alto` (100 en la app, más plana en el widget) ──
    private static final float[][] AVION = { {0,-10},{1.6f,-8},{1.6f,-3},{10,2},{10,4},{1.6f,1.5f},{1.6f,6},{4.5f,8.5f},{4.5f,10},{0,9},
            {-4.5f,10},{-4.5f,8.5f},{-1.6f,6},{-1.6f,1.5f},{-10,4},{-10,2},{-1.6f,-3},{-1.6f,-8} };

    private static float q(float t, float a, float b, float c) { return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c; }

    static void dibujarRuta(Canvas c, float hecho, float pulso) { dibujarRuta(c, hecho, pulso, 100, 0); }

    /**
     * Dibuja la ruta: el arco punteado, el tramo hecho en oro con su resplandor, Santa Cruz y Tunja titilando
     * y el avión. `pulso` (0 a 1) agranda el halo; `vaiven` mece el avión arriba y abajo.
     */
    static void dibujarRuta(Canvas c, float hecho, float pulso, float alto, float vaiven) {
        float ax = 16, ay = alto - 16, bx = 150, by = -alto * 0.14f, cx = 284, cy = alto - 16;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(ORO);

        Path arco = new Path();
        arco.moveTo(ax, ay);
        arco.quadTo(bx, by, cx, cy);
        p.setAlpha(115);
        p.setStrokeWidth(1.5f);
        p.setPathEffect(new DashPathEffect(new float[] { 2, 7 }, -pulso * 9));
        c.drawPath(arco, p);
        p.setPathEffect(null);

        if (hecho > 0) {
            Path recorrido = new Path();
            recorrido.moveTo(ax, ay);
            for (int i = 1; i <= 48; i++) { float t = hecho * i / 48f; recorrido.lineTo(q(t, ax, bx, cx), q(t, ay, by, cy)); }
            p.setAlpha(45);
            p.setStrokeWidth(7f);
            c.drawPath(recorrido, p);
            p.setShader(new android.graphics.LinearGradient(ax, 0, q(hecho, ax, bx, cx), 0, 0x99D4AD62, 0xFFF4DA9A, android.graphics.Shader.TileMode.CLAMP));
            p.setAlpha(255);
            p.setStrokeWidth(2.6f);
            c.drawPath(recorrido, p);
            p.setShader(null);
        }

        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        float[][] puntos = { { ax, ay }, { cx, cy } };
        for (int k = 0; k < 2; k++) {
            float onda = (pulso + k * 0.5f) % 1f;
            p.setColor(ORO);
            p.setStrokeWidth(1);
            p.setAlpha(Math.round(150 * (1 - onda)));
            c.drawCircle(puntos[k][0], puntos[k][1], 5 + 10 * onda, p);
            f.setColor(k == 1 ? Corazon.ROJO : ORO);
            c.drawCircle(puntos[k][0], puntos[k][1], 4.5f, f);
        }

        float px = q(hecho, ax, bx, cx), py = q(hecho, ay, by, cy) + vaiven;
        f.setColor(ORO); f.setAlpha(Math.round(46 * (1 - pulso))); c.drawCircle(px, py, 20 + 14 * pulso, f);
        f.setAlpha(60); c.drawCircle(px, py, 19, f);
        f.setColor(NOCHE); f.setAlpha(255); c.drawCircle(px, py, 15, f);
        p.setColor(ORO); p.setAlpha(255); p.setStrokeWidth(1.2f); c.drawCircle(px, py, 15, p);

        float dx = 2 * (1 - hecho) * (bx - ax) + 2 * hecho * (cx - bx);
        float dy = 2 * (1 - hecho) * (by - ay) + 2 * hecho * (cy - by);
        Path avion = new Path();
        for (int i = 0; i < AVION.length; i++) {
            float x = AVION[i][0] * 1.15f, y = AVION[i][1] * 1.15f;
            if (i == 0) avion.moveTo(x, y); else avion.lineTo(x, y);
        }
        avion.close();
        c.save();
        c.translate(px, py);
        c.rotate((float) Math.toDegrees(Math.atan2(dy, dx)) + 90 + vaiven * 2);
        f.setColor(CREMA);
        c.drawPath(avion, f);
        c.restore();
    }

    static Bitmap ruta(float hecho, int ancho) { return ruta(hecho, ancho, 100); }

    static Bitmap ruta(float hecho, int ancho, float alto) {
        float k = ancho / 300f;
        Bitmap bmp = Bitmap.createBitmap(ancho, Math.round(alto * k), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.scale(k, k);
        dibujarRuta(c, hecho, 0.4f, alto, 0);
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
        float sombra = borde * 1.9f;
        int bw = (int) Math.ceil(fw * Math.cos(rad) + fh * Math.sin(rad) + 2 * sombra);
        int bh = (int) Math.ceil(fw * Math.sin(rad) + fh * Math.cos(rad) + 2 * sombra);
        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.translate(bw / 2f, bh / 2f);
        c.rotate(giro);
        c.translate(-fw / 2f, -fh / 2f);

        Paint marco = new Paint(Paint.ANTI_ALIAS_FLAG);
        marco.setColor(MARCO);
        marco.setShadowLayer(sombra * 0.6f, 0, sombra * 0.35f, 0x66000000);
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
        float yTexto = borde + h + pie * 0.62f;
        c.drawText(nota.toString(), fw / 2f, yTexto, t);
        Corazon.dibujar(c, fw / 2f + t.measureText(nota.toString()) / 2f + pie * 0.3f, yTexto - pie * 0.13f, pie * 0.3f, 230, true, new Paint(Paint.ANTI_ALIAS_FLAG));

        // Un pedacito de cinta arriba, como pegada en un álbum.
        Paint cinta = new Paint(Paint.ANTI_ALIAS_FLAG);
        cinta.setColor(0x99EFE0C4);
        c.save();
        c.rotate(-giro * 1.6f - 3, fw / 2f, 0);
        float cw = Math.min(fw * 0.3f, borde * 9), ch = borde * 1.9f;
        c.drawRect(fw / 2f - cw / 2f, -ch * 0.55f, fw / 2f + cw / 2f, ch * 0.45f, cinta);
        c.restore();
        original.recycle();
        return bmp;
    }

    static float giroDe(int indice) { return indice % 2 == 0 ? -2.5f : 2f; }
}
