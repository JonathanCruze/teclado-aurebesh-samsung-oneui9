package com.aurebesh.teclado;

import android.app.Application;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Capturas del modo zen (chill, por dentro) en estados fijos: la mesa en el turno de cada uno, el fin de ronda ganada
 * y perdida, el fin de la partida, la eleccion de signo, el vestibulo, las reglas y la mesa a medio apagar, en un
 * telefono; y la mesa en la tapa de un plegable de concha, apaisada, en una tableta, en un plegable desplegado (en sus
 * dos giros) y con la letra grande. Van a la carpeta de la propiedad fotos.dir; sin ella, a la de siempre. Lo que el
 * modo tiene que cumplir se comprueba en JuegoZenTest.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoChillMenosFotosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        RuntimeEnvironment.setFontScale(1f);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private JuegoPantalla abrir(String tema) {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        return JuegoVistaArnes.alJuego(abierta.get());
    }

    private void foto(String nombre) throws Exception {
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), nombre + ".png");
    }

    /** La partida guardada pasa a ser sin apuesta, con el modo chill puesto. */
    private void libre() {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putInt("creditos", 100).putBoolean("libre", true).commit();
        JuegoBanco.ponerChill(app, true);
        assertTrue(JuegoBanco.libre(app));
    }

    private JuegoMesa mesa(int fase, int turno, int ronda, int ultima, String mano, String usada, String mesaH, boolean plantadoH, int ganadasH,
                           String usadaR, String mesaR, boolean plantadoR, int ganadasR) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(mano, usada, mesaH, plantadoH);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", usadaR, mesaR, plantadoR);
        h.ganadas = ganadasH;
        r.ganadas = ganadasR;
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, 5, fase, turno, false, ronda, ultima, h, r));
        libre();
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    /** (a) A media ronda, con el turno del jugador: 13 a 12, una ronda ganada y toda la mano. */
    private JuegoMesa miTurno() {
        return mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
    }

    @Test
    public void telefono() throws Exception {
        JuegoMesa m = miTurno();
        assertTrue(m.partida().esperaHumano());
        foto("a_mi_turno");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertTrue(m.eligiendoSigno());
        foto("f_signo");
        m.signoCancelar.performClick();
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 2);
        foto("i_medio_apagada");

        m = mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        assertEquals(EL, m.partida().turno());
        foto("b_su_turno");

        // Gana la ronda: 17 y un +3 contra un plantado con 17
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertEquals(2, m.partida().rondasGanadas(H));
        foto("c_ronda_ganada");

        // Gana la partida
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 4, H, "p3,n2,d4,p5", "0000", "9,8", false, 2, "1010", "10,7", true, 1);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.partida().terminada());
        foto("e_partida_ganada");

        // Pierde la ronda: se planta con 17 y el oponente llega a 18
        limpiar();
        JuegoVistaArnes.prepararPartida(app, 5, "p3,n2,d4,p5", "p2,n1,p1,p4", new int[]{10, 7, 2}, new int[]{8, 10, 5});
        libre();
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        juego.mostrar(JuegoPantalla.MESA);
        m = juego.mesa;
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.plantar.performClick();
        for (int i = 0; i < 80 && m.partida().rondasGanadas(EL) == 0; i++) JuegoVistaArnes.pasar(100);
        JuegoVistaArnes.pasar(1300);
        assertEquals(1, m.partida().rondasGanadas(EL));
        foto("d_ronda_perdida");
    }

    @Test
    public void mas() throws Exception {
        // Con mas de 20 y arreglo, y la mesa con muchas cartas
        mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8,5", false, 1, "0100", "9,3,p2-", false, 0);
        foto("x_mas_de_20");
        mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,5", false, 1, "0101", "3,1,2,4,p2,1,5", false, 1);
        foto("x_muchas_cartas");
        JuegoPantalla juego = JuegoVistaArnes.paginador(abierta.get()).juego();
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        foto("x_vestibulo_en_curso");
        limpiar();
        JuegoBanco.ponerChill(app, true);
        juego = abrir(Themes.ESTELAR.id);
        foto("g_vestibulo");
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.idle();
        foto("h_reglas");
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.idle();
        foto("x_mazo");
    }

    @Test
    public void letraGrande() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        miTurno();
        foto("k_letra130");
        JuegoPantalla juego = JuegoVistaArnes.paginador(abierta.get()).juego();
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        foto("k_letra130_vestibulo");
    }

    private void otroTamano(String s) throws Exception {
        JuegoMesa m = miTurno();
        foto("j_" + s + "_mi_turno");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        foto("j_" + s + "_signo");
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        foto("j_" + s + "_su_turno");
        mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,5", false, 1, "0101", "3,1,2,4", false, 1);
        foto("j_" + s + "_muchas_cartas");
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        foto("j_" + s + "_ronda_ganada");
        limpiar();
        JuegoBanco.ponerChill(app, true);
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        foto("j_" + s + "_vestibulo");
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.idle();
        foto("j_" + s + "_reglas");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapa() throws Exception { otroTamano("tapa360x400"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void pequeno() throws Exception { otroTamano("360x640"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisado() throws Exception { otroTamano("apaisado914x411"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w800dp-h1280dp-320dpi")
    public void tableta() throws Exception { otroTamano("tableta800x1280"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w1280dp-h800dp-320dpi")
    public void tabletaApaisada() throws Exception { otroTamano("tableta1280x800"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception { otroTamano("fold750x832"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void foldGirado() throws Exception { otroTamano("fold832x750"); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void foldLetraGrande() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        otroTamano("letra130_fold750x832");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapaLetraGrande() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        otroTamano("letra130_tapa360x400");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisadoLetraGrande() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        otroTamano("letra130_apaisado914x411");
    }
}
