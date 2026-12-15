package com.cincomeses.proxima;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** La ruta en la app: al abrir, el avión despega en Santa Cruz y vuela hasta donde va la espera; su halo late. */
public class RutaView extends View {
    private float hecho = 0f, pulso = 0f, meta = 0f;
    private ValueAnimator vuelo, latido;

    public RutaView(Context ctx, AttributeSet attrs) { super(ctx, attrs); }

    void volarHasta(float avance) {
        if (vuelo != null && Math.abs(avance - meta) < 0.0001f) return;
        meta = avance;
        if (vuelo != null) vuelo.cancel();
        vuelo = ValueAnimator.ofFloat(0f, avance);
        vuelo.setDuration(2600);
        vuelo.setStartDelay(400);
        vuelo.setInterpolator(new DecelerateInterpolator(2f));
        vuelo.addUpdateListener(a -> { hecho = (float) a.getAnimatedValue(); invalidate(); });
        vuelo.start();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        latido = ValueAnimator.ofFloat(0f, 1f);
        latido.setDuration(1800);
        latido.setRepeatCount(ValueAnimator.INFINITE);
        latido.setInterpolator(new LinearInterpolator());
        latido.addUpdateListener(a -> { pulso = (float) a.getAnimatedValue(); invalidate(); });
        latido.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (latido != null) latido.cancel();
        if (vuelo != null) vuelo.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        float k = Math.min(getWidth() / 300f, getHeight() / 100f);
        c.save();
        c.translate((getWidth() - 300 * k) / 2f, (getHeight() - 100 * k) / 2f);
        c.scale(k, k);
        float vaiven = (float) Math.sin(System.currentTimeMillis() / 700.0) * 2.5f;
        Cuenta.dibujarRuta(c, hecho, pulso, 100, vaiven);
        c.restore();
    }
}
