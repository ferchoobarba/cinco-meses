package com.cincomeses.proxima;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * El corazón de la portada: late como uno de verdad (lub-dub), suelta ondas en cada latido
 * y, al tocarlo, se le escapan corazoncitos que suben flotando.
 */
public class CorazonView extends View {
    private static final long CICLO = 1250;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), aro = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<float[]> chispas = new ArrayList<>(); // x, y, vx, vy, edad, tamaño, giro, vgiro
    private final Random azar = new Random();
    private long inicio = -1, ultimo = -1, toque = -10_000;
    private final float dp;

    public CorazonView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        dp = getResources().getDisplayMetrics().density;
        aro.setStyle(Paint.Style.STROKE);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /** Escala del latido según el momento del ciclo: un golpe fuerte, uno suave y un descanso. */
    private static float latido(float t) {
        if (t < 0.11f) return 1f + 0.2f * suave(t / 0.11f);
        if (t < 0.24f) return 1.2f - 0.17f * suave((t - 0.11f) / 0.13f);
        if (t < 0.34f) return 1.03f + 0.11f * suave((t - 0.24f) / 0.10f);
        if (t < 0.62f) return 1.14f - 0.14f * suave((t - 0.34f) / 0.28f);
        return 1f;
    }

    /** El corazón va abajo y al centro; arriba queda cielo para que vuelen los corazoncitos. */
    private float centroY() { return getHeight() - 52 * dp; }

    private static float suave(float x) { return x * x * (3 - 2 * x); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            float cx = getWidth() / 2f, cy = centroY(), r = 40 * dp;
            if (Math.hypot(e.getX() - cx, e.getY() - cy) > r) return false;
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            toque = System.currentTimeMillis();
            for (int i = 0; i < 16; i++) {
                double ang = -Math.PI / 2 + (azar.nextDouble() - 0.5) * Math.PI * 1.5;
                float vel = (90 + azar.nextFloat() * 160) * dp;
                chispas.add(new float[] { cx, cy, (float) Math.cos(ang) * vel, (float) Math.sin(ang) * vel, 0f,
                        (9 + azar.nextFloat() * 12) * dp, (azar.nextFloat() - 0.5f) * 40, (azar.nextFloat() - 0.5f) * 120 });
            }
            performClick();
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override protected void onDraw(Canvas c) {
        long ahora = System.currentTimeMillis();
        if (inicio < 0) inicio = ahora;
        float dt = ultimo < 0 ? 0 : Math.min(0.05f, (ahora - ultimo) / 1000f);
        ultimo = ahora;

        float cx = getWidth() / 2f, cy = centroY(), base = 46 * dp;
        long t = ahora - inicio;
        float fase = (t % CICLO) / (float) CICLO;
        // Al tocarlo, un latido más fuerte.
        float extra = Math.max(0, 1 - (ahora - toque) / 450f);
        float s = latido(fase) + 0.25f * extra * extra;

        // Ondas que nacen en cada latido.
        for (int k = 0; k < 2; k++) {
            float edad = ((t - k * CICLO) % CICLO + CICLO) % CICLO / (float) CICLO;
            if (t < k * CICLO) continue;
            float r = base * (0.5f + 1.05f * edad);
            aro.setStrokeWidth(2f * dp * (1 - edad));
            aro.setColor(Corazon.CARMESI);
            aro.setAlpha(Math.round(150 * (1 - edad) * (1 - edad)));
            c.drawCircle(cx, cy, r, aro);
        }

        // Resplandor.
        float rg = base * 1.15f * s;
        p.setShader(new RadialGradient(cx, cy, rg, new int[] { 0x80FF2D55, 0x30E0103E, 0x00E0103E }, new float[] { 0f, 0.45f, 1f }, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rg, p);
        p.setShader(null);

        Corazon.dibujar(c, cx, cy, base * s, 255, true, p);

        // Corazoncitos que se escapan.
        for (int i = chispas.size() - 1; i >= 0; i--) {
            float[] h = chispas.get(i);
            h[4] += dt;
            if (h[4] > 1.6f) { chispas.remove(i); continue; }
            h[2] *= (1 - 1.6f * dt);
            h[3] = h[3] * (1 - 1.6f * dt) - 60 * dp * dt;
            h[0] += h[2] * dt;
            h[1] += h[3] * dt;
            h[6] += h[7] * dt;
            float vida = h[4] / 1.6f, aparece = Math.min(1, h[4] / 0.12f);
            c.save();
            c.rotate(h[6], h[0], h[1]);
            Corazon.dibujar(c, h[0] + (float) Math.sin(h[4] * 6 + i) * 4 * dp, h[1], h[5] * aparece, Math.round(255 * (1 - vida)), true, p);
            c.restore();
        }
        if (isShown()) postInvalidateOnAnimation();
    }

    @Override protected void onVisibilityChanged(View v, int visibilidad) {
        super.onVisibilityChanged(v, visibilidad);
        if (visibilidad == VISIBLE) { ultimo = -1; postInvalidateOnAnimation(); }
    }
}
