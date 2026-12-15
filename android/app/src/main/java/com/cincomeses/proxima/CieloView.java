package com.cincomeses.proxima;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

/**
 * El fondo vivo de la app: polvo de oro que titila, corazones que suben despacio
 * y un resplandor tibio arriba. Se mueve un poco con el scroll, como si tuviera profundidad.
 */
public class CieloView extends View {
    private static final int POLVO = 46, CORAZONES = 9;
    private final float[][] polvo = new float[POLVO][5];      // x(0-1), y(0-1), tamaño, fase, profundidad
    private final float[][] corazones = new float[CORAZONES][6]; // x(0-1), y, tamaño, velocidad, fase, alfa
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random azar = new Random(7);
    private final float dp;
    private float desplazamiento = 0;
    private long ultimo = -1;
    private RadialGradient resplandor;

    public CieloView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        dp = getResources().getDisplayMetrics().density;
        for (float[] s : polvo) {
            s[0] = azar.nextFloat(); s[1] = azar.nextFloat(); s[2] = (0.6f + azar.nextFloat() * 1.6f) * dp;
            s[3] = azar.nextFloat() * 6.28f; s[4] = 0.15f + azar.nextFloat() * 0.5f;
        }
        for (int i = 0; i < CORAZONES; i++) nacer(corazones[i], azar.nextFloat());
    }

    private void nacer(float[] h, float y) {
        h[0] = 0.05f + azar.nextFloat() * 0.9f; h[1] = y; h[2] = (10 + azar.nextFloat() * 16) * dp;
        h[3] = 0.018f + azar.nextFloat() * 0.025f; h[4] = azar.nextFloat() * 6.28f; h[5] = 0.10f + azar.nextFloat() * 0.16f;
    }

    /** Lo que se ha bajado en la pantalla, para mover el cielo con un poco de profundidad. */
    void desplazar(int y) { desplazamiento = y; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        resplandor = new RadialGradient(w * 0.5f, -h * 0.05f, Math.max(w, h) * 0.75f,
                new int[] { 0x40B0304F, 0x10B0304F, 0x00000000 }, new float[] { 0f, 0.5f, 1f }, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas c) {
        long ahora = System.currentTimeMillis();
        float dt = ultimo < 0 ? 0 : Math.min(0.05f, (ahora - ultimo) / 1000f);
        ultimo = ahora;
        float w = getWidth(), h = getHeight(), t = (ahora % 600_000) / 1000f;

        if (resplandor != null) { p.setShader(resplandor); c.drawRect(0, 0, w, h, p); p.setShader(null); }

        p.setColor(Cuenta.ORO);
        for (float[] s : polvo) {
            float y = ((s[1] * h - desplazamiento * s[4] * 0.35f) % h + h) % h;
            float brillo = 0.5f + 0.5f * (float) Math.sin(t * (0.8f + s[4] * 2) + s[3]);
            p.setAlpha(Math.round(30 + 150 * brillo * brillo));
            c.drawCircle(s[0] * w, y, s[2] * (0.7f + 0.5f * brillo), p);
            if (brillo > 0.93f && s[2] > 1.6f * dp) { // destello en cruz
                p.setAlpha(Math.round(120 * (brillo - 0.93f) / 0.07f));
                c.drawRect(s[0] * w - s[2] * 3, y - 0.4f * dp, s[0] * w + s[2] * 3, y + 0.4f * dp, p);
                c.drawRect(s[0] * w - 0.4f * dp, y - s[2] * 3, s[0] * w + 0.4f * dp, y + s[2] * 3, p);
            }
        }

        for (float[] hz : corazones) {
            hz[1] -= hz[3] * dt;
            if (hz[1] < -0.08f) nacer(hz, 1.08f);
            float y = hz[1] * h - desplazamiento * 0.12f;
            y = ((y % (h * 1.16f)) + h * 1.16f) % (h * 1.16f) - h * 0.08f;
            float x = hz[0] * w + (float) Math.sin(t * 0.7f + hz[4]) * 18 * dp;
            float desvanece = Math.min(1, Math.min(hz[1] / 0.25f, 1));
            c.save();
            c.rotate((float) Math.sin(t * 0.9f + hz[4]) * 12, x, y);
            Corazon.dibujar(c, x, y, hz[2], Math.round(255 * hz[5] * Math.max(0, desvanece)), false, p);
            c.restore();
        }
        if (isShown()) postInvalidateOnAnimation();
    }

    @Override protected void onVisibilityChanged(View v, int visibilidad) {
        super.onVisibilityChanged(v, visibilidad);
        if (visibilidad == VISIBLE) { ultimo = -1; postInvalidateOnAnimation(); }
    }
}
