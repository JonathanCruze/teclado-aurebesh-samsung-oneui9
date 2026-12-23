package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.Locale;

/**
 * El tanteo de la partida, a la vista entre los dos paneles de la mesa: las rondas que lleva cada uno, como puntos
 * que se van rellenando (tres por jugador: quien rellena los tres gana la partida), con su nombre al lado escrito en
 * Aurebesh. Va como van los paneles: con uno encima del otro, en dos filas ({@link #apilado}: el oponente arriba y
 * el jugador abajo, cada nombre seguido de sus puntos); con uno junto al otro, en una fila (el jugador a la
 * izquierda y el oponente a la derecha, con los puntos hacia el centro). Los puntos de cada uno se rellenan desde su
 * nombre: relleno o hueco se distinguen por la forma, no solo por el color. Al ganar una ronda, su punto nuevo se rellena con un bote y un aro que se abre
 * (sin gesto, con las animaciones del sistema apagadas).
 *
 * <p>No es un texto que narre: es un marcador. Para los lectores de pantalla lleva la frase que le ponga la mesa.
 */
final class JuegoTanteo extends View {

    /** Puntos por jugador: las rondas que hacen falta para ganar la partida. */
    static final int PUNTOS = JuegoPartida.RONDAS_PARA_GANAR;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[][] rPunto = new RectF[2][PUNTOS];
    private final RectF[] rNombre = {new RectF(), new RectF()};
    private final String[] nombre = {"", ""};
    @SuppressWarnings("unchecked")
    private final java.util.List<Glyphs.Token>[] letras = new java.util.List[]{JuegoCristal.letras(""), JuegoCristal.letras("")};
    private final float[] altoNombre = new float[2];
    private final int[] rondas = new int[2];
    private boolean apilado;         // en dos filas: el oponente arriba y el jugador abajo
    private int pulsa = -1;          // el jugador cuyo punto nuevo esta dando el gesto
    private float t = 1f;
    private ValueAnimator anim;

    JuegoTanteo(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        trazo.setStyle(Paint.Style.STROKE);
        for (int j = 0; j < 2; j++) for (int i = 0; i < PUNTOS; i++) rPunto[j][i] = new RectF();
        setFocusable(true);
    }

    /** Los nombres de los dos jugadores, por su numero ({@link JuegoPartida#HUMANO} y {@link JuegoPartida#RIVAL}): se escriben en Aurebesh. */
    void nombres(String humano, String rival) {
        nombre[JuegoPartida.HUMANO] = humano;
        nombre[JuegoPartida.RIVAL] = rival;
        letras[JuegoPartida.HUMANO] = JuegoCristal.letras(humano);
        letras[JuegoPartida.RIVAL] = JuegoCristal.letras(rival);
        requestLayout();
        invalidate();
    }

    /**
     * Con true, el tanteo va en dos filas, como los paneles cuando estan uno encima del otro: arriba el oponente y
     * abajo el jugador, cada uno con su nombre y, a continuacion, sus puntos.
     */
    void apilado(boolean si) {
        if (apilado == si) return;
        apilado = si;
        requestLayout();
        invalidate();
    }

    boolean apilado() { return apilado; }

    /** El nombre de ese jugador tal como se le dio (lo que se ve son sus letras en Aurebesh). */
    String nombre(int jugador) { return nombre[jugador]; }

    /** Las rondas ganadas de cada uno. Si alguno gana una, su punto nuevo da su gesto. */
    void poner(int humano, int rival) {
        int sube = humano > rondas[JuegoPartida.HUMANO] ? JuegoPartida.HUMANO : rival > rondas[JuegoPartida.RIVAL] ? JuegoPartida.RIVAL : -1;
        if (humano == rondas[JuegoPartida.HUMANO] && rival == rondas[JuegoPartida.RIVAL]) return;
        rondas[JuegoPartida.HUMANO] = humano;
        rondas[JuegoPartida.RIVAL] = rival;
        if (sube >= 0 && JuegoUi.animaciones() && isAttachedToWindow() && getWidth() > 0) pulsar(sube);
        invalidate();
    }

    /** Lo mismo, sin gesto: el tanteo con el que se abre la mesa. */
    void fijar(int humano, int rival) {
        rondas[JuegoPartida.HUMANO] = humano;
        rondas[JuegoPartida.RIVAL] = rival;
        invalidate();
    }

    int rondas(int jugador) { return rondas[jugador]; }

    /** Quien va ganando la partida segun el tanteo, o {@link JuegoPartida#NADIE} si van empatados. */
    int delante() {
        int a = rondas[JuegoPartida.HUMANO], b = rondas[JuegoPartida.RIVAL];
        return a > b ? JuegoPartida.HUMANO : b > a ? JuegoPartida.RIVAL : JuegoPartida.NADIE;
    }

    /**
     * El punto {@code i} de ese jugador con la ultima medida, en px de la vista. El 0 es el primero que se rellena:
     * el mas cercano a su nombre.
     */
    RectF rectPunto(int jugador, int i) {
        colocar();
        return new RectF(rPunto[jugador][i]);
    }

    /** Donde queda escrito el nombre de ese jugador, en px de la vista. */
    RectF rectNombre(int jugador) {
        colocar();
        return new RectF(rNombre[jugador]);
    }

    boolean pulsando() { return anim != null; }

    private void pulsar(int cual) {
        if (anim != null) anim.cancel();
        pulsa = cual;
        t = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(620);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                t = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (anim == a) {
                    anim = null;
                    pulsa = -1;
                    t = 1f;
                    invalidate();
                }
            }
        });
        anim = a;
        a.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ medida

    private float alto() {
        float h = getHeight() > 0 ? getHeight() : getMeasuredHeight();
        return h > 0 ? h : 34 * ui.dp;
    }

    /** El alto de una fila: todo el de la vista o, en dos filas, la mitad. */
    private float fila() { return apilado ? alto() / 2f : alto(); }

    /** Diametro de un punto: grande, para verse de un vistazo. */
    private float punto() { return apilado ? Math.min(fila() * 0.70f, 18 * ui.dp) : Math.min(alto() * 0.56f, 20 * ui.dp); }

    private float hueco() { return punto() * 0.42f; }

    private float anchoGrupo() { return PUNTOS * punto() + (PUNTOS - 1) * hueco(); }

    /** Alto de letra de los nombres, en px. */
    private float letra() { return apilado ? Math.min(11.5f * ui.dp, fila() * 0.46f) : Math.min(11.5f * ui.dp, alto() * 0.34f); }

    /** El ancho que pide todo: nombre, puntos, guion, puntos y nombre (los dos lados iguales: el guion, en el centro). */
    private float anchoContenido() {
        float d = ui.dp;
        float nombres = Math.max(k.anchoLetras(letras[0], letra()), k.anchoLetras(letras[1], letra()));
        if (apilado) return nombres + 12 * d + anchoGrupo();
        return 2 * (nombres + 12 * d + anchoGrupo()) + 30 * d;
    }

    /** Lo menos que puede encoger la letra de un nombre para que el tanteo se ponga donde va justo de ancho (la barra). */
    static final float NOMBRE_MIN = 0.8f;

    /** Cuanto encogeria la letra del nombre mas largo en un tanteo de ese ancho (con el alto de la ultima medida): 1 si cabe a su tamano. */
    float encogeEn(float w) {
        float nombres = Math.max(k.anchoLetras(letras[0], letra()), k.anchoLetras(letras[1], letra()));
        float sitio = w / 2f - 15 * ui.dp - anchoGrupo() - 12 * ui.dp;
        return nombres <= sitio || nombres <= 0f ? 1f : Math.max(0f, sitio / nombres);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int h = MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED ? ui.px(34) : MeasureSpec.getSize(hSpec);
        setMeasuredDimension(0, h);                      // para que alto() lea el alto que le dan
        int pide = (int) Math.ceil(anchoContenido());
        int modo = MeasureSpec.getMode(wSpec);
        int w = modo == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec) : modo == MeasureSpec.AT_MOST ? Math.min(pide, MeasureSpec.getSize(wSpec)) : pide;
        setMeasuredDimension(w, h);
    }

    /**
     * Los puntos, a los lados del centro: los del jugador a la izquierda y los del rival a la derecha; el primero de
     * cada uno, el mas cercano a su nombre (el de mas afuera). Y los nombres, hacia fuera: si uno no cabe a su
     * tamano, encoge su letra.
     */
    private void colocar() {
        float d = ui.dp;
        float w = getWidth() > 0 ? getWidth() : getMeasuredWidth();
        float p = punto(), h = hueco(), grupo = anchoGrupo();
        float cx = w / 2f, cy = alto() / 2f, centro = 15 * d;
        if (apilado) {
            // Dos filas: arriba el oponente y abajo el jugador. Los nombres acaban en la misma vertical y los puntos
            // empiezan en la misma: se leen como una tabla. El bloque entero, centrado
            float nombres = Math.max(k.anchoLetras(letras[0], letra()), k.anchoLetras(letras[1], letra()));
            float sitio = Math.max(0f, Math.min(nombres, w - grupo - 12 * d));
            float x0 = Math.max(0f, (w - (sitio + 12 * d + grupo)) / 2f), xp = x0 + sitio + 12 * d;
            for (int j = 0; j < 2; j++) {
                float fy = fila() * (j == JuegoPartida.RIVAL ? 0.5f : 1.5f);
                for (int i = 0; i < PUNTOS; i++) {
                    float xi = xp + i * (p + h);                         // el 0, junto al nombre
                    rPunto[j][i].set(xi, fy - p / 2f, xi + p, fy + p / 2f);
                }
                float a = letra(), ancho = k.anchoLetras(letras[j], a);
                if (ancho > sitio && ancho > 0f) {
                    a *= sitio / ancho;
                    ancho = sitio;
                }
                altoNombre[j] = a;
                rNombre[j].set(x0 + sitio - ancho, fy - a / 2f, x0 + sitio, fy + a / 2f);
            }
            return;
        }
        for (int i = 0; i < PUNTOS; i++) {
            float xi = cx - centro - grupo + i * (p + h);                // el jugador: el 0, a la izquierda del todo
            rPunto[JuegoPartida.HUMANO][i].set(xi, cy - p / 2f, xi + p, cy + p / 2f);
            float xd = cx + centro + grupo - p - i * (p + h);            // el rival: el 0, a la derecha del todo
            rPunto[JuegoPartida.RIVAL][i].set(xd, cy - p / 2f, xd + p, cy + p / 2f);
        }
        for (int j = 0; j < 2; j++) {
            boolean izquierda = j == JuegoPartida.HUMANO;
            float sitio = Math.max(0f, (izquierda ? cx - centro - grupo : w - (cx + centro + grupo)) - 12 * d);
            float a = letra(), ancho = k.anchoLetras(letras[j], a);
            if (ancho > sitio && ancho > 0f) {
                a *= sitio / ancho;
                ancho = sitio;
            }
            altoNombre[j] = a;
            float x = izquierda ? cx - centro - grupo - 12 * d - ancho : cx + centro + grupo + 12 * d;
            rNombre[j].set(x, cy - a / 2f, x + ancho, cy + a / 2f);
        }
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float d = ui.dp;
        colocar();
        int gana = delante();
        float cy = alto() / 2f;

        // El guion entre los dos grupos de puntos (en dos filas no hace falta: cada fila es de uno)
        lleno.setColor(k.tenue);
        float cx = getWidth() / 2f;
        if (!apilado) cv.drawRect(cx - 5 * d, cy - d, cx + 5 * d, cy + d, lleno);

        float radio = punto() / 2f, g = Math.max(1.5f, punto() * 0.11f);
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < PUNTOS; i++) {
                RectF f = rPunto[j][i];
                float px = f.centerX(), py = f.centerY();
                if (i < rondas[j]) {
                    float bote = 1f;
                    if (j == pulsa && i == rondas[j] - 1 && t < 1f) {
                        // El punto recien ganado: crece desde pequeno, se pasa un poco y asienta; a la vez un aro se abre y se desvanece
                        float e = suave(Math.min(1f, t * 1.6f));
                        bote = 0.35f + 0.65f * e + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, t * 1.25f));
                        trazo.setColor(AppPalette.alpha(k.acentoTrazo, Math.round(200 * (1f - t))));
                        trazo.setStrokeWidth(Math.max(1.5f, 2f * d));
                        cv.drawCircle(px, py, radio * (1f + 1.2f * suave(t)), trazo);
                    }
                    lleno.setColor(k.acentoTrazo);
                    cv.drawCircle(px, py, radio * bote, lleno);
                } else {
                    trazo.setColor(k.tenue);
                    trazo.setStrokeWidth(g);
                    cv.drawCircle(px, py, radio - g / 2f, trazo);
                }
            }
            // El nombre, en Aurebesh y hacia fuera; el de quien va ganando la partida, con mas luz
            k.letras(cv, letras[j], rNombre[j].left, rNombre[j].centerY(), altoNombre[j], gana == j ? k.tinta : k.tenue);
        }
    }

    /** Frenado suave: rapido al principio y lento al llegar. */
    private static float suave(float x) {
        float y = 1f - x;
        return 1f - y * y * y;
    }
}
