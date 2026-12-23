package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * El panel de un jugador en la mesa: una lamina de cristal en dos mitades. A un lado, lo que se mira: su nombre (y,
 * si tiene el turno, la senal de turno), las tres marcas de rondas ganadas, su CONTADOR enorme (el total, en cifras
 * Aurebesh: el protagonista de la mesa) y la marca breve de plantado, 20 o pasado. Al otro, sus cartas en una
 * rejilla de 3 x 3: nueve huecos que se llenan de izquierda a derecha y de arriba abajo. El del rival ensena
 * ademas su mano boca abajo, para ver de un vistazo cuantas cartas le quedan. La mesa pone dos paneles: el del
 * rival arriba y el del jugador abajo (o uno junto al otro donde no hay alto).
 *
 * <p>No hay texto que narre la partida: lo que pasa se ve. La carta que llega cae en su hueco (desde arriba si se
 * robo, desde abajo si salio de la mano) y el contador cuenta hasta el total nuevo con un pulso, mas marcado al
 * clavar 20 o al pasarse. De quien es el turno se ve por el anillo de acento del panel y por una pastilla corta
 * junto al nombre; quien va por delante en la ronda lleva un destello junto a su contador (una forma, no solo un
 * color); la ronda que se gana rellena su marca con un pequeno gesto; quien esta plantado, quien tiene 20 y quien se
 * ha pasado llevan su marca escrita.
 *
 * <p>La disposicion sale del sitio que le dan. Si el panel es mas ancho que alto (un telefono en vertical), la
 * informacion va a la izquierda y la rejilla a la derecha, tan alta como el panel. Si es estrecho (dos paneles uno
 * junto al otro: apaisado, un plegable, la tapa de uno de concha), la informacion va arriba y la rejilla debajo; y
 * si ademas es bajo, la informacion se queda en dos lineas con el contador a la derecha.
 *
 * <p>El liquido del cristal no tiene reloj propio: lo mueve el de la mesa ({@link #mover} y {@link #gota}).
 */
final class JuegoTablero extends View {

    /** Marcas junto al contador. */
    static final int SIN_MARCA = 0, PLANTADO = 1, VEINTE = 2, PASADO = 3;
    /** Mas de 20 con la ronda aun abierta (puede salvarse con una carta que reste) y ganador de la ronda. */
    static final int SOBRE = 4, GANA = 5;
    /** Y los demas estados que dice la misma pastilla: tiene el turno, pierde la ronda, la ronda queda en empate. */
    static final int TURNO = 6, PIERDE = 7, EMPATE = 8;
    /** Lado de la rejilla de cartas: 3 x 3, nueve huecos. */
    static final int LADO = 3;
    /** Cada cuanto avanza el liquido de la mesa, en ms: se mueve despacio y veinte pasos por segundo sobran. */
    static final long PASO_MS = 50;

    /**
     * Ancho minimo de la mitad de informacion cuando va a la izquierda (en dp, y nunca mas de esa parte del ancho
     * del panel: en un telefono estrecho encoge con el), y ancho maximo de una carta de la rejilla, en dp.
     */
    private static final float INFO_MIN = 174f, INFO_PARTE = 0.45f, CARTA_MAX = 76f;
    /** Lo mismo cuando el panel no lleva su fila de marcas ({@link #sinFila}): a la informacion le basta con menos. */
    private static final float INFO_PARTE_SIN_FILA = 0.40f;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int jugador;
    private final JuegoCristal.Vidrio vidrio;
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float sp;

    private JuegoPartida p;
    private String nombre = "";
    private boolean activo, ganador, delante, detras;
    private String marca = "", turno = "";
    private int marcaTipo = SIN_MARCA;

    // Geometria de la ultima medida, en px
    private boolean compacto, mini, marcaArriba;
    private float pad, sep, sw, sh, xHuecos, yHuecos;
    private final RectF rInfo = new RectF();
    private float hNombre, hFilaB, hMarca, gi, dm, mw, mh, altoCifra;

    // Donde cae cada cosa de la mitad de informacion con el estado de ahora (lo deja colocar())
    private final RectF rContador = new RectF(), rNombre = new RectF(), rMarca = new RectF(), rTurno = new RectF(), rDestello = new RectF();
    private final RectF[] rRonda = {new RectF(), new RectF(), new RectF()};
    private final RectF[] rDorso = {new RectF(), new RectF(), new RectF(), new RectF()};
    private boolean hayDorsos, hayTurno, hayMarca, hayDestello;
    private float altoAhora, tamAyuda, xAyuda, yAyuda, altoNombre;
    private java.util.List<Glyphs.Token> nombreLetras = JuegoCristal.letras("");   // el nombre, letra a letra, para escribirlo en Aurebesh

    // Lo que se esta animando: la carta que llega y el contador
    private int llega = -1;
    private float t = 1f;
    private boolean deMano;
    private int desde;               // total antes de la carta que llega
    private int ultimo;              // ultimo total ensenado (para saber desde donde contar)
    private boolean fuerte;          // pulso marcado: 20 justos o pasado
    private ValueAnimator anim;
    // ... y la marca de la ronda recien ganada
    private int ganadasVistas;
    private int anilloColor;                             // el anillo de estado del panel (0 = no lleva) y su grosor en px
    private float anilloGrosor;
    private boolean sinFila;                             // la mesa ensena fuera el tanteo y la mano del rival: el panel no lleva esa fila
    private boolean turnoEnMarca;                        // la pastilla de estado dice ahora de quien es el turno
    private final android.graphics.Path icono = new android.graphics.Path();
    private final Paint rasgo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean conRondas = true;                    // ensena sus tres marcas de rondas (no, si la mesa ya ensena el tanteo)
    private int marcaNueva = -1;
    private float tGesto = 1f;
    private ValueAnimator gesto;
    // ... y la marca escrita (plantado, 20, se paso, gana) cuando aparece o cambia: entra con un bote
    private float tMarca = 1f;
    private ValueAnimator animMarca;

    private final JuegoCristal.Liquido liquido;
    private boolean moviendo;
    /**
     * El contenido del panel ya pintado (contador, nombre, marcas, rejilla de cartas y velo), para no repetir ese
     * trabajo en cada paso del liquido: mientras el liquido se mueve, el panel se repinta veinte veces por segundo
     * y lo unico que cambia es el liquido, que va en el fondo. Se rehace cuando cambia algo del panel.
     */
    private Bitmap fijo;
    private Canvas lienzoFijo;
    private boolean fijoAlDia;

    JuegoTablero(JuegoUi ui, int jugador) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.jugador = jugador;
        sp = ui.c.getResources().getDisplayMetrics().scaledDensity;
        trazo.setStyle(Paint.Style.STROKE);
        vidrio = k.vidrio(ui.px(20), k.panel, true);
        liquido = k.liquido(jugador);
        vidrio.liquido(liquido);
        setBackground(vidrio);
        setFocusable(true);
    }

    /** La partida que pinta y el nombre del jugador de este panel. */
    void partida(JuegoPartida partida, String nombre) {
        p = partida;
        this.nombre = nombre;
        nombreLetras = JuegoCristal.letras(nombre);
        ultimo = p.total(jugador);
        ganadasVistas = p.rondasGanadas(jugador);
        invalidate();
    }

    /**
     * Si tiene el turno, si acaba de ganar la ronda, la marca breve junto al contador (texto y tipo), la senal de
     * turno ("" si no lo tiene) y como va en la ronda: {@code ventaja} mayor que 0 si va por delante (su contador
     * lleva el destello), menor si va por detras (su contador pierde luz) y 0 si van iguales.
     */
    void estado(boolean activo, boolean ganador, String marca, int marcaTipo, String turno, int ventaja) {
        this.activo = activo;
        this.ganador = ganador;
        int antes = estadoTipo();
        this.marca = marca == null ? "" : marca;
        this.marcaTipo = this.marca.length() == 0 ? SIN_MARCA : marcaTipo;
        this.turno = turno == null ? "" : turno;
        // La pastilla de estado entra con un bote cada vez que dice otra cosa (tambien al pasar el turno)
        if (estadoTipo() != antes && estadoTipo() != SIN_MARCA) botarMarca();
        this.delante = ventaja > 0;
        this.detras = ventaja < 0;
        vidrio.capa(activo || ganador ? k.panelVivo : k.panel);
        // El anillo del panel dice como esta su jugador: gana la ronda (el color de ganar, grueso), la pierde o se
        // paso (el color de aviso) o tiene el turno (el acento)
        boolean pierde = this.marcaTipo == PASADO || this.marcaTipo == PIERDE;
        anilloColor = ganador ? k.bien : pierde ? k.malTrazo : activo ? k.acentoTrazo : 0;
        anilloGrosor = (ganador ? 3.5f : 2.5f) * ui.dp;
        vidrio.anillo(anilloColor, anilloGrosor);
        if (anim == null && p != null) ultimo = p.total(jugador);
        if (p != null) {
            int ganadas = p.rondasGanadas(jugador);
            if (ganadas > ganadasVistas) celebrar(ganadas - 1);
            ganadasVistas = ganadas;
        }
        invalidate();
    }

    /** Cuanto dura, en ms, el bote con el que entra la marca escrita. */
    static final long BOTE_MARCA_MS = 380;

    /** La marca escrita acaba de aparecer o de cambiar: entra con un bote breve. Sin animaciones en el sistema, aparece y ya. */
    private void botarMarca() {
        if (animMarca != null) animMarca.cancel();
        tMarca = 1f;
        if (!JuegoUi.animaciones() || !isAttachedToWindow()) return;
        tMarca = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(BOTE_MARCA_MS);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                tMarca = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (animMarca == a) {
                    animMarca = null;
                    tMarca = 1f;
                    invalidate();
                }
            }
        });
        animMarca = a;
        a.start();
    }

    /** True mientras la marca escrita esta dando su bote de entrada. */
    boolean marcaBotando() { return animMarca != null; }

    /** La ultima carta de este jugador acaba de llegar a la mesa: cae en su hueco y el contador cuenta hasta el total. */
    void llegada(boolean deLaMano) {
        if (anim != null) anim.cancel();
        if (p == null) return;
        int total = p.total(jugador);
        if (p.enMesa(jugador) == 0 || !JuegoUi.animaciones() || !isAttachedToWindow()) {
            llega = -1;
            t = 1f;
            ultimo = total;
            invalidate();
            return;
        }
        llega = p.enMesa(jugador) - 1;
        deMano = deLaMano;
        desde = ultimo;
        ultimo = total;
        fuerte = total >= JuegoPartida.OBJETIVO;
        t = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(fuerte ? 460 : 340);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                t = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (anim == a) {
                    anim = null;
                    llega = -1;
                    t = 1f;
                    invalidate();
                }
            }
        });
        anim = a;
        a.start();
    }

    /** El gesto de la ronda recien ganada: su marca se rellena con un bote y un aro que se abre. Sin animaciones, se rellena y ya. */
    private void celebrar(int cual) {
        if (gesto != null) gesto.cancel();
        if (!conRondas || !JuegoUi.animaciones() || !isAttachedToWindow()) return;   // sin marcas, el gesto lo da el tanteo
        marcaNueva = cual;
        tGesto = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(620);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                tGesto = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (gesto == a) {
                    gesto = null;
                    marcaNueva = -1;
                    tGesto = 1f;
                    invalidate();
                }
            }
        });
        gesto = a;
        a.start();
    }

    // ------------------------------------------------------------------ lo que miran la mesa y las pruebas

    /** El total que ensena el contador (acabada la animacion). */
    int total() { return p == null ? 0 : p.total(jugador); }

    /** La marca escrita junto al contador ("" si no hay) y su tipo. */
    String marca() { return marca; }
    int marcaTipo() { return marcaTipo; }
    boolean activo() { return activo; }
    boolean ganador() { return ganador; }

    /** La senal de turno ("" si este jugador no tiene el turno): la dice su pastilla de estado si no hay otra marca. */
    String turno() { return turno; }

    /**
     * Lo que dice ahora su pastilla de estado: la marca escrita si la hay ({@link #PLANTADO}, {@link #VEINTE},
     * {@link #SOBRE}, {@link #PASADO}, {@link #GANA}, {@link #PIERDE}, {@link #EMPATE}); si no, {@link #TURNO} si
     * tiene el turno, y {@link #SIN_MARCA} si no hay nada que decir.
     */
    int estadoTipo() { return marcaTipo != SIN_MARCA ? marcaTipo : turno.length() > 0 ? TURNO : SIN_MARCA; }

    /** El texto de esa pastilla. */
    String estadoTexto() { return marcaTipo != SIN_MARCA ? marca : turno; }

    /** Donde esta su pastilla de estado (la marca o la senal de turno), o null si ahora no lleva ninguna. */
    RectF rectEstado() {
        colocar();
        return hayMarca || turnoEnMarca ? new RectF(rMarca) : hayTurno ? new RectF(rTurno) : null;
    }

    /** True si lleva el destello de quien va por delante en la ronda. */
    boolean delante() { return delante; }

    /** True si va por detras en la ronda: su contador se pinta con menos luz. */
    boolean detras() { return detras; }

    /**
     * La mesa decide si el panel ensena sus tres marcas de rondas: con el tanteo a la vista no, que las rondas se
     * digan una sola vez. Sin marcas, la mano boca abajo del rival ocupa su sitio.
     */
    /**
     * Con true, el panel no lleva su fila de marcas: la mesa ensena fuera el tanteo y la mano boca abajo del rival
     * (a su lado), y la informacion se queda en nombre, contador y pastilla de estado.
     */
    void sinFila(boolean si) {
        if (sinFila == si) return;
        sinFila = si;
        if (si && gesto != null) gesto.cancel();
        if (getWidth() > 0) calcular(getWidth(), getHeight());
        invalidate();
    }

    boolean sinFila() { return sinFila; }

    void conRondas(boolean si) {
        if (conRondas == si) return;
        conRondas = si;
        if (!si && gesto != null) gesto.cancel();
        invalidate();
    }

    /** True si este panel ensena ahora sus marcas de rondas. */
    boolean conRondas() { return conRondas; }

    /** Las rondas ganadas que ensenan sus marcas rellenas. */
    int rondas() { return p == null ? 0 : p.rondasGanadas(jugador); }

    /** True mientras dura el gesto de la marca de la ronda recien ganada (nunca, con las animaciones del sistema apagadas). */
    boolean celebrando() { return gesto != null; }

    /**
     * True si el panel se pinta oscurecido: no tiene el turno ni acaba de ganar la ronda. Con el turno de uno, el
     * panel del otro se oscurece; al acabar la ronda, el de quien no la gano.
     */
    boolean oscurecido() { return !activo && !ganador; }

    /** True si este jugador ya no puede hacer nada en la ronda (plantado o pasado): sus cartas tambien se oscurecen. */
    boolean cerrado() {
        if (p == null) return false;
        if (p.plantado(jugador)) return true;                                    // tambien quien clavo 20: el motor lo planta
        boolean decide = p.fase() == JuegoPartida.FASE_DECIDIR && p.turno() == jugador;
        return p.total(jugador) > JuegoPartida.OBJETIVO && !decide;              // pasado sin remedio; "mas de 20" con el turno aun puede salvarse
    }

    // ------------------------------------------------------------------ el liquido del cristal

    /**
     * La mesa pone en marcha ({@code si}) o para el liquido del panel: lo decide ella, con su reloj (solo a la
     * vista, con las animaciones del sistema encendidas y sin ahorro de bateria). Parado se queda como estaba.
     */
    void mover(boolean si) {
        boolean ahora = si && liquido != null;
        if (ahora == moviendo) return;
        moviendo = ahora;
        if (ahora) {
            liquido.avanzar(android.os.SystemClock.uptimeMillis(), 0f);
        } else {
            if (liquido != null) liquido.parar();
            fijo = null;                                 // el contenido guardado solo hace falta mientras el liquido se mueve
            lienzoFijo = null;
        }
        invalidate();
    }

    /** Un paso del liquido, que da el reloj de la mesa: mas vivo en el panel con el turno, casi quieto en el de quien ya se planto. */
    void gota(long ahora) {
        if (!moviendo) return;
        liquido.avanzar(ahora, activo ? 1.7f : cerrado() ? 0.35f : 0.8f);
        super.invalidate();                              // solo se mueve el liquido: el contenido guardado sigue valiendo
    }

    /**
     * Cualquier cambio de lo que pinta el panel pasa por aqui y deja caducado el contenido guardado. El paso del
     * liquido no: ese repinta sin tocarlo (ver {@link #gota}).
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

    /** True mientras el liquido se esta moviendo. */
    boolean moviendo() { return moviendo; }

    /** El liquido de este panel, o null si el tema no lo lleva (alto contraste). */
    JuegoCristal.Liquido liquido() { return liquido; }

    /** True mientras una carta esta llegando y el contador cuenta (nunca, con las animaciones del sistema apagadas). */
    boolean animando() { return anim != null; }

    /** Cuantos huecos tiene la rejilla de cartas. */
    int huecos() { return JuegoPartida.MESA_MAX; }

    /** El rectangulo del hueco i de la rejilla (de izquierda a derecha y de arriba abajo) con la ultima medida, en px de la vista. */
    RectF rectHueco(int i) {
        RectF out = new RectF();
        float x = xHuecos + (i % LADO) * (sw + sep), y = yHuecos + (i / LADO) * (sh + sep);
        out.set(x, y, x + sw, y + sh);
        return out;
    }

    /** El rectangulo donde se dibuja el contador con la ultima medida. */
    RectF rectContador() {
        colocar();
        return new RectF(rContador);
    }

    /** La mitad de informacion del panel: donde van el nombre, las marcas, el contador y la marca escrita. */
    RectF rectInfo() { return new RectF(rInfo); }

    /** Donde se escribe el nombre. */
    RectF rectNombre() {
        colocar();
        return new RectF(rNombre);
    }

    /** La pastilla de la marca escrita (plantado, 20, pasado), o null si ahora no hay. */
    RectF rectMarca() {
        colocar();
        return hayMarca ? new RectF(rMarca) : null;
    }

    /** La pastilla de la senal de turno, o null si no la lleva (o no cabe en un panel muy pequeno). */
    RectF rectTurno() {
        colocar();
        return hayTurno ? new RectF(rTurno) : turnoEnMarca ? new RectF(rMarca) : null;
    }

    /** La marca de la ronda i (0 a 2). */
    RectF rectRonda(int i) {
        colocar();
        return new RectF(rRonda[i]);
    }

    /** La carta i de la mano boca abajo del rival, o null si este panel no la ensena (el del jugador, o no cabe). */
    RectF rectDorso(int i) {
        colocar();
        return hayDorsos ? new RectF(rDorso[i]) : null;
    }

    /** El destello de quien va por delante, o null si este jugador no lo lleva. */
    RectF rectDestello() {
        colocar();
        return hayDestello ? new RectF(rDestello) : null;
    }

    /** True si la informacion va arriba y la rejilla debajo (panel estrecho); false si van lado a lado. */
    boolean compacto() { return compacto; }

    /**
     * Lo que queda libre, en px, en la esquina de arriba a la derecha del panel del jugador (medido desde su borde
     * derecho): con la informacion arriba y sitio (ni bajo ni muy estrecho), la fila del nombre solo lleva el nombre
     * y, con mas de 20, la senal de turno con ese texto; la pastilla de estado va mas abajo, junto al contador. 0 si
     * esa esquina no esta libre. Ahi pone la mesa los accesos cuando los paneles van uno junto al otro.
     */
    float esquinaLibre(String turno) {
        if (!compacto || mini || marcaArriba) return 0f;
        float d = ui.dp, nombre = k.anchoLetras(nombreLetras, Math.min(13f * d, hNombre * 0.60f));
        return getMeasuredWidth() - (rInfo.left + nombre + 8 * d + anchoPastilla(turno, Math.min(hNombre, 22 * d), TURNO));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        if (gesto != null) gesto.cancel();
        if (animMarca != null) animMarca.cancel();
        mover(false);
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ medida

    /** Alto de la cabecera de un panel estrecho de ese alto util, en px. */
    private float cabecera(float h) {
        float d = ui.dp;
        return h < 250 * d ? Math.max(50 * d, Math.min(62 * d, h * 0.26f)) : Math.max(100 * d, Math.min(116 * d, h * 0.30f));
    }

    /** El ancho minimo de la mitad de informacion en un panel de ese ancho, en px. */
    private float infoMinima(float w) {
        return Math.min(INFO_MIN * ui.dp, w * (sinFila ? INFO_PARTE_SIN_FILA : INFO_PARTE));
    }

    /** El ancho de carta que saldria con la informacion a la izquierda en un panel de ese tamano util. */
    private float cartaAncho(float w, float h) {
        float d = ui.dp;
        boolean bajo = h < 200 * d;
        float relleno = (bajo ? 10 : 12) * d, hueco = (bajo ? 4 : 6) * d;
        float porAlto = (h - 2 * relleno - 2 * hueco) / LADO * JuegoUi.PROPORCION;
        float porAncho = (w - 3 * relleno - infoMinima(w) - 2 * hueco) / LADO;
        return Math.min(Math.min(porAlto, CARTA_MAX * d), porAncho);
    }

    /** El ancho de carta que saldria con la informacion arriba en un panel de ese tamano util. */
    private float cartaEstrecho(float w, float h) {
        float d = ui.dp;
        boolean corto = h < 250 * d;
        float relleno = (corto ? 8 : 10) * d, hueco = (corto ? 4 : 6) * d;
        float porAlto = (h - 2 * relleno - cabecera(h) - 3 * hueco) / LADO * JuegoUi.PROPORCION;
        float porAncho = (w - 2 * relleno - 2 * hueco) / LADO;
        return Math.min(Math.min(porAlto, CARTA_MAX * d), porAncho);
    }

    /** El ancho de las cartas de la rejilla en un panel de ese tamano, con la disposicion que el panel elegiria. */
    float cartaEn(int w, int alto) {
        float ancha = cartaAncho(w, alto - ui.sombraPx), estrecha = cartaEstrecho(w, alto - ui.sombraPx);
        return ancha < estrecha * 0.9f ? estrecha : ancha;
    }

    /**
     * El alto hasta el que sabe crecer con gusto con ese ancho y la informacion a la izquierda (dos paneles uno
     * encima del otro): cuando las cartas de la rejilla ya no pueden ser mayores sin quitarle su sitio a la informacion.
     */
    int altoMaximoApilado(int w) {
        float d = ui.dp;
        float lado = Math.min(CARTA_MAX * d, (w - 36 * d - infoMinima(w) - 12 * d) / LADO);
        return Math.round(LADO * lado * 1.45f + 12 * d + 24 * d) + ui.sombraPx;
    }

    /** El alto hasta el que sabe crecer con ese ancho, con la disposicion que mas alto aproveche (un panel estrecho pone la informacion arriba). */
    int altoMaximo(int w) {
        float d = ui.dp;
        float lado2 = Math.min(CARTA_MAX * d, (w - 20 * d - 12 * d) / LADO);
        float estrecho = LADO * lado2 / JuegoUi.PROPORCION + 18 * d + 20 * d + 116 * d;
        return Math.max(altoMaximoApilado(w), Math.round(estrecho) + ui.sombraPx);
    }

    /** El alto minimo con el que la rejilla aun se lee con la informacion a la izquierda (cartas de 30 dp de ancho). */
    int altoMinimo(int w) {
        float d = ui.dp;
        return Math.round(LADO * 30 * d / JuegoUi.PROPORCION + 8 * d + 20 * d) + ui.sombraPx;
    }

    /** El alto que le gusta con ese ancho (para quien lo mida sin decirle cuanto). */
    int altoPreferido(int w) {
        return Math.min(altoMaximoApilado(w), Math.round(280 * ui.dp));
    }

    /**
     * True si este panel va en espejo: con la informacion al lado de la rejilla (un panel ancho), el del jugador lleva
     * la rejilla a la izquierda y la informacion a la derecha, y el del oponente al reves. Asi cada tablero queda
     * hacia su lado de la mesa y los dos contadores, hacia el centro.
     */
    boolean espejo() { return jugador == JuegoPartida.HUMANO; }

    private void calcular(float w, float alto) {
        float d = ui.dp;
        float h = alto - ui.sombraPx;
        float ancha = cartaAncho(w, h), estrecha = cartaEstrecho(w, h);
        compacto = ancha < estrecha * 0.9f;
        if (!compacto) {
            boolean bajo = h < 200 * d;
            pad = (bajo ? 10 : 12) * d;
            sep = (bajo ? 4 : 6) * d;
            sw = Math.max(ancha, 8 * d);
            sh = Math.max(sw, Math.min((h - 2 * pad - 2 * sep) / LADO, sw * 1.45f));
            mini = false;
            float rejilla = LADO * sw + (LADO - 1) * sep;
            yHuecos = (h - (LADO * sh + (LADO - 1) * sep)) / 2f;
            if (espejo()) {
                // El panel del jugador va en espejo del del oponente: su rejilla pegada a la izquierda y la informacion a la derecha
                xHuecos = pad;
                rInfo.set(xHuecos + rejilla + pad + 2 * d, pad, w - pad, h - pad);
            } else {
                xHuecos = w - pad - rejilla;
                rInfo.set(pad + 2 * d, pad, xHuecos - pad, h - pad);
            }
        } else {
            mini = h < 250 * d;
            pad = (mini ? 8 : 10) * d;
            sep = (mini ? 4 : 6) * d;
            sw = Math.max(estrecha, 8 * d);
            sh = Math.max(sw, Math.min((h - 2 * pad - cabecera(h) - LADO * sep) / LADO, sw * 1.45f));
            float rejilla = LADO * sh + (LADO - 1) * sep;
            xHuecos = (w - (LADO * sw + (LADO - 1) * sep)) / 2f;
            yHuecos = h - pad - rejilla;
            rInfo.set(pad + 2 * d, pad, w - pad - 2 * d, yHuecos - sep);
        }

        // Los tamanos de la mitad de informacion salen de su alto: todo encoge con proporcion
        float alt = rInfo.height(), anc = rInfo.width();
        // En un panel estrecho la marca escrita no cabe junto al contador: sube a la linea del nombre
        marcaArriba = mini || (compacto && anc < 210 * d);
        if (mini) {
            gi = 4 * d;
            hNombre = Math.min(22 * d, (alt - gi) * 0.44f);
            hFilaB = alt - hNombre - gi;
            dm = Math.max(10 * d, Math.min(14 * d, hFilaB * 0.5f));
            mw = 11 * d;
            hMarca = Math.min(hNombre, 24 * d);
            altoCifra = Math.min(hFilaB * 0.82f, 30 * d);
        } else if (compacto) {
            gi = 5 * d;
            hNombre = 22 * d;
            dm = 16 * d;
            mw = 18 * d;
            hFilaB = mw / JuegoUi.PROPORCION;
            hMarca = 28 * d;
            altoCifra = Math.min((alt - hNombre - hFilaB - 2 * gi) * 0.9f, 56 * d);
        } else {
            gi = Math.max(4 * d, Math.min(10 * d, alt * 0.035f));
            hNombre = Math.max(18 * d, Math.min(24 * d, alt * 0.10f));
            dm = Math.max(12 * d, Math.min(17 * d, alt * 0.072f));
            mw = Math.max(14 * d, Math.min(22 * d, alt * 0.082f));
            hFilaB = sinFila ? 0f : Math.max(dm, mw / JuegoUi.PROPORCION);
            hMarca = Math.max(26 * d, Math.min(34 * d, alt * 0.135f));   // la marca escrita, grande: se ve de un vistazo
            // El contador, tan grande como quepa: con su cifra de ayuda debajo y sitio a su derecha para el destello
            float libre = alt - hNombre - hFilaB - hMarca - (sinFila ? 2 : 3) * gi;
            altoCifra = Math.min(Math.min(libre / 1.36f, 76 * d), anc * 0.5f);
        }
        mh = mw / JuegoUi.PROPORCION;
        // ... y que quepan dos cifras de las anchas sin encoger: el contador no cambia de tamano al pasar de 9 a 10
        float sitio = anchoContador(anc);
        float pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        if (pide > sitio && pide > 0) altoCifra *= sitio / pide;
        altoCifra = Math.max(altoCifra, 14 * d);
    }

    /** El ancho que el contador puede ocupar en una mitad de informacion de ese ancho. */
    private float anchoContador(float anc) {
        float d = ui.dp;
        if (mini) return anc * 0.52f;
        if (compacto) return anc * (marcaArriba ? 0.6f : 0.44f);
        return anc - 28 * d;                             // a su derecha, el destello
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int modo = MeasureSpec.getMode(hSpec);
        int h = modo == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hSpec)
                : modo == MeasureSpec.AT_MOST ? Math.min(altoPreferido(w), MeasureSpec.getSize(hSpec)) : altoPreferido(w);
        calcular(w, h);
        setMeasuredDimension(w, h);
    }

    // ------------------------------------------------------------------ donde cae cada cosa

    private float anchoTexto(String s, float tam) {
        texto.setTypeface(ui.medio);
        texto.setTextSize(tam);
        return texto.measureText(s);
    }

    private float tamPastilla(float alto) { return Math.min(alto >= 26 * ui.dp ? 15f * sp : 13f * sp, alto * 0.56f); }

    /** Lo que mide el dibujo que acompana al texto de la pastilla, y su separacion del texto, para ese alto. */
    private static float ladoIcono(float alto) { return alto * 0.40f; }
    private static float huecoIcono(float alto) { return alto * 0.20f; }

    /** El ancho que pide la pastilla de ese estado: su dibujo, su texto (en negrita) y su relleno. */
    private float anchoPastilla(String s, float alto, int tipo) {
        texto.setTypeface(k.negrita);
        texto.setTextSize(tamPastilla(alto));
        return texto.measureText(s) + ladoIcono(alto) + huecoIcono(alto) + alto * 0.84f;
    }

    /**
     * Coloca, para el estado de ahora, todo lo de la mitad de informacion: nombre y senal de turno, marcas de
     * rondas y mano boca abajo, contador con su cifra de ayuda y su destello, y la marca escrita.
     */
    private void colocar() {
        float d = ui.dp;
        float x0 = rInfo.left, x1 = rInfo.right, anc = x1 - x0;
        String total = String.valueOf(p == null ? 0 : p.total(jugador));
        boolean ayuda = ui.ayuda();
        boolean rival = jugador == JuegoPartida.RIVAL;
        hayMarca = marcaTipo != SIN_MARCA;
        hayTurno = turno.length() > 0;
        // Un solo sitio para el estado: la marca escrita o, si no la hay, la senal de turno (un panel estrecho, que
        // lleva la pastilla junto al nombre, sigue con su senal de turno alli)
        turnoEnMarca = !hayMarca && hayTurno && !marcaArriba;
        boolean hayPastilla = hayMarca || turnoEnMarca;
        String pTexto = hayMarca ? marca : turno;
        int pTipo = hayMarca ? marcaTipo : TURNO;
        if (turnoEnMarca) hayTurno = false;
        hayDestello = delante;

        // --- El contador: a su tamano o, si el total no cabe (tres cifras, un negativo), encogido
        float a = altoCifra;
        float sitio = anchoContador(anc);
        float anchoCifra = k.anchoNumero(total, a);
        if (anchoCifra > sitio && anchoCifra > 0) {
            a *= sitio / anchoCifra;
            anchoCifra = sitio;
        }
        altoAhora = a;
        float radio = Math.max(5 * d, Math.min(12 * d, a * 0.18f));   // el destello

        float cyA = rInfo.top + hNombre / 2f;
        float cyB = mini ? rInfo.bottom - hFilaB / 2f : rInfo.top + hNombre + gi + hFilaB / 2f;

        if (mini) {
            // Dos lineas: nombre y pastilla; marcas a la izquierda y contador a la derecha
            tamAyuda = ayuda ? Math.max(10f * d, a * 0.36f) : 0f;
            float anchoAyuda = ayuda ? a * 0.2f + anchoTexto(total, tamAyuda) : 0f;
            float xc = x1 - anchoCifra - anchoAyuda;
            rContador.set(xc, cyB - a / 2f, xc + anchoCifra, cyB + a / 2f);
            xAyuda = rContador.right + a * 0.2f;
            yAyuda = rContador.bottom;
            rDestello.set(xc - 2 * radio - 4 * d, cyB - radio, xc - 4 * d, cyB + radio);
        } else if (compacto) {
            // Tres lineas: nombre y turno; marcas y mano boca abajo; contador a la izquierda y marca escrita a la derecha
            float cyC = (rInfo.top + hNombre + hFilaB + 2 * gi + rInfo.bottom) / 2f;
            rContador.set(x0, cyC - a / 2f, x0 + anchoCifra, cyC + a / 2f);
            tamAyuda = ayuda ? Math.max(11f * d, a * 0.36f) : 0f;
            float anchoAyuda = ayuda ? a * 0.2f + anchoTexto(total, tamAyuda) : 0f;
            xAyuda = rContador.right + a * 0.2f;
            yAyuda = rContador.bottom;
            float xd = rContador.right + 5 * d;         // arriba, sobre la cifra de ayuda
            rDestello.set(xd, rContador.top, xd + 2 * radio, rContador.top + 2 * radio);
            if (hayPastilla && !marcaArriba) {
                float alto = hMarca, ancho = Math.min(anchoPastilla(pTexto, alto, pTipo), anc * 0.62f);
                rMarca.set(x1 - ancho, cyC - alto / 2f, x1, cyC + alto / 2f);
            }
        } else {
            // En columna: nombre y turno; marcas y mano boca abajo; el contador, enorme, con su ayuda debajo; la marca escrita
            tamAyuda = ayuda ? Math.max(11f * d, Math.min(20f * d, a * 0.27f)) : 0f;
            float bloque = a + (ayuda ? 5 * d + tamAyuda * 0.78f : 0f);
            float arriba = rInfo.top + hNombre + hFilaB + (sinFila ? 1 : 2) * gi, abajo = rInfo.bottom - hMarca - gi;
            float y = (arriba + abajo - bloque) / 2f;
            rContador.set(x0, y, x0 + anchoCifra, y + a);
            xAyuda = x0 + 1 * d;
            yAyuda = y + bloque;
            float xd = Math.min(rContador.right + 6 * d, x1 - 2 * radio);
            rDestello.set(xd, y, xd + 2 * radio, y + 2 * radio);
            if (hayPastilla) {
                float alto = hMarca, ancho = Math.min(anchoPastilla(pTexto, alto, pTipo), anc);
                rMarca.set(x0, rInfo.bottom - alto, x0 + ancho, rInfo.bottom);
            }
        }

        // --- Fila del nombre: a su derecha, la senal de turno (en un panel estrecho, la marca escrita, que tiene preferencia)
        float altoN = Math.min(13f * d, hNombre * 0.60f);                  // alto de letra del nombre, que va en Aurebesh
        float altoP = Math.min(hNombre, 22 * d);
        float finNombre = x1;
        if (marcaArriba) {
            if (hayMarca) {
                float altoM = Math.min(hMarca, hNombre);
                float ancho = Math.min(anchoPastilla(marca, altoM, marcaTipo), anc * 0.72f);
                rMarca.set(x1 - ancho, cyA - altoM / 2f, x1, cyA + altoM / 2f);
                finNombre = rMarca.left - 6 * d;
                hayTurno = false;
            } else if (hayTurno) {
                float ancho = anchoPastilla(turno, altoP, TURNO);
                if (ancho > anc * 0.6f) {
                    hayTurno = false;                    // no cabe junto al nombre: queda el anillo del panel
                } else {
                    rTurno.set(x1 - ancho, cyA - altoP / 2f, x1, cyA + altoP / 2f);
                    finNombre = rTurno.left - 6 * d;
                }
            }
        }
        float anchoNombre = k.anchoLetras(nombreLetras, altoN);
        if (!marcaArriba && hayTurno) {
            float ancho = anchoPastilla(turno, altoP, TURNO);
            float xt = Math.min(x0 + anchoNombre + 8 * d, x1 - ancho);
            // El nombre no se recorta: si con la senal al lado no cabe ni encogido a tres cuartos, la senal se quita
            // (queda el anillo del panel)
            if (x1 - ancho < x0 + anc * 0.3f || xt - 6 * d - x0 < anchoNombre * 0.75f) {
                hayTurno = false;
            } else {
                rTurno.set(xt, cyA - altoP / 2f, xt + ancho, cyA + altoP / 2f);
                finNombre = xt - 6 * d;
            }
        }
        // Si aun asi no cabe a su tamano, encoge la letra: en Aurebesh no hay puntos suspensivos
        float sitioN = Math.max(0f, finNombre - x0);
        if (anchoNombre > sitioN && anchoNombre > 0f) {
            altoN *= sitioN / anchoNombre;
            anchoNombre = sitioN;
        }
        altoNombre = altoN;
        rNombre.set(x0, cyA - altoN * 0.62f, x0 + anchoNombre, cyA + altoN * 0.62f);

        // --- Fila de marcas: las tres rondas a la izquierda y, en el panel del rival, su mano boca abajo a la derecha
        float hm = dm * 0.36f;
        for (int i = 0; i < rRonda.length; i++) {
            float x = x0 + i * (dm + hm);
            if (conRondas && !sinFila) rRonda[i].set(x, cyB - dm / 2f, x + dm, cyB + dm / 2f);
            else rRonda[i].set(x0, cyB, x0, cyB);         // sin marcas: no ocupan sitio
        }
        float finMarcas = conRondas && !sinFila ? rRonda[rRonda.length - 1].right : x0 - 8 * d;
        hayDorsos = false;
        if (rival && !sinFila) {
            float mg = Math.max(3 * d, mw * 0.18f);
            float tope = mini ? rDestello.left - 6 * d : x1;
            float manoW = JuegoPartida.MANO * mw + (JuegoPartida.MANO - 1) * mg;
            float anchoM = mw, altoM = mh;
            if (finMarcas + 8 * d + manoW > tope) {
                // No cabe a su tamano: encoge hasta 11 dp de ancho; con menos, no se ensena (lo dice la descripcion)
                anchoM = (tope - finMarcas - 8 * d - (JuegoPartida.MANO - 1) * mg) / JuegoPartida.MANO;
                altoM = anchoM / JuegoUi.PROPORCION;
                manoW = JuegoPartida.MANO * anchoM + (JuegoPartida.MANO - 1) * mg;
            }
            if (anchoM >= 11 * d) {
                hayDorsos = true;
                for (int i = 0; i < rDorso.length; i++) {
                    // Con las marcas, la mano va a la derecha de la fila; sin ellas, empieza donde empezaban
                    float x = (conRondas ? tope - manoW : x0) + i * (anchoM + mg);
                    rDorso[i].set(x, cyB - altoM / 2f, x + anchoM, cyB + altoM / 2f);
                }
            }
        }
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || sw <= 0) return;
        // Con el liquido parado, o mientras algo se anima (una carta que llega, una marca que se gana), se pinta directamente
        if (!moviendo || anim != null || gesto != null || animMarca != null || getWidth() <= 0 || getHeight() <= 0) {
            contenido(cv);
            return;
        }
        if (fijo == null || fijo.getWidth() != getWidth() || fijo.getHeight() != getHeight()) {
            fijo = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            lienzoFijo = new Canvas(fijo);
            fijoAlDia = false;
        }
        if (!fijoAlDia) {
            fijo.eraseColor(0);
            contenido(lienzoFijo);
            fijoAlDia = true;
        }
        cv.drawBitmap(fijo, 0f, 0f, null);
    }

    /** Cuantas veces se ha pintado el contenido del panel (para las pruebas: los pasos del liquido no lo repintan). */
    int pintadas() { return pintadas; }
    private int pintadas;

    /** Todo lo que el panel pinta encima de su cristal. */
    private void contenido(Canvas cv) {
        pintadas++;
        float d = ui.dp;
        float w = getWidth();
        int total = p.total(jugador);
        boolean llegando = llega >= 0 && t < 1f;
        colocar();

        // --- El velo de quien no tiene el turno: oscurece el cristal del panel; lo escrito encima se sigue leyendo
        if (oscurecido()) {
            r.set(0f, 0f, w, getHeight() - vidrio.sombraPx());
            k.velar(cv, r, ui.px(20), k.veloPanel);
            // El anillo de estado (pierde la ronda, se paso) no se apaga con el velo: se repinta encima, con su color
            if (anilloColor != 0) k.anillo(cv, r, ui.px(20), anilloColor, anilloGrosor);
        }

        // Las tintas del juego ya estan corregidas contra el interior de los paneles, con el velo y con el liquido.
        // Sin velo el cristal ensena todo su brillo: el aviso y el acento van entonces corregidos tambien contra el
        boolean sinVelo = !oscurecido();
        int tMal = sinVelo ? k.malBrillo : k.mal, tAcento = sinVelo ? k.acentoBrillo : k.acento, tTinta = k.tinta;
        int tTenue = k.tenue, tTrazo = k.acentoTrazo;

        // --- Nombre y senal de turno
        k.letras(cv, nombreLetras, rNombre.left, rNombre.centerY(), altoNombre, activo || ganador ? tTinta : tTenue);
        if (hayTurno) pastilla(cv, rTurno, turno, TURNO);

        // --- Las tres marcas de rondas: rellenas las ganadas; la recien ganada, con su gesto
        int ganadas = p.rondasGanadas(jugador);
        for (int i = 0; conRondas && !sinFila && i < rRonda.length; i++) {
            float cx = rRonda[i].centerX(), cy = rRonda[i].centerY(), radio = dm / 2f;
            if (i < ganadas) {
                float bote = 1f;
                if (i == marcaNueva && tGesto < 1f) {
                    // Crece desde pequena, se pasa un poco y asienta; a la vez un aro se abre y se desvanece
                    float e = suave(Math.min(1f, tGesto * 1.6f));
                    bote = 0.35f + 0.65f * e + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, tGesto * 1.25f));
                    trazo.setColor(AppPalette.alpha(tTrazo, Math.round(200 * (1f - tGesto))));
                    trazo.setStrokeWidth(Math.max(1.5f, 2f * d));
                    cv.drawCircle(cx, cy, radio * (1f + 1.5f * suave(tGesto)), trazo);
                }
                lleno.setColor(tTrazo);
                cv.drawCircle(cx, cy, radio * bote, lleno);
            } else {
                float g = Math.max(1.5f, dm * 0.1f);
                trazo.setColor(tTenue);
                trazo.setStrokeWidth(g);
                cv.drawCircle(cx, cy, radio - g / 2f, trazo);
            }
        }

        // --- La mano boca abajo del rival: las que le quedan, de dorso; las gastadas, su hueco
        if (hayDorsos) {
            for (int i = 0; i < rDorso.length; i++) {
                if (p.usada(jugador, i)) k.hueco(cv, rDorso[i]);
                else k.dorso(cv, rDorso[i]);
            }
        }

        // --- La pastilla de estado: plantado, 20, pasado, gana o pierde; si no hay marca, de quien es el turno
        if (hayMarca || turnoEnMarca) {
            int marcado = cv.save();
            if (tMarca < 1f) {
                // Entra desde pequena, se pasa un poco y asienta
                float e = suave(Math.min(1f, tMarca * 1.5f));
                float bote = 0.6f + 0.4f * e + 0.16f * (float) Math.sin(Math.PI * Math.min(1f, tMarca * 1.2f));
                cv.scale(bote, bote, rMarca.centerX(), rMarca.centerY());
            }
            pastilla(cv, rMarca, hayMarca ? marca : turno, hayMarca ? marcaTipo : TURNO);
            cv.restoreToCount(marcado);
        }

        // --- El contador: cuenta desde el total anterior y da un pulso
        float e = llegando ? suave(Math.min(1f, t * 1.5f)) : 1f;
        int ensenado = llegando ? Math.round(desde + (total - desde) * e) : total;
        String cifras = String.valueOf(ensenado);
        float pulso = llegando ? 1f + (fuerte ? 0.2f : 0.1f) * (float) Math.sin(Math.PI * t) : 1f;
        int colorCifra = total > JuegoPartida.OBJETIVO && !llegando ? tMal
                : total > JuegoPartida.OBJETIVO && e >= 1f ? tMal
                : (p.plantado(jugador) || total == JuegoPartida.OBJETIVO) && !llegando ? tAcento
                : detras ? tTenue : tTinta;                  // quien va por detras, con menos luz (y sin destello)
        float xCont = rContador.left, cyCont = rContador.centerY();
        float alto = altoAhora;
        float ancho = k.anchoNumero(cifras, alto);
        float tope = mini ? rContador.width() : anchoContador(rInfo.width());
        if (ancho > tope && ancho > 0) alto *= tope / ancho;         // un total intermedio mas ancho que el final, mientras cuenta
        if (mini) xCont = rContador.right - k.anchoNumero(cifras, alto);
        int guardado = cv.save();
        if (pulso != 1f) cv.scale(pulso, pulso, mini ? rContador.right : xCont, cyCont);
        k.numero(cv, cifras, xCont, cyCont, alto, colorCifra);
        cv.restoreToCount(guardado);
        if (tamAyuda > 0f) {
            texto.setTypeface(ui.medio);
            texto.setTextAlign(Paint.Align.LEFT);
            texto.setTextSize(tamAyuda);
            texto.setColor(tTenue);
            cv.drawText(cifras, xAyuda, yAyuda, texto);
        }
        // --- Quien va por delante en la ronda: un destello junto a su contador
        if (hayDestello) k.destello(cv, rDestello.centerX(), rDestello.centerY(), rDestello.width() / 2f, tTrazo);

        // --- La rejilla de nueve huecos
        int enMesa = p.enMesa(jugador);
        boolean ayuda = ui.ayuda();
        for (int i = 0; i < JuegoPartida.MESA_MAX; i++) {
            hueco(i);
            if (i < enMesa && !(i == llega && llegando)) cartaMesa(cv, i, ayuda);
            else k.hueco(cv, r);
        }
        if (llegando && llega < enMesa) {
            hueco(llega);
            float s = suave(t);
            float recorrido = deMano ? sh * 0.9f : -sh * 0.8f;
            float tam = 0.78f + 0.22f * s;
            int capa = cv.saveLayerAlpha(r.left - sw, r.top - sh, r.right + sw, r.bottom + sh, Math.round(255 * Math.min(1f, t * 3f)));
            cv.translate(0, (1f - s) * recorrido);
            cv.scale(tam, tam, r.centerX(), r.centerY());
            cartaMesa(cv, llega, ayuda);
            cv.restoreToCount(capa);
        }
    }

    /** Deja en {@code r} el hueco i de la rejilla. */
    private void hueco(int i) {
        float x = xHuecos + (i % LADO) * (sw + sep), y = yHuecos + (i / LADO) * (sh + sep);
        r.set(x, y, x + sw, y + sh);
    }

    /** Pinta en {@code r} la carta i de la mesa: neutra si vino del mazo principal, azul si suma y roja si resta. */
    private void cartaMesa(Canvas cv, int i, boolean ayuda) {
        JuegoCarta carta = p.cartaMesa(jugador, i);
        int valor = p.valorMesa(jugador, i);
        // Plantado o pasado: sus cartas ya no cuentan mas, y se oscurecen; el velo va BAJO la cifra, que se tiene que leer
        k.carta(cv, r, JuegoUi.tipoMesa(valor, carta), JuegoUi.signoMesa(valor, carta), String.valueOf(Math.abs(valor)), ayuda, false,
                cerrado() && !ganador ? k.veloCarta : 0);
    }

    /**
     * Una pastilla con su texto: cristal neutro si es la de plantado, rellena de acento la de 20 y la del turno, y
     * solo un aro de aviso si se paso.
     */
    /**
     * La pastilla de estado. Cada estado se distingue por tres cosas a la vez (color, dibujo y texto), para que se
     * reconozca de un vistazo y tambien sin ver los colores: tiene el turno (rellena del acento, con una flecha),
     * plantado o empate (neutra, con un cuadrado o un igual), 20 justos o gana (rellena del color de ganar, con una
     * estrella o una palomita), se paso o pierde (rellena del color de aviso, con un aspa) y mas de 20 pero aun con
     * arreglo (solo un aro del color de aviso, con un triangulo).
     */
    private void pastilla(Canvas cv, RectF donde, String s, int tipo) {
        float alto = donde.height(), radio = alto / 2f;
        int encima;
        switch (tipo) {
            case TURNO:
                k.lamina(cv, donde, radio, k.relleno, false);
                encima = k.sobreRelleno;
                break;
            case VEINTE: case GANA:
                lleno.setColor(k.bienLleno);
                cv.drawRoundRect(donde, radio, radio, lleno);
                encima = k.sobreBien;
                break;
            case PASADO: case PIERDE:
                lleno.setColor(k.malLleno);
                cv.drawRoundRect(donde, radio, radio, lleno);
                encima = k.sobreMal;
                // (en el modo chill el relleno es vino hondo, casi como el panel: su canto, del color de aviso, lo recorta)
                if (k.calma) k.anillo(cv, donde, radio, k.malTrazo, Math.max(1f, 1.5f * ui.dp));
                break;
            case SOBRE:
                // Mas de 20 pero aun puede salvarse: sin relleno, el aviso escrito dentro de un aro de su color
                // (sobre el cristal sin velo, con todo su brillo debajo, el aviso va en su version mas clara)
                encima = oscurecido() ? k.mal : k.malBrillo;
                k.anillo(cv, donde, radio, encima, Math.max(1.5f, 2f * ui.dp));
                break;
            default:
                // Plantado o empate: neutra, como una carta de la mesa, con su canto
                k.lamina(cv, donde, radio, k.cartaNeutra, false);
                encima = k.tintaCarta(JuegoCristal.NEUTRA);
                k.anillo(cv, donde, radio, AppPalette.alpha(encima, 0x66), Math.max(1f, 1.25f * ui.dp));
                break;
        }
        // Dibujo y texto, juntos y centrados; si la pastilla es mas corta de lo que piden, el texto encoge
        float lado = ladoIcono(alto), hueco = huecoIcono(alto);
        float x = encajar(donde, s), cy = donde.centerY();
        icono(cv, tipo, x, cy, lado, encima);
        texto.setTextAlign(Paint.Align.LEFT);
        texto.setColor(encima);
        cv.drawText(s, x + lado + hueco, lineaBase(cy), texto);
    }

    /**
     * Deja el pincel del texto con el tamano con el que ese texto cabe en esa pastilla junto a su dibujo, y devuelve
     * la x en la que empieza el dibujo (dibujo y texto van juntos y centrados).
     */
    private float encajar(RectF donde, String s) {
        float alto = donde.height(), lado = ladoIcono(alto), hueco = huecoIcono(alto);
        texto.setTypeface(k.negrita);
        float tam = tamPastilla(alto);
        texto.setTextSize(tam);
        float ancho = texto.measureText(s), sitio = donde.width() - alto * 0.6f - lado - hueco;
        if (ancho > sitio && ancho > 0f && sitio > 0f) {
            texto.setTextSize(tam * sitio / ancho);
            ancho = sitio;
        }
        return donde.centerX() - (lado + hueco + ancho) / 2f;
    }

    /** El cuadrado en el que va el dibujo de la pastilla de estado, o null si ahora no hay pastilla. */
    RectF rectIconoEstado() {
        RectF donde = rectEstado();
        if (donde == null) return null;
        float lado = ladoIcono(donde.height()), x = encajar(donde, hayMarca ? marca : turno);
        return new RectF(x, donde.centerY() - lado / 2f, x + lado, donde.centerY() + lado / 2f);
    }

    /** El dibujo de cada estado, en un cuadrado de lado {@code l} con su borde izquierdo en {@code x} y centrado en {@code cy}. */
    private void icono(Canvas cv, int tipo, float x, float cy, float l, int color) {
        float m = l / 2f, cx = x + m;
        lleno.setColor(color);
        rasgo.setColor(color);
        rasgo.setStyle(Paint.Style.STROKE);
        rasgo.setStrokeCap(Paint.Cap.ROUND);
        rasgo.setStrokeJoin(Paint.Join.ROUND);
        rasgo.setStrokeWidth(Math.max(1.5f, l * 0.22f));
        icono.rewind();
        switch (tipo) {
            case TURNO:                                   // una flecha: le toca
                icono.moveTo(x + l * 0.08f, cy - m);
                icono.lineTo(x + l * 0.96f, cy);
                icono.lineTo(x + l * 0.08f, cy + m);
                icono.close();
                cv.drawPath(icono, lleno);
                break;
            case VEINTE: {                                // una estrella de cinco puntas
                for (int i = 0; i < 10; i++) {
                    double ang = -Math.PI / 2 + i * Math.PI / 5;
                    float rr = (i % 2 == 0 ? 1.12f : 0.48f) * m;
                    float px = cx + rr * (float) Math.cos(ang), py = cy + m * 0.06f + rr * (float) Math.sin(ang);
                    if (i == 0) icono.moveTo(px, py);
                    else icono.lineTo(px, py);
                }
                icono.close();
                cv.drawPath(icono, lleno);
                break;
            }
            case GANA:                                    // una palomita
                icono.moveTo(x + l * 0.04f, cy + l * 0.04f);
                icono.lineTo(x + l * 0.38f, cy + l * 0.36f);
                icono.lineTo(x + l * 0.98f, cy - l * 0.36f);
                cv.drawPath(icono, rasgo);
                break;
            case PASADO: case PIERDE: {                   // un aspa
                float q = m * 0.78f;
                cv.drawLine(cx - q, cy - q, cx + q, cy + q, rasgo);
                cv.drawLine(cx - q, cy + q, cx + q, cy - q, rasgo);
                break;
            }
            case SOBRE:                                   // un triangulo hacia arriba: por encima del tope
                icono.moveTo(cx, cy - m * 0.92f);
                icono.lineTo(x + l, cy + m * 0.82f);
                icono.lineTo(x, cy + m * 0.82f);
                icono.close();
                cv.drawPath(icono, lleno);
                break;
            case EMPATE: {                                // un igual
                float g = Math.max(1.5f, l * 0.2f);
                cv.drawRect(x, cy - l * 0.30f, x + l, cy - l * 0.30f + g, lleno);
                cv.drawRect(x, cy + l * 0.30f - g, x + l, cy + l * 0.30f, lleno);
                break;
            }
            default: {                                    // plantado: un cuadrado, se ha parado
                float q = m * 0.80f, rr = l * 0.12f;
                r.set(cx - q, cy - q, cx + q, cy + q);
                cv.drawRoundRect(r, rr, rr, lleno);
                break;
            }
        }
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
