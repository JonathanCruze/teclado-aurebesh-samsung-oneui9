package com.aurebesh.teclado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * La mesa de juego. De arriba abajo: la barra (volver al vestibulo, la ronda y la apuesta, abandonar), el panel del
 * rival, el tanteo de la partida ({@link JuegoTanteo}), el panel del jugador (dos {@link JuegoTablero}: cada uno con
 * su contador enorme y su rejilla de 3 x 3), la mano del jugador (cuatro cartas grandes, tocables, con liquido
 * dentro) y, abajo, al alcance del pulgar, los botones: "Terminar turno", el principal, ancho y alto, y a su lado
 * "Plantarse". El alto se reparte entre las zonas con aire parejo. Donde no hay alto para dos paneles uno encima
 * del otro (la tapa de un plegable de concha) o sobra ancho (apaisado, un plegable desplegado), los paneles van uno
 * junto al otro y la mano con los botones, debajo o en una columna a la derecha. Con el tablero clasico, en un telefono
 * en vertical y en una pantalla grande la mesa se ve de frente ({@link #deFrente}): cada panel es una franja a todo el
 * ancho con sus cartas en una fila.
 *
 * <p><b>Sin narracion.</b> No hay linea de estado: lo que pasa se ve en los paneles (la carta que llega, el
 * contador que cambia, el anillo y la senal del turno, el destello de quien va por delante, la marca de plantado).
 * Lo que si se mantiene, sin texto en pantalla, son los anuncios para lectores de pantalla ({@link #anunciado});
 * tocar una carta cuando no se puede la hace temblar.
 *
 * <p><b>El ritmo.</b> La mesa lleva la partida paso a paso: cada paso automatico ({@link JuegoPartida#avanzar}: el
 * reparto, el robo de quien tiene el turno, una accion del rival) llega tras una pausa corta, de modo que el turno
 * del rival se ve entero, ni de golpe ni lento. Tras cada paso la partida se guarda ({@link JuegoBanco}), asi que
 * salir de la mesa, girar el telefono o cerrar la app nunca pierde nada; al volver sigue exactamente donde estaba.
 * Los pasos solo corren con la mesa a la vista ({@link #arrancar} y {@link #parar}).
 *
 * <p><b>El liquido.</b> Los dos paneles y las cartas de mano llevan liquido dentro, y lo mueve un solo reloj, el de
 * la mesa ({@link #gotear}): solo con la mesa a la vista, con las animaciones del sistema encendidas y sin ahorro
 * de bateria.
 *
 * <p><b>Las cartas de mano.</b> Tocar una carta que suma o resta la juega; tocar una doble abre, en el sitio de la
 * mano, la eleccion de signo: las dos cartas posibles, la azul que suma y la roja que resta, con el total en que
 * deja cada una.
 *
 * <p><b>El cartel.</b> Al acabar una ronda o la partida, un cartel corto ocupa el sitio de la mano y los botones
 * (los paneles siguen a la vista, con el del ganador marcado): quien gana y por que, las rondas que lleva cada uno
 * y, al final, los creditos ganados o perdidos.
 */
final class JuegoMesa extends ViewGroup {

    /** Pausas antes de cada paso automatico, en ms: repartir la ronda, robar y cada accion del rival. */
    static final long PAUSA_RONDA = 450, PAUSA_ROBO = 520, PAUSA_RIVAL = 800;
    /**
     * Lo que tarda la mesa, en ms, en atender toques cuando cambia lo que hay bajo el dedo (sale o se quita la hoja
     * de signo, sale el cartel): un toque que empieza antes es el segundo de un toque doble, no una respuesta.
     */
    static final long GUARDA_MS = 400;
    /**
     * Modo chill: lo que espera la mesa, en ms, antes de seguir sola con la ronda siguiente y con otra partida (no
     * hay cartel que cerrar: lo que paso lo dicen los paneles y el tanteo).
     */
    static final long CHILL_PAUSA_RONDA = 2600, CHILL_PAUSA_PARTIDA = 4200;
    /**
     * Modo chill: sin que nadie la toque durante {@link #CHILL_QUIETA_MS} ms, la mesa empieza a apagarse y en otros
     * {@link #CHILL_APAGA_MS} queda a oscuras del todo (y deja de moverse). Cualquier toque la devuelve en el acto; si
     * ya iba por mas de {@link #CHILL_SORDA} de apagada, ese toque solo la despierta y no juega nada (a partir de ahi
     * el total, las cartas y los botones bajan de 3:1: nadie juega lo que ya no ve).
     */
    static final long CHILL_QUIETA_MS = 40000, CHILL_APAGA_MS = 30000;
    static final float CHILL_SORDA = 0.33f;
    private static final long CHILL_TIC_MS = 250;

    private static final int YO = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Context c;
    private final JuegoPartida p;
    private final int apuesta;
    private final String rival;

    final LinearLayout barra;
    /** La ronda y la apuesta de la barra, en cifras Aurebesh. */
    final JuegoCifra cifraRonda, cifraApuesta;
    private final LinearLayout datoRonda;
    final LinearLayout datoApuesta;
    final TextView abandonar;
    /** Los dos paneles, por jugador: {@link JuegoPartida#HUMANO} y {@link JuegoPartida#RIVAL}. */
    final JuegoTablero[] panel = new JuegoTablero[2];
    /** El tanteo de la partida: las rondas que lleva cada uno. */
    final JuegoTanteo tanteo;
    /** La racha del modo zen, junto a los puntos del jugador; null fuera de el. */
    final JuegoRacha racha;
    /**
     * Lo que va al lado de cada panel en vertical, en la columna que deja libre: junto al del oponente, su mano
     * boca abajo ({@link #manoRival}); junto al del jugador, dos accesos para no salir de la partida ({@link #acceso}:
     * las reglas y el sonido). De frente (el tablero clasico), la mano del oponente va encima de su franja y los accesos,
     * en las puntas del tanteo. Con los paneles uno junto al otro no hay columna: los accesos van en la esquina de
     * arriba a la derecha del panel del jugador o, si es muy pequeno (la tapa), a los lados de la mano.
     */
    final JuegoLado manoRival;
    final JuegoAcceso[] acceso = new JuegoAcceso[2];
    private final Rect rMano = new Rect();
    private final Rect[] rAcceso = {new Rect(), new Rect()};
    final JuegoCartaView[] cartas = new JuegoCartaView[JuegoPartida.MANO];
    final Button terminar, plantar;
    /** El cristal de cada boton (0 = Plantarse, 1 = Terminar turno): lleva su liquido, que mueve el reloj de la mesa. */
    final JuegoCristal.Vidrio[] cristalBoton = new JuegoCristal.Vidrio[2];

    final LinearLayout signo;
    private final TextView signoTitulo;
    /** Las dos opciones de una carta doble: cada una, su carta (azul o roja) y el total en que deja. */
    final LinearLayout signoMas, signoMenos;
    final JuegoCartaView signoMasCarta, signoMenosCarta;
    final TextView signoMasTexto, signoMenosTexto;
    final TextView signoCancelar;

    final LinearLayout cartel;
    /** El cristal del cartel. Con lo minimo no se pinta donde el cartel no tapa los paneles: el resultado va suelto sobre la pagina. */
    private final JuegoCristal.Vidrio cristalCartel;
    /** Las piezas de la hoja de signo y del cartel que cambian de sitio en una pantalla grande (ver {@link #hojasALoAncho}). */
    private final LinearLayout signoCabeza, signoDos, cartelTextos;
    final TextView cartelTitulo, cartelDetalle, cartelRondas, cartelCreditos;
    final Button cartelBoton;

    /** Lo ultimo anunciado a los lectores de pantalla (ya no hay texto en pantalla que lo cuente). */
    String anunciado = "";

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private int signoDe = -1;        // hueco de la mano cuya carta doble espera signo; -1 = eleccion cerrada
    private boolean seguirRonda;     // el jugador ya pidio la ronda siguiente
    private boolean activa;          // la mesa esta a la vista: los pasos automaticos corren
    private boolean liquidada;       // la partida terminada ya paso por el banco
    private boolean lateral;         // disposicion de la ultima medida: la mano y los botones, en una columna a la derecha
    private boolean pareados;        // ... y los dos paneles, uno junto al otro
    private boolean libro;           // ... como las dos paginas de una pantalla grande (un plegable desplegado)
    private boolean deFrente;        // ... o en dos franjas a todo el ancho, uno encima del otro (el tablero clasico)
    private boolean aLoAncho;        // la hoja de signo y el cartel, con sus dos mitades una al lado de la otra
    private boolean goteando;        // el reloj del liquido esta en marcha
    private boolean pedido;          // la mesa quiere el liquido en marcha (arranca en cuanto pueda)
    private int pasos;               // pasos del liquido desde que arranco
    private int cambio;              // creditos ganados (+) o perdidos (-) al liquidar
    private long bajoElDedo;         // cuando salio o se quito la hoja de signo o el cartel (reloj de uptimeMillis; 0 = nunca)
    private boolean sordo;           // el toque en curso empezo demasiado pronto tras ese cambio: se traga entero
    /** El modo chill esta puesto: la mesa sigue sola de ronda en ronda y de partida en partida, y se apaga si nadie la toca. */
    final boolean chill;
    /** La partida es sin apuesta: no hay apuesta que ensenar ni nada que abandonar. */
    final boolean libre;
    /**
     * El tablero de esta mesa ({@link JuegoBanco#TABLERO_CLASICO} y los demas): el que el jugador eligio para sus
     * partidas con apuesta o, en modo zen, siempre el zen.
     */
    final int tablero;
    private long ultimoToque;        // modo chill: la ultima vez que alguien toco la mesa (uptimeMillis)
    private float sueno;             // modo chill: de 0 (despierta) a 1 (a oscuras del todo)
    private boolean dormida;         // modo chill: llego a oscuras y paro su liquido
    private boolean despertando;     // el toque en curso solo despierta la mesa: se traga entero

    private final Rect rBarra = new Rect(), rTerminar = new Rect(), rPlantar = new Rect(), rSigno = new Rect(), rCartel = new Rect(), rTanteo = new Rect();
    private final Rect[] rPanel = {new Rect(), new Rect()};
    private final Rect[] rCartas = {new Rect(), new Rect(), new Rect(), new Rect()};

    /**
     * La mesa de una partida ya acabada y ya liquidada, para volver a ensenar su cartel (la actividad se rehizo con el
     * abierto). {@code cambio}: los creditos que se ganaron (+) o se perdieron (-); el banco ya no se toca.
     */
    JuegoMesa(JuegoPantalla casa, JuegoPartida partida, int apuesta, int cambio) {
        this(casa, partida, apuesta, true, cambio);
    }

    JuegoMesa(JuegoPantalla casa, JuegoPartida partida, int apuesta) {
        this(casa, partida, apuesta, false, 0);
    }

    private JuegoMesa(JuegoPantalla casa, JuegoPartida partida, int apuesta, boolean liquidada, int cambio) {
        super(casa.getContext());
        this.casa = casa;
        this.c = casa.getContext();
        this.p = partida;
        this.apuesta = apuesta;
        this.liquidada = liquidada;
        this.cambio = cambio;
        this.chill = JuegoBanco.chill(c);
        this.libre = apuesta == 0;
        this.tablero = chill ? JuegoBanco.TABLERO_ZEN : JuegoBanco.tablero(c);
        this.ui = casa.ui.conAcabado(acabado(tablero));  // la mesa pinta con el acabado de su tablero; el resto del juego no cambia
        this.k = ui.k;
        this.rival = JuegoRival.nombre(c);

        // Barra: volver, ronda y apuesta, y abandonar (a la derecha queda libre el sitio del marcador de pagina)
        barra = ui.fila();
        barra.setPadding(ui.px(4), 0, ui.px(JuegoMarcador.RESERVA_DP), 0);
        barra.addView(casa.flechaAtras(ui), new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
        cifraRonda = ui.cifra(CIFRA_BARRA_DP, k.tinta);
        datoRonda = ui.dato(c.getString(R.string.juego_ronda), cifraRonda, Gravity.LEFT);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        rp.leftMargin = ui.px(BARRA_RESPIROS[0][0]);
        // Con lo minimo la ronda no se escribe: cuantas rondas van ya lo dice el tanteo (y un lector de pantalla las oye)
        if (k.minimo) datoRonda.setVisibility(GONE);
        barra.addView(datoRonda, rp);
        // La apuesta, con peso: su cifra va en una ficha rellena del acento, como la que se eligio en el vestibulo
        // (en el tablero Zensational, mas callada: un velo de cristal y la cifra en la tinta de siempre)
        boolean callada = k.minimo && !k.calma;
        cifraApuesta = ui.cifra(CIFRA_APUESTA_DP, callada ? k.tinta : k.retro != null ? k.retro.visorTinta : k.sobreRelleno);
        cifraApuesta.setBackground(k.vidrio(ui.px(9), callada ? k.panel : k.retro != null ? k.retro.visor : k.relleno, false));
        cifraApuesta.setPadding(ui.px(10), ui.px(3), ui.px(10), ui.px(3));
        cifraApuesta.setMinimumWidth(ui.px(40));
        cifraApuesta.creditos(true);                     // con el signo de los creditos delante: es dinero, no un numero cualquiera
        datoApuesta = ui.dato(c.getString(R.string.juego_apuesta), cifraApuesta, Gravity.LEFT);
        if (libre) datoApuesta.setVisibility(GONE);      // una partida sin apuesta no la ensena
        cifraApuesta.alinear(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        ap.leftMargin = ui.px(BARRA_RESPIROS[0][1]);
        barra.addView(datoApuesta, ap);
        barra.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        abandonar = ui.botonPastilla(c.getString(R.string.juego_abandonar), ABANDONAR_BAJA_DP);
        abandonar.setTextSize(ABANDONAR_SP);
        abandonar.setMaxLines(1);
        abandonar.setContentDescription(c.getString(R.string.juego_abandonar_titulo));
        abandonar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (!soloDespierta()) JuegoMesa.this.casa.confirmarAbandono(p); }
        });
        // (en una tecla del retro, en el centro de su cara: sin contar el faldon)
        if (k.retro != null && !k.contraste) abandonar.setPadding(0, abandonar.getPaddingTop(), 0, abandonar.getPaddingBottom() + ui.px(JuegoRetro.FALDON_FINO_DP));
        // Abajo en la barra y con su pastilla un poco mas baja: a la altura de la pastilla del marcador de pagina
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(JuegoUi.WRAP, ui.px(48));
        bp.gravity = Gravity.BOTTOM;
        bp.leftMargin = ui.px(ABANDONAR_APARTE_DP);        // nunca pegado a la ficha de la apuesta
        barra.addView(abandonar, bp);
        addView(barra);

        panel[EL] = new JuegoTablero(ui, EL);
        panel[EL].partida(p, rival);
        addView(panel[EL]);
        panel[YO] = new JuegoTablero(ui, YO);
        panel[YO].partida(p, c.getString(R.string.juego_tu));
        addView(panel[YO]);
        manoRival = new JuegoLado(ui, EL);
        manoRival.partida(p);
        addView(manoRival);
        // La mano del oponente ya la cuenta la descripcion de su panel
        manoRival.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // Los accesos: las reglas (se vuelve a esta misma partida) y el sonido
        acceso[JuegoAcceso.REGLAS] = new JuegoAcceso(ui, JuegoAcceso.REGLAS);
        acceso[JuegoAcceso.REGLAS].setContentDescription(c.getString(R.string.juego_reglas));
        acceso[JuegoAcceso.REGLAS].setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                // Si la partida acabo con el dedo ya puesto aqui, las reglas taparian el resultado y no se podria volver a el
                if (!soloDespierta() && !p.terminada()) JuegoMesa.this.casa.reglasDesdeLaMesa();
            }
        });
        acceso[JuegoAcceso.SONIDO] = new JuegoAcceso(ui, JuegoAcceso.SONIDO);
        acceso[JuegoAcceso.SONIDO].setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (soloDespierta()) return;
                boolean si = !JuegoBanco.sonido(c);
                JuegoSonido.encender(JuegoMesa.this.casa.actividad, si);     // al encender suena un toque: se oye que funciona
                sonidoPuesto(si);
                v.announceForAccessibility(c.getString(si ? R.string.juego_sonido_si : R.string.juego_sonido_no));
            }
        });
        sonidoPuesto(JuegoBanco.sonido(c));
        for (JuegoAcceso a : acceso) {
            a.setOutlineProvider(null);                  // nunca echan sombra: solo pueden ir por encima del cartel
            addView(a);
        }
        tanteo = new JuegoTanteo(ui);
        tanteo.nombres(c.getString(R.string.juego_tu), rival);
        tanteo.fijar(p.rondasGanadas(YO), p.rondasGanadas(EL));
        addView(tanteo);
        racha = chill ? new JuegoRacha(ui) : null;
        if (racha != null) addView(racha);

        for (int i = 0; i < cartas.length; i++) {
            final int hueco = i;
            cartas[i] = new JuegoCartaView(ui);
            cartas[i].conLiquido(i);
            cartas[i].cifraSobreVelo(true);              // apagada, su cifra se sigue leyendo
            cartas[i].setClickable(true);
            cartas[i].setFocusable(true);
            JuegoUi.comoBoton(cartas[i]);
            cartas[i].setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { tocarCarta(hueco); }
            });
            addView(cartas[i]);
        }

        plantar = ui.boton(c.getString(R.string.juego_plantarse), false);
        plantar.setMaxLines(1);
        cristalBoton[0] = conLiquido(plantar, false);
        plantar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { accion(JuegoPartida.Jugada.PLANTARSE_YA); }
        });
        addView(plantar);
        terminar = ui.boton(c.getString(R.string.juego_terminar), true);
        terminar.setMaxLines(1);
        cristalBoton[1] = conLiquido(terminar, true);
        terminar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { accion(JuegoPartida.Jugada.TERMINAR_TURNO); }
        });
        addView(terminar);

        // Eleccion de signo de una carta doble: una hoja de cristal con las dos cartas posibles
        signo = ui.columna();
        signo.setBackground(k.vidrio(ui.px(22), k.hoja, true).conCanto(k.contraste).anillo(k.retro != null ? k.retro.filoTurno : 0, ui.px(1.5f)));
        ui.dentro(signo, 18, 6, 8, 12);
        JuegoUi.pararToques(signo);
        // Arriba, en una fila, la pregunta y "Cancelar": asi la hoja no pasa del sitio de la mano y los botones
        signoCabeza = ui.fila();
        signoTitulo = ui.texto("", 16, k.tinta, true);
        signoCabeza.addView(signoTitulo, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        signoCancelar = ui.enlace(c.getString(R.string.juego_cancelar));
        signoCancelar.setTextColor(k.acentoHoja);
        signoCancelar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (!soloDespierta()) cerrarSigno(); }
        });
        signoCabeza.addView(signoCancelar, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        signo.addView(signoCabeza, ui.bloque(0));
        signoDos = new LinearLayout(c);
        signoDos.setOrientation(LinearLayout.HORIZONTAL);
        signoMasCarta = new JuegoCartaView(ui);
        signoMasTexto = ui.texto("", 14, k.tinta, true);
        signoMas = opcionSigno(signoMasCarta, signoMasTexto);
        signoMenosCarta = new JuegoCartaView(ui);
        signoMenosTexto = ui.texto("", 14, k.tinta, true);
        signoMenos = opcionSigno(signoMenosCarta, signoMenosTexto);
        signoDos.addView(signoMas, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        LinearLayout.LayoutParams sn = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        sn.leftMargin = ui.px(10);
        signoDos.addView(signoMenos, sn);
        LinearLayout.LayoutParams dp2 = ui.bloque(4);
        dp2.rightMargin = ui.px(10);
        signo.addView(signoDos, dp2);
        signoMas.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0 && !soloDespierta()) jugar(signoDe, true); }
        });
        signoMenos.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0 && !soloDespierta()) jugar(signoDe, false); }
        });
        signo.setVisibility(GONE);
        addView(signo);

        // Cartel de fin de ronda y de partida
        cartel = ui.columna();
        cristalCartel = k.vidrio(ui.px(22), k.hoja, true).conCanto(k.contraste);
        cartel.setBackground(cristalCartel);
        ui.dentro(cartel, 18, 16, 18, 14);
        cartel.setGravity(Gravity.CENTER);
        JuegoUi.pararToques(cartel);
        cartelTextos = ui.columna();
        cartelTextos.setGravity(Gravity.CENTER);
        cartel.addView(cartelTextos, ui.bloque(0));
        cartelTitulo = ui.texto("", 22, k.tinta, true);
        cartelTitulo.setGravity(Gravity.CENTER);
        cartelTextos.addView(cartelTitulo, ui.bloque(0));
        cartelDetalle = ui.texto("", 15, k.tenue, false);
        cartelDetalle.setGravity(Gravity.CENTER);
        cartelTextos.addView(cartelDetalle, ui.bloque(4));
        cartelCreditos = ui.texto("", 19, k.acento, true);
        cartelCreditos.setGravity(Gravity.CENTER);
        cartelTextos.addView(cartelCreditos, ui.bloque(8));
        cartelRondas = ui.texto("", 14, k.tenue, true);
        cartelRondas.setGravity(Gravity.CENTER);
        cartelTextos.addView(cartelRondas, ui.bloque(6));
        cartelBoton = ui.boton("", true);
        cartelBoton.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17);
        cartelBoton.setMinimumHeight(ui.px(60) + ui.sombraPx);
        cartelBoton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                continuar();
            }
        });
        cartel.addView(cartelBoton, ui.bloque(12));
        cartel.setVisibility(GONE);
        addView(cartel);

        if (p.terminada()) liquidar();   // una partida que se guardo ya acabada: solo queda cobrarla o perderla
        refrescar();
    }

    /** Una opcion de la eleccion de signo: ficha de cristal tocable con la carta y, debajo, el total en que deja. */
    private LinearLayout opcionSigno(JuegoCartaView carta, TextView queda) {
        LinearLayout l = ui.columna();
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        // Solo el canto y el brillo, sin relleno: la carta de color va directamente sobre la hoja
        // (con lo minimo, una ficha sin canto y apenas distinta de la hoja: mas clara o, sobre una hoja clara, mas oscura)
        l.setBackground(ui.conOnda(k.vidrio(ui.px(16), !k.minimo ? 0x00FFFFFF : k.oscuro ? k.panel : k.huecoRelleno, false).conCanto(k.contraste), ui.px(16)));
        l.setPadding(ui.px(8), ui.px(8), ui.px(8), ui.px(8));
        l.setClickable(true);
        l.setFocusable(true);
        JuegoUi.comoBoton(l);
        carta.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.addView(carta, new LinearLayout.LayoutParams(ui.px(72), JuegoUi.WRAP));
        queda.setGravity(Gravity.CENTER);
        queda.setMaxLines(1);
        queda.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.addView(queda, ui.bloque(4));
        return l;
    }

    // ------------------------------------------------------------------ lo que usa JuegoPantalla

    JuegoPartida partida() { return p; }

    int apuesta() { return apuesta; }

    /** Lo que cambio el saldo al acabar la partida: ganado (+) o perdido (-). */
    int cambio() { return cambio; }

    /** El acabado con el que se pinta ese tablero. */
    static int acabado(int tablero) {
        return tablero == JuegoBanco.TABLERO_VINTAGE ? JuegoCristal.ACABADO_RETRO
                : tablero == JuegoBanco.TABLERO_ZEN ? JuegoCristal.ACABADO_MINIMO : JuegoCristal.ACABADO_CRISTAL;
    }

    /** Vuelve a leer el ajuste de las letras de ayuda para las piezas de la mesa. Devuelve si ha cambiado. */
    boolean leerAyuda() { return ui.leerAyuda(); }

    /** La mesa pasa a estar a la vista: los pasos automaticos (re)empiezan donde iban y el liquido se mueve. */
    void arrancar() {
        activa = true;
        ultimoToque = SystemClock.uptimeMillis();
        despertar();
        seguir();
        liquido(true);
        if (chill) {
            reloj.removeCallbacks(velar);
            reloj.postDelayed(velar, CHILL_TIC_MS);
        }
    }

    /** La mesa deja de verse (otra pagina, otra pantalla, la app en segundo plano): los pasos y el liquido se detienen. */
    void parar() {
        activa = false;
        reloj.removeCallbacks(paso);
        reloj.removeCallbacks(sola);
        reloj.removeCallbacks(otra);
        reloj.removeCallbacks(velar);
        liquido(false);
    }

    /** Atras dentro de la mesa: cierra la eleccion de signo si esta abierta. Devuelve si habia algo que cerrar. */
    boolean atras() {
        if (signoDe < 0) return false;
        cerrarSigno();
        return true;
    }

    /** True si el cartel de fin de ronda o de partida esta en pantalla. */
    boolean cartelVisible() { return cartel.getVisibility() == VISIBLE; }

    /** True si la eleccion de signo de una carta doble esta abierta. */
    boolean eligiendoSigno() { return signoDe >= 0; }

    /**
     * La hoja de signo y el cartel salen justo donde estaba el dedo (la carta tocada, los botones de jugar), y al
     * quitarse vuelven debajo la mano, los accesos y los botones. Un toque que empieza antes de {@link #GUARDA_MS} no
     * puede ser una respuesta a lo que acaba de salir: es el segundo de un toque doble, y la mesa se lo traga entero
     * (sin el, una carta doble se jugaba sola y el cartel se cerraba sin leerse). Solo cuenta para el dedo: quien
     * activa un boton con un lector de pantalla o con teclado no pasa por aqui.
     */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            sordo = bajoElDedo != 0 && e.getEventTime() - bajoElDedo < GUARDA_MS;
            // Modo chill: tocar la mesa la despierta; si ya estaba medio a oscuras, ese toque no juega nada
            despertando = chill && sueno >= CHILL_SORDA;
            if (chill) {
                ultimoToque = SystemClock.uptimeMillis();
                despertar();
            }
        }
        return sordo || despertando || super.dispatchTouchEvent(e);
    }

    // ------------------------------------------------------------------ modo chill: la mesa se apaga sola

    /** Cuanto de apagada esta la mesa en modo chill: de 0 (despierta) a 1 (a oscuras del todo). */
    float sueno() { return sueno; }

    /** True si la mesa llego a apagarse del todo y espera un toque. */
    boolean dormida() { return dormida; }

    /** La mesa vuelve a verse entera, y a moverse si se habia parado. */
    private void despertar() {
        boolean estaba = dormida;
        dormida = false;
        if (sueno != 0f) {
            sueno = 0f;
            invalidate();
            casa.suenoCambia();
        }
        if (estaba) {
            if (activa) liquido(true);
            anunciar(c.getString(R.string.juego_chill_despierta));
        }
        if (chill && activa) {
            reloj.removeCallbacks(velar);
            reloj.postDelayed(velar, CHILL_TIC_MS);
        }
    }

    /**
     * Modo chill: lo que se activa sin el dedo (teclado, interruptor, voz) tambien mantiene despierta la mesa. Como
     * con el dedo, devuelve true si estaba medio a oscuras: entonces solo la despierta (el dedo ya la desperto al tocar).
     * Lo usan todos los controles de la mesa y, desde fuera, el marcador de pagina.
     */
    boolean soloDespierta() {
        if (!chill) return false;
        boolean oscuras = sueno >= CHILL_SORDA;
        ultimoToque = SystemClock.uptimeMillis();
        despertar();
        return oscuras;
    }

    /** Si quien juega usa un lector de pantalla que explora con el dedo: sus toques no pasan por la mesa, asi que no se apaga. */
    private boolean explorando() {
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
    }

    /** El reloj del apagado: mira cuanto lleva la mesa sin que la toquen y la va oscureciendo, despacio. */
    private final Runnable velar = new Runnable() {
        @Override public void run() {
            if (!chill || !activa || dormida) return;
            if (explorando()) {
                ultimoToque = SystemClock.uptimeMillis();
            }
            long quieta = SystemClock.uptimeMillis() - ultimoToque;
            float f = quieta <= CHILL_QUIETA_MS ? 0f : Math.min(1f, (quieta - CHILL_QUIETA_MS) / (float) CHILL_APAGA_MS);
            f = f * f * (3f - 2f * f);                   // entra y sale despacio
            if (f != sueno) {
                sueno = f;
                invalidate();
                casa.suenoCambia();
            }
            if (f >= 1f) {
                // A oscuras del todo: nada se mueve ya, y no queda nada programado. La partida esta guardada
                dormida = true;
                liquido(false);
                anunciar(c.getString(R.string.juego_chill_dormida));
                return;
            }
            reloj.postDelayed(this, CHILL_TIC_MS);
        }
    };

    @Override
    protected void dispatchDraw(android.graphics.Canvas cv) {
        if (k.retro != null) k.retro.mesa(cv, getWidth(), getHeight(), franja, pareados);
        super.dispatchDraw(cv);
        if (sueno > 0f) cv.drawColor(android.graphics.Color.argb(Math.round(255 * sueno), 0, 0, 0));
    }

    /** Modo chill: acabada la ronda, la siguiente empieza sola. */
    private final Runnable sola = new Runnable() {
        @Override public void run() {
            if (activa && chill && entreRondas()) continuar();
        }
    };

    /** Modo chill: acabada la partida, empieza otra sola (sin pasar por el vestibulo). */
    private final Runnable otra = new Runnable() {
        @Override public void run() {
            if (activa && chill && p.terminada()) casa.otraPartidaChill();
        }
    };

    // ------------------------------------------------------------------ el liquido de la mesa

    /** Le pone a ese boton un cristal con liquido dentro (el mismo cristal de siempre si el tema no lo lleva). */
    private JuegoCristal.Vidrio conLiquido(Button b, boolean principal) {
        JuegoCristal.Vidrio v = k.vidrio(ui.px(16), principal ? k.relleno : k.botonNeutro, true);
        v.liquido(k.liquidoBoton(principal, principal ? 1 : 0));
        b.setBackground(ui.conOnda(v, ui.px(16)));
        return v;
    }

    /**
     * Pone en marcha ({@code si}) o para el liquido de la mesa entera: los dos paneles, las cartas de mano y los dos
     * botones, con un solo reloj. Solo se mueve con la mesa en la ventana, si el sistema deja animar y el telefono no esta en
     * ahorro de bateria; si ahora no puede, arranca en cuanto pueda ({@link #onAttachedToWindow}, el aviso del
     * ahorro de bateria y, por si no hay aviso, {@link #vigia}). Parado, cada liquido se queda como estaba.
     */
    private void liquido(boolean si) {
        pedido = si;
        boolean ahora = si && panel[YO].liquido() != null && isAttachedToWindow() && JuegoUi.animaciones() && !enAhorro();
        // Pedido y sin poder moverse por ahora (animaciones quitadas, ahorro de bateria): se vuelve a mirar cada dos segundos
        reloj.removeCallbacks(vigia);
        if (si && !ahora && panel[YO].liquido() != null && isAttachedToWindow()) reloj.postDelayed(vigia, VIGIA_MS);
        if (ahora == goteando) return;
        goteando = ahora;
        reloj.removeCallbacks(gotear);
        for (int j = 0; j < panel.length; j++) panel[j].mover(ahora);
        for (int i = 0; i < cartas.length; i++) cartas[i].mover(ahora);
        for (int i = 0; i < cristalBoton.length; i++) {
            JuegoCristal.Liquido l = cristalBoton[i].liquido();
            if (l == null) continue;
            if (ahora) l.avanzar(SystemClock.uptimeMillis(), 0f);
            else l.parar();
        }
        if (ahora) {
            pasos = 0;
            reloj.postDelayed(gotear, JuegoTablero.PASO_MS);
        }
    }

    /** Las piezas con las que se hace esta mesa: las de la casa o, con otro acabado, las suyas. */
    JuegoUi ui() { return ui; }

    /** El cristal con el que pinta esta mesa (el del tema). */
    JuegoCristal k() { return k; }

    /** True mientras el reloj del liquido de la mesa esta en marcha. */
    boolean goteando() { return goteando; }

    private boolean enAhorro() {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isPowerSaveMode();
    }

    /** Un paso del liquido de toda la mesa: cada panel y cada carta de mano avanzan el suyo y repintan solo eso. */
    private final Runnable gotear = new Runnable() {
        @Override public void run() {
            if (!goteando) return;
            // Cada dos segundos se vuelve a mirar si el telefono ha entrado en ahorro de bateria o se han quitado las animaciones
            if (++pasos % 40 == 0 && (enAhorro() || !JuegoUi.animaciones())) {
                boolean queria = pedido;
                liquido(false);
                liquido(queria);                         // lo sigue queriendo: vuelve en cuanto pueda (lo mira el vigia)
                return;
            }
            long ahora = SystemClock.uptimeMillis();
            for (int j = 0; j < panel.length; j++) panel[j].gota(ahora);
            for (int i = 0; i < cartas.length; i++) if (cartas[i].getVisibility() == VISIBLE) cartas[i].gota(ahora);
            // Los botones: su liquido solo se ve (y solo se repinta) cuando se pueden tocar
            for (int i = 0; i < cristalBoton.length; i++) {
                JuegoCristal.Liquido l = cristalBoton[i].liquido();
                if (l == null) continue;
                Button b = i == 0 ? plantar : terminar;
                boolean seVe = b.getVisibility() == VISIBLE && b.isEnabled();
                l.avanzar(ahora, seVe ? 1.4f * k.ritmo : 0f);
                if (seVe) cristalBoton[i].invalidateSelf();
            }
            reloj.postDelayed(this, JuegoTablero.PASO_MS);
        }
    };

    /** Cada cuanto se vuelve a mirar, con el liquido pedido y parado, si ya puede moverse, en ms. */
    static final long VIGIA_MS = 2000;

    /** El liquido esta pedido pero parado porque ahora no puede moverse: si ya puede, arranca; si no, se sigue mirando. */
    private final Runnable vigia = new Runnable() {
        @Override public void run() {
            if (pedido && !goteando) liquido(true);
        }
    };

    /** El telefono entra o sale del ahorro de bateria con la mesa puesta: el liquido se para o vuelve a moverse. */
    private final BroadcastReceiver ahorro = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            liquido(activa && !dormida);                 // dormida, sigue quieta
        }
    };
    private boolean escuchando;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!escuchando) {
            // Es un aviso del sistema; aun asi se pide "no exportado", que es lo que Android 14 quiere oir
            IntentFilter filtro = new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            try {
                if (android.os.Build.VERSION.SDK_INT >= 33) getContext().registerReceiver(ahorro, filtro, Context.RECEIVER_NOT_EXPORTED);
                else getContext().registerReceiver(ahorro, filtro);
                escuchando = true;
            } catch (RuntimeException e) {
                escuchando = false;                      // sin aviso, el liquido lo vuelve a mirar el solo cada dos segundos (en marcha y parado)
            }
        }
        if (pedido) liquido(true);                       // la mesa se enseno antes de que la ventana uniera sus vistas
    }

    @Override
    protected void onDetachedFromWindow() {
        reloj.removeCallbacks(paso);
        liquido(false);
        if (escuchando) {
            try {
                getContext().unregisterReceiver(ahorro);
            } catch (RuntimeException e) {
                // ya no estaba registrado: nada que quitar
            }
            escuchando = false;
        }
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ la partida, paso a paso

    private final Runnable paso = new Runnable() {
        @Override public void run() {
            if (!activa || p.terminada() || p.esperaHumano()) return;
            if (p.fase() == JuegoPartida.FASE_RONDA) seguirRonda = false;
            hecho(p.avanzar());
        }
    };

    /** Programa el siguiente paso automatico, si lo hay y la mesa esta a la vista. */
    private void seguir() {
        reloj.removeCallbacks(paso);
        reloj.removeCallbacks(sola);
        reloj.removeCallbacks(otra);
        refrescar();
        if (!activa) return;
        if (p.terminada()) {
            if (chill) reloj.postDelayed(otra, CHILL_PAUSA_PARTIDA);     // en modo chill, otra partida empieza sola
            return;
        }
        if (p.esperaHumano()) return;
        if (entreRondas()) {
            // El cartel espera a que el jugador pida la siguiente; en modo chill no hay cartel y la ronda sigue sola
            if (chill) reloj.postDelayed(sola, CHILL_PAUSA_RONDA);
            return;
        }
        int fase = p.fase();
        reloj.postDelayed(paso, fase == JuegoPartida.FASE_RONDA ? PAUSA_RONDA : fase == JuegoPartida.FASE_ROBAR ? PAUSA_ROBO : PAUSA_RIVAL);
    }

    /** Una ronda acabo y el jugador aun no ha pedido la siguiente. */
    private boolean entreRondas() {
        return !p.terminada() && p.fase() == JuegoPartida.FASE_RONDA && p.ronda() > 0 && !seguirRonda;
    }

    /** Tras cualquier paso, del jugador o automatico: guardar, liquidar si acabo, contarlo y seguir. */
    private void hecho(List<JuegoPartida.Evento> ev) {
        if (ev.isEmpty()) return;
        JuegoBanco.guardarPartida(c, p);
        if (p.terminada()) liquidar();
        presentar(ev);
        JuegoSonido.eventos(c, ev);
        seguir();
    }

    private void liquidar() {
        if (liquidada) return;
        liquidada = true;
        cambio = JuegoBanco.liquidar(c, p);
    }

    private void accion(JuegoPartida.Jugada j) {
        if (cartelVisible() || soloDespierta()) return;
        cerrarSigno();
        hecho(p.ejecutar(j));
    }

    private void tocarCarta(int i) {
        if (soloDespierta() || cartelVisible() || p.usada(YO, i)) return;
        if (!p.esperaHumano()) {
            // Es su turno y su carta esta llegando: ni temblor ni "espera a tu turno" (la pastilla ya dice "Tu turno")
            if (p.turno() == YO && p.fase() == JuegoPartida.FASE_ROBAR) return;
            cartas[i].temblar();
            JuegoSonido.tocar(c, JuegoSonido.NO);
            anunciar(c.getString(R.string.juego_espera_turno));
            return;
        }
        if (p.cartaJugada()) {
            cartas[i].temblar();
            JuegoSonido.tocar(c, JuegoSonido.NO);
            anunciar(c.getString(R.string.juego_una_por_turno));
            return;
        }
        if (p.mano(YO, i).eligeSigno()) {
            if (signoDe == i) cerrarSigno();
            else abrirSigno(i);
            return;
        }
        jugar(i, true);
    }

    private void jugar(int i, boolean positivo) {
        cerrarSigno();
        hecho(p.jugarCarta(i, positivo));
    }

    /**
     * La pista: true si jugar ahora la carta del hueco {@code i} de la mano deja al jugador en 20 justos (la doble,
     * con cualquiera de sus dos signos). Solo cuenta lo que el jugador ya ve: su total y su mano.
     */
    boolean clava(int i) {
        JuegoCarta carta = p.mano(YO, i);
        if (carta == null || p.usada(YO, i) || !p.puedeJugarCarta(i)) return false;
        if (carta.eligeSigno()) return p.totalCon(i, true) == JuegoPartida.OBJETIVO || p.totalCon(i, false) == JuegoPartida.OBJETIVO;
        return p.totalCon(i, true) == JuegoPartida.OBJETIVO;
    }

    private void abrirSigno(int i) {
        JuegoCarta carta = p.mano(YO, i);
        signoDe = i;
        bajoElDedo = SystemClock.uptimeMillis();
        signoTitulo.setText(c.getString(R.string.juego_signo_titulo, JuegoUi.rotulo(carta)));
        int mas = p.totalCon(i, true), menos = p.totalCon(i, false);
        signoMasCarta.poner(JuegoCarta.positiva(carta.valor), false);
        signoMasTexto.setText(c.getString(R.string.juego_signo_queda, mas));
        signoMas.setContentDescription(c.getString(R.string.juego_signo_mas_a11y, carta.valor, mas));
        signoMenosCarta.poner(JuegoCarta.negativa(carta.valor), false);
        signoMasCarta.senalar(mas == JuegoPartida.OBJETIVO);         // la pista tambien dice con que signo
        signoMenosCarta.senalar(menos == JuegoPartida.OBJETIVO);
        signoMenosTexto.setText(c.getString(R.string.juego_signo_queda, menos));
        signoMenos.setContentDescription(c.getString(R.string.juego_signo_menos_a11y, carta.valor, menos));
        signo.setVisibility(VISIBLE);
        refrescar();
        signo.announceForAccessibility(signoTitulo.getText());
    }

    private void cerrarSigno() {
        if (signoDe < 0) return;
        signoDe = -1;
        bajoElDedo = SystemClock.uptimeMillis();
        signo.setVisibility(GONE);
        refrescar();
    }

    /** El boton del cartel: la ronda siguiente o, acabada la partida, de vuelta al vestibulo. */
    private void continuar() {
        if (p.terminada()) {
            casa.mostrar(JuegoPantalla.VESTIBULO);
            return;
        }
        if (!entreRondas()) return;
        seguirRonda = true;
        seguir();
    }

    // ------------------------------------------------------------------ contar lo que pasa (sin texto en pantalla)

    /**
     * Lo que acaba de pasar: las cartas llegan a su panel con su animacion (y el contador cuenta) y los lectores de
     * pantalla lo oyen. En pantalla no se escribe nada.
     */
    private void presentar(List<JuegoPartida.Evento> ev) {
        StringBuilder dicho = new StringBuilder();
        for (int n = 0; n < ev.size(); n++) {
            JuegoPartida.Evento e = ev.get(n);
            boolean yo = e.jugador == YO;
            String s = null;
            switch (e.tipo) {
                case JuegoPartida.Evento.RONDA:
                    s = yo ? c.getString(R.string.juego_ev_ronda_tu, e.valor) : c.getString(R.string.juego_ev_ronda_rival, e.valor, rival);
                    break;
                case JuegoPartida.Evento.ROBO:
                    panel[e.jugador].llegada(false);
                    s = yo ? c.getString(R.string.juego_ev_robas, e.valor, e.total) : c.getString(R.string.juego_ev_roba, rival, e.valor, e.total);
                    break;
                case JuegoPartida.Evento.CARTA:
                    panel[e.jugador].llegada(true);
                    s = yo ? c.getString(R.string.juego_ev_juegas, rotuloMesa(e.valor), e.total)
                            : c.getString(R.string.juego_ev_juega, rival, rotuloMesa(e.valor), e.total);
                    break;
                case JuegoPartida.Evento.TURNO_FIN:
                    if (yo && !p.plantado(EL)) s = c.getString(R.string.juego_ev_turno_rival, rival);
                    break;
                case JuegoPartida.Evento.PLANTADO:
                    if (e.valor == 1) s = yo ? c.getString(R.string.juego_ev_veinte_tu) : c.getString(R.string.juego_ev_veinte_rival, rival);
                    else s = yo ? c.getString(R.string.juego_ev_plantas, e.total) : c.getString(R.string.juego_ev_planta, rival, e.total);
                    break;
                case JuegoPartida.Evento.PASADO:
                    s = yo ? c.getString(R.string.juego_ev_pasas, e.total) : c.getString(R.string.juego_ev_pasa, rival, e.total);
                    break;
                case JuegoPartida.Evento.MESA_LLENA:
                    s = yo ? c.getString(R.string.juego_ev_mesa_tu) : c.getString(R.string.juego_ev_mesa_rival, rival);
                    break;
                default:
                    break;                               // el fin de ronda y de partida los cuenta el cartel
            }
            if (s != null) {
                if (dicho.length() > 0) dicho.append(' ');
                dicho.append(s);
            }
        }
        if (p.esperaHumano() && p.total(YO) > JuegoPartida.OBJETIVO) {
            if (dicho.length() > 0) dicho.append(' ');
            dicho.append(c.getString(R.string.juego_salvate));
        }
        if (dicho.length() > 0) anunciar(dicho.toString());
    }

    /** Una carta de mano ya jugada, en cifras normales y con su signo: para los anuncios. */
    private static String rotuloMesa(int valor) {
        return (valor < 0 ? "\u2212" : "+") + Math.abs(valor);
    }

    /** Lo dice a los lectores de pantalla (y lo recuerda en {@link #anunciado}); en pantalla no se escribe. */
    private void anunciar(String s) {
        anunciado = s;
        announceForAccessibility(s);
    }

    // ------------------------------------------------------------------ poner la pantalla al dia

    private void refrescar() {
        boolean fin = p.terminada();
        boolean entre = entreRondas();
        boolean humano = p.esperaHumano();
        int ronda = Math.max(1, p.ronda());
        cifraRonda.poner(ronda);
        datoRonda.setContentDescription(c.getString(R.string.juego_titulo_ronda, ronda));
        cifraApuesta.poner(apuesta);
        datoApuesta.setContentDescription(c.getString(R.string.juego_titulo_apuesta, apuesta));

        for (int i = 0; i < cartas.length; i++) {
            JuegoCarta carta = p.mano(YO, i);
            boolean usada = p.usada(YO, i);
            cartas[i].poner(carta, usada);
            cartas[i].apagar(!usada && !p.puedeJugarCarta(i));
            cartas[i].elegir(signoDe == i);
            cartas[i].senalar(clava(i));
            // Oscurecida = ahora no se puede jugar (no es tu turno o ya jugaste una): tambien se lo dice a quien no la ve.
            // Y la pista: la que ahora deja en 20 justos
            cartas[i].setContentDescription(usada
                    ? c.getString(R.string.juego_a11y_usada, JuegoPantalla.nombre(c, carta))
                    : cartas[i].apagada() ? c.getString(R.string.juego_a11y_apagada, JuegoPantalla.nombre(c, carta))
                    : cartas[i].senalada() ? c.getString(R.string.juego_a11y_clava, JuegoPantalla.nombre(c, carta))
                    : JuegoPantalla.nombre(c, carta));
        }
        terminar.setEnabled(humano);
        // Con mas de 20 y el turno (queda una carta que aun salva), terminar el turno o plantarse pierden la ronda: el
        // boton grande dice lo que hace y "Plantarse", que haria lo mismo, se apaga. Con 20 o menos, lo de siempre
        boolean pasado = humano && p.total(YO) > JuegoPartida.OBJETIVO;
        String dice = c.getString(pasado ? R.string.juego_rendir : R.string.juego_terminar);
        if (!dice.contentEquals(terminar.getText())) terminar.setText(dice);
        // Y por debajo de lo que el oponente ya tiene en la mesa, plantarse seria darle la ronda: tambien se apaga
        plantar.setEnabled(humano && !pasado && !p.plantarsePierde());
        plantar.setContentDescription(c.getString(R.string.juego_plantarse_a11y, p.total(YO)));

        boolean cerrada = fin || entre;
        // Pedida la ronda siguiente, hasta que se reparte los paneles siguen contando la que acabo (quien gano, quien se paso)
        boolean acabada = cerrada || (p.fase() == JuegoPartida.FASE_RONDA && p.ronda() > 0);
        int activo = cerrada || p.fase() == JuegoPartida.FASE_RONDA ? JuegoPartida.NADIE : p.turno();
        int ganador = acabada && !p.abandonada() ? p.ganadorRonda() : JuegoPartida.NADIE;
        boolean decidida = acabada && !p.abandonada();
        int delante = acabada ? ganador : ventaja();
        for (int j = 0; j < 2; j++) {
            if (j == EL) manoRival.invalidate();
            int tipo = tipoMarca(j, decidida, ganador);
            String turno = activo != j ? "" : c.getString(j == YO ? R.string.juego_turno_tu : R.string.juego_turno_rival);
            panel[j].estado(activo == j, ganador == j, textoMarca(j, tipo), tipo, turno,
                    delante == JuegoPartida.NADIE ? 0 : delante == j ? 1 : -1);
            String dicho = describir(j, delante != j ? 0 : acabada ? (j == YO ? R.string.juego_a11y_ganaste : R.string.juego_a11y_gano)
                    : j == YO ? R.string.juego_a11y_delante_tu : R.string.juego_a11y_delante);
            if (j == YO) dichoTuyo = dicho;              // se pone con la racha, si la hay
            else panel[j].setContentDescription(dicho);
        }
        tanteo.poner(p.rondasGanadas(YO), p.rondasGanadas(EL));
        if (racha != null) racha.poner(JuegoBanco.racha(c));
        ponerRacha();

        if (cerrada) ponerCartel(fin);
        // En modo chill no sale cartel: lo que paso lo dicen los paneles y el tanteo (y un lector de pantalla lo oye
        // igual), y la mesa sigue sola. La mano y los botones se quedan en su sitio, apagados hasta el siguiente turno
        boolean conCartel = cerrada && !chill;
        if (conCartel != cartelVisible()) bajoElDedo = SystemClock.uptimeMillis();
        cartel.setVisibility(conCartel ? VISIBLE : GONE);
        // El cartel y la eleccion de signo ocupan el sitio de los controles: los paneles, con sus contadores, siguen a la vista
        int controles = conCartel || signoDe >= 0 ? INVISIBLE : VISIBLE;
        terminar.setVisibility(controles);
        plantar.setVisibility(controles);
        for (int i = 0; i < cartas.length; i++) cartas[i].setVisibility(controles);
        // Una partida sin apuesta no tiene nada que abandonar: se sale con la flecha y se sigue cuando se quiera
        abandonar.setVisibility(fin || libre ? INVISIBLE : VISIBLE);
        // El acceso a las reglas lo quita onLayout al acabar la partida; en modo chill no sale un cartel que la pida
        if (fin && acceso[JuegoAcceso.REGLAS].getVisibility() == VISIBLE) requestLayout();
    }

    /**
     * Pone la racha en el sitio libre que haya junto a los puntos del jugador, sin mover nada: por su lado de fuera o,
     * donde las rondas van dentro de su panel (que alli empieza justo en ellas o en el nombre), por el otro. Y deja dicho
     * el tanteo.
     */
    private void ponerRacha() {
        boolean conTanteo = tanteo.getVisibility() == VISIBLE;
        String rondas = c.getString(R.string.juego_rondas_marcador, p.rondasGanadas(YO), rival, p.rondasGanadas(EL)), tuyo = dichoTuyo;
        if (racha != null && racha.partidas() > 0) {
            // Se dice una vez: con las rondas, que sin el tanteo a la vista las cuenta el panel del jugador
            String dicha = c.getResources().getQuantityString(R.plurals.juego_a11y_racha, racha.partidas(), racha.partidas());
            if (conTanteo) rondas += ". " + dicha;
            else tuyo += " " + dicha + ".";
        }
        tanteo.setContentDescription(rondas);
        panel[YO].setContentDescription(tuyo);
        if (racha == null || getWidth() == 0) return;
        // En la barra, lo ultimo que hay a la izquierda: la flecha o la ficha de una apuesta (una partida empezada antes de encender el modo)
        View antes = datoApuesta.getVisibility() == VISIBLE ? datoApuesta : barra.getChildAt(0);
        if (conTanteo) {
            android.graphics.RectF punto = tanteo.rectPunto(YO, 0), nombre = tanteo.rectNombre(YO);
            boolean aparte = tanteo.escalonado();
            racha.colocar(rTanteo.left + (aparte ? Math.min(punto.left, nombre.left) : nombre.left), aparte ? 0f : antes.getRight(),
                    rTanteo.top + punto.centerY(), punto.width());
        } else {
            android.graphics.RectF libre = panel[YO].libreTrasRondas();
            if (racha.colocar(rPanel[YO].left + libre.left, rPanel[YO].left + libre.right, rPanel[YO].top + libre.centerY(), libre.height())) return;
            // En un panel pequeno, entre los puntos y el total no caben tres cifras (ni a veces una): va encima de el, en
            // la barra
            float fin = abandonar.getVisibility() == VISIBLE ? abandonar.getLeft() : barra.getWidth() - barra.getPaddingRight();
            racha.colocar(antes.getRight(), fin, rBarra.exactCenterY(), libre.height());
        }
    }

    private String dichoTuyo = "";       // lo que se dice del panel del jugador, sin la racha

    /**
     * Quien va por delante en la ronda en juego: quien esta mas cerca de 20 sin pasarse. {@link JuegoPartida#NADIE}
     * si van iguales o si los dos se han pasado.
     */
    int ventaja() {
        int mio = p.total(YO), suyo = p.total(EL);
        boolean valgo = mio <= JuegoPartida.OBJETIVO, vale = suyo <= JuegoPartida.OBJETIVO;
        if (valgo && vale) return mio > suyo ? YO : suyo > mio ? EL : JuegoPartida.NADIE;
        return valgo ? YO : vale ? EL : JuegoPartida.NADIE;
    }

    /**
     * Lo que dice la pastilla de estado de ese jugador. Con la ronda decidida ({@code cerrada}): gana, pierde (o se
     * paso, que lo explica mejor) o empate; si no, lo que lleva: mas de 20 pero aun con arreglo, 20 justos o plantado.
     */
    private int tipoMarca(int j, boolean cerrada, int ganador) {
        if (cerrada && ganador == j) return JuegoTablero.GANA;
        int total = p.total(j);
        if (cerrada && ganador == JuegoPartida.NADIE) return JuegoTablero.EMPATE;
        if (cerrada && total <= JuegoPartida.OBJETIVO) return JuegoTablero.PIERDE;
        if (total > JuegoPartida.OBJETIVO) return !cerrada && !p.plantado(j) ? JuegoTablero.SOBRE : JuegoTablero.PASADO;
        if (total == JuegoPartida.OBJETIVO) return JuegoTablero.VEINTE;
        if (p.plantado(j)) return JuegoTablero.PLANTADO;
        return JuegoTablero.SIN_MARCA;
    }

    private String textoMarca(int j, int tipo) {
        if (chill) {
            // En modo chill no hay cartel: el fin de la partida lo cuenta quien la gana, en una linea y sin exclamaciones
            if (tipo == JuegoTablero.GANA && p.terminada()) return c.getString(j == YO ? R.string.juego_chill_fin_tu : R.string.juego_chill_fin_rival);
        }
        if (k.minimo && tipo == JuegoTablero.VEINTE) return c.getString(R.string.juego_chill_veinte);
        switch (tipo) {
            case JuegoTablero.GANA:
                return c.getString(j == YO ? R.string.juego_marca_gana_tu : R.string.juego_marca_gana);
            case JuegoTablero.PIERDE:
                return c.getString(j == YO ? R.string.juego_marca_pierde_tu : R.string.juego_marca_pierde);
            case JuegoTablero.EMPATE:
                return c.getString(R.string.juego_marca_empate);
            case JuegoTablero.SOBRE:
                return c.getString(R.string.juego_marca_sobre);
            case JuegoTablero.PASADO:
                return c.getString(j == YO ? R.string.juego_marca_pasado_tu : R.string.juego_marca_pasado);
            case JuegoTablero.VEINTE:
                return c.getString(R.string.juego_marca_veinte);
            case JuegoTablero.PLANTADO:
                return c.getString(R.string.juego_marca_plantado);
            default:
                return "";
        }
    }

    private void ponerCartel(boolean fin) {
        int g = fin ? p.ganador() : p.ganadorRonda();
        int tituloRes = fin ? (g == YO ? R.string.juego_fin_ganada : R.string.juego_fin_perdida)
                : g == YO ? R.string.juego_ronda_ganada : g == EL ? R.string.juego_ronda_perdida : R.string.juego_ronda_empate;
        cartelTitulo.setText(tituloRes);
        cartelDetalle.setText(motivo());
        cartelRondas.setText(c.getString(R.string.juego_rondas_marcador, p.rondasGanadas(YO), rival, p.rondasGanadas(EL)));
        if (fin) {
            boolean gana = cambio > 0;
            String saldo = c.getString(R.string.juego_saldo, JuegoBanco.creditos(c));
            String delta = cambio == 0 ? "" : c.getString(gana ? R.string.juego_cambio_mas : R.string.juego_cambio_menos, Math.abs(cambio));
            cartelCreditos.setText(delta.isEmpty() ? saldo : delta + " \u00b7 " + saldo);
            cartelCreditos.setTextColor(gana ? k.acento : cambio == 0 ? k.tenue : k.aviso);     // sin apuesta no se pierde nada
            cartelCreditos.setVisibility(VISIBLE);
        } else {
            cartelCreditos.setVisibility(GONE);
        }
        // Con el acabado retro, el canal de luz del cartel dice lo mismo que su titulo
        if (k.retro != null) cristalCartel.anillo(g == YO ? k.retro.filoBien : g == EL ? k.retro.filoMal : 0, ui.px(1.5f));
        cartelBoton.setText(fin ? R.string.juego_continuar : R.string.juego_siguiente_ronda);
        String todo = cartelTitulo.getText() + ". " + cartelDetalle.getText()
                + (fin ? " " + cartelCreditos.getText() : "") + " " + cartelRondas.getText();
        if (!todo.contentEquals(cartel.getContentDescription() == null ? "" : cartel.getContentDescription())) {
            cartel.setContentDescription(todo);
            anunciar(todo);
        }
    }

    /** Por que acabo la ultima ronda, leido del estado (vale tambien para una partida recuperada). */
    private String motivo() {
        if (p.abandonada()) return c.getString(R.string.juego_motivo_abandono);
        int g = p.ganadorRonda();
        int th = p.total(YO), tr = p.total(EL);
        if (g == JuegoPartida.NADIE) return c.getString(R.string.juego_motivo_empate, th);
        int perdedor = 1 - g;
        if (p.total(perdedor) > JuegoPartida.OBJETIVO) {
            return perdedor == YO ? c.getString(R.string.juego_motivo_pasas, th) : c.getString(R.string.juego_motivo_pasa, rival, tr);
        }
        if (p.enMesa(g) >= JuegoPartida.MESA_MAX) {
            return g == YO ? c.getString(R.string.juego_motivo_mesa_tu) : c.getString(R.string.juego_motivo_mesa_rival, rival);
        }
        return g == YO ? c.getString(R.string.juego_motivo_total_tu, th, tr) : c.getString(R.string.juego_motivo_total_rival, rival, tr, th);
    }

    /**
     * El panel de un jugador en una frase, para lectores de pantalla (siempre con numeros normales). {@code delante}:
     * la frase de quien va por delante o de quien gano la ronda (0 si no toca decirlo).
     */
    private String describir(int j, int delante) {
        StringBuilder b = new StringBuilder();
        b.append(c.getString(R.string.juego_a11y_zona, j == YO ? c.getString(R.string.juego_tu) : rival, p.total(j), p.enMesa(j), p.rondasGanadas(j)));
        if (p.enMesa(j) > 0) {
            StringBuilder lista = new StringBuilder();
            for (int i = 0; i < p.enMesa(j); i++) {
                if (i > 0) lista.append(", ");
                int v = p.valorMesa(j, i);
                lista.append(p.cartaMesa(j, i) == null ? String.valueOf(v)
                        : c.getString(v < 0 ? R.string.juego_dicho_menos : R.string.juego_dicho_mas, Math.abs(v)));
            }
            b.append(' ').append(c.getString(R.string.juego_a11y_cartas, lista));
        }
        if (p.plantado(j)) b.append(' ').append(c.getString(j == YO ? R.string.juego_pie_plantas : R.string.juego_pie_planta)).append('.');
        if (delante != 0) b.append(' ').append(c.getString(delante));
        // Y lo que dice su estado (de quien es el turno, mas de 20, de quien es la partida), si no lo ha dicho ya
        int tipo = panel[j].estadoTipo();
        boolean dicho = tipo == JuegoTablero.SIN_MARCA || tipo == JuegoTablero.PLANTADO || (tipo == JuegoTablero.GANA && !(chill && p.terminada()));
        if (!dicho) b.append(' ').append(panel[j].estadoTexto()).append('.');
        if (j == EL) b.append(' ').append(c.getString(R.string.juego_a11y_mano_rival, p.enMano(EL)));
        return b.toString();
    }

    // ------------------------------------------------------------------ medida y disposicion

    /** Alto, en dp, de las cifras de la ronda y de la apuesta en la barra: son datos de la partida, no letra pequena. */
    static final float CIFRA_BARRA_DP = 20f;
    /** Alto, en dp, de la cifra de la apuesta dentro de su ficha del acento. */
    static final float CIFRA_APUESTA_DP = 16f;
    /** Cuanto baja, en dp, la pastilla de "Abandonar" dentro de su vista (ver {@link JuegoUi#botonPastilla}). */
    static final int ABANDONAR_BAJA_DP = 6;
    /** Tamano de letra de "Abandonar", en sp, y el mas pequeno al que encoge si la barra no da para mas. */
    private static final float ABANDONAR_SP = 13f, ABANDONAR_MIN_SP = 10f;
    /** El aire a cada lado del rotulo de "Abandonar" dentro de su pastilla, en dp: el mismo en todas las pantallas. */
    static final int ABANDONAR_RELLENO_DP = 12;
    /** Lo que queda como poco entre la ficha de la apuesta y la pastilla de "Abandonar", en dp. */
    static final int ABANDONAR_APARTE_DP = 8;
    /**
     * Respiros de la barra, de holgados a apretados, en dp: antes de la ronda, antes de la apuesta y a cada lado
     * del rotulo de abandonar.
     */
    private static final int[][] BARRA_RESPIROS = {{6, 18, 12}, {4, 12, 8}, {2, 8, 4}};

    /** Hasta donde crece "Abandonar" con la letra del sistema, en dp: lo que su pastilla, de {@link JuegoUi#PASTILLA_DP} dp, deja respirar. */
    private static final float ABANDONAR_MAX_DP = 20f;
    /** Lo mas pequeno a lo que encogen los rotulos de la ronda y de la apuesta, en dp: lo que miden con la letra del sistema a su tamano. */
    static final float ROTULO_BARRA_MIN_DP = 11.5f;
    /** Altura de la cifra y relleno a los lados de la ficha de la apuesta encogida, en dp, y su relleno normal. */
    private static final int FICHA_JUSTA_DP = 13, FICHA_JUSTA_RELLENO_DP = 6, FICHA_RELLENO_DP = 10;

    // El tamano de los rotulos de la ronda y de la apuesta con la letra del sistema, en px
    private float rotuloNormal;

    /**
     * En un telefono estrecho con la letra grande la barra no cabe entera (flecha, ronda, apuesta, abandonar y el
     * sitio del marcador de pagina): antes de que "Abandonar" salga cortado se aprietan los respiros, encoge su letra lo
     * justo y, si aun falta, la ficha de la apuesta. Con la letra enorme (mas del 130 %) ni eso basta: encogen tambien los
     * rotulos de la ronda y de la apuesta, hasta que "Abandonar" llega a su minimo o los tres se leen al mismo tamano.
     * Y antes que nada, los rotulos no crecen mas de lo que deja el alto de la barra: aplastaban los numeros de debajo.
     */
    private void ajustarBarra(int w, int alto) {
        TextView[] rotulos = {(TextView) datoRonda.getChildAt(0), (TextView) datoApuesta.getChildAt(0)};
        if (rotuloNormal == 0f) rotuloNormal = rotulos[0].getTextSize();
        boolean ronda = datoRonda.getVisibility() != GONE, apuesta = datoApuesta.getVisibility() != GONE;
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float normal = Math.min(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, ABANDONAR_SP, dm), ABANDONAR_MAX_DP * dm.density);
        float minimo = Math.min(normal, android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, ABANDONAR_MIN_SP, dm));
        float suelo = Math.min(rotuloNormal, ROTULO_BARRA_MIN_DP * dm.density);
        android.graphics.Paint pincel = new android.graphics.Paint(rotulos[0].getPaint());
        float letra = rotuloNormal;
        // Lo que el alto de la barra deja al rotulo, encima del numero mas alto
        int numero = 0;
        if (ronda) numero = cifraRonda.altoA(CIFRA_BARRA_DP, 0);
        if (apuesta) numero = Math.max(numero, cifraApuesta.altoA(CIFRA_APUESTA_DP, ui.px(3)));
        int sitioRotulo = alto - ui.px(5) - numero;
        for (pincel.setTextSize(letra); letra > suelo && altoLinea(pincel) > sitioRotulo; pincel.setTextSize(letra)) letra = Math.max(suelo, letra - 0.5f);

        android.graphics.Paint suyo = new android.graphics.Paint(abandonar.getPaint());
        suyo.setTextSize(normal);
        float texto = suyo.measureText(abandonar.getText().toString());
        int fijo = w - barra.getPaddingLeft() - barra.getPaddingRight() - ui.px(48) - ui.px(ABANDONAR_APARTE_DP);
        int entera = apuesta ? cifraApuesta.anchoA(CIFRA_APUESTA_DP, ui.px(FICHA_RELLENO_DP)) : 0;
        int encogida = apuesta ? cifraApuesta.anchoA(FICHA_JUSTA_DP, ui.px(FICHA_JUSTA_RELLENO_DP)) : 0;
        boolean justa;
        int[] respiros;
        float hueco;
        while (true) {
            pincel.setTextSize(letra);
            int anchoRonda = ronda ? Math.max(ancho(rotulos[0], pincel), cifraRonda.anchoA(CIFRA_BARRA_DP, 0)) : 0;
            int nombre = apuesta ? ancho(rotulos[1], pincel) : 0;
            justa = false;
            respiros = respiros(fijo - anchoRonda - Math.max(nombre, entera), texto);
            hueco = hueco(fijo - anchoRonda - Math.max(nombre, entera), respiros);
            if (texto * minimo / normal > hueco && apuesta && entera >= nombre) {
                // Ni con los respiros mas apretados y la letra a su minimo cabe: encoge la ficha, si es ella la que manda en el ancho
                justa = true;
                respiros = respiros(fijo - anchoRonda - Math.max(nombre, encogida), texto);
                hueco = hueco(fijo - anchoRonda - Math.max(nombre, encogida), respiros);
            }
            if (texto * minimo / normal <= hueco || letra <= suelo || letra <= normal * hueco / texto) break;
            letra = Math.max(suelo, letra - 0.5f);
        }
        // Si ni asi, la letra de "Abandonar" baja hasta los mismos 10 dp que mide con la letra del sistema a su tamano
        if (texto * minimo / normal > hueco) minimo = Math.min(minimo, ABANDONAR_MIN_SP * dm.density);
        float px = normal;
        if (texto > hueco && texto > 0) px = Math.max(minimo, (float) Math.floor(px * hueco / texto * 2f) / 2f);
        // El ancho del rotulo no baja en proporcion exacta con su letra (cada glifo redondea el suyo): se mide al tamano
        // elegido y, si aun pasa del hueco, la letra baja de medio en medio px
        for (suyo.setTextSize(px); px > minimo && Math.ceil(suyo.measureText(abandonar.getText().toString())) > hueco + 1; suyo.setTextSize(px)) px -= 0.5f;

        // Y se pone todo, solo si cambia: aqui se esta midiendo y pedir otra medida cada vez no acabaria nunca
        fichaJusta(justa);
        for (int i = 0; i < 2; i++) if (rotulos[i].getTextSize() != letra) rotulos[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, letra);
        // (lo que miden los dos datos lo usa tambien tanteoEnLaBarra, aunque la apuesta no este a la vista)
        int libre = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        if (!k.minimo) datoRonda.measure(libre, libre);  // con lo minimo no esta: no ocupa
        datoApuesta.measure(libre, libre);
        ((LinearLayout.LayoutParams) datoRonda.getLayoutParams()).leftMargin = ui.px(respiros[0]);
        ((LinearLayout.LayoutParams) datoApuesta.getLayoutParams()).leftMargin = ui.px(respiros[1]);
        // Dentro de la pastilla el rotulo lleva siempre el mismo aire (la pastilla no engorda donde sobra sitio); solo
        // en una barra muy justa lleva algo menos
        int lado = ui.px(rellenoAbandonar(respiros));
        if (abandonar.getPaddingLeft() != lado) abandonar.setPadding(lado, abandonar.getPaddingTop(), lado, abandonar.getPaddingBottom());
        if (abandonar.getTextSize() != px) abandonar.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
    }

    /** Los respiros mas holgados con los que "Abandonar", de ese ancho, cabe en ese sitio; si no cabe, los mas apretados. */
    private int[] respiros(int sitio, float texto) {
        for (int[] r : BARRA_RESPIROS) if (ui.px(r[0]) + ui.px(r[1]) + 2 * ui.px(rellenoAbandonar(r)) + Math.ceil(texto) + 1 <= sitio) return r;
        return BARRA_RESPIROS[BARRA_RESPIROS.length - 1];
    }

    /** Lo que ese sitio deja al rotulo de "Abandonar" con esos respiros, en px. */
    private float hueco(int sitio, int[] respiros) {
        return sitio - ui.px(respiros[0]) - ui.px(respiros[1]) - 2 * ui.px(rellenoAbandonar(respiros)) - 1;
    }

    /** El alto de una linea con ese pincel, en px. */
    private static int altoLinea(android.graphics.Paint pincel) {
        android.graphics.Paint.FontMetricsInt m = pincel.getFontMetricsInt();
        return m.bottom - m.top;
    }

    /** El ancho del texto de esa vista tal como se ve (en mayusculas, si va en ellas) con ese pincel, en px. */
    private static int ancho(TextView t, android.graphics.Paint pincel) {
        CharSequence s = t.getTransformationMethod() == null ? t.getText() : t.getTransformationMethod().getTransformation(t.getText(), t);
        return (int) Math.ceil(pincel.measureText(s.toString()));
    }

    /** La ficha de la apuesta va encogida. */
    private boolean fichaVaJusta;

    /** Encoge la ficha de la apuesta (cifra de 13 dp y menos relleno) o la devuelve a su tamano. */
    private void fichaJusta(boolean si) {
        if (fichaVaJusta == si) return;
        fichaVaJusta = si;
        cifraApuesta.alto(si ? FICHA_JUSTA_DP : CIFRA_APUESTA_DP);
        int lado = ui.px(si ? FICHA_JUSTA_RELLENO_DP : FICHA_RELLENO_DP);
        cifraApuesta.setPadding(lado, ui.px(3), lado, ui.px(3));
    }

    /** Deja el acceso del sonido como esta el sonido: su dibujo y lo que dice a un lector de pantalla. */
    private void sonidoPuesto(boolean si) {
        acceso[JuegoAcceso.SONIDO].encendido(si);
        acceso[JuegoAcceso.SONIDO].setContentDescription(c.getString(R.string.juego_sonido) + ". " + c.getString(si ? R.string.juego_sonido_si : R.string.juego_sonido_no));
    }

    /** El aire, en dp, a cada lado del rotulo de "Abandonar" dentro de su pastilla con esos respiros de la barra. */
    private static int rellenoAbandonar(int[] respiros) { return Math.min(ABANDONAR_RELLENO_DP, respiros[2] + 4); }

    private static void medir(View v, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, h), MeasureSpec.EXACTLY));
    }

    /** True si la ultima medida puso la mano y los botones en una columna a la derecha. */
    boolean lateral() { return lateral; }

    /** True si la ultima medida puso los dos paneles uno junto al otro (el del jugador a la izquierda y el del oponente a la derecha). */
    boolean pareados() { return pareados; }

    /** Lo que la vista de una carta de mano deja libre alrededor de su dibujo (el halo y el anillo de elegida), en px. */
    private int margenCarta() { return ui.px(6); }

    /** El alto de la vista de una carta de mano cuyo dibujo mide ese ancho. */
    private int altoCarta(int anchoDibujo) {
        return (int) Math.ceil(anchoDibujo / JuegoUi.PROPORCION) + margenCarta();
    }

    /**
     * El rotulo de un boton en una linea: a su tamano o, si el boton sale estrecho (letra grande, idioma largo),
     * con menos relleno a los lados y la letra encogida lo justo.
     */
    private void rotulo(Button b, float tamSp, int anchoPx) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float normal = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, tamSp, dm);
        float minimo = Math.min(normal, 11f * dm.density);
        android.graphics.Paint pincel = new android.graphics.Paint(b.getPaint());
        pincel.setTextSize(normal);
        float texto = pincel.measureText(b.getText().toString());
        int relleno = ui.px(14);
        if (texto > anchoPx - 2 * relleno - 2) relleno = ui.px(6);
        float hueco = anchoPx - 2 * relleno - 2;
        float px = normal;
        if (texto > hueco && texto > 0) px = Math.max(minimo, (float) Math.floor(normal * hueco / texto * 2f) / 2f);
        // El ancho no baja en proporcion exacta con la letra: se mide al tamano elegido y, si aun pasa de lo que deja el boton,
        // baja de medio en medio px (un pixel de mas partia el rotulo en dos lineas y la segunda no se ve)
        for (pincel.setTextSize(px); px > minimo && Math.ceil(pincel.measureText(b.getText().toString())) > hueco + 2; pincel.setTextSize(px)) px = Math.max(minimo, px - 0.5f);
        if (b.getPaddingLeft() != relleno) b.setPadding(relleno, 0, relleno, ui.sombraPx);
        if (b.getTextSize() != px) b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
    }

    /**
     * El tamano de letra, en px, con el que el total escrito bajo una opcion de signo (ya medida) cabe en una linea:
     * el suyo (14 sp) o, si la opcion ha salido estrecha, lo justo menos (antes el texto se partia y solo se veia
     * "quedas en", sin el total).
     */
    private float enUnaLinea(TextView t) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float normal = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14f, dm);
        android.graphics.Paint pincel = new android.graphics.Paint(t.getPaint());
        pincel.setTextSize(normal);
        float texto = pincel.measureText(t.getText().toString()), hueco = t.getMeasuredWidth() - t.getPaddingLeft() - t.getPaddingRight() - 2;
        if (texto <= hueco || hueco <= 0) return normal;
        return Math.max(Math.min(normal, 10f * dm.density), (float) Math.floor(normal * hueco / texto * 2f) / 2f);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        if (w == 0 || h == 0) return;
        int lado = ui.px(w < ui.px(340) ? 8 : w >= ui.px(700) ? 16 : 12);
        // Con poco alto la barra se queda en 52 dp: lo justo para que la pastilla del marcador (acaba a 51 dp) no pise el panel
        boolean bajo = h < ui.px(480);
        int barraH = ui.px(bajo ? 52 : 56);
        rBarra.set(0, 0, w, barraH);
        int abajo = ui.px(bajo ? 6 : 12);

        lateral = false;
        pareados = false;
        enLibro(false);
        enFranjas(false);
        rTanteo.setEmpty();
        rMano.setEmpty();
        for (int j = 0; j < 2; j++) rAcceso[j].setEmpty();
        boolean ancha = w >= ui.px(600) && w >= h * 1.05f;
        // El tablero clasico, en cualquier pantalla grande: la mesa de frente
        boolean frenteAncha = tablero == JuegoBanco.TABLERO_CLASICO && w >= ui.px(600) && h >= ui.px(600);
        if (!frenteAncha && !ancha && w >= ui.px(600) && h >= ui.px(600) && h < w * CASI_CUADRADA) {
            // Ancha pero algo mas alta que ancha (un plegable desplegado en su postura natural): se prueban las dos
            // disposiciones y los paneles van juntos si asi las cartas de la rejilla salen claramente mayores
            medirVertical(w, h, lado, barraH, abajo);
            float apilados = pareados ? 0f : panel[YO].cartaEn(rPanel[YO].width(), rPanel[YO].height());
            for (int j = 0; j < 2; j++) panel[j].sinFila(false);
            medirDesplegada(w, h, lado, barraH, abajo);
            ancha = apilados == 0f || panel[YO].cartaEn(rPanel[YO].width(), rPanel[YO].height()) >= apilados * JUNTOS_GANAN;
            pareados = false;
            enLibro(false);
            rTanteo.setEmpty();
            rMano.setEmpty();
            for (int j = 0; j < 2; j++) rAcceso[j].setEmpty();
        }
        if (ancha && !frenteAncha) for (int j = 0; j < 2; j++) panel[j].sinFila(false);
        if (frenteAncha) medirDeFrenteAncha(w, h, lado, barraH, abajo);
        else if (ancha && h < ui.px(600)) medirApaisada(w, h, lado, barraH, abajo);
        else if (ancha) medirDesplegada(w, h, lado, barraH, abajo);
        else medirVertical(w, h, lado, barraH, abajo);
        // Y en un telefono en vertical con sitio para los dos paneles uno encima del otro: la mesa se ve de frente
        if (tablero == JuegoBanco.TABLERO_CLASICO && !ancha && !pareados && w < ui.px(600)) medirDeFrente(w, h, lado, barraH, abajo);
        // Con los paneles uno encima del otro y sin ancho de sobra, los nombres del tanteo salen de la fila: cada uno, del lado de su panel
        tanteo.escalonado(!pareados && !frenteAncha && !rTanteo.isEmpty());
        ajustarBarra(w, barraH);
        medir(barra, w, barraH);
        if (pareados && ancha && !libro) tanteoEnLaBarra(w, barraH);    // en el libro, cada pagina lleva las rondas de su jugador
        medir(manoRival, rMano.width(), rMano.height());
        for (int j = 0; j < 2; j++) medir(acceso[j], rAcceso[j].width(), rAcceso[j].height());

        for (int j = 0; j < 2; j++) medir(panel[j], rPanel[j].width(), rPanel[j].height());
        int lado48 = ui.px(48);
        float enEsquina = pareados ? panel[YO].esquinaLibre(c.getString(R.string.juego_turno_tu)) : 0f;
        boolean esquina = pareados && enEsquina >= 2 * lado48 + ui.px(8 + 8);
        // Sobre un panel o sobre el cartel del libro, que ya son cristal, van sin relleno: con otra capa clara el dibujo perdia contraste
        for (int j = 0; j < 2; j++) acceso[j].enPanel(esquina || (libro && cartelVisible()));
        if (esquina) {
            // Con los paneles juntos no hay columna libre: los accesos van en la esquina de arriba a la derecha del panel
            // del jugador (a la derecha de su nombre y de su senal de turno no lleva nada), uno junto al otro y con su
            // cristal a 10 y 12 dp del borde
            // (con el retro, cuyo canal de luz va metido en la zona, otro tanto mas adentro: que no se monten en el)
            int dentro = k.retro != null ? ui.px(6) : 0;
            int xA = rPanel[YO].right - ui.px(8) - Math.min(dentro, (int) enEsquina - 2 * lado48 - ui.px(8)) - 2 * lado48, yA = rPanel[YO].top + ui.px(6) + dentro;
            for (int j = 0; j < 2; j++) {
                rAcceso[j].set(xA + j * lado48, yA, xA + (j + 1) * lado48, yA + lado48);
                medir(acceso[j], lado48, lado48);
            }
        }
        for (int i = 0; i < cartas.length; i++) medir(cartas[i], rCartas[i].width(), rCartas[i].height());
        rotulo(plantar, 16f, rPlantar.width());
        rotulo(terminar, 18f, rTerminar.width());
        medir(plantar, rPlantar.width(), rPlantar.height());
        medir(terminar, rTerminar.width(), rTerminar.height());
        medir(tanteo, rTanteo.width(), rTanteo.height());
        // Con el tanteo a la vista, el cartel no repite las rondas (las sigue diciendo a los lectores de pantalla)
        int verRondas = rTanteo.isEmpty() && !libro ? VISIBLE : GONE;
        if (cartelRondas.getVisibility() != verRondas) cartelRondas.setVisibility(verRondas);
        hojasALoAncho(libro || frenteAncha);
        int minimo = aLoAncho ? rCartas[0].height() - margenCarta() + ui.sombraPx : 0;
        cartel.setMinimumHeight(minimo);
        // De frente, y con las rejillas una encima de otra, hojas y cartel caben entre el panel del jugador y el fondo: sus
        // cartas son la explicacion de lo que dicen. (La mesa del modo zen no lleva cartel y su hoja se queda como esta)
        bajoPanel = deFrente || (!pareados && !k.calma);
        int bajoFranja = bajoPanel ? bajoFranja() : 0;
        cartelEnSuSitio(bajoPanel ? bajoFranja : minimo);
        signo.setMinimumHeight(minimo);
        // Las dos cartas de la hoja: a su tamano o, en una pantalla grande, lo que deje el sitio de la mano (sin subir sobre los paneles)
        hojaPrieta(bajoPanel && !aLoAncho && cartaDeHoja(false) < ui.px(72));
        int cartaSigno = bajoPanel && !aLoAncho ? cartaDeHoja(hojaPrieta) : !aLoAncho ? ui.px(72) : Math.max(ui.px(48), Math.min(ui.px(80),
                Math.round((minimo - ui.sombraPx - ui.px(12 + 2 * marcoHoja() + 16 + 4) - signoMasTexto.getLineHeight()) * JuegoUi.PROPORCION) - 1));
        if (signoMasCarta.getLayoutParams().width != cartaSigno) {
            signoMasCarta.getLayoutParams().width = cartaSigno;
            signoMenosCarta.getLayoutParams().width = cartaSigno;
            signoMasCarta.requestLayout();
            signoMenosCarta.requestLayout();
        }
        // El cartel ocupa el sitio de los controles con el alto que pida su contenido: pegado abajo (su boton queda
        // donde estaban los de jugar); con la columna lateral, centrado en ella
        cartel.measure(MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.width()), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.height()), MeasureSpec.AT_MOST));
        int ch = cartel.getMeasuredHeight();
        int cy = lateral ? rCartel.top + Math.max(0, (rCartel.height() - ch) / 2) : Math.max(rCartel.top, rCartel.bottom - ch);
        rCartel.set(rCartel.left, cy, rCartel.right, cy + ch);
        cristalCartel.suelta(k.minimo && !Rect.intersects(rCartel, rPanel[YO]) && !Rect.intersects(rCartel, rPanel[EL]));
        for (int j = 0; j < 2; j++) acceso[j].setTranslationZ(libro ? 1f : 0f);     // en el libro van sobre el cartel, que ocupa su sitio
        if (libro && cartelVisible()) {
            // Entre rondas los accesos siguen: se apartan al borde izquierdo del cartel, uno encima del otro (o el del
            // sonido solo, acabada la partida)
            int xA = rCartel.left + ui.px(10), entre = Math.min(ui.px(10), Math.max(0, ch - ui.sombraPx - 2 * lado48 - ui.px(8)));
            int medio = rCartel.top + (ch - ui.sombraPx) / 2;
            for (int j = 0; j < 2; j++) {
                int yA = p.terminada() ? medio - lado48 / 2 : j == JuegoAcceso.REGLAS ? medio - entre / 2 - lado48 : medio - entre / 2 + entre;
                rAcceso[j].set(xA, yA, xA + lado48, yA + lado48);
            }
        }
        signo.measure(MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.width()), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.height()), MeasureSpec.AT_MOST));
        // "quedas en 16" va en una linea: si no cabe en la opcion (apaisado pequeno con la letra grande), la letra de las dos encoge lo justo
        float queda = signoDe < 0 ? signoMasTexto.getTextSize() : Math.min(enUnaLinea(signoMasTexto), enUnaLinea(signoMenosTexto));
        if (signoMasTexto.getTextSize() != queda || signoMenosTexto.getTextSize() != queda) {
            signoMasTexto.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, queda);
            signoMenosTexto.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, queda);
            signo.measure(MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.width()), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.height()), MeasureSpec.AT_MOST));
        }
        tituloEnSuSitio(bajoFranja);
        int sh = signo.getMeasuredHeight();
        int sy = lateral ? rSigno.top + Math.max(0, (rSigno.height() - sh) / 2) : Math.max(rSigno.top, rSigno.bottom - sh);
        rSigno.set(rSigno.left, sy, rSigno.right, sy + sh);
    }

    /** Los dos botones en una fila: "Terminar turno", el principal, con el 60 % del ancho como poco; a su izquierda, "Plantarse". */
    private void botonesEnFila(int x, int y, int ancho, int alto, int anchoPantalla) {
        int hueco = ui.px(12);
        int tw = (int) Math.ceil(Math.max(anchoPantalla, ancho) * 0.6f + 0.01f);
        tw = Math.max(Math.min(tw, ancho - hueco - ui.px(92)), (ancho - hueco) / 2);
        rPlantar.set(x, y, x + ancho - hueco - tw, y + alto);
        rTerminar.set(x + ancho - tw, y, x + ancho, y + alto);
    }

    /** Las cuatro cartas de mano en una fila, juntas y centradas en ese ancho; {@code alto}: el de cada vista. */
    private void manoEnFila(int x, int y, int ancho, int alto) {
        int cw = (int) Math.ceil((alto - margenCarta()) * JuegoUi.PROPORCION) + margenCarta();
        int hueco = Math.max(0, Math.min(ui.px(6), (ancho - 4 * cw) / 3));
        cw = Math.min(cw, (ancho - 3 * hueco) / 4);
        cw = Math.max(cw, Math.min(ui.px(48), (ancho - 3 * hueco) / 4));     // nunca menos de 48 dp tocables
        int x0 = x + (ancho - 4 * cw - 3 * hueco) / 2;
        for (int i = 0; i < cartas.length; i++) {
            int cx = x0 + i * (cw + hueco);
            rCartas[i].set(cx, y, cx + cw, y + alto);
        }
    }

    /**
     * En vertical los dos paneles son mas estrechos que la pantalla y cada uno va hacia su lado: el del jugador a la
     * izquierda y el del oponente a la derecha. {@link #DESPLAZA_DP}: lo que cada panel deja libre al otro lado (lo
     * que se ve de desfase entre uno y otro), en dp, y como mucho esa parte del ancho; {@link #DESPLAZA_BORDE_DP}:
     * lo que queda como poco entre un panel y el borde de la pantalla.
     */
    static final int DESPLAZA_DP = 50, DESPLAZA_BORDE_DP = 18;
    static final float DESPLAZA_PARTE = 0.14f;
    /**
     * La columna que cada panel deja libre no se queda vacia: junto al del oponente va su mano boca abajo
     * ({@link JuegoLado}) y junto al del jugador, los accesos a las reglas y al sonido ({@link JuegoAcceso}), uno
     * encima del otro y separados {@link #ACCESO_HUECO_DP} dp. Entre la columna y el panel quedan
     * {@link #LADO_HUECO_DP} dp; con menos de {@link #LADO_MIN_DP} dp de columna no se ponen (y el panel del oponente
     * lleva su mano dentro).
     */
    static final int LADO_HUECO_DP = 8, LADO_MIN_DP = 26, ACCESO_HUECO_DP = 8;
    /** Alto del tanteo entre los dos paneles, en dp: la fila de puntos con el nombre del oponente encima de los suyos y el del jugador debajo; y con poco alto. */
    static final int TANTEO_DP = 60, TANTEO_BAJO_DP = 48;
    /**
     * En una pantalla ancha pero algo mas alta que ancha, cuanto mayores tienen que salir las cartas de la rejilla
     * con los paneles juntos para preferirlos a los apilados (que aprovechan mejor el alto).
     */
    static final float JUNTOS_GANAN = 1.25f;
    /**
     * Hasta que proporcion de alto entre ancho se hace esa comparacion: una pantalla casi cuadrada (un plegable
     * desplegado). Una tableta en vertical, bastante mas alta que ancha, tiene alto para dos paneles grandes uno
     * encima del otro y se queda con ellos.
     */
    static final float CASI_CUADRADA = 1.35f;

    /**
     * Vertical: el panel del rival, el tanteo, el panel del jugador, la mano y los botones, uno debajo de otro, con
     * el mismo aire entre todos. Si falta alto, primero se aprietan los respiros, luego encoge la mano y al final
     * los paneles; si ni asi caben dos paneles uno encima del otro, se ponen uno junto al otro.
     */
    private void medirVertical(int w, int h, int lado, int barraH, int abajo) {
        boolean bajo = h < ui.px(480);
        int ancho = Math.min(w - 2 * lado, ui.px(640));
        int x = (w - ancho) / 2;
        int botonH = ui.px(bajo ? 48 : h < ui.px(600) ? 56 : 64) + ui.sombraPx;
        // Lo que se ve de cada zona no es toda su vista: un panel deja abajo el sitio de su sombra y una carta de
        // mano, alrededor, el de su halo. Los respiros se cuentan entre lo que se ve, para que salgan parejos
        int sombra = ui.sombraPx, halo = margenCarta() / 2;
        int libre = h - barraH - botonH - abajo + 2 * sombra + 2 * halo;  // paneles, tanteo, mano y cinco respiros
        int celda = (ancho - 3 * ui.px(4)) / 4;
        int manoMax = altoCarta(Math.min(celda - margenCarta(), ui.px(92)));
        int manoMedia = Math.min(manoMax, altoCarta(ui.px(72))), manoMin = Math.min(manoMax, altoCarta(ui.px(64)));
        // Los paneles: mas estrechos que la pantalla, cada uno hacia su lado y sin pegarse al borde
        int borde = Math.max(x, ui.px(DESPLAZA_BORDE_DP));
        int zona = Math.min(w - 2 * borde, ancho);
        int corre = Math.min(ui.px(DESPLAZA_DP), Math.round(zona * DESPLAZA_PARTE));
        int pw = zona - corre, px0 = (w - zona) / 2;
        // Con sitio en la columna libre, la mano del oponente y los accesos del jugador van alli: los paneles no llevan su fila de marcas
        boolean lados = corre - ui.px(LADO_HUECO_DP) >= ui.px(LADO_MIN_DP);
        for (int j = 0; j < 2; j++) panel[j].sinFila(lados);
        int tope = panel[YO].altoMaximoApilado(pw), minimo = panel[YO].altoMinimo(pw);
        int comodo = Math.min(tope, ui.px(236));
        int mano = manoMax, tanteoH = ui.px(TANTEO_DP), g = ui.px(12);
        int panelH = (libre - mano - tanteoH - 5 * g) / 2;
        if (panelH < comodo) {
            g = ui.px(8);
            panelH = (libre - mano - tanteoH - 5 * g) / 2;
            if (panelH < comodo) {
                mano = Math.max(manoMedia, mano - 2 * (comodo - panelH));
                panelH = (libre - mano - tanteoH - 5 * g) / 2;
            }
            if (panelH < comodo) {
                tanteoH = ui.px(TANTEO_BAJO_DP);
                mano = Math.max(manoMin, mano - 2 * (comodo - panelH));
                panelH = (libre - mano - tanteoH - 5 * g) / 2;
            }
            panelH = Math.min(panelH, comodo);
        }
        panelH = Math.min(panelH, tope);
        if (panelH < minimo) {
            for (int j = 0; j < 2; j++) panel[j].sinFila(false);
            medirJuntos(w, h, lado, barraH, abajo, botonH);
            return;
        }
        int sobra = libre - 2 * panelH - mano - tanteoH;
        if (sobra > 5 * ui.px(20)) {
            // Una pantalla muy alta: antes que respiros grandes, el tanteo y los botones crecen un poco
            int mas = Math.min(ui.px(8), (sobra - 5 * ui.px(20)) / 2);
            tanteoH += mas;
            botonH += mas;
            sobra -= 2 * mas;
        }
        g = Math.max(ui.px(4), sobra / 5);               // lo que sobra, a partes iguales entre las zonas
        int y = barraH + g;
        // Cada panel, hacia su lado: el del oponente a la derecha y el del jugador a la izquierda (como dos tableros,
        // cada uno en su sitio de la mesa). El tanteo, la mano y los botones siguen centrados y a todo el ancho
        rPanel[EL].set(px0 + corre, y, px0 + corre + pw, y + panelH);
        y += panelH - sombra + g;
        rTanteo.set(x, y, x + ancho, y + tanteoH);
        y += tanteoH + g;
        rPanel[YO].set(px0, y, px0 + pw, y + panelH);
        if (lados) {
            // En la columna que cada panel deja libre: a la izquierda del del oponente, su mano; a la derecha del del
            // jugador, los dos accesos, uno encima del otro y centrados a la altura de su panel. Cada acceso mide
            // 48 dp para el dedo (su cristal, 40): centrado en la columna, sin pisar el panel ni salirse de la pantalla
            int hl = ui.px(LADO_HUECO_DP), m = ui.px(6);
            rMano.set(px0, rPanel[EL].top + m, px0 + corre - hl, rPanel[EL].bottom - sombra - m);
            int lado48 = ui.px(48), entre = ui.px(ACCESO_HUECO_DP);
            int cxA = px0 + pw + hl + (corre - hl) / 2;
            int xA = Math.max(rPanel[YO].right, Math.min(cxA - lado48 / 2, w - lado48));
            int yA = (rPanel[YO].top + rPanel[YO].bottom - sombra) / 2 - (2 * lado48 + entre) / 2;
            for (int j = 0; j < 2; j++) rAcceso[j].set(xA, yA + j * (lado48 + entre), xA + lado48, yA + j * (lado48 + entre) + lado48);
        }
        y += panelH - sombra + g - halo;
        manoEnFila(x, y, ancho, mano);
        int botonY = h - abajo - botonH;
        botonesEnFila(x, botonY, ancho, botonH, w);
        rCartel.set(x, barraH, x + ancho, h - abajo);        // pegado abajo, sobre la mano y los botones
        rSigno.set(x, barraH, x + ancho, h - abajo);
    }

    /** Pone los paneles como dos franjas a todo el ancho, o como en el resto de disposiciones. */
    private void enFranjas(boolean si) {
        deFrente = si;
        for (int j = 0; j < 2; j++) panel[j].franja(si);
    }

    /** True si la ultima medida puso la mesa de frente: dos franjas a todo el ancho, el oponente arriba y el jugador abajo. */
    boolean deFrente() { return deFrente; }

    /**
     * La mesa de frente, en un telefono en vertical: la mano del oponente, boca abajo; su franja; el tanteo, centrado,
     * con los dos accesos en las puntas de su fila; la franja del jugador; su mano y los botones. Todo a todo el ancho
     * y con el mismo aire entre lo que se ve. Si falta alto, primero se aprietan los respiros, la mano del oponente y
     * el tanteo, luego encoge la mano del jugador y al final las franjas. Si ni asi cabe, no toca nada y se queda la disposicion de {@link #medirVertical}.
     */
    private void medirDeFrente(int w, int h, int lado, int barraH, int abajo) {
        int ancho = Math.min(w - 2 * lado, ui.px(480)), x = (w - ancho) / 2, sombra = ui.sombraPx, halo = margenCarta() / 2;
        int botonH = ui.px(h < ui.px(600) ? 56 : 64);
        int libre = h - barraH - abajo - botonH - sombra;
        int celda = (ancho - 3 * ui.px(4)) / 4;
        int manoMax = altoCarta(Math.min(celda - margenCarta(), ui.px(92))) - 2 * halo, manoMin = Math.min(manoMax, altoCarta(ui.px(64)) - 2 * halo);
        int tope = panel[YO].altoFranja(ancho), comodo = tope - ui.px(22), minimo = Math.round(tope * FRENTE_MIN);
        int mano = manoMax, dorso = ui.px(56), tantoH = ui.px(TANTEO_DP), g = ui.px(12);
        int alto = (libre - mano - dorso - tantoH - 6 * g) / 2;
        if (alto < comodo) {
            g = ui.px(8);
            dorso = ui.px(44);
            tantoH = ui.px(TANTEO_BAJO_DP);
            alto = (libre - mano - dorso - tantoH - 6 * g) / 2;
            if (alto < comodo) {
                mano = Math.max(manoMin, mano - 2 * (comodo - alto));
                alto = (libre - mano - dorso - tantoH - 6 * g) / 2;
            }
            if (alto < minimo) return;
            alto = Math.min(alto, comodo);
        }
        alto = Math.min(alto, tope);
        // Con alto de sobra crece la mano del oponente, hasta que se ve como cartas de verdad; y lo demas, a partes iguales
        int sobra = libre - mano - dorso - tantoH - 2 * alto;
        if (sobra > 6 * ui.px(14)) dorso += Math.min(ui.px(20), sobra - 6 * ui.px(14));
        sobra = libre - mano - dorso - tantoH - 2 * alto;
        if (sobra > 6 * ui.px(20)) {
            int mas = Math.min(ui.px(8), (sobra - 6 * ui.px(20)) / 2);
            tantoH += mas;
            botonH += mas;
            sobra -= 2 * mas;
        }
        g = sobra / 6;

        int y = colocarDeFrente(w, x, ancho, barraH + g, dorso, alto, tantoH, g);
        manoEnFila(x, y - halo, ancho, mano + 2 * halo);
        botonesEnFila(x, h - abajo - botonH - sombra, ancho, botonH + sombra, w);
        rCartel.set(x, barraH, x + ancho, h - abajo);
        rSigno.set(x, barraH, x + ancho, h - abajo);
    }

    /**
     * Pone de arriba abajo, desde {@code y} y con el aire {@code g} entre ellos, lo que la mesa de frente lleva encima de
     * la mano del jugador: la del oponente, boca abajo; su franja; el tanteo con los accesos; y la franja del jugador.
     * Devuelve donde empieza la mano.
     */
    private int colocarDeFrente(int w, int x, int ancho, int y, int dorso, int alto, int tantoH, int g) {
        int sombra = ui.sombraPx;
        enFranjas(true);
        for (int j = 0; j < 2; j++) panel[j].sinFila(true);
        int dorsoW = Math.round(4 * dorso * JuegoUi.PROPORCION) + 3 * ui.px(JuegoLado.FILA_HUECO_DP) + 2;
        rMano.set((w - dorsoW) / 2, y, (w + dorsoW) / 2, y + dorso);
        y += dorso + g;
        rPanel[EL].set(x, y, x + ancho, y + alto + sombra);
        y += alto + g;
        rTanteo.set(x + ui.px(52), y, x + ancho - ui.px(52), y + tantoH);
        // Los accesos, en las puntas de la fila del tanteo, con su cristal a ras de las franjas
        int lado48 = ui.px(48), fuera = (lado48 - ui.px(JuegoAcceso.CRISTAL_DP)) / 2, yA = y + (tantoH - lado48) / 2;
        rAcceso[JuegoAcceso.REGLAS].set(x - fuera, yA, x - fuera + lado48, yA + lado48);
        rAcceso[JuegoAcceso.SONIDO].set(x + ancho + fuera - lado48, yA, x + ancho + fuera, yA + lado48);
        y += tantoH + g;
        rPanel[YO].set(x, y, x + ancho, y + alto + sombra);
        return y + alto + g;
    }

    /** De frente en una pantalla grande: lo mas ancha que se pone la mesa (en una tableta apaisada queda centrada), en dp. */
    static final int FRENTE_ANCHO_DP = 860;

    /**
     * La mesa de frente en una pantalla grande (un plegable desplegado, una tableta): lo mismo que en el telefono, a todo
     * el ancho, con los botones uno sobre otro a la derecha de la mano y con el tanteo en una sola linea. Con la pantalla
     * mas alta que ancha, el centro (el pliegue de un plegable) cae entre la tercera y la cuarta carta de la mano. El alto
     * que dejan la mano y el tanteo se reparte entre las franjas, la mano del oponente y los respiros.
     */
    private void medirDeFrenteAncha(int w, int h, int lado, int barraH, int abajo) {
        int ancho = Math.min(w - 2 * lado, ui.px(FRENTE_ANCHO_DP)), x = (w - ancho) / 2, sombra = ui.sombraPx, halo = margenCarta() / 2;
        int hueco = ui.px(10), paso = (ancho / 2 + hueco / 2) / 3, cw = Math.min(paso - hueco, ui.px(124));
        int mano = Math.round(cw / JuegoUi.PROPORCION);
        if (mano > h * 0.21f) {
            mano = Math.round(h * 0.21f);
            cw = Math.round(mano * JuegoUi.PROPORCION);
        }
        paso = Math.min(paso, cw + ui.px(14));
        int fondo = h - Math.max(abajo, lado), yMano = fondo - mano;
        for (int i = 0; i < cartas.length; i++) rCartas[i].set(x + i * paso - halo, yMano - halo, x + i * paso + cw + halo, fondo + halo);
        // Los botones, juntos, tan altos como las cartas: el principal, mayor
        int xB = x + 3 * paso + cw + ui.px(18), sep = ui.px(12), plantarH = Math.max(ui.px(48), Math.round((mano - sep) * 0.42f));
        rTerminar.set(xB, yMano, x + ancho, fondo - plantarH - sep + sombra);
        rPlantar.set(xB, fondo - plantarH, x + ancho, fondo + sombra);

        int tantoH = ui.px(48), g = ui.px(h < ui.px(720) ? 8 : 12);
        int libre = yMano - barraH - tantoH;                              // la mano del oponente, las dos franjas y cinco respiros
        int dorso = Math.max(ui.px(44), Math.min(ui.px(130), Math.round((libre - 5 * g) * 0.18f)));
        int alto = (libre - 5 * g - dorso) / 2;
        // Con alto para ella, la cabecera de cada franja va encima de sus cartas, que asi son mayores; si no, a un lado
        alto = Math.min(alto, panel[YO].cabeceraEncima(ancho, alto) ? panel[YO].altoFranja(ancho) : panel[YO].altoFranjaALado(ancho));
        g = (libre - dorso - 2 * alto) / 5;
        colocarDeFrente(w, x, ancho, barraH + g, dorso, alto, tantoH, g);
        rCartel.set(x, barraH, x + ancho, fondo + sombra);
        rSigno.set(x, barraH, x + ancho, fondo + sombra);
    }

    /** De frente: lo menos que puede medir una franja, como parte del alto al que ensena todo a su tamano mayor. */
    private static final float FRENTE_MIN = 0.62f;

    /** True si la hoja de signo y el cartel no pueden subir sobre el panel del jugador, que lleva encima de ellos sus cartas y su estado. */
    private boolean bajoPanel;

    /** El alto que hay para la hoja de signo y el cartel, en px: desde 6 dp por debajo del panel del jugador. */
    private int bajoFranja() { return rSigno.bottom - rPanel[YO].bottom + ui.sombraPx - ui.px(6); }

    /**
     * De frente, el ancho de las dos cartas de la hoja de signo, en px: 72 dp o lo que quepa para que la hoja no suba
     * sobre la franja del jugador (lo que se decide depende de sus cartas). {@code prieta}: con los respiros de la hoja
     * recortados. Lo demas que se cuenta: la fila de la pregunta (48 dp) y los respiros de cada opcion (24).
     */
    private int cartaDeHoja(boolean prieta) {
        int hueco = bajoFranja() - ui.sombraPx - signoMasTexto.getLineHeight() - ui.px(48 + 24 + (prieta ? 2 + 8 : 6 + 12));
        return Math.max(ui.px(40), Math.min(ui.px(72), Math.round(hueco * JuegoUi.PROPORCION) - 1));
    }

    private boolean hojaPrieta;

    /** Con poco alto bajo la franja, los respiros de arriba y de abajo de la hoja de signo se recortan antes de que encojan mas sus cartas. */
    private void hojaPrieta(boolean si) {
        if (hojaPrieta == si) return;
        hojaPrieta = si;
        if (!aLoAncho) ui.dentro(signo, 18, si ? 2 : 6, 8, si ? 8 : 12);
    }

    /**
     * Sin alto para dos paneles uno encima del otro (la tapa de un plegable de concha): van uno junto al otro, el
     * del jugador a la izquierda y el del oponente a la derecha, con la mano y los botones debajo. El tanteo no se pone: las rondas siguen en las
     * marcas de cada panel.
     */
    private void medirJuntos(int w, int h, int lado, int barraH, int abajo, int botonH) {
        pareados = true;
        int ancho = Math.min(w - 2 * lado, ui.px(640));
        int x = (w - ancho) / 2;
        int g = ui.px(h < ui.px(480) ? 6 : 8);
        int libre = h - barraH - botonH - abajo - 3 * g;                  // los paneles y la mano
        int celda = (ancho - 3 * ui.px(4)) / 4;
        int manoMax = altoCarta(Math.min(celda - margenCarta(), ui.px(92)));
        int mano = Math.max(Math.min(ui.px(54), libre / 3), Math.min(manoMax, Math.round(libre * 0.24f)));
        int pw = (ancho - g) / 2;
        int panelH = Math.min(libre - mano, panel[YO].altoMaximo(pw));
        int sobra = libre - mano - panelH;
        int y = barraH + g + sobra / 3;
        rPanel[YO].set(x, y, x + pw, y + panelH);
        rPanel[EL].set(x + ancho - pw, y, x + ancho, y + panelH);
        y += panelH + g + sobra / 3;
        manoEnFila(x, y, ancho, mano);
        // Los accesos, a los lados de la mano si queda sitio (en un panel tan pequeno no caben): el de las reglas a la
        // izquierda y el del sonido a la derecha, a media altura de las cartas y con su cristal a ras de los paneles
        int lado48 = ui.px(48), fuera = (lado48 - ui.px(JuegoAcceso.CRISTAL_DP)) / 2, yA = y + (mano - lado48) / 2;
        if (rCartas[0].left - x >= lado48 && mano >= lado48 - 2 * fuera) {
            rAcceso[JuegoAcceso.REGLAS].set(x - fuera, yA, x - fuera + lado48, yA + lado48);
            rAcceso[JuegoAcceso.SONIDO].set(x + ancho + fuera - lado48, yA, x + ancho + fuera, yA + lado48);
        }
        botonesEnFila(x, h - abajo - botonH, ancho, botonH, w);
        rCartel.set(x, barraH, x + ancho, h - abajo);        // pegado abajo; con muy poco alto, tapa parte de los paneles
        rSigno.set(x, barraH, x + ancho, h - abajo);
    }

    /**
     * Apaisado: los dos paneles uno junto al otro a la izquierda y, a la derecha, una columna con la mano (en dos
     * filas de dos si asi las cartas salen grandes) y los botones.
     */
    private void medirApaisada(int w, int h, int lado, int barraH, int abajo) {
        lateral = true;
        pareados = true;
        int g = ui.px(10);
        int util = h - barraH - abajo;
        int colW = Math.max(ui.px(272), Math.min(ui.px(340), Math.round(w * 0.33f)));
        int izqW = w - 2 * lado - colW - ui.px(12);
        int pw = (izqW - g) / 2;
        int panelH = Math.min(util, panel[YO].altoMaximo(pw));
        int y0 = barraH + (util - panelH) / 2;
        rPanel[YO].set(lado, y0, lado + pw, y0 + panelH);
        rPanel[EL].set(lado + izqW - pw, y0, lado + izqW, y0 + panelH);

        int cx = w - lado - colW;
        int botonH = ui.px(util < ui.px(320) ? 56 : 64) + ui.sombraPx;
        int entre = ui.px(12), fila = ui.px(6);
        int celda2 = (colW - fila) / 2;
        int alto2 = Math.min((util - botonH - entre - fila) / 2, altoCarta(Math.min(celda2 - margenCarta(), ui.px(96))));
        if ((alto2 - margenCarta()) * JuegoUi.PROPORCION >= ui.px(64)) {
            int cw = Math.min(celda2, (int) Math.ceil((alto2 - margenCarta()) * JuegoUi.PROPORCION) + margenCarta());
            int bloque = 2 * alto2 + fila + entre + botonH;
            int y = barraH + (util - bloque) / 2;
            int x0 = cx + (colW - 2 * cw - fila) / 2;
            for (int i = 0; i < cartas.length; i++) {
                int x = x0 + (i % 2) * (cw + fila), yy = y + (i / 2) * (alto2 + fila);
                rCartas[i].set(x, yy, x + cw, yy + alto2);
            }
            botonesEnFila(cx, y + 2 * alto2 + fila + entre, colW, botonH, 0);
        } else {
            int celda = (colW - 3 * ui.px(4)) / 4;
            int alto = Math.max(ui.px(48), Math.min(altoCarta(Math.min(celda - margenCarta(), ui.px(92))), util - botonH - entre));
            int bloque = alto + entre + botonH;
            int y = barraH + (util - bloque) / 2;
            manoEnFila(cx, y, colW, alto);
            botonesEnFila(cx, y + alto + entre, colW, botonH, 0);
        }
        rCartel.set(cx, barraH + ui.px(4), cx + colW, h - abajo);
        rSigno.set(cx, barraH, cx + colW, h - abajo);
    }

    /** Pone los paneles como las dos paginas de una pantalla grande, o como en el resto de disposiciones. */
    private void enLibro(boolean si) {
        libro = si;
        for (int j = 0; j < 2; j++) panel[j].libro(si);
    }

    /** True si la ultima medida puso los dos paneles como las paginas de un libro abierto (una pantalla grande). */
    boolean libro() { return libro; }

    /**
     * En una pantalla grande, la hoja de signo y el cartel ocupan justo el sitio de la mano y los botones, a lo ancho
     * y en dos mitades: a la izquierda lo que se lee (la pregunta y "Cancelar"; el resultado) y a la derecha lo que se
     * toca (las dos cartas; "Siguiente ronda"). Ni tapan las cartas de la mesa ni ponen letras sobre el pliegue. En
     * el resto de pantallas, una cosa debajo de otra.
     */
    private void hojasALoAncho(boolean si) {
        if (aLoAncho == si) return;
        aLoAncho = si;
        int medio = ui.px(12);
        signo.setOrientation(si ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        signo.setGravity(si ? Gravity.CENTER_VERTICAL : Gravity.TOP);
        signoCabeza.setOrientation(si ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        signoCabeza.setGravity(si ? Gravity.LEFT : Gravity.CENTER_VERTICAL);
        signoTitulo.setTextSize(si ? 20 : 16);
        ui.dentro(signo, 18, si ? 6 + marcoHoja() : 6, 8, si ? 6 + marcoHoja() : 12);
        signoCancelar.setPadding(si ? 0 : signoCancelar.getPaddingRight(), signoCancelar.getPaddingTop(), signoCancelar.getPaddingRight(), signoCancelar.getPaddingBottom());
        signoTitulo.setLayoutParams(si ? ui.bloque(0) : new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        signoCabeza.setLayoutParams(si ? mitad(ui.px(6), medio) : ui.bloque(0));
        LinearLayout.LayoutParams dp = si ? mitad(medio, ui.px(4)) : ui.bloque(4);
        if (!si) dp.rightMargin = ui.px(10);
        signoDos.setLayoutParams(dp);
        cartel.setOrientation(si ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        // El sitio de los accesos (en el libro), dentro de su mitad: las dos miden lo mismo y entre ellas queda el centro de la pantalla
        cartelTextos.setLayoutParams(si ? mitad(0, medio) : ui.bloque(0));
        cartelTextos.setPadding(si && libro ? ui.px(44) : 0, 0, 0, 0);
        cartelBoton.setMinimumHeight(ui.px(si ? 76 : 60) + ui.sombraPx);
        cartelBoton.setLayoutParams(si ? mitad(medio, 0) : ui.bloque(12));
    }

    /** Lo que el marco de la hoja de signo del retro, que va por dentro de su borde, pide de mas arriba y abajo cuando va a lo ancho, en dp. */
    private int marcoHoja() { return k.retro != null ? 4 : 0; }

    // Lo que encogen las letras y los respiros del cartel (1 = nada) y para que contenido y sitio se midio
    private float letraCartel = 1f;
    private String cartelMedido = "";

    // Para que contenido y sitio se midio el titulo de la hoja de signo de frente ("": va a su tamano)
    private String tituloMedido = "";
    /** Tamano de letra de "Cancelar" en la hoja de signo, en sp (el de todos los enlaces de {@link JuegoUi}). */
    private static final float CANCELAR_SP = 15f;

    /**
     * De frente, la hoja de signo tampoco sube sobre las cartas del jugador: con la letra del sistema grande la pregunta
     * pide dos lineas altas, y entonces encoge lo justo, con el mismo limite que las letras del cartel. La hoja ya esta medida.
     */
    private void tituloEnSuSitio(int sitio) {
        String que = bajoPanel ? sitio + "|" + rSigno.width() + "|" + signoTitulo.getText() + "|" + signoMasTexto.getTextSize() : "";
        if (que.equals(tituloMedido)) return;
        tituloMedido = que;
        signoTitulo.setTextSize(aLoAncho ? 20 : 16);
        signoCancelar.setTextSize(CANCELAR_SP);
        int w = MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.width()), MeasureSpec.EXACTLY), h = MeasureSpec.makeMeasureSpec(Math.max(0, rSigno.height()), MeasureSpec.AT_MOST);
        signo.measure(w, h);
        if (!bajoPanel) return;
        for (float f = 0.97f, minimo = letraMinima(); signo.getMeasuredHeight() > sitio && f >= minimo; f -= 0.03f) {
            signoTitulo.setTextSize((aLoAncho ? 20 : 16) * f);
            signoCancelar.setTextSize(CANCELAR_SP * f);
            signo.measure(w, h);
        }
    }

    /** Lo que mas encoge una letra que no cabe: hasta quedar un 10 % por debajo de lo que mide con la letra del sistema a su tamano. */
    private float letraMinima() {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return Math.min(1f, Math.max(0.6f, dm.density / dm.scaledDensity)) * 0.9f;
    }

    /**
     * En el libro el cartel ocupa la franja de la mano y no sube sobre las paginas; de frente, tampoco sube sobre las
     * cartas del jugador. Donde el resultado no cabe en ella
     * (una pantalla cuadrada pequena con la letra del sistema grande) sus letras y sus respiros encogen lo justo:
     * como mucho, hasta quedar un 10 % por debajo de lo que miden con la letra del sistema a su tamano.
     */
    private void cartelEnSuSitio(int franja) {
        boolean justo = libro || bajoPanel;
        String que = justo ? franja + "|" + rCartel.width() + "|" + cartelTitulo.getText() + "|" + cartelDetalle.getText() + "|"
                + cartelCreditos.getText() + "|" + cartelCreditos.getVisibility() : "";
        if (que.equals(cartelMedido)) return;
        cartelMedido = que;
        letraCartel(1f);
        if (!justo) return;
        float minimo = letraMinima();
        int w = MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.width()), MeasureSpec.EXACTLY), h = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        for (float f = 1f; ; f -= 0.03f) {
            letraCartel(Math.max(f, minimo));
            cartel.measure(w, h);
            if (cartel.getMeasuredHeight() <= franja || f <= minimo) return;
        }
    }

    private void letraCartel(float f) {
        if (letraCartel == f) return;
        letraCartel = f;
        cartelTitulo.setTextSize(22 * f);
        cartelDetalle.setTextSize(15 * f);
        cartelCreditos.setTextSize(19 * f);
        // Los respiros encogen mas deprisa que la letra: es lo que menos falta hace (y de frente, en un telefono bajo, aun mas)
        float r = Math.max(0.3f, 1f - (bajoPanel ? 7f : 3f) * (1f - f));
        cartelDetalle.setLayoutParams(ui.bloque(Math.round(4 * r)));
        cartelCreditos.setLayoutParams(ui.bloque(Math.round(8 * r)));
        ui.dentro(cartel, 18, Math.round(16 * r), 18, Math.round(14 * r));
    }

    private static LinearLayout.LayoutParams mitad(int izquierda, int derecha) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        lp.leftMargin = izquierda;
        lp.rightMargin = derecha;
        return lp;
    }

    /**
     * Una pantalla grande con alto (un plegable desplegado): un libro abierto. Una pagina para cada jugador, con el
     * hueco entre las dos en el centro de la pantalla (donde un plegable tiene el pliegue), y debajo, a la misma
     * altura, la mano, los dos accesos en columna y los botones uno sobre otro. Con la pantalla mas alta que ancha,
     * el pliegue cae tambien entre la tercera y la cuarta carta de la mano. Los altos se cuentan entre lo que se ve
     * (sin sombras ni halos), para que los respiros salgan parejos.
     */
    private void medirDesplegada(int w, int h, int lado, int barraH, int abajo) {
        pareados = true;
        enLibro(true);
        int ancho = w - 2 * lado, sombra = ui.sombraPx, halo = margenCarta() / 2, lado48 = ui.px(48);
        int zona = Math.min(ancho, ui.px(920)), zx = (w - zona) / 2;       // la mano y los botones no se separan mas que esto
        int dentroA = ui.px(10), entreA = ui.px(58);                      // de la mano a los accesos y de los accesos a los botones
        int hueco = ui.px(2);
        // El ancho de una carta (la vista, con su halo): el que da el alto y el que deja sitio a los botones
        int cw = Math.round(Math.max(ui.px(72), Math.min(ui.px(124), h * 0.15f))) + 2 * halo;
        if (w < h) cw = Math.min(cw, (w / 2 + hueco / 2 - (zx - halo)) / 3 - hueco);
        cw = Math.min(cw, (zona + 2 * halo - dentroA - entreA - ui.px(156) - 3 * hueco) / 4);
        int mano = altoCarta(cw - 2 * halo), alto = mano - 2 * halo;      // la carta que se ve
        int fondo = h - Math.max(abajo, lado), y = fondo - alto;
        int x = zx - halo;
        for (int i = 0; i < cartas.length; i++) rCartas[i].set(x + i * (cw + hueco), y - halo, x + i * (cw + hueco) + cw, y - halo + mano);
        // Los accesos: entre la mano y los botones, uno encima del otro
        int xA = rCartas[3].right - halo + dentroA, entre = Math.min(ui.px(10), Math.max(0, alto - 2 * lado48));
        int yA = y + (alto - 2 * lado48 - entre) / 2;
        for (int j = 0; j < 2; j++) rAcceso[j].set(xA, yA + j * (lado48 + entre), xA + lado48, yA + j * (lado48 + entre) + lado48);
        // Los botones, juntos, tan altos como las cartas: el principal, mayor
        int xB = xA + entreA, sep = ui.px(10), plantarH = Math.max(lado48, Math.round((alto - sep) * 0.42f));
        rTerminar.set(xB, y, zx + zona, fondo - plantarH - sep + sombra);
        rPlantar.set(xB, fondo - plantarH, zx + zona, fondo + sombra);
        // Las dos paginas, con todo el alto que queda
        int g = ui.px(14), pw = (ancho - g) / 2;
        int arriba = barraH + ui.px(5), sitio = y - ui.px(14) - arriba + sombra;
        int panelH = Math.min(sitio, panel[YO].altoMaximo(pw));
        int yP = arriba + (sitio - panelH) / 2;
        rPanel[YO].set(lado, yP, lado + pw, yP + panelH);
        rPanel[EL].set(w - lado - pw, yP, w - lado, yP + panelH);
        rCartel.set(zx, barraH, zx + zona, fondo + sombra);
        rSigno.set(zx, barraH, zx + zona, fondo + sombra);
    }

    /**
     * Con los paneles uno junto al otro y ancho de sobra, el tanteo va en el hueco de la barra, entre la apuesta y
     * "Abandonar", centrado en la pantalla si cabe.
     */
    private void tanteoEnLaBarra(int w, int barraH) {
        LinearLayout.LayoutParams rp = (LinearLayout.LayoutParams) datoRonda.getLayoutParams(), ap = (LinearLayout.LayoutParams) datoApuesta.getLayoutParams();
        int izq = barra.getPaddingLeft() + ui.px(48) + rp.leftMargin + datoRonda.getMeasuredWidth() + ap.leftMargin + datoApuesta.getMeasuredWidth() + ui.px(16);
        int der = w - barra.getPaddingRight() - abandonar.getMeasuredWidth() - ui.px(8);
        int alto = ui.px(32);
        tanteo.measure(MeasureSpec.makeMeasureSpec(Math.max(0, der - izq), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(alto, MeasureSpec.EXACTLY));
        int tw = tanteo.getMeasuredWidth();
        // No hay sitio, o el nombre largo encogeria hasta no leerse: las rondas siguen en las marcas de cada panel
        if (der - izq < ui.px(150) || tw <= 0 || tanteo.encogeEn(tw) < JuegoTanteo.NOMBRE_MIN) return;
        int x = Math.max(izq, Math.min(der - tw, (w - tw) / 2));
        int y = (barraH - alto) / 2;
        rTanteo.set(x, y, x + tw, y + alto);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        poner(barra, rBarra);
        rotulosDeLaBarra();
        for (int j = 0; j < 2; j++) poner(panel[j], rPanel[j]);
        for (int i = 0; i < cartas.length; i++) poner(cartas[i], rCartas[i]);
        poner(plantar, rPlantar);
        poner(terminar, rTerminar);
        poner(tanteo, rTanteo);
        poner(manoRival, rMano);
        int verMano = rMano.isEmpty() ? INVISIBLE : VISIBLE;
        if (manoRival.getVisibility() != verMano) manoRival.setVisibility(verMano);
        // Si la hoja de signo o el cartel llegan a tapar alguno, los dos se quitan mientras tanto: nunca asoman a medias
        boolean tapados = false;
        for (int j = 0; j < 2; j++) tapados |= (signo.getVisibility() == VISIBLE && Rect.intersects(rAcceso[j], rSigno))
                || (!libro && cartel.getVisibility() == VISIBLE && Rect.intersects(rAcceso[j], rCartel));
        for (int j = 0; j < 2; j++) {
            poner(acceso[j], rAcceso[j]);
            // Sin sitio no estan: ni se ven ni los ofrece un lector de pantalla. Y acabada la partida, el de las reglas
            // tampoco: ya no hay mesa a la que volver y se perderia el cartel con los creditos
            int ver = rAcceso[j].isEmpty() || tapados || (j == JuegoAcceso.REGLAS && p.terminada()) ? GONE : VISIBLE;
            if (acceso[j].getVisibility() != ver) acceso[j].setVisibility(ver);
        }
        int verTanteo = rTanteo.isEmpty() ? INVISIBLE : VISIBLE;
        if (tanteo.getVisibility() != verTanteo) tanteo.setVisibility(verTanteo);
        // Las rondas se dicen una sola vez: con el tanteo a la vista, los paneles no llevan sus marcas
        for (int j = 0; j < 2; j++) panel[j].conRondas(verTanteo != VISIBLE);
        poner(signo, rSigno);
        poner(cartel, rCartel);
        if (k.retro != null) marcarFranja();
        ponerRacha();
    }

    /** Lo que queda como poco entre el burlete del retro y los rotulos de la barra, en dp. */
    static final float AIRE_BURLETE_DP = 4.3f;

    /**
     * Los rotulos de la ronda y de la apuesta, a la misma altura aunque sus numeros no midan lo mismo; y con el retro, cuya
     * mesa lleva un burlete por encima de la barra, apartados de el. Se mueven solo ellos: los numeros se quedan donde estan.
     */
    private void rotulosDeLaBarra() {
        LinearLayout[] datos = {datoRonda, datoApuesta};
        int linea = 0;
        for (LinearLayout dato : datos) {
            if (dato.getVisibility() == GONE) continue;
            TextView rotulo = (TextView) dato.getChildAt(0);
            linea = Math.max(linea, dato.getTop() + rotulo.getTop() + rotulo.getBaseline());
            if (k.retro != null && !k.contraste) {
                linea = Math.max(linea, (int) Math.ceil((JuegoRetro.ORILLA_DP + AIRE_BURLETE_DP) * ui.dp + ALTO_MAYUSCULA * rotulo.getTextSize()));
            }
        }
        for (LinearLayout dato : datos) {
            View rotulo = dato.getChildAt(0);
            if (dato.getVisibility() != GONE) rotulo.setTranslationY(linea - dato.getTop() - rotulo.getTop() - rotulo.getBaseline());
        }
    }

    /** Alto de una mayuscula de la letra del sistema, en partes de su tamano. */
    private static final float ALTO_MAYUSCULA = 0.711f;

    // Con el acabado retro, donde se corta la franja pintada de la mesa (o, con las zonas una junto a otra, por donde baja)
    private final android.graphics.RectF franja = new android.graphics.RectF();

    private void marcarFranja() {
        franja.setEmpty();
        if (pareados) {
            int izq = Math.min(rPanel[YO].right, rPanel[EL].right), der = Math.max(rPanel[YO].left, rPanel[EL].left);
            if (der > izq) franja.set(izq, rPanel[YO].top + ui.px(JuegoRetro.FRANJA_ENTRA_DP), der, rPanel[YO].bottom - ui.sombraPx - ui.px(JuegoRetro.FRANJA_ENTRA_DP));
        } else if (!rTanteo.isEmpty()) {
            franja.set(tanteo.rectNombre(YO));
            franja.union(tanteo.rectNombre(EL));
            franja.union(tanteo.rectPunto(YO, 0));
            franja.union(tanteo.rectPunto(EL, 0));
            float cy = tanteo.rectPunto(YO, 0).centerY();
            franja.top = cy - 1;
            franja.bottom = cy + 1;
            franja.offset(rTanteo.left, rTanteo.top);
        }
    }

    private static void poner(View v, Rect r) {
        v.layout(r.left, r.top, r.right, r.bottom);
    }
}
