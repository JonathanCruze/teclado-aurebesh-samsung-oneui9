package com.aurebesh.teclado;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.View;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Los arreglos del repaso del modo chill: a oscuras, tocar donde estaba el marcador solo despierta; el segundo toque
 * de uno doble no cae en lo que aparece al cambiar de modo o dejar la partida; quien juega sin el dedo tambien
 * mantiene despierta la mesa (y a oscuras su primera activacion, sea de lo que sea, solo la despierta); y la cadena de
 * partidas no se corta al acabar una.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoChillArreglosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() throws Exception {
        app = (Application) RuntimeEnvironment.getApplication();
        escalaDeAnimacion(1f);
        limpiar();
    }

    @After
    public void tearDown() throws Exception {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        JuegoSonido.liberar();
        RuntimeEnvironment.setFontScale(1f);
        escalaDeAnimacion(1f);
    }

    private static void escalaDeAnimacion(float escala) throws Exception {
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(3);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private MainActivity abrir(String tema) {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        return abierta.get();
    }

    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(abierta.get()).juego(); }

    /** La mesa de la partida guardada (mano +3, -2, ±4, +5; el jugador roba 7, 4, 6 y el oponente 9, 8), con el turno del jugador. */
    private JuegoMesa mesaPreparada(String tema) {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        assertNotNull(juego.mesa);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        return juego.mesa;
    }

    /** Una partida sin apuesta empezada desde el vestibulo, con el turno del jugador. */
    private JuegoMesa mesaLibre(String tema) {
        JuegoBanco.ponerChill(app, true);
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertNotNull(juego.jugar);
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(a);
        assertNotNull(juego.mesa);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        return juego.mesa;
    }

    private static void dormir(JuegoMesa m) {
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS + 2000);
        assertTrue(m.dormida());
        assertEquals(1f, m.sueno(), 0f);
    }

    /** La mesa con el jugador a un +3 de ganar la partida (con esa apuesta). */
    private JuegoMesa aPuntoDeGanar(boolean chill, int apuesta) {
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "9,8", false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,7", true);
        h.ganadas = 2;
        assertNotNull(JuegoMedidasArnes.estado(app, apuesta, JuegoPartida.FASE_DECIDIR, H, false, 3, EL, h, r));
        JuegoBanco.ponerChill(app, chill);
        MainActivity a = abrir(Themes.NOCHE.id);
        JuegoVistaArnes.alJuego(a).mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        return juego().mesa;
    }

    @Test
    public void aOscurasTocarDondeEstabaElMarcadorSoloDespiertaLaMesa() {
        JuegoMesa m = mesaLibre(Themes.ESTELAR.id);
        MainActivity a = abierta.get();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        dormir(m);
        JuegoVistaArnes.tocar(a, pg.marcador(), 0.5f, 0.5f);
        JuegoVistaArnes.pasar(800);
        assertEquals("sigue en el juego", JuegoPaginador.JUEGO, pg.pagina());
        assertFalse(m.dormida());
        assertEquals(1f, pg.marcador().getAlpha(), 0f);
        // Despierta, el marcador vuelve a llevar a la pagina principal
        JuegoVistaArnes.tocar(a, pg.marcador(), 0.5f, 0.5f);
        JuegoVistaArnes.pasar(800);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertTrue("y desde ella se vuelve", pg.marcador().isClickable());
    }

    @Test
    public void elSegundoToqueNoCaeEnLoQueAparece() {
        for (String pantalla : new String[]{"w411dp-h914dp-port", "w750dp-h832dp-port", "w832dp-h750dp-land"}) {
            for (float fy : new float[]{0.2f, 0.5f, 0.8f}) {
                limpiar();
                RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla + "-420dpi");
                String donde = pantalla + ", a " + fy + " de la fila: ";
                MainActivity a = abrir(Themes.NOCHE.id);
                JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
                aLaVista(juego.filaChill);
                JuegoVistaArnes.tocarDosVeces(a, juego.filaChill, 0.5f, fy, 120);
                assertTrue(donde + "el modo queda encendido", juego.chill());
                assertEquals(donde + "no se abre nada", JuegoPantalla.VESTIBULO, juego.pantalla());
                assertFalse(donde + "ni se enciende su sonido", JuegoBanco.sonido(app));

                JuegoVistaArnes.pasar(1000);
                juego.jugar.performClick();
                JuegoVistaArnes.disponer(a);
                assertTrue(juego.atras());
                JuegoVistaArnes.disponer(a);
                JuegoVistaArnes.pasar(1000);
                aLaVista(juego.abandonar);
                JuegoVistaArnes.tocarDosVeces(a, juego.abandonar, 0.5f, fy, 120);
                assertFalse(donde + "dejar la partida no empieza otra", JuegoBanco.enJuego(app));
                assertEquals(donde, JuegoPantalla.VESTIBULO, juego.pantalla());
            }
        }
    }

    private void aLaVista(View v) {
        v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);
        JuegoVistaArnes.idle();
    }

    @Test
    public void quienJuegaSinElDedoTambienLaMantieneDespierta() {
        JuegoMesa m = mesaLibre(Themes.NOCHE.id);
        // Una accion cada 14 s, como las que dan un teclado, un interruptor o la voz (no pasan por el tacto)
        for (int i = 0; i < 12; i++) {
            m = juego().mesa;
            if (m.partida().esperaHumano()) m.terminar.performClick();
            JuegoVistaArnes.pasar(14000);
            assertTrue("jugada " + i + ": " + juego().mesa.sueno(), juego().mesa.sueno() < 0.01f);
        }
        // Y a oscuras, la primera solo la despierta, como el dedo: no se juega a ciegas
        limpiar();
        m = mesaLibre(Themes.NOCHE.id);
        int enMesa = m.partida().enMesa(H);
        dormir(m);
        m.terminar.performClick();
        assertFalse(m.dormida());
        assertEquals(0f, m.sueno(), 0f);
        assertTrue("no se ha jugado nada", m.partida().esperaHumano());
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals("la siguiente ya juega", enMesa + 1, m.partida().enMesa(H));
        dormir(m);
        m.cartas[0].performClick();
        assertFalse(m.dormida());
        assertFalse("la carta sigue en la mano", m.partida().usada(H, 0));
        // La eleccion de signo, igual
        for (int i = 0; i < m.cartas.length; i++) {
            if (!m.partida().mano(H, i).eligeSigno()) continue;
            m.cartas[i].performClick();
            dormir(m);
            m.signoMas.performClick();
            assertFalse(m.dormida());
            assertTrue(m.eligiendoSigno());
        }
    }

    @Test
    public void acabadaLaPartidaLasReglasSeQuitanTambienSinCartel() {
        for (boolean chill : new boolean[]{false, true}) {
            limpiar();
            JuegoMesa m = aPuntoDeGanar(chill, 25);
            assertEquals(View.VISIBLE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(700);
            assertTrue(m.partida().terminada());
            if (chill) assertTrue("la mesa pide disponerse", m.isLayoutRequested() || m.acceso[JuegoAcceso.REGLAS].getVisibility() == View.GONE);
            JuegoVistaArnes.disponer(abierta.get());
            assertEquals("chill=" + chill, View.GONE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
        }
    }

    @Test
    public void girarRecienAcabadaLaPartidaNoCortaLaCadena() {
        JuegoMesa m = aPuntoDeGanar(true, 25);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(700);
        assertTrue(m.partida().terminada());
        int creditos = JuegoBanco.creditos(app);
        Bundle guardado = new Bundle();
        abierta.saveInstanceState(guardado);
        cerrar();
        abierta = Robolectric.buildActivity(MainActivity.class).setup(guardado);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_PAUSA_PARTIDA * 2);
        assertEquals(JuegoPantalla.MESA, juego().pantalla());
        assertTrue(juego().mesa.libre);
        assertTrue(JuegoBanco.libre(app));
        assertEquals(creditos, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.ganadas(app));
    }

    @Test
    public void elAvisoDelAhorroDeBateriaNoMueveNadaConLaMesaDormida() {
        JuegoMesa m = mesaLibre(Themes.NOCHE.id);
        dormir(m);
        app.sendBroadcast(new Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.pasar(3000);
        assertTrue(m.dormida());
        assertFalse(m.goteando());
        JuegoVistaArnes.tocar(abierta.get(), m.tanteo, 0.5f, 0.5f);
        assertTrue("y al despertar vuelve a moverse", m.goteando());
        app.sendBroadcast(new Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.idle();
        assertTrue(m.goteando());
    }

    @Test
    public void unaPartidaSinApuestaAcabadaConElModoApagadoNoEnsenaElSaldoComoPerdida() {
        for (boolean libre : new boolean[]{false, true}) {
            limpiar();
            JuegoMesa m = aPuntoDeGanar(false, 5);
            if (libre) {
                // La misma mesa, pero sin apuesta: se cambia la partida guardada por una empezada en modo chill
                String guardada = m.partida().guardar();
                cerrar();
                JuegoBanco.borrarTodo(app);
                assertNotNull(JuegoBanco.empezarLibre(app, new Random(3)));
                app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("partida", guardada).commit();
                MainActivity a = abrir(Themes.NOCHE.id);
                JuegoVistaArnes.alJuego(a).mostrar(JuegoPantalla.MESA);
                JuegoVistaArnes.disponer(a);
                m = juego().mesa;
                assertTrue(m.libre && !m.chill);
            }
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(700);
            assertTrue(m.cartelVisible());
            assertEquals(app.getString(R.string.juego_fin_ganada), m.cartelTitulo.getText().toString());
            assertEquals("libre=" + libre, Integer.toHexString(libre ? m.k().tenue : m.k().acento), Integer.toHexString(m.cartelCreditos.getCurrentTextColor()));
        }
    }

    @Test
    public void lasCartasApagadasSeDistinguenEnSuPaleta() {
        JuegoMesa m = mesaPreparadaEnChill();
        MainActivity a = abierta.get();
        double[] viva = new double[4];
        Bitmap b = JuegoVistaArnes.foto(a);
        for (int i = 0; i < 4; i++) viva[i] = cifra(b, m.cartas[i]);
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1000);
        b = JuegoVistaArnes.foto(a);
        for (int i = 1; i < 4; i++) {
            assertTrue(m.cartas[i].apagada());
            double c = cifra(b, m.cartas[i]);
            System.out.println("MEDIDA carta apagada " + i + ": " + c + ":1 (viva, " + viva[i] + ")");
            assertTrue("carta apagada " + i + ": " + c + ":1", c >= 3.0);
            assertTrue("y se nota que esta apagada: " + c + " frente a " + viva[i], c < viva[i] * 0.75);
        }
    }

    @Test
    public void aOscurasElMarcadorActivadoSinElDedoTambienSoloDespierta() {
        JuegoMesa m = mesaLibre(Themes.ESTELAR.id);
        JuegoPaginador pg = JuegoVistaArnes.paginador(abierta.get());
        dormir(m);
        // Una tecla, un interruptor o la voz activan la vista que tiene el foco: no caen a lo que haya debajo
        assertTrue("el marcador atiende tambien a oscuras",
                pg.marcador().performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null));
        JuegoVistaArnes.pasar(800);
        assertEquals("sigue en el juego", JuegoPaginador.JUEGO, pg.pagina());
        assertFalse(m.dormida());
        assertEquals(0f, m.sueno(), 0f);
        assertEquals(1f, pg.marcador().getAlpha(), 0f);
        // Despierta, la activacion siguiente ya cambia de pagina
        assertTrue(pg.marcador().performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null));
        JuegoVistaArnes.pasar(800);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
    }

    @Test
    public void aOscurasLosDemasControlesDeLaMesaTampocoActuanACiegas() {
        JuegoMesa m = mesaPreparadaEnChill();
        // El sonido
        boolean sonido = JuegoBanco.sonido(app);
        dormir(m);
        m.acceso[JuegoAcceso.SONIDO].performClick();
        assertFalse(m.dormida());
        assertEquals(0f, m.sueno(), 0f);
        assertEquals("el sonido no ha cambiado", sonido, JuegoBanco.sonido(app));
        m.acceso[JuegoAcceso.SONIDO].performClick();
        assertEquals("despierta, lo cambia", !sonido, JuegoBanco.sonido(app));
        // Las reglas
        dormir(m);
        m.acceso[JuegoAcceso.REGLAS].performClick();
        assertFalse(m.dormida());
        assertEquals("sigue en la mesa", JuegoPantalla.MESA, juego().pantalla());
        // Abandonar (una partida con apuesta seguida en modo chill lo ensena)
        dormir(m);
        m.abandonar.performClick();
        assertFalse(m.dormida());
        assertTrue("no ha salido el aviso", org.robolectric.shadows.ShadowDialog.getLatestDialog() == null
                || !org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing());
        // "Cancelar" en la hoja de signo de la carta doble
        m.cartas[2].performClick();
        assertTrue(m.eligiendoSigno());
        dormir(m);
        m.signoCancelar.performClick();
        assertFalse(m.dormida());
        assertTrue("la hoja sigue abierta", m.eligiendoSigno());
        m.signoCancelar.performClick();
        assertFalse("despierta, la cierra", m.eligiendoSigno());
        assertTrue("y no se ha jugado nada", m.partida().esperaHumano());
        assertFalse(m.partida().usada(H, 2));
    }

    private JuegoMesa mesaPreparadaEnChill() {
        JuegoBanco.ponerChill(app, true);
        return mesaPreparada(Themes.NOCHE.id);
    }

    private static double cifra(Bitmap b, JuegoCartaView v) {
        RectF r = v.rectCarta();
        RectF z = new RectF(r.left + r.width() * 0.15f, r.top + r.height() * 0.28f, r.right - r.width() * 0.15f, r.top + r.height() * 0.58f);
        return JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(v, z)).contraste;
    }
}
