package com.cincomeses.proxima;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Cada 15 minutos (cuando el teléfono lo permite y hay internet) revisa si llegó una nota. */
public class NotasJob extends JobService {
    private static final int ID = 7001;

    static void programar(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (!Enlace.conectado(ctx)) { js.cancel(ID); return; }
        if (js.getPendingJob(ID) != null) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(ctx, NotasJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60_000L)
                .setPersisted(true)
                .build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { Notas.sincronizar(getApplicationContext()); jobFinished(p, false); }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}
