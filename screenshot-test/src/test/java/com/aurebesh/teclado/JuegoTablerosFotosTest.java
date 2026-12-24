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
 * Capturas de los tableros: la mesa Zensational en partidas con apuesta (mi turno, turno del oponente, hoja de signo, fin de
 * ronda y de partida) en varios tamanos y temas, y la seccion de tableros de la tienda con su hoja de compra. Van a la
 * carpeta de la propiedad fotos.dir; sin ella, a la de siempre. Lo que tienen que cumplir se comprueba en JuegoTablerosTest.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoTablerosFotosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private Application app;
    private String tema = "estelar", pre = "";
    private int tablero = JuegoBanco.TABLERO_ZEN;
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
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), pre + nombre + ".png");
    }

    private JuegoMesa mesa(int fase, int turno, int ronda, int ultima, String mano, String usada, String mesaH, boolean plantadoH, int ganadasH,
                           String usadaR, String mesaR, boolean plantadoR, int ganadasR) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(mano, usada, mesaH, plantadoH);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", usadaR, mesaR, plantadoR);
        h.ganadas = ganadasH;
        r.ganadas = ganadasR;
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, 5, fase, turno, false, ronda, ultima, h, r));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        JuegoPantalla juego = abrir(tema);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        return juego.mesa;
    }


    /** La mesa en los estados que mas se miran, con ese tema. */
    private void estados(String nombre, String t) throws Exception {
        tema = t;
        pre = nombre + "_" + t + "_";
        JuegoMesa m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
        assertEquals(tablero, m.tablero);
        foto("1_mi_turno");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertTrue(m.eligiendoSigno());
        foto("3_signo");
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        foto("2_su_turno");
        mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,8", false, 1, "0101", "3,1,2,4", true, 1);
        foto("6_muchas_cartas");
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.cartelVisible());
        foto("4_ronda_ganada");
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 4, H, "p3,n2,d4,p5", "0000", "9,8", false, 2, "1010", "10,7", true, 1);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.partida().terminada());
        foto("5_partida_ganada");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void telefono() throws Exception {
        for (Themes.Theme t : Themes.ALL) estados("mesa_411x960", t.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapa() throws Exception {
        estados("mesa_360x400", Themes.ESTELAR.id);
        estados("mesa_360x400", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisado() throws Exception {
        estados("mesa_914x411", Themes.ESTELAR.id);
        estados("mesa_914x411", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception {
        estados("mesa_750x832", Themes.ESTELAR.id);
        estados("mesa_750x832", Themes.NOCHE.id);
    }

    // ------------------------------------------------------------------ la tienda

    /** La tienda con ese saldo, esos tableros comprados (bits) y ese puesto. */
    private JuegoTienda tienda(String t, int creditos, int tableros, int puesto, boolean zen) {
        limpiar();
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", creditos).putInt("tableros", tableros).putInt("tablero", puesto).commit();
        if (zen) JuegoBanco.ponerChill(app, true);
        JuegoPantalla juego = abrir(t);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(abierta.get());
        return juego.tienda;
    }

    private void tiendas(String t) throws Exception {
        pre = "tienda_" + abierto() + "_" + t + "_";
        tienda(t, 460, 0, 0, false);
        foto("1_de_fabrica");                            // el Vintage alcanza; el Zensational, no
        JuegoTienda s = tienda(t, 700, 2, JuegoBanco.TABLERO_VINTAGE, false);
        foto("2_los_tres_estados");
        s.filaTablero[JuegoBanco.TABLERO_ZEN].performClick();
        JuegoVistaArnes.pasar(400);
        assertEquals(JuegoBanco.TABLERO_ZEN, s.hojaTablero());
        foto("3_hoja");
        s.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(JuegoBanco.TABLERO_ZEN, JuegoBanco.tablero(app));
        foto("4_comprado");
        s = tienda(t, 130, 0, 0, false);
        s.filaTablero[JuegoBanco.TABLERO_VINTAGE].performClick();
        JuegoVistaArnes.pasar(400);
        foto("5_no_alcanza");
    }

    private String abierto() {
        android.content.res.Configuration g = app.getResources().getConfiguration();
        return g.screenWidthDp + "x" + g.screenHeightDp + (g.fontScale > 1.01f ? "_letra130" : "");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void tiendaTelefono() throws Exception {
        for (Themes.Theme t : Themes.ALL) tiendas(t.id);
        pre = "tienda_411x960_";
        tienda(Themes.ESTELAR.id, 700, 2, JuegoBanco.TABLERO_VINTAGE, true);
        foto("zen");
        JuegoTienda s = tienda(Themes.ESTELAR.id, 700, 2, JuegoBanco.TABLERO_VINTAGE, true);
        s.filaTablero[JuegoBanco.TABLERO_ZEN].performClick();
        JuegoVistaArnes.pasar(400);
        foto("zen_hoja");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void tiendaPequena() throws Exception {
        tiendas(Themes.ESTELAR.id);
        RuntimeEnvironment.setFontScale(1.3f);
        tiendas(Themes.ESTELAR.id);
    }

    @Test @Config(sdk = 35, qualifiers = "de-w360dp-h640dp-420dpi")
    public void tiendaPequenaAleman() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        pre = "tienda_360x640_letra130_aleman_";
        JuegoTienda s = tienda(Themes.NOCHE.id, 700, 2, JuegoBanco.TABLERO_VINTAGE, false);
        foto("2_los_tres_estados");
        s.filaTablero[JuegoBanco.TABLERO_ZEN].performClick();
        JuegoVistaArnes.pasar(400);
        foto("3_hoja");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void tiendaFold() throws Exception {
        tiendas(Themes.ESTELAR.id);
        tiendas(Themes.NOCHE.id);
    }

    /** La tarjeta de las reglas que habla de la tienda, con su parrafo de los tableros. */
    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void reglas() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        limpiar();
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.disponer(abierta.get());
        android.view.View tarjeta = (android.view.View) JuegoVistaArnes.conTexto(juego, app.getString(R.string.juego_reglas_6_t)).getParent();
        for (android.view.View v = tarjeta; v != null; v = (android.view.View) v.getParent()) {
            if (!(v.getParent() instanceof android.widget.ScrollView)) continue;
            ((android.widget.ScrollView) v.getParent()).scrollTo(0, tarjeta.getTop() - 40);
            break;
        }
        pre = "";
        foto("reglas_360x640_letra130");
    }
}
