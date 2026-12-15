package com.cincomeses.proxima;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Una sola pantalla: la cuenta en vivo, la ruta con el avión, la foto del momento con su frase y nuestras fotos. */
public class MainActivity extends Activity {
    private static final int ELEGIR_FOTOS = 7, COLUMNAS = 3;
    private static final long CAMBIO_FOTO = 7000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService fondo = Executors.newSingleThreadExecutor();
    private final Map<String, Bitmap> miniaturas = new HashMap<>();

    private TextView dias, unidad, reloj, etiqueta, pct, frase, nota, cuantas;
    private ImageView foto;
    private RutaView ruta;
    private ProgressBar barra;
    private LinearLayout galeria;
    private ScrollView scroll;
    private View momento;

    private List<Fotos.Foto> fotos = new ArrayList<>();
    private int actual = -1;
    private boolean subiendo = false;

    private final Runnable tic = new Runnable() {
        @Override public void run() {
            pintar();
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };
    private final Runnable pasar = new Runnable() {
        @Override public void run() {
            if (!fotos.isEmpty()) mostrar((actual + 1) % fotos.size());
            handler.postDelayed(this, CAMBIO_FOTO);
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
        frase = findViewById(R.id.frase);
        nota = findViewById(R.id.nota);
        cuantas = findViewById(R.id.cuantas);
        foto = findViewById(R.id.foto);
        ruta = findViewById(R.id.ruta);
        barra = findViewById(R.id.barra);
        galeria = findViewById(R.id.galeria);
        scroll = findViewById(R.id.scroll);
        momento = findViewById(R.id.momento);
        barra.setProgressBackgroundTintList(ColorStateList.valueOf(0x40D4AD62));

        findViewById(R.id.agregar).setOnClickListener(b -> agregarWidget());
        findViewById(R.id.agregarFotos).setOnClickListener(b -> elegirFotos());
        foto.setOnClickListener(b -> { if (!fotos.isEmpty()) { reiniciarPase(); mostrar((actual + 1) % fotos.size()); } });

        latir(findViewById(R.id.corazon));
        entrar();
        contarHaciaArriba();
        recargar(-1);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ProximaWidget.actualizar(this);
        ruta.volarHasta(Cuenta.avance(System.currentTimeMillis()));
        handler.post(tic);
        handler.postDelayed(pasar, CAMBIO_FOTO);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tic);
        handler.removeCallbacks(pasar);
    }

    @Override
    protected void onDestroy() {
        fondo.shutdown();
        super.onDestroy();
    }

    // ── La cuenta ──
    private void pintar() {
        long ahora = System.currentTimeMillis();
        if (Cuenta.contando(ahora)) {
            long d = Cuenta.dias(ahora), r = Cuenta.resto(ahora) / 1000;
            if (!subiendo) dias.setText(String.valueOf(d));
            unidad.setText(d == 1 ? "día para verte" : "días para verte");
            reloj.setText(String.format(Locale.ROOT, "%02d : %02d : %02d", r / 3600, r / 60 % 60, r % 60));
            etiqueta.setText("horas · min · seg");
            pct.setText(Cuenta.porcentaje(ahora) + "% del camino");
        } else {
            boolean hoy = Cuenta.esHoy(ahora);
            dias.setText(hoy ? "¡Hoy!" : "Juntos");
            unidad.setText(hoy ? "es el día" : "otra vez");
            reloj.setText("");
            etiqueta.setText("");
            pct.setText("Llegamos");
        }
        barra.setProgress(Math.round(Cuenta.avance(ahora) * 1000));
    }

    /** Al abrir, los días suben desde cero hasta el número de hoy. */
    private void contarHaciaArriba() {
        long ahora = System.currentTimeMillis();
        if (!Cuenta.contando(ahora)) return;
        int d = (int) Cuenta.dias(ahora);
        subiendo = true;
        ValueAnimator a = ValueAnimator.ofInt(0, d);
        a.setDuration(1600);
        a.setStartDelay(300);
        a.setInterpolator(new DecelerateInterpolator(2.2f));
        a.addUpdateListener(v -> dias.setText(String.valueOf(v.getAnimatedValue())));
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { subiendo = false; pintar(); }
        });
        a.start();
    }

    // ── Animaciones de la pantalla ──
    private void latir(View corazon) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(corazon,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.28f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.28f));
        a.setDuration(520);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setInterpolator(new DecelerateInterpolator());
        a.start();
    }

    private void entrar() {
        ViewGroup c = findViewById(R.id.contenido);
        for (int i = 0; i < c.getChildCount(); i++) {
            View v = c.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(48f);
            v.animate().alpha(1f).translationY(0f).setStartDelay(90L * Math.min(i, 6)).setDuration(700)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
        }
    }

    // ── La foto del momento ──
    private void mostrar(int i) {
        if (fotos.isEmpty()) return;
        i = Math.max(0, Math.min(i, fotos.size() - 1));
        final int indice = i;
        final Fotos.Foto f = fotos.get(i);
        actual = i;
        marcarMiniatura();
        fondo.execute(() -> {
            Bitmap b = Cuenta.polaroid(this, f, 1000, Cuenta.giroDe(indice));
            handler.post(() -> {
                if (actual != indice || isDestroyed()) return;
                foto.animate().cancel();
                foto.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(320).withEndAction(() -> {
                    foto.setImageBitmap(b);
                    foto.setContentDescription("Foto: " + f.nota);
                    foto.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).setInterpolator(new DecelerateInterpolator()).start();
                }).start();
                frase.animate().alpha(0f).setDuration(320).withEndAction(() -> {
                    frase.setText("“" + f.frase + "”");
                    nota.setText("— " + f.nota);
                    frase.animate().alpha(1f).setDuration(650).start();
                }).start();
            });
        });
    }

    private void reiniciarPase() {
        handler.removeCallbacks(pasar);
        handler.postDelayed(pasar, CAMBIO_FOTO * 2);
    }

    // ── Nuestras fotos ──
    private void recargar(int mostrarIndice) {
        fotos = Fotos.todas(this);
        int agregadas = 0;
        for (Fotos.Foto f : fotos) if (f.agregada()) agregadas++;
        cuantas.setText(fotos.size() + " fotos" + (agregadas > 0 ? " · " + agregadas + " nuevas" : ""));
        armarGaleria();
        if (mostrarIndice >= 0) mostrar(mostrarIndice);
        else mostrar(Cuenta.indiceFoto(System.currentTimeMillis(), fotos.size()));
    }

    private void armarGaleria() {
        galeria.removeAllViews();
        int ancho = getResources().getDisplayMetrics().widthPixels - galeria.getPaddingLeft() - galeria.getPaddingRight()
                - Math.round(44 * getResources().getDisplayMetrics().density);
        int espacio = Math.round(8 * getResources().getDisplayMetrics().density);
        int lado = (ancho - espacio * (COLUMNAS - 1)) / COLUMNAS;
        LinearLayout fila = null;
        for (int i = 0; i < fotos.size(); i++) {
            if (i % COLUMNAS == 0) {
                fila = new LinearLayout(this);
                fila.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, lado);
                if (i > 0) lp.topMargin = espacio;
                galeria.addView(fila, lp);
            }
            final int indice = i;
            final Fotos.Foto f = fotos.get(i);
            ImageView m = new ImageView(this);
            m.setScaleType(ImageView.ScaleType.CENTER_CROP);
            m.setBackgroundResource(R.drawable.miniatura);
            m.setClipToOutline(true);
            m.setContentDescription("Foto: " + f.nota);
            m.setTag(f.clave());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(lado, lado);
            if (i % COLUMNAS > 0) lp.leftMargin = espacio;
            fila.addView(m, lp);
            m.setOnClickListener(v -> {
                reiniciarPase();
                mostrar(indice);
                scroll.smoothScrollTo(0, momento.getTop() - Math.round(16 * getResources().getDisplayMetrics().density));
            });
            if (f.agregada()) m.setOnLongClickListener(v -> { quitar(f); return true; });
            Bitmap ya = miniaturas.get(f.clave());
            if (ya != null) m.setImageBitmap(ya);
            else fondo.execute(() -> {
                Bitmap b = Fotos.cargar(this, f, 360);
                handler.post(() -> { miniaturas.put(f.clave(), b); m.setAlpha(0f); m.setImageBitmap(b); m.animate().alpha(1f).setDuration(400).start(); });
            });
        }
        marcarMiniatura();
    }

    private void marcarMiniatura() {
        if (actual < 0 || actual >= fotos.size()) return;
        String clave = fotos.get(actual).clave();
        for (int r = 0; r < galeria.getChildCount(); r++) {
            ViewGroup fila = (ViewGroup) galeria.getChildAt(r);
            for (int k = 0; k < fila.getChildCount(); k++) {
                View m = fila.getChildAt(k);
                m.setBackgroundResource(clave.equals(m.getTag()) ? R.drawable.miniatura_activa : R.drawable.miniatura);
                m.setPadding(clave.equals(m.getTag()) ? 4 : 0, clave.equals(m.getTag()) ? 4 : 0, clave.equals(m.getTag()) ? 4 : 0, clave.equals(m.getTag()) ? 4 : 0);
            }
        }
    }

    private void quitar(Fotos.Foto f) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("¿Quitar esta foto?")
                .setMessage("Se quita de la app y del widget. La foto sigue en tu galería.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Quitar", (d, w) -> {
                    f.archivo.delete();
                    miniaturas.remove(f.clave());
                    recargar(0);
                    ProximaWidget.actualizar(this);
                })
                .show();
    }

    private void elegirFotos() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
            i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, Math.min(30, MediaStore.getPickImagesMaxLimit()));
        } else {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }
        startActivityForResult(i, ELEGIR_FOTOS);
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent datos) {
        super.onActivityResult(pedido, resultado, datos);
        if (pedido != ELEGIR_FOTOS || resultado != RESULT_OK || datos == null) return;
        List<Uri> elegidas = new ArrayList<>();
        ClipData clip = datos.getClipData();
        if (clip != null) for (int k = 0; k < clip.getItemCount(); k++) elegidas.add(clip.getItemAt(k).getUri());
        else if (datos.getData() != null) elegidas.add(datos.getData());
        if (elegidas.isEmpty()) return;
        Toast.makeText(this, "Guardando " + (elegidas.size() == 1 ? "la foto…" : elegidas.size() + " fotos…"), Toast.LENGTH_SHORT).show();
        fondo.execute(() -> {
            int bien = 0;
            for (int k = 0; k < elegidas.size(); k++) {
                try { Fotos.importar(this, elegidas.get(k), k); bien++; } catch (Exception ignorada) { }
            }
            final int listas = bien;
            handler.post(() -> {
                if (isDestroyed()) return;
                Toast.makeText(this, listas == 0 ? "No se pudo agregar la foto" : listas == 1 ? "Foto agregada ♥" : listas + " fotos agregadas ♥", Toast.LENGTH_SHORT).show();
                List<Fotos.Foto> nuevas = Fotos.todas(this);
                recargar(nuevas.size() - 1);
                reiniciarPase();
                ProximaWidget.actualizar(this);
            });
        });
    }

    private void agregarWidget() {
        AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
        if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
            mgr.requestPinAppWidget(new ComponentName(this, ProximaWidget.class), null, null);
        } else {
            Toast.makeText(this, "Mantén presionada tu pantalla de inicio → Widgets → Un día menos", Toast.LENGTH_LONG).show();
        }
    }
}
