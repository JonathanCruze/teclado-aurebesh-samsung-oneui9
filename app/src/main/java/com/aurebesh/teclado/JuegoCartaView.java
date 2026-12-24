package com.aurebesh.teclado;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Una carta como vista propia: la mano del jugador en la mesa, la eleccion de signo, la tienda, el editor del mazo
 * y las muestras de las reglas. Se puede tocar, tiene su descripcion para lectores de pantalla y se dibuja con la
 * unica rutina de cartas del juego, {@link JuegoCristal#carta}: una ficha de cristal, neutra si es del mazo
 * principal, azul si suma, roja si resta y partida en diagonal si es doble, con el signo siempre escrito y el valor
 * en cifras Aurebesh. La carta guarda su proporcion dentro de la vista, centrada; el alto que pide sale del ancho
 * que le dan. Gastada, queda como un hueco tenue.
 *
 * <p><b>El liquido.</b> Las cartas de la mano en la mesa llevan liquido dentro ({@link #conLiquido}), como los
 * paneles: unas manchas de un tono mas hondo de su propio color que se mueven despacio bajo el esmerilado. El reloj
 * no es suyo, es el de la mesa ({@link #mover} y {@link #gota}). Mientras el liquido se mueve, de la carta solo se
 * repintan el color y el liquido; lo de encima (esmerilado, canto, cifra, velo y anillo) se pinta una vez y se
 * guarda, y solo se rehace cuando algo de la carta cambia.
 */
final class JuegoCartaView extends View {

    private final JuegoUi ui;
    private final RectF r = new RectF();
    private JuegoCarta carta;
    private boolean gastada;     // ya se jugo: queda el hueco
    private boolean apagada;     // ahora no se puede usar: rebajada
    private boolean elegida;     // anillo de acento
    private boolean senalada;    // la pista: jugada ahora, deja en 20 justos (su borde brilla)
    private float destello;      // lo que el brillo de la pista pasa de su reposo mientras aparece (0 = en reposo)
    private ValueAnimator animPista;
    private float anchoMaxPx;    // 0 = sin tope
    private int principal;       // > 0: en vez de una carta de mano, una del mazo principal con ese valor (las reglas)
    private float temblor;       // desplazamiento lateral del "no se puede", en px
    private ValueAnimator anim;

    private boolean mojada;      // lleva liquido dentro (las cartas de mano de la mesa)
    private int semilla;
    private int tipoLiquido = SIN_LIQUIDO;
    private JuegoCristal.Liquido liquido;
    private boolean moviendo;
    /** Lo de encima del liquido, ya pintado, mientras el liquido se mueve (ver {@link #invalidate()}). */
    private Bitmap fijo;
    private Canvas lienzoFijo;
    private boolean fijoAlDia;
    private int pintadas;
    private static final int SIN_LIQUIDO = -99;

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
        ajustarLiquido();
        invalidate();
    }

    /** Ensena una carta del mazo principal con ese valor (1 a 10), en cristal neutro: la muestra de las reglas. */
    void ponerPrincipal(int valor) {
        carta = null;
        gastada = false;
        principal = valor;
        ajustarLiquido();
        invalidate();
    }

    // ------------------------------------------------------------------ el liquido

    /** Esta carta lleva liquido dentro; {@code semilla} decide por donde se mueven sus manchas (cada carta, las suyas). */
    void conLiquido(int semilla) {
        mojada = true;
        this.semilla = semilla;
        ajustarLiquido();
        invalidate();
    }

    /** El liquido que toca a la carta que ensena ahora: ninguno si no lo lleva, si esta gastada o si el tema no lo tiene. */
    private void ajustarLiquido() {
        int tipo = mojada && carta != null && !gastada && principal == 0 ? carta.tipo : SIN_LIQUIDO;
        if (tipo == tipoLiquido) return;
        tipoLiquido = tipo;
        liquido = tipo == SIN_LIQUIDO ? null : ui.k.liquidoCarta(tipo, semilla);
        if (liquido == null) {
            fijo = null;
            lienzoFijo = null;
        } else if (moviendo) {
            liquido.avanzar(SystemClock.uptimeMillis(), 0f);
        }
    }

    /**
     * La mesa pone en marcha ({@code si}) o para el liquido de sus cartas, con las mismas reglas que el de los
     * paneles: solo a la vista, con las animaciones del sistema encendidas y sin ahorro de bateria. Parado se queda
     * como estaba.
     */
    void mover(boolean si) {
        if (moviendo == si) return;
        moviendo = si;
        if (si) {
            if (liquido != null) liquido.avanzar(SystemClock.uptimeMillis(), 0f);
        } else {
            if (liquido != null) liquido.parar();
            fijo = null;                                 // lo guardado solo hace falta mientras el liquido se mueve
            lienzoFijo = null;
        }
        invalidate();
    }

    /** Un paso del liquido, que da el reloj de la mesa: mas despacio en la carta que ahora no se puede jugar. */
    void gota(long ahora) {
        if (!moviendo || liquido == null) return;
        liquido.avanzar(ahora, (apagada ? 0.45f : 1.25f) * ui.k.ritmo);
        super.invalidate();                              // solo se mueve el liquido: lo de encima, guardado, sigue valiendo
    }

    /** True mientras el liquido de esta carta se esta moviendo. */
    boolean moviendo() { return moviendo && liquido != null; }

    /** El liquido de esta carta, o null si no lo lleva (gastada, tema de alto contraste, carta de otra pantalla). */
    JuegoCristal.Liquido liquido() { return liquido; }

    /** Cuantas veces se ha pintado lo de encima de la carta (para las pruebas: los pasos del liquido no lo repintan). */
    int pintadas() { return pintadas; }

    /**
     * Cualquier cambio de lo que pinta la carta pasa por aqui y deja caducado lo guardado. El paso del liquido no:
     * ese repinta sin tocarlo (ver {@link #gota}).
     */
    @Override
    public void invalidate() {
        fijoAlDia = false;
        super.invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        fijo = null;
        lienzoFijo = null;
        fijoAlDia = false;
    }

    JuegoCarta carta() { return carta; }
    boolean gastada() { return gastada; }
    boolean apagada() { return apagada; }
    boolean elegida() { return elegida; }
    boolean senalada() { return senalada; }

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

    private boolean cifraSobreVelo;
    /** Con true, cuando no se puede jugar el velo oscurece el cristal pero no la cifra (con lo minimo y con el retro es siempre asi). */
    void cifraSobreVelo(boolean si) {
        if (cifraSobreVelo == si) return;
        cifraSobreVelo = si;
        invalidate();
    }

    void elegir(boolean si) {
        if (elegida == si) return;
        elegida = si;
        invalidate();
    }

    /** Cuanto dura el destello con el que aparece la pista, en ms. */
    static final long DESTELLO_MS = 720;

    /**
     * Pone o quita la pista de esta carta (jugarla ahora deja en 20 justos): su borde brilla, muy suave. Al
     * aparecer da un solo destello (el brillo sube y vuelve a su reposo) y ya no se mueve mas; sin animaciones en
     * el sistema, aparece ya en reposo.
     */
    void senalar(boolean si) {
        if (senalada == si) return;
        senalada = si;
        if (animPista != null) animPista.cancel();
        destello = 0f;
        if (si && !apagada && JuegoUi.animaciones() && isAttachedToWindow()) {
            final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(DESTELLO_MS);
            a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator v) {
                    float f = (Float) v.getAnimatedValue();
                    // Sube deprisa (el primer cuarto) y vuelve despacio a su reposo
                    destello = f >= 1f ? 0f : f < 0.25f ? f / 0.25f : (float) Math.pow(1f - (f - 0.25f) / 0.75f, 2.0);
                    invalidate();
                }
            });
            animPista = a;
            a.start();
        }
        invalidate();
    }

    /** True mientras dura el destello con el que aparece la pista. */
    boolean destellando() { return animPista != null && animPista.isRunning(); }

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
        final float vaiven = (ui.k.minimo ? 2f : 5f) * ui.dp;   // con lo minimo, apenas un meneo
        a.setDuration(ui.k.minimo ? 420 : 260);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                temblor = (float) Math.sin(f * Math.PI * 4) * (1f - f) * vaiven;
                invalidate();
            }
        });
        anim = a;
        a.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        if (animPista != null) animPista.cancel();
        temblor = 0f;
        destello = 0f;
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
            if (!ui.k.minimo || !mojada) ui.k.hueco(cv, r);   // con lo minimo, en la mano de la mesa la carta jugada no deja marco
            return;
        }
        int guardado = cv.save();
        if (temblor != 0f) cv.translate(temblor, 0f);
        if (isPressed() && isClickable()) cv.scale(0.96f, 0.96f, r.centerX(), r.centerY());
        // Lo que ahora no se puede jugar se oscurece con un velo (y pierde su halo): no es solo transparencia
        ui.k.cartaFondo(cv, r, carta.tipo, !apagada);
        if (liquido != null) ui.k.cartaLiquido(cv, r, carta.tipo, liquido);
        if (liquido == null || !moviendo || getWidth() <= 0 || getHeight() <= 0) {
            encima(cv);                                  // sin liquido en marcha se pinta directamente
        } else {
            if (fijo == null || fijo.getWidth() != getWidth() || fijo.getHeight() != getHeight()) {
                fijo = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
                lienzoFijo = new Canvas(fijo);
                fijoAlDia = false;
            }
            if (!fijoAlDia) {
                fijo.eraseColor(0);
                encima(lienzoFijo);
                fijoAlDia = true;
            }
            cv.drawBitmap(fijo, 0f, 0f, null);
        }
        cv.restoreToCount(guardado);
    }

    /** Lo que la carta pinta encima de su color (y de su liquido): esmerilado, canto, cifra, velo, la pista y el anillo de elegida. */
    private void encima(Canvas cv) {
        pintadas++;
        rectCarta();
        ui.k.cartaEncima(cv, r, carta.tipo, JuegoUi.signo(carta), String.valueOf(carta.valor), ui.ayuda(), apagada, 0, cifraSobreVelo || ui.k.minimo || ui.k.retro != null);
        if (senalada && !apagada) ui.k.brilloPista(cv, r, carta.tipo, 1f + (ui.k.minimo ? 0.4f : 1.5f) * destello);
        if (elegida) {
            float g = Math.max(2f, 2.5f * ui.dp);
            r.inset(-g, -g);
            ui.k.anillo(cv, r, ui.k.radioCarta(r) + g * 0.5f, ui.k.acentoTrazo, g);
            rectCarta();
        }
    }
}
