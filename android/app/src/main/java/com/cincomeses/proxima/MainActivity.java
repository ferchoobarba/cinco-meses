package com.cincomeses.proxima;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** Una sola pantalla: la cuenta en vivo, la ruta, la foto del momento y el botón para poner el widget. */
public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView dias, unidad, reloj, etiqueta, pct, lugar;
    private ImageView ruta, foto;
    private ProgressBar barra;
    private int fotoMostrada = -1;
    private float avanceMostrado = -1;

    private final Runnable tic = new Runnable() {
        @Override public void run() {
            pintar();
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        setContentView(R.layout.activity_main);
        dias = findViewById(R.id.dias);
        unidad = findViewById(R.id.unidad);
        reloj = findViewById(R.id.reloj);
        etiqueta = findViewById(R.id.etiqueta);
        pct = findViewById(R.id.pct);
        lugar = findViewById(R.id.lugar);
        ruta = findViewById(R.id.ruta);
        foto = findViewById(R.id.foto);
        barra = findViewById(R.id.barra);
        barra.setProgressBackgroundTintList(ColorStateList.valueOf(0x40D4AD62));

        findViewById(R.id.agregar).setOnClickListener(b -> {
            AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
            if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
                mgr.requestPinAppWidget(new ComponentName(this, ProximaWidget.class), null, null);
            } else {
                Toast.makeText(this, "Mantén presionada tu pantalla de inicio → Widgets → Próxima función", Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        ProximaWidget.actualizar(this);
        handler.post(tic);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tic);
    }

    private void pintar() {
        long ahora = System.currentTimeMillis();
        if (Cuenta.contando(ahora)) {
            long d = Cuenta.dias(ahora), r = Cuenta.resto(ahora) / 1000;
            dias.setText(String.valueOf(d));
            unidad.setText(d == 1 ? "día para verte" : "días para verte");
            reloj.setText(String.format(Locale.ROOT, "%02d : %02d : %02d", r / 3600, r / 60 % 60, r % 60));
            etiqueta.setText("horas · min · seg");
        } else {
            boolean hoy = Cuenta.esHoy(ahora);
            dias.setText(hoy ? "¡Hoy!" : "Juntos");
            unidad.setText(hoy ? "es el día" : "otra vez");
            reloj.setText("");
            etiqueta.setText("");
        }

        float avance = Cuenta.avance(ahora);
        barra.setProgress(Math.round(avance * 1000));
        pct.setText(Cuenta.contando(ahora) ? Cuenta.porcentaje(ahora) + "% del camino" : "Llegamos");
        if (avance != avanceMostrado) {
            avanceMostrado = avance;
            ruta.setImageBitmap(Cuenta.ruta(avance, 900));
        }
        int f = Cuenta.foto(ahora);
        if (f != fotoMostrada) {
            fotoMostrada = f;
            foto.setImageBitmap(Cuenta.fotoEnMarco(this, f, 1000));
            foto.setAlpha(0f);
            foto.animate().alpha(1f).setDuration(700).start();
            lugar.setText(Cuenta.LUGARES[f]);
        }
    }
}
