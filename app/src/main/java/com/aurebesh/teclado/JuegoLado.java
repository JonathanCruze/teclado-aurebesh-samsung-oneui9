package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.View;

/**
 * Lo que va al lado de cada panel cuando la mesa esta en vertical, en la columna que el panel deja libre: junto al
 * del oponente, su mano boca abajo ({@link #MANO}: sus cuatro cartas, una debajo de otra; las que ya gasto, su
 * hueco); junto al del jugador, su mazo ({@link #MAZO}: el monton del que roba, con las cartas que le quedan en esta
 * ronda). Solo ensena: no se toca. Lo que dice lo saca de la partida cada vez que se pinta.
 */
final class JuegoLado extends View {

    static final int MANO = 0, MAZO = 1;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int que, jugador;
    private final RectF[] rCarta = new RectF[JuegoPartida.MANO];
    private final RectF rMazo = new RectF(), r = new RectF();
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private JuegoPartida p;
    private float altoCuenta, yCuenta, yAyuda;

    JuegoLado(JuegoUi ui, int que, int jugador) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.que = que;
        this.jugador = jugador;
        for (int i = 0; i < rCarta.length; i++) rCarta[i] = new RectF();
        texto.setTypeface(ui.medio);
    }

    void partida(JuegoPartida partida) {
        p = partida;
        invalidate();
    }

    int que() { return que; }

    /** La carta i de la mano boca abajo ({@link #MANO}), en px de la vista con la ultima medida. */
    RectF rectCarta(int i) {
        colocar();
        return new RectF(rCarta[i]);
    }

    /** La carta de arriba del monton ({@link #MAZO}), en px de la vista con la ultima medida. */
    RectF rectMazo() {
        colocar();
        return new RectF(rMazo);
    }

    /** Las cartas que dice que quedan en el mazo ({@link #MAZO}). */
    int cuenta() { return p == null ? 0 : p.enMazo(jugador); }

    /** Cuantas cartas del monton se ven apiladas con esas cartas por robar: mengua con el mazo. */
    static int capas(int quedan) { return quedan > 26 ? 4 : quedan > 13 ? 3 : quedan > 0 ? 2 : 0; }

    private void colocar() {
        float d = ui.dp, w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (que == MANO) {
            int n = rCarta.length;
            float hueco = Math.max(3 * d, Math.min(7 * d, h * 0.028f));
            float ch = Math.min((h - (n - 1) * hueco) / n, w / JuegoUi.PROPORCION);
            float cw = ch * JuegoUi.PROPORCION;
            // Si las cartas no llenan el alto (una columna muy estrecha), el aire se reparte entre ellas
            hueco = Math.max(hueco, Math.min((h - n * ch) / (n - 1), ch * 0.5f));
            float y = (h - (n * ch + (n - 1) * hueco)) / 2f, x = (w - cw) / 2f;
            for (int i = 0; i < n; i++) {
                rCarta[i].set(x, y, x + cw, y + ch);
                y += ch + hueco;
            }
        } else {
            boolean ayuda = ui.ayuda();
            float paso = 2.5f * d, capas = 3 * paso;
            float cw = Math.min(w - capas, 46 * d), ch = cw / JuegoUi.PROPORCION;
            altoCuenta = Math.min(18 * d, cw * 0.44f);
            float tamAyuda = ayuda ? Math.max(10f * d, altoCuenta * 0.72f) : 0f;
            float bloque = ch + capas + 10 * d + altoCuenta + (ayuda ? 5 * d + tamAyuda * 0.78f : 0f);
            if (bloque > h) {
                float f = h / bloque;
                cw *= f;
                ch *= f;
                altoCuenta *= f;
                tamAyuda *= f;
                bloque = h;
            }
            float y = (h - bloque) / 2f, x = (w - cw - capas) / 2f;
            rMazo.set(x + capas, y, x + capas + cw, y + ch);
            yCuenta = y + ch + capas + 10 * d + altoCuenta / 2f;
            yAyuda = yCuenta + altoCuenta / 2f + (ayuda ? 5 * d + tamAyuda * 0.78f : 0f);
            texto.setTextSize(tamAyuda);
        }
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || getWidth() <= 0 || getHeight() <= 0) return;
        colocar();
        float d = ui.dp;
        if (que == MANO) {
            for (int i = 0; i < rCarta.length; i++) {
                if (p.usada(jugador, i)) k.hueco(cv, rCarta[i]);
                else k.dorso(cv, rCarta[i]);
            }
            return;
        }
        // El monton: unas cartas debajo, corridas hacia la izquierda y hacia abajo, y la de arriba de dorso
        int quedan = cuenta(), n = capas(quedan);
        float paso = 2.5f * d;
        if (n == 0) {
            k.hueco(cv, rMazo);
        } else {
            for (int i = n - 1; i >= 0; i--) {
                r.set(rMazo);
                r.offset(-i * paso, i * paso);
                k.dorso(cv, r, i == 0);                  // solo la de arriba lleva su rombo
            }
        }
        // Las que quedan, en cifras Aurebesh y, con la ayuda puesta, en cifras corrientes debajo
        String s = String.valueOf(quedan);
        float ancho = k.anchoNumero(s, altoCuenta), cx = getWidth() / 2f;
        k.numero(cv, s, cx - ancho / 2f, yCuenta, altoCuenta, k.tinta);
        if (ui.ayuda()) {
            texto.setColor(k.tenue);
            texto.setTextAlign(Paint.Align.CENTER);
            cv.drawText(s, cx, yAyuda, texto);
        }
    }
}
