package com.cincomeses.proxima;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Un corazón rojo de verdad: forma clásica, degradado carmesí y un brillo arriba, como de cristal. */
final class Corazon {
    static final int ROJO = 0xFFE0103E, CARMESI = 0xFFFF3B5C, VINO = 0xFF8E0A2B;
    private static final Path FORMA = new Path();

    static {
        // Curva del corazón, centrada en (0,0) y de ancho 1.
        for (int i = 0; i <= 72; i++) {
            double t = Math.PI * 2 * i / 72;
            float x = (float) (16 * Math.pow(Math.sin(t), 3)) / 34f;
            float y = (float) -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 34f - 0.075f;
            if (i == 0) FORMA.moveTo(x, y); else FORMA.lineTo(x, y);
        }
        FORMA.close();
    }

    private Corazon() {}

    /** Dibuja un corazón de ancho `ancho` centrado en (cx, cy). Con `brillo` usa degradado y reflejo; si no, un rojo liso. */
    static void dibujar(Canvas c, float cx, float cy, float ancho, int alfa, boolean brillo, Paint p) {
        c.save();
        c.translate(cx, cy);
        c.scale(ancho, ancho);
        p.setStyle(Paint.Style.FILL);
        if (brillo) {
            p.setShader(new RadialGradient(-0.16f, -0.22f, 0.78f, new int[] { CARMESI, ROJO, VINO }, new float[] { 0f, 0.5f, 1f }, Shader.TileMode.CLAMP));
            p.setAlpha(alfa);
            c.drawPath(FORMA, p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(Math.round(alfa * 0.42f));
            c.save();
            c.rotate(-28, -0.2f, -0.2f);
            c.drawOval(new RectF(-0.33f, -0.3f, -0.12f, -0.17f), p);
            c.restore();
        } else {
            p.setShader(null);
            p.setColor(ROJO);
            p.setAlpha(alfa);
            c.drawPath(FORMA, p);
        }
        c.restore();
    }

    static android.graphics.Bitmap imagen(int lado) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(lado, lado, android.graphics.Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(lado / 2f, lado / 2f, lado / 2f, new int[] { 0x66FF2D55, 0x00FF2D55 }, null, Shader.TileMode.CLAMP));
        c.drawCircle(lado / 2f, lado / 2f, lado / 2f, p);
        p.setShader(null);
        dibujar(c, lado / 2f, lado / 2f, lado * 0.62f, 255, true, p);
        return b;
    }
}
