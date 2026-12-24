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
 * Capturas del Vintage Board: todo el recorrido de una partida (mi turno, turno del oponente, plantado, 20, mas de 20, hoja de
 * signo, fin de ronda ganada, perdida y empatada, y fin de partida) en los tamanos y temas que cuentan. Van a la carpeta de
 * la propiedad fotos.dir; sin ella, a la de siempre. Lo que tienen que cumplir se comprueba en JuegoVintageTest.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoVintageFotosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private Application app;
    private String tema = "estelar", pre = "";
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
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        assertEquals(JuegoBanco.TABLERO_VINTAGE, juego.mesa.tablero);
        return juego.mesa;
    }

    /** Lo que se mira primero, con ese tema: mi turno, el suyo, la rejilla casi llena y la ronda ganada. */
    private void basicas(String nombre, String t) throws Exception {
        tema = t;
        pre = nombre + "_" + t + "_";
        mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
        foto("01_mi_turno");
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        foto("02_su_turno");
        mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,8", false, 1, "0101", "3,1,2,4", true, 1);
        foto("03_muchas_cartas_y_plantado");
        JuegoMesa m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
        foto("04_pista_de_20");
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.cartelVisible());
        foto("05_ronda_ganada");
    }

    /** Y todo lo demas. */
    private void recorrido(String nombre, String t) throws Exception {
        basicas(nombre, t);
        mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8,5", false, 1, "0100", "10,p2,8", true, 0);
        foto("06_mas_de_20_y_veinte");
        JuegoMesa m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertTrue(m.eligiendoSigno());
        foto("07_signo");
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "9,8", true, 1, "0100", "9,3", false, 0);
        foto("08_me_plante");
        m = mesa(JuegoPartida.FASE_RONDA, H, 2, EL, "p3,n2,d4,p5", "0000", "10,9,5", false, 1, "0100", "9,8", false, 1);
        assertTrue(m.cartelVisible());
        foto("09_ronda_perdida");
        m = mesa(JuegoPartida.FASE_RONDA, H, 2, JuegoPartida.NADIE, "p3,n2,d4,p5", "0000", "10,8", true, 1, "0100", "9,9", true, 0);
        assertTrue(m.cartelVisible());
        assertEquals(app.getString(R.string.juego_ronda_empate), m.cartelTitulo.getText().toString());
        foto("10_empate");
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 4, H, "p3,n2,d4,p5", "0000", "9,8", false, 2, "1010", "10,7", true, 1);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.partida().terminada());
        foto("11_partida_ganada");
    }

    @Test
    public void telefono() throws Exception {
        for (Themes.Theme t : Themes.ALL) {
            if (t == Themes.ESTELAR || t == Themes.NOCHE || t == Themes.CONTRASTE) recorrido("411x960", t.id);
            else basicas("411x960", t.id);
        }
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
    public void telefonoMasBajo() throws Exception {
        basicas("411x914", Themes.ESTELAR.id);
        basicas("411x914", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void pequeno() throws Exception {
        recorrido("360x640", Themes.ESTELAR.id);
        basicas("360x640", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapa() throws Exception {
        recorrido("360x400", Themes.ESTELAR.id);
        recorrido("360x400", Themes.NOCHE.id);
        basicas("360x400", Themes.CONTRASTE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisado() throws Exception {
        recorrido("914x411", Themes.ESTELAR.id);
        basicas("914x411", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception {
        recorrido("750x832", Themes.ESTELAR.id);
        recorrido("750x832", Themes.NOCHE.id);
        basicas("750x832", Themes.CONTRASTE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void foldGirado() throws Exception {
        recorrido("832x750", Themes.ESTELAR.id);
        basicas("832x750", Themes.NOCHE.id);
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w1280dp-h800dp-320dpi")
    public void tableta() throws Exception {
        basicas("1280x800", Themes.ESTELAR.id);
        basicas("1280x800", Themes.NOCHE.id);
    }

    /** Con la letra al 130 %, donde mas aprieta. */
    @Test
    public void letraGrande() throws Exception {
        for (String q : new String[]{"w411dp-h960dp", "w360dp-h640dp", "w360dp-h400dp", "w914dp-h411dp", "w750dp-h832dp"}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
            RuntimeEnvironment.setFontScale(1.3f);
            recorrido(q.replace("w", "").replace("dp", "").replace("-h", "x") + "_letra130", Themes.ESTELAR.id);
        }
    }

    /** Y en ingles y en aleman, donde los rotulos cambian de ancho. */
    @Test
    public void otrosIdiomas() throws Exception {
        for (String idioma : new String[]{"en-rUS", "de-rDE"}) for (String q : new String[]{"w411dp-h960dp", "w360dp-h400dp", "w750dp-h832dp"}) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + q + "-420dpi");
            recorrido(q.replace("w", "").replace("dp", "").replace("-h", "x") + "_" + idioma.substring(0, 2), Themes.NOCHE.id);
        }
    }
}
