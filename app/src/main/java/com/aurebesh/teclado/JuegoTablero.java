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

/**
 * El tablero de la mesa, dibujado en Canvas: las dos zonas lado a lado, la del jugador a la izquierda y la del
 * rival a la derecha. Cada zona lleva el nombre, las tres marcas de rondas ganadas, el total grande, una rejilla de
 * tres por tres con los nueve huecos de la mesa y, al pie, el estado (de quien es el turno, quien se ha plantado o
 * pasado). La zona del rival ensena ademas su mano boca abajo: cuatro dorsos pequenos, o el hueco de las ya jugadas.
 *
 * <p>La vista pinta siempre el estado real de la {@link JuegoPartida}; lo unico que anima es la carta que acaba de
 * llegar a una mesa (cae desde arriba si se robo, sube desde abajo si salio de la mano) y el total, que da un
 * pequeno salto. La zona con el turno y la que gana la ronda se marcan con el acento del tema.
 *
 * <p>El tamano de las cartas sale del ancho y del alto disponibles, sin deformarlas: en un telefono manda el ancho
 * y en apaisado o en un plegable desplegado, el alto.
 */
final class JuegoTablero extends View {

    private final JuegoUi ui;
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float sp;

    private JuegoPartida p;
    private final String[] nombre = {"", ""};
    private final String[] pie = {"", ""};
    private final int[] colorPie = new int[2];
    private int activo = JuegoPartida.NADIE;
    private int ganador = JuegoPartida.NADIE;

    // Geometria, en px
    private float cw, ch, sep, margen, fila1, fila2, filaPie, zonaW, zonaH, entre, x0, escala;

    // La carta que esta llegando a cada mesa
    private final int[] llega = {-1, -1};
    private final float[] t = {1f, 1f};
    private final boolean[] deMano = new boolean[2];
    private final ValueAnimator[] anim = new ValueAnimator[2];

    JuegoTablero(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
        sp = ui.c.getResources().getDisplayMetrics().scaledDensity;
        trazo.setStyle(Paint.Style.STROKE);
        setFocusable(true);
    }

    /** La partida que pinta y los nombres de las dos zonas. */
    void partida(JuegoPartida partida, String humano, String rival) {
        p = partida;
        nombre[JuegoPartida.HUMANO] = humano;
        nombre[JuegoPartida.RIVAL] = rival;
        invalidate();
    }

    /** Zona con el turno, zona que gano la ronda recien acabada (o NADIE) y el texto y color del pie de cada una. */
    void estado(int activo, int ganador, String pieHumano, int colorHumano, String pieRival, int colorRival) {
        this.activo = activo;
        this.ganador = ganador;
        pie[JuegoPartida.HUMANO] = pieHumano;
        pie[JuegoPartida.RIVAL] = pieRival;
        colorPie[JuegoPartida.HUMANO] = colorHumano;
        colorPie[JuegoPartida.RIVAL] = colorRival;
        invalidate();
    }

    /** La ultima carta de la mesa de ese jugador acaba de llegar: se anima su entrada y el salto del total. */
    void llegada(final int jugador, boolean deLaMano) {
        if (anim[jugador] != null) anim[jugador].cancel();
        if (p == null || p.enMesa(jugador) == 0 || !JuegoUi.animaciones()) {
            llega[jugador] = -1;
            t[jugador] = 1f;
            invalidate();
            return;
        }
        llega[jugador] = p.enMesa(jugador) - 1;
        deMano[jugador] = deLaMano;
        t[jugador] = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(300);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                t[jugador] = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (anim[jugador] == a) {
                    anim[jugador] = null;
                    llega[jugador] = -1;
                    t[jugador] = 1f;
                    invalidate();
                }
            }
        });
        anim[jugador] = a;
        a.start();
    }

    /** Ancho de una carta de la mesa con la ultima medida, en px (para pruebas y para emparejar tamanos). */
    float anchoCarta() { return cw; }

    @Override
    protected void onDetachedFromWindow() {
        for (int j = 0; j < 2; j++) if (anim[j] != null) anim[j].cancel();
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ medida

    private void calcular(float w, float hMax) {
        float k = ui.dp;
        entre = 8 * k;
        margen = 8 * k;
        sep = 5 * k;
        float zw = (w - entre) / 2f;
        cw = Math.min((zw - 2 * margen - 2 * sep) / 3f, 104 * k);
        for (int vuelta = 0; vuelta < 3; vuelta++) {
            escala = Math.max(0.8f, Math.min(1.45f, cw / (54 * k)));
            fila1 = 24 * k * escala;
            fila2 = 44 * k * escala;
            filaPie = 26 * k * escala;
            ch = cw / JuegoUi.PROPORCION;
            float fijo = fila1 + fila2 + filaPie + 2 * margen + 2 * sep;
            if (fijo + 3 * ch <= hMax) break;
            ch = Math.max(24 * k, (hMax - fijo) / 3f);
            cw = ch * JuegoUi.PROPORCION;
        }
        ch = cw / JuegoUi.PROPORCION;
        zonaW = 3 * cw + 2 * sep + 2 * margen;
        zonaH = fila1 + fila2 + filaPie + 2 * margen + 2 * sep + 3 * ch;
        // Si sobra alto (telefonos largos), las filas de texto se estiran un poco: el total sale mas grande
        float extra = Math.min(hMax - zonaH, 44 * k * escala);
        if (extra > 0) {
            fila1 += extra * 0.2f;
            fila2 += extra * 0.5f;
            filaPie += extra * 0.3f;
            zonaH += extra;
        }
        x0 = (w - (2 * zonaW + entre)) / 2f;
    }

    /** Ancho que ocupan las dos zonas juntas con la ultima medida, en px. */
    int anchoZonas() { return Math.round(2 * zonaW + entre); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int modo = MeasureSpec.getMode(hSpec);
        float hMax = modo == MeasureSpec.UNSPECIFIED ? 100000f : MeasureSpec.getSize(hSpec);
        calcular(w, hMax);
        int h = modo == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hSpec) : (int) Math.ceil(zonaH);
        setMeasuredDimension(w, h);
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || zonaW <= 0) return;
        float y0 = Math.max(0f, (getHeight() - zonaH) / 2f);
        for (int j = 0; j < 2; j++) zona(cv, j, x0 + j * (zonaW + entre), y0);
    }

    private void zona(Canvas cv, int j, float zx, float zy) {
        float k = ui.dp;
        boolean marcada = activo == j || ganador == j;

        // Fondo y canto de la zona
        float radio = 14 * k;
        float grosor = (ganador == j ? 3f : marcada ? 2f : 1f) * k;
        relleno.setColor(ganador == j ? AppPalette.blend(ui.zona, ui.acentoFondo, 0.08f) : ui.zona);
        r.set(zx, zy, zx + zonaW, zy + zonaH);
        cv.drawRoundRect(r, radio, radio, relleno);
        trazo.setColor(marcada ? ui.acentoFondo : ui.zonaCanto);
        trazo.setStrokeWidth(grosor);
        r.inset(grosor / 2f, grosor / 2f);
        cv.drawRoundRect(r, radio, radio, trazo);

        float ix = zx + margen + 2 * k;
        float derecha = zx + zonaW - margen - 2 * k;

        // Fila 1: nombre y las tres marcas de rondas ganadas
        float d = 9.5f * k * escala, hueco = 5 * k * escala;
        float cy1 = zy + margen + fila1 / 2f;
        for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) {
            float cx = derecha - d / 2f - (JuegoPartida.RONDAS_PARA_GANAR - 1 - i) * (d + hueco);
            if (i < p.rondasGanadas(j)) {
                relleno.setColor(ui.acentoFondo);
                cv.drawCircle(cx, cy1, d / 2f, relleno);
            } else {
                relleno.setColor(ui.hueco);
                cv.drawCircle(cx, cy1, d / 2f, relleno);
                trazo.setColor(ui.huecoCanto);
                trazo.setStrokeWidth(Math.max(1f, 1.2f * k));
                cv.drawCircle(cx, cy1, d / 2f - 0.6f * k, trazo);
            }
        }
        float marcas = JuegoPartida.RONDAS_PARA_GANAR * d + (JuegoPartida.RONDAS_PARA_GANAR - 1) * hueco;
        texto.setTypeface(ui.medio);
        texto.setTextAlign(Paint.Align.LEFT);
        texto.setTextSize(Math.min(14.5f * sp * escala, fila1 * 0.60f));
        texto.setColor(activo == j ? ui.tinta : ui.tenue);
        CharSequence n = TextUtils.ellipsize(nombre[j], texto, Math.max(0f, derecha - ix - marcas - 8 * k), TextUtils.TruncateAt.END);
        cv.drawText(n, 0, n.length(), ix, lineaBase(cy1), texto);

        // Fila 2: el total, y en la zona del rival su mano boca abajo
        float cy2 = zy + margen + fila1 + fila2 / 2f;
        int total = p.total(j);
        texto.setTypeface(ui.negrita);
        texto.setTextSize(Math.min(42f * sp * escala, fila2 * 0.80f));
        texto.setColor(total > JuegoPartida.OBJETIVO ? ui.malFondo : p.plantado(j) ? ui.acentoTextoFondo : ui.tinta);
        String cifra = String.valueOf(total);
        float salto = llega[j] >= 0 ? 1f + 0.24f * (1f - suave(t[j])) : 1f;
        int guardado = cv.save();
        cv.scale(salto, salto, ix + texto.measureText(cifra) / 2f, cy2);
        cv.drawText(cifra, ix, lineaBase(cy2), texto);
        cv.restoreToCount(guardado);
        if (j == JuegoPartida.RIVAL) {
            float mw = 15 * k * escala, mh = mw / JuegoUi.PROPORCION, mg = 4 * k * escala;
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                float mx = derecha - (JuegoPartida.MANO - i) * mw - (JuegoPartida.MANO - 1 - i) * mg;
                r.set(mx, cy2 - mh / 2f, mx + mw, cy2 + mh / 2f);
                if (p.usada(j, i)) ui.hueco(cv, r);
                else ui.dorso(cv, r);
            }
        }

        // La rejilla de tres por tres
        float gx = zx + margen, gy = zy + margen + fila1 + fila2;
        int n9 = p.enMesa(j);
        for (int i = 0; i < JuegoPartida.MESA_MAX; i++) {
            hueco(i, gx, gy);
            if (i < n9 && !(i == llega[j] && t[j] < 1f)) {
                ui.carta(cv, r, p.cartaMesa(j, i) == null ? JuegoUi.PRINCIPAL : p.cartaMesa(j, i).tipo,
                        JuegoUi.rotuloMesa(p.valorMesa(j, i), p.cartaMesa(j, i)));
            } else {
                ui.hueco(cv, r);
            }
        }
        if (llega[j] >= 0 && llega[j] < n9 && t[j] < 1f) {
            int i = llega[j];
            hueco(i, gx, gy);
            float e = suave(t[j]);
            float desde = deMano[j] ? ch * 1.15f : -ch * 0.9f;
            float tam = 0.72f + 0.28f * e;
            int capa = cv.saveLayerAlpha(r.left - cw, r.top - 2 * ch, r.right + cw, r.bottom + 2 * ch, Math.round(255 * Math.min(1f, t[j] * 3f)));
            cv.translate(0, (1f - e) * desde);
            cv.scale(tam, tam, r.centerX(), r.centerY());
            ui.carta(cv, r, p.cartaMesa(j, i) == null ? JuegoUi.PRINCIPAL : p.cartaMesa(j, i).tipo,
                    JuegoUi.rotuloMesa(p.valorMesa(j, i), p.cartaMesa(j, i)));
            cv.restoreToCount(capa);
        }

        // Pie: el estado de la zona
        if (pie[j] != null && pie[j].length() > 0) {
            texto.setTypeface(ui.medio);
            texto.setTextAlign(Paint.Align.CENTER);
            texto.setTextSize(Math.min(14.5f * sp * escala, filaPie * 0.56f));
            texto.setColor(colorPie[j]);
            CharSequence s = TextUtils.ellipsize(pie[j], texto, zonaW - 2 * margen, TextUtils.TruncateAt.END);
            cv.drawText(s, 0, s.length(), zx + zonaW / 2f, lineaBase(zy + zonaH - margen - filaPie / 2f + 1.5f * k), texto);
        }
    }

    /** Deja en {@code r} el hueco i de una rejilla que empieza en (gx, gy). */
    private void hueco(int i, float gx, float gy) {
        float x = gx + (i % 3) * (cw + sep), y = gy + (i / 3) * (ch + sep);
        r.set(x, y, x + cw, y + ch);
    }

    /** Linea base para que el texto del pincel quede centrado en vertical en cy. */
    private float lineaBase(float cy) {
        Paint.FontMetrics fm = texto.getFontMetrics();
        return cy - (fm.ascent + fm.descent) / 2f;
    }

    /** Frenado suave: rapido al principio y lento al llegar. */
    private static float suave(float x) {
        float inv = 1f - x;
        return 1f - inv * inv * inv;
    }
}
