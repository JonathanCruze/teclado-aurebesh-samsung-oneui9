package com.aurebesh.teclado;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Una carta como vista propia: la mano del jugador en la mesa, la eleccion de signo, la tienda, el editor del mazo
 * y las muestras de las reglas. Se puede tocar, tiene su descripcion para lectores de pantalla y se dibuja con la
 * unica rutina de cartas del juego, {@link JuegoCristal#carta}: una ficha de cristal, neutra si es del mazo
 * principal, azul si suma, roja si resta y partida en diagonal si es doble, con el signo siempre escrito y el valor
 * en cifras Aurebesh. La carta guarda su proporcion dentro de la vista, centrada; el alto que pide sale del ancho
 * que le dan. Gastada, queda como un hueco tenue.
 */
final class JuegoCartaView extends View {

    private final JuegoUi ui;
    private final RectF r = new RectF();
    private JuegoCarta carta;
    private boolean gastada;     // ya se jugo: queda el hueco
    private boolean apagada;     // ahora no se puede usar: rebajada
    private boolean elegida;     // anillo de acento
    private float anchoMaxPx;    // 0 = sin tope
    private int principal;       // > 0: en vez de una carta de mano, una del mazo principal con ese valor (las reglas)
    private float temblor;       // desplazamiento lateral del "no se puede", en px
    private ValueAnimator anim;

    JuegoCartaView(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
    }

    /** La carta que ensena (null = solo el hueco) y si ya esta gastada. */
    void poner(JuegoCarta carta, boolean gastada) {
        if (this.carta == carta && this.gastada == gastada && principal == 0) return;
        this.carta = carta;
        this.gastada = gastada;
        principal = 0;
        invalidate();
    }

    /** Ensena una carta del mazo principal con ese valor (1 a 10), en cristal neutro: la muestra de las reglas. */
    void ponerPrincipal(int valor) {
        carta = null;
        gastada = false;
        principal = valor;
        invalidate();
    }

    JuegoCarta carta() { return carta; }
    boolean gastada() { return gastada; }
    boolean apagada() { return apagada; }
    boolean elegida() { return elegida; }

    /** True si ahora mismo pinta, bajo la cifra Aurebesh, la cifra normal de ayuda. */
    boolean conAyuda() { return ui.ayuda() && (principal > 0 || (carta != null && !gastada)); }

    /** El tipo con el que se pinta: {@link JuegoUi#PRINCIPAL} o el de la carta; -2 si solo hay hueco. */
    int tipoPintado() {
        if (principal > 0) return JuegoUi.PRINCIPAL;
        return carta == null || gastada ? -2 : carta.tipo;
    }

    /** Lo que lleva escrito, en cifras normales: "7", "+3", "−2", "±4"; vacio si solo hay hueco. */
    String rotulo() {
        if (principal > 0) return String.valueOf(principal);
        return carta == null || gastada ? "" : JuegoUi.rotulo(carta);
    }

    void apagar(boolean si) {
        if (apagada == si) return;
        apagada = si;
        invalidate();
    }

    void elegir(boolean si) {
        if (elegida == si) return;
        elegida = si;
        invalidate();
    }

    /** Ancho maximo de la carta dibujada, en dp (la vista puede ser mas ancha: la carta se centra). */
    void anchoMaximo(float dps) {
        anchoMaxPx = dps * ui.dp;
        requestLayout();
    }

    /** Un temblor corto de lado a lado: "ahora no se puede". Sin animaciones en el sistema, nada. */
    void temblar() {
        if (anim != null) anim.cancel();
        if (!JuegoUi.animaciones() || !isAttachedToWindow()) return;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(260);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                temblor = (float) Math.sin(f * Math.PI * 4) * (1f - f) * 5f * ui.dp;
                invalidate();
            }
        });
        anim = a;
        a.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        temblor = 0f;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) w = ui.px(72);
        float cartaW = w - getPaddingLeft() - getPaddingRight();
        if (anchoMaxPx > 0) cartaW = Math.min(cartaW, anchoMaxPx);
        int h = Math.round(cartaW / JuegoUi.PROPORCION) + getPaddingTop() + getPaddingBottom();
        if (MeasureSpec.getMode(hSpec) == MeasureSpec.EXACTLY) h = MeasureSpec.getSize(hSpec);
        else if (MeasureSpec.getMode(hSpec) == MeasureSpec.AT_MOST) h = Math.min(h, MeasureSpec.getSize(hSpec));
        setMeasuredDimension(w, Math.max(h, getSuggestedMinimumHeight()));
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();   // la carta se encoge un poco mientras se pulsa
    }

    /** El rectangulo de la carta dentro de la vista con el tamano actual (para pruebas y para colocar insignias). */
    RectF rectCarta() {
        float margen = 3f * ui.dp;   // sitio para el anillo de seleccion y el halo
        float w = getWidth() - getPaddingLeft() - getPaddingRight() - 2 * margen;
        float h = getHeight() - getPaddingTop() - getPaddingBottom() - 2 * margen;
        if (w <= 0 || h <= 0) {
            r.setEmpty();
            return r;
        }
        float cw = Math.min(w, h * JuegoUi.PROPORCION);
        if (anchoMaxPx > 0) cw = Math.min(cw, anchoMaxPx);
        float ch = cw / JuegoUi.PROPORCION;
        float cx = getPaddingLeft() + margen + w / 2f, cy = getPaddingTop() + margen + h / 2f;
        r.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
        return r;
    }

    @Override
    protected void onDraw(Canvas cv) {
        rectCarta();
        if (r.isEmpty()) return;
        if (principal > 0) {
            ui.k.carta(cv, r, JuegoUi.PRINCIPAL, "", String.valueOf(principal), ui.ayuda());
            return;
        }
        if (carta == null || gastada) {
            ui.k.hueco(cv, r);
            return;
        }
        int guardado = cv.save();
        if (temblor != 0f) cv.translate(temblor, 0f);
        if (isPressed() && isClickable()) cv.scale(0.96f, 0.96f, r.centerX(), r.centerY());
        // Lo que ahora no se puede jugar se oscurece con un velo (y pierde su halo): no es solo transparencia
        ui.k.carta(cv, r, carta.tipo, JuegoUi.signo(carta), String.valueOf(carta.valor), ui.ayuda(), apagada);
        if (elegida) {
            float g = Math.max(2f, 2.5f * ui.dp);
            r.inset(-g, -g);
            ui.k.anillo(cv, r, ui.k.radioCarta(r) + g * 0.5f, ui.k.acentoTrazo, g);
        }
        cv.restoreToCount(guardado);
    }
}
