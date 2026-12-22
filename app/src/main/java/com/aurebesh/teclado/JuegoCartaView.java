package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;

/**
 * Una carta de mano como vista propia (la mano del jugador en la mesa, la tienda y el editor del mazo): se puede
 * tocar, tiene su descripcion para lectores de pantalla y se dibuja con {@link JuegoUi#carta}. La carta guarda su
 * proporcion dentro de la vista, centrada; el alto que pide sale del ancho que le dan.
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

    /** Ensena una carta del mazo principal con ese valor (1 a 10), sin color: la muestra de las reglas. */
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

    @Override
    protected void onDraw(Canvas cv) {
        float anillo = Math.max(2f, 2.5f * ui.dp);
        float margen = anillo + ui.dp;   // sitio para el anillo de seleccion y la sombra
        float w = getWidth() - getPaddingLeft() - getPaddingRight() - 2 * margen;
        float h = getHeight() - getPaddingTop() - getPaddingBottom() - 2 * margen;
        if (w <= 0 || h <= 0) return;
        float cw = Math.min(w, h * JuegoUi.PROPORCION);
        if (anchoMaxPx > 0) cw = Math.min(cw, anchoMaxPx);
        float ch = cw / JuegoUi.PROPORCION;
        float cx = getPaddingLeft() + margen + w / 2f, cy = getPaddingTop() + margen + h / 2f;
        r.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
        if (principal > 0) {
            ui.carta(cv, r, JuegoUi.PRINCIPAL, String.valueOf(principal));
            return;
        }
        if (carta == null || gastada) {
            ui.hueco(cv, r);
            return;
        }
        int guardado = -1;
        if (apagada) guardado = cv.saveLayerAlpha(0, 0, getWidth(), getHeight(), 0x66);
        if (isPressed() && isClickable()) {
            cv.save();
            cv.scale(0.96f, 0.96f, cx, cy);
            ui.carta(cv, r, carta.tipo, JuegoUi.rotulo(carta));
            cv.restore();
        } else {
            ui.carta(cv, r, carta.tipo, JuegoUi.rotulo(carta));
        }
        if (guardado >= 0) cv.restoreToCount(guardado);
        if (elegida) ui.anillo(cv, r, ui.acentoFondo, anillo);
    }
}
