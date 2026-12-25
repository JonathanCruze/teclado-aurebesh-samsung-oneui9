package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Un tablero en pequeno, para la tienda: lo justo para reconocerlo de un vistazo. El clasico, dos franjas de cristal con
 * su total y su fila de cartas cada una; el Vintage, dos zonas de una mesa de metal con su lector y su rejilla; el Zensational, un total y
 * unas pocas cartas sueltas, sin nada mas. Se pinta con los colores del tema (en el
 * modo zen, con los suyos), menos el Vintage, que trae los de su tablero.
 */
final class JuegoMiniatura extends View {

    /** Proporcion de la miniatura: ancho / alto. */
    static final float PROPORCION = 1.24f;
    private static final int LADO = JuegoTablero.LADO;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG), trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF(), caja = new RectF();
    /** Las cartas del mazo principal, en pequeno: un gris de la tinta del tema que se recorta 3:1 de su mesa. */
    private final int gris;
    /** Una que suma y una que resta, igual de visibles (las del modo zen, sobre su negro, no lo eran). */
    private final int azul, rojo;
    private int tablero;
    private boolean apagada;

    JuegoMiniatura(JuegoUi ui, int tablero) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.tablero = tablero;
        gris = AppPalette.toward(AppPalette.blend(k.fondo, k.tinta, 0.42f), k.tinta, 3.0, franja());
        azul = AppPalette.toward(k.azul | 0xFF000000, k.tinta, 3.0, k.fondo | 0xFF000000);
        rojo = AppPalette.toward(k.rojo | 0xFF000000, k.tinta, 3.0, k.fondo | 0xFF000000);
        trazo.setStyle(Paint.Style.STROKE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);     // lo que es ya lo dice su fila
    }

    int tablero() { return tablero; }

    void poner(int otro) {
        tablero = otro;
        invalidate();
    }

    /** Apagada: aun no se puede comprar. Se oscurece con el mismo velo que una carta de la tienda. */
    void apagar(boolean si) {
        if (apagada == si) return;
        apagada = si;
        invalidate();
    }

    boolean apagada() { return apagada; }

    /** El color de una franja del clasico: la mesa con un punto de tinta. */
    private int franja() { return AppPalette.blend(k.fondo, k.tinta, 0.12f); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) w = ui.px(84);
        setMeasuredDimension(w, resolveSize(Math.round(w / PROPORCION), hSpec));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float u = w / 84f, radio = 10 * u;               // la unidad: un dp de la miniatura de una fila
        r.set(0, 0, w, h);
        lleno.setColor(k.fondo | 0xFF000000);
        cv.drawRoundRect(r, radio, radio, lleno);
        if (tablero == JuegoBanco.TABLERO_VINTAGE) vintage(cv, w, h, u);
        else if (tablero == JuegoBanco.TABLERO_ZEN) zensational(cv, w, h, u);
        else clasico(cv, w, h, u);
        // Un filo fino alrededor: la mesa se recorta del panel tambien en los temas claros
        float g = Math.max(1f, ui.dp);
        trazo.setColor(k.contraste ? 0xFFFFFFFF : AppPalette.alpha(k.tinta, 0x4D));
        trazo.setStrokeWidth(g);
        caja.set(g / 2f, g / 2f, w - g / 2f, h - g / 2f);
        cv.drawRoundRect(caja, radio, radio, trazo);
        if (apagada) {
            r.set(0, 0, w, h);
            k.velar(cv, r, radio, k.velo);
        }
    }

    private void carta(Canvas cv, float x, float y, float cw, float ch, int color) {
        r.set(x, y, x + cw, y + ch);
        lleno.setColor(color);
        cv.drawRoundRect(r, cw * 0.18f, cw * 0.18f, lleno);
    }

    /**
     * La mesa de frente: dos franjas a todo el ancho, una encima de otra, cada una con su total y su fila de seis casillas
     * (con carta o sin ella), y entre las dos los puntos del tanteo. La de abajo, la del jugador, con el filo de su turno.
     */
    private void clasico(Canvas cv, float w, float h, float u) {
        float m = 6 * u, arriba = 4.5f * u, entre = 6.5f * u, alto = (h - 2 * arriba - entre) / 2f, margen = 3.6f * u;
        float sep = 1.8f * u, cw = (w - 2 * m - 2 * margen - (JuegoTablero.FILA - 1) * sep) / JuegoTablero.FILA, ch = 11f * u;
        float g = Math.max(1f, 1.1f * u);
        for (int j = 0; j < 2; j++) {
            float y = arriba + j * (alto + entre);
            r.set(m, y, w - m, y + alto);
            lleno.setColor(franja());
            cv.drawRoundRect(r, 4.5f * u, 4.5f * u, lleno);
            if (j == 1) {
                r.inset(g / 2f, g / 2f);
                trazo.setColor(k.calma ? gris : k.acentoTrazo);
                trazo.setStrokeWidth(g);
                cv.drawRoundRect(r, 4.5f * u - g / 2f, 4.5f * u - g / 2f, trazo);
            }
            float yFila = y + alto - margen + 0.4f * u - ch, altoTotal = 6.8f * u;
            k.numero(cv, j == 0 ? "12" : "17", m + margen, (y + yFila) / 2f + 0.4f * u, altoTotal, k.tinta);
            for (int i = 0; i < JuegoTablero.FILA; i++) {
                float x = m + margen + i * (cw + sep);
                if (i < (j == 0 ? 3 : 4)) {
                    carta(cv, x, yFila, cw, ch, j == 0 && i == 2 ? rojo : j == 1 && i == 3 ? azul : gris);
                    continue;
                }
                float fino = Math.max(1f, 0.7f * u);
                caja.set(x + fino / 2f, yFila + fino / 2f, x + cw - fino / 2f, yFila + ch - fino / 2f);
                trazo.setColor(k.contraste ? 0xFFFFFFFF : AppPalette.alpha(gris, 0xA6));
                trazo.setStrokeWidth(fino);
                cv.drawRoundRect(caja, cw * 0.18f, cw * 0.18f, trazo);
            }
        }
        // El tanteo: tres puntos por jugador, con uno ganado cada uno
        float radio = 1.15f * u, paso = 4.4f * u, cy = h / 2f;
        for (int i = 0; i < 6; i++) {
            float cx = w / 2f + (i < 3 ? -(3 - i) * paso : (i - 2) * paso);
            boolean ganada = i == 0 || i == 5;
            lleno.setColor(ganada ? k.calma ? gris : k.acentoTrazo : AppPalette.alpha(gris, 0xA6));
            cv.drawCircle(cx, cy, ganada ? radio * 1.2f : radio, lleno);
        }
    }

    /**
     * La mesa de metal con sus dos zonas, una junto a otra: su canal de luz, el lector con el total y la rejilla de 3 x 3 con
     * sus casillas, haya carta o no. Con los colores de ese tablero ({@link JuegoRetro}); en el modo zen, donde nada puede
     * salirse de las brasas, con los de la casa.
     */
    private void vintage(Canvas cv, float w, float h, float u) {
        boolean brasas = k.calma;
        if (retro == null && !brasas) retro = new JuegoRetro(JuegoRetro.paleta(ui.pal), ui.dp);
        if (!brasas) {
            r.set(0, 0, w, h);
            lleno.setColor(retro.mesa);
            cv.drawRoundRect(r, 10 * u, 10 * u, lleno);
        }
        int cHueco = brasas ? 0 : retro.hueco, cVisor = brasas ? 0xFF000000 : retro.visor, cTotal = brasas ? k.tinta : retro.visorTinta;
        int cFicha = brasas ? gris : retro.ficha, cSuma = brasas ? azul : esmalte(true), cResta = brasas ? rojo : esmalte(false);
        float m = 5 * u, entre = 5 * u, ancho = (w - 2 * m - entre) / 2f, alto = h - 2 * m, dentro = 4 * u;
        if (!brasas && !k.contraste) {
            // La franja de pintura vieja, entre las dos zonas
            lleno.setColor(retro.pinturaVieja);
            cv.drawRect(w / 2f - 0.9f * u, m + 3 * u, w / 2f + 0.9f * u, h - m - 3 * u, lleno);
        }
        for (int j = 0; j < 2; j++) {
            float x = m + j * (ancho + entre), g = Math.max(1f, 1.3f * u);
            // El canal de luz de la zona, con sus esquinas cortadas: encendido el de quien tiene el turno
            boolean turno = j == 0;
            if (!brasas) {
                canal(x, m, ancho, alto, 0f, 4.5f * u);
                lleno.setColor(retro.chapa);
                cv.drawPath(contorno, lleno);
                trazo.setColor(k.contraste ? 0xFF000000 : retro.marcoSombra);
                trazo.setStrokeWidth(g * 1.9f);
                canal(x, m, ancho, alto, g / 2f, 4.5f * u);
                cv.drawPath(contorno, trazo);
            }
            trazo.setColor(brasas ? gris : turno ? retro.filoTurno : k.contraste ? 0xFFFFFFFF : AppPalette.toward(retro.metal, retro.fichaTinta, 1.9, retro.mesa));
            trazo.setStrokeWidth(turno ? g : g * 0.7f);
            canal(x, m, ancho, alto, g / 2f, 4.5f * u);
            cv.drawPath(contorno, trazo);
            // El lector, a todo lo ancho, con su visera
            float altoVisor = 12.5f * u, y = m + dentro;
            r.set(x + dentro, y, x + ancho - dentro, y + altoVisor);
            lleno.setColor(cVisor);
            cv.drawRoundRect(r, u, u, lleno);
            if (!brasas && !k.contraste) {
                lleno.setColor(retro.metal);
                cv.drawRect(r.left - 0.4f * u, r.top - 0.4f * u, r.right + 0.4f * u, r.top + 1.1f * u, lleno);
            }
            k.numeroCentrado(cv, j == 0 ? "17" : "12", r.centerX(), r.centerY() + (brasas ? 0f : 0.5f * u), 8f * u, r.width() - 4 * u, cTotal);
            // Y la rejilla
            float sep = 1.6f * u, arriba = y + altoVisor + 2.2f * u;
            float cw = (ancho - 2 * dentro - (LADO - 1) * sep) / LADO, ch = (m + alto - dentro - arriba - (LADO - 1) * sep) / LADO;
            for (int i = 0; i < LADO * LADO; i++) {
                float cx = x + dentro + (i % LADO) * (cw + sep), cy = arriba + (i / LADO) * (ch + sep);
                boolean puesta = i < (j == 0 ? 5 : 4);
                r.set(cx, cy, cx + cw, cy + ch);
                if (puesta || cHueco != 0) {
                    lleno.setColor(!puesta ? cHueco : j == 0 && i == 3 ? cSuma : j == 1 && i == 2 ? cResta : cFicha);
                    cv.drawRoundRect(r, 0.8f * u, 0.8f * u, lleno);
                }
                if (!puesta && (cHueco == 0 || k.contraste)) {
                    float f = Math.max(1f, 0.9f * u);
                    trazo.setColor(AppPalette.alpha(gris, 0xA6));
                    trazo.setStrokeWidth(f);
                    cv.drawRect(cx + f / 2f, cy + f / 2f, cx + cw - f / 2f, cy + ch - f / 2f, trazo);
                }
            }
        }
    }

    private final android.graphics.Path contorno = new android.graphics.Path();

    /** El contorno de una zona de la mesa de metal: un rectangulo con las cuatro esquinas cortadas, metido {@code g} px. */
    private void canal(float x, float y, float w, float h, float g, float c) {
        contorno.rewind();
        contorno.moveTo(x + c, y + g);
        contorno.lineTo(x + w - c, y + g);
        contorno.lineTo(x + w - g, y + c);
        contorno.lineTo(x + w - g, y + h - c);
        contorno.lineTo(x + w - c, y + h - g);
        contorno.lineTo(x + c, y + h - g);
        contorno.lineTo(x + g, y + h - c);
        contorno.lineTo(x + g, y + c);
        contorno.close();
    }

    private JuegoRetro retro;                            // los colores del Vintage, si se pinta

    /** El esmalte de una carta que suma o que resta en el Vintage. */
    private int esmalte(boolean suma) { return k.contraste ? suma ? azul : rojo : JuegoRetro.esmalte(ui.pal.dark, suma); }

    /** Un total y tres cartas sueltas. Nada mas. */
    private void zensational(Canvas cv, float w, float h, float u) {
        float alto = 16 * u, ancho = k.anchoNumero("17", alto);
        float cw = 7 * u, ch = cw / JuegoUi.PROPORCION, hueco = 2.5f * u, cartas = 3 * cw + 2 * hueco, aire = 6 * u;
        float x = (w - ancho - aire - cartas) / 2f, cy = h / 2f;
        k.numero(cv, "17", x, cy, alto, k.tinta);
        x += ancho + aire;
        for (int i = 0; i < 3; i++) carta(cv, x + i * (cw + hueco), cy - ch / 2f, cw, ch, i == 2 ? azul : gris);
    }
}
