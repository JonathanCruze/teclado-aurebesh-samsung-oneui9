package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.View;

/**
 * Lo que va al lado de cada panel cuando la mesa esta en vertical, en la columna que el panel deja libre: junto al
 * del oponente, su mano boca abajo ({@link #MANO}: sus cuatro cartas, una debajo de otra; las que ya gasto, su
 * hueco); junto al del jugador, lo que hay en juego ({@link #APUESTA}: un monton de fichas, mas alto cuanto mayor es
 * la apuesta, con su cantidad escrita debajo). Solo ensena: no se toca.
 */
final class JuegoLado extends View {

    static final int MANO = 0, APUESTA = 1;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int que, jugador;
    private final RectF[] rCarta = new RectF[JuegoPartida.MANO];
    private final RectF rFichas = new RectF(), rCifra = new RectF(), r = new RectF();
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG), trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private JuegoPartida p;
    private int apuesta;
    private float altoCifra, yAyuda, anchoFicha, gruesoFicha;

    JuegoLado(JuegoUi ui, int que, int jugador) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.que = que;
        this.jugador = jugador;
        for (int i = 0; i < rCarta.length; i++) rCarta[i] = new RectF();
        texto.setTypeface(ui.medio);
        trazo.setStyle(Paint.Style.STROKE);
    }

    void partida(JuegoPartida partida) {
        p = partida;
        invalidate();
    }

    /** Lo que se juega en esta partida, en creditos ({@link #APUESTA}). */
    void apuesta(int creditos) {
        apuesta = creditos;
        invalidate();
    }

    int apuesta() { return apuesta; }

    int que() { return que; }

    /** La carta i de la mano boca abajo ({@link #MANO}), en px de la vista con la ultima medida. */
    RectF rectCarta(int i) {
        colocar();
        return new RectF(rCarta[i]);
    }

    /** El monton de fichas entero ({@link #APUESTA}), en px de la vista con la ultima medida. */
    RectF rectFichas() {
        colocar();
        return new RectF(rFichas);
    }

    /** Donde va escrita la cantidad, con su signo de creditos ({@link #APUESTA}), en px de la vista. */
    RectF rectCifra() {
        colocar();
        return new RectF(rCifra);
    }

    /** Lo que lleva escrito bajo las fichas: el signo de los creditos y la cantidad. */
    String cifra() { return JuegoCristal.CREDITOS + String.valueOf(apuesta); }

    /** Cuantas fichas tiene el monton de esa apuesta: una mas por cada escalon (5, 10, 25, 50 y 100 creditos). */
    static int fichas(int apuesta) {
        return apuesta <= 0 ? 0 : apuesta <= 5 ? 1 : apuesta <= 10 ? 2 : apuesta <= 25 ? 3 : apuesta <= 50 ? 4 : 5;
    }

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
            return;
        }
        // Las fichas, una sobre otra, y debajo la cantidad: todo junto y centrado en la columna
        boolean ayuda = ui.ayuda();
        int n = fichas(apuesta);
        anchoFicha = Math.min(w - 2 * d, 40 * d);
        gruesoFicha = Math.max(3.5f * d, anchoFicha * 0.15f);
        float ry = anchoFicha * 0.19f;
        float montonH = 2 * ry + n * gruesoFicha;
        altoCifra = Math.min(15 * d, anchoFicha * 0.40f);
        float anchoCifra = k.anchoNumero(cifra(), altoCifra);
        if (anchoCifra > w && anchoCifra > 0f) {         // "$100" no cabe a su tamano en una columna estrecha: encoge
            altoCifra *= w / anchoCifra;
            anchoCifra = w;
        }
        float tamAyuda = ayuda ? Math.max(10f * d, altoCifra * 0.8f) : 0f;
        float aire = 10 * d;
        float bloque = montonH + aire + altoCifra + (ayuda ? 5 * d + tamAyuda * 0.78f : 0f);
        float y = Math.max(0f, (h - bloque) / 2f), cx = w / 2f;
        rFichas.set(cx - anchoFicha / 2f, y, cx + anchoFicha / 2f, y + montonH);
        float yc = y + montonH + aire;
        rCifra.set(cx - anchoCifra / 2f, yc, cx + anchoCifra / 2f, yc + altoCifra);
        yAyuda = rCifra.bottom + (ayuda ? 5 * d + tamAyuda * 0.78f : 0f);
        texto.setTextSize(tamAyuda);
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        colocar();
        float d = ui.dp;
        if (que == MANO) {
            if (p == null) return;
            for (int i = 0; i < rCarta.length; i++) {
                if (p.usada(jugador, i)) k.hueco(cv, rCarta[i]);
                else k.dorso(cv, rCarta[i]);
            }
            return;
        }
        // Cada ficha: su canto (mas hondo) y su cara de arriba, del acento, con un aro por dentro. De abajo arriba
        int n = fichas(apuesta);
        float ry = anchoFicha * 0.19f, cx = getWidth() / 2f, rx = anchoFicha / 2f;
        int cara = k.relleno | 0xFF000000, canto = AppPalette.blend(cara, 0xFF000000, 0.38f);
        float g = Math.max(1f, 1.25f * d);
        for (int i = 0; i < n; i++) {
            float fy = rFichas.bottom - ry - (i + 1) * gruesoFicha;      // el centro de su cara de arriba
            lleno.setColor(canto);
            r.set(cx - rx, fy + gruesoFicha - ry, cx + rx, fy + gruesoFicha + ry);
            cv.drawOval(r, lleno);
            cv.drawRect(cx - rx, fy, cx + rx, fy + gruesoFicha, lleno);
            lleno.setColor(cara);
            r.set(cx - rx, fy - ry, cx + rx, fy + ry);
            cv.drawOval(r, lleno);
            // El borde de la cara, del acento como trazo (se recorta de la pagina tambien donde el relleno solo no llega)
            trazo.setColor(k.acentoTrazo);
            trazo.setStrokeWidth(g);
            r.inset(g / 2f, g / 2f);
            cv.drawOval(r, trazo);
            if (i == n - 1) {
                // La de arriba lleva su aro por dentro, de la tinta que va sobre el acento
                trazo.setColor(AppPalette.alpha(k.sobreRelleno, 0xB0));
                r.set(cx - rx * 0.56f, fy - ry * 0.56f, cx + rx * 0.56f, fy + ry * 0.56f);
                cv.drawOval(r, trazo);
            }
        }
        // La cantidad, con el signo de los creditos; con la ayuda puesta, en cifras corrientes debajo
        k.numero(cv, cifra(), rCifra.left, rCifra.centerY(), altoCifra, k.tinta);
        if (ui.ayuda()) {
            texto.setColor(k.tenue);
            texto.setTextAlign(Paint.Align.CENTER);
            cv.drawText(String.valueOf(apuesta), cx, yAyuda, texto);
        }
    }
}
