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
 * <p>Con el acabado minimo ({@link JuegoCristal#minimo}: el modo zen y el tablero Zensational) el panel ensena solo lo que
 * hace falta: sin casillas, anillo ni destello, y el estado como un dibujo y su texto. Los comentarios de esta clase lo
 * llaman "en calma", que es de donde viene; lo que de verdad es solo del modo zen mira {@link JuegoCristal#calma}.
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
    private final RectF r = new RectF(), otro = new RectF();
    private final float sp;

    private JuegoPartida p;
    private String nombre = "";
    private boolean activo, ganador, delante, detras;
    private String marca = "", turno = "";
    private int marcaTipo = SIN_MARCA;

    // Geometria de la ultima medida, en px
    private boolean compacto, mini, marcaArriba;
    /** En un panel pequeno y muy estrecho del retro, las tres teselas del tanteo van una sobre otra y el lector se queda con todo el ancho que dejan. */
    private boolean rondasEnColumna;
    /**
     * Con el retro, en una ventana bajisima (partida o flotante, de unos 300 dp de alto o menos) el lector, el nombre y la fila de las
     * marcas ya no caben uno debajo de otro: el lector se queda con todo el alto, el tanteo va en columna a su lado y el nombre no se
     * pone (de quien es cada zona lo sigue diciendo su sitio, y lo dice su descripcion).
     */
    private boolean apretado;
    /** Lo que miden entonces esas teselas y lo que se aparta de ellas el lector, en dp. */
    private static final float RONDA_COLUMNA_DP = 8f, LECTOR_APARTE_DP = 3f;
    private float pad, sep, sepX, sw, sh, xHuecos, yHuecos;    // sepX: la separacion entre columnas (la misma, salvo en una pagina del libro)
    private boolean libro;           // una de las dos paginas de una pantalla grande (ver libro())
    private boolean franja;          // ancha y baja: una cabecera en linea y, debajo, las cartas en una sola fila (ver franja())
    private boolean aUnLado;         // ... o, en una pantalla grande, la cabecera en columna a la izquierda y la fila a su derecha
    private boolean enDosLineas;     // ... y, con poco alto y ancho de sobra, esa cabecera con la pastilla en la linea del nombre
    private float sw9, sh9, sep9, xFila9, yFila9;    // ... y las casillas de esa fila cuando pasa a nueve
    private final RectF rInfo = new RectF();
    private float hNombre, hFilaB, hMarca, gi, dm, mw, mh, altoCifra;

    // Donde cae cada cosa de la mitad de informacion con el estado de ahora (lo deja colocar())
    private final RectF rContador = new RectF(), rNombre = new RectF(), rMarca = new RectF(), rTurno = new RectF(), rDestello = new RectF();
    private final RectF[] rRonda = {new RectF(), new RectF(), new RectF()};
    private final RectF[] rDorso = {new RectF(), new RectF(), new RectF(), new RectF()};
    private final RectF rVisor = new RectF();       // con el acabado retro, el lector del total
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
        subir(true);
        estrechar(true);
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
        anilloColor = ganador ? k.estadoBien : pierde ? k.estadoMal : activo ? k.acentoTrazo : 0;
        anilloGrosor = (ganador ? 3.5f : 2.5f) * ui.dp;
        if (k.retro != null) anilloColor = ganador ? k.retro.filoBien : pierde ? k.retro.filoMal : activo ? k.retro.filoTurno : 0;
        if (k.minimo) {
            // En calma no hay anillo: ni el rojo de perder ni el dorado de ganar. Quien tiene el turno o gana la ronda
            // recibe un resplandor, que se enciende y se apaga despacio; de quien pierde, solo se retira la luz
            anilloColor = 0;
            anilloGrosor = 0f;
            vidrio.capa(k.panel);
            alumbrar(activo || ganador);
            subir(false);
        }
        vidrio.anillo(anilloColor, anilloGrosor);
        estrechar(false);
        if (anim == null && p != null) ultimo = p.total(jugador);
        if (p != null) {
            int ganadas = p.rondasGanadas(jugador);
            if (ganadas > ganadasVistas) celebrar(ganadas - 1);
            ganadasVistas = ganadas;
        }
        invalidate();
    }

    // ... y, en calma, la luz del panel: 1 con el turno o la ronda ganada, 0 sin ellos
    private float luzPanel;
    private boolean encendido;
    private ValueAnimator animLuz;
    /** En calma, lo que tarda en pasar la luz de un panel al otro, y lo que tardan en aparecer la carta que llega y el estado, en ms. */
    static final long LUZ_MS = 900, LLEGA_CALMA_MS = 640;

    private void alumbrar(boolean si) {
        if (encendido == si) return;
        encendido = si;
        final ValueAnimator vieja = animLuz;
        animLuz = null;                                  // antes de cancelarla: si aun fuera la suya, al acabar llevaria la luz a su final de golpe
        if (vieja != null) vieja.cancel();
        final float hasta = si ? 1f : 0f;
        if (!JuegoUi.animaciones() || !isAttachedToWindow()) {
            animLuz = null;
            luzPanel = hasta;
            return;
        }
        final float desdeLuz = luzPanel;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(LUZ_MS);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                luzPanel = desdeLuz + (hasta - desdeLuz) * f * f * (3f - 2f * f);
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (animLuz != a) return;
                animLuz = null;
                luzPanel = hasta;
                invalidate();
            }
        });
        animLuz = a;
        a.start();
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
        estrechar(false);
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
        a.setDuration(k.minimo ? LLEGA_CALMA_MS : fuerte ? 460 : 340);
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

    /**
     * Con true, el panel es una de las dos paginas de una pantalla grande (un plegable desplegado): arriba una
     * cabecera de dos lineas (el nombre con sus tres rondas al lado y la pastilla de estado; el contador y, en el del
     * oponente, su mano boca abajo) y debajo la rejilla, a todo el ancho de la pagina. Si la pagina es mas ancha que
     * alta (una tableta apaisada), la informacion va al lado de la rejilla, hacia el centro de la mesa.
     */
    void libro(boolean si) {
        if (libro == si) return;
        libro = si;
        if (getWidth() > 0) calcular(getWidth(), getHeight());
        invalidate();
    }

    boolean libro() { return libro; }

    /**
     * Con true, el panel es una franja a todo el ancho: arriba, en una linea, el contador a
     * la izquierda y, a la derecha, el nombre con la pastilla de estado debajo; y a todo el ancho, las cartas en una
     * fila segun llegan. En una pantalla grande sin alto para eso (un plegable desplegado), el nombre, el contador y la
     * pastilla van en columna a la izquierda y la fila, a su derecha. La fila ensena {@link #FILA} casillas grandes mientras las cartas quepan en ellas (casi todas
     * las rondas) y las nueve de la mesa en cuanto llega la septima (ver {@link #estrechar}).
     */
    void franja(boolean si) {
        if (franja == si) return;
        franja = si;
        if (getWidth() > 0) calcular(getWidth(), getHeight());
        invalidate();
    }

    boolean franja() { return franja; }

    /** Lo que tarda la fila de una franja en pasar de seis casillas a nueve, y al reves, en ms. */
    static final long FILA_MS = 200;
    // Como esta esa fila: 0 con las seis casillas grandes, 1 con las nueve. Lleva su propio reloj, aparte del de la
    // carta que llega: si la octava cae antes de que la fila acabe de estrecharse, el cambio sigue donde iba
    private float nueve;
    private float nueveHasta;
    private ValueAnimator animFila;

    /** La fila se estrecha a nueve casillas al llegar la septima carta y vuelve a las seis con la ronda siguiente. */
    private void estrechar(boolean conPrisa) {
        final float hasta = p != null && p.enMesa(jugador) > FILA ? 1f : 0f;
        if (hasta == nueveHasta && !conPrisa) return;
        nueveHasta = hasta;
        if (animFila != null) animFila.cancel();
        animFila = null;
        if (conPrisa || !franja || !JuegoUi.animaciones() || !isAttachedToWindow()) {
            nueve = hasta;
            return;
        }
        final float desdeAqui = nueve;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(FILA_MS);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                nueve = desdeAqui + (hasta - desdeAqui) * f * f * (3f - 2f * f);
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (animFila != a) return;
                animFila = null;
                nueve = hasta;
                invalidate();
            }
        });
        animFila = a;
        a.start();
    }

    /** True mientras la fila de una franja pasa de seis casillas a nueve o al reves (nunca, con las animaciones del sistema apagadas). */
    boolean estrechando() { return animFila != null; }

    void conRondas(boolean si) {
        if (conRondas == si) return;
        conRondas = si;
        if (!si && gesto != null) gesto.cancel();
        invalidate();
    }

    /** En calma, con el tanteo a la vista (que ya lleva los dos nombres), el panel no repite el suyo. */
    private boolean sinNombre() { return k.minimo && !conRondas; }

    /**
     * En calma la rejilla no se ve: solo sus cartas. Y para que no se queden arriba, sobre un hueco, las filas que
     * hay van centradas en el alto de la rejilla. Esto es lo que bajan, en px; cuando una carta estrena fila, las
     * demas suben con ella, despacio.
     */
    private float baja() {
        if (!k.minimo || p == null) return 0f;
        if (libro && compacto) return bajaPagina();
        int n = p.enMesa(jugador);
        float filas = filas(n);
        if (llega >= 0 && t < 1f) filas = filas(n - 1) + (filas - filas(n - 1)) * suave(t);
        float centradas = (LADO - filas) * (sh + sep) / 2f;
        return mini ? 0f : centradas;                    // en la tapa van arriba, pegadas a su total: la hoja de signo no las parte
    }

    /**
     * En calma, una pagina del libro es un solo bloque: su nombre, su total y, justo debajo, sus cartas. El bloque baja
     * media fila para quedar en el medio de la pagina, y no se mueve al llegar la cuarta carta: el total no baila. Solo
     * con siete cartas o mas (que piden la tercera fila) sube a su sitio, despacio; y suben las dos paginas a la vez,
     * aunque la tercera fila sea de una, para que los dos totales se comparen siempre a la misma altura.
     */
    private float bajaPagina() { return k.minimo && libro && compacto ? (1f - subida) * (sh + sep) / 2f : 0f; }

    // Lo que ha subido ese bloque: 0 en el medio de la pagina, 1 arriba, con sitio para las tres filas
    private float subida;
    private float subidaHasta;
    private ValueAnimator animSubida;

    private void subir(boolean conPrisa) {
        if (!k.minimo || p == null) return;
        final float hasta = Math.max(filas(p.enMesa(JuegoPartida.HUMANO)), filas(p.enMesa(JuegoPartida.RIVAL))) >= LADO ? 1f : 0f;
        if (hasta == subidaHasta && !conPrisa) return;
        subidaHasta = hasta;
        if (animSubida != null) animSubida.cancel();
        animSubida = null;
        if (conPrisa || !libro || !JuegoUi.animaciones() || !isAttachedToWindow()) {
            subida = hasta;
            return;
        }
        final float desdeAqui = subida;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(LUZ_MS);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float f = (Float) v.getAnimatedValue();
                subida = desdeAqui + (hasta - desdeAqui) * f * f * (3f - 2f * f);
                invalidate();
            }
        });
        animSubida = a;
        a.start();
    }

    /** En un panel estrecho y alto (un plegable desplegado) el contador baja con sus cartas y deja algo de aire antes de ellas. */
    private float bajaContador() { return compacto && !mini && sinNombre() ? Math.max(0f, baja() - 10 * ui.dp) : 0f; }

    private static int filas(int cartas) { return Math.max(1, (cartas + LADO - 1) / LADO); }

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
        liquido.avanzar(ahora, (activo ? 1.7f : cerrado() ? 0.35f : 0.8f) * k.ritmo);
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

    /** Cuantos huecos ensena ahora: los nueve de la rejilla o, en franja, los de su fila. */
    int huecos() { return franja && (p == null || p.enMesa(jugador) <= FILA) ? FILA : JuegoPartida.MESA_MAX; }

    /** El rectangulo del hueco i de la rejilla (de izquierda a derecha y de arriba abajo) con la ultima medida, en px de la vista. */
    RectF rectHueco(int i) {
        RectF out = new RectF();
        ponerHueco(i, huecos(), out);
        return out;
    }

    /** El rectangulo donde se dibuja el contador con la ultima medida. */
    RectF rectContador() {
        colocar();
        return new RectF(rContador);
    }

    /** Con el acabado retro, el lector del total; null con los demas. */
    RectF rectVisor() {
        colocar();
        return k.retro == null ? null : new RectF(rVisor);
    }

    /** La mitad de informacion del panel: donde van el nombre, las marcas, el contador y la marca escrita. */
    RectF rectInfo() {
        RectF out = new RectF(rInfo);
        out.offset(0f, bajaPagina());
        return out;
    }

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

    /**
     * Lo que queda libre a la derecha de las marcas de rondas, en su fila: de la ultima marca ({@code left}) a lo
     * siguiente ({@code right}), con el alto de una marca. Junto al contador se cuenta con el total mas ancho, para que
     * el sitio no cambie con cada carta.
     */
    RectF libreTrasRondas() {
        colocar();
        RectF ultima = rRonda[rRonda.length - 1];
        float fin = rInfo.right;
        if (mini) {
            float ancha = Math.max(k.anchoNumero("20", altoCifra), Math.max(k.anchoNumero("26", altoCifra), k.anchoNumero("28", altoCifra)));
            fin -= Math.min(ancha, anchoContador(rInfo.width())) + (ui.ayuda() ? 0.2f * altoCifra + anchoTexto("20", ayudaMini(altoCifra)) : 0f);
        } else if (libro && compacto && (hayMarca || turnoEnMarca)) fin = rMarca.left;
        return new RectF(ultima.right, ultima.top, fin, ultima.bottom);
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
        if (libro || !compacto || mini || marcaArriba) return 0f;
        float d = ui.dp, nombre = k.anchoLetras(nombreLetras, Math.min(13f * d, hNombre * 0.60f));
        return getMeasuredWidth() - (rInfo.left + nombre + 8 * d + anchoPastilla(turno, Math.min(hNombre, 22 * d), TURNO));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        if (gesto != null) gesto.cancel();
        if (animMarca != null) animMarca.cancel();
        if (animLuz != null) animLuz.cancel();
        if (animSubida != null) animSubida.cancel();
        if (animFila != null) animFila.cancel();
        mover(false);
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ medida

    /** Alto de la cabecera de un panel estrecho de ese alto util, en px. */
    private float cabecera(float h) {
        float d = ui.dp, visor = k.retro == null ? 0f : (h < 250 * ui.dp ? 3 * holgura(h) : 5) * d;           // el lector del retro pide algo mas de alto alrededor del total
        return visor + (h < 250 * d ? Math.max(50 * d, Math.min(62 * d, h * 0.26f)) : Math.max(100 * d, Math.min(116 * d, h * 0.30f)));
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
        float porAncho = (w - 3 * relleno - infoMinima(w) + (k.retro == null ? 0f : d) - 2 * hueco) / LADO;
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
        if (libro) {
            calcular(w, alto);
            return sw;
        }
        float m = 2 * margenRetro(w, alto - ui.sombraPx), ancha = cartaAncho(w - m, alto - ui.sombraPx - m), estrecha = cartaEstrecho(w - m, alto - ui.sombraPx - m);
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
        if (libro) {
            float carta = (w - 2 * LIBRO_PAD * d - (LADO - 1) * LIBRO_SEP * d) / LADO;
            return Math.round(LADO * carta * 1.45f + (LADO - 1) * LIBRO_SEP * d + 2 * LIBRO_PAD * d + (LIBRO_CABECERA_MAX + LIBRO_AIRE) * d) + ui.sombraPx;
        }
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

    /** En calma no hay destello a la derecha del contador del jugador: ese sitio lo gana el aire entre sus cartas y su total, en dp. */
    private static final int CORRE_CALMA_DP = 9;

    /**
     * Una pagina del libro, en dp: su borde interior, lo que separa las cartas, el aire entre la cabecera y la
     * rejilla, el alto de la cabecera (una parte del de la pagina, entre dos topes) y el de su primera linea.
     */
    private static final float LIBRO_PAD = 14f, LIBRO_SEP = 8f, LIBRO_AIRE = 14f;
    /**
     * En una pagina del libro los huecos son tan grandes que, con pocas cartas en la mesa, llamaban mas la atencion que
     * ellas: se pintan con esta parte de su presencia. En alto contraste, enteros.
     */
    private static final float LIBRO_HUECO = 0.55f;
    /** El ancho, en dp, de la mano boca abajo del oponente en una pagina mas ancha que alta. */
    private static final float LIBRO_DORSO = 44f;
    private static final float LIBRO_CABECERA_MIN = 84f, LIBRO_CABECERA_MAX = 108f, LIBRO_CABECERA_PARTE = 0.18f, LIBRO_LINEA = 28f;

    /** La geometria de una pagina del libro (ver {@link #libro}). */
    private void calcularLibro(float w, float h) {
        float d = ui.dp;
        pad = LIBRO_PAD * d;
        sep = LIBRO_SEP * d;
        mini = false;
        marcaArriba = false;
        hMarca = LIBRO_LINEA * d;
        float cab = Math.max(LIBRO_CABECERA_MIN * d, Math.min(LIBRO_CABECERA_MAX * d, h * LIBRO_CABECERA_PARTE)), info = Math.max(170 * d, w * 0.30f);
        float cartaH = (h - 2 * pad - cab - LIBRO_AIRE * d - (LADO - 1) * sep) / LADO;
        // La informacion pasa al lado de la rejilla en una pagina mas ancha que alta, y solo si asi las cartas no salen menores
        compacto = w < h * 1.05f || w - 3 * pad - info - 6 * d < LADO * cartaH / 1.06f + (LADO - 1) * sep;
        if (compacto) {
            // Las cartas, a todo el ancho; donde no hay alto para que sigan siendo mas altas que anchas, algo mas
            // estrechas y con mas aire entre columnas
            sw = Math.max(8 * d, Math.min((w - 2 * pad - (LADO - 1) * sep) / LADO, cartaH / 1.06f));
            sh = Math.min(cartaH, sw * 1.45f);
            sepX = Math.max(sep, Math.min(14 * d, (w - 2 * pad - LADO * sw) / (LADO - 1)));
            float rejilla = LADO * sw + (LADO - 1) * sepX;
            xHuecos = (w - rejilla) / 2f;
            yHuecos = h - pad - (LADO * sh + (LADO - 1) * sep);
            rInfo.set(xHuecos + 2 * d, pad, xHuecos + rejilla - 2 * d, yHuecos - LIBRO_AIRE * d);
            hNombre = LIBRO_LINEA * d;
            gi = 8 * d;
            hFilaB = Math.max(20 * d, rInfo.height() - hNombre - gi);
            dm = 15 * d;
            mw = (hFilaB - 4 * d) * JuegoUi.PROPORCION;      // apoyados en el fondo de la linea, con algo mas de aire arriba
            altoCifra = Math.min(hFilaB - 4 * d, 72 * d);
        } else {
            sepX = sep;
            cartaH = (h - 2 * pad - (LADO - 1) * sep) / LADO;
            sw = Math.max(8 * d, Math.min((w - 3 * pad - info - 6 * d - (LADO - 1) * sep) / LADO, cartaH / 1.06f));
            sh = Math.min(cartaH, sw * 1.45f);
            float rejilla = LADO * sw + (LADO - 1) * sep;
            yHuecos = (h - (LADO * sh + (LADO - 1) * sep)) / 2f;
            boolean izquierda = espejo();
            xHuecos = izquierda ? pad : w - pad - rejilla;
            float dentro = pad + 6 * d;
            rInfo.set(izquierda ? xHuecos + rejilla + dentro : dentro, yHuecos + 4 * d, izquierda ? w - dentro : xHuecos - dentro, h - yHuecos - 4 * d);
            hNombre = 26 * d;
            gi = 12 * d;
            dm = 17 * d;
            // La mano del oponente no va en la fila de las rondas: lleva la suya, a todo el ancho de la informacion
            mw = Math.min(LIBRO_DORSO * d, (rInfo.width() - 3 * 8 * d) / JuegoPartida.MANO);
            hFilaB = dm;
            hMarca = 34 * d;
            altoCifra = 96 * d;
        }
        mh = mw / JuegoUi.PROPORCION;
        float sitio = anchoContador(rInfo.width()), pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        if (pide > sitio && pide > 0) altoCifra *= sitio / pide;
    }

    /** Una franja: las casillas de su fila mientras las cartas quepan en ellas, y el alto de una carta entre su ancho. */
    static final int FILA = 6;
    private static final float FILA_ALTA = 1.5f, FILA_BAJA = 1.25f, FILA9_ALTA = 1.6f;

    /** Desde que ancho, en dp, una franja es la de una pantalla grande; y el alto que alli pide su cabecera encima de la fila. */
    private static final int FRANJA_GRANDE_DP = 520, CABECERA_GRANDE_DP = 92;
    /** El alto de una carta entre su ancho: lo menos con la cabecera grande encima, y lo mas con la cabecera a un lado. */
    private static final float FILA_GRANDE_BAJA = 1.35f, FILA_LADO_ALTA = 1.45f;

    /** El ancho de una de las seis casillas en una franja de ese ancho con la cabecera encima, en px. */
    private static float casillaDeFila(float w, float d) { return (w - 2 * 14 * d - (FILA - 1) * 6 * d) / FILA; }

    /** El alto, en px y sin su sombra, al que una franja de ese ancho ensena todo a su tamano mayor. */
    int altoFranja(int w) {
        float d = ui.dp;
        return Math.round(casillaDeFila(w, d) * FILA_ALTA + (2 * 14 + 18 + (w >= FRANJA_GRANDE_DP * d ? CABECERA_GRANDE_DP : 70)) * d);
    }

    /** True si una franja de ese tamano (sin su sombra) lleva la cabecera encima de la fila: siempre en un telefono, y en una pantalla grande si hay alto para cartas grandes. */
    boolean cabeceraEncima(float w, float h) {
        float d = ui.dp;
        return w < FRANJA_GRANDE_DP * d || h >= casillaDeFila(w, d) * FILA_GRANDE_BAJA + (2 * 14 + 18 + CABECERA_GRANDE_DP) * d;
    }

    /** Lo mas alta que gana en ser una franja de ese ancho con la cabecera a un lado, en px y sin su sombra: con mas, el alto quedaria vacio. */
    int altoFranjaALado(int w) {
        float d = ui.dp;
        return Math.round((((w / 2f - 16 * d) + 4 * d) / (FILA - 2) - 8 * d) * FILA_LADO_ALTA + 72 * d);
    }

    /**
     * Una franja con la cabecera en columna a la izquierda (nombre, contador y pastilla) y la fila a su derecha,
     * centrada en el alto. El centro del panel, por donde se dobla un plegable, cae siempre entre dos cartas: a su
     * derecha van cuatro de las seis casillas (o seis de las nueve) y las demas a su izquierda. En una ventana ancha y
     * baja, en cambio, las cartas se juntan a la derecha y la cabecera, mas ancha, pone la pastilla en la linea del
     * nombre: asi el contador no paga el poco alto.
     */
    private void calcularFranjaALado(float w, float h) {
        float d = ui.dp;
        pad = 16 * d;
        sep = 8 * d;
        float aire = Math.max(11 * d, Math.min(16 * d, h * 0.09f)), centro = w / 2f, mitad = w - pad - centro;
        int der = FILA - 2, der9 = JuegoPartida.MESA_MAX - 3;
        float paso = (mitad + sep / 2f) / der;
        sw = paso - sep;
        sh = Math.min(h - 2 * aire, sw * FILA_LADO_ALTA);
        if (sh * JuegoUi.PROPORCION < sw) {
            // Falta alto: la carta encoge con su proporcion y la fila sigue acabando a ras del relleno
            sw = sh * JuegoUi.PROPORCION;
            paso = (mitad - sw / 2f) / (der - 0.5f);
        }
        sepX = paso - sw;
        xHuecos = centro + sepX / 2f - 2 * paso;
        yHuecos = (h - sh) / 2f;
        enDosLineas = sepX > 14 * d && w - 2 * pad - FILA * sw - (FILA - 1) * 14 * d >= 230 * d;
        if (enDosLineas) {
            sepX = 14 * d;
            xHuecos = w - pad - FILA * sw - (FILA - 1) * sepX;
        }
        sep9 = 6 * d;
        float paso9 = (mitad + sep9 / 2f) / der9;
        sw9 = paso9 - sep9;
        sh9 = Math.min(sh, sw9 * FILA_LADO_ALTA);
        xFila9 = Math.max(centro + sep9 / 2f - 3 * paso9, enDosLineas ? xHuecos : 0f);
        if (enDosLineas) {
            sw9 = (w - pad - xFila9 - (JuegoPartida.MESA_MAX - 1) * sep9) / JuegoPartida.MESA_MAX;
            sh9 = Math.min(sh, sw9 * FILA_LADO_ALTA);
        }
        yFila9 = (h - sh9) / 2f;
        rInfo.set(pad, aire, Math.min(xHuecos, xFila9) - 12 * d, h - aire);
        float alt = rInfo.height();
        gi = Math.max(5 * d, Math.min(12 * d, alt * 0.075f));
        hNombre = Math.max(18 * d, Math.min(23 * d, alt * 0.15f));
        hMarca = Math.max(26 * d, Math.min(34 * d, alt * 0.21f));
        hFilaB = dm = mw = mh = 0f;
        altoCifra = Math.min((enDosLineas ? alt - hMarca - gi : alt - hNombre - hMarca - 2 * gi) * 0.96f, 92 * d);
        float sitio = anchoContador(rInfo.width()), pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        if (pide > sitio && pide > 0) altoCifra *= sitio / pide;
    }

    /** La geometria de una franja (ver {@link #franja}). */
    private void calcularFranja(float w, float h) {
        float d = ui.dp;
        boolean grande = w >= FRANJA_GRANDE_DP * d;
        compacto = mini = marcaArriba = false;
        aUnLado = !cabeceraEncima(w, h);
        if (aUnLado) {
            calcularFranjaALado(w, h);
            return;
        }
        pad = Math.max(9 * d, Math.min(14 * d, h * 0.07f));
        sep = 6 * d;
        gi = Math.max(8 * d, Math.min(18 * d, h * 0.085f));               // de la cabecera a la fila
        float util = h - 2 * pad - gi;
        // Las cartas, a todo el ancho; con poco alto encogen para que el contador siga mandando, y el aire se reparte entre ellas
        sw = Math.max(8 * d, (w - 2 * pad - (FILA - 1) * sep) / FILA);
        sh = Math.min(sw * FILA_ALTA, grande ? util - CABECERA_GRANDE_DP * d : util * 0.57f);
        sw = Math.min(sw, sh / FILA_BAJA);
        sepX = (w - 2 * pad - FILA * sw) / (FILA - 1);
        xHuecos = xFila9 = pad;
        yHuecos = h - pad - sh;
        sep9 = 4 * d;
        sw9 = (w - 2 * pad - (JuegoPartida.MESA_MAX - 1) * sep9) / JuegoPartida.MESA_MAX;
        sh9 = Math.min(sh, sw9 * FILA9_ALTA);
        yFila9 = yHuecos + (sh - sh9) / 2f;
        rInfo.set(pad + 2 * d, pad, w - pad - 2 * d, yHuecos - gi);
        float cab = rInfo.height();
        hNombre = Math.max(16 * d, Math.min(20 * d, cab * 0.32f));
        hMarca = Math.max(24 * d, Math.min(34 * d, cab * 0.50f));
        hFilaB = dm = mw = mh = 0f;
        altoCifra = cab - 2 * d;
        float sitio = anchoContador(rInfo.width()), pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        if (pide > sitio && pide > 0) altoCifra *= sitio / pide;
    }

    private void calcular(float w, float alto) {
        float d = ui.dp;
        float h = alto - ui.sombraPx;
        rondasEnColumna = apretado = false;
        if (franja) {
            calcularFranja(w, h);
            return;
        }
        float m = margenRetro(w, h);
        if (m == 0f) {
            calcularRejilla(w, h);
            return;
        }
        calcularRejilla(w - 2 * m, h - 2 * m);
        xHuecos += m;
        yHuecos += m;
        rInfo.offset(m, m);
    }

    /**
     * Con el acabado retro, lo que el canal de luz y su resplandor se comen del relleno de un panel, en px: todo lo de dentro se
     * aparta eso del borde, para que no roce el filo. 0 con los demas, que no lo llevan.
     */
    private float margenRetro(float w, float h) {
        if (k.retro == null) return 0f;
        return (libro ? 1.5f : cartaAncho(w, h) < cartaEstrecho(w, h) * 0.9f ? 4f * holgura(h) : 2.75f) * ui.dp;       // (lo que falta en cada disposicion, y no mas: lo pagan las cartas)
    }

    /** De 0 a 1: cuanto alto tiene un panel pequeno para el aire del retro. En uno bajisimo (una ventana partida) no queda: es de las cartas. */
    private float holgura(float h) { return Math.max(0f, Math.min(1f, (h - 165 * ui.dp) / (30 * ui.dp))); }

    /** La geometria de un panel con su rejilla de nueve huecos en ese sitio, contada desde su esquina. */
    private void calcularRejilla(float w, float h) {
        float d = ui.dp;
        if (libro) {
            calcularLibro(w, h);
            return;
        }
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
                rInfo.set(xHuecos + rejilla + pad + (k.minimo ? 2 + CORRE_CALMA_DP : 2) * d, pad, w - pad, h - pad);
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
            if (k.minimo) xHuecos = pad + 2 * d;          // sin casillas a la vista, las cartas empiezan donde empieza todo lo demas
            yHuecos = h - pad - rejilla;
            rInfo.set(pad + 2 * d, pad, w - pad - 2 * d, yHuecos - sep);
        }

        sepX = sep;

        // Los tamanos de la mitad de informacion salen de su alto: todo encoge con proporcion
        float alt = rInfo.height(), anc = rInfo.width();
        // En un panel estrecho la marca escrita no cabe junto al contador: sube a la linea del nombre
        marcaArriba = mini || (compacto && anc < 210 * d);
        if (mini) {
            gi = 4 * d;
            hNombre = Math.min(22 * d, (alt - gi) * 0.44f);
            hFilaB = alt - hNombre - gi;
            dm = k.minimo ? 10 * d : Math.max(10 * d, Math.min(14 * d, hFilaB * 0.5f));
            mw = 11 * d;
            hMarca = Math.min(hNombre, 24 * d);
            altoCifra = Math.min(hFilaB * 0.82f, 30 * d);
            if (k.retro != null) altoCifra = Math.min(altoCifra, Math.max(20.5f * d, hFilaB - 7 * d));        // dentro de su lector, sin tocar el borde
        } else if (compacto) {
            gi = 5 * d;
            hNombre = 22 * d;
            dm = 16 * d;
            mw = 18 * d;
            hFilaB = mw / JuegoUi.PROPORCION;
            hMarca = 28 * d;
            altoCifra = Math.min((alt - hNombre - hFilaB - 2 * gi) * 0.9f, 56 * d);
            if (k.retro != null) altoCifra = Math.min(altoCifra, alt - hNombre - hFilaB - 22 * d);
        } else {
            gi = Math.max(4 * d, Math.min(10 * d, alt * 0.035f));
            hNombre = Math.max(18 * d, Math.min(24 * d, alt * 0.10f));
            dm = Math.max(12 * d, Math.min(17 * d, (alt + (k.retro == null ? 0f : 6 * d)) * 0.072f));
            mw = Math.max(14 * d, Math.min(22 * d, alt * 0.082f));
            hFilaB = sinFila ? 0f : Math.max(dm, mw / JuegoUi.PROPORCION);
            hMarca = Math.max(26 * d, Math.min(34 * d, alt * 0.135f));   // la marca escrita, grande: se ve de un vistazo
            // El contador, tan grande como quepa: con su cifra de ayuda debajo y sitio a su derecha para el destello
            float libre = alt - hNombre - hFilaB - hMarca - (sinFila ? 2 : 3) * gi;
            altoCifra = Math.min(Math.min(libre / 1.36f, 76 * d), anc * 0.5f);
            float bajoLaFila = alt - hNombre - gi - hFilaB - hMarca - 7 * d;          // lo que le queda al lector del retro bajo las marcas
            apretado = k.retro != null && !sinFila && bajoLaFila < Math.max(14 * d, altoCifra) + 8 * d;
            if (apretado) {
                float lector = Math.max(0f, alt - hMarca - 5 * d);
                altoCifra = Math.min(36 * d, lector * 0.62f);
                dm = Math.min(RONDA_COLUMNA_DP * d, (lector - 4 * d) / LADO);
            }
        }
        mh = mw / JuegoUi.PROPORCION;
        // ... y que quepan dos cifras de las anchas sin encoger: el contador no cambia de tamano al pasar de 9 a 10
        float sitio = anchoContador(anc);
        float pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        float queda = pide > sitio && pide > 0 ? altoCifra * sitio / pide : altoCifra, cabe = Math.min(hFilaB * 0.82f, 30 * d);
        if (mini && k.retro != null && (queda < 19 * d || queda < 0.75f * cabe)) {
            // Con el tanteo en fila el lector se quedaria sin ancho y el total, en una ventana estrecha y baja, en nada. Asi
            // no baja del tamano que tiene con el cristal en ese mismo sitio
            rondasEnColumna = true;
            dm = RONDA_COLUMNA_DP * d;
            altoCifra = cabe;
            sitio = anchoContador(anc);
            pide = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
            if (pide > sitio) {                          // si encoge, encoge tambien lo que lo separa de su cifra normal
                float entero = altoCifra;
                altoCifra *= sitio / pide;
                sitio = anchoContador(anc);
                altoCifra = entero;
            }
        }
        if (pide > sitio && pide > 0) altoCifra *= sitio / pide;
        altoCifra = Math.max(altoCifra, (apretado ? 8 : 14) * d);
    }

    /** En un panel pequeno, el tamano de la cifra normal de un total de ese alto; con el tanteo en columna, lo que la separa de el, en partes de ese alto. */
    private float ayudaMini(float a) { return Math.max(10f * ui.dp, a * 0.36f); }
    private static final float SEPARA_AYUDA = 0.12f;

    /** El ancho que el contador puede ocupar en una mitad de informacion de ese ancho. */
    private float anchoContador(float anc) {
        float d = ui.dp;
        if (rondasEnColumna) return anc - (RONDA_COLUMNA_DP + LECTOR_APARTE_DP + 3f + 1.2f) * d - SEPARA_AYUDA * altoCifra - anchoTexto("20", ayudaMini(altoCifra));
        if (mini && k.retro != null) return Math.min(anc * 0.52f, anc - 3.72f * dm - 40 * d);     // en su lector caben tambien su cifra normal y el destello
        if (mini) return anc * 0.52f;
        if (franja && aUnLado) return anc * 0.80f;                  // a su derecha, su cifra de ayuda y, encima, el destello
        if (franja) return anc * 0.47f;                             // a su derecha, su cifra de ayuda, el nombre y la pastilla
        if (libro && compacto) return anc * 0.38f;                  // a su derecha, la mano del oponente
        if (libro) return anc - 28 * d;                             // los dos totales, siempre del mismo tamano
        if (compacto) return anc * (marcaArriba ? 0.6f : 0.44f);
        if (apretado) return anc - (RONDA_COLUMNA_DP + LECTOR_APARTE_DP + 28) * d;
        return anc - (k.minimo ? jugador == JuegoPartida.HUMANO ? 28 - CORRE_CALMA_DP : 28 : 28) * d;                             // a su derecha, el destello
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
        texto.setTypeface(k.minimo ? ui.medio : k.negrita);
        texto.setTextSize(tamPastilla(alto));
        if (k.minimo) return texto.measureText(s) + ladoIcono(alto) + huecoIcono(alto) + 1f;   // sin relleno: solo su dibujo y su texto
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
        // En calma, una sola cosa dicha por panel; en una pagina del libro, una sola pastilla: el turno lo sigue diciendo el anillo
        if (turnoEnMarca || (k.minimo && hayMarca) || (libro && compacto)) hayTurno = false;
        hayDestello = delante && !k.minimo;               // con lo minimo basta con los totales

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

        float cyA = rInfo.top + hNombre / 2f + bajaPagina();
        float cyB = mini ? rInfo.bottom - hFilaB / 2f : rInfo.top + hNombre + gi + hFilaB / 2f;

        if (franja) {
            colocarFranja(a, anchoCifra, radio, hayPastilla ? pTexto : null, pTipo);
            return;
        }
        if (mini) {
            // Dos lineas: nombre y pastilla; marcas a la izquierda y contador a la derecha
            tamAyuda = ayuda ? ayudaMini(a) : 0f;
            float separa = a * (rondasEnColumna ? SEPARA_AYUDA : 0.2f), anchoAyuda = ayuda ? separa + anchoTexto(total, tamAyuda) : 0f;
            float xc = x1 - anchoCifra - anchoAyuda;
            rContador.set(xc, cyB - a / 2f, xc + anchoCifra, cyB + a / 2f);
            xAyuda = rContador.right + separa;
            yAyuda = rContador.bottom;
            rDestello.set(xc - 2 * radio - 4 * d, cyB - radio, xc - 4 * d, cyB + radio);
        } else if (compacto && libro) {
            // Una pagina del libro, dos lineas: nombre, rondas y pastilla; contador y (en la del oponente) su mano
            float fondo = rInfo.bottom + bajaPagina();
            rContador.set(x0, fondo - a, x0 + anchoCifra, fondo);
            tamAyuda = ayuda ? Math.max(11f * d, Math.min(22f * d, a * 0.32f)) : 0f;
            xAyuda = rContador.right + 9 * d;
            yAyuda = rContador.bottom;
            float xd = rContador.right + 7 * d;
            rDestello.set(xd, rContador.top, xd + 2 * radio, rContador.top + 2 * radio);
            if (hayPastilla) {
                float alto = hMarca, suyo = 0.75f * k.anchoLetras(nombreLetras, 13f * d) + anchoRondas() + 18 * d;
                float ancho = Math.min(anchoPastilla(pTexto, alto, pTipo), anc - suyo);
                rMarca.set(x1 - ancho, cyA - alto / 2f, x1, cyA + alto / 2f);
            }
        } else if (compacto) {
            // Tres lineas: nombre y turno; marcas y mano boca abajo; contador a la izquierda y marca escrita a la derecha
            float cyC = (rInfo.top + hNombre + hFilaB + 2 * gi + rInfo.bottom) / 2f + bajaContador();
            cyB += bajaContador();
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
            // En una pagina ancha del libro, entre las rondas y el total cabe siempre la mano del oponente (y en la del
            // jugador el total va a la misma altura)
            if (libro && !k.minimo) y = Math.max(y, arriba + mh + gi);
            rContador.set(x0, y, x0 + anchoCifra, y + a);
            xAyuda = x0 + 1 * d;
            yAyuda = y + bloque;
            float xd = Math.min(rContador.right + 6 * d, x1 - 2 * radio);
            rDestello.set(xd, y, xd + 2 * radio, y + 2 * radio);
            if (hayPastilla) {
                float alto = hMarca, ancho = Math.min(anchoPastilla(pTexto, alto, pTipo), anc);
                rMarca.set(x0, rInfo.bottom - alto, x0 + ancho, rInfo.bottom);
            }
            if (sinNombre()) {
                // En calma: el contador, en el centro del panel (a la altura de las cartas), y su estado justo debajo
                float sube = rInfo.centerY() - bloque / 2f - y;
                rContador.offset(0f, sube);
                rDestello.offset(0f, sube);
                yAyuda += sube;
                if (hayPastilla) rMarca.offsetTo(x0, Math.min(rInfo.bottom - rMarca.height(), yAyuda + 8 * d));
            } else if (k.minimo) {
                // Una pagina del libro mas ancha que alta: aqui el nombre y las rondas no los dice nadie mas. En vez de
                // repartidos de arriba abajo, van juntos: el nombre y las rondas sobre el contador y el estado debajo
                float sube = Math.max(0f, rContador.top - 2 * gi - hFilaB - hNombre - rInfo.top - gi);
                cyA += sube;
                cyB += sube;
                if (hayPastilla) rMarca.offsetTo(x0, Math.min(rInfo.bottom - rMarca.height(), yAyuda + 8 * d));
            }
        }

        if (k.retro != null) colocarVisor(ayuda);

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
        boolean pagina = libro && compacto;
        if (pagina) finNombre = (hayPastilla ? rMarca.left - 8 * d : x1) - anchoRondas();     // detras del nombre van sus rondas
        // Si aun asi no cabe a su tamano, encoge la letra: en Aurebesh no hay puntos suspensivos
        float sitioN = Math.max(0f, finNombre - x0);
        if (anchoNombre > sitioN && anchoNombre > 0f) {
            altoN *= sitioN / anchoNombre;
            anchoNombre = sitioN;
        }
        altoNombre = altoN;
        rNombre.set(x0, cyA - altoN * 0.62f, x0 + anchoNombre, cyA + altoN * 0.62f);
        if (apretado) rNombre.set(x0, rInfo.top, x0, rInfo.top);

        // --- Fila de marcas: las tres rondas a la izquierda y, en el panel del rival, su mano boca abajo a la derecha
        float hm = dm * 0.36f;
        if (pagina) {
            colocarPagina(rival, ayuda);
            return;
        }
        if (libro) {
            colocarPaginaAncha(rival, cyB);
            return;
        }
        for (int i = 0; i < rRonda.length; i++) {
            float x = x0 + i * (dm + hm);
            if (conRondas && !sinFila) rRonda[i].set(x, cyB - dm / 2f, x + dm, cyB + dm / 2f);
            else rRonda[i].set(x0, cyB, x0, cyB);         // sin marcas: no ocupan sitio
            if (rondasEnColumna && conRondas) {
                float y = cyB + (i - 1) * (dm + Math.min(4 * d, (hFilaB - 3 * dm) / 2f));
                rRonda[i].set(x0, y - dm / 2f, x0 + dm, y + dm / 2f);
            }
            if (apretado && conRondas) {
                float y = rVisor.centerY() + (i - 1) * (dm + Math.max(0f, Math.min(4 * d, (rVisor.height() - 3 * dm) / 2f)));
                rRonda[i].set(x0, y - dm / 2f, x0 + dm, y + dm / 2f);
            }
        }
        float finMarcas = conRondas && !sinFila ? rRonda[rRonda.length - 1].right : x0 - 8 * d;
        hayDorsos = false;
        if (rival && !sinFila && !rondasEnColumna && !apretado && !(mini && k.retro != null)) {     // (en la tapa, su sitio es del lector del retro)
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
                for (int i = 0, van = 0; i < rDorso.length; i++) {
                    // En calma las que le quedan van juntas: las gastadas no dejan hueco
                    if (k.minimo) {
                        float xv = (conRondas ? tope - manoW : x0) + van * (anchoM + mg);
                        rDorso[i].set(xv, cyB - altoM / 2f, xv + anchoM, cyB + altoM / 2f);
                        if (p == null || !p.usada(jugador, i)) van++;
                        continue;
                    }
                    // Con las marcas, la mano va a la derecha de la fila; sin ellas, empieza donde empezaban
                    float x = (conRondas ? tope - manoW : x0) + i * (anchoM + mg);
                    rDorso[i].set(x, cyB - altoM / 2f, x + anchoM, cyB + altoM / 2f);
                }
            }
        }
    }

    /**
     * La cabecera de una franja: a la izquierda el contador, con su cifra de ayuda a la derecha y, encima de ella, el
     * destello; a la derecha, el nombre arriba y la pastilla de estado debajo ({@code dice}: su texto, o null). Con la
     * cabecera a un lado de la fila, las tres cosas en columna: el nombre, el contador y la pastilla.
     */
    private void colocarFranja(float a, float anchoCifra, float radio, String dice, int tipo) {
        float d = ui.dp, x0 = rInfo.left, x1 = rInfo.right, cy = !aUnLado ? rInfo.centerY()
                : enDosLineas ? rInfo.bottom - a / 2f : (rInfo.top + hNombre + rInfo.bottom - hMarca) / 2f;
        String total = String.valueOf(p == null ? 0 : p.total(jugador));
        rContador.set(x0, cy - a / 2f, x0 + anchoCifra, cy + a / 2f);
        tamAyuda = ui.ayuda() ? Math.max(12f * d, Math.min(20f * d, a * 0.28f)) : 0f;
        xAyuda = rContador.right + 7 * d;
        yAyuda = rContador.bottom;
        rDestello.set(xAyuda, rContador.top, xAyuda + 2 * radio, rContador.top + 2 * radio);
        // Las rondas y la mano boca abajo del oponente las ensena la mesa, fuera
        for (int i = 0; i < rRonda.length; i++) rRonda[i].set(x0, cy, x0, cy);
        hayDorsos = false;
        if (aUnLado) {
            float anchoP = dice == null ? 0f : Math.min(anchoPastilla(dice, hMarca, tipo), rInfo.width()), sitioN = rInfo.width(), yN = rInfo.top + hNombre / 2f;
            if (enDosLineas) {
                rMarca.set(x1 - anchoP, rInfo.top, x1, rInfo.top + hMarca);
                sitioN = Math.max(0f, sitioN - anchoP - 10 * d);
                yN = rInfo.top + hMarca / 2f;
            } else rMarca.set(x0, rInfo.bottom - hMarca, x0 + anchoP, rInfo.bottom);
            float altoN = Math.min(14f * d, hNombre * 0.66f), anchoN = k.anchoLetras(nombreLetras, altoN);
            if (anchoN > sitioN && anchoN > 0f) {
                altoN *= sitioN / anchoN;
                anchoN = sitioN;
            }
            altoNombre = altoN;
            rNombre.set(x0, yN - altoN * 0.62f, x0 + anchoN, yN + altoN * 0.62f);
            return;
        }
        float x = xAyuda + Math.max(2 * radio, tamAyuda > 0f ? anchoTexto(total, tamAyuda) : 0f) + 10 * d, sitio = Math.max(0f, x1 - x);
        if (dice != null) {
            float ancho = Math.min(anchoPastilla(dice, hMarca, tipo), sitio);
            rMarca.set(x1 - ancho, rInfo.bottom - hMarca, x1, rInfo.bottom);
        }
        float altoN = Math.min(Math.min(13f * d, hNombre * 0.66f), (rInfo.height() - hMarca - 5 * d) / 1.24f), anchoN = k.anchoLetras(nombreLetras, altoN);
        if (anchoN > sitio && anchoN > 0f) {
            altoN *= sitio / anchoN;
            anchoN = sitio;
        }
        altoNombre = altoN;
        float yN = rInfo.top + altoN * 0.62f + 1 * d;
        rNombre.set(x1 - anchoN, yN - altoN * 0.62f, x1, yN + altoN * 0.62f);
    }

    /** Lo que ocupan, en una pagina del libro, las tres marcas de rondas con el aire que las separa del nombre. */
    private float anchoRondas() { return 12 * ui.dp + 3 * dm + 2 * dm * 0.36f; }

    /**
     * En una pagina del libro: las rondas, en la linea del nombre y justo detras de el; y en la del oponente, su mano
     * boca abajo a la derecha del contador, tan alta como la linea o como deje el ancho. Su sitio se cuenta con un
     * total de dos cifras de las anchas: la mano no se mueve cuando cambia el total.
     */
    private void colocarPagina(boolean rival, boolean ayuda) {
        float d = ui.dp, hm = dm * 0.36f, x = rNombre.right + 12 * d, cy = rNombre.centerY();
        for (int i = 0; i < rRonda.length; i++) {
            rRonda[i].set(x, cy - dm / 2f, x + dm, cy + dm / 2f);
            x += dm + hm;
        }
        hayDorsos = rival;
        if (!rival) return;
        float ancha = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
        float cifra = ancha + 9 * d + (ayuda ? anchoTexto("20", Math.min(22f * d, altoCifra * 0.32f)) : 14 * d);
        float g = 6 * d, n = rDorso.length;
        float cw = Math.min(mw, (rInfo.width() - cifra - 14 * d - (n - 1) * g) / n), ch = cw / JuegoUi.PROPORCION;
        // En calma las gastadas no dejan hueco: las que le quedan van juntas, contra el borde
        boolean juntas = k.minimo && p != null;
        float quedan = juntas ? p.enMano(jugador) : n;
        float xd = rInfo.right - quedan * cw - (quedan - 1) * g, y = rInfo.bottom + bajaPagina() - ch;
        for (int i = 0; i < n; i++) {
            rDorso[i].set(xd, y, xd + cw, y + ch);
            if (!juntas || !p.usada(jugador, i)) xd += cw + g;
        }
    }

    /**
     * En una pagina del libro mas ancha que alta: las rondas, en su fila, y la mano boca abajo del oponente en la suya,
     * a todo el ancho de la informacion, entre las rondas y el total. En calma, donde el nombre, el total y el estado
     * van juntos, la mano cierra el bloque por debajo.
     */
    private void colocarPaginaAncha(boolean rival, float cyB) {
        float d = ui.dp, hm = dm * 0.36f, x = rInfo.left;
        for (int i = 0; i < rRonda.length; i++) {
            rRonda[i].set(x, cyB - dm / 2f, x + dm, cyB + dm / 2f);
            x += dm + hm;
        }
        hayDorsos = rival;
        if (!rival) return;
        float y = cyB + dm / 2f + gi, ch = mh;
        if (k.minimo) {
            y = yAyuda + 8 * d + hMarca + 12 * d;
            ch = Math.max(24 * d, Math.min(ch, rInfo.bottom - y));      // con poco alto, algo menor
        }
        float cw = ch * JuegoUi.PROPORCION;
        x = rInfo.left;
        for (int i = 0; i < rDorso.length; i++) {
            rDorso[i].set(x, y, x + cw, y + ch);
            if (!k.minimo || p == null || !p.usada(jugador, i)) x += cw + 8 * d;      // con lo minimo las gastadas no dejan hueco
        }
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || sw <= 0) return;
        // Con el liquido parado, o mientras algo se anima (una carta que llega, una marca que se gana, la luz que pasa de un panel a otro), se pinta directamente
        if (!moviendo || anim != null || gesto != null || animMarca != null || animFila != null || animLuz != null || (animSubida != null && animSubida.isRunning())
                || getWidth() <= 0 || getHeight() <= 0) {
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
        if (k.minimo) {
            // En calma, la luz pasa de un panel al otro: al que la tiene, su resplandor; al otro, el velo
            r.set(0f, 0f, w, getHeight() - vidrio.sombraPx());
            int a = Math.round((k.veloPanel >>> 24) * (1f - luzPanel));
            if (a > 0) k.velar(cv, r, ui.px(20), AppPalette.alpha(k.veloPanel, a));
            k.resplandor(cv, r, ui.px(20), luzPanel);
        } else if (k.retro != null) {
            r.set(0f, 0f, w, getHeight() - vidrio.sombraPx());
            if (oscurecido()) k.retro.penumbra(cv, r, k.veloPanel);
        } else if (oscurecido()) {
            r.set(0f, 0f, w, getHeight() - vidrio.sombraPx());
            k.velar(cv, r, ui.px(20), k.veloPanel);
            // El anillo de estado (pierde la ronda, se paso) no se apaga con el velo: se repinta encima, con su color
            if (anilloColor != 0) k.anillo(cv, r, ui.px(20), anilloColor, anilloGrosor);
        }

        // Las tintas del juego ya estan corregidas contra el interior de los paneles, con el velo y con el liquido.
        // Sin velo el cristal ensena todo su brillo: el aviso y el acento van entonces corregidos tambien contra el
        boolean sinVelo = !oscurecido();
        int tMal = sinVelo ? k.estadoMalBrillo : k.estadoMalTexto, tAcento = sinVelo ? k.acentoBrillo : k.acento, tTinta = k.tinta;
        int tTenue = k.tenue, tTrazo = k.acentoTrazo;

        // --- Nombre y senal de turno
        if (!sinNombre() && !apretado) k.letras(cv, nombreLetras, rNombre.left, rNombre.centerY(), altoNombre, (activo || ganador) && !k.minimo ? tTinta : tTenue);
        if (hayTurno) pastilla(cv, rTurno, turno, TURNO);

        // --- Las tres marcas de rondas: rellenas las ganadas; la recien ganada, con su gesto
        int ganadas = p.rondasGanadas(jugador);
        for (int i = 0; conRondas && !sinFila && i < rRonda.length; i++) {
            float cx = rRonda[i].centerX(), cy = rRonda[i].centerY(), radio = dm / 2f;
            if (k.retro != null) {
                boolean nueva = i == marcaNueva && tGesto < 1f;
                k.retro.lampara(cv, cx, cy, radio, i < ganadas, tTenue, nueva ? 0.35f + 0.65f * suave(Math.min(1f, tGesto * 1.6f)) + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, tGesto * 1.25f)) : 1f);
                continue;
            }
            if (i < ganadas) {
                float bote = 1f;
                if (i == marcaNueva && tGesto < 1f && !k.minimo) {
                    // Crece desde pequena, se pasa un poco y asienta; a la vez un aro se abre y se desvanece
                    float e = suave(Math.min(1f, tGesto * 1.6f));
                    bote = 0.35f + 0.65f * e + 0.32f * (float) Math.sin(Math.PI * Math.min(1f, tGesto * 1.25f));
                    trazo.setColor(AppPalette.alpha(tTrazo, Math.round(200 * (1f - tGesto))));
                    trazo.setStrokeWidth(Math.max(1.5f, 2f * d));
                    cv.drawCircle(cx, cy, radio * (1f + 1.5f * suave(tGesto)), trazo);
                }
                lleno.setColor(k.calma ? tTinta : k.minimo || k.retro != null ? tTrazo : k.acentoDestello);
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
                if (p.usada(jugador, i)) {
                    if (!k.minimo) k.hueco(cv, rDorso[i]);
                } else k.dorso(cv, rDorso[i]);
            }
        }

        // --- La pastilla de estado: plantado, 20, pasado, gana o pierde; si no hay marca, de quien es el turno
        if (hayMarca || turnoEnMarca) {
            int marcado = cv.save();
            if (tMarca < 1f && k.minimo) {
                // En calma aparece donde esta, poco a poco
                cv.saveLayerAlpha(rMarca.left - 4 * d, rMarca.top - 4 * d, rMarca.right + 4 * d, rMarca.bottom + 4 * d, Math.round(255 * tMarca * tMarca));
            } else if (tMarca < 1f) {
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
        float pulso = llegando ? 1f + (fuerte ? 0.2f : 0.1f) * (franja ? 0.5f : 1f) * (float) Math.sin(Math.PI * t) : 1f;
        if (k.minimo) {
            // En calma el contador no cuenta ni late: el total nuevo se posa sobre el anterior
            cifras = String.valueOf(total);
            pulso = 1f;
        }
        int colorCifra = total > JuegoPartida.OBJETIVO && !llegando ? tMal
                : total > JuegoPartida.OBJETIVO && e >= 1f ? tMal
                : (p.plantado(jugador) || total == JuegoPartida.OBJETIVO) && !llegando ? tAcento
                : detras ? tTenue : tTinta;                  // quien va por detras, con menos luz (y sin destello)
        if (k.retro != null) {
            // Dentro del lector, sus luces: encendido con el turno o la ronda ganada, y a media luz el de quien va por detras
            boolean encendido = activo || ganador;
            colorCifra = total > JuegoPartida.OBJETIVO && (!llegando || e >= 1f) ? k.retro.visorMal : detras && !llegando ? k.retro.visorTenue : k.retro.visorTinta;
            tTenue = k.retro.visorNeutro;
            tTrazo = k.retro.visorTinta;
            k.retro.visor(cv, rVisor, encendido);
        }
        float xCont = rContador.left, cyCont = rContador.centerY();
        float alto = altoAhora;
        float ancho = k.anchoNumero(cifras, alto);
        float tope = mini ? rContador.width() : anchoContador(rInfo.width());
        if (ancho > tope && ancho > 0) alto *= tope / ancho;         // un total intermedio mas ancho que el final, mientras cuenta
        if (mini) xCont = rContador.right - k.anchoNumero(cifras, alto);
        if (k.retro != null && pulso > 1f) pulso = Math.min(pulso, latidoRetro(k.anchoNumero(cifras, alto), alto));
        int guardado = cv.save();
        if (pulso != 1f) cv.scale(pulso, pulso, mini ? rContador.right : xCont, cyCont);
        if (k.minimo && llegando) {
            float entra = suave(t);
            String antes = String.valueOf(desde);
            float altoAntes = Math.min(altoCifra, altoCifra * tope / Math.max(tope, k.anchoNumero(antes, altoCifra)));
            float xAntes = mini ? rContador.right - k.anchoNumero(antes, altoAntes) : xCont;
            k.numero(cv, antes, xAntes, cyCont, altoAntes, AppPalette.alpha(tTinta, Math.round(255 * (1f - entra) * (1f - entra))));
            colorCifra = AppPalette.alpha(colorCifra, Math.round(255 * entra));
        }
        if (k.retro != null && !k.contraste) fosforo(cv, cifras, xCont, cyCont, alto, colorCifra, activo || ganador);
        k.numero(cv, cifras, xCont, cyCont, alto, colorCifra);
        cv.restoreToCount(guardado);
        float aparta = franja ? (pulso - 1f) * k.anchoNumero(cifras, alto) : 0f;      // en franja, la ayuda y el destello van pegados: ceden al latido
        if (tamAyuda > 0f) {
            texto.setTypeface(ui.medio);
            texto.setTextAlign(Paint.Align.LEFT);
            texto.setTextSize(tamAyuda);
            texto.setColor(tTenue);
            cv.drawText(cifras, xAyuda + aparta, yAyuda, texto);
        }
        // --- Quien va por delante en la ronda: un destello junto a su contador
        if (hayDestello) k.destello(cv, rDestello.centerX() + aparta, rDestello.centerY(), rDestello.width() / 2f, k.retro != null && !franja ? tTrazo : k.acentoDestello);
        if (k.retro != null) k.retro.visera(cv, rVisor);

        // --- La rejilla de nueve huecos o, en franja, su fila
        int enMesa = p.enMesa(jugador), casillas = animFila != null ? JuegoPartida.MESA_MAX : huecos();
        boolean ayuda = ui.ayuda();
        int recorte = cv.save();
        if (animFila != null) cv.clipRect(0f, 0f, w - pad, getHeight());         // lo que entra por la derecha no pisa el canto de la franja
        for (int i = 0; i < casillas; i++) {
            huecoAhora(i, r);
            if (animFila != null && i >= FILA && (i >= enMesa || (i == llega && llegando))) {
                // La fila se esta estrechando: las casillas nuevas se dejan ver cuando ya hay sitio para ellas
                if (nueve < 0.7f) continue;
                int capa = cv.saveLayerAlpha(r.left, r.top, r.right, r.bottom, Math.round(255 * (nueve - 0.7f) / 0.3f));
                k.hueco(cv, r);
                cv.restoreToCount(capa);
                continue;
            }
            if (i < enMesa && !(i == llega && llegando)) cartaMesa(cv, i, ayuda);
            else if (!k.minimo) k.hueco(cv, r, libro && !k.contraste ? LIBRO_HUECO : 1f);     // con lo minimo, donde no hay carta no hay nada
        }
        if (llegando && llega < enMesa) {
            huecoAhora(llega, r);
            // La septima de una franja no cae: arriba no tiene sitio hasta que la fila se estrecha. Entra por la derecha, detras de la sexta
            boolean detrasDeLaFila = franja && llega == FILA;
            float s = suave(t);
            float recorrido = deMano ? sh * 0.9f : -sh * 0.8f;
            float tam = 0.78f + 0.22f * s;
            if (k.minimo) {
                recorrido *= 0.10f;                      // con lo minimo se posa, apenas desde al lado
                tam = 1f;
            }
            if (detrasDeLaFila) {
                recorrido = 0f;
                tam = 1f;
            }
            int capa = cv.saveLayerAlpha(r.left - sw, r.top - sh, r.right + sw, r.bottom + sh, Math.round(255 * (detrasDeLaFila ? nueve : k.minimo ? s : Math.min(1f, t * 3f))));
            cv.translate(0, (1f - s) * recorrido);
            cv.scale(tam, tam, r.centerX(), r.centerY());
            cartaMesa(cv, llega, ayuda);
            cv.restoreToCount(capa);
        }
        cv.restoreToCount(recorte);
    }

    /** Deja en {@code out} donde se pinta ahora el hueco i: su sitio o, mientras la fila de una franja pasa de seis casillas a nueve, el que lleva. */
    private void huecoAhora(int i, RectF out) {
        ponerHueco(i, animFila != null ? JuegoPartida.MESA_MAX : huecos(), out);
        if (animFila == null) return;
        ponerHueco(i, FILA, otro);
        out.set(otro.left + (out.left - otro.left) * nueve, otro.top + (out.top - otro.top) * nueve,
                otro.right + (out.right - otro.right) * nueve, otro.bottom + (out.bottom - otro.bottom) * nueve);
    }

    /** Donde se pinta ahora el hueco i (en reposo, lo mismo que {@link #rectHueco}). */
    RectF rectHuecoAhora(int i) {
        RectF out = new RectF();
        huecoAhora(i, out);
        return out;
    }

    /** Deja en {@code out} el hueco i de la rejilla o, en franja, el de una fila de ese numero de casillas. */
    private void ponerHueco(int i, int casillas, RectF out) {
        if (franja) {
            boolean nueve = casillas > FILA;
            float cw = nueve ? sw9 : sw, xf = (nueve ? xFila9 : xHuecos) + i * (cw + (nueve ? sep9 : sepX)), yf = nueve ? yFila9 : yHuecos;
            out.set(xf, yf, xf + cw, yf + (nueve ? sh9 : sh));
            return;
        }
        float x = xHuecos + (i % LADO) * (sw + sepX), y = yHuecos + baja() + (i / LADO) * (sh + sep);
        out.set(x, y, x + sw, y + sh);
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
        if (k.minimo) {
            // En calma no hay pastilla: su dibujo y su texto, quietos, sobre el panel. Los tres rasgos siguen ahi (el
            // dibujo, el texto y la luz): lo que pide algo o sale bien, en ambar; lo demas, tenue
            encima = k.calma ? tipo == TURNO || tipo == VEINTE || tipo == GANA ? k.tinta : tipo == SOBRE ? k.malBrillo : k.tenue
                    // (fuera del modo zen, con los colores del tema: el del turno, el de ganar y el de aviso)
                    : tipo == TURNO ? k.acentoBrillo : tipo == VEINTE || tipo == GANA ? k.bienBrillo
                    : tipo == SOBRE || tipo == PASADO || tipo == PIERDE ? k.malBrillo : k.tenue;
        } else if (k.retro != null) {
            tesela(cv, donde, s, tipo);
            return;
        } else switch (tipo) {
            case TURNO:
                k.lamina(cv, donde, radio, k.relleno, false);
                encima = k.sobreRelleno;
                break;
            case VEINTE: case GANA:
                lleno.setColor(k.estadoBien);
                cv.drawRoundRect(donde, radio, radio, lleno);
                encima = k.sobreEstadoBien;
                break;
            case PASADO: case PIERDE:
                lleno.setColor(k.estadoMal);
                cv.drawRoundRect(donde, radio, radio, lleno);
                encima = k.sobreEstadoMal;
                break;
            case SOBRE:
                // Mas de 20 pero aun puede salvarse: sin relleno, el aviso escrito dentro de un aro de su color
                // (sobre el cristal sin velo, con todo su brillo debajo, el aviso va en su version mas clara)
                encima = oscurecido() ? k.estadoMalTexto : k.estadoMalBrillo;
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
     * El resplandor del fosforo alrededor del total: el mismo numero, muy tenue, corrido un poco hacia cada lado. Mas corto
     * en el lector a media luz.
     */
    private void fosforo(Canvas cv, String cifras, float x, float cy, float alto, int color, boolean encendido) {
        float paso = Math.min(1.5f * ui.dp, alto * 0.045f);
        for (int v = encendido ? 2 : 1; v >= 1; v--) {
            int c = AppPalette.alpha(color, encendido ? 0x10 : 0x0D);
            for (int i = 0; i < 8; i++) k.numero(cv, cifras, x + VUELTA[i] * v * paso, cy + VUELTA[(i + 2) % 8] * v * paso, alto, c);
        }
    }

    private static final float[] VUELTA = {1f, 0.71f, 0f, -0.71f, -1f, -0.71f, 0f, 0.71f};

    /**
     * El estado con el acabado retro: una tesela anunciadora, con su dibujo a la izquierda y su rotulo al lado. Va iluminada
     * por detras, menos en lo que no pide ni celebra nada (plantado, empate) y en "mas de 20", que aun tiene arreglo: ahi se
     * queda oscura y lo que luce es lo escrito.
     */
    private void tesela(Canvas cv, RectF donde, String s, int tipo) {
        JuegoRetro m = k.retro;
        float alto = donde.height(), lado = ladoIcono(alto), x = encajar(donde, s), cy = donde.centerY();
        int color = tipo == TURNO ? m.visorTurno : tipo == VEINTE || tipo == GANA ? m.visorBien
                : tipo == SOBRE || tipo == PASADO || tipo == PIERDE ? m.visorMal : m.visorNeutro;
        boolean encendida = tipo != SOBRE && tipo != PLANTADO && tipo != EMPATE;
        int encima = m.tintaTesela(color, encendida);
        m.tesela(cv, donde, color, encendida);
        icono(cv, tipo, x, cy, lado, encima);
        float fin = x + lado + alto * RAYA_TESELA;
        m.raya(cv, donde, fin, encima);
        texto.setTextAlign(Paint.Align.CENTER);
        texto.setColor(encima);
        cv.drawText(s, (fin + donde.right - alto * 0.06f) / 2f, lineaBase(cy), texto);
        texto.setTextAlign(Paint.Align.LEFT);
    }

    /** En una tesela, lo que hay del borde al dibujo y del dibujo a la raya que lo separa del rotulo, en partes de su alto. */
    private static final float BORDE_TESELA = 0.30f, RAYA_TESELA = 0.24f;

    /**
     * Con el acabado retro: el lector que rodea el total (con su cifra normal y su destello), tan ancho como la informacion y
     * siempre del mismo tamano, diga lo que diga el total. No mueve nada de sitio salvo lo que va dentro de el, que se aparta
     * de su borde.
     */
    private void colocarVisor(boolean ayuda) {
        float d = ui.dp;
        if (rondasEnColumna) {
            // En una ventana estrecha y baja: el tanteo en columna y, el resto, para el lector. El destello, a la izquierda del
            // total si cabe; si no, sobre su cifra normal
            float cy = rContador.centerY(), medio = Math.min(hFilaB / 2f + 1.5f * d, altoCifra / 2f + 9 * d);
            rVisor.set(rInfo.left + (RONDA_COLUMNA_DP + LECTOR_APARTE_DP) * d, cy - medio, rInfo.right + 2 * d, cy + medio);
            float suyo = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra)) + (ayuda ? SEPARA_AYUDA * altoCifra + anchoTexto("20", ayudaMini(altoCifra)) : 0f);
            boolean aLaIzquierda = !ayuda || rInfo.right - 3 * d - suyo - rVisor.left >= 14.5f * d;
            mover(-(aLaIzquierda ? 3f : 1.2f) * d, 0f);
            if (aLaIzquierda) {
                float x = rContador.left - 2 * d, lado = Math.min(9 * d, x - rVisor.left - 3.5f * d);
                rDestello.set(x - lado, cy - lado / 2f, x, cy + lado / 2f);
            } else {
                float lado = Math.min(8 * d, yAyuda - tamAyuda * 0.78f - d - (rVisor.top + 4.5f * d)), xc = xAyuda + anchoTexto(String.valueOf(p == null ? 0 : p.total(jugador)), tamAyuda) / 2f;
                rDestello.set(xc - lado / 2f, rVisor.top + 4.5f * d, xc + lado / 2f, rVisor.top + 4.5f * d + lado);
            }
        } else if (mini) {
            // En la tapa, entre las tres teselas del tanteo y el borde; el destello, mas pequeno, a la izquierda del total
            rVisor.set(rInfo.left + 3.72f * dm + 4 * d, rInfo.bottom - hFilaB - 0.5f * d, rInfo.right + 2 * d, rInfo.bottom + 0.5f * d);
            mover(-4 * d, 0f);
            float cy = rDestello.centerY(), x = rContador.left - 3 * d;
            rDestello.set(x - 9 * d, cy - 4.5f * d, x, cy + 4.5f * d);
        } else if (compacto && libro) {
            float fin = rInfo.left + Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra)) + 9 * d + (ayuda ? anchoTexto("20", Math.min(22f * d, altoCifra * 0.32f)) : 14 * d);
            // (hacia arriba, el sitio de la visera, sin llegar a la tesela de la linea del nombre)
            float arriba = Math.max(rInfo.bottom - altoCifra - 12 * d, Math.min(rInfo.bottom - altoCifra - 8 * d, rInfo.top + (hNombre + hMarca) / 2f + 3.5f * d));
            rVisor.set(rInfo.left - 2.5f * d, arriba, fin + 8 * d, rInfo.bottom + 7 * d);
            float menos = rDestello.width() * 0.12f;
            rDestello.inset(menos, menos);               // con un total de cifras anchas, que no lo roce
            rDestello.offset(-2 * d, -menos * 0.5f);
            xAyuda -= 4 * d;
            mover(5 * d, 0f);
        } else if (compacto) {
            float fin = rInfo.left + Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra)) + (ayuda ? altoCifra * 0.2f + anchoTexto("20", Math.max(11f * d, altoCifra * 0.36f)) : 14 * d);
            float sube = Math.min(altoCifra / 2f + 5 * d, (rInfo.height() - hNombre - hFilaB) / 2f - 3 * d);     // a 3 dp de los dorsos
            rVisor.set(rInfo.left - 2 * d, rContador.centerY() - sube, fin + 14 * d, rContador.centerY() + sube);
            mover(6 * d, 0f);
            // La pastilla de estado va a su lado, no encima: si su texto es largo, encoge
            if (!marcaArriba) rMarca.left = Math.max(rMarca.left, Math.min(rVisor.right + 6 * d, rMarca.right));
        } else {
            // En columna, una sola linea: el total y, a su derecha, el destello arriba y el numero normal abajo, siempre en el mismo sitio
            float cy = rContador.centerY(), dentro = 12 * d;
            float izq = rInfo.left + (apretado && conRondas ? (RONDA_COLUMNA_DP + LECTOR_APARTE_DP) * d : 0f);     // a plomo con el nombre y con la tesela
            // (en una tableta, sin pasar de lo que piden dos cifras: con todo el ancho, el numero normal quedaba lejos del total y en medio no habia nada)
            float dos = Math.max(k.anchoNumero("20", altoCifra), k.anchoNumero("18", altoCifra));
            float der = Math.min(rInfo.right, izq + Math.max(180 * d, dos + 48 * d));
            float arribaMax = rInfo.top + (apretado ? 0f : hNombre + 3 * d), abajoMax = rInfo.bottom - hMarca - 5 * d;
            if (libro) arribaMax = Math.max(arribaMax, rContador.top - dentro);
            else cy = (arribaMax + abajoMax) / 2f;
            float medio = Math.min(altoCifra / 2f + dentro, Math.min(cy - arribaMax, abajoMax - cy)), bajoLaFila = rInfo.top + hNombre + gi + hFilaB + 2 * d;
            if (!libro && !sinFila && !apretado && cy - medio < bajoLaFila) {      // con poco alto no se monta en las marcas: va debajo de ellas
                cy = (bajoLaFila + abajoMax) / 2f;
                medio = Math.min(altoCifra / 2f + dentro, (abajoMax - bajoLaFila) / 2f);
            }
            rVisor.set(izq, cy - medio, der, cy + medio);
            float ancho = rContador.width(), alto = rContador.height(), columna = der - 5.5f * d, radio = Math.min(6 * d, rDestello.width() / 2f);
            rContador.set(izq + 6 * d, cy - alto / 2f, izq + 6 * d + ancho, cy + alto / 2f);
            tamAyuda = ayuda ? Math.min(13f * d, Math.max(10f * d, altoCifra * 0.27f)) : 0f;
            float anchoAyuda = anchoTexto("20", Math.max(10f * d, tamAyuda)), xc = columna - Math.max(anchoAyuda, 2 * radio) / 2f;
            xAyuda = xc - (tamAyuda > 0f ? anchoTexto(String.valueOf(p == null ? 0 : p.total(jugador)), tamAyuda) : 0f) / 2f;
            yAyuda = cy + altoCifra / 2f;
            // El destello, encima de la cifra normal: con poco alto encoge para no pisarla y, si ni asi cabe, va a su izquierda (o no va)
            float encima = altoCifra - (tamAyuda > 0f ? tamAyuda * 0.72f + 1.5f * d : 0f);
            if (encima >= 6 * d) radio = Math.min(radio, encima / 2f);
            else {
                radio = Math.min(radio, altoCifra / 2f);
                xc = xAyuda - 2 * d - radio;
                if (xc - radio < rContador.right + 2 * d) hayDestello = false;
            }
            rDestello.set(xc - radio, cy - altoCifra / 2f, xc + radio, cy - altoCifra / 2f + 2 * radio);
            // Y la tesela de estado, del ancho del lector (sin nada que decir, ahi no se pinta nada)
            if (hayMarca || turnoEnMarca) rMarca.set(rInfo.left, rInfo.bottom - hMarca, der, rInfo.bottom);
        }
    }

    /**
     * Con el acabado retro, lo mas que puede latir un total de ese ancho y ese alto sin salirse de su sitio en el lector: ni
     * pisa su cifra normal, ni el destello, ni el borde.
     */
    private float latidoRetro(float ancho, float alto) {
        float d = ui.dp, cy = rContador.centerY(), arriba = rVisor.top + 3 * d, abajo = rVisor.bottom - 3 * d, sitio;
        if (mini) sitio = rContador.right - (hayDestello && rDestello.right < rContador.left ? rDestello.right : rVisor.left + 3 * d) - 1.5f * d;
        else {
            float der = rVisor.right - 3 * d;
            if (hayDestello) der = Math.min(der, rDestello.left - 1.5f * d);
            if (tamAyuda > 0f && xAyuda >= rContador.right) der = Math.min(der, xAyuda - 1.5f * d);
            else if (tamAyuda > 0f) abajo = Math.min(abajo, yAyuda - tamAyuda * 0.78f - 1.5f * d);
            sitio = der - rContador.left;
        }
        return Math.max(1f, Math.min(sitio / Math.max(1f, ancho), 2f * Math.min(cy - arriba, abajo - cy) / Math.max(1f, alto)));
    }

    /** Corre, juntos, el total, su cifra normal y su destello. */
    private void mover(float dx, float dy) {
        rContador.offset(dx, dy);
        rDestello.offset(dx, dy);
        xAyuda += dx;
        yAyuda += dy;
        if (mini) return;
        // El destello no se sale del lector ni toca el total: si van justos, se arrima al borde y encoge
        float der = Math.min(rDestello.right, rVisor.right - 3 * ui.dp), lado = Math.min(rDestello.width(), der - rContador.right - 2 * ui.dp);
        rDestello.set(der - lado, rDestello.top, der, rDestello.top + lado);
    }

    /**
     * Deja el pincel del texto con el tamano con el que ese texto cabe en esa pastilla junto a su dibujo, y devuelve
     * la x en la que empieza el dibujo (dibujo y texto van juntos y centrados).
     */
    private float encajar(RectF donde, String s) {
        float alto = donde.height(), lado = ladoIcono(alto), hueco = huecoIcono(alto);
        texto.setTypeface(k.minimo ? ui.medio : k.negrita);
        float tam = tamPastilla(alto);
        texto.setTextSize(tam);
        float ancho = texto.measureText(s), sitio = donde.width() - (k.minimo ? 0f : alto * 0.6f) - lado - hueco;
        if (k.retro != null) sitio = donde.width() - lado - (BORDE_TESELA + RAYA_TESELA + 0.36f) * alto;
        if (ancho > sitio && ancho > 0f && sitio > 0f) {
            texto.setTextSize(tam * sitio / ancho);
            ancho = sitio;
        }
        if (k.retro != null) return donde.left + BORDE_TESELA * alto;      // en una tesela el dibujo lleva su propio sitio, a la izquierda
        return k.minimo ? donde.left : donde.centerX() - (lado + hueco + ancho) / 2f;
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
