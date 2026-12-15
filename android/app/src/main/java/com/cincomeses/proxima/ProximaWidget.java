package com.cincomeses.proxima;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/** El widget: la ruta y la cuenta a la izquierda, la foto como polaroid a la derecha. Se renueva cada media hora. */
public class ProximaWidget extends AppWidgetProvider {
    static final String TICK = "com.cincomeses.proxima.TICK";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        actualizar(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) actualizar(ctx);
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
        mgr.updateAppWidget(ids, vista(ctx, ahora));
        ctx.getSystemService(AlarmManager.class).setWindow(AlarmManager.RTC, Cuenta.proximaMediaHora(ahora), 60_000, alarma(ctx));
    }

    private static PendingIntent alarma(Context ctx) {
        Intent i = new Intent(ctx, ProximaWidget.class).setAction(TICK);
        return PendingIntent.getBroadcast(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static RemoteViews vista(Context ctx, long ahora) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget);
        v.setImageViewBitmap(R.id.ruta, Cuenta.ruta(Cuenta.avance(ahora), 480));

        List<Fotos.Foto> fotos = Fotos.todas(ctx);
        int i = Cuenta.indiceFoto(ahora, fotos.size());
        Fotos.Foto f = fotos.get(i);
        v.setImageViewBitmap(R.id.foto, Cuenta.polaroid(ctx, f, 440, Cuenta.giroDe(i)));
        v.setContentDescription(R.id.foto, "Foto: " + f.nota);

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
