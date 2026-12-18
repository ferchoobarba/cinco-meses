package com.cincomeses.proxima;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
    private static final int ELEGIR_FOTOS = 7, ELEGIR_FOTO_NOTA = 8, PERMISO_AVISOS = 9, COLUMNAS = 3;
    private static final long REVISAR_BUZON = 20_000;
    private static final long CAMBIO_FOTO = 7000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService fondo = Executors.newSingleThreadExecutor();
    private final Map<String, Bitmap> miniaturas = new HashMap<>();

    private static final String[] MENSAJES = {
            "Un día menos para volver a estar a tu ladito.",
            "Cada amanecer me acerca un poquito más a ti.",
            "La distancia es solo el tiempo que falta para abrazarte.",
            "Hoy también te pensé. Mañana, también.",
            "Contando días, guardando besos.",
            "Lo mejor de esperar es saber que eres tú.",
            "Del Llano a la Sierra, mi corazón ya conoce el camino.",
            "Falta menos que ayer, y eso ya es una alegría.",
            "Te extraño en cada hora que este reloj descuenta.",
            "Pronto la próxima función, y tú en primera fila.",
            "Ningún kilómetro es más grande que lo que siento.",
            "Ya casi, Chinina. Ya casi.",
    };
    private static final PathInterpolator SUAVE = new PathInterpolator(0.2f, 0f, 0f, 1f);

    private TextView dias, unidad, etiqueta, pct, frase, nota, cuantas, mensaje, titulo, lejos, km, latidos;
    private ImageView fotoA, fotoB;
    private FrameLayout marco;
    private RelojView reloj;
    private RutaView ruta;
    private BarraView barra;
    private CieloView cielo;
    private ValueAnimator flotar, brillo;

    // Nuestras notas
    private View notaNueva, sinEnlace, conEnlace;
    private ImageView notaNuevaImg, fotoNotaVista;
    private TextView notaNuevaDe, notaNuevaCuando, estadoEnlace, codigoInfo, quitarFoto;
    private EditText miNombre, textoNota;
    private LinearLayout historial;
    private TextView[] chips;
    private Button enviarNota;
    private Bitmap fotoParaNota;
    private String dura = Notas.DIA, notaMostrada;
    private boolean enviando, visible;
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
    private final Runnable buzon = new Runnable() {
        @Override public void run() {
            if (Enlace.conectado(MainActivity.this)) fondo.execute(() -> {
                int nuevas = Notas.sincronizar(MainActivity.this);
                handler.post(() -> {
                    if (isDestroyed()) return;
                    pintarNotas();
                    if (nuevas > 0) { recargar(actual); scroll.smoothScrollTo(0, 0); }
                });
            });
            handler.postDelayed(this, REVISAR_BUZON);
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
        float dp = getResources().getDisplayMetrics().density;
        dias = findViewById(R.id.dias);
        unidad = findViewById(R.id.unidad);
        reloj = findViewById(R.id.reloj);
        etiqueta = findViewById(R.id.etiqueta);
        pct = findViewById(R.id.pct);
        frase = findViewById(R.id.frase);
        nota = findViewById(R.id.nota);
        cuantas = findViewById(R.id.cuantas);
        mensaje = findViewById(R.id.mensaje);
        titulo = findViewById(R.id.titulo);
        lejos = findViewById(R.id.lejos);
        km = findViewById(R.id.km);
        latidos = findViewById(R.id.latidos);
        fotoA = findViewById(R.id.fotoA);
        fotoB = findViewById(R.id.fotoB);
        marco = findViewById(R.id.marco);
        ruta = findViewById(R.id.ruta);
        barra = findViewById(R.id.barra);
        cielo = findViewById(R.id.cielo);
        galeria = findViewById(R.id.galeria);
        scroll = findViewById(R.id.scroll);
        momento = findViewById(R.id.momento);
        findViewById(R.id.tarjeta).setBackground(new BrilloBorde(dp));
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> cielo.desplazar(y));

        View agregar = findViewById(R.id.agregar), agregarFotos = findViewById(R.id.agregarFotos);
        agregar.setOnClickListener(b -> agregarWidget());
        agregarFotos.setOnClickListener(b -> elegirFotos());
        presionable(agregar);
        presionable(agregarFotos);
        prepararDeslizar();

        prepararNotas();

        long ahora = System.currentTimeMillis();
        mensaje.setText(MENSAJES[(int) Math.floorMod(Cuenta.dias(ahora), (long) MENSAJES.length)]);
        brillar();
        entrar();
        contarHaciaArriba();
        recargar(-1);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ProximaWidget.actualizar(this);
        ruta.volarHasta(Cuenta.avance(System.currentTimeMillis()));
        if (flotar != null) flotar.resume();
        if (brillo != null) brillo.resume();
        handler.post(tic);
        handler.postDelayed(pasar, CAMBIO_FOTO);
        visible = true;
        NotasJob.programar(this);
        pintarNotas();
        handler.post(buzon);
        if (getIntent().getBooleanExtra("notas", false)) {
            getIntent().removeExtra("notas");
            handler.postDelayed(() -> scroll.smoothScrollTo(0, 0), 400);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tic);
        handler.removeCallbacks(pasar);
        handler.removeCallbacks(buzon);
        visible = false;
        if (flotar != null) flotar.pause();
        if (brillo != null) brillo.pause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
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
            if (!subiendo) {
                dias.setText(String.valueOf(d));
                lejos.setText(String.valueOf(Math.max(0, Math.floorDiv(ahora - Cuenta.SALIDA, Cuenta.DIA))));
                latidos.setText(latidos(ahora));
            }
            unidad.setText(d == 1 ? "día para verte" : "días para verte");
            reloj.setVisibility(View.VISIBLE);
            reloj.poner(String.format(Locale.ROOT, "%02d : %02d : %02d", r / 3600, r / 60 % 60, r % 60));
            etiqueta.setText("horas · min · seg");
            pct.setText(Cuenta.porcentaje(ahora) + "% del camino");
        } else {
            boolean hoy = Cuenta.esHoy(ahora);
            dias.setText(hoy ? "¡Hoy!" : "Juntos");
            unidad.setText(hoy ? "es el día" : "otra vez");
            reloj.setVisibility(View.GONE);
            etiqueta.setText("");
            pct.setText("Llegamos");
            latidos.setText("0");
        }
        barra.llenarHasta(Cuenta.avance(ahora));
    }

    /** Latidos que faltan, a unos 75 por minuto: «5,1 M». */
    private static String latidos(long ahora) {
        double l = Math.max(0, Cuenta.META - ahora) / 1000.0 * 75 / 60;
        return l >= 1_000_000 ? String.format(new Locale("es"), "%.1f M", l / 1_000_000) : String.format(new Locale("es"), "%,d", (long) l);
    }

    /** Al abrir, los números suben desde cero; al terminar, los días dan un saltito. */
    private void contarHaciaArriba() {
        long ahora = System.currentTimeMillis();
        if (!Cuenta.contando(ahora)) return;
        final int d = (int) Cuenta.dias(ahora), fuera = (int) Math.max(0, Math.floorDiv(ahora - Cuenta.SALIDA, Cuenta.DIA));
        final double l = Math.max(0, Cuenta.META - ahora) / 1000.0 * 75 / 60;
        subiendo = true;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(1900);
        a.setStartDelay(350);
        a.setInterpolator(new DecelerateInterpolator(2.4f));
        a.addUpdateListener(v -> {
            float k = (float) v.getAnimatedValue();
            dias.setText(String.valueOf(Math.round(d * k)));
            lejos.setText(String.valueOf(Math.round(fuera * k)));
            km.setText(String.format(new Locale("es"), "%,d", Math.round(2824 * k)));
            latidos.setText(String.format(new Locale("es"), "%.1f M", l * k / 1_000_000));
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) {
                subiendo = false;
                pintar();
                dias.setScaleX(1.12f); dias.setScaleY(1.12f);
                dias.animate().scaleX(1f).scaleY(1f).setDuration(700).setInterpolator(new OvershootInterpolator(3f)).start();
            }
        });
        a.start();
    }

    // ── Animaciones de la pantalla ──
    /** Un brillo de oro que cruza el título cada pocos segundos. */
    private void brillar() {
        brillo = ValueAnimator.ofFloat(-1f, 2.2f);
        brillo.setDuration(4200);
        brillo.setRepeatCount(ValueAnimator.INFINITE);
        brillo.setInterpolator(new android.view.animation.LinearInterpolator());
        Matrix m = new Matrix();
        brillo.addUpdateListener(v -> {
            float w = titulo.getWidth();
            if (w == 0) return;
            if (titulo.getPaint().getShader() == null) {
                titulo.getPaint().setShader(new LinearGradient(0, 0, w * 0.45f, 0,
                        new int[] { Cuenta.CREMA, 0xFFF4DA9A, 0xFFFFF8EA, 0xFFF4DA9A, Cuenta.CREMA }, new float[] { 0f, 0.35f, 0.5f, 0.65f, 1f }, Shader.TileMode.CLAMP));
            }
            m.setTranslate(w * (float) v.getAnimatedValue() - w * 0.45f, 0);
            titulo.getPaint().getShader().setLocalMatrix(m);
            titulo.invalidate();
        });
        brillo.start();
    }

    private void entrar() {
        ViewGroup c = findViewById(R.id.contenido);
        for (int i = 0; i < c.getChildCount(); i++) {
            View v = c.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(60f);
            v.setScaleX(0.97f);
            v.setScaleY(0.97f);
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(110L * Math.min(i, 6)).setDuration(900)
                    .setInterpolator(SUAVE).start();
        }
    }

    /** Al tocar, se hunde un poquito y vuelve con un rebote. */
    private void presionable(View v) {
        v.setOnTouchListener((x, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(120).setInterpolator(SUAVE).start();
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)
                x.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(new OvershootInterpolator(3f)).start();
            return false;
        });
    }

    /** La polaroid flota despacio, como si estuviera colgada; se toca o se desliza para cambiarla. */
    private void prepararDeslizar() {
        float dp = getResources().getDisplayMetrics().density;
        flotar = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        flotar.setDuration(6000);
        flotar.setRepeatCount(ValueAnimator.INFINITE);
        flotar.setInterpolator(new android.view.animation.LinearInterpolator());
        flotar.addUpdateListener(v -> {
            float t = (float) v.getAnimatedValue();
            marco.setTranslationY((float) Math.sin(t) * 4 * dp);
            marco.setRotation((float) Math.sin(t + 1) * 0.7f);
        });
        flotar.start();

        GestureDetector gestos = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { siguiente(1); return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy) || Math.abs(vx) < 300) return false;
                siguiente(vx < 0 ? 1 : -1);
                return true;
            }
        });
        marco.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(false);
            return gestos.onTouchEvent(e);
        });
    }

    private void siguiente(int paso) {
        if (fotos.isEmpty()) return;
        reiniciarPase();
        mostrar(Math.floorMod(actual + paso, fotos.size()), paso);
    }

    // ── La foto del momento ──
    private void mostrar(int i) { mostrar(i, 1); }

    /**
     * Cambia la polaroid: la que se va sale hacia un lado y se desvanece; la nueva entra girando
     * desde el otro lado y se asienta con un rebote suave. El marco se ajusta a su forma.
     */
    private void mostrar(int i, int sentido) {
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
                float dp = getResources().getDisplayMetrics().density;
                ImageView sale = fotoA.getAlpha() >= fotoB.getAlpha() ? fotoA : fotoB, entra = sale == fotoA ? fotoB : fotoA;
                boolean primera = sale.getDrawable() == null;

                int ancho = marco.getWidth() > 0 ? marco.getWidth() : getResources().getDisplayMetrics().widthPixels - Math.round(44 * dp);
                int alto = Math.min(Math.round(ancho * b.getHeight() / (float) b.getWidth()), Math.round(getResources().getDisplayMetrics().heightPixels * 0.62f));
                ValueAnimator h = ValueAnimator.ofInt(marco.getHeight() > 0 ? marco.getHeight() : alto, alto);
                h.setDuration(primera ? 0 : 650);
                h.setInterpolator(SUAVE);
                h.addUpdateListener(v -> { marco.getLayoutParams().height = (int) v.getAnimatedValue(); marco.requestLayout(); });
                h.start();

                sale.animate().cancel();
                sale.animate().alpha(0f).translationX(-sentido * 70 * dp).rotation(-sentido * 8).scaleX(0.9f).scaleY(0.9f)
                        .setDuration(420).setInterpolator(SUAVE).start();

                entra.animate().cancel();
                entra.setImageBitmap(b);
                entra.bringToFront();
                entra.setAlpha(0f);
                entra.setTranslationX(sentido * 90 * dp);
                entra.setTranslationY(primera ? 30 * dp : 0);
                entra.setRotation(sentido * 10);
                entra.setScaleX(0.86f);
                entra.setScaleY(0.86f);
                entra.animate().alpha(1f).translationX(0f).translationY(0f).rotation(0f).scaleX(1f).scaleY(1f)
                        .setStartDelay(primera ? 500 : 120).setDuration(900).setInterpolator(new OvershootInterpolator(1.1f)).start();
                marco.setContentDescription("Foto: " + f.nota + ". Toca o desliza para cambiarla");

                frase.animate().cancel();
                nota.animate().cancel();
                frase.animate().alpha(0f).translationY(-8 * dp).setDuration(240).withEndAction(() -> {
                    frase.setText("“" + f.frase + "”");
                    nota.setText("— " + f.nota + " —");
                    frase.setTranslationY(14 * dp);
                    nota.setAlpha(0f);
                    frase.animate().alpha(1f).translationY(0f).setDuration(800).setInterpolator(SUAVE).start();
                    nota.animate().alpha(1f).setStartDelay(250).setDuration(800).start();
                }).start();
            });
        });
    }

    private void reiniciarPase() {
        handler.removeCallbacks(pasar);
        handler.postDelayed(pasar, CAMBIO_FOTO * 2);
    }

    // ── Nuestras notas ──
    private void prepararNotas() {
        notaNueva = findViewById(R.id.notaNueva);
        notaNuevaImg = findViewById(R.id.notaNuevaImg);
        notaNuevaDe = findViewById(R.id.notaNuevaDe);
        notaNuevaCuando = findViewById(R.id.notaNuevaCuando);
        estadoEnlace = findViewById(R.id.estadoEnlace);
        sinEnlace = findViewById(R.id.sinEnlace);
        conEnlace = findViewById(R.id.conEnlace);
        miNombre = findViewById(R.id.miNombre);
        textoNota = findViewById(R.id.textoNota);
        fotoNotaVista = findViewById(R.id.fotoNotaVista);
        quitarFoto = findViewById(R.id.quitarFoto);
        historial = findViewById(R.id.historial);
        codigoInfo = findViewById(R.id.codigoInfo);
        enviarNota = findViewById(R.id.enviarNota);
        chips = new TextView[] { findViewById(R.id.duraHora), findViewById(R.id.duraDia), findViewById(R.id.duraVista) };
        String[] duras = { Notas.HORA, Notas.DIA, Notas.VISTA };
        for (int i = 0; i < chips.length; i++) {
            final String d = duras[i];
            chips[i].setOnClickListener(v -> { dura = d; marcarChips(); });
            presionable(chips[i]);
        }
        marcarChips();
        fotoNotaVista.setClipToOutline(true);
        miNombre.setText(Enlace.miNombre(this));

        View crear = findViewById(R.id.crearCodigo), usar = findViewById(R.id.usarCodigo), foto = findViewById(R.id.fotoNota);
        crear.setOnClickListener(v -> crearCodigo());
        usar.setOnClickListener(v -> usarCodigo());
        foto.setOnClickListener(v -> elegirFotoNota());
        enviarNota.setOnClickListener(v -> enviarNota());
        View.OnClickListener quitar = v -> ponerFotoNota(null);
        quitarFoto.setOnClickListener(quitar);
        fotoNotaVista.setOnClickListener(quitar);
        for (View v : new View[] { crear, usar, foto, enviarNota }) presionable(v);
        codigoInfo.setOnClickListener(v -> compartirCodigo(Enlace.codigo(this)));
        codigoInfo.setOnLongClickListener(v -> { desconectar(); return true; });
        Notas.crearCanal(this);
    }

    private void marcarChips() {
        String[] duras = { Notas.HORA, Notas.DIA, Notas.VISTA };
        for (int i = 0; i < chips.length; i++) {
            boolean si = duras[i].equals(dura);
            chips[i].setSelected(si);
            chips[i].setTextColor(si ? Cuenta.ORO : 0xFFD9C6AE);
        }
    }

    private String nombreEscrito() {
        String n = miNombre.getText().toString().trim();
        if (n.isEmpty()) {
            miNombre.requestFocus();
            miNombre.animate().translationX(18).setDuration(60).withEndAction(() ->
                    miNombre.animate().translationX(0).setDuration(400).setInterpolator(new OvershootInterpolator(6f)).start()).start();
            Toast.makeText(this, "Primero escribe tu nombre ♥", Toast.LENGTH_SHORT).show();
            return null;
        }
        return n;
    }

    private void crearCodigo() {
        String nombre = nombreEscrito();
        if (nombre == null) return;
        String codigo = Enlace.nuevoCodigo();
        Enlace.conectar(this, codigo, nombre);
        conectado();
        TextView t = new TextView(this);
        t.setText(codigo);
        t.setTextSize(28);
        t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD));
        t.setTextColor(Cuenta.ORO);
        t.setLetterSpacing(0.08f);
        t.setGravity(android.view.Gravity.CENTER);
        t.setTextIsSelectable(true);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        t.setPadding(pad, pad, pad, pad / 2);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Su código de pareja")
                .setMessage("Envíaselo a tu amor. En su app, en «Nuestras notas», toca «Ya tengo un código» y lo escribe. Guárdenlo solo entre ustedes.")
                .setView(t)
                .setPositiveButton("Compartir", (d, w) -> compartirCodigo(codigo))
                .setNegativeButton("Listo", null)
                .show();
    }

    private void compartirCodigo(String codigo) {
        if (codigo == null) return;
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "♥ Nuestro código para «Un día menos»: " + codigo + "\nÁbrela, ve a «Nuestras notas» → «Ya tengo un código» y escríbelo.");
        startActivity(Intent.createChooser(i, "Enviar el código"));
    }

    private void usarCodigo() {
        String nombre = nombreEscrito();
        if (nombre == null) return;
        EditText campo = new EditText(this);
        campo.setHint("XXXX-XXXX-XXXX");
        campo.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        campo.setTextSize(22);
        campo.setGravity(android.view.Gravity.CENTER);
        FrameLayout caja = new FrameLayout(this);
        int pad = Math.round(22 * getResources().getDisplayMetrics().density);
        caja.setPadding(pad, pad / 2, pad, 0);
        caja.addView(campo);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Escribe su código")
                .setMessage("El que te mandó tu amor desde su app.")
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Conectar ♥", (d, w) -> {
                    String codigo = Enlace.limpiar(campo.getText().toString());
                    if (codigo == null) { Toast.makeText(this, "El código tiene 12 letras y números", Toast.LENGTH_LONG).show(); return; }
                    Enlace.conectar(this, codigo, nombre);
                    Notas.saludar(this);
                    conectado();
                    Toast.makeText(this, "¡Conectados! ♥", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void conectado() {
        NotasJob.programar(this);
        pedirPermisoAvisos();
        pintarNotas();
        handler.removeCallbacks(buzon);
        handler.post(buzon);
        conEnlace.setAlpha(0f);
        conEnlace.setTranslationY(40f);
        conEnlace.animate().alpha(1f).translationY(0f).setDuration(700).setInterpolator(SUAVE).start();
    }

    private void desconectar() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("¿Desconectar?")
                .setMessage("Dejarás de recibir sus notas en este teléfono. Las que ya llegaron se quedan.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Desconectar", (d, w) -> { Enlace.desconectar(this); NotasJob.programar(this); pintarNotas(); })
                .show();
    }

    private void pedirPermisoAvisos() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { android.Manifest.permission.POST_NOTIFICATIONS }, PERMISO_AVISOS);
    }

    private void elegirFotoNota() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) i = new Intent(MediaStore.ACTION_PICK_IMAGES);
        else { i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*"); }
        startActivityForResult(i, ELEGIR_FOTO_NOTA);
    }

    private void ponerFotoNota(Bitmap b) {
        if (fotoParaNota != null && fotoParaNota != b) fotoParaNota.recycle();
        fotoParaNota = b;
        fotoNotaVista.setImageBitmap(b);
        fotoNotaVista.setVisibility(b == null ? View.GONE : View.VISIBLE);
        quitarFoto.setVisibility(b == null ? View.GONE : View.VISIBLE);
        if (b != null) {
            fotoNotaVista.setScaleX(0.5f); fotoNotaVista.setScaleY(0.5f);
            fotoNotaVista.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(new OvershootInterpolator(2f)).start();
        }
    }

    private void enviarNota() {
        if (enviando) return;
        String texto = textoNota.getText().toString().trim();
        if (texto.isEmpty() && fotoParaNota == null) { Toast.makeText(this, "Escribe algo o elige una foto ♥", Toast.LENGTH_SHORT).show(); return; }
        enviando = true;
        enviarNota.setText("Enviando…");
        final Bitmap foto = fotoParaNota;
        final String d = dura;
        fondo.execute(() -> {
            String error = null;
            try { Notas.enviar(this, texto, foto == null ? null : foto.copy(Bitmap.Config.ARGB_8888, false), d); }
            catch (Exception e) { error = e.getMessage() == null ? "Revisa tu internet" : e.getMessage(); }
            final String fallo = error;
            handler.post(() -> {
                enviando = false;
                enviarNota.setText("Enviar  ♥");
                if (isDestroyed()) return;
                if (fallo != null) { Toast.makeText(this, "No se pudo enviar: " + fallo, Toast.LENGTH_LONG).show(); return; }
                Toast.makeText(this, "Nota enviada ♥", Toast.LENGTH_SHORT).show();
                textoNota.setText("");
                ponerFotoNota(null);
                if (foto != null) { miniaturas.clear(); recargar(actual); }
                enviarNota.setScaleX(1.08f); enviarNota.setScaleY(1.08f);
                enviarNota.animate().scaleX(1f).scaleY(1f).setDuration(600).setInterpolator(new OvershootInterpolator(4f)).start();
                pintarNotas();
            });
        });
    }

    /** Actualiza todo lo de las notas: si están conectados, la nota recibida arriba y el historial. */
    private void pintarNotas() {
        boolean con = Enlace.conectado(this);
        sinEnlace.setVisibility(con ? View.GONE : View.VISIBLE);
        conEnlace.setVisibility(con ? View.VISIBLE : View.GONE);
        String pareja = Enlace.suNombre(this);
        estadoEnlace.setText(con ? (pareja.isEmpty() ? "esperando a tu amor…" : "con " + pareja + " ♥") : "sin conectar");
        if (con) codigoInfo.setText("Código " + Enlace.codigo(this) + " · toca para compartirlo · mantén presionado para desconectar");

        List<Notas.Nota> todas = Notas.todas(this);
        Notas.Nota arriba = null;
        long ahora = System.currentTimeMillis();
        for (Notas.Nota n : todas) if (!n.mia && (n.vigente(ahora) || !n.vista)) { arriba = n; break; }
        if (arriba == null) {
            notaNueva.setVisibility(View.GONE);
            notaMostrada = null;
        } else if (!arriba.id.equals(notaMostrada)) {
            final Notas.Nota n = arriba;
            notaMostrada = n.id;
            notaNuevaDe.setText(("💌  " + n.deQuien() + " te dejó una nota").toUpperCase());
            notaNuevaCuando.setText(cuando(n.ts));
            fondo.execute(() -> {
                Bitmap b = Cuenta.nota(this, n, 1000, -1.5f);
                handler.post(() -> {
                    if (isDestroyed()) return;
                    notaNuevaImg.setImageBitmap(b);
                    notaNueva.setVisibility(View.VISIBLE);
                    notaNueva.setAlpha(0f);
                    notaNueva.setScaleX(0.85f); notaNueva.setScaleY(0.85f);
                    notaNueva.setRotation(-4f);
                    notaNueva.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f).setDuration(900)
                            .setInterpolator(new OvershootInterpolator(1.4f)).start();
                });
            });
        }
        if (visible && arriba != null) fondo.execute(() -> Notas.marcarVistas(this));

        historial.removeAllViews();
        if (!con) return;
        float dp = getResources().getDisplayMetrics().density;
        int cuantas = 0;
        for (Notas.Nota n : todas) {
            if (++cuantas > 20) break;
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(android.view.Gravity.CENTER_VERTICAL);
            fila.setBackgroundResource(R.drawable.tarjeta);
            int p = Math.round(12 * dp);
            fila.setPadding(p, p, p, p);
            if (n.foto != null && n.archivo(this).exists()) {
                ImageView m = new ImageView(this);
                m.setScaleType(ImageView.ScaleType.CENTER_CROP);
                m.setBackgroundResource(R.drawable.miniatura);
                m.setClipToOutline(true);
                m.setImageBitmap(Fotos.cargar(this, new Fotos.Foto(0, n.archivo(this), "", ""), 160));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(46 * dp), Math.round(46 * dp));
                lp.rightMargin = p;
                fila.addView(m, lp);
            }
            LinearLayout textos = new LinearLayout(this);
            textos.setOrientation(LinearLayout.VERTICAL);
            TextView a = new TextView(this);
            a.setText((n.mia ? "Tú" : n.deQuien()) + "  ·  " + cuando(n.ts) + (n.mia ? (n.vista ? "  ·  Vista ♥" : "  ·  Enviada") : ""));
            a.setTextColor(n.mia ? 0xFFD9C6AE : Cuenta.ORO);
            a.setTextSize(12);
            a.setTypeface(android.graphics.Typeface.SERIF);
            TextView b = new TextView(this);
            b.setText(n.texto.isEmpty() ? "📷 Una foto" : n.texto);
            b.setTextColor(Cuenta.CREMA);
            b.setTextSize(15);
            b.setMaxLines(2);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC));
            textos.addView(a);
            textos.addView(b);
            fila.addView(textos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * dp);
            historial.addView(fila, lp);
            presionable(fila);
            fila.setOnClickListener(v -> verNota(n));
        }
    }

    private void verNota(Notas.Nota n) {
        fondo.execute(() -> {
            Bitmap b = Cuenta.nota(this, n, 1000, 0f);
            handler.post(() -> {
                if (isDestroyed()) return;
                ImageView v = new ImageView(this);
                v.setAdjustViewBounds(true);
                v.setImageBitmap(b);
                int p = Math.round(12 * getResources().getDisplayMetrics().density);
                v.setPadding(p, p, p, p);
                new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setView(v).setPositiveButton("♥", null).show();
            });
        });
    }

    private static String cuando(long ts) {
        long m = (System.currentTimeMillis() - ts) / 60_000;
        if (m < 1) return "ahora";
        if (m < 60) return "hace " + m + " min";
        if (m < 24 * 60) return "hace " + (m / 60) + " h";
        return new java.text.SimpleDateFormat("d MMM, HH:mm", new Locale("es")).format(new java.util.Date(ts));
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
            presionable(m);
            m.setOnClickListener(v -> {
                reiniciarPase();
                mostrar(indice, indice >= actual ? 1 : -1);
                scroll.smoothScrollTo(0, momento.getTop() - Math.round(16 * getResources().getDisplayMetrics().density));
            });
            if (f.agregada()) m.setOnLongClickListener(v -> { quitar(f); return true; });
            Bitmap ya = miniaturas.get(f.clave());
            if (ya != null) m.setImageBitmap(ya);
            else fondo.execute(() -> {
                Bitmap b = Fotos.cargar(this, f, 360);
                handler.post(() -> {
                    miniaturas.put(f.clave(), b);
                    m.setAlpha(0f); m.setScaleX(0.8f); m.setScaleY(0.8f);
                    m.setImageBitmap(b);
                    m.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(40L * (indice % 12)).setDuration(600)
                            .setInterpolator(new OvershootInterpolator(1.6f)).start();
                });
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
        if (pedido == ELEGIR_FOTO_NOTA && resultado == RESULT_OK && datos != null && datos.getData() != null) {
            Uri uri = datos.getData();
            fondo.execute(() -> {
                try {
                    Bitmap b = Fotos.leer(this, uri, 1280);
                    handler.post(() -> { if (!isDestroyed()) ponerFotoNota(b); });
                } catch (Exception e) {
                    handler.post(() -> Toast.makeText(this, "No se pudo abrir la foto", Toast.LENGTH_SHORT).show());
                }
            });
            return;
        }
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
