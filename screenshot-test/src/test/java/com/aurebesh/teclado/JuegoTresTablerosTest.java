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
 * Los tres tableros juntos: que cada uno lleva su pareja de disposicion y acabado en cada tamano (Classic, franjas y cristal;
 * Vintage, rejillas y retro; Zensational, rejillas y lo minimo con los colores del tema), que el modo zen lleva siempre la
 * suya, y las capturas de los tres en los mismos estados, con nombres {@code <tablero>_<estado>_<ancho>x<alto>_<tema>.png}. Van a la
 * carpeta de la propiedad fotos.dir; sin ella, a la de siempre.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoTresTablerosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private Application app;
    private String tema = "estelar";
    private boolean zen;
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
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), nombre + ".png");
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
        if (zen) {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putInt("creditos", 100).putBoolean("libre", true).commit();
            JuegoBanco.ponerChill(app, true);
        }
        JuegoPantalla juego = abrir(tema);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        return juego.mesa;
    }


    private static final String[] NOMBRE = {"classic", "vintage", "zensational"};

    private JuegoMesa miTurno() {
        return mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "7,6", false, 1, "0100", "9,3", false, 0);
    }

    // ------------------------------------------------------------------ la pareja de cada uno

    /** Como van puestas las cartas de ese panel: en una fila o en una rejilla de tres columnas. */
    private static boolean enFila(JuegoTablero p) { return p.rectHueco(3).top == p.rectHueco(0).top; }

    @Test
    public void cadaTableroLlevaSuDisposicionYSuAcabadoEnCadaTamano() {
        // Donde hay sitio para las franjas y donde no (alli los tres comparten la disposicion que ya habia)
        String[] grandes = {"w411dp-h960dp", "w411dp-h914dp", "w360dp-h640dp", "w750dp-h832dp", "w832dp-h750dp", "w800dp-h1280dp", "w1280dp-h800dp"};
        String[] chicas = {"w360dp-h400dp", "w914dp-h411dp"};
        for (int g = 0; g < 2; g++) for (String q : g == 0 ? grandes : chicas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
            android.graphics.Rect[] sitio = new android.graphics.Rect[JuegoBanco.TABLEROS];
            for (tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) for (int z = 0; z < 2; z++) {
                zen = z == 1;
                String d = q + " " + NOMBRE[tablero] + (zen ? " con el modo zen" : "");
                JuegoMesa m = miTurno();
                JuegoCristal k = m.k();
                boolean franjas = tablero == JuegoBanco.TABLERO_CLASICO && g == 0 && !zen;
                assertEquals(d + ": franjas", franjas, m.deFrente());
                for (int j = 0; j < 2; j++) {
                    assertEquals(d + ": el panel " + j + ", franja", franjas, m.panel[j].franja());
                    assertEquals(d + ": sus cartas, en fila", franjas, enFila(m.panel[j]));
                    assertEquals(d + ": sus casillas", franjas ? JuegoTablero.FILA : JuegoPartida.MESA_MAX, m.panel[j].huecos());
                }
                if (zen) {
                    assertEquals(d, JuegoBanco.TABLERO_ZEN, m.tablero);
                    assertTrue(d + ": en brasas", k.calma && k.minimo && k.retro == null);
                    continue;
                }
                assertEquals(d, tablero, m.tablero);
                assertEquals(d + ": acabado", tablero == JuegoBanco.TABLERO_VINTAGE ? JuegoCristal.ACABADO_RETRO
                        : tablero == JuegoBanco.TABLERO_ZEN ? JuegoCristal.ACABADO_MINIMO : JuegoCristal.ACABADO_CRISTAL, k.acabado);
                assertEquals(d + ": retro", tablero == JuegoBanco.TABLERO_VINTAGE, k.retro != null);
                assertEquals(d + ": minimo", tablero == JuegoBanco.TABLERO_ZEN, k.minimo);
                assertTrue(d + ": las brasas son solo del modo zen", !k.calma);
                sitio[tablero] = JuegoMedidasArnes.enPantalla(m.panel[JuegoPartida.HUMANO]);
            }
            assertEquals(q + ": las dos rejillas, en el mismo sitio", sitio[JuegoBanco.TABLERO_VINTAGE], sitio[JuegoBanco.TABLERO_ZEN]);
            if (g == 1) assertEquals(q + ": aqui los tres van igual", sitio[JuegoBanco.TABLERO_VINTAGE], sitio[JuegoBanco.TABLERO_CLASICO]);
        }
        zen = false;
    }

    // ------------------------------------------------------------------ capturas

    private String cola() {
        android.content.res.Configuration g = app.getResources().getConfiguration();
        return "_" + g.screenWidthDp + "x" + g.screenHeightDp + "_" + tema;
    }

    private void turnos(String... temas) throws Exception {
        for (String t : temas) for (tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            tema = t;
            miTurno();
            foto(NOMBRE[tablero] + "_mi_turno" + cola());
        }
    }

    private void completas(String... temas) throws Exception {
        turnos(temas);
        for (String t : temas) for (tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            tema = t;
            String n = NOMBRE[tablero];
            JuegoMesa m = miTurno();
            m.cartas[2].performClick();
            JuegoVistaArnes.pasar(400);
            assertTrue(m.eligiendoSigno());
            foto(n + "_hoja_de_signo" + cola());
            mesa(JuegoPartida.FASE_DECIDIR, H, 3, H, "p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,8", false, 1, "0101", "3,1,2,p1,1,4,n1", true, 1);
            foto(n + "_mesa_llena" + cola());
            m = mesa(JuegoPartida.FASE_DECIDIR, H, 2, H, "p3,n2,d4,p5", "0000", "9,8", false, 1, "1010", "10,7", true, 0);
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(1300);
            assertTrue(m.cartelVisible());
            foto(n + "_ronda_ganada" + cola());
            mesa(JuegoPartida.FASE_ROBAR, JuegoPartida.RIVAL, 2, H, "p3,n2,d4,p5", "1000", "7,3,p3", false, 1, "0100", "9,3", false, 0);
            foto(n + "_su_turno" + cola());
            m = mesa(JuegoPartida.FASE_RONDA, H, 2, JuegoPartida.RIVAL, "p3,n2,d4,p5", "0000", "10,9,5", false, 1, "0100", "9,8", false, 1);
            assertTrue(m.cartelVisible());
            foto(n + "_ronda_perdida" + cola());
            m = mesa(JuegoPartida.FASE_DECIDIR, H, 4, H, "p3,n2,d4,p5", "0000", "9,8", false, 2, "1010", "10,7", true, 1);
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(1300);
            assertTrue(m.partida().terminada());
            foto(n + "_partida_ganada" + cola());
        }
        tema = Themes.ESTELAR.id;
        zen = true;
        for (tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) miTurno();
        foto("modo_zen_mi_turno" + cola());
        zen = false;
        for (String t : temas) {
            tema = t;
            limpiar();
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 700).putInt("tableros", 2).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();
            JuegoPantalla juego = abrir(t);
            juego.mostrar(JuegoPantalla.TIENDA);
            JuegoVistaArnes.disponer(abierta.get());
            foto("tienda_uno_en_uso" + cola());
            juego.tienda.filaTablero[JuegoBanco.TABLERO_ZEN].performClick();
            JuegoVistaArnes.pasar(400);
            assertEquals(JuegoBanco.TABLERO_ZEN, juego.tienda.hojaTablero());
            foto("tienda_hoja_de_compra" + cola());
        }
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void telefono() throws Exception { completas(Themes.ESTELAR.id, Themes.NOCHE.id); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception { completas(Themes.ESTELAR.id, Themes.NOCHE.id); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void foldGirado() throws Exception { turnos(Themes.NOCHE.id); }

    /** El Vintage, que sigue al tema, en los ocho. */
    @Test @Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void elVintageEnLosOchoTemas() throws Exception {
        tablero = JuegoBanco.TABLERO_VINTAGE;
        for (Themes.Theme t : Themes.ALL) {
            tema = t.id;
            miTurno();
            foto("vintage_mi_turno" + cola());
        }
    }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapa() throws Exception { turnos(Themes.NOCHE.id); }

    @Test @Config(sdk = 35, qualifiers = "es-rMX-w914dp-h411dp-420dpi")
    public void apaisado() throws Exception { turnos(Themes.NOCHE.id); }
}
