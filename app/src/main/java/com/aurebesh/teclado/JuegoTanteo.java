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
 * Aurebesh. Los puntos van siempre en una fila, a los lados del centro: los del jugador a la izquierda y los del
 * oponente a la derecha, y cada uno rellena los suyos desde fuera hacia el centro (relleno o hueco se distinguen por
 * la forma, no solo por el color). Los nombres van segun los paneles: con uno junto al otro, a los lados de los
 * puntos; con uno encima del otro ({@link #escalonado}), el del oponente encima de sus puntos y el del jugador
 * debajo de los suyos: cada nombre, del lado de su panel. Al ganar una ronda, su punto nuevo se rellena con un bote y un aro que se abre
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
    private boolean escalonado;      // los nombres, fuera de la fila: el del oponente encima de sus puntos y el del jugador debajo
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
     * Con true (los paneles, uno encima del otro), los nombres salen de la fila de los puntos: el del oponente va
     * encima de sus puntos, del lado de su panel, y el del jugador debajo de los suyos.
     */
    void escalonado(boolean si) {
        if (escalonado == si) return;
        escalonado = si;
        requestLayout();
        invalidate();
    }

    boolean escalonado() { return escalonado; }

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
        a.setDuration(k.minimo ? 1200 : 620);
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

    /** Diametro de un punto: grande, para verse de un vistazo. */
    private float punto() {
        if (k.minimo) return PUNTO_CALMA_DP * ui.dp;
        return escalonado ? Math.min(alto() * 0.32f, 20 * ui.dp) : Math.min(alto() * 0.56f, 20 * ui.dp);
    }

    /** Diametro de un punto con lo minimo, en dp: el tanteo se queda en un susurro entre los dos paneles. */
    static final float PUNTO_CALMA_DP = 11f;

    private float hueco() { return punto() * (k.minimo ? 0.75f : 0.42f); }

    private float anchoGrupo() { return PUNTOS * punto() + (PUNTOS - 1) * hueco(); }

    /** Alto de letra de los nombres, en px. */
    private float letra() { return escalonado ? Math.min(11.5f * ui.dp, alto() * 0.20f) : Math.min(11.5f * ui.dp, alto() * 0.34f); }

    /** El ancho que pide todo: nombre, puntos, guion, puntos y nombre (los dos lados iguales: el guion, en el centro). */
    private float anchoContenido() {
        float d = ui.dp;
        float nombres = Math.max(k.anchoLetras(letras[0], letra()), k.anchoLetras(letras[1], letra()));
        if (escalonado) return 2 * Math.max(anchoGrupo(), nombres) + 30 * d;     // cada nombre, centrado con sus puntos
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
        for (int i = 0; i < PUNTOS; i++) {
            float xi = cx - centro - grupo + i * (p + h);                // el jugador: el 0, a la izquierda del todo
            rPunto[JuegoPartida.HUMANO][i].set(xi, cy - p / 2f, xi + p, cy + p / 2f);
            float xd = cx + centro + grupo - p - i * (p + h);            // el rival: el 0, a la derecha del todo
            rPunto[JuegoPartida.RIVAL][i].set(xd, cy - p / 2f, xd + p, cy + p / 2f);
        }
        if (escalonado) {
            // Los nombres, fuera de la fila y centrados con sus puntos: el del oponente encima y el del jugador debajo
            float a0 = letra(), aire = Math.max(2 * d, Math.min(6 * d, (cy - p / 2f - a0) * 0.6f));
            for (int j = 0; j < 2; j++) {
                float gx = j == JuegoPartida.HUMANO ? cx - centro - grupo / 2f : cx + centro + grupo / 2f;
                float sitio = 2f * Math.min(gx, w - gx);
                float a = a0, ancho = k.anchoLetras(letras[j], a);
                if (ancho > sitio && ancho > 0f) {
                    a *= sitio / ancho;
                    ancho = sitio;
                }
                altoNombre[j] = a;
                float ny = j == JuegoPartida.RIVAL ? cy - p / 2f - aire - a0 / 2f : cy + p / 2f + aire + a0 / 2f;
                rNombre[j].set(gx - ancho / 2f, ny - a / 2f, gx + ancho / 2f, ny + a / 2f);
            }
            return;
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

        // El guion entre los dos grupos de puntos (con lo minimo, basta con el hueco)
        lleno.setColor(k.tenue);
        float cx = getWidth() / 2f;
        if (!k.minimo) cv.drawRect(cx - 5 * d, cy - d, cx + 5 * d, cy + d, lleno);

        float radio = punto() / 2f, g = Math.max(1.5f, punto() * 0.11f);
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < PUNTOS; i++) {
                RectF f = rPunto[j][i];
                float px = f.centerX(), py = f.centerY();
                if (k.retro != null) {
                    // Una lampara por ronda: la recien ganada se enciende con un bote
                    boolean nueva = j == pulsa && i == rondas[j] - 1 && t < 1f;
                    k.retro.lampara(cv, px, py, radio, i < rondas[j], k.tenue, nueva ? 0.35f + 0.65f * suave(Math.min(1f, t * 1.6f)) + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, t * 1.25f)) : 1f);
                    continue;
                }
                if (i < rondas[j]) {
                    float bote = 1f;
                    if (k.minimo) {
                        // Con lo minimo el punto ganado se enciende despacio donde esta, sin bote ni aro
                        float luz = j == pulsa && i == rondas[j] - 1 && t < 1f ? t * t * (3f - 2f * t) : 1f;
                        if (luz < 1f) {
                            trazo.setColor(k.tenue);
                            trazo.setStrokeWidth(g);
                            cv.drawCircle(px, py, radio - g / 2f, trazo);
                        }
                        lleno.setColor(AppPalette.alpha(k.calma ? k.tinta : k.acentoTrazo, Math.round(255 * luz)));
                        cv.drawCircle(px, py, radio, lleno);
                        continue;
                    }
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
            k.letras(cv, letras[j], rNombre[j].left, rNombre[j].centerY(), altoNombre[j], gana == j && !k.minimo ? k.tinta : k.tenue);
        }
    }

    /** Frenado suave: rapido al principio y lento al llegar. */
    private static float suave(float x) {
        float y = 1f - x;
        return 1f - y * y * y;
    }
}
