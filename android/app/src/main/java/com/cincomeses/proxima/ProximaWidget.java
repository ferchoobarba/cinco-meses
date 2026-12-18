package com.cincomeses.proxima;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/**
 * El widget. En 4x2, la cuenta a la izquierda y las polaroids pasando a la derecha; más alto, las fotos grandes
 * arriba y la cuenta abajo. El corazón late, las fotos cambian solas con una animación y todo se renueva cada media hora.
 */
public class ProximaWidget extends AppWidgetProvider {
    static final String TICK = "com.cincomeses.proxima.TICK";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        actualizar(ctx);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle opciones) {
        mgr.updateAppWidget(id, vista(ctx, System.currentTimeMillis(), esAlto(opciones)));
    }

    /** Alto a partir de unas tres filas de la pantalla de inicio. */
    private static boolean esAlto(Bundle o) {
        return o != null && o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) >= 230;
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) actualizar(ctx);
        if (TICK.equals(a) && Enlace.conectado(ctx)) {
            PendingResult r = goAsync();
            new Thread(() -> { try { Notas.sincronizar(ctx.getApplicationContext()); } finally { r.finish(); } }).start();
        }
    }

    @Override
    public void onDisabled(Context ctx) {
        ctx.getSystemService(AlarmManager.class).cancel(alarma(ctx));
    }

    static void actualizar(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ProximaWidget.class));
        if (ids.length == 0) return;
        long ahora = System.currentTimeMillis();
        NotasJob.programar(ctx);
        for (int id : ids) mgr.updateAppWidget(id, vista(ctx, ahora, esAlto(mgr.getAppWidgetOptions(id))));
        ctx.getSystemService(AlarmManager.class).setWindow(AlarmManager.RTC, Cuenta.proximaMediaHora(ahora), 60_000, alarma(ctx));
    }

    private static PendingIntent alarma(Context ctx) {
        Intent i = new Intent(ctx, ProximaWidget.class).setAction(TICK);
        return PendingIntent.getBroadcast(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static RemoteViews vista(Context ctx, long ahora, boolean alto) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), alto ? R.layout.widget_alto : R.layout.widget);
        v.setImageViewBitmap(R.id.ruta, Cuenta.ruta(Cuenta.avance(ahora), alto ? 600 : 480, alto ? 64 : 76));

        v.removeAllViews(R.id.fotos);
        Notas.Nota nota = Notas.vigente(ctx);
        if (nota != null) {
            // Llegó una nota: se muestra ella sola, en lugar de las fotos.
            v.setTextViewText(R.id.titulo, "Nota de " + nota.deQuien());
            RemoteViews hijo = new RemoteViews(ctx.getPackageName(), R.layout.widget_foto);
            hijo.setImageViewBitmap(R.id.foto_hijo, Cuenta.nota(ctx, nota, alto ? 560 : 420, -2f));
            hijo.setContentDescription(R.id.foto_hijo, "Nota de " + nota.deQuien() + ": " + nota.texto);
            v.addView(R.id.fotos, hijo);
            v.setInt(R.id.fotos, "setFlipInterval", 86_400_000); // una sola tarjeta: que no parpadee
        } else {
            // Varias polaroids que el widget va pasando solo; cada media hora empieza por otra.
            List<Fotos.Foto> fotos = Fotos.todas(ctx);
            int primera = Cuenta.indiceFoto(ahora, fotos.size()), cuantas = Math.min(fotos.size(), alto ? 3 : 4);
            for (int k = 0; k < cuantas; k++) {
                int i = (primera + k) % fotos.size();
                Fotos.Foto f = fotos.get(i);
                RemoteViews hijo = new RemoteViews(ctx.getPackageName(), R.layout.widget_foto);
                hijo.setImageViewBitmap(R.id.foto_hijo, Cuenta.polaroid(ctx, f, alto ? 560 : 400, Cuenta.giroDe(i)));
                hijo.setContentDescription(R.id.foto_hijo, "Foto: " + f.nota);
                v.addView(R.id.fotos, hijo);
            }
        }

        if (Cuenta.contando(ahora)) {
            long d = Cuenta.dias(ahora);
            v.setTextViewText(R.id.dias, String.valueOf(d));
            v.setTextViewText(R.id.unidad, d == 1 ? "día" : "días");
            v.setViewVisibility(R.id.reloj, View.VISIBLE);
            v.setChronometer(R.id.reloj, SystemClock.elapsedRealtime() + Cuenta.resto(ahora), null, true);
            v.setChronometerCountDown(R.id.reloj, true);
            v.setTextViewText(R.id.etiqueta, "horas · min · seg");
        } else {
            boolean hoy = Cuenta.esHoy(ahora);
            v.setTextViewText(R.id.dias, hoy ? "¡Hoy!" : "Juntos");
            v.setTextViewText(R.id.unidad, "");
            v.setChronometer(R.id.reloj, SystemClock.elapsedRealtime(), null, false);
            v.setViewVisibility(R.id.reloj, View.GONE);
            v.setTextViewText(R.id.etiqueta, hoy ? "es el día" : "otra vez");
        }

        Intent abrir = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(ctx, 0, abrir, PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
