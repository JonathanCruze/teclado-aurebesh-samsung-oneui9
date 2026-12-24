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
 * Las capturas del Vintage Board que se ensenan, pocas y con nombre fijo ({@code <estado>_<ancho>x<alto>_<tema>.png}): la mesa en
 * los tamanos que cuentan, la tienda con su miniatura y el panel del jugador ampliado al doble. Van a la carpeta de la propiedad
 * fotos.dir; sin ella, a la de siempre. El recorrido entero lo saca JuegoVintageFotosTest.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoNaveFotosTest {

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
        JuegoRetro.variante = JuegoRetro.TEMA;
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
        android.content.res.Configuration g = app.getResources().getConfiguration();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), pre + nombre + "_" + g.screenWidthDp + "x" + g.screenHeightDp + "_" + tema + ".png");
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

    private JuegoMesa miTurno() {
        return mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
    }

    private void mesaLlena() {
        mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,8", false, 1, "0101", "3,1,2,p1,1,4,n1", true, 1);
    }

    private void rondaGanada() {
        JuegoMesa m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.cartelVisible());
    }

    @Test
    public void telefono() throws Exception {
        tema = Themes.NOCHE.id;
        JuegoMesa m = miTurno();
        foto("mi_turno");
        android.graphics.Rect panel = JuegoMedidasArnes.enPantalla(m.panel[H]);
        panel.inset(-Math.round(6 * m.ui().dp), -Math.round(6 * m.ui().dp));
        JuegoMedidasArnes.recortar(JuegoVistaArnes.foto(abierta.get()), panel, 2, "detalle_panel.png");
        m.cartas[2].performClick();
        JuegoVistaArnes.pasar(400);
        assertTrue(m.eligiendoSigno());
        foto("hoja_de_signo");
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        foto("su_turno");
        mesaLlena();
        foto("mesa_llena");
        rondaGanada();
        foto("ronda_ganada");
        m = mesa(JuegoPartida.FASE_RONDA, H, 2, EL, "p3,n2,d4,p5", "0000", "10,9,5", false, 1, "0100", "9,8", false, 1);
        assertTrue(m.cartelVisible());
        foto("ronda_perdida");
        m = mesa(JuegoPartida.FASE_DECIDIR, H, 4, H, "p3,n2,d4,p5", "0000", "9,8", false, 2, "1010", "10,7", true, 1);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertTrue(m.partida().terminada());
        foto("partida_ganada");
        tema = Themes.ESTELAR.id;
        miTurno();
        foto("mi_turno");
        rondaGanada();
        foto("ronda_ganada");
        tema = Themes.CONTRASTE.id;
        miTurno();
        foto("mi_turno");
    }

    @Test
    public void tienda() throws Exception {
        tema = Themes.NOCHE.id;
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 700).putInt("tableros", 2).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(abierta.get()).mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(abierta.get());
        foto("tienda");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception {
        tema = Themes.NOCHE.id;
        miTurno();
        foto("mi_turno");
        mesaLlena();
        foto("mesa_llena");
        rondaGanada();
        foto("ronda_ganada");
        tema = Themes.ESTELAR.id;
        miTurno();
        foto("mi_turno");
    }

    private void soloMiTurno() throws Exception {
        tema = Themes.NOCHE.id;
        miTurno();
        foto("mi_turno");
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void foldGirado() throws Exception { soloMiTurno(); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapa() throws Exception { soloMiTurno(); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisado() throws Exception { soloMiTurno(); }

    private void tamano(int w, int h) { RuntimeEnvironment.setQualifiers("es-rMX-w" + w + "dp-h" + h + "dp-420dpi"); }

    /** Las dos maneras de seguir al tema, cada una en su carpeta (tema y luces): los ocho temas y los tamanos que cuentan. */
    private void temas(int variante, String carpeta) throws Exception {
        JuegoRetro.variante = variante;
        pre = carpeta + "/";
        for (Themes.Theme t : Themes.ALL) {
            tema = t.id;
            tamano(411, 960);
            miTurno();
            foto("mi_turno");
            rondaGanada();
            foto("ronda_ganada");
            if (t == Themes.NOCHE || t == Themes.ARENA) {
                mesaLlena();
                foto("mesa_llena");
            }
            if (t == Themes.NOCHE || t == Themes.SITH || t == Themes.ESTELAR || t == Themes.ARENA) {
                tamano(750, 832);
                miTurno();
                foto("mi_turno");
            }
        }
        tema = Themes.NOCHE.id;
        tamano(411, 960);
        mesa(JuegoPartida.FASE_ROBAR, EL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
        foto("su_turno");
        tamano(360, 400);
        miTurno();
        foto("mi_turno");
    }

    @Test
    public void temasConLaMesaDelTema() throws Exception { temas(JuegoRetro.TEMA, "tema"); }

    @Test
    public void temasConSoloLasLuces() throws Exception { temas(JuegoRetro.LUCES, "luces"); }
}
