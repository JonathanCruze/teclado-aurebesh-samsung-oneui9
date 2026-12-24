package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Marcador de pagina del paginador: una pastilla con dos puntos, relleno el de la pagina en la que se esta. Se
 * queda fijo arriba a la derecha mientras las paginas se deslizan por debajo, y tocarlo cambia de pagina (la
 * alternativa al gesto, con su descripcion para lectores de pantalla).
 *
 * <p>Mientras el juego no se ha visitado nunca, el segundo punto llama la atencion: va en el color de acento, da un
 * pequeno bote y suelta un anillo que crece y se desvanece (el "ping"). Son {@link #CICLOS} llamadas por cada vez
 * que se abre la app y despues se queda quieto, con su color; tras la primera visita al juego ya no vuelve a
 * moverse. Con las animaciones del sistema apagadas no hay ni bote ni anillo.
 */
final class JuegoMarcador extends View {

    /** Ancho que las barras superiores del juego dejan libre a la derecha para el marcador, en dp. */
    static final int RESERVA_DP = 76;
    /** Llamadas (bote y anillo) por cada apertura de la app. */
    static final int CICLOS = 8;
    private static final long CICLO_MS = 2400;
    /** Lo que tarda en empezar el latido desde que se pide, en ms. */
    static final long ESPERA_MS = 900;

    private JuegoUi ui;
    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pastilla = new RectF();
    private float pos;                  // 0 = pagina principal, 1 = juego; valores intermedios mientras se arrastra
    private boolean aviso;              // el juego no se ha visitado: el segundo punto va en acento
    private ValueAnimator latido;
    private float fase = -1f;           // 0..1 dentro de una llamada; -1 = quieto
    private boolean detenido;           // la app no esta delante: el latido espera donde iba
    private final Handler reloj = new Handler(Looper.getMainLooper());

    JuegoMarcador(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
        setClickable(true);
        setFocusable(true);
        setBackground(ui.onda(0x00000000, ui.px(24)));
        JuegoUi.comoBoton(this);
    }

    // Lo que la pastilla queda por debajo del centro de la zona tactil, en px
    private int baja;

    /**
     * La zona tactil sube esos px y la pastilla se queda donde estaba: con poco alto (un telefono apaisado) lo que el
     * marcador tiene justo debajo es una carta de la mano, y su zona se quedaba con la esquina.
     */
    void subirZona(int px) {
        if (baja == px) return;
        baja = px;
        requestLayout();
        invalidate();
    }

    /** Lo que ha subido la zona tactil, en px. */
    int zonaSubida() { return baja; }

    /** Pinta con los colores de esa paleta: la de la app o, con el modo chill a la vista, la del juego. */
    void tema(JuegoUi otra) {
        if (otra == null || otra == ui) return;
        ui = otra;
        setBackground(ui.onda(0x00000000, ui.px(24)));
        invalidate();
    }

    /** Posicion del paginador, de 0 (principal) a 1 (juego). */
    void posicion(float p) {
        if (pos == p) return;
        pos = p;
        invalidate();
    }

    /**
     * Enciende o apaga el aviso de "aqui hay algo": con {@code animar}, ademas del color, el bote y el anillo
     * durante {@link #CICLOS} llamadas (si el sistema tiene las animaciones encendidas).
     */
    void avisar(boolean si, boolean animar) {
        aviso = si;
        reloj.removeCallbacks(empezarLatido);
        if (latido != null) {
            latido.cancel();
            latido = null;
        }
        fase = -1f;
        // El latido no arranca en el acto sino un momento despues de abrir la app, cuando la pantalla ya esta puesta
        if (si && animar && JuegoUi.animaciones()) reloj.postDelayed(empezarLatido, ESPERA_MS);
        invalidate();
    }

    private final Runnable empezarLatido = new Runnable() {
        @Override public void run() {
            if (!aviso || latido != null || !JuegoUi.animaciones()) return;
            final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(CICLO_MS);
            a.setRepeatCount(CICLOS - 1);
            a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator v) {
                    fase = (Float) v.getAnimatedValue();
                    invalidate();
                }
            });
            a.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator v) {
                    fase = -1f;
                    if (latido == v) latido = null;
                    invalidate();
                }
            });
            latido = a;
            a.start();
            if (detenido) a.pause();
        }
    };

    /**
     * La app pasa a segundo plano o vuelve: el latido no corre sin nadie mirando; se detiene donde iba y sigue al
     * volver.
     */
    void enSegundoPlano(boolean si) {
        detenido = si;
        if (latido == null) return;
        if (si) latido.pause();
        else latido.resume();
    }

    /** True si el segundo punto esta marcado como novedad (el juego no se ha visitado). */
    boolean avisando() { return aviso; }

    /** True mientras el bote y el anillo estan en marcha (aunque esten detenidos con la app en segundo plano). */
    boolean latiendo() { return latido != null; }

    /** True si el bote y el anillo se estan moviendo ahora mismo. */
    boolean moviendose() { return latido != null && !latido.isPaused(); }

    @Override
    protected void onDetachedFromWindow() {
        reloj.removeCallbacks(empezarLatido);
        if (latido != null) latido.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(ui.px(64), ui.px(48));
    }

    /** La pastilla que se dibuja (48 x 26 dp, centrada en la zona tactil), en px de la vista. */
    RectF rectPastilla() {
        float k = ui.dp;
        float cx = getWidth() / 2f, cy = getHeight() / 2f + baja;
        return new RectF(cx - 24 * k, cy - 13 * k, cx + 24 * k, cy + 13 * k);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float k = ui.dp;
        float cx = getWidth() / 2f, cy = getHeight() / 2f + baja;
        // Pastilla: una superficie apenas mas clara u oscura que el fondo, para que se lea como un control
        pastilla.set(rectPastilla());
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(AppPalette.blend(ui.fondo, ui.tinta, 0.10f));
        cv.drawRoundRect(pastilla, 13 * k, 13 * k, pincel);

        int apagado = AppPalette.toward(AppPalette.blend(ui.fondo, ui.tinta, 0.42f), ui.tinta, 3.0, ui.fondo);
        float separacion = 9 * k;
        for (int i = 0; i < 2; i++) {
            float activo = Math.max(0f, 1f - Math.abs(pos - i));
            float x = cx + (i == 0 ? -separacion : separacion);
            float y = cy;
            float radio = (3.6f + 1.4f * activo) * k;
            int color = AppPalette.blend(apagado, ui.tinta, activo);
            if (i == 1 && aviso) {
                color = ui.acentoFondo;
                radio = Math.max(radio, 4.4f * k);
                if (fase >= 0f) {
                    // Anillo que crece y se desvanece durante la primera mitad de la llamada
                    float t = Math.min(1f, fase / 0.5f);
                    if (t < 1f) {
                        pincel.setStyle(Paint.Style.STROKE);
                        pincel.setStrokeWidth(1.6f * k);
                        pincel.setColor(AppPalette.alpha(ui.acentoFondo, Math.round(220 * (1f - t))));
                        cv.drawCircle(x, y, (5f + (baja > 0 ? 8f : 13f) * t) * k, pincel);
                        pincel.setStyle(Paint.Style.FILL);
                    }
                    // Bote: dos saltos cortos hacia arriba, el segundo mas bajo
                    float b = fase / 0.42f;
                    if (b < 1f) {
                        float alto = b < 0.6f ? (float) Math.sin(Math.PI * b / 0.6f) : 0.45f * (float) Math.sin(Math.PI * (b - 0.6f) / 0.4f);
                        y -= 5.5f * k * alto;
                    }
                }
            }
            pincel.setStyle(Paint.Style.FILL);
            pincel.setColor(color);
            cv.drawCircle(x, y, radio, pincel);
        }
    }
}
