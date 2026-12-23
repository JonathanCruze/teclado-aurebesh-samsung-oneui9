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
 * El tanteo de la partida, a la vista entre los dos paneles de la mesa: las rondas que lleva cada uno, en cifras
 * Aurebesh, con su nombre al lado ("TU 2 - 1 RIVAL"). La ficha de quien va ganando la partida va rellena de acento
 * y la del otro en cristal neutro: se distinguen por la forma, no solo por el color; empatados, las dos iguales.
 * Al ganar una ronda, su ficha da un pulso breve (nada, con las animaciones del sistema apagadas).
 *
 * <p>No es un texto que narre: es un marcador. Para los lectores de pantalla lleva la frase que le ponga la mesa.
 */
final class JuegoTanteo extends View {

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final RectF[] rFicha = {new RectF(), new RectF()};
    private final String[] nombre = {"", ""};
    private final int[] rondas = new int[2];
    private int pulsa = -1;          // la ficha que esta dando el pulso
    private float t = 1f;
    private ValueAnimator anim;

    JuegoTanteo(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        texto.setTypeface(ui.medio);
        texto.setLetterSpacing(0.08f);
        setFocusable(true);
    }

    /** Los nombres de los dos jugadores, por su numero ({@link JuegoPartida#HUMANO} y {@link JuegoPartida#RIVAL}). */
    void nombres(String humano, String rival) {
        nombre[JuegoPartida.HUMANO] = humano.toUpperCase(Locale.getDefault());
        nombre[JuegoPartida.RIVAL] = rival.toUpperCase(Locale.getDefault());
        requestLayout();
        invalidate();
    }

    /** Las rondas ganadas de cada uno. Si alguno gana una, su ficha da un pulso. */
    void poner(int humano, int rival) {
        int sube = humano > rondas[JuegoPartida.HUMANO] ? JuegoPartida.HUMANO : rival > rondas[JuegoPartida.RIVAL] ? JuegoPartida.RIVAL : -1;
        if (humano == rondas[JuegoPartida.HUMANO] && rival == rondas[JuegoPartida.RIVAL]) return;
        rondas[JuegoPartida.HUMANO] = humano;
        rondas[JuegoPartida.RIVAL] = rival;
        if (sube >= 0 && JuegoUi.animaciones() && isAttachedToWindow() && getWidth() > 0) pulsar(sube);
        invalidate();
    }

    /** Lo mismo, sin pulso: el tanteo con el que se abre la mesa. */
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

    /** La ficha de ese jugador con la ultima medida, en px de la vista. */
    RectF rectFicha(int jugador) {
        colocar();
        return new RectF(rFicha[jugador]);
    }

    boolean pulsando() { return anim != null; }

    private void pulsar(int cual) {
        if (anim != null) anim.cancel();
        pulsa = cual;
        t = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(520);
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

    private float tamNombre() {
        float sp = getResources().getDisplayMetrics().scaledDensity;
        return Math.min(12f * sp, alto() * 0.42f);
    }

    private float alto() {
        float h = getHeight() > 0 ? getHeight() : getMeasuredHeight();
        return h > 0 ? h : 34 * ui.dp;
    }

    private float ladoFicha() { return Math.min(alto(), 34 * ui.dp); }

    /** El ancho que pide todo: nombre, ficha, guion, ficha y nombre. */
    private float anchoContenido() {
        float d = ui.dp;
        texto.setTextSize(tamNombre());
        float nombres = Math.max(texto.measureText(nombre[0]), texto.measureText(nombre[1]));
        return 2 * (nombres + 10 * d + ladoFicha() * 1.2f) + 22 * d;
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

    /** Las dos fichas, a los lados del centro: la del jugador a la izquierda y la del rival a la derecha. */
    private void colocar() {
        float d = ui.dp;
        float w = getWidth() > 0 ? getWidth() : getMeasuredWidth();
        float lado = ladoFicha(), ancho = lado * 1.2f;
        float cx = w / 2f, cy = alto() / 2f, hueco = 11 * d;
        rFicha[JuegoPartida.HUMANO].set(cx - hueco - ancho, cy - lado / 2f, cx - hueco, cy + lado / 2f);
        rFicha[JuegoPartida.RIVAL].set(cx + hueco, cy - lado / 2f, cx + hueco + ancho, cy + lado / 2f);
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float d = ui.dp;
        colocar();
        int gana = delante();
        float cy = alto() / 2f;

        // El guion entre las dos fichas
        lleno.setColor(k.tenue);
        float cx = getWidth() / 2f;
        cv.drawRect(cx - 5 * d, cy - d, cx + 5 * d, cy + d, lleno);

        texto.setTextSize(tamNombre());
        Paint.FontMetrics fm = texto.getFontMetrics();
        float base = cy - (fm.ascent + fm.descent) / 2f;
        for (int j = 0; j < 2; j++) {
            RectF f = rFicha[j];
            boolean lider = gana == j;
            int guardado = cv.save();
            if (j == pulsa && t < 1f) {
                float s = 1f + 0.24f * (float) Math.sin(Math.PI * t);
                cv.scale(s, s, f.centerX(), f.centerY());
            }
            float radio = f.height() * 0.3f;
            k.lamina(cv, f, radio, lider ? k.relleno : k.cartaNeutra, false);
            k.numeroCentrado(cv, String.valueOf(rondas[j]), f.centerX(), f.centerY(), f.height() * 0.44f, f.width() * 0.8f,
                    lider ? k.sobreRelleno : k.tintaCarta(JuegoCristal.NEUTRA));
            cv.restoreToCount(guardado);

            // El nombre, hacia fuera: el del jugador acaba en su ficha y el del rival empieza en la suya
            texto.setColor(lider ? k.tinta : k.tenue);
            boolean izquierda = j == JuegoPartida.HUMANO;
            float sitio = izquierda ? f.left - 10 * d : getWidth() - f.right - 10 * d;
            CharSequence n = TextUtils.ellipsize(nombre[j], texto, Math.max(0f, sitio), TextUtils.TruncateAt.END);
            texto.setTextAlign(izquierda ? Paint.Align.RIGHT : Paint.Align.LEFT);
            cv.drawText(n, 0, n.length(), izquierda ? f.left - 10 * d : f.right + 10 * d, base, texto);
        }
    }
}
