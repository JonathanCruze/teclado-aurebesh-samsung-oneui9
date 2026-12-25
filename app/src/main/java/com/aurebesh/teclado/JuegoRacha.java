package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/**
 * La racha del modo zen: las partidas que el jugador lleva ganadas seguidas ({@link JuegoBanco#racha}), junto a sus
 * puntos del tanteo. Una llama pequena, del color del punto encendido, y pegado a ella el numero; nada mas. Con la
 * racha a cero la vista no esta: ni pinta ni ocupa.
 *
 * <p>La mesa la pone en el sitio libre que haya al lado de los puntos ({@link #colocar}) y no mueve nada por ella. No
 * se toca, no se anima y no la ofrece un lector de pantalla: la racha la dice la descripcion del tanteo.
 */
final class JuegoRacha extends View {

    /** Lo mas que se ensena: una racha mayor se queda en este numero (la guardada sigue contando). */
    static final int A_LA_VISTA = 999;
    /** El aire hasta los puntos (o el nombre) del jugador, y lo menos que puede quedar hasta cualquier cosa, en dp. */
    static final float APARTE_DP = 14f, APARTE_MIN_DP = 8f;
    /** La letra mas pequena del numero, en dp: la de los numeros pequenos de la mesa donde hay poco sitio. */
    static final float LETRA_MIN_DP = 10f;

    /** La llama en un cuadro de alto 1: su ancho; y la letra del numero y la llama, en diametros de un punto del tanteo. */
    private static final float ANCHO_LLAMA = 0.8f, LETRA = 1.2f, LLAMA = 1.28f;
    /** Lo mas alta que sale la llama, en dp: donde los puntos son grandes no crece con ellos. */
    private static final float LLAMA_MAX_DP = 17f;

    private final JuegoUi ui;
    private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path llama = new Path();
    private final Rect cifra = new Rect();
    private int n;
    private float letra, altoLlama, hueco;               // con la ultima colocacion, en px

    JuegoRacha(JuegoUi ui) {
        super(ui.c);
        this.ui = ui;
        tinta.setColor(ui.k.tinta);
        tinta.setTypeface(ui.medio);
        setVisibility(INVISIBLE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Las partidas ganadas seguidas; con 0 la vista desaparece. Donde va lo dice despues la mesa. */
    void poner(int partidas) {
        if (n == partidas) return;
        n = partidas;
        invalidate();
    }

    int partidas() { return n; }

    /** El numero tal como se ve. */
    String texto() { return String.valueOf(Math.min(n, A_LA_VISTA)); }

    /**
     * La pone junto a los puntos, a la altura {@code cy} y con el tamano que pide un punto de ese diametro (el numero,
     * ademas, con la letra del sistema). {@code borde}: el canto de lo que tiene al lado; {@code fin}: hasta donde esta
     * libre, a su izquierda o a su derecha segun cual sea mayor. Si no cabe a su tamano encoge, primero el aire y luego
     * la letra; si ni asi, no sale. Todo en px de la mesa. Devuelve si cabe.
     */
    boolean colocar(float borde, float fin, float cy, float punto) {
        float d = ui.dp, minimo = APARTE_MIN_DP * d, sitio = Math.abs(fin - borde) - 2 * minimo;
        float sistema = Math.max(1f, Math.min(1.3f, ui.c.getResources().getConfiguration().fontScale));
        medidas(punto, Math.max(LETRA_MIN_DP * d, punto * LETRA * sistema));
        float ancho = ancho();
        while (ancho > sitio && letra > LETRA_MIN_DP * d) {
            medidas(punto, Math.max(LETRA_MIN_DP * d, letra - 0.25f * d));
            ancho = ancho();
        }
        if (n <= 0 || ancho > sitio) {
            if (getVisibility() != INVISIBLE) setVisibility(INVISIBLE);
            return false;
        }
        // Con sitio justo se arrima a lo suyo: de lo que sobra, un tercio a este lado y el resto al otro
        float aparte = Math.min(APARTE_DP * d, minimo + (sitio - ancho) / 3f), alto = Math.max(altoLlama, cifra.height()) + 2;
        float izq = fin < borde ? borde - aparte - ancho : borde + aparte;
        // Una vista va en px enteros: se redondea alejandose de lo que tiene al lado
        int x = fin < borde ? (int) Math.floor(izq) : (int) Math.ceil(izq), y = Math.round(cy - alto / 2f);
        layout(x, y, x + (int) Math.ceil(ancho), y + (int) Math.ceil(alto));
        if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
        invalidate();
        return true;
    }

    /** Lo que mide todo con esa letra: la llama encoge con el numero. */
    private void medidas(float punto, float tam) {
        letra = tam;
        altoLlama = Math.min(LLAMA_MAX_DP * ui.dp, Math.min(punto * LLAMA, tam * LLAMA / LETRA));
        hueco = 3 * ui.dp * Math.min(1f, tam / (13 * ui.dp));
        tinta.setTextSize(tam);
        tinta.getTextBounds("0", 0, 1, cifra);           // todas las cifras miden lo mismo de alto: el numero no baila al cambiar
    }

    private float ancho() { return altoLlama * ANCHO_LLAMA + hueco + tinta.measureText(texto()); }

    /** Donde cae la llama, en px de la vista. */
    RectF rectLlama() {
        float cy = getHeight() / 2f;
        return new RectF(0f, cy - altoLlama / 2f, altoLlama * ANCHO_LLAMA, cy + altoLlama / 2f);
    }

    /** Donde cae el numero, en px de la vista. */
    RectF rectNumero() {
        float x = altoLlama * ANCHO_LLAMA + hueco, cy = getHeight() / 2f;
        return new RectF(x, cy - cifra.height() / 2f, x + tinta.measureText(texto()), cy + cifra.height() / 2f);
    }

    /**
     * Una llama plana: dos lenguas (la alta, vencida a un lado, y una corta a la izquierda), la panza redonda y, dentro,
     * el hueco de su corazon. A este tamano son lo que la separa de una gota.
     */
    private static void trazar(Path p, float x, float y, float h) {
        p.rewind();
        p.setFillType(Path.FillType.EVEN_ODD);
        p.moveTo(x + 0.46f * h, y);
        p.cubicTo(x + 0.50f * h, y + 0.22f * h, x + 0.80f * h, y + 0.34f * h, x + 0.80f * h, y + 0.63f * h);
        p.cubicTo(x + 0.80f * h, y + 0.86f * h, x + 0.62f * h, y + h, x + 0.40f * h, y + h);
        p.cubicTo(x + 0.18f * h, y + h, x, y + 0.86f * h, x, y + 0.63f * h);
        p.cubicTo(x, y + 0.47f * h, x + 0.07f * h, y + 0.36f * h, x + 0.13f * h, y + 0.25f * h);
        p.cubicTo(x + 0.15f * h, y + 0.35f * h, x + 0.19f * h, y + 0.41f * h, x + 0.26f * h, y + 0.43f * h);
        p.cubicTo(x + 0.23f * h, y + 0.26f * h, x + 0.31f * h, y + 0.10f * h, x + 0.46f * h, y);
        p.close();
        p.moveTo(x + 0.42f * h, y + 0.52f * h);
        p.cubicTo(x + 0.44f * h, y + 0.62f * h, x + 0.56f * h, y + 0.65f * h, x + 0.56f * h, y + 0.76f * h);
        p.cubicTo(x + 0.56f * h, y + 0.84f * h, x + 0.49f * h, y + 0.88f * h, x + 0.41f * h, y + 0.88f * h);
        p.cubicTo(x + 0.32f * h, y + 0.88f * h, x + 0.26f * h, y + 0.83f * h, x + 0.26f * h, y + 0.75f * h);
        p.cubicTo(x + 0.26f * h, y + 0.65f * h, x + 0.38f * h, y + 0.62f * h, x + 0.42f * h, y + 0.52f * h);
        p.close();
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (n <= 0) return;
        RectF f = rectLlama(), c = rectNumero();
        trazar(llama, f.left, f.top, f.height());
        cv.drawPath(llama, tinta);
        cv.drawText(texto(), c.left, c.bottom - cifra.bottom, tinta);
    }
}
