package com.cincomeses.proxima;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

/** Horas, minutos y segundos con dígitos que ruedan hacia arriba cuando cambian, como un reloj de estación. */
public class RelojView extends View {
    private static final long GIRO = 520;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Interpolator rebote = new OvershootInterpolator(1.4f);
    private char[] actual = new char[0], antes = new char[0];
    private long[] cambio = new long[0];
    private float anchoDigito, anchoSep;

    public RelojView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        float sp = getResources().getDisplayMetrics().scaledDensity;
        p.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        p.setTextSize(30 * sp);
        p.setColor(Cuenta.CREMA);
        p.setTextAlign(Paint.Align.CENTER);
        for (char d = '0'; d <= '9'; d++) anchoDigito = Math.max(anchoDigito, p.measureText(String.valueOf(d)));
        anchoSep = p.measureText(" : ");
    }

    void poner(String texto) {
        char[] nuevo = texto.toCharArray();
        long ahora = System.currentTimeMillis();
        if (nuevo.length != actual.length) {
            actual = nuevo; antes = nuevo.clone(); cambio = new long[nuevo.length];
            requestLayout();
        } else {
            for (int i = 0; i < nuevo.length; i++) if (nuevo[i] != actual[i]) { antes[i] = actual[i]; actual[i] = nuevo[i]; cambio[i] = ahora; }
        }
        postInvalidateOnAnimation();
    }

    private float ancho(char ch) { return Character.isDigit(ch) ? anchoDigito : ch == ':' ? anchoSep - p.measureText("  ") : p.measureText(String.valueOf(ch)); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        float w = 0;
        for (char ch : actual) w += ancho(ch);
        Paint.FontMetrics fm = p.getFontMetrics();
        setMeasuredDimension(resolveSize(Math.round(w + 8), wSpec), resolveSize(Math.round(fm.descent - fm.ascent + 6), hSpec));
    }

    @Override protected void onDraw(Canvas c) {
        float total = 0;
        for (char ch : actual) total += ancho(ch);
        float x = (getWidth() - total) / 2f;
        Paint.FontMetrics fm = p.getFontMetrics();
        float alto = fm.descent - fm.ascent, base = (getHeight() - alto) / 2f - fm.ascent;
        long ahora = System.currentTimeMillis();
        boolean animando = false;

        c.save();
        c.clipRect(0, 0, getWidth(), getHeight());
        for (int i = 0; i < actual.length; i++) {
            float w = ancho(actual[i]), cx = x + w / 2f;
            float t = Math.min(1f, (ahora - cambio[i]) / (float) GIRO);
            if (actual[i] == ':') {
                p.setColor(Cuenta.ORO);
                p.setAlpha(Math.round(140 + 115 * (0.5f + 0.5f * (float) Math.cos((ahora % 1000) / 1000f * Math.PI * 2))));
                c.drawText(":", cx, base - alto * 0.06f, p);
                animando = true;
            } else if (actual[i] == ' ') {
                // nada
            } else if (t < 1f) {
                animando = true;
                float k = rebote.getInterpolation(t);
                p.setColor(Cuenta.CREMA);
                p.setAlpha(Math.round(255 * Math.max(0, 1 - t * 1.6f)));
                c.drawText(String.valueOf(antes[i]), cx, base - alto * 0.7f * Math.min(1, t * 1.3f), p);
                p.setAlpha(Math.round(255 * Math.min(1, t * 1.8f)));
                c.drawText(String.valueOf(actual[i]), cx, base + alto * 0.7f * (1 - k), p);
            } else {
                p.setColor(Cuenta.CREMA);
                p.setAlpha(255);
                c.drawText(String.valueOf(actual[i]), cx, base, p);
            }
            x += w;
        }
        c.restore();
        if (animando && isShown()) postInvalidateOnAnimation();
    }
}
