package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.InsetDrawable;
import android.text.TextPaint;
import android.view.View;

/**
 * Un acceso de la mesa: un boton redondo de cristal con un dibujo, para lo que se quiere tener a mano sin salir de la
 * partida. Hay dos: las reglas ({@link #REGLAS}: un signo de interrogacion) y el sonido ({@link #SONIDO}: un altavoz,
 * con sus ondas si esta encendido y tachado si esta apagado). La vista mide 48 dp para el dedo; el cristal que se ve,
 * {@link #CRISTAL_DP}, centrado.
 */
final class JuegoAcceso extends View {

    static final int REGLAS = 0, SONIDO = 1;
    /** Diametro del cristal que se ve, en dp (la vista, para el dedo, mide 48). */
    static final int CRISTAL_DP = 40;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int que;
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG), trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path forma = new Path();
    private final RectF r = new RectF();
    private boolean encendido = true;

    JuegoAcceso(JuegoUi ui, int que) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.que = que;
        cristal(suelto());
        setClickable(true);
        setFocusable(true);
        JuegoUi.comoBoton(this);
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeCap(Paint.Cap.ROUND);
        trazo.setStrokeJoin(Paint.Join.ROUND);
        texto.setTypeface(k.negrita);
        texto.setTextAlign(Paint.Align.CENTER);
    }

    int que() { return que; }

    private boolean enPanel;

    private void cristal(int capa) {
        int borde = (ui.px(48) - ui.px(CRISTAL_DP)) / 2;
        float radio = ui.px(CRISTAL_DP) / 2f;
        setBackground(new InsetDrawable(ui.conOnda(k.vidrio(radio, capa, false), radio), borde, borde, borde, borde));
    }

    /**
     * El acceso va dentro de un panel (con los paneles uno junto al otro), o sobre el cartel en una pantalla grande, o fuera. Dentro, su cristal es solo canto y
     * brillo, sin relleno: el panel ya es cristal, y con otra capa clara encima el dibujo perdia contraste en los
     * temas oscuros (4,3:1 con el panel encendido). En alto contraste lleva siempre su ficha opaca.
     */
    void enPanel(boolean si) {
        if (enPanel == si) return;
        enPanel = si;
        cristal(si && !k.contraste ? k.calma ? k.panel : 0x00FFFFFF : suelto());
    }

    /** El relleno de su cristal fuera de un panel: en calma, el mas leve, para que quede en un susurro. */
    private int suelto() { return k.calma ? k.panel : k.cartaNeutra; }

    boolean enPanel() { return enPanel; }

    /** El sonido, encendido o apagado: cambia el dibujo del altavoz. */
    void encendido(boolean si) {
        if (encendido == si) return;
        encendido = si;
        invalidate();
    }

    boolean encendido() { return encendido; }

    /** El circulo de cristal que se ve, en px de la vista. */
    RectF rectCristal() {
        float lado = ui.px(CRISTAL_DP), x = (getWidth() - lado) / 2f, y = (getHeight() - lado) / 2f;
        return new RectF(x, y, x + lado, y + lado);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(resolveSize(ui.px(48), wSpec), resolveSize(ui.px(48), hSpec));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, d = ui.dp;
        int tinta = k.calma ? k.tenue : k.tintaCarta(JuegoCristal.NEUTRA);
        lleno.setColor(tinta);
        trazo.setColor(tinta);
        if (que == REGLAS) {
            texto.setColor(tinta);
            texto.setTextSize(22f * d);
            Paint.FontMetrics fm = texto.getFontMetrics();
            cv.drawText("?", cx, cy - (fm.ascent + fm.descent) / 2f, texto);
            return;
        }
        // El altavoz: su caja y su bocina, de una pieza
        float u = d;                                     // un dp
        float x0 = cx - 9.5f * u;
        forma.rewind();
        forma.moveTo(x0, cy - 3.2f * u);
        forma.lineTo(x0 + 4.2f * u, cy - 3.2f * u);
        forma.lineTo(x0 + 9.2f * u, cy - 7.6f * u);
        forma.lineTo(x0 + 9.2f * u, cy + 7.6f * u);
        forma.lineTo(x0 + 4.2f * u, cy + 3.2f * u);
        forma.lineTo(x0, cy + 3.2f * u);
        forma.close();
        cv.drawPath(forma, lleno);
        trazo.setStrokeWidth(Math.max(1.5f, 1.9f * u));
        float bx = x0 + 9.2f * u;
        if (encendido) {
            // Dos ondas que salen de la bocina
            r.set(bx - 4.4f * u, cy - 4.4f * u, bx + 4.4f * u, cy + 4.4f * u);
            cv.drawArc(r, -42f, 84f, false, trazo);
            r.set(bx - 8.4f * u, cy - 8.4f * u, bx + 8.4f * u, cy + 8.4f * u);
            cv.drawArc(r, -42f, 84f, false, trazo);
        } else {
            // Apagado: un aspa donde irian las ondas
            float ax = bx + 5.6f * u, q = 3.3f * u;
            cv.drawLine(ax - q, cy - q, ax + q, cy + q, trazo);
            cv.drawLine(ax - q, cy + q, ax + q, cy - q, trazo);
        }
    }
}
