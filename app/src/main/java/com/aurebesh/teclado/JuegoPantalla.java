package com.aurebesh.teclado;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * La segunda pagina de la app: el juego de cartas. Es el contenedor de sus cinco pantallas, de las que solo hay una
 * puesta cada vez:
 * <ul>
 * <li>el <b>vestibulo</b> (lo primero que se ve): nombre, creditos, partidas ganadas y perdidas, la apuesta con el
 * rival que le toca, "Jugar" (o "Continuar partida" si hay una a medias), las entradas al mazo, la tienda y las
 * reglas, y el interruptor del sonido del juego ({@link JuegoSonido}). Sin creditos para la apuesta minima se reponen
 * solos ({@link JuegoBanco#rescate}) y lo dice;</li>
 * <li>la <b>mesa</b> ({@link JuegoMesa});</li>
 * <li>la <b>tienda</b> ({@link JuegoTienda}) y el <b>mazo</b> ({@link JuegoMazo});</li>
 * <li><b>como se juega</b>: las reglas en una pantalla.</li>
 * </ul>
 * Todo se viste con la {@link AppPalette} del tema del teclado, a traves de {@link JuegoUi} y de su cristal
 * ({@link JuegoCristal}): el fondo de la pagina es el del tema con unas manchas de color muy suaves, y encima van
 * paneles, fichas y botones de cristal esmerilado. Los numeros sueltos (saldo, apuestas, partidas ganadas) van en
 * cifras Aurebesh. Cada pantalla se construye al entrar, asi que siempre ensena el saldo y la coleccion del momento. Atras cierra primero lo que la
 * pantalla tenga abierto y despues vuelve al vestibulo; desde el vestibulo, el paginador vuelve a la app.
 *
 * <p>El nombre visible del juego es un solo texto, {@code juego_nombre}; ninguna clase lo lleva escrito.
 */
final class JuegoPantalla extends FrameLayout {

    static final int VESTIBULO = 0, MESA = 1, TIENDA = 2, MAZO = 3, REGLAS = 4;
    /** Claves del estado guardado: la pantalla puesta y, en el editor del mazo, las cartas elegidas hasta ahora. */
    static final String ESTADO_PANTALLA = "juego_pantalla", ESTADO_MAZO = "juego_mazo_edicion";
    /** ... y si las reglas se abrieron desde la mesa (Atras vuelve a ella). */
    static final String ESTADO_REGLAS_MESA = "juego_reglas_mesa";
    /** ... lo que ofrece la hoja de compra abierta ({@link JuegoTienda#hoja}) y si el vestibulo dice que los creditos se repusieron. */
    static final String ESTADO_HOJA = "juego_hoja", ESTADO_RESCATE = "juego_rescate";
    /** ... por donde iba la lista de la pantalla: que panel quedaba arriba y que parte de el habia pasado ya. */
    static final String ESTADO_SITIO = "juego_sitio";
    /** ... lo que decia la cabecera de la tienda (la carta comprada, lo que falta...) */
    static final String ESTADO_AVISO = "juego_aviso";
    /** ... y la partida acabada cuyo cartel sigue a la vista, con su apuesta y lo que cambio el saldo: ya no esta en el banco. */
    static final String ESTADO_FIN = "juego_fin", ESTADO_FIN_APUESTA = "juego_fin_apuesta", ESTADO_FIN_CAMBIO = "juego_fin_cambio";
    /** Prefs.ui: la ultima apuesta elegida. */
    static final String UI_APUESTA = "juego_apuesta";
    /** Azar de las partidas nuevas. Las pruebas ponen aqui uno con semilla; null = azar de verdad. */
    static Random azarFijo;

    final Activity actividad;
    /** Con lo que pinta todo el juego: la paleta de la app o, con el modo chill encendido, la suya (se cambia al encenderlo o apagarlo). */
    JuegoUi ui;
    private final AppPalette palApp;
    private boolean chill;
    /** Lo que avisa al paginador de que el juego ha cambiado de paleta (su marcador y las barras del sistema van con ella). */
    Runnable alCambiarAspecto;
    /** Lo que avisa al paginador de que la mesa del modo chill se apaga o vuelve: su marcador se apaga con ella. */
    Runnable alDormirse;
    private final Context c;
    private int pantalla = -1;
    private boolean visible;
    private int apuesta;
    private String mazoPendiente;            // edicion del mazo a recuperar tras un giro
    private String hojaPendiente;            // ... y la hoja de compra que estaba abierta
    private String avisoPendiente;           // ... y lo que decia la cabecera de la tienda
    private JuegoMesa finPendiente;          // ... y la mesa de la partida acabada, con su cartel
    private ScrollView laLista;              // la lista de la pantalla puesta (null en la mesa)
    private float[] sitio;                   // por donde iba la lista, hasta que la nueva se mide y se pone ahi
    private int sitioPropio;                 // donde se puso ella sola al abrirse: eso no es de quien juega y no se guarda
    private int anchoHecho;                  // el ancho de la ventana, en dp, con el que se hizo la pantalla puesta
    private boolean rehecha;                 // la actividad se ha rehecho y la pantalla aun no se ha dispuesto

    JuegoMesa mesa;
    JuegoTienda tienda;
    JuegoMazo mazo;

    // Vestibulo (para refrescarlo y para las pruebas)
    JuegoCifra saldo;
    JuegoCifra cifraGanadas, cifraPerdidas;
    TextView lineaRival, lineaPremio;
    final List<JuegoCifra> fichas = new ArrayList<>();
    Button jugar, continuar;
    TextView abandonar;
    /** El aviso de que los creditos se acaban de reponer solos (null si en este vestibulo no ha pasado). */
    TextView rescatado;
    /** Los creditos se repusieron y aun no se ha salido del vestibulo que lo dice: si se vuelve a pintar, lo sigue diciendo. */
    private boolean rescateSinDecir;
    View filaMazo, filaTienda, filaReglas;
    /** El interruptor del sonido: la fila entera es lo que se toca (y lo que lee un lector de pantalla). */
    View filaSonido;
    Switch sonido;
    /** El interruptor del modo chill, igual: la fila es lo que se toca. */
    View filaChill;
    Switch interruptorChill;

    JuegoPantalla(Activity a, AppPalette pal, Bundle estado) {
        super(a);
        actividad = a;
        c = a;
        palApp = pal;
        chill = JuegoBanco.chill(a);
        ui = new JuegoUi(a, chill ? new AppPalette(Themes.CHILL) : pal);
        setBackground(ui.k.fondoPagina());
        JuegoUi.pararToques(this);                       // los toques no atraviesan hasta la pagina de debajo
        if (Build.VERSION.SDK_INT >= 28) setAccessibilityPaneTitle(a.getString(R.string.juego_nombre));
        setOnApplyWindowInsetsListener(new OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                // Solo si la ventana se dibujara de borde a borde: nada del juego queda bajo las barras del sistema
                int l, t, r, b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    l = i.left; t = i.top; r = i.right; b = i.bottom;
                } else {
                    l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
                    r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
                }
                if (l != v.getPaddingLeft() || t != v.getPaddingTop() || r != v.getPaddingRight() || b != v.getPaddingBottom()) v.setPadding(l, t, r, b);
                return insets;
            }
        });
        int cual = VESTIBULO;
        if (estado != null) {
            cual = estado.getInt(ESTADO_PANTALLA, VESTIBULO);
            mazoPendiente = estado.getString(ESTADO_MAZO);
            hojaPendiente = estado.getString(ESTADO_HOJA);
            avisoPendiente = estado.getString(ESTADO_AVISO);
            sitio = estado.getFloatArray(ESTADO_SITIO);
            rescateSinDecir = estado.getBoolean(ESTADO_RESCATE);
            finPendiente = finGuardado(estado);
            rehecha = true;
        }
        // En modo chill, girar o plegar recien acabada la partida no corta la cadena: empieza la siguiente
        if (cual == MESA && chill && !JuegoBanco.enJuego(c)) empezarLibre();
        else mostrar(cual);
        // Las reglas abiertas desde la mesa lo siguen siendo tras girar o plegar: Atras vuelve a la partida
        if (estado != null && pantalla == REGLAS) reglasDesdeMesa = estado.getBoolean(ESTADO_REGLAS_MESA);
    }

    // ------------------------------------------------------------------ modo chill

    /** True con el modo chill encendido: el juego entero se pinta con su paleta, oscura y calida. */
    boolean chill() { return chill; }

    /** Cuanto de apagada esta la mesa del modo chill, de 0 a 1 (0 si no hay mesa puesta). */
    float sueno() { return mesa == null ? 0f : mesa.sueno(); }

    /** El marcador de pagina se activa con la mesa medio a oscuras: true si eso solo la ha despertado. */
    boolean soloDespierta() { return mesa != null && mesa.soloDespierta(); }

    /** La mesa avisa de que se apaga un poco mas, o de que vuelve. */
    void suenoCambia() {
        if (alDormirse != null) alDormirse.run();
    }

    /**
     * Enciende o apaga el modo chill: lo guarda, cambia la paleta de todo el juego (y avisa al paginador, por su
     * marcador y las barras del sistema), deja el sonido como lo tenga ese modo y vuelve a pintar la pantalla puesta.
     */
    void ponerChill(boolean si) {
        if (chill == si) return;
        JuegoBanco.ponerChill(c, si);
        chill = si;
        ui = new JuegoUi(actividad, chill ? new AppPalette(Themes.CHILL) : palApp);
        setBackground(ui.k.fondoPagina());
        if (alCambiarAspecto != null) alCambiarAspecto.run();
        JuegoSonido.callar();                            // cada modo tiene su sonido: lo que sonaba del otro, calla
        JuegoSonido.aLaVista(actividad, visible);
        mostrar(pantalla < 0 ? VESTIBULO : pantalla);
        cambiaBajoElDedo();                              // la misma pantalla, pero con otras filas bajo el dedo
    }

    /** Empieza una partida sin apuesta (la del modo chill) y abre la mesa. Devuelve false si hay una apuesta en juego. */
    boolean empezarLibre() {
        JuegoPartida p = JuegoBanco.empezarLibre(c, azarFijo != null ? azarFijo : new Random());
        if (p == null) {
            mostrar(JuegoBanco.partidaEnCurso(c) != null ? MESA : VESTIBULO);
            return false;
        }
        mostrar(MESA);
        return true;
    }

    /**
     * En modo chill, acabada una partida empieza otra sola, sin pasar por el vestibulo. Si el modo ya no esta puesto
     * (o no se puede empezar), se vuelve al vestibulo como siempre.
     */
    void otraPartidaChill() {
        if (!chill || JuegoBanco.enJuego(c)) {
            mostrar(VESTIBULO);
            return;
        }
        if (empezarLibre()) announceForAccessibility(c.getString(R.string.juego_chill_otra));
    }

    // ------------------------------------------------------------------ lo que usa el paginador

    /** La pagina del juego pasa a estar a la vista. */
    void alMostrar() {
        boolean antes = visible;
        visible = true;
        boolean ayuda = ui.leerAyuda();
        if (mesa != null) ayuda |= mesa.leerAyuda();     // (la mesa puede llevar piezas propias, con el acabado de su tablero)
        if (ayuda) repintar(this);              // las letras de ayuda del teclado han cambiado: las cartas, tambien
        if (pantalla == VESTIBULO && !antes) mostrar(VESTIBULO);   // el saldo pudo cambiar mientras no se veia
        if (tienda != null && !antes) tienda.alVolver();           // y la tienda, si era lo que estaba abierto
        JuegoSonido.aLaVista(actividad, true);
        if (mesa != null) mesa.arrancar();
    }

    /** La pagina del juego deja de verse (otra pagina o la app en segundo plano): la mesa se detiene. */
    void alOcultar() {
        visible = false;
        if (mesa != null) mesa.parar();
        JuegoSonido.aLaVista(actividad, false);          // y el sonido calla: nada sonando ni programado
    }

    private static void repintar(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) repintar(g.getChildAt(i));
        }
    }

    void guardar(Bundle out) {
        out.putInt(ESTADO_PANTALLA, pantalla);
        out.putBoolean(ESTADO_REGLAS_MESA, reglasDesdeMesa);
        if (mazo != null) out.putString(ESTADO_MAZO, JuegoCarta.codigoLista(mazo.dentro()));
        if (tienda != null) {
            out.putString(ESTADO_HOJA, tienda.hoja());
            out.putString(ESTADO_AVISO, tienda.aviso());
        }
        out.putFloatArray(ESTADO_SITIO, sitioDeLaLista());
        out.putBoolean(ESTADO_RESCATE, rescateSinDecir);
        // En modo zen no hay cartel: al rehacerse empieza la partida siguiente (ver el constructor)
        if (mesa != null && !mesa.chill && mesa.partida().terminada()) {
            out.putString(ESTADO_FIN, mesa.partida().guardar());
            out.putInt(ESTADO_FIN_APUESTA, mesa.apuesta());
            out.putInt(ESTADO_FIN_CAMBIO, mesa.cambio());
        }
    }

    /**
     * La mesa de la partida que acabo justo antes de girar o plegar, con su cartel; null si no la hay. Sus cuentas ya
     * estan hechas: ni al abrirla ni al cerrarla pasa por el banco, asi que no puede pagar ni cobrar otra vez.
     */
    private JuegoMesa finGuardado(Bundle estado) {
        if (chill || JuegoBanco.enJuego(c)) return null;
        JuegoPartida p = JuegoPartida.recuperar(estado.getString(ESTADO_FIN));
        if (p == null || !p.terminada()) return null;
        return new JuegoMesa(this, p, estado.getInt(ESTADO_FIN_APUESTA), estado.getInt(ESTADO_FIN_CAMBIO));
    }

    // ------------------------------------------------------------------ la ventana cambia de tamano

    /**
     * La ventana puede cambiar de ancho sin que Android rehaga la actividad (al desplegar, o al mover el divisor de la
     * pantalla partida). La mesa se mide sola; las demas pantallas reparten su contenido segun el ancho al
     * construirse, asi que se construyen de nuevo, con lo que tuvieran abierto y por donde iban.
     */
    @Override
    protected void onConfigurationChanged(Configuration nueva) {
        super.onConfigurationChanged(nueva);
        if (mesa != null || pantalla < 0 || anchoDp() == anchoHecho) return;
        boolean desdeMesa = reglasDesdeMesa;
        if (mazo != null) mazoPendiente = JuegoCarta.codigoLista(mazo.dentro());
        if (tienda != null) {
            hojaPendiente = tienda.hoja();
            avisoPendiente = tienda.aviso();
        }
        sitio = sitioDeLaLista();
        mostrar(pantalla);
        reglasDesdeMesa = desdeMesa;
        cambiaBajoElDedo();
    }

    /** Al cambiar de tamano (o al volver a salir, rehecha la actividad) todo se mueve de sitio bajo el dedo. */
    @Override
    protected void onSizeChanged(int w, int h, int antesW, int antesH) {
        super.onSizeChanged(w, h, antesW, antesH);
        if (rehecha || (antesW > 0 && antesH > 0)) cambiaBajoElDedo();
        rehecha = false;
    }

    /** Por donde va la lista de la pantalla puesta: {panel que queda arriba, parte de el que ya ha pasado}; null si no se ha movido. */
    private float[] sitioDeLaLista() {
        if (sitio != null || laLista == null) return sitio;
        int y = laLista.getScrollY();
        if (y <= 0 || y == sitioPropio) return null;
        ViewGroup col = columnaDe(laLista);
        for (int i = 0; i < col.getChildCount(); i++) {
            View v = col.getChildAt(i);
            if (y < v.getBottom()) return new float[]{i, v.getHeight() <= 0 ? 0f : Math.max(0, y - v.getTop()) / (float) v.getHeight()};
        }
        return null;
    }

    /** La lista recien construida se pone, en cuanto se mide, donde iba la anterior. */
    private void llevarAlSitio() {
        if (sitio == null || laLista == null) return;
        laLista.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t <= 0) return;
                v.removeOnLayoutChangeListener(this);
                if (v != laLista || sitio == null) return;
                View h = sitio.length < 2 ? null : columnaDe(laLista).getChildAt((int) sitio[0]);
                if (h != null) laLista.scrollTo(0, Math.max(0, h.getTop() + Math.round(sitio[1] * h.getHeight())));
                sitio = null;
            }
        });
    }

    /** La columna de una lista hecha con {@link #desplazable}. */
    private static ViewGroup columnaDe(ScrollView sv) { return (ViewGroup) ((ViewGroup) sv.getChildAt(0)).getChildAt(0); }

    /** Atras dentro del juego. Devuelve false en el vestibulo: de ahi se vuelve a la app. */
    boolean atras() {
        switch (pantalla) {
            case MESA:
                if (mesa != null && mesa.atras()) return true;
                mostrar(VESTIBULO);
                return true;
            case MAZO:
                if (mazo != null && !mazo.puedeSalir()) return true;   // mazo incompleto: ha salido el aviso
                mostrar(VESTIBULO);
                return true;
            case TIENDA:
                if (tienda != null && tienda.atras()) return true;      // la hoja de compra estaba abierta
                mostrar(VESTIBULO);
                return true;
            case REGLAS:
                // Abiertas desde la mesa, se vuelve a la misma partida (si sigue en curso)
                mostrar(reglasDesdeMesa && JuegoBanco.partidaEnCurso(c) != null ? MESA : VESTIBULO);
                return true;
            default:
                return false;
        }
    }

    /** Las reglas se abrieron desde la mesa: al volver se vuelve a ella, no al vestibulo. */
    private boolean reglasDesdeMesa;

    /** Abre las reglas desde la mesa, a mitad de partida: la partida queda guardada y Atras vuelve a ella. */
    void reglasDesdeLaMesa() {
        mostrar(REGLAS);
        reglasDesdeMesa = true;
    }

    /** La pantalla puesta: {@link #VESTIBULO}, {@link #MESA}, {@link #TIENDA}, {@link #MAZO} o {@link #REGLAS}. */
    int pantalla() { return pantalla; }

    /** La hoja de compra, si la tienda la tiene abierta; si no, null. */
    View hojaDeCompra() { return pantalla == TIENDA && tienda != null && tienda.hojaAbierta() ? tienda.hoja : null; }

    /**
     * Cuando cambio lo que hay bajo el dedo fuera de la mesa (otra pantalla puesta por un toque; en la tienda, la
     * hoja de compra que sale o se quita) y cuando se levanto el dedo por ultima vez, en el reloj de uptimeMillis
     * (0 = nunca). Un toque que empieza antes de {@link JuegoMesa#GUARDA_MS} no es una respuesta a lo que acaba de
     * salir: es el segundo de un toque doble, y se traga entero, como hace la mesa con su hoja de signo y su cartel
     * (sin esto, «Continuar» al acabar la partida apagaba el sonido o cambiaba la apuesta del vestibulo, y una
     * carta de la tienda se compraba sola). Solo cuenta para el dedo: un lector de pantalla, un teclado o Atras no
     * levantan ningun dedo de la pagina y no esperan nada.
     */
    private long bajoElDedo, dedoArriba;
    private boolean sordo;

    /** Lo que hay bajo el dedo acaba de cambiar: lo que empiece a tocarse antes de {@link JuegoMesa#GUARDA_MS} no se atiende. */
    void cambiaBajoElDedo() { bajoElDedo = android.os.SystemClock.uptimeMillis(); }

    /** Para los dialogos: son otra ventana y su toque no pasa por aqui, pero al quitarse queda debajo el juego igual. */
    DialogInterface.OnDismissListener guardaAlQuitarse() {
        return new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { cambiaBajoElDedo(); }
        };
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        int accion = e.getActionMasked();
        if (accion == android.view.MotionEvent.ACTION_DOWN) sordo = bajoElDedo != 0 && e.getEventTime() - bajoElDedo < JuegoMesa.GUARDA_MS;
        if (accion == android.view.MotionEvent.ACTION_UP && !sordo) dedoArriba = e.getEventTime();
        return sordo || super.dispatchTouchEvent(e);
    }

    // ------------------------------------------------------------------ navegacion

    /** Pone esa pantalla, recien construida. La mesa sin partida en curso se queda en el vestibulo. */
    void mostrar(int cual) {
        if (pantalla >= 0 && cual != pantalla) sitio = null; // lo que quedara por poner en su sitio era de otra pantalla
        laLista = null;
        sitioPropio = 0;
        anchoHecho = anchoDp();
        if (cual != VESTIBULO) rescateSinDecir = false;      // al salir del vestibulo, el aviso del rescate ya esta dicho
        reglasDesdeMesa = false;
        boolean dormia = sueno() > 0f;
        if (mesa != null) mesa.parar();
        JuegoSonido.callar();                            // al cambiar de pantalla no queda ningun sonido esperando turno
        removeAllViews();
        mesa = null;
        tienda = null;
        mazo = null;
        View vista;
        String titulo;
        if (cual == MESA) {
            JuegoPartida p = finPendiente != null ? null : JuegoBanco.partidaEnCurso(c);
            if (finPendiente != null) mesa = finPendiente;
            else if (p == null) cual = VESTIBULO;
            else mesa = new JuegoMesa(this, p, JuegoBanco.apuestaEnCurso(c));
        }
        switch (cual) {
            case MESA:
                vista = mesa;
                titulo = c.getString(R.string.juego_nombre);
                break;
            case TIENDA:
                tienda = new JuegoTienda(this);
                tienda.reponerAviso(avisoPendiente);
                tienda.reabrir(hojaPendiente);
                vista = tienda.vista;
                titulo = c.getString(R.string.juego_tienda);
                break;
            case MAZO:
                mazo = new JuegoMazo(this, JuegoCarta.leerLista(mazoPendiente));
                vista = mazo.vista;
                titulo = c.getString(R.string.juego_mazo);
                break;
            case REGLAS:
                vista = reglas();
                titulo = c.getString(R.string.juego_reglas);
                break;
            default:
                cual = VESTIBULO;
                vista = vestibulo();
                titulo = c.getString(R.string.juego_nombre);
                break;
        }
        mazoPendiente = null;
        hojaPendiente = null;
        avisoPendiente = null;
        finPendiente = null;
        llevarAlSitio();
        boolean cambia = pantalla != cual;
        // La pantalla se pone porque se acaba de tocar algo: aun no atiende al dedo (ver bajoElDedo). Tambien si es la
        // misma: el modo chill y dejar una partida sin apuesta rehacen el vestibulo, con otras cosas bajo el dedo
        if (dedoArriba != 0 && android.os.SystemClock.uptimeMillis() - dedoArriba < JuegoMesa.GUARDA_MS) cambiaBajoElDedo();
        pantalla = cual;
        vestirPagina();
        addView(vista, new LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        if (Build.VERSION.SDK_INT >= 28) setAccessibilityPaneTitle(titulo);
        if (cambia && visible) announceForAccessibility(titulo);
        if (visible && mesa != null) mesa.arrancar();
        if (dormia) suenoCambia();                       // la mesa que se apagaba ya no esta: el marcador vuelve
    }

    /** De quien son los colores de la pagina: de la mesa, si su tablero trae los suyos (el Vintage); si no, de la casa. */
    JuegoUi uiDeLaPagina() { return mesa != null && mesa.k().retro != null ? mesa.ui() : ui; }

    private JuegoUi vestida;                             // las piezas con las que se pinto por ultima vez el fondo de la pagina

    /** El fondo de la pagina, bajo las barras del sistema tambien, es el de la mesa del Vintage mientras esta puesta. */
    private void vestirPagina() {
        JuegoUi quien = uiDeLaPagina();
        if (vestida == quien || (vestida == null && quien == ui)) return;
        vestida = quien;
        setBackground(quien.k.fondoPagina());
        if (alCambiarAspecto != null) alCambiarAspecto.run();
    }

    /** Empieza una partida con esa apuesta y abre la mesa. Devuelve false si esa apuesta no se puede hacer ahora. */
    boolean empezar(int cantidad) {
        JuegoPartida p = JuegoBanco.empezar(c, cantidad, azarFijo != null ? azarFijo : new Random());
        if (p == null) {
            // Si no se puede porque ya hay una partida en juego (un segundo toque en "Jugar"), la mesa sigue puesta
            if (JuegoBanco.apuestaEnCurso(c) != 0 && JuegoBanco.partidaEnCurso(c) != null) {
                if (pantalla != MESA) mostrar(MESA);
                return false;
            }
            mostrar(VESTIBULO);
            return false;
        }
        Prefs.ui(c).edit().putInt(UI_APUESTA, cantidad).apply();
        mostrar(MESA);
        return true;
    }

    /** Pregunta antes de abandonar la partida en curso (se pierde la apuesta) y, si se confirma, la abandona. */
    void confirmarAbandono(final JuegoPartida p) {
        if (JuegoBanco.libre(c)) {
            // Una partida sin apuesta no tiene nada que perder: se deja sin preguntar
            if (mesa != null) mesa.parar();
            JuegoBanco.cerrarLibre(c);
            mostrar(VESTIBULO);
            cambiaBajoElDedo();                          // sin dialogo de por medio, "Jugar" sale donde estaba el dedo
            return;
        }
        final int enJuego = JuegoBanco.apuestaEnCurso(c);
        uiDeLaPagina().pal.dialog(c)
                .setTitle(R.string.juego_abandonar_titulo)
                .setMessage(c.getString(R.string.juego_abandonar_texto, enJuego))
                .setNegativeButton(R.string.juego_abandonar_no, null)
                .setPositiveButton(R.string.juego_abandonar_si, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        // El dialogo no detiene la mesa: si la partida acabo mientras estaba abierto (o ya se abandono
                        // desde otro dialogo igual), no queda nada que abandonar y las cuentas ya estan hechas
                        if (JuegoBanco.apuestaEnCurso(c) == 0) return;
                        if (p.terminada()) {             // se guardo acabada sin llegar a liquidarse: cuenta lo que paso de verdad
                            JuegoBanco.liquidar(c, p);
                            mostrar(VESTIBULO);
                            return;
                        }
                        if (mesa != null) mesa.parar();
                        p.abandonar();
                        JuegoBanco.guardarPartida(c, p);
                        JuegoBanco.liquidar(c, p);
                        String dicho = c.getString(R.string.juego_abandonada, enJuego);
                        Toast.makeText(c, dicho, Toast.LENGTH_SHORT).show();
                        mostrar(VESTIBULO);
                    }
                })
                .setOnDismissListener(guardaAlQuitarse())
                .show();
    }

    // ------------------------------------------------------------------ piezas comunes de las pantallas

    /** Flecha de volver de las barras superiores: lo mismo que Atras. */
    ImageView flechaAtras() { return flechaAtras(ui); }

    /** La misma flecha con esas piezas (las de la mesa, que lleva el acabado de su tablero). */
    ImageView flechaAtras(JuegoUi ui) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(UiIcons.drawable(UiIcons.BACK, ui.k.tinta, ui.px(24)));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(c.getString(R.string.aj_back));
        v.setBackground(ui.onda(0x00000000, ui.px(24)));
        JuegoUi.comoBoton(v);
        v.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View x) { atras(); }
        });
        return v;
    }

    /**
     * Pantalla con barra superior (flecha y titulo; a la derecha queda libre el sitio del marcador) y una columna
     * desplazable debajo, centrada y de 600 dp como mucho en pantallas anchas. Devuelve la columna en {@code col[0]}.
     */
    View pagina(String titulo, LinearLayout[] col) {
        LinearLayout todo = ui.columna();
        LinearLayout barra = ui.fila();
        barra.setPadding(ui.px(4), ui.px(4), ui.px(JuegoMarcador.RESERVA_DP), ui.px(4));
        barra.setMinimumHeight(ui.px(56));
        barra.addView(flechaAtras(), new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
        TextView t = ui.texto(titulo, 20, ui.k.tinta, true);
        // Con la letra muy grande el titulo encoge antes de que se corte; nunca por debajo de lo que mide con la letra a su tamano
        encoger(t, (anchoPx() - ui.px(4 + JuegoMarcador.RESERVA_DP + 48 + 8) - 1) / t.getPaint().measureText(titulo), 20);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        tp.leftMargin = ui.px(8);
        barra.addView(t, tp);
        todo.addView(barra, ui.bloque(0));
        col[0] = ui.columna();
        col[0].setPadding(ui.px(16), ui.px(4), ui.px(16), ui.px(24));
        todo.addView(desplazable(col[0]), new LinearLayout.LayoutParams(JuegoUi.MATCH, 0, 1f));
        return todo;
    }

    /** Encoge la letra de ese texto por {@code f} (si es menos de 1), sin bajar de {@code minimoDp}. */
    private void encoger(TextView t, float f, float minimoDp) {
        if (f < 1f) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Math.max(Math.min(t.getTextSize(), minimoDp * ui.dp), t.getTextSize() * f));
    }

    /** ScrollView con la columna dentro, centrada y de 600 dp como mucho. */
    ScrollView desplazable(LinearLayout col) {
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        FrameLayout marco = new FrameLayout(c);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(Math.min(anchoPx(), ui.px(600)), JuegoUi.WRAP);
        fp.gravity = Gravity.CENTER_HORIZONTAL;
        marco.addView(col, fp);
        sv.addView(marco, new ViewGroup.LayoutParams(JuegoUi.MATCH, JuegoUi.WRAP));
        laLista = sv;
        return sv;
    }

    /** Ancho de la ventana en px, segun la configuracion (vale antes de la primera medida). */
    int anchoPx() {
        return ui.px(anchoDp());
    }

    private int anchoDp() { return c.getResources().getConfiguration().screenWidthDp; }

    /** Ancho util de la columna de las pantallas desplazables, en px. */
    int anchoColumna() {
        return Math.min(anchoPx(), ui.px(600)) - ui.px(32);
    }

    /** Rejilla de {@code columnas} celdas iguales por fila, con esa separacion; las filas incompletas se rellenan. */
    LinearLayout rejilla(List<View> celdas, int columnas, int sepDp) {
        LinearLayout todo = ui.columna();
        for (int i = 0; i < celdas.size(); i += columnas) {
            LinearLayout fila = new LinearLayout(c);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < columnas; k++) {
                boolean relleno = i + k >= celdas.size();
                View v = relleno ? new View(c) : celdas.get(i + k);
                if (relleno) v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                // La celda de relleno, sin alto: una vista vacia con WRAP se quedaria con todo el alto disponible
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, relleno ? 0 : JuegoUi.WRAP, 1f);
                if (k > 0) lp.leftMargin = ui.px(sepDp);
                fila.addView(v, lp);
            }
            todo.addView(fila, ui.bloque(i == 0 ? 0 : sepDp));
        }
        return todo;
    }

    /**
     * Como se nombra una carta de mano a un lector de pantalla, siempre con numeros normales: "Suma 3", "Resta 2",
     * "Doble 4: suma o resta".
     */
    static String nombre(Context c, JuegoCarta carta) {
        int res = carta.tipo == JuegoCarta.POSITIVA ? R.string.juego_a11y_suma
                : carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_a11y_resta : R.string.juego_a11y_doble;
        return c.getString(res, carta.valor);
    }

    /** Nombre del nivel del rival: aprendiz, veterano o maestro. */
    static String nivel(Context c, int nivel) {
        return c.getString(nivel == JuegoRival.APRENDIZ ? R.string.juego_nivel_aprendiz
                : nivel == JuegoRival.VETERANO ? R.string.juego_nivel_veterano : R.string.juego_nivel_maestro);
    }

    // ------------------------------------------------------------------ vestibulo

    private View vestibulo() {
        fichas.clear();
        jugar = null;
        continuar = null;
        abandonar = null;
        rescatado = null;
        final JuegoCristal k = ui.k;
        LinearLayout col = ui.columna();
        col.setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(24));

        // Cabecera, como la de la pantalla principal: la marca en Aurebesh, el nombre y el lema
        String nombre = c.getString(R.string.juego_nombre);
        LinearLayout cab = ui.columna();
        cab.setPadding(ui.px(chill ? LADO_CHILL_DP : 4), ui.px(12), ui.px(JuegoMarcador.RESERVA_DP - 16), ui.px(8));
        AurebeshTextView marca = new AurebeshTextView(c, 13, k.tenue);
        marca.setText(nombre.toLowerCase(java.util.Locale.ROOT));
        marca.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        cab.addView(marca, ui.bloque(0));
        cab.addView(ui.texto(nombre, 28, k.tinta, true), ui.bloque(8));
        if (!chill) cab.addView(ui.texto(c.getString(R.string.juego_lema), 15, k.tenue, false), ui.bloque(6));
        col.addView(cab, ui.bloque(0));

        // Creditos y marcador de partidas (en modo chill no hay nada en juego: no se ensenan)
        LinearLayout banco = ui.panel();
        banco.setOrientation(LinearLayout.HORIZONTAL);
        banco.setGravity(Gravity.CENTER_VERTICAL);
        ui.dentro(banco, 20, 16, 20, 18);
        // Sin creditos para la apuesta minima (y sin partida en juego), se reponen solos antes de ensenar el saldo
        if (JuegoBanco.rescate(c)) rescateSinDecir = true;
        boolean repuestos = rescateSinDecir;
        int creditos = JuegoBanco.creditos(c);
        saldo = ui.cifra(28, k.tinta);
        saldo.creditos(true);
        saldo.poner(creditos);
        LinearLayout izq = ui.dato(c.getString(R.string.juego_creditos), saldo, Gravity.LEFT);
        izq.setContentDescription(c.getResources().getQuantityString(R.plurals.juego_a11y_creditos, creditos, creditos));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        ip.rightMargin = ui.px(12);                      // un saldo largo encoge antes de tocar "Ganadas"
        banco.addView(izq, ip);
        cifraGanadas = ui.cifra(14, k.tinta);
        cifraGanadas.poner(JuegoBanco.ganadas(c));
        LinearLayout ganadas = ui.dato(c.getString(R.string.juego_ganadas_t), cifraGanadas, Gravity.RIGHT);
        ganadas.setContentDescription(c.getString(R.string.juego_ganadas, JuegoBanco.ganadas(c)));
        banco.addView(ganadas, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        cifraPerdidas = ui.cifra(14, k.tenue);
        cifraPerdidas.poner(JuegoBanco.perdidas(c));
        LinearLayout perdidas = ui.dato(c.getString(R.string.juego_perdidas_t), cifraPerdidas, Gravity.RIGHT);
        perdidas.setContentDescription(c.getString(R.string.juego_perdidas, JuegoBanco.perdidas(c)));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        pp.leftMargin = ui.px(18);
        banco.addView(perdidas, pp);
        // Los tres rotulos, enteros: con la letra muy grande encogen los tres lo mismo, lo justo para caber en su linea
        LinearLayout[] datos = {izq, ganadas, perdidas};
        float piden = 0f;
        for (int i = 0; i < datos.length; i++) piden += rotuloDe(datos[i]) + 1f;
        for (int i = 0; i < datos.length; i++) encoger((TextView) datos[i].getChildAt(0), (anchoColumna() - ui.px(20 + 20 + 12 + 18)) / piden, 11.5f);
        if (!chill) col.addView(banco, ui.bloque(8));

        // Jugar: la partida a medias, la apuesta nueva o el aviso de que no quedan creditos
        final JuegoPartida enCurso = JuegoBanco.partidaEnCurso(c);
        LinearLayout juego = ui.panel();
        if (chill) ui.dentro(juego, LADO_CHILL_DP, 0, LADO_CHILL_DP, 0);
        else ui.dentro(juego, 20, 16, 20, 18);
        if (enCurso != null) {
            int enJuego = JuegoBanco.apuestaEnCurso(c);
            juego.addView(ui.texto(c.getString(R.string.juego_en_curso_titulo), 17, k.tinta, true), ui.bloque(0));
            String resumen = JuegoBanco.libre(c)
                    ? c.getString(R.string.juego_chill_en_curso, enCurso.rondasGanadas(JuegoPartida.HUMANO), enCurso.rondasGanadas(JuegoPartida.RIVAL))
                    : c.getString(R.string.juego_en_curso, nivel(c, enCurso.nivel()), enJuego,
                            enCurso.rondasGanadas(JuegoPartida.HUMANO), enCurso.rondasGanadas(JuegoPartida.RIVAL));
            juego.addView(ui.texto(resumen, 14, k.tenue, false), ui.bloque(4));
            continuar = ui.boton(c.getString(R.string.juego_continuar_partida), true);
            continuar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                    mostrar(MESA);
                }
            });
            juego.addView(continuar, ui.bloque(14));
            abandonar = ui.enlace(c.getString(R.string.juego_abandonar));
            abandonar.setContentDescription(c.getString(R.string.juego_abandonar_titulo));
            abandonar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { confirmarAbandono(enCurso); }
            });
            juego.addView(abandonar, ui.bloque(4));
        } else if (chill) {
            // Modo chill: una partida tranquila, sin apuesta que elegir. Una linea dice que es; el resto, en las reglas
            juego.addView(ui.texto(c.getString(R.string.juego_chill_titulo), 17, k.tinta, true), ui.bloque(0));
            TextView calma = ui.texto(c.getString(R.string.juego_chill_resumen), 14, k.tenue, false);
            juego.addView(calma, ui.bloque(6));
            jugar = ui.boton(c.getString(R.string.juego_jugar), true);
            jugar.setContentDescription(c.getString(R.string.juego_chill_jugar_a11y));
            jugar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                    empezarLibre();
                }
            });
            juego.addView(jugar, ui.bloque(14));
        } else {
            if (repuestos) {
                // Se quedo sin creditos y se acaban de reponer solos: se dice una vez, encima de la apuesta
                rescatado = ui.texto(c.getString(R.string.juego_rescate_auto, JuegoBanco.CREDITOS_RESCATE), 14, k.acento, true);
                juego.addView(rescatado, ui.bloque(0));
                rescatado.announceForAccessibility(rescatado.getText());
            }
            juego.addView(ui.texto(c.getString(R.string.juego_apuesta_titulo), 17, k.tinta, true), ui.bloque(repuestos ? 12 : 0));
            int[] todas = JuegoBanco.apuestas();
            apuesta = Prefs.ui(c).getInt(UI_APUESTA, 10);
            if (!JuegoBanco.puedeApostar(c, apuesta)) {   // la ultima ya no alcanza: la mayor que si
                int[] ok = JuegoBanco.apuestasPermitidas(c);
                apuesta = ok.length > 0 ? ok[ok.length - 1] : todas[0];
            }
            LinearLayout fila = new LinearLayout(c);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < todas.length; i++) {
                final int cantidad = todas[i];
                JuegoCifra ficha = ui.cifra(14, k.tintaCarta(JuegoCristal.NEUTRA));
                ficha.poner(cantidad);
                ficha.alinear(Gravity.CENTER_HORIZONTAL);
                ficha.setPadding(ui.px(4), 0, ui.px(4), ui.sombraPx);
                ficha.setTag(cantidad);
                boolean alcanza = JuegoBanco.puedeApostar(c, cantidad);
                ficha.setEnabled(alcanza);
                ficha.setClickable(true);
                ficha.setFocusable(true);
                ficha.describir(c.getString(alcanza ? R.string.juego_apuesta_a11y : R.string.juego_apuesta_no_alcanza, cantidad));
                comoOpcion(ficha);
                ficha.setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!v.isEnabled()) return;      // no alcanza (un lector de pantalla puede activarla igual)
                        if (apuesta != cantidad) JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                        apuesta = cantidad;
                        Prefs.ui(c).edit().putInt(UI_APUESTA, cantidad).apply();   // elegida queda, aunque se salga sin jugar
                        pintarApuesta();
                    }
                });
                // La de tres cifras, algo mas ancha: asi las cinco llevan el numero del mismo tamano y con aire
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.px(52) + ui.sombraPx, cantidad >= 100 ? 1.28f : 1f);
                if (i > 0) lp.leftMargin = ui.px(6);
                fila.addView(ficha, lp);
                fichas.add(ficha);
            }
            juego.addView(fila, ui.bloque(12));
            lineaRival = ui.texto("", 14, k.tinta, false);
            juego.addView(lineaRival, ui.bloque(12));
            lineaPremio = ui.texto("", 13, k.tenue, false);
            juego.addView(lineaPremio, ui.bloque(2));
            jugar = ui.boton(c.getString(R.string.juego_jugar), true);
            jugar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                    empezar(apuesta);
                }
            });
            juego.addView(jugar, ui.bloque(14));
            pintarApuesta();
        }
        // En modo chill, arriba solo el nombre y el sitio libre; lo que se toca, abajo, junto al pulgar
        if (chill) col.addView(new View(c), new LinearLayout.LayoutParams(JuegoUi.MATCH, 0, 1f));
        col.addView(juego, ui.bloque(chill ? 24 : 12));

        // El modo chill, el mazo, la tienda (con creditos en juego: en modo chill no) y las reglas
        LinearLayout lista = ui.panel();
        ui.dentro(lista, 0, chill ? 12 : 4, 0, chill ? 0 : 4);
        filaChill = interruptorChill(lista);
        separador(lista);
        int compradas = JuegoBanco.compradas(c).size();
        filaMazo = enlace(lista, c.getString(R.string.juego_mazo),
                c.getResources().getQuantityString(R.plurals.juego_mazo_resumen, compradas, compradas), MAZO);
        separador(lista);
        filaTienda = null;
        if (!chill) {
            filaTienda = enlace(lista, c.getString(R.string.juego_tienda), c.getString(R.string.juego_tienda_resumen, JuegoBanco.PRECIO_RESTA, JuegoBanco.PRECIO_DOBLE), TIENDA);
            separador(lista);
        }
        filaReglas = enlace(lista, c.getString(R.string.juego_reglas), c.getString(R.string.juego_reglas_resumen), REGLAS);
        separador(lista);
        filaSonido = interruptorSonido(lista);
        col.addView(lista, ui.bloque(12));

        ScrollView sv = desplazable(col);
        if (chill) col.getLayoutParams().height = JuegoUi.MATCH;     // el sitio libre se lo queda el hueco de arriba
        // Con poco alto (la tapa de un plegable de concha) "Jugar" quedaba debajo de la primera pantalla: el vestibulo
        // se abre desplazado lo justo para verlo, y nunca tanto que el panel de los creditos suba hasta quedar bajo
        // el marcador de pagina (que flota arriba a la derecha y acaba a 51 dp)
        final View panelApuesta = juego, panelCreditos = chill ? juego : banco, botonJugar = jugar;
        if (botonJugar != null) sv.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t <= 0 || panelApuesta.getHeight() <= 0) return;
                v.removeOnLayoutChangeListener(this);
                int falta = panelApuesta.getTop() + botonJugar.getBottom() + ui.px(8) - (b - t);
                if (falta > 0) v.scrollTo(0, Math.max(0, Math.min(falta, panelCreditos.getTop() - ui.px(56))));
                if (v == laLista) sitioPropio = v.getScrollY();
            }
        });
        return sv;
    }

    /** El ancho, en px, del rotulo de ese dato tal como se escribe: en mayusculas y con su espaciado. */
    private static float rotuloDe(LinearLayout dato) {
        TextView t = (TextView) dato.getChildAt(0);
        return t.getPaint().measureText(t.getText().toString().toUpperCase(java.util.Locale.getDefault()));
    }

    /** Pone las fichas de apuesta, el rival que toca y lo que se gana o se pierde segun la apuesta elegida. */
    private void pintarApuesta() {
        JuegoCristal k = ui.k;
        for (int i = 0; i < fichas.size(); i++) {
            JuegoCifra ficha = fichas.get(i);
            boolean elegida = ((Integer) ficha.getTag()) == apuesta;
            ficha.setSelected(elegida);
            // La elegida, tenida con el acento; el resto, cristal neutro (apagadas, rebajadas por el propio cristal)
            ficha.setBackground(ui.conOnda(k.vidrio(ui.px(16), elegida ? k.relleno : k.cartaNeutra, true), ui.px(16)));
            ficha.color(elegida ? k.sobreRelleno : k.tintaCarta(JuegoCristal.NEUTRA));
        }
        int nivel = JuegoRival.nivelDeApuesta(apuesta);
        lineaRival.setText(c.getString(R.string.juego_rival, JuegoRival.nombre(c), nivel(c, nivel)));
        lineaPremio.setText(c.getString(R.string.juego_premio, apuesta));
        jugar.setContentDescription(c.getString(R.string.juego_jugar_a11y, apuesta, JuegoRival.nombre(c)));
    }

    /** Fila de la lista del vestibulo: titulo, resumen y la flecha; abre esa pantalla. */
    private View enlace(LinearLayout parent, String titulo, String resumen, final int destino) {
        LinearLayout fila = ui.fila();
        filaDeLista(fila, 12);
        fila.setBackground(ui.onda(0x00000000, ui.px(16)));
        LinearLayout textos = ui.columna();
        rotulos(textos, titulo, resumen);
        fila.addView(textos, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        ImageView flecha = new ImageView(c);
        flecha.setImageDrawable(UiIcons.drawable(UiIcons.CHEVRON_RIGHT, ui.k.tenue, ui.px(22)));
        flecha.setScaleType(ImageView.ScaleType.CENTER);
        flecha.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        fila.addView(flecha, new LinearLayout.LayoutParams(ui.px(24), ui.px(24)));
        fila.setContentDescription(titulo + ". " + resumen);
        JuegoUi.comoBoton(fila);
        fila.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                mostrar(destino);
            }
        });
        parent.addView(fila, ui.bloque(0));
        return fila;
    }

    /**
     * La fila del modo chill: titulo, resumen y su interruptor. Se toca la fila entera; al cambiarlo, el juego
     * entero cambia de paleta en el acto.
     */
    private View interruptorChill(LinearLayout parent) {
        final String titulo = c.getString(R.string.juego_chill);
        String resumen = c.getString(R.string.juego_chill_resumen);
        final LinearLayout fila = ui.fila();
        filaDeLista(fila, 14);
        fila.setBackground(ui.onda(0x00000000, ui.px(16)));
        LinearLayout textos = ui.columna();
        textos.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        rotulos(textos, titulo, resumen);
        fila.addView(textos, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        final Switch sw = new Switch(c);
        sw.setThumbTintList(ui.pal.switchThumb());
        sw.setTrackTintList(ui.pal.switchTrack());
        sw.setChecked(chill);
        sw.setClickable(false);                          // lo que se toca es la fila
        sw.setFocusable(false);
        sw.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        sp.leftMargin = ui.px(12);
        fila.addView(sw, sp);
        interruptorChill = sw;
        fila.setContentDescription(titulo + ". " + resumen);
        fila.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(chill);
            }
        });
        fila.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                boolean si = !chill;
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                ponerChill(si);                          // vuelve a pintar el vestibulo con la paleta nueva
                announceForAccessibility(c.getString(si ? R.string.juego_chill_si : R.string.juego_chill_no));
            }
        });
        parent.addView(fila, ui.bloque(0));
        return fila;
    }

    /**
     * La fila del sonido del juego: titulo, resumen y un interruptor con los colores del tema. Se toca la fila
     * entera; el interruptor solo ensena el estado. Para un lector de pantalla la fila es un interruptor con nombre
     * ("Sonido. Efectos al jugar, sin musica") y estado, y al cambiarlo se anuncia como queda.
     */
    private View interruptorSonido(LinearLayout parent) {
        final String titulo = c.getString(R.string.juego_sonido);
        String resumen = c.getString(R.string.juego_sonido_resumen);
        final LinearLayout fila = ui.fila();
        filaDeLista(fila, 14);
        fila.setBackground(ui.onda(0x00000000, ui.px(16)));
        LinearLayout textos = ui.columna();
        textos.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        rotulos(textos, titulo, resumen);
        fila.addView(textos, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        final Switch sw = new Switch(c);
        sw.setThumbTintList(ui.pal.switchThumb());       // el acento del tema, como los interruptores de los ajustes
        sw.setTrackTintList(ui.pal.switchTrack());
        sw.setChecked(JuegoSonido.encendido(c));
        sw.setClickable(false);                          // lo que se toca es la fila
        sw.setFocusable(false);
        sw.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        sp.leftMargin = ui.px(12);
        fila.addView(sw, sp);
        sonido = sw;
        fila.setContentDescription(titulo + ". " + resumen);
        fila.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(sw.isChecked());
            }
        });
        fila.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                boolean si = !sw.isChecked();
                sw.setChecked(si);
                JuegoSonido.encender(actividad, si);     // al encender suena un toque: se oye que funciona
                fila.announceForAccessibility(c.getString(si ? R.string.juego_sonido_si : R.string.juego_sonido_no));
            }
        });
        parent.addView(fila, ui.bloque(0));
        return fila;
    }

    /** Lo que entra, en dp, lo del vestibulo y las reglas del modo chill, que no van en paneles: todo empieza en la misma linea. */
    private static final int LADO_CHILL_DP = 12;

    /** El alto y los margenes de una fila de la lista del vestibulo. */
    private void filaDeLista(LinearLayout fila, int derechaDp) {
        fila.setMinimumHeight(ui.px(chill ? 56 : 64));
        fila.setPadding(ui.px(chill ? LADO_CHILL_DP : 20), ui.px(chill ? 4 : 10), ui.px(chill ? LADO_CHILL_DP - 2 : derechaDp), ui.px(chill ? 4 : 10));
    }

    /** El titulo de una fila y su resumen. En modo chill, solo el titulo: el resumen lo sigue leyendo un lector de pantalla. */
    private void rotulos(LinearLayout textos, String titulo, String resumen) {
        textos.addView(ui.texto(titulo, 16, chill ? ui.k.tenue : ui.k.tinta, false), ui.bloque(0));
        if (!chill) textos.addView(ui.texto(resumen, 14, ui.k.tenue, false), ui.bloque(1));
    }

    private void separador(LinearLayout parent) {
        if (chill) return;                               // en modo chill el aire basta para separar
        View v = new View(c);
        v.setBackgroundColor(AppPalette.alpha(ui.k.tenue, ui.k.contraste ? 0xFF : 0x47));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(JuegoUi.MATCH, Math.max(1, ui.px(1)));
        lp.leftMargin = ui.px(20);
        lp.rightMargin = ui.px(20);
        parent.addView(v, lp);
    }

    /** Hace que los lectores de pantalla lean la ficha como una opcion de un grupo, con su estado de elegida. */
    private static void comoOpcion(View v) {
        v.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(RadioButton.class.getName());
                info.setCheckable(true);
                info.setChecked(host.isSelected());
            }
        });
    }

    // ------------------------------------------------------------------ como se juega

    private static final int[] REGLAS_TITULOS = {R.string.juego_reglas_1_t, R.string.juego_reglas_2_t, R.string.juego_reglas_3_t,
            R.string.juego_reglas_4_t, R.string.juego_reglas_5_t, R.string.juego_reglas_6_t, R.string.juego_reglas_7_t,
            R.string.juego_reglas_8_t, R.string.juego_reglas_9_t};
    private static final int[] REGLAS_TEXTOS = {R.string.juego_reglas_1, R.string.juego_reglas_2, R.string.juego_reglas_3,
            R.string.juego_reglas_4, R.string.juego_reglas_5, R.string.juego_reglas_6, R.string.juego_reglas_7,
            R.string.juego_reglas_8, R.string.juego_reglas_9};

    private View reglas() {
        LinearLayout[] col = new LinearLayout[1];
        View vista = pagina(c.getString(R.string.juego_reglas), col);
        for (int i = 0; i < REGLAS_TITULOS.length; i++) {
            LinearLayout t = ui.panel();
            ui.dentro(t, chill ? LADO_CHILL_DP : 20, chill ? 8 : 16, chill ? LADO_CHILL_DP : 20, chill ? 8 : 18);
            TextView titulo = ui.texto(c.getString(REGLAS_TITULOS[i]), 17, ui.k.tinta, true);
            t.addView(titulo, ui.bloque(0));
            // (en el modo chill no hay destello junto al total de quien va por delante: lo de la mesa se cuenta sin el)
            // (y lo mismo con el tablero Zensational, que tampoco lo lleva)
            boolean menos = chill || JuegoBanco.tablero(c) == JuegoBanco.TABLERO_ZEN;
            String cuerpo = i == 3 && menos ? c.getString(R.string.juego_chill_reglas_mesa) : i == 7 && menos ? c.getString(R.string.juego_chill_reglas_paneles) : i == 5 ? c.getString(REGLAS_TEXTOS[i], JuegoBanco.PRECIO_RESTA, JuegoBanco.PRECIO_DOBLE)
                    : i == 6 ? c.getString(REGLAS_TEXTOS[i], JuegoBanco.CREDITOS_INICIALES) : c.getString(REGLAS_TEXTOS[i]);
            TextView texto = ui.texto(cuerpo, 15, chill ? ui.k.tenue : ui.k.tinta, false);
            texto.setLineSpacing(0, 1.3f);
            t.addView(texto, ui.bloque(6));
            if (i == 4) t.addView(muestras(), ui.bloque(14));
            if (i == 5) {
                TextView tableros = ui.texto(c.getString(R.string.juego_reglas_6_tableros, JuegoBanco.PRECIO_VINTAGE, JuegoBanco.PRECIO_ZEN), 15, chill ? ui.k.tenue : ui.k.tinta, false);
                tableros.setLineSpacing(0, 1.3f);
                t.addView(tableros, ui.bloque(10));
            }
            col[0].addView(t, ui.bloque(i == 0 ? 4 : 12));
        }
        return vista;
    }

    /** Cuatro cartas de ejemplo para las reglas: una del mazo principal, una que suma, una que resta y una doble. */
    private View muestras() {
        LinearLayout fila = new LinearLayout(c);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_HORIZONTAL);
        JuegoCarta[] cartas = {null, JuegoCarta.positiva(3), JuegoCarta.negativa(2), JuegoCarta.doble(4)};
        for (int i = 0; i < cartas.length; i++) {
            JuegoCartaView v = new JuegoCartaView(ui);
            if (cartas[i] == null) v.ponerPrincipal(7);
            else v.poner(cartas[i], false);
            v.setContentDescription(cartas[i] == null ? c.getString(R.string.juego_a11y_carta_n, 7) : nombre(c, cartas[i]));
            v.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(68), JuegoUi.WRAP);
            if (i > 0) lp.leftMargin = ui.px(6);
            fila.addView(v, lp);
        }
        return fila;
    }
}
