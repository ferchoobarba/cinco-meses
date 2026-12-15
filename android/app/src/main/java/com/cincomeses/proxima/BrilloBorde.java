package com.cincomeses.proxima;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;

/** Fondo de las tarjetas: vidrio tenue con un filo de oro, y un brillo que le da la vuelta despacio. */
final class BrilloBorde extends Drawable {
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), filo = new Paint(Paint.ANTI_ALIAS_FLAG), brillo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radio, grosor;
    private final Matrix giro = new Matrix();
    private final long inicio = System.currentTimeMillis();
    private SweepGradient barrido;

    BrilloBorde(float dp) {
        radio = 26 * dp; grosor = 1.2f * dp;
        relleno.setColor(0x16FFFFFF);
        filo.setStyle(Paint.Style.STROKE); filo.setStrokeWidth(grosor); filo.setColor(0x40D4AD62);
        brillo.setStyle(Paint.Style.STROKE); brillo.setStrokeWidth(grosor * 1.8f);
    }

    @Override protected void onBoundsChange(Rect b) {
        barrido = new SweepGradient(b.exactCenterX(), b.exactCenterY(),
                new int[] { 0x00F4DA9A, 0x00F4DA9A, 0xFFF4DA9A, 0x00F4DA9A, 0x00F4DA9A, 0x80FF3B5C, 0x00F4DA9A },
                new float[] { 0f, 0.18f, 0.25f, 0.32f, 0.62f, 0.7f, 0.78f });
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        RectF r = new RectF(b.left + grosor, b.top + grosor, b.right - grosor, b.bottom - grosor);
        c.drawRoundRect(r, radio, radio, relleno);
        c.drawRoundRect(r, radio, radio, filo);
        if (barrido != null) {
            giro.setRotate(((System.currentTimeMillis() - inicio) % 9000) / 9000f * 360f, b.exactCenterX(), b.exactCenterY());
            barrido.setLocalMatrix(giro);
            brillo.setShader(barrido);
            c.drawRoundRect(r, radio, radio, brillo);
        }
        invalidateSelf();
    }

    @Override public void setAlpha(int a) { relleno.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
