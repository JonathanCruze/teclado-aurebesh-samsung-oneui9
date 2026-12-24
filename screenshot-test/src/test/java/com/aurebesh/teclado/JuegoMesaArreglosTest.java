package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.Layout;
import android.view.View;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Los arreglos de la revision de la mesa, cada uno con lo que tiene que cumplir: con mas de 20 el boton grande dice
 * lo que hace; el segundo toque de un toque doble no atraviesa un cambio de pantalla; los accesos a las reglas y al
 * sonido estan tambien con los paneles uno junto al otro; mientras llega la carta del turno no se le dice a nadie que
 * espere su turno; "Abandonar" cabe entero en 360 dp con la letra grande; las reglas abiertas desde la mesa vuelven a
 * ella tambien tras girar o plegar; y los textos del cartel y de las reglas.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoMesaArreglosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final String[] IDIOMAS = {"es-rMX", "en-rUS", "de-rDE"};
    /** Las pantallas con los paneles uno junto al otro: el plegable desplegado en sus dos posturas y otro mas ancho, el telefono apaisado y la tapa. */
    private static final String[] JUNTOS = {"w750dp-h832dp-port-420dpi", "w832dp-h750dp-land-420dpi", "w840dp-h700dp-land-420dpi", "w914dp-h411dp-land-420dpi",
            "w960dp-h411dp-land-420dpi", "w360dp-h400dp-port-420dpi"};

    private Application app;
    private ActivityController<MainActivity> abierta;
    private JuegoPantalla juego;
    private String tema = Themes.NOCHE.id;
    /** El tablero de las partidas de la prueba; los paneles juntos de una pantalla grande (el libro) son del vintage. */
    private int tablero = JuegoBanco.TABLERO_CLASICO;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        RuntimeEnvironment.setFontScale(1f);
        ShadowChoreographer.setPaused(false);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        if (tablero != JuegoBanco.TABLERO_CLASICO) app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        JuegoPantalla.azarFijo = new Random(3);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private MainActivity act() { return abierta.get(); }

    private float dp() { return act().getResources().getDisplayMetrics().density; }

    /** Abre la mesa con la partida que haya guardada. */
    private JuegoMesa mesaGuardada() {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(act());
        juego = JuegoVistaArnes.alJuego(act());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act());
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    /** Una partida puesta a mano: quien tiene el turno (el jugador, ya con su carta; el oponente, por robar), las mesas y las rondas. */
    private JuegoMesa estado(int apuesta, int fase, int turno, String mesaJugador, String mesaRival, boolean rivalPlantado, int ganadasJugador, int ganadasRival) {
        limpiar();
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", mesaJugador, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", mesaRival, rivalPlantado);
        h.ganadas = ganadasJugador;
        r.ganadas = ganadasRival;
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, apuesta, fase, turno, false,
                1 + ganadasJugador + ganadasRival, JuegoPartida.NADIE, h, r));
        return mesaGuardada();
    }

    private JuegoMesa turnoDelJugador(String mesaJugador, String mesaRival, boolean rivalPlantado) {
        return estado(25, JuegoPartida.FASE_DECIDIR, H, mesaJugador, mesaRival, rivalPlantado, 0, 0);
    }

    /** El texto en ese idioma, sea cual sea el de la pantalla de ahora. */
    private String texto(int res) { return act().getString(res); }

    private static Context en(Context c, String idioma) {
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(new Locale(idioma));
        return c.createConfigurationContext(cfg);
    }

    /** El rotulo cabe entero en su vista: una sola linea, sin recortar. */
    private static void entero(String donde, TextView t) {
        Layout l = t.getLayout();
        assertNotNull(donde, l);
        assertEquals(donde + ": «" + t.getText() + "» en una linea", 1, l.getLineCount());
        float sitio = t.getWidth() - t.getTotalPaddingLeft() - t.getTotalPaddingRight();
        assertTrue(donde + ": «" + t.getText() + "» cabe (" + l.getLineWidth(0) + " en " + sitio + ")", l.getLineWidth(0) <= sitio + 0.5f);
        assertEquals(donde + ": sin puntos suspensivos", 0, l.getEllipsisCount(0));
    }

    // ================================================================== M1) con mas de 20, el boton dice lo que hace

    /**
     * Con mas de 20 y el turno (queda una carta que aun salva), terminar el turno o plantarse pierden la ronda. El
     * boton grande lo dice ("Perder la ronda") y "Plantarse", que haria lo mismo, se apaga; al volver a 20 o menos,
     * todo como siempre. El boton no cambia de sitio ni de tamano, y su rotulo cabe en los tres idiomas.
     */
    @Test
    public void conMasDeVeinteElBotonGrandeDiceQuePierdeLaRondaYPlantarseSeApaga() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w750dp-h832dp-port-420dpi", "w914dp-h411dp-land-420dpi"};
        int casos = 0;
        for (String idioma : IDIOMAS) for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = turnoDelJugador("9,7,7", "8,4,5", false);          // 23: solo la doble de 4, restando, salva
            String caso = idioma + " " + pantalla + " letra " + letra;
            JuegoPartida p = m.partida();
            assertTrue(caso, p.esperaHumano() && p.total(H) == 23);
            assertEquals(caso + ": la pastilla avisa", JuegoTablero.SOBRE, m.panel[H].estadoTipo());
            assertEquals(caso + ": el boton grande dice lo que hace", texto(R.string.juego_rendir), m.terminar.getText().toString());
            assertFalse(caso + ": no dice lo de siempre", texto(R.string.juego_terminar).equals(texto(R.string.juego_rendir)));
            assertTrue(caso + ": y se puede tocar", m.terminar.isEnabled() && m.terminar.getVisibility() == View.VISIBLE);
            assertFalse(caso + ": plantarse con mas de 20 haria lo mismo: apagado", m.plantar.isEnabled());
            entero(caso, m.terminar);
            entero(caso, m.plantar);
            Rect sitio = JuegoMedidasArnes.enPantalla(m.terminar);
            for (int i = 0; i < 4; i++) assertEquals(caso + ": las cartas de mano siguen como estaban", false, m.cartas[i].apagada());

            m.cartas[2].performClick();                  // la doble de 4...
            assertTrue(caso, m.eligiendoSigno());
            m.signoMenos.performClick();                 // ... restando: 19
            JuegoVistaArnes.disponer(act());
            assertEquals(caso, 19, p.total(H));
            assertTrue(caso + ": sigue siendo su turno", p.esperaHumano());
            assertEquals(caso + ": con 20 o menos, «Terminar turno» otra vez", texto(R.string.juego_terminar), m.terminar.getText().toString());
            assertTrue(caso + ": y «Plantarse» vuelve", m.plantar.isEnabled() && m.terminar.isEnabled());
            entero(caso, m.terminar);
            assertEquals(caso + ": el boton no cambia de sitio ni de tamano", sitio, JuegoMedidasArnes.enPantalla(m.terminar));
            casos++;
        }
        assertEquals(IDIOMAS.length * pantallas.length * 2, casos);
    }

    @Test
    public void elBotonQueDicePerderLaRondaLaPierdeYEnLosDemasTurnosDiceTerminarTurno() {
        // Un turno cualquiera
        JuegoMesa m = turnoDelJugador("9,8", "8,4,5", false);
        assertEquals(texto(R.string.juego_terminar), m.terminar.getText().toString());
        assertTrue(m.terminar.isEnabled() && m.plantar.isEnabled());
        // Con 20 justos no hay turno que decidir; con el turno del oponente, apagado y con su rotulo de siempre
        m = estado(25, JuegoPartida.FASE_ROBAR, EL, "9,7,7", "8", false, 0, 0);
        assertEquals(texto(R.string.juego_terminar), m.terminar.getText().toString());
        assertFalse(m.terminar.isEnabled() || m.plantar.isEnabled());
        // Con 23: un toque de dedo en el boton grande pierde la ronda, que es lo que dice
        m = turnoDelJugador("9,7,7", "8,4,5", false);
        assertEquals(texto(R.string.juego_rendir), m.terminar.getText().toString());
        JuegoVistaArnes.tocar(act(), m.plantar, 0.5f, 0.5f);
        assertTrue("«Plantarse», apagado, no hace nada", m.partida().esperaHumano() && !m.cartelVisible());
        JuegoVistaArnes.tocar(act(), m.terminar, 0.5f, 0.5f);
        assertTrue(m.cartelVisible());
        assertEquals(EL, m.partida().ganadorRonda());
        assertEquals(texto(R.string.juego_ronda_perdida), m.cartelTitulo.getText().toString());
        // Pedida la ronda siguiente, el boton vuelve a decir lo de siempre
        m.cartelBoton.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(texto(R.string.juego_terminar), m.terminar.getText().toString());
    }

    // ================================================================== contra un plantado, la ronda se decide sola

    /**
     * Por debajo de lo que el oponente ya tiene en la mesa (siga jugando o este plantado), plantarse seria darle la
     * ronda: "Plantarse" se apaga y un toque en el no hace nada. Con lo mismo o por delante, encendido.
     */
    @Test
    public void porDebajoDelOponentePlantarseSeApagaYConLoMismoOPorDelanteNo() {
        for (int plantado = 0; plantado < 2; plantado++) {
            String caso = plantado == 1 ? "oponente plantado" : "oponente jugando";
            JuegoMesa m = turnoDelJugador("9,3", "8,4,5", plantado == 1);     // 12 contra 17
            assertTrue(caso, m.partida().plantarsePierde());
            assertTrue(caso + ": terminar el turno sigue", m.terminar.isEnabled());
            assertEquals(caso, texto(R.string.juego_terminar), m.terminar.getText().toString());
            assertFalse(caso + ": plantarse seria darle la ronda: apagado", m.plantar.isEnabled());
            JuegoVistaArnes.tocar(act(), m.plantar, 0.5f, 0.5f);
            assertTrue(caso + ": apagado, no hace nada", m.partida().esperaHumano() && !m.cartelVisible());
            assertTrue(caso + ": con lo mismo, encendido", turnoDelJugador("9,8", "8,4,5", plantado == 1).plantar.isEnabled());
        }
        assertTrue("por delante de uno que sigue jugando", turnoDelJugador("9,9", "8,4,5", false).plantar.isEnabled());
        // al llegar a su total con una carta de mano, "Plantarse" vuelve
        JuegoMesa m = turnoDelJugador("9,5", "8,4,5", false);                 // 14 contra 17; en la mano, +3 la primera
        assertFalse(m.plantar.isEnabled());
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
        m.cartas[0].performClick();
        JuegoVistaArnes.disponer(act());
        assertEquals(17, m.partida().total(H));
        assertTrue(m.partida().esperaHumano());
        assertTrue("con 17 contra 17 ya puede plantarse", m.plantar.isEnabled());
    }

    /**
     * Si el oponente se planta con menos de lo que el jugador ya tiene en la mesa, la ronda es del jugador en el
     * acto: no le llega otra carta (que podia pasarlo) y el cartel dice quien gano a quien.
     */
    @Test
    public void siElOponenteSePlantaPorDebajoElJugadorGanaLaRondaSinQueLeLlegueOtraCarta() {
        limpiar();
        // Apuesta de 5: el aprendiz, que se planta con 18 sin mirar la mesa de enfrente. La carta siguiente del jugador es un 5
        JuegoVistaArnes.prepararPartida(app, 5, "p1,p1,p1,p1", "p1,p1,p1,p1", new int[]{10, 9, 5}, new int[]{10, 8});
        JuegoMesa m = mesaGuardada();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(19, m.partida().total(H));
        assertEquals(10, m.partida().total(EL));
        m.terminar.performClick();                       // con 19 y sin plantarse
        JuegoVistaArnes.hastaJugador(m);
        JuegoVistaArnes.disponer(act());
        assertTrue("la ronda acabo", m.cartelVisible());
        assertEquals(18, m.partida().total(EL));
        assertTrue(m.partida().plantado(EL));
        assertEquals("al jugador no le llego otra carta", 2, m.partida().enMesa(H));
        assertEquals(19, m.partida().total(H));
        assertEquals(H, m.partida().ganadorRonda());
        assertEquals(texto(R.string.juego_ronda_ganada), m.cartelTitulo.getText().toString());
        assertEquals(act().getString(R.string.juego_motivo_total_tu, 19, 18), m.cartelDetalle.getText().toString());
    }

    /**
     * Y contra un oponente ya plantado, en cuanto la carta del turno pone al jugador por delante la ronda es suya:
     * no hay boton grande que, por costumbre, le de otra carta.
     */
    @Test
    public void alSuperarAlOponentePlantadoLaRondaSeGanaSola() {
        limpiar();
        JuegoVistaArnes.prepararPartida(app, 25, "p1,p1,p1,p1", "p1,p1,p1,p1", new int[]{10, 6, 3, 10}, new int[]{10, 8});
        JuegoMesa m = mesaGuardada();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(16, m.partida().total(H));
        m.terminar.performClick();                       // el oponente llega a 18 y se planta; al jugador le llega un 3
        JuegoVistaArnes.hastaJugador(m);
        JuegoVistaArnes.disponer(act());
        assertTrue(m.partida().plantado(EL));
        assertEquals(19, m.partida().total(H));
        assertTrue("la ronda acabo sin tocar nada", m.cartelVisible());
        assertEquals(H, m.partida().ganadorRonda());
        assertEquals("y sin otra carta", 3, m.partida().enMesa(H));
        assertEquals(act().getString(R.string.juego_motivo_total_tu, 19, 18), m.cartelDetalle.getText().toString());
    }

    // ================================================================== M2) el toque doble que cambia de pantalla

    /** La partida a un paso de ganarse: el oponente plantado con 17, el jugador con 18 y dos rondas ganadas. */
    private JuegoMesa aPuntoDeGanar() {
        JuegoMesa m = estado(25, JuegoPartida.FASE_DECIDIR, H, "10,8", "9,8", true, 2, 0);
        Prefs.ui(app).edit().putInt(JuegoPantalla.UI_APUESTA, 25).apply();
        m.plantar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        JuegoVistaArnes.disponer(act());
        assertTrue(m.partida().terminada() && m.cartelVisible());
        assertEquals(texto(R.string.juego_continuar), m.cartelBoton.getText().toString());
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);     // la guarda del cartel ya paso: el primer toque es una respuesta
        return m;
    }

    private int apuestaElegida() {
        for (JuegoCifra f : juego.fichas) if (f.isSelected()) return (Integer) f.getTag();
        return -1;
    }

    /**
     * Al acabar la partida, "Continuar" pone el vestibulo donde estaba el cartel. El segundo toque de un toque doble
     * no puede ser una respuesta al vestibulo: no cambia la apuesta, no abre otra pantalla y no apaga el sonido.
     */
    @Test
    public void unToqueDobleEnContinuarAlAcabarLaPartidaNoTocaNadaDelVestibulo() {
        String[] pantallas = {"w360dp-h400dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w360dp-h780dp-port-420dpi", "w411dp-h914dp-port-420dpi", "w840dp-h700dp-land-420dpi",
                "w750dp-h832dp-port-420dpi"};
        int casos = 0, debajo = 0;
        for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) for (float parte : new float[]{0.15f, 0.5f, 0.85f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = aPuntoDeGanar();
            String caso = pantalla + " letra " + letra + " dedo al " + Math.round(parte * 100) + " %";
            Rect boton = JuegoMedidasArnes.enPantalla(m.cartelBoton);
            float x = boton.left + boton.width() * parte, y = boton.exactCenterY();
            JuegoVistaArnes.tocarDosVeces(act(), x, y, 150);
            JuegoVistaArnes.disponer(act());
            assertEquals(caso + ": el primer toque lleva al vestibulo, y el segundo no abre nada", JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(caso + ": la apuesta elegida sigue siendo la suya", 25, apuestaElegida());
            assertTrue(caso + ": el sonido sigue encendido", JuegoBanco.sonido(app) && juego.sonido.isChecked());
            // La prueba prueba algo si en ese punto del vestibulo hay algo que se toca
            for (View v : JuegoVistaArnes.todas(juego)) {
                if (v != juego && v.isClickable() && v.isEnabled() && JuegoVistaArnes.visible(v) && JuegoMedidasArnes.enPantalla(v).contains(Math.round(x), Math.round(y))) {
                    debajo++;
                    break;
                }
            }
            casos++;
        }
        assertTrue("en " + debajo + " de " + casos + " casos el segundo toque caia sobre algo del vestibulo", debajo >= 6);
        System.out.println("MEDIDA toque doble en «Continuar»: " + casos + " casos; en " + debajo + " el segundo toque caia sobre algo que se toca del vestibulo, y en ninguno hizo nada");

        // Pasada la guarda, el vestibulo atiende como siempre
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
        assertNotNull(juego.jugar);
        JuegoVistaArnes.tocar(act(), juego.jugar, 0.5f, 0.5f);
        assertEquals("un toque en «Jugar» empieza la partida", JuegoPantalla.MESA, juego.pantalla());
    }

    /** La guarda es para el dedo y para el cambio que el dedo provoca: quien no toca la pantalla no espera, y la mesa recien abierta atiende. */
    @Test
    public void laGuardaDelCambioDePantallaNoRetrasaAQuienNoTocaLaPantalla() {
        JuegoMesa m = aPuntoDeGanar();
        m.cartelBoton.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.disponer(act());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        // Sin dedo de por medio no hay toque doble que temer: el toque siguiente se atiende en el acto
        JuegoVistaArnes.tocar(act(), juego.filaReglas, 0.5f, 0.5f);
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        // Y lo que se abre con Atras (leidas las reglas un momento), tambien
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
        assertTrue(juego.atras());
        JuegoVistaArnes.disponer(act());
        JuegoVistaArnes.tocar(act(), juego.filaReglas, 0.5f, 0.5f);
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
    }

    // ================================================================== M3) los accesos, con los paneles juntos

    private static Rect cristal(JuegoAcceso a) {
        return JuegoMedidasArnes.enPantalla(a, a.rectCristal());
    }

    private static final int MI_TURNO = 0, MAS_DE_20 = 1, SU_TURNO = 2;

    private JuegoMesa enEstado(int estado) {
        if (estado == SU_TURNO) return estado(25, JuegoPartida.FASE_ROBAR, EL, "3,2,4", "10", false, 1, 2);
        return estado(25, JuegoPartida.FASE_DECIDIR, H, estado == MAS_DE_20 ? "9,7,7" : "10,8", "10,9", true, 1, 2);
    }

    /**
     * Con los paneles uno junto al otro no hay columna libre, y los accesos van donde hay sitio: en la esquina de
     * arriba a la derecha del panel del jugador (las filas del nombre y de las marcas, que ahi estan vacias) o, en la
     * tapa, a los lados de la mano. Siempre de 48 dp, dentro de la pantalla y sin pisar nada.
     */
    @Test
    public void conLosPanelesJuntosLosAccesosALasReglasYAlSonidoSiguenAManoSinPisarNada() {
        tablero = JuegoBanco.TABLERO_VINTAGE;
        int casos = 0, enElPanel = 0, juntoALaMano = 0;
        for (String pantalla : JUNTOS) for (float letra : new float[]{1f, 1.3f}) for (String idioma : IDIOMAS) for (int estado = MI_TURNO; estado <= SU_TURNO; estado++) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = enEstado(estado);
            String caso = idioma + " " + pantalla + " letra " + letra + " estado " + estado;
            float dp = dp();
            assertTrue(caso + ": paneles juntos", m.pareados());
            JuegoTablero yo = m.panel[H];
            Rect panel = JuegoMedidasArnes.enPantalla(yo), mesa = JuegoMedidasArnes.enPantalla(m);
            JuegoAcceso reglas = m.acceso[JuegoAcceso.REGLAS], sonido = m.acceso[JuegoAcceso.SONIDO];
            int lado = Math.round(48 * dp);
            for (JuegoAcceso a : m.acceso) {
                Rect r = JuegoMedidasArnes.enPantalla(a), c = cristal(a);
                assertEquals(caso + ": el acceso " + a.que() + ", a la vista", View.VISIBLE, a.getVisibility());
                assertTrue(caso + ": 48 dp para el dedo", r.width() >= lado - 1 && r.height() >= lado - 1);
                assertTrue(caso + ": dentro de la pantalla y bajo la barra: " + r, r.left >= mesa.left && r.right <= mesa.right && r.bottom <= mesa.bottom
                        && r.top >= JuegoMedidasArnes.enPantalla(m.barra).bottom);
                assertEquals(caso + ": su cristal, de 40 dp", JuegoAcceso.CRISTAL_DP * dp, c.width(), 1.5f);
                // Lo que se toca no pisa nada de lo que se toca ni el panel del oponente
                List<View> otras = new ArrayList<>(java.util.Arrays.asList((View) m.terminar, m.plantar, m.panel[EL], m.abandonar));
                for (JuegoCartaView carta : m.cartas) otras.add(carta);
                if (m.tanteo.getVisibility() == View.VISIBLE) otras.add(m.tanteo);
                for (View v : otras) assertFalse(caso + ": el acceso " + a.que() + " pisa " + v.getClass().getSimpleName(), Rect.intersects(r, JuegoMedidasArnes.enPantalla(v)));
                if (panel.contains(r)) {
                    // Dentro del panel del jugador: sin pisar nada de lo que el panel escribe o dibuja
                    List<RectF> dentro = new ArrayList<>();
                    dentro.add(yo.rectNombre());
                    dentro.add(yo.rectContador());
                    if (yo.rectEstado() != null) dentro.add(yo.rectEstado());
                    if (yo.rectTurno() != null) dentro.add(yo.rectTurno());
                    if (yo.rectDestello() != null) dentro.add(yo.rectDestello());
                    for (int i = 0; i < 3; i++) if (!yo.rectRonda(i).isEmpty()) dentro.add(yo.rectRonda(i));
                    for (int i = 0; i < yo.huecos(); i++) dentro.add(yo.rectHueco(i));
                    for (RectF z : dentro) {
                        Rect q = JuegoMedidasArnes.enPantalla(yo, z);
                        assertFalse(caso + ": el acceso " + a.que() + " (" + r + ") pisa algo del panel (" + q + ")", Rect.intersects(r, q));
                    }
                    assertTrue(caso + ": el cristal, sin tocar el borde del panel", c.top - panel.top >= 8 * dp && panel.right - c.right >= 8 * dp);
                } else {
                    assertFalse(caso + ": fuera del panel del jugador, sin pisarlo", Rect.intersects(r, panel));
                }
            }
            Rect rr = JuegoMedidasArnes.enPantalla(reglas), rs = JuegoMedidasArnes.enPantalla(sonido);
            if (m.libro()) {
                // En una pantalla grande van en columna, entre la mano y los botones
                assertEquals(caso + ": en columna", rr.left, rs.left);
                assertTrue(caso + ": las reglas encima del sonido, sin pisarse", rr.bottom <= rs.top);
            } else {
                assertEquals(caso + ": a la misma altura", rr.top, rs.top);
                assertTrue(caso + ": las reglas a la izquierda y el sonido a la derecha, sin pisarse", rr.right <= rs.left);
            }
            if (panel.contains(rr)) {
                assertTrue(caso + ": los dos en el mismo panel", panel.contains(rs));
                enElPanel++;
            } else {
                juntoALaMano++;
            }
            if (estado == MI_TURNO) assertEquals(caso, JuegoTablero.TURNO, yo.estadoTipo());
            if (estado == MAS_DE_20) assertEquals(caso, JuegoTablero.SOBRE, yo.estadoTipo());
            // Con mas de 20 el panel lleva dos pastillas (el aviso y, junto al nombre, la senal de turno): los accesos no le quitan ninguna
            if (estado == MAS_DE_20 && panel.contains(rr)) assertNotNull(caso + ": la senal de turno sigue junto al nombre", yo.rectTurno());
            casos++;
        }
        assertEquals(JUNTOS.length * 2 * IDIOMAS.length * 3, casos);
        assertTrue("en el panel " + enElPanel + ", junto a la mano " + juntoALaMano, enElPanel > 0 && juntoALaMano > 0);
        System.out.println("MEDIDA accesos con los paneles juntos: " + casos + " casos; en la esquina del panel del jugador " + enElPanel + ", a los lados de la mano " + juntoALaMano);
    }

    /**
     * Dentro del panel del jugador (con el turno y con el velo de quien no lo tiene) y junto a la mano, el "?" y el
     * altavoz se leen sobre su cristal en los ocho temas: tinta contra lo que tiene debajo, medido sobre lo pintado.
     */
    @Test
    public void conLosPanelesJuntosElDibujoDeLosAccesosSeLeeEnLosOchoTemas() {
        elDibujoDeLosAccesosSeLeeEnLosOchoTemas();               // con el clasico: en la pantalla grande, en las puntas del tanteo
        tablero = JuegoBanco.TABLERO_VINTAGE;
        elDibujoDeLosAccesosSeLeeEnLosOchoTemas();
    }

    private void elDibujoDeLosAccesosSeLeeEnLosOchoTemas() {
        double peor = 99;
        String donde = "";
        for (String pantalla : new String[]{"w750dp-h832dp-port-420dpi", "w914dp-h411dp-land-420dpi", "w360dp-h400dp-port-420dpi"}) for (Themes.Theme t : Themes.ALL) for (int estado : new int[]{MI_TURNO, SU_TURNO}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            tema = t.id;
            JuegoMesa m = enEstado(estado);
            android.graphics.Bitmap b = JuegoVistaArnes.foto(act());
            float dp = dp();
            for (JuegoAcceso a : m.acceso) {
                assertEquals(View.VISIBLE, a.getVisibility());
                Rect c = cristal(a);
                int dentro = Math.round(7 * dp);         // el cuadrado inscrito en el cristal: solo cristal y dibujo
                JuegoMedidasArnes.Medida medida = JuegoMedidasArnes.medir(b, new Rect(c.left + dentro, c.top + dentro, c.right - dentro, c.bottom - dentro));
                String caso = pantalla + " " + t.id + (estado == MI_TURNO ? " con el turno" : " sin el turno") + ", acceso " + a.que();
                assertTrue(caso + ": se pinta el dibujo (" + medida.nTinta + " px)", medida.nTinta > 20);
                assertTrue(caso + ": " + medida, medida.contraste >= 4.5);
                // Dentro del panel, solo canto y brillo (el panel ya es cristal); fuera, su ficha de cristal de siempre
                assertEquals(caso, JuegoMedidasArnes.enPantalla(m.panel[H]).contains(JuegoMedidasArnes.enPantalla(a)), a.enPanel());
                if (medida.contraste < peor) {
                    peor = medida.contraste;
                    donde = caso;
                }
            }
        }
        tema = Themes.NOCHE.id;
        System.out.println(String.format(Locale.ROOT, "MEDIDA accesos con los paneles juntos, el peor contraste del dibujo: %.2f:1 (%s)", peor, donde));
    }

    /** Con un toque de dedo: el sonido cambia y las reglas se abren y vuelven a la misma partida, en todas las pantallas de paneles juntos. */
    @Test
    public void conLosPanelesJuntosLosAccesosFuncionanConElDedo() {
        tablero = JuegoBanco.TABLERO_VINTAGE;
        for (String pantalla : JUNTOS) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = turnoDelJugador("10,8", "10,9", true);
            assertTrue(pantalla, m.pareados());
            assertTrue(JuegoBanco.sonido(app));
            JuegoVistaArnes.tocar(act(), m.acceso[JuegoAcceso.SONIDO], 0.5f, 0.5f);
            assertFalse(pantalla + ": el altavoz apaga el sonido", JuegoBanco.sonido(app) || m.acceso[JuegoAcceso.SONIDO].encendido());
            JuegoVistaArnes.tocar(act(), m.acceso[JuegoAcceso.SONIDO], 0.5f, 0.5f);
            assertTrue(pantalla + ": y lo enciende", JuegoBanco.sonido(app) && m.acceso[JuegoAcceso.SONIDO].encendido());
            String antes = m.partida().guardar();
            JuegoVistaArnes.tocar(act(), m.acceso[JuegoAcceso.REGLAS], 0.5f, 0.5f);
            assertEquals(pantalla + ": el «?» abre las reglas", JuegoPantalla.REGLAS, juego.pantalla());
            assertTrue(juego.atras());
            assertEquals(pantalla + ": y Atras vuelve a la mesa", JuegoPantalla.MESA, juego.pantalla());
            assertEquals(pantalla + ": con la misma partida", antes, juego.mesa.partida().guardar());
        }
    }

    /**
     * Con la hoja de signo o el cartel abiertos, un acceso o se ve entero o queda tapado entero (y entonces no se
     * toca): nunca asoma a medias. Tambien en vertical.
     */
    @Test
    public void conLaHojaDeSignoOElCartelLosAccesosNoAsomanAMedias() {
        losAccesosNoAsomanAMedias();
        tablero = JuegoBanco.TABLERO_VINTAGE;
        losAccesosNoAsomanAMedias();
    }

    private void losAccesosNoAsomanAMedias() {
        List<String> pantallas = new ArrayList<>(java.util.Arrays.asList(JUNTOS));
        pantallas.add("w411dp-h914dp-port-420dpi");
        pantallas.add("w411dp-h960dp-port-420dpi");
        pantallas.add("w360dp-h640dp-port-420dpi");
        int tapados = 0, quitados = 0, casos = 0, sobreElCartel = 0;
        for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) for (int que = 0; que < 2; que++) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = turnoDelJugador("10,8", "10,9", true);
            View encima;
            if (que == 0) {
                m.cartas[2].performClick();
                assertTrue(m.eligiendoSigno());
                encima = m.signo;
            } else {
                m.plantar.performClick();                // 18 contra 19: pierde la ronda
                assertTrue(m.cartelVisible());
                encima = m.cartel;
            }
            JuegoVistaArnes.disponer(act());
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            String caso = pantalla + " letra " + letra + (que == 0 ? ", hoja de signo" : ", cartel");
            Rect hoja = JuegoMedidasArnes.enPantalla(encima);
            if (m.acceso[JuegoAcceso.SONIDO].getVisibility() != View.VISIBLE) quitados++;
            assertEquals(caso + ": los dos accesos, a la vez (o los dos o ninguno)", m.acceso[JuegoAcceso.SONIDO].getVisibility(), m.acceso[JuegoAcceso.REGLAS].getVisibility());
            for (JuegoAcceso a : m.acceso) {
                if (a.getVisibility() != View.VISIBLE) continue;
                Rect c = cristal(a);
                if (!Rect.intersects(c, hoja)) continue;
                assertTrue(caso + ": el acceso " + a.que() + " (" + c + ") asoma a medias bajo " + hoja, hoja.contains(c));
                if (m.libro() && que == 1) {
                    // En una pantalla grande el cartel ocupa su sitio, pero ellos van encima y enteros: se tocan
                    if (a.que() == JuegoAcceso.SONIDO) {
                        JuegoVistaArnes.tocar(act(), c.exactCenterX(), c.exactCenterY());
                        assertFalse(caso + ": sobre el cartel, el altavoz si se toca", JuegoBanco.sonido(app));
                    }
                    sobreElCartel++;
                    continue;
                }
                tapados++;
                if (a.que() == JuegoAcceso.SONIDO) {
                    JuegoVistaArnes.tocar(act(), c.exactCenterX(), c.exactCenterY());
                    assertTrue(caso + ": tapado, el altavoz no se toca", JuegoBanco.sonido(app));
                }
            }
            casos++;
        }
        System.out.println("MEDIDA accesos con la hoja de signo o el cartel: " + casos + " casos; quitados mientras tanto en " + quitados + ", tapados enteros en " + tapados + ", enteros sobre el cartel en " + sobreElCartel);
        assertEquals("en el libro, en las tres pantallas grandes, con las dos letras, los dos accesos; de frente no llega a ellos", tablero == JuegoBanco.TABLERO_VINTAGE ? 12 : 0, sobreElCartel);
        // Al cerrar la hoja vuelven
        RuntimeEnvironment.setQualifiers("es-rMX-w360dp-h400dp-port-420dpi");
        RuntimeEnvironment.setFontScale(1f);
        JuegoMesa m = turnoDelJugador("10,8", "10,9", true);
        assertEquals(View.VISIBLE, m.acceso[JuegoAcceso.SONIDO].getVisibility());
        m.cartas[2].performClick();
        JuegoVistaArnes.disponer(act());
        assertFalse("en la tapa la hoja de signo ocupa el sitio de la mano: los accesos se quitan", m.acceso[JuegoAcceso.SONIDO].getVisibility() == View.VISIBLE);
        m.signoCancelar.performClick();
        JuegoVistaArnes.disponer(act());
        assertEquals("y vuelven al cerrarla", View.VISIBLE, m.acceso[JuegoAcceso.SONIDO].getVisibility());
        assertEquals(View.VISIBLE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
    }

    // ================================================================== M4) mientras llega la carta del turno

    /**
     * Al empezar el turno del jugador su carta tarda en llegar ({@link JuegoMesa#PAUSA_ROBO}) y la pastilla ya dice
     * "Tu turno". Tocar la mano en ese rato no puede decir "Espera a tu turno": no se dice nada. En el turno del
     * oponente, si.
     */
    @Test
    public void mientrasLlegaLaCartaDelTurnoTocarLaManoNoDiceQueSeEspereElTurno() {
        JuegoMesa m = estado(25, JuegoPartida.FASE_ROBAR, H, "7", "9", false, 0, 0);
        JuegoPartida p = m.partida();
        assertTrue("le toca al jugador y aun no ha robado", p.turno() == H && p.fase() == JuegoPartida.FASE_ROBAR && !p.esperaHumano());
        assertEquals("la pastilla ya dice que es su turno", JuegoTablero.TURNO, m.panel[H].estadoTipo());
        String espera = texto(R.string.juego_espera_turno);
        JuegoSonido.olvidar();
        m.cartas[0].performClick();
        JuegoVistaArnes.idle();
        assertFalse("no se le dice que espere su turno: es su turno", espera.equals(m.anunciado));
        for (JuegoSonido.Sonado s : JuegoSonido.registro()) assertFalse("ni suena el «no»", s.cual == JuegoSonido.NO);
        assertFalse("y no se juega nada", p.usada(H, 0));
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(p.esperaHumano());
        m.cartas[0].performClick();
        assertTrue("con la carta ya en la mesa, se juega", p.usada(H, 0));

        m = estado(25, JuegoPartida.FASE_ROBAR, EL, "7", "9", false, 0, 0);
        m.cartas[0].performClick();
        assertEquals("en el turno del oponente si se dice", espera, m.anunciado);
        assertFalse(m.partida().usada(H, 0));
    }

    // ================================================================== M5) "Abandonar", entero

    /** En 360 dp con la letra al 130 % la barra va muy justa: "Abandonar" cabe entero con cualquier apuesta y en los tres idiomas. */
    @Test
    public void aTrescientosSesentaConLaLetraGrandeAbandonarSeVeEnteroConCualquierApuesta() {
        String[] pantallas = {"w360dp-h640dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w411dp-h914dp-port-420dpi"};
        for (String pantalla : pantallas) for (String idioma : IDIOMAS) for (float letra : new float[]{1f, 1.3f}) for (int apuesta : JuegoBanco.apuestas()) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = estado(apuesta, JuegoPartida.FASE_DECIDIR, H, "7", "9", false, 0, 0);
            String caso = idioma + " " + pantalla + " letra " + letra + " apuesta " + apuesta;
            float dp = dp();
            assertEquals(caso, String.valueOf(apuesta), m.cifraApuesta.getText().toString());
            entero(caso, m.abandonar);
            int util = m.barra.getWidth() - m.barra.getPaddingRight();
            assertTrue(caso + ": la pastilla de «Abandonar» acaba dentro de la barra, antes del sitio del marcador (se sale " + (m.abandonar.getRight() - util) / dp + " dp)",
                    m.abandonar.getRight() <= util);
            assertTrue(caso + ": sigue midiendo 48 dp", m.abandonar.getWidth() >= Math.round(48 * dp) && m.abandonar.getHeight() >= Math.round(48 * dp));
            int entre = JuegoMedidasArnes.enPantalla(m.abandonar).left - JuegoMedidasArnes.enPantalla(m.cifraApuesta).right;
            assertTrue(caso + ": y no toca la ficha de la apuesta: " + entre / dp + " dp", entre >= Math.round(JuegoMesa.ABANDONAR_APARTE_DP * dp) - 1);
            assertFalse(caso + ": la apuesta cabe en su ficha", m.cifraApuesta.encogida());
            assertTrue(caso + ": con el signo de los creditos", m.cifraApuesta.creditos());
            // Donde la barra no va justa, la ficha de la apuesta tiene su tamano de siempre
            if (letra == 1f) assertEquals(caso + ": la ficha, a su tamano", (int) Math.ceil(JuegoMesa.CIFRA_APUESTA_DP * dp * 1.3f) + 2 * Math.round(3 * dp), m.cifraApuesta.getHeight(), 1);
        }
    }

    // ================================================================== M7) las reglas desde la mesa

    /** Girar o plegar rehace la actividad: las reglas abiertas desde la mesa siguen sabiendo de donde vienen y Atras vuelve a la misma partida. */
    @Test
    public void lasReglasAbiertasDesdeLaMesaVuelvenAEllaTambienTrasRehacerLaActividad() {
        JuegoMesa m = turnoDelJugador("10,8", "10,9", true);
        String antes = m.partida().guardar();
        m.acceso[JuegoAcceso.REGLAS].performClick();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        Bundle guardado = new Bundle();
        abierta.saveInstanceState(guardado);
        abierta.pause().stop().destroy();
        abierta = Robolectric.buildActivity(MainActivity.class).setup(guardado);
        JuegoVistaArnes.disponer(act());
        JuegoPantalla otra = JuegoVistaArnes.paginador(act()).juego();
        assertEquals("tras el giro siguen las reglas", JuegoPantalla.REGLAS, otra.pantalla());
        assertTrue(otra.atras());
        assertEquals("y Atras vuelve a la mesa, no al vestibulo", JuegoPantalla.MESA, otra.pantalla());
        assertEquals("con la misma partida", antes, otra.mesa.partida().guardar());

        // Abiertas desde el vestibulo, tras el giro vuelven al vestibulo
        assertTrue(otra.atras());
        assertEquals(JuegoPantalla.VESTIBULO, otra.pantalla());
        otra.filaReglas.performClick();
        guardado = new Bundle();
        abierta.saveInstanceState(guardado);
        abierta.pause().stop().destroy();
        abierta = Robolectric.buildActivity(MainActivity.class).setup(guardado);
        otra = JuegoVistaArnes.paginador(act()).juego();
        assertEquals(JuegoPantalla.REGLAS, otra.pantalla());
        assertTrue(otra.atras());
        assertEquals(JuegoPantalla.VESTIBULO, otra.pantalla());
    }

    /**
     * Acabada la partida ya no hay mesa a la que volver desde las reglas (se perderia el cartel con los creditos):
     * el acceso a las reglas se quita, como "Abandonar". El del sonido sigue.
     */
    @Test
    public void conLaPartidaAcabadaElAccesoALasReglasSeQuita() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w750dp-h832dp-port-420dpi"};
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = estado(25, JuegoPartida.FASE_DECIDIR, H, "10,8", "9,8", true, 2, 0);
            JuegoAcceso reglas = m.acceso[JuegoAcceso.REGLAS], sonido = m.acceso[JuegoAcceso.SONIDO];
            assertEquals(pantalla + ": durante la partida, a la vista", View.VISIBLE, reglas.getVisibility());
            m.plantar.performClick();
            JuegoVistaArnes.hastaJugador(m);
            JuegoVistaArnes.disponer(act());
            assertTrue(m.partida().terminada() && m.cartelVisible());
            assertFalse(pantalla + ": acabada la partida, el «?» no esta", reglas.getVisibility() == View.VISIBLE);
            assertEquals(pantalla + ": el altavoz sigue", View.VISIBLE, sonido.getVisibility());
            assertEquals(View.INVISIBLE, m.abandonar.getVisibility());

            // Y una partida que se guardo ya acabada se abre igual: sin «?»
            juego.mostrar(JuegoPantalla.VESTIBULO);
        }
        // Entre rondas (el cartel de fin de ronda) el «?» sigue: la partida continua y se vuelve a ella
        JuegoMesa m = turnoDelJugador("10,8", "10,9", true);
        m.plantar.performClick();
        JuegoVistaArnes.disponer(act());
        assertTrue(m.cartelVisible() && !m.partida().terminada());
        assertEquals(View.VISIBLE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
    }

    // ================================================================== M8 y M9) textos

    /** Las reglas dicen que es el destello que sale junto a un total, en los tres idiomas. */
    @Test
    public void lasReglasExplicanElDestelloDeQuienVaPorDelante() {
        String[][] dice = {{"es", "destello", "por delante"}, {"en", "sparkle", "ahead"}, {"de", "Funkeln", "vorn"}};
        for (String[] caso : dice) {
            Context c = en(app, caso[0]);
            String todas = "";
            for (int res : new int[]{R.string.juego_reglas_1, R.string.juego_reglas_2, R.string.juego_reglas_3, R.string.juego_reglas_4, R.string.juego_reglas_5})
                todas += c.getString(res) + "\n";
            assertTrue(caso[0] + ": las reglas nombran el destello: " + caso[1], todas.contains(caso[1]));
            assertTrue(caso[0] + ": y dicen que marca a quien va por delante: " + caso[2], todas.contains(caso[2]));
        }
    }

    /** El cartel cuenta por que acabo la ronda en el mismo tiempo que su titulo ("Perdiste la ronda") y que la pastilla ("Te pasaste"): en pasado. */
    @Test
    public void elCartelCuentaElMotivoEnPasadoComoSuTitulo() {
        Context es = en(app, "es"), ingles = en(app, "en"), aleman = en(app, "de");
        assertEquals("Te pasaste de 20 con 23.", es.getString(R.string.juego_motivo_pasas, 23));
        assertEquals("El oponente se pasó de 20 con 22.", es.getString(R.string.juego_motivo_pasa, "x", 22));
        assertEquals("Tu 19 le ganó a su 17.", es.getString(R.string.juego_motivo_total_tu, 19, 17));
        assertEquals("El oponente ganó con 19 contra tu 17.", es.getString(R.string.juego_motivo_total_rival, "x", 19, 17));
        assertTrue(es.getString(R.string.juego_motivo_mesa_tu).startsWith("Llenaste"));
        assertTrue(es.getString(R.string.juego_motivo_mesa_rival, "x").contains("llenó"));
        assertEquals("You went over 20 with 23.", ingles.getString(R.string.juego_motivo_pasas, 23));
        assertEquals("Your opponent went over 20 with 22.", ingles.getString(R.string.juego_motivo_pasa, "x", 22));
        assertEquals("Your 19 beat their 17.", ingles.getString(R.string.juego_motivo_total_tu, 19, 17));
        assertEquals("Your opponent won with 19 against your 17.", ingles.getString(R.string.juego_motivo_total_rival, "x", 19, 17));
        assertTrue(ingles.getString(R.string.juego_motivo_mesa_tu).startsWith("You filled"));
        assertTrue(ingles.getString(R.string.juego_motivo_mesa_rival, "x").contains("filled"));
        assertEquals("Du bist mit 23 über 20 gekommen.", aleman.getString(R.string.juego_motivo_pasas, 23));
        assertEquals("Der Gegner ist mit 22 über 20 gekommen.", aleman.getString(R.string.juego_motivo_pasa, "x", 22));
        assertEquals("Deine 19 hat die 17 geschlagen.", aleman.getString(R.string.juego_motivo_total_tu, 19, 17));
        assertEquals("Der Gegner hat mit 19 gegen deine 17 gewonnen.", aleman.getString(R.string.juego_motivo_total_rival, "x", 19, 17));
        assertTrue(aleman.getString(R.string.juego_motivo_mesa_tu).contains("gefüllt"));
        assertTrue(aleman.getString(R.string.juego_motivo_mesa_rival, "x").contains("gefüllt"));

        // Y en la mesa: pasarse y leerlo
        JuegoMesa m = turnoDelJugador("9,7,7", "8,4,5", false);
        m.terminar.performClick();
        assertTrue(m.cartelVisible());
        assertEquals(texto(R.string.juego_ronda_perdida), m.cartelTitulo.getText().toString());
        assertEquals("Te pasaste de 20 con 23.", m.cartelDetalle.getText().toString());
        assertEquals(texto(R.string.juego_marca_pasado_tu), m.panel[H].marca());
    }
}
