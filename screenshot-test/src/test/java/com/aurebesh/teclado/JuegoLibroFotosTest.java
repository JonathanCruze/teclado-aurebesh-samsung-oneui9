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
 * Capturas de la mesa en pantallas grandes (el plegable desplegado en sus dos giros y dos tabletas) en los estados que
 * hay que mirar, y las de los demas tamanos, que no deben cambiar: se comparan con las de antes pixel a pixel.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLibroFotosTest {

    private static final int H = JuegoPartida.HUMANO, R = JuegoPartida.RIVAL;
    private static final String MANO = "p3,n2,d4,p5", SUYA = "p1,p2,n2,p4";

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        RuntimeEnvironment.setFontScale(1f);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private JuegoMesa mesa(String tema, boolean chill, String mia, String usada, String suya, String usadaSuya, boolean plantado, int g0, int g1) {
        cerrar();
        JuegoBanco.borrarTodo(app);
        JuegoBanco.ponerChill(app, chill);
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(MANO, usada, mia, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado(SUYA, usadaSuya, suya, plantado);
        h.ganadas = g0;
        r.ganadas = g1;
        assertNotNull(JuegoMedidasArnes.estado(app, chill ? 10 : 25, JuegoPartida.FASE_DECIDIR, H, false, g0 + g1 + 1, JuegoPartida.NADIE, h, r));
        if (chill) {
            // Una partida sin apuesta: la preparada, sin la suya
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putBoolean("libre", true).apply();
        } else {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();     // el libro es suyo
        }
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertTrue(juego.mesa.partida().esperaHumano());
        assertEquals(chill, juego.mesa.libre);
        return juego.mesa;
    }

    private void foto(String nombre) throws Exception {
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), nombre + ".png");
    }

    private JuegoMesa media(String tema, boolean chill) { return mesa(tema, chill, "7,4,6", "0000", "9,8", "0100", false, 1, 1); }

    private void fin(JuegoMesa m) {
        m.cartas[0].performClick();
        for (int i = 0; i < 100 && m.partida().ganadorRonda() == JuegoPartida.NADIE; i++) JuegoVistaArnes.pasar(100);
        JuegoVistaArnes.pasar(900);
    }

    private void serie(String t) throws Exception {
        for (String tema : new String[]{Themes.ESTELAR.id, Themes.NOCHE.id}) {
            String s = "_" + t + "_" + tema;
            JuegoMesa m = media(tema, false);
            foto("B_a_turno" + s);
            m.cartas[2].performClick();
            JuegoVistaArnes.idle();
            assertTrue(m.eligiendoSigno());
            foto("B_c_signo" + s);
            mesa(tema, false, "9,5", "0000", "10,9", "1010", true, 0, 2);
            foto("B_b_plantado" + s);
            m = mesa(tema, false, "7,4,6", "0000", "10,8", "0100", true, 1, 1);
            fin(m);
            assertTrue(m.cartelVisible());
            foto("B_d_fin_ronda" + s);
            m = mesa(tema, false, "1,2,1,3,2,1,4,2", "0000", "1,3,2,2,3,1,4", "0100", true, 0, 1);
            fin(m);
            assertEquals(9, m.partida().enMesa(H));
            foto("B_e_llena" + s);
            mesa(tema, false, "9,7,7", "0100", "8,4,5", "0000", false, 2, 1);
            foto("B_f_mas_de_20" + s);
            m = mesa(tema, false, "9,8", "0000", "10,8", "0100", true, 2, 2);
            fin(m);
            assertTrue(m.partida().terminada());
            foto("B_i_fin_partida" + s);
            m = media(tema, true);
            foto("B_g_zen" + s);
            m = mesa(tema, true, "7,4,6", "0000", "10,8", "0100", true, 1, 1);
            fin(m);
            foto("B_g_zen_ronda_ganada" + s);
            RuntimeEnvironment.setFontScale(1.3f);
            media(tema, false);
            foto("B_h_letra130" + s);
            RuntimeEnvironment.setFontScale(1f);
        }
        JuegoMesa m = mesa(Themes.NOCHE.id, true, "1,2,1,3,2,1,4,2", "0000", "1,3,2,2,3,1,4", "0100", true, 0, 1);
        fin(m);
        foto("B_e_llena_sin_cartel_" + t + "_chill");
    }

    @Test
    public void vertical() throws Exception { serie("750x832"); }

    @Test
    @Config(qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void girado() throws Exception { serie("832x750"); }

    private void corta(String t) throws Exception {
        JuegoMesa m = media(Themes.ESTELAR.id, false);
        foto("B_a_turno_" + t + "_estelar");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        foto("B_c_signo_" + t + "_estelar");
        m = mesa(Themes.NOCHE.id, false, "7,4,6", "0000", "10,8", "0100", true, 1, 1);
        foto("B_a_turno_" + t + "_noche");
        fin(m);
        foto("B_d_fin_ronda_" + t + "_noche");
        m = mesa(Themes.NOCHE.id, true, "7,4,6", "0000", "10,8", "0100", true, 1, 1);
        foto("B_g_zen_" + t);
    }

    @Test @Config(qualifiers = "es-rMX-w800dp-h1280dp-320dpi")
    public void tableta() throws Exception { corta("800x1280"); }

    @Test @Config(qualifiers = "es-rMX-w1280dp-h800dp-320dpi")
    public void tabletaGirada() throws Exception { corta("1280x800"); }

    /** Lo mismo con el sitio que podrian quitar las barras del sistema, en aleman y con la letra grande: donde mas aprieta. */
    @Test @Config(qualifiers = "de-rDE-w750dp-h760dp-420dpi")
    public void prietaVertical() throws Exception { prieta("750x760"); }

    @Test @Config(qualifiers = "de-rDE-w832dp-h680dp-420dpi")
    public void prietaGirada() throws Exception { prieta("832x680"); }

    @Test @Config(qualifiers = "de-rDE-w640dp-h620dp-420dpi")
    public void prietaPequena() throws Exception { prieta("640x620"); }

    private void prieta(String t) throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        JuegoMesa m = mesa(Themes.ESTELAR.id, false, "9,7,7", "0100", "10,8", "0100", true, 2, 1);
        foto("Z_mas_" + t + "_de130");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        foto("Z_signo_" + t + "_de130");
        m = mesa(Themes.ESTELAR.id, false, "9,8", "0000", "10,9", "0100", true, 2, 2);
        fin(m);
        foto("Z_fin_" + t + "_de130");
    }

    // ------------------------------------------------------------------ lo que no cambia

    private void igual(String t) throws Exception {
        JuegoMesa m = media(Themes.ESTELAR.id, false);
        foto("I_a_" + t);
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        foto("I_c_" + t);
        m = mesa(Themes.NOCHE.id, false, "7,4,6", "0000", "10,8", "0100", true, 1, 1);
        foto("I_b_" + t);
        fin(m);
        foto("I_d_" + t);
        m = mesa(Themes.NOCHE.id, false, "9,8", "0000", "10,8", "0100", true, 2, 2);
        fin(m);
        foto("I_fin_" + t);
        media(Themes.NOCHE.id, true);
        foto("I_g_" + t);
        RuntimeEnvironment.setFontScale(1.3f);
        m = mesa(Themes.ESTELAR.id, false, "9,7,7", "0100", "8,4,5", "0000", false, 2, 1);
        foto("I_f130_" + t);
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        foto("I_c130_" + t);
    }

    @Test @Config(qualifiers = "es-rMX-w411dp-h914dp-420dpi")
    public void igual411x914() throws Exception { igual("411x914"); }

    @Test @Config(qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void igual411x960() throws Exception { igual("411x960"); }

    @Test @Config(qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void igual360x640() throws Exception { igual("360x640"); }

    @Test @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void igual360x400() throws Exception { igual("360x400"); }

    @Test @Config(qualifiers = "es-rMX-w914dp-h411dp-land-420dpi")
    public void igual914x411() throws Exception { igual("914x411"); }
}
