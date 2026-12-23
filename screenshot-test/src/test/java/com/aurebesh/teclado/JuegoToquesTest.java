package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Toques de dedo de verdad sobre la mesa: bajar y subir en un punto de la ventana, que llegan a lo que haya en ese
 * punto en ese momento (no {@code performClick()} sobre una vista, que acierta siempre). Lo que se comprueba es lo
 * que pasa con el SEGUNDO toque de un toque doble cuando el primero cambia lo que hay bajo el dedo: la hoja de signo
 * sale donde estaba la carta doble, el cartel de fin de ronda o de partida sale donde estaban los botones de jugar
 * y, al elegir signo, la mano y los botones vuelven a estar bajo la hoja. En los tres casos la mesa no atiende el
 * toque que empieza antes de {@link JuegoMesa#GUARDA_MS}: nadie juega una carta, se planta o cierra un cartel sin
 * haberlo elegido. Y, de paso, lo que ensenan los paneles mientras se espera el reparto de la ronda siguiente.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoToquesTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    /** Lo que tarda en bajar el dedo por segunda vez en un toque doble, en ms, desde que subio la primera. */
    private static final long DOBLE_MS = 120;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;
    private JuegoPantalla juego;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        ShadowChoreographer.setPaused(false);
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

    private MainActivity act() { return abierta.get(); }

    /** Abre la mesa con la partida que haya guardada. */
    private JuegoMesa mesaGuardada() {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, Themes.NOCHE.id).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(act());
        juego = JuegoVistaArnes.alJuego(act());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act());
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    /**
     * Una partida puesta a mano en la que le toca decidir al jugador: su mano (y cuales ha gastado), lo que hay en
     * la mesa de cada uno, si el oponente esta plantado y las rondas que llevan.
     */
    private JuegoMesa turnoDelJugador(String mano, String usada, String mesaJugador, String mesaRival, boolean rivalPlantado, int ganadasJugador, int ganadasRival) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(mano, usada, mesaJugador, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", mesaRival, rivalPlantado);
        h.ganadas = ganadasJugador;
        r.ganadas = ganadasRival;
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false,
                1 + ganadasJugador + ganadasRival, JuegoPartida.NADIE, h, r));
        return mesaGuardada();
    }

    /** Hace que la proxima carta que robe el jugador en la partida guardada sea de ese valor. */
    private void proximoRobo(int valor) throws Exception {
        JSONObject o = new JSONObject(JuegoBanco.partidaEnCurso(app).guardar());
        JSONObject jug = o.getJSONArray("jugadores").getJSONObject(H);
        int robadas = 0;
        for (int i = 0; i < jug.getJSONArray("origen").length(); i++) if (jug.getJSONArray("origen").getString(i).length() == 0) robadas++;
        char[] mazo = jug.getString("mazo").toCharArray();
        char busca = (char) ('0' + valor % 10);
        int donde = -1;
        for (int i = robadas; i < mazo.length && donde < 0; i++) if (mazo[i] == busca) donde = i;
        assertTrue("queda un " + valor + " en el mazo", donde >= 0);
        mazo[donde] = mazo[robadas];
        mazo[robadas] = busca;
        jug.put("mazo", new String(mazo));
        JuegoPartida q = JuegoPartida.recuperar(o.toString());
        assertNotNull(q);
        JuegoBanco.guardarPartida(app, q);
    }

    private static boolean dentro(View v, float x, float y) {
        return JuegoVistaArnes.visible(v) && JuegoMedidasArnes.enPantalla(v).contains(Math.round(x), Math.round(y));
    }

    // ================================================================== la carta doble y su hoja de signo

    @Test
    public void unToqueDobleSobreUnaCartaDobleAbreLaHojaPeroNoEligeElSigno() {
        // El telefono en vertical (dos altos), la tapa, apaisado, y el plegable desplegado en sus dos posturas
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w914dp-h411dp-land-420dpi", "w750dp-h832dp-port-420dpi",
                "w832dp-h750dp-land-420dpi"};
        String[] manos = {"d4,p3,n2,p5", "p3,d4,n2,p5", "p3,n2,d4,p5", "p3,n2,p5,d4"};
        int casos = 0, sobreOpcion = 0;
        for (String pantalla : pantallas) for (int hueco = 0; hueco < 4; hueco++) for (float parte : new float[]{0.35f, 0.5f, 0.7f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = turnoDelJugador(manos[hueco], "0000", "7", "9", false, 0, 0);
            JuegoPartida p = m.partida();
            String caso = pantalla + ", carta doble en el hueco " + hueco + ", tocada al " + Math.round(parte * 100) + " % de su alto";
            assertTrue(caso, p.mano(H, hueco).eligeSigno() && p.esperaHumano());
            Rect carta = JuegoMedidasArnes.enPantalla(m.cartas[hueco]);
            float x = carta.exactCenterX(), y = carta.top + carta.height() * parte;
            JuegoVistaArnes.tocarDosVeces(act(), x, y, DOBLE_MS);
            JuegoVistaArnes.disponer(act());
            casos++;
            // El segundo toque cae donde ahora esta la hoja, que sale en el sitio de la mano: muchas veces, justo en una opcion o en "Cancelar"
            if (dentro(m.signoMas, x, y) || dentro(m.signoMenos, x, y) || dentro(m.signoCancelar, x, y)) sobreOpcion++;
            assertFalse(caso + ": la carta doble se ha jugado sola, con el signo que toco segun su hueco (total " + p.total(H) + ")", p.usada(H, hueco));
            assertEquals(caso + ": el total no cambia", 7, p.total(H));
            assertEquals(caso, 1, p.enMesa(H));
            assertTrue(caso + ": la hoja sigue abierta, esperando la eleccion", m.eligiendoSigno() && m.signo.getVisibility() == View.VISIBLE);
            assertTrue(caso + ": sigue siendo el turno del jugador", p.esperaHumano());
            if (parte != 0.5f) continue;
            // Pasada la guarda, la hoja atiende al primer toque: restar deja en 3
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act(), m.signoMenos, 0.5f, 0.3f);
            assertTrue(caso + ": pasada la guarda, la opcion elegida se juega", p.usada(H, hueco));
            assertEquals(caso, 3, p.total(H));
            assertFalse(m.eligiendoSigno());
        }
        System.out.println("TOQUES carta doble: " + casos + " toques dobles, " + sobreOpcion + " con el segundo toque sobre una opcion o sobre Cancelar");
        assertTrue("la prueba prueba algo: el segundo toque cae sobre una opcion en " + sobreOpcion + " de " + casos + " casos", sobreOpcion >= casos / 2);
    }

    @Test
    public void unToqueDobleSobreUnaOpcionDeSignoJuegaLaCartaYNadaMas() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w320dp-h568dp-port-xhdpi", "w914dp-h411dp-land-420dpi",
                "w750dp-h832dp-port-420dpi"};
        int casos = 0, sobreBoton = 0, sobreCarta = 0;
        for (String pantalla : pantallas) for (int cual = 0; cual < 2; cual++) for (float parte : new float[]{0.3f, 0.6f, 0.85f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "7", "9", false, 0, 0);
            JuegoPartida p = m.partida();
            String caso = pantalla + ", opcion de " + (cual == 0 ? "sumar" : "restar") + " tocada al " + Math.round(parte * 100) + " % de su alto";
            JuegoVistaArnes.tocar(act(), m.cartas[2], 0.5f, 0.5f);
            JuegoVistaArnes.disponer(act());
            assertTrue(caso, m.eligiendoSigno());
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act());
            Rect opcion = JuegoMedidasArnes.enPantalla(cual == 0 ? m.signoMas : m.signoMenos);
            float x = opcion.exactCenterX(), y = opcion.top + opcion.height() * parte;
            JuegoVistaArnes.tocarDosVeces(act(), x, y, DOBLE_MS);
            JuegoVistaArnes.disponer(act());
            casos++;
            // Cerrada la hoja, bajo el dedo vuelven a estar la mano y los botones de jugar
            if (dentro(m.terminar, x, y) || dentro(m.plantar, x, y)) sobreBoton++;
            for (int i = 0; i < 4; i++) if (i != 2 && dentro(m.cartas[i], x, y)) sobreCarta++;
            assertTrue(caso + ": la carta se juega con el signo elegido", p.usada(H, 2));
            assertEquals(caso, cual == 0 ? 11 : 3, p.total(H));
            assertEquals(caso + ": una sola carta", 2, p.enMesa(H));
            assertFalse(caso + ": el segundo toque ha caido en «Plantarse», que vuelve a estar debajo: plantado con " + p.total(H), p.plantado(H));
            assertTrue(caso + ": el segundo toque ha caido en «Terminar turno», que vuelve a estar debajo: el turno ha pasado", p.esperaHumano());
            for (int i = 0; i < 4; i++) assertEquals(caso + ": ninguna otra carta gastada", i == 2, p.usada(H, i));
            if (parte != 0.85f) continue;
            // Pasada la guarda, los botones atienden al primer toque
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act(), m.terminar, 0.5f, 0.5f);
            assertFalse(caso + ": pasada la guarda, «Terminar turno» termina el turno", p.esperaHumano());
        }
        System.out.println("TOQUES opcion de signo: " + casos + " toques dobles, " + sobreBoton + " con el segundo toque sobre un boton de jugar y " + sobreCarta + " sobre otra carta de mano");
        assertTrue("la prueba prueba algo: el segundo toque cae sobre «Plantarse» o «Terminar turno» en " + sobreBoton + " casos", sobreBoton >= 6);
    }

    @Test
    public void unToqueDobleEnCancelarCierraLaHojaYNoJuegaLoQueHayDebajo() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w320dp-h568dp-port-xhdpi"};
        int sobreCarta = 0;
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            // La doble, en el primer hueco: bajo "Cancelar" (arriba a la derecha de la hoja) queda una carta que se juega con un toque
            JuegoMesa m = turnoDelJugador("d4,p3,n2,p5", "0000", "7", "9", false, 0, 0);
            JuegoPartida p = m.partida();
            JuegoVistaArnes.tocar(act(), m.cartas[0], 0.5f, 0.5f);
            JuegoVistaArnes.disponer(act());
            assertTrue(pantalla, m.eligiendoSigno());
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act());
            Rect cancelar = JuegoMedidasArnes.enPantalla(m.signoCancelar);
            float x = cancelar.exactCenterX(), y = cancelar.exactCenterY();
            JuegoVistaArnes.tocarDosVeces(act(), x, y, DOBLE_MS);
            JuegoVistaArnes.disponer(act());
            for (int i = 1; i < 4; i++) if (dentro(m.cartas[i], x, y)) sobreCarta++;
            assertFalse(pantalla + ": «Cancelar» cierra la hoja", m.eligiendoSigno());
            assertEquals(pantalla + ": y no se juega nada: el segundo toque no llega a la carta de debajo", 1, p.enMesa(H));
            for (int i = 0; i < 4; i++) assertFalse(pantalla + ": carta " + i + " sin gastar", p.usada(H, i));
            assertEquals(7, p.total(H));
        }
        System.out.println("TOQUES cancelar: el segundo toque cae sobre una carta de mano en " + sobreCarta + " de " + pantallas.length + " pantallas");
    }

    // ================================================================== el cartel de fin de ronda y de partida

    @Test
    public void unToqueDobleEnTerminarTurnoNoCierraElCartelDeFinDeRonda() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w384dp-h800dp-port-420dpi", "w360dp-h400dp-port-420dpi"};
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            // Con 23 y el turno: terminar el turno es pasarse y perder la ronda
            JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "9,7,7", "8,4", false, 0, 0);
            JuegoPartida p = m.partida();
            Rect boton = JuegoMedidasArnes.enPantalla(m.terminar);
            float x = boton.exactCenterX(), y = boton.exactCenterY();
            JuegoVistaArnes.tocarDosVeces(act(), x, y, DOBLE_MS);
            JuegoVistaArnes.disponer(act());
            assertEquals(pantalla + ": la ronda acaba (se paso)", JuegoPartida.FASE_RONDA, p.fase());
            assertEquals(1, p.rondasGanadas(EL));
            assertTrue(pantalla + ": la prueba prueba algo: el boton del cartel sale justo donde se toco «Terminar turno»", JuegoMedidasArnes.enPantalla(m.cartelBoton).contains(Math.round(x), Math.round(y)));
            assertTrue(pantalla + ": el segundo toque no cierra el cartel: sigue a la vista para leerlo", m.cartelVisible());
            assertEquals(app.getString(R.string.juego_ronda_perdida), m.cartelTitulo.getText().toString());
            JuegoVistaArnes.pasar(JuegoMesa.PAUSA_RONDA + 300);
            assertTrue(pantalla + ": y la ronda siguiente no se reparte sola", m.cartelVisible() && p.ronda() == 1 && p.fase() == JuegoPartida.FASE_RONDA);
            // Pasada la guarda, el boton atiende al primer toque
            JuegoVistaArnes.tocar(act(), x, y);
            assertFalse(pantalla + ": pasada la guarda, «Siguiente ronda» cierra el cartel", m.cartelVisible());
            JuegoVistaArnes.hastaJugador(m);
            assertEquals(2, p.ronda());
        }
    }

    @Test
    public void unToqueDobleEnPlantarseNoCierraElCartelDeFinDePartida() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi"};
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            // El oponente, plantado con 17; el jugador, a una ronda de ganar, se planta con 18 y gana la partida. (Es una
            // partida guardada con las reglas de antes: ahora la ronda se acaba sola en cuanto se supera a un plantado.)
            JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "10,8", "9,8", true, 2, 0);
            JuegoPartida p = m.partida();
            assertTrue(pantalla + ": por delante del plantado, «Plantarse» esta encendido", m.plantar.isEnabled());
            Rect boton = JuegoMedidasArnes.enPantalla(m.plantar);
            float x = boton.exactCenterX(), y = boton.exactCenterY();
            JuegoVistaArnes.tocarDosVeces(act(), x, y, DOBLE_MS);
            JuegoVistaArnes.disponer(act());
            assertTrue(pantalla + ": la partida acaba", p.terminada() && p.ganador() == H);
            assertTrue(pantalla + ": la prueba prueba algo: «Continuar» sale justo donde se toco «Plantarse»", JuegoMedidasArnes.enPantalla(m.cartelBoton).contains(Math.round(x), Math.round(y)));
            assertEquals(pantalla + ": el segundo toque no se lleva al vestibulo sin haber visto el resultado", JuegoPantalla.MESA, juego.pantalla());
            assertTrue(juego.mesa == m && m.cartelVisible());
            assertEquals(app.getString(R.string.juego_fin_ganada), m.cartelTitulo.getText().toString());
            assertEquals("con los creditos ganados a la vista", View.VISIBLE, m.cartelCreditos.getVisibility());
            assertTrue(m.cartelCreditos.getText().toString().startsWith(app.getString(R.string.juego_cambio_mas, 25)));
            // Pasada la guarda, «Continuar» lleva al vestibulo
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act(), x, y);
            assertEquals(pantalla, JuegoPantalla.VESTIBULO, juego.pantalla());
        }
    }

    /**
     * Sin toque doble: con el oponente plantado, quien va pidiendo cartas con «Terminar turno» recibe el cartel
     * solo, justo donde va a dar el toque siguiente (la carta que lo pasa de 20 llega tras la pausa del robo).
     */
    @Test
    public void elCartelQueSaleSoloNoAtiendeElToqueQueYaVenia() throws Exception {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi"};
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            // 16 propios, sin cartas de mano que jueguen, y el oponente plantado con 19; el siguiente robo es un 10
            limpiar();
            JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,p2,p4,p5", "1111", "9,7", false);
            JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,9", true);
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE, h, r));
            proximoRobo(10);
            JuegoMesa m = mesaGuardada();
            JuegoPartida p = m.partida();
            Rect boton = JuegoMedidasArnes.enPantalla(m.terminar);
            float x = boton.exactCenterX(), y = boton.exactCenterY();
            ShadowChoreographer.setPaused(true);         // los fotogramas, parados: el tiempo que pasa es el que se pide
            try {
                long sube = JuegoVistaArnes.tocar(act(), x, y) + JuegoVistaArnes.TOQUE_MS;
                assertFalse(pantalla + ": aun no hay cartel: el robo llega tras su pausa", m.cartelVisible());
                ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMesa.PAUSA_ROBO));
                assertEquals(pantalla + ": llega el 10", 26, p.total(H));
                assertTrue(pantalla + ": y el cartel sale solo", m.cartelVisible());
                long sale = SystemClock.uptimeMillis();
                assertEquals(pantalla + ": a los " + JuegoMesa.PAUSA_ROBO + " ms de terminar el turno", sube + JuegoMesa.PAUSA_ROBO, sale);
                JuegoVistaArnes.disponer(act());
                assertTrue(pantalla + ": la prueba prueba algo: su boton queda donde estaba «Terminar turno»", JuegoMedidasArnes.enPantalla(m.cartelBoton).contains(Math.round(x), Math.round(y)));
                ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(sale + 150 - SystemClock.uptimeMillis()));
                long baja = JuegoVistaArnes.tocar(act(), x, y);
                assertEquals(pantalla + ": el toque siguiente baja 150 ms despues de salir el cartel", sale + 150, baja);
                assertTrue(pantalla + ": y no lo cierra", m.cartelVisible());
            } finally {
                ShadowChoreographer.setPaused(false);
            }
            // Pasada la guarda, si
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act(), x, y);
            assertFalse(pantalla + ": pasada la guarda, el cartel se cierra al tocar su boton", m.cartelVisible());
        }
    }

    /** La guarda mide desde que el dedo BAJA: justo antes de cumplirse no atiende y justo al cumplirse si. */
    @Test
    public void laGuardaDuraLoQueDiceYSeMideDesdeQueSaleElCartel() {
        assertTrue("entre 350 y 450 ms: mas que un toque doble, menos de lo que se tarda en leer y contestar", JuegoMesa.GUARDA_MS >= 350 && JuegoMesa.GUARDA_MS <= 450);
        for (long espera : new long[]{JuegoMesa.GUARDA_MS - 1, JuegoMesa.GUARDA_MS}) {
            JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "9,7,7", "8,4", false, 0, 0);
            ShadowChoreographer.setPaused(true);
            try {
                long sube = JuegoVistaArnes.tocar(act(), m.terminar, 0.5f, 0.5f) + JuegoVistaArnes.TOQUE_MS;
                assertTrue(m.cartelVisible());
                JuegoVistaArnes.disponer(act());
                // El cartel sale al darse el clic, con el dedo ya arriba
                long sale = sube;
                ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(sale + espera - SystemClock.uptimeMillis()));
                long baja = JuegoVistaArnes.tocar(act(), m.cartelBoton, 0.5f, 0.5f);
                assertEquals(sale + espera, baja);
                assertEquals("un toque que baja " + espera + " ms despues de salir el cartel", espera < JuegoMesa.GUARDA_MS, m.cartelVisible());
            } finally {
                ShadowChoreographer.setPaused(false);
            }
        }
    }

    /**
     * La guarda es para el dedo, que es a quien le sale algo debajo. Quien activa un boton con un lector de pantalla
     * o con teclado no toca en ningun punto: su clic se atiende en el acto.
     */
    @Test
    public void laGuardaNoRetrasaAQuienNoTocaLaPantalla() {
        JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "9,7,7", "8,4", false, 0, 0);
        m.terminar.performClick();
        assertTrue(m.cartelVisible());
        m.cartelBoton.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null);
        JuegoVistaArnes.idle();
        assertFalse("el clic de un lector de pantalla cierra el cartel sin esperar", m.cartelVisible());

        m = turnoDelJugador("p3,n2,d4,p5", "0000", "7", "9", false, 0, 0);
        m.cartas[2].performClick();
        assertTrue(m.eligiendoSigno());
        m.signoMas.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null);
        JuegoVistaArnes.idle();
        assertTrue("y elige el signo sin esperar", m.partida().usada(H, 2) && m.partida().total(H) == 11);
    }

    // ================================================================== entre «Siguiente ronda» y el reparto

    /**
     * Pedida la ronda siguiente, el reparto tarda {@link JuegoMesa#PAUSA_RONDA}. En ese rato las cartas y los
     * totales siguen siendo los de la ronda que acabo, y los paneles lo siguen contando asi: quien se paso sigue
     * «pasado» (no «mas de 20», como si aun pudiera salvarse) y quien gano sigue marcado.
     */
    @Test
    public void pedidaLaRondaSiguienteLosPanelesSiguenContandoLaQueAcaboHastaQueSeReparte() {
        JuegoMesa m = turnoDelJugador("p3,n2,d4,p5", "0000", "9,7,7", "8,4", false, 0, 0);
        JuegoPartida p = m.partida();
        assertEquals("con 23 y el turno aun puede salvarse", app.getString(R.string.juego_marca_sobre), m.panel[H].marca());
        m.terminar.performClick();                       // se pasa: pierde la ronda
        assertTrue(m.cartelVisible());
        String pasado = app.getString(R.string.juego_marca_pasado_tu), gana = app.getString(R.string.juego_marca_gana);
        assertEquals(pasado, m.panel[H].marca());
        assertEquals(gana, m.panel[EL].marca());
        assertTrue(m.panel[EL].ganador() && m.panel[EL].delante() && !m.panel[H].ganador());
        String suyo = m.panel[EL].getContentDescription().toString(), mio = m.panel[H].getContentDescription().toString();
        assertTrue("con la ronda acabada no «va por delante»: la gano (" + suyo + ")", suyo.contains(app.getString(R.string.juego_a11y_gano)) && !suyo.contains(app.getString(R.string.juego_a11y_delante)));

        m.cartelBoton.performClick();                    // «Siguiente ronda»: el cartel se quita y el reparto espera su pausa
        assertFalse(m.cartelVisible());
        assertEquals("aun no se ha repartido", JuegoPartida.FASE_RONDA, p.fase());
        assertEquals(1, p.ronda());
        assertEquals("los totales siguen siendo los de la ronda que acabo", 23, m.panel[H].total());
        assertEquals("quien se paso sigue pasado, no «" + app.getString(R.string.juego_marca_sobre) + "»", pasado, m.panel[H].marca());
        assertEquals(JuegoTablero.PASADO, m.panel[H].marcaTipo());
        assertEquals("quien gano sigue marcado", gana, m.panel[EL].marca());
        assertTrue("con su anillo y su destello", m.panel[EL].ganador() && m.panel[EL].delante());
        assertFalse(m.panel[H].ganador() || m.panel[H].delante() || m.panel[H].activo() || m.panel[EL].activo());
        assertEquals("y sus descripciones no cambian", suyo, m.panel[EL].getContentDescription().toString());
        assertEquals(mio, m.panel[H].getContentDescription().toString());
        assertFalse("nadie puede jugar mientras tanto", m.terminar.isEnabled() || m.plantar.isEnabled());

        ShadowChoreographer.setPaused(true);             // los fotogramas, parados: pasa solo el tiempo que se pide
        try {
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMesa.PAUSA_RONDA - 20));
            assertEquals("hasta el reparto, igual", pasado, m.panel[H].marca());
            assertTrue(m.panel[EL].ganador());
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(40));   // se reparte la ronda nueva: todo a cero
        } finally {
            ShadowChoreographer.setPaused(false);
        }
        assertEquals(2, p.ronda());
        assertEquals(0, m.panel[H].total());
        assertEquals("", m.panel[H].marca());
        assertEquals("", m.panel[EL].marca());
        assertFalse(m.panel[EL].ganador() || m.panel[EL].delante());
    }
}
