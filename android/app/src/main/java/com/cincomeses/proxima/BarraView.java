package com.cincomeses.proxima;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** La barra del camino: se llena en oro, la recorre un destello y en la punta late un corazoncito. */
public class BarraView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private float valor = 0, meta = -1;

    public BarraView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        dp = getResources().getDisplayMetrics().density;
    }

    void llenarHasta(float avance) {
        if (Math.abs(avance - meta) < 0.0005f) return;
        boolean primera = meta < 0;
        meta = avance;
        ValueAnimator a = ValueAnimator.ofFloat(primera ? 0 : valor, avance);
        a.setDuration(primera ? 2400 : 600);
        a.setStartDelay(primera ? 500 : 0);
        a.setInterpolator(new DecelerateInterpolator(2.2f));
        a.addUpdateListener(v -> { valor = (float) v.getAnimatedValue(); invalidate(); });
        a.start();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), wSpec), resolveSize(Math.round(26 * dp), hSpec));
    }

    @Override protected void onDraw(Canvas c) {
        float margen = 10 * dp, w = getWidth() - 2 * margen, cy = getHeight() / 2f, g = 2.5f * dp;
        RectF pista = new RectF(margen, cy - g, margen + w, cy + g);
        p.setShader(null);
        p.setColor(0x33D4AD62);
        c.drawRoundRect(pista, g, g, p);

        float fin = margen + w * valor;
        if (valor > 0) {
            RectF lleno = new RectF(margen, cy - g, fin, cy + g);
            p.setShader(new LinearGradient(margen, 0, margen + w, 0, new int[] { 0xFF9C6B2E, 0xFFD4AD62, 0xFFF4DA9A }, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(lleno, g, g, p);
            // Destello que recorre lo andado.
            long t = System.currentTimeMillis() % 3200;
            if (t < 1600) {
                float pos = margen + (fin - margen + 80 * dp) * (t / 1600f) - 40 * dp;
                p.setShader(new LinearGradient(pos - 30 * dp, 0, pos + 30 * dp, 0, new int[] { 0x00FFFFFF, 0xCCFFFFFF, 0x00FFFFFF }, null, Shader.TileMode.CLAMP));
                c.save();
                c.clipRect(lleno);
                c.drawRect(lleno, p);
                c.restore();
            }
            p.setShader(null);
        }
        float fase = (System.currentTimeMillis() % 1250) / 1250f;
        float s = fase < 0.12f ? 1 + 0.25f * fase / 0.12f : fase < 0.3f ? 1.25f - 0.25f * (fase - 0.12f) / 0.18f : 1;
        Corazon.dibujar(c, fin, cy, 15 * dp * s, 255, true, p);
        if (isShown()) postInvalidateOnAnimation();
    }
}
