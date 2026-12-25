package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Un numero suelto escrito con las cifras Aurebesh de la app (las mismas de la fila de numeros del teclado): el
 * saldo, un precio, una ficha de apuesta, la ronda, un contador "10/10" o una insignia "×2". Admite cifras y los
 * signos + − ± × /, que se dibujan claros, con barras. Para los lectores de pantalla el numero es siempre el normal
 * (su descripcion es el texto, salvo que se le ponga otra con {@link #describir}).
 *
 * <p>Con {@link #contarHasta} el valor cambia contando, con un pulso breve; sin animaciones en el sistema, cambia
 * y ya.
 */
final class JuegoCifra extends View {

    private final JuegoUi ui;
    private String texto = "";
    private boolean creditos;
    private float alto;                  // alto visible de las cifras, en px
    private int color;
    private int colorApagado;            // lo mismo, apagada: legible sobre el cristal con velo
    private int gravedad = Gravity.LEFT;
    private boolean descrita;
    private float pulso = 1f;
    private ValueAnimator cuenta;

    JuegoCifra(JuegoUi ui, float altoDp, int color) {
        super(ui.c);
        this.ui = ui;
        this.alto = altoDp * ui.dp;
        this.color = color;
        colorApagado = ui.k.tintaApagada(ui.k.cartaNeutra, color);
    }

    /**
     * Con true, el numero lleva delante el signo de los creditos ({@link JuegoCristal#CREDITOS}). Lo que se lee
     * ({@link #getText}) sigue siendo solo el numero.
     */
    void creditos(boolean si) {
        if (creditos == si) return;
        creditos = si;
        requestLayout();
        invalidate();
    }

    boolean creditos() { return creditos; }

    /** Lo que se dibuja: el numero y, si lo lleva, el signo de los creditos delante. */
    private String visto() { return creditos && texto.length() > 0 ? JuegoCristal.CREDITOS + texto : texto; }

    /** El numero a ensenar: cifras y, si acaso, los signos + − ± × /. */
    void poner(String s) {
        if (cuenta != null) cuenta.cancel();
        fijar(s == null ? "" : s);
    }

    void poner(int valor) { poner(String.valueOf(valor)); }

    private void fijar(String s) {
        if (!descrita) setContentDescription(s);
        if (s.equals(texto)) return;
        boolean otroAncho = s.length() != texto.length();
        texto = s;
        if (otroAncho) requestLayout();
        invalidate();
    }

    /** El numero tal como se lee (en cifras normales): lo que afirman las pruebas y oyen los lectores de pantalla. */
    CharSequence getText() { return texto; }

    /** Descripcion propia para lectores de pantalla (una frase con el numero normal). */
    void describir(CharSequence s) {
        descrita = true;
        setContentDescription(s);
    }

    void color(int nuevo) {
        if (color == nuevo) return;
        color = nuevo;
        colorApagado = ui.k.tintaApagada(ui.k.cartaNeutra, nuevo);
        invalidate();
    }

    int color() { return color; }

    /** El color con el que se pinta apagada, si no vale el de siempre. */
    void apagadaDe(int nuevo) {
        colorApagado = nuevo;
        invalidate();
    }

    /** Alto visible de las cifras, en dp. */
    void alto(float dps) {
        alto = dps * ui.dp;
        requestLayout();
        invalidate();
    }

    /** Donde cae el numero dentro de la vista: Gravity.LEFT, CENTER_HORIZONTAL o RIGHT. */
    void alinear(int g) {
        gravedad = g;
        invalidate();
    }

    /** Cambia a ese valor contando desde el actual, con un pulso; sin animaciones, de golpe. */
    void contarHasta(final int valor) {
        if (cuenta != null) cuenta.cancel();
        int desde;
        try {
            desde = Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            fijar(String.valueOf(valor));
            return;
        }
        if (desde == valor || !JuegoUi.animaciones() || !isAttachedToWindow()) {
            fijar(String.valueOf(valor));
            return;
        }
        final int inicio = desde;
        if (!descrita) setContentDescription(String.valueOf(valor));
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Math.min(700, 260 + 6L * Math.abs(valor - desde)));
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                String s = String.valueOf(Math.round(inicio + (valor - inicio) * f));
                boolean otroAncho = s.length() != texto.length();
                texto = s;
                pulso = 1f + 0.12f * (float) Math.sin(Math.PI * f);
                if (otroAncho) requestLayout();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (cuenta == a) cuenta = null;
                pulso = 1f;
                texto = String.valueOf(valor);
                requestLayout();
                invalidate();
            }
        });
        cuenta = a;
        a.start();
    }

    /** True si el numero no cabe a su tamano en el ancho que tiene la vista y se dibuja encogido. */
    boolean encogida() {
        float sitio = getWidth() - getPaddingLeft() - getPaddingRight();
        return sitio > 0 && ui.k.anchoNumero(visto(), alto) > sitio + 0.5f;
    }

    /** Px que quedan libres a cada lado del numero (a su tamano) dentro de la vista. */
    float holgura() {
        return (getWidth() - ui.k.anchoNumero(visto(), alto)) / 2f;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (cuenta != null) cuenta.end();
        super.onDetachedFromWindow();
    }

    /** El ancho que pediria la vista con las cifras de ese alto y ese relleno a cada lado, en px. */
    int anchoA(float altoDp, int relleno) {
        return Math.max((int) Math.ceil(ui.k.anchoNumero(visto(), altoDp * ui.dp)) + 2 * relleno, getSuggestedMinimumWidth());
    }

    /** El alto que pediria la vista con las cifras de ese alto y ese relleno arriba y abajo, en px. */
    int altoA(float altoDp, int relleno) {
        return Math.max((int) Math.ceil(altoDp * ui.dp * 1.3f) + 2 * relleno, getSuggestedMinimumHeight());
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        float ancho = ui.k.anchoNumero(visto(), alto);
        int w = (int) Math.ceil(ancho) + getPaddingLeft() + getPaddingRight();
        int h = (int) Math.ceil(alto * 1.3f) + getPaddingTop() + getPaddingBottom();
        w = Math.max(w, getSuggestedMinimumWidth());
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (texto.length() == 0) return;
        float sitio = getWidth() - getPaddingLeft() - getPaddingRight();
        float a = alto;
        float ancho = ui.k.anchoNumero(visto(), a);
        if (ancho > sitio && sitio > 0 && ancho > 0) {       // no cabe: se encoge
            a *= Math.max(0.4f, sitio / ancho);
            ancho = ui.k.anchoNumero(visto(), a);
        }
        float total = ancho;
        int g = gravedad & Gravity.HORIZONTAL_GRAVITY_MASK;
        float x = g == Gravity.CENTER_HORIZONTAL ? getPaddingLeft() + (sitio - total) / 2f
                : g == Gravity.RIGHT ? getWidth() - getPaddingRight() - total : getPaddingLeft();
        float cy = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom()) / 2f;
        int guardado = -1;
        if (pulso != 1f) {
            guardado = cv.save();
            cv.scale(pulso, pulso, x + ancho / 2f, cy);
        }
        ui.k.numero(cv, visto(), x, cy, a, isEnabled() ? color : colorApagado);
        if (guardado >= 0) cv.restoreToCount(guardado);
    }
}
