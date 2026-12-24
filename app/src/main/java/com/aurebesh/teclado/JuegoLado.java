package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;

/**
 * La mano boca abajo del oponente cuando la mesa esta en vertical: va al lado de su panel, en la columna que el
 * panel deja libre, con sus cuatro cartas una debajo de otra (las que ya gasto, su hueco). Con la mesa de frente va
 * encima de su panel y en una fila. Solo ensena: no se toca.
 */
final class JuegoLado extends View {

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int jugador;
    private final RectF[] rCarta = new RectF[JuegoPartida.MANO];
    private JuegoPartida p;

    JuegoLado(JuegoUi ui, int jugador) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.jugador = jugador;
        for (int i = 0; i < rCarta.length; i++) rCarta[i] = new RectF();
    }

    void partida(JuegoPartida partida) {
        p = partida;
        invalidate();
    }

    /** La carta i de la mano boca abajo, en px de la vista con la ultima medida. */
    RectF rectCarta(int i) {
        colocar();
        return new RectF(rCarta[i]);
    }

    private void colocar() {
        float d = ui.dp, w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        int n = rCarta.length;
        if (w > h) {
            colocarFila(w, h);
            return;
        }
        float hueco = Math.max(3 * d, Math.min(7 * d, h * 0.028f));
        float ch = Math.min((h - (n - 1) * hueco) / n, w / JuegoUi.PROPORCION);
        float cw = ch * JuegoUi.PROPORCION;
        // Si las cartas no llenan el alto (una columna muy estrecha), el aire se reparte entre ellas
        hueco = Math.max(hueco, Math.min((h - n * ch) / (n - 1), ch * 0.5f));
        float y = (h - (n * ch + (n - 1) * hueco)) / 2f, x = (w - cw) / 2f;
        // Con lo minimo las que gasto no dejan hueco: las que le quedan van juntas, en el centro de la columna
        boolean juntas = k.minimo && p != null;
        if (juntas) y += (n - p.enMano(jugador)) * (ch + hueco) / 2f;
        for (int i = 0; i < n; i++) {
            rCarta[i].set(x, y, x + cw, y + ch);
            if (!juntas || !p.usada(jugador, i)) y += ch + hueco;
        }
    }

    /** Lo que separa dos cartas de la mano puesta en fila, en dp. */
    static final int FILA_HUECO_DP = 8;

    /** En una fila, centradas. */
    private void colocarFila(float w, float h) {
        int n = rCarta.length;
        float hueco = FILA_HUECO_DP * ui.dp, ch = Math.min(h, (w - (n - 1) * hueco) / n / JuegoUi.PROPORCION), cw = ch * JuegoUi.PROPORCION;
        float x = (w - n * cw - (n - 1) * hueco) / 2f, y = (h - ch) / 2f;
        for (int i = 0; i < n; i++) rCarta[i].set(x + i * (cw + hueco), y, x + i * (cw + hueco) + cw, y + ch);
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || getWidth() <= 0 || getHeight() <= 0) return;
        colocar();
        for (int i = 0; i < rCarta.length; i++) {
            if (p.usada(jugador, i)) {
                if (!k.minimo) k.hueco(cv, rCarta[i]);    // con lo minimo, la que gasto deja de estar y ya
            } else k.dorsoSuelto(cv, rCarta[i]);
        }
    }
}
