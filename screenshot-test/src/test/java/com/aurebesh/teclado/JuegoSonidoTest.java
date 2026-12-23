package com.aurebesh.teclado;

import android.app.Application;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Switch;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSoundPool;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El sonido del juego ({@link JuegoSonido}): que suena cada cosa con lo que pasa en una partida de verdad tocando la
 * interfaz (la carta que llega, la carta de mano, plantarse, clavar 20, pasarse, el final de la ronda y el de la
 * partida, los toques de los botones, la compra y el "no se puede"); que lo que llega junto se espacia y, si se
 * amontona, se queda lo importante; que apagado no suena nada; que fuera de la pagina del juego o con la app en
 * pausa no suena ni queda nada programado; que los efectos se cargan al llegar al juego (no al abrir la app) y se
 * sueltan al destruir la actividad; el interruptor del vestibulo, y los trece WAV: que existen, su formato, su
 * duracion, su pico, que empiezan y acaban en silencio, lo que pesan y que el guion que los sintetiza vuelve a dar
 * los mismos bytes.
 *
 * <p>Lo que suena se mira en {@link JuegoSonido#registro}, no en el altavoz.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoSonidoTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL, NADIE = JuegoPartida.NADIE;
    private static final int CARTA = JuegoSonido.CARTA, MANO = JuegoSonido.MANO, PLANTARSE = JuegoSonido.PLANTARSE,
            VEINTE = JuegoSonido.VEINTE, PASADO = JuegoSonido.PASADO, RONDA_GANADA = JuegoSonido.RONDA_GANADA,
            RONDA_PERDIDA = JuegoSonido.RONDA_PERDIDA, EMPATE = JuegoSonido.EMPATE, PARTIDA_GANADA = JuegoSonido.PARTIDA_GANADA,
            PARTIDA_PERDIDA = JuegoSonido.PARTIDA_PERDIDA, TOQUE = JuegoSonido.TOQUE, COMPRA = JuegoSonido.COMPRA, NO = JuegoSonido.NO;
    private static final String UNOS = JuegoArnes.UNOS;

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(5);
        JuegoSonido.liberar();
        JuegoSonido.olvidar();
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
        JuegoSonido.liberar();
        JuegoSonido.olvidar();
    }

    private static MainActivity abrir() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    /** Lo que ha sonado desde la ultima vez que se pregunto, en orden; y el registro se vacia. */
    private static int[] sonado() {
        List<JuegoSonido.Sonado> l = JuegoSonido.registro();
        JuegoSonido.olvidar();
        int[] out = new int[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i).cual;
        return out;
    }

    private static String nombres(int[] cuales) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cuales.length; i++) sb.append(i == 0 ? "" : ", ").append(JuegoSonido.nombre(cuales[i]));
        return sb.toString();
    }

    private static void suena(String que, int... esperado) {
        int[] real = sonado();
        assertEquals(que, nombres(esperado), nombres(real));
    }

    /**
     * Deja guardada una partida recien repartida con esas manos y esos robos (como {@link JuegoVistaArnes#prepararPartida})
     * y con esas rondas ya ganadas por cada uno, y abre la mesa desde el vestibulo con "Continuar partida".
     */
    private JuegoMesa mesa(MainActivity a, String manoHumano, String manoRival, int[] robosHumano, int[] robosRival, int ganadasHumano, int ganadasRival) throws Exception {
        JuegoPartida p = JuegoBanco.empezar(app, 10, new Random(7));
        assertNotNull(p);
        p.avanzar();
        JuegoPartida q = JuegoArnes.amanar(p, manoHumano, manoRival, robosHumano, robosRival);
        JSONObject o = new JSONObject(q.guardar());
        o.getJSONArray("jugadores").getJSONObject(H).put("ganadas", ganadasHumano);
        o.getJSONArray("jugadores").getJSONObject(RIVAL).put("ganadas", ganadasRival);
        o.put("ronda", ganadasHumano + ganadasRival + 1);
        JuegoPartida r = JuegoPartida.recuperar(o.toString());
        assertNotNull("la partida preparada es valida", r);
        JuegoBanco.guardarPartida(app, r);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.VESTIBULO);          // el vestibulo, con la partida recien guardada
        assertNotNull(juego.continuar);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(a);
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        return juego.mesa;
    }

    /** Deja correr la mesa hasta que le toque al jugador o salga el cartel, y un poco mas: lo que esperaba turno ya ha sonado. */
    private static void calma(JuegoMesa mesa) {
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
        assertEquals("nada esperando turno", 0, JuegoSonido.enCola());
    }

    private static JuegoPartida.Evento ev(int tipo, int jugador, int valor) {
        return new JuegoPartida.Evento(tipo, jugador, valor, 0, -1, null);
    }

    // ------------------------------------------------------------------ una partida de verdad, tocando la interfaz

    /**
     * Una ronda entera: la carta que llega (a los dos), la carta de mano, el golpe de "no se puede" (segunda carta
     * en el mismo turno y carta fuera de turno), plantarse, y el rival que clava 20 y se lleva la ronda.
     */
    @Test
    public void suenaCadaCosaDeUnaRondaTocandoLaMesa() throws Exception {
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a, "p3,p1,p1,p1", UNOS, new int[]{10, 6}, new int[]{10, 10}, 0, 0);
        JuegoPartida p = mesa.partida();
        suena("continuar la partida es un toque", TOQUE);
        calma(mesa);
        assertEquals(10, p.total(H));
        suena("el jugador roba: la carta que llega", CARTA);

        mesa.terminar.performClick();
        suena("terminar el turno no suena");
        mesa.cartas[0].performClick();                   // ya no es su turno
        assertFalse(p.usada(H, 0));
        suena("tocar una carta fuera de turno: no se puede", NO);
        calma(mesa);
        assertEquals(10, p.total(RIVAL));
        assertEquals(16, p.total(H));
        suena("roba el rival, termina su turno (sin sonido) y roba el jugador", CARTA, CARTA);

        mesa.cartas[0].performClick();                   // +3
        assertEquals(19, p.total(H));
        suena("una carta de mano", MANO);
        mesa.cartas[1].performClick();                   // otra en el mismo turno
        assertFalse(p.usada(H, 1));
        suena("solo una por turno: no se puede", NO);
        mesa.plantar.performClick();
        assertTrue(p.plantado(H));
        suena("plantarse", PLANTARSE);

        // El rival roba un 10: clava 20, se planta solo y gana la ronda. Tres sonidos de una vez, espaciados
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
        assertTrue(mesa.cartelVisible());
        assertEquals(RIVAL, p.ganadorRonda());
        List<JuegoSonido.Sonado> tres = JuegoSonido.registro();
        suena("la carta, los 20 justos y la ronda perdida", CARTA, VEINTE, RONDA_PERDIDA);
        assertEquals("el segundo, " + JuegoSonido.ESPACIO + " ms despues del primero", JuegoSonido.ESPACIO, tres.get(1).cuando - tres.get(0).cuando, 20);
        assertEquals("y el tercero, otros tantos despues", JuegoSonido.ESPACIO, tres.get(2).cuando - tres.get(1).cuando, 20);

        mesa.cartelBoton.performClick();
        suena("el boton del cartel", TOQUE);
    }

    /** El jugador se pasa de 20: la carta, el tono de pasarse y la ronda perdida, en ese orden y sin pisarse. */
    @Test
    public void pasarseSuenaAPasarseYLuegoALaRondaPerdida() throws Exception {
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a, UNOS, UNOS, new int[]{10, 6, 9}, new int[]{5, 5}, 0, 0);
        JuegoPartida p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        calma(mesa);
        assertEquals(16, p.total(H));
        mesa.terminar.performClick();
        sonado();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
        assertEquals(25, p.total(H));
        assertEquals(RIVAL, p.ganadorRonda());
        List<JuegoSonido.Sonado> l = JuegoSonido.registro();
        suena("roba el rival; roba el jugador, se pasa y pierde la ronda", CARTA, CARTA, PASADO, RONDA_PERDIDA);
        assertEquals(JuegoSonido.ESPACIO, l.get(2).cuando - l.get(1).cuando, 20);
        assertEquals(JuegoSonido.ESPACIO, l.get(3).cuando - l.get(2).cuando, 20);
    }

    /** El rival se pasa: ronda ganada. Y los dos con 20: empate. */
    @Test
    public void laRondaGanadaYElEmpateTienenSuSonido() throws Exception {
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a, UNOS, UNOS, new int[]{10, 9}, new int[]{10, 6, 10}, 0, 0);
        JuegoPartida p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        calma(mesa);
        assertEquals(19, p.total(H));
        sonado();
        mesa.plantar.performClick();
        calma(mesa);
        assertEquals(26, p.total(RIVAL));
        assertEquals(H, p.ganadorRonda());
        suena("el jugador se planta; el rival roba dos veces, se pasa y la ronda es del jugador", PLANTARSE, CARTA, CARTA, PASADO, RONDA_GANADA);

        // Otra partida: los dos clavan 20
        JuegoBanco.borrarTodo(app);
        mesa = mesa(a, UNOS, UNOS, new int[]{10, 10}, new int[]{10, 10}, 0, 0);
        p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        sonado();
        calma(mesa);
        assertTrue(mesa.cartelVisible());
        assertEquals(NADIE, p.ganadorRonda());
        assertEquals(20, p.total(H));
        assertEquals(20, p.total(RIVAL));
        suena("roba el rival; el jugador clava 20; el rival tambien: empate", CARTA, CARTA, VEINTE, CARTA, VEINTE, EMPATE);
    }

    /** Al acabar la partida suena el final de la partida, y no ademas el de la ronda que la decide. */
    @Test
    public void elFinDePartidaSuenaEnVezDelDeLaRonda() throws Exception {
        // Ganada: el jugador lleva dos rondas, se planta con 19 y el rival se pasa
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a, UNOS, UNOS, new int[]{10, 9}, new int[]{10, 6, 10}, 2, 0);
        JuegoPartida p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        calma(mesa);
        sonado();
        mesa.plantar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
        assertTrue(p.terminada());
        assertEquals(H, p.ganador());
        List<JuegoSonido.Sonado> l = JuegoSonido.registro();
        suena("la partida ganada, sin el sonido de la ronda", PLANTARSE, CARTA, CARTA, PASADO, PARTIDA_GANADA);
        assertEquals("lo ultimo, espaciado como lo demas", JuegoSonido.ESPACIO, l.get(4).cuando - l.get(3).cuando, 20);
        assertEquals(JuegoSonido.ESPACIO, l.get(3).cuando - l.get(2).cuando, 20);
        mesa.cartelBoton.performClick();                 // "Continuar": de vuelta al vestibulo
        assertEquals(JuegoPantalla.VESTIBULO, JuegoVistaArnes.paginador(a).juego().pantalla());
        suena("el boton del cartel", TOQUE);

        // Perdida: el rival lleva dos rondas y el jugador se pasa
        JuegoBanco.borrarTodo(app);
        mesa = mesa(a, UNOS, UNOS, new int[]{10, 6, 9}, new int[]{5, 5}, 0, 2);
        p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        calma(mesa);
        mesa.terminar.performClick();
        sonado();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
        assertTrue(p.terminada());
        assertEquals(RIVAL, p.ganador());
        suena("la partida perdida, sin el sonido de la ronda", CARTA, CARTA, PASADO, PARTIDA_PERDIDA);
    }

    /**
     * Una partida entera con el jugador de referencia, tocando la interfaz: cada carta de mano jugada suena una vez,
     * cada ronda decidida suena una vez (la ultima, como fin de partida) y lo ultimo que suena es el fin de la partida.
     */
    @Test
    public void unaPartidaEnteraCuadraConLoQuePaso() {
        boolean ganada = false, perdida = false;
        for (int n = 0; n < 6 && !(ganada && perdida); n++) {
            JuegoBanco.borrarTodo(app);
            JuegoSonido.liberar();
            JuegoSonido.olvidar();
            JuegoPantalla.azarFijo = new Random(40 + n);
            MainActivity a = abrir();
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            juego.jugar.performClick();
            JuegoVistaArnes.disponer(a);
            JuegoMesa mesa = juego.mesa;
            JuegoPartida p = mesa.partida();
            List<Integer> todo = new ArrayList<>();
            int toques = 0;
            JuegoVistaArnes.hastaJugador(mesa);
            while (!p.terminada()) {
                assertTrue("la partida no acaba", ++toques < 400);
                if (mesa.cartelVisible()) {
                    mesa.cartelBoton.performClick();
                } else {
                    JuegoPartida.Jugada j = JuegoArnes.referencia(p.situacion(H));
                    if (j.tipo == JuegoPartida.Jugada.CARTA) {
                        mesa.cartas[j.indice].performClick();
                        if (p.mano(H, j.indice).eligeSigno()) (j.positivo ? mesa.signoMas : mesa.signoMenos).performClick();
                    } else if (j.tipo == JuegoPartida.Jugada.TERMINAR) {
                        mesa.terminar.performClick();
                    } else {
                        mesa.plantar.performClick();
                    }
                }
                JuegoVistaArnes.hastaJugador(mesa);
                for (int s : sonado()) todo.add(s);
            }
            JuegoVistaArnes.pasar(2 * JuegoSonido.ESPACIO + 150);
            for (int s : sonado()) todo.add(s);
            assertEquals(0, JuegoSonido.enCola());

            int[] veces = new int[JuegoSonido.CUANTOS];
            for (int s : todo) veces[s]++;
            int deMano = 0;
            for (int j = 0; j < 2; j++) for (int i = 0; i < JuegoPartida.MANO; i++) if (p.usada(j, i)) deMano++;
            boolean gana = p.ganador() == H;
            String partida = "partida " + n + " (" + todo.size() + " sonidos)";
            assertEquals(partida + ": una vez por carta de mano jugada", deMano, veces[MANO]);
            assertEquals(partida + ": el fin de la partida, una vez", 1, veces[PARTIDA_GANADA] + veces[PARTIDA_PERDIDA]);
            assertEquals(partida + ": y el que toca", 1, veces[gana ? PARTIDA_GANADA : PARTIDA_PERDIDA]);
            assertEquals(partida + ": rondas ganadas (la ultima suena como partida)", p.rondasGanadas(H) - (gana ? 1 : 0), veces[RONDA_GANADA]);
            assertEquals(partida + ": rondas perdidas", p.rondasGanadas(RIVAL) - (gana ? 0 : 1), veces[RONDA_PERDIDA]);
            assertEquals(partida + ": un toque por cada cartel entre rondas, mas el de Jugar", p.ronda(), veces[TOQUE]);
            assertEquals(partida + ": la referencia no toca nada que no se pueda", 0, veces[NO]);
            assertTrue(partida + ": se robaron cartas", veces[CARTA] >= 2 * p.ronda());
            assertEquals(partida + ": lo ultimo es el fin de la partida", gana ? PARTIDA_GANADA : PARTIDA_PERDIDA, (int) todo.get(todo.size() - 1));
            assertEquals(0, veces[COMPRA]);
            if (gana) ganada = true;
            else perdida = true;
        }
        assertTrue("alguna partida ganada y alguna perdida", ganada && perdida);
    }

    // ------------------------------------------------------------------ la traduccion y la cola

    @Test
    public void cadaEventoTieneSuSonido() {
        int E_RONDA = JuegoPartida.Evento.RONDA, E_ROBO = JuegoPartida.Evento.ROBO, E_CARTA = JuegoPartida.Evento.CARTA,
                E_TURNO = JuegoPartida.Evento.TURNO_FIN, E_PLANTADO = JuegoPartida.Evento.PLANTADO, E_PASADO = JuegoPartida.Evento.PASADO,
                E_LLENA = JuegoPartida.Evento.MESA_LLENA, E_FIN_RONDA = JuegoPartida.Evento.FIN_RONDA, E_FIN = JuegoPartida.Evento.FIN_PARTIDA;
        assertArrayEquals(new int[]{CARTA}, JuegoSonido.traducir(Arrays.asList(ev(E_ROBO, H, 7))));
        assertArrayEquals(new int[]{CARTA}, JuegoSonido.traducir(Arrays.asList(ev(E_ROBO, RIVAL, 7))));
        assertArrayEquals(new int[]{MANO}, JuegoSonido.traducir(Arrays.asList(ev(E_CARTA, H, -3))));
        assertArrayEquals("plantarse por decision propia", new int[]{PLANTARSE}, JuegoSonido.traducir(Arrays.asList(ev(E_PLANTADO, H, 0))));
        assertArrayEquals("plantado solo, con 20 justos", new int[]{VEINTE}, JuegoSonido.traducir(Arrays.asList(ev(E_PLANTADO, RIVAL, 1))));
        assertArrayEquals(new int[]{PASADO, RONDA_GANADA}, JuegoSonido.traducir(Arrays.asList(ev(E_PASADO, RIVAL, 0), ev(E_FIN_RONDA, H, 0))));
        assertArrayEquals(new int[]{PASADO, RONDA_PERDIDA}, JuegoSonido.traducir(Arrays.asList(ev(E_PASADO, H, 0), ev(E_FIN_RONDA, RIVAL, 0))));
        assertArrayEquals(new int[]{PLANTARSE, EMPATE}, JuegoSonido.traducir(Arrays.asList(ev(E_PLANTADO, H, 0), ev(E_FIN_RONDA, NADIE, 0))));
        assertArrayEquals("empezar la ronda, terminar el turno y llenar la mesa no suenan (el final de la ronda si)",
                new int[]{CARTA, RONDA_GANADA},
                JuegoSonido.traducir(Arrays.asList(ev(E_RONDA, H, 1), ev(E_TURNO, H, 0), ev(E_ROBO, H, 2), ev(E_LLENA, H, 0), ev(E_FIN_RONDA, H, 0))));
        assertArrayEquals("con fin de partida, el de la ronda sobra", new int[]{CARTA, VEINTE, PARTIDA_GANADA},
                JuegoSonido.traducir(Arrays.asList(ev(E_ROBO, H, 10), ev(E_PLANTADO, H, 1), ev(E_FIN_RONDA, H, 0), ev(E_FIN, H, 0))));
        assertArrayEquals(new int[]{CARTA, PASADO, PARTIDA_PERDIDA},
                JuegoSonido.traducir(Arrays.asList(ev(E_ROBO, H, 10), ev(E_PASADO, H, 0), ev(E_FIN_RONDA, RIVAL, 0), ev(E_FIN, RIVAL, 0))));
        assertEquals(0, JuegoSonido.traducir(new ArrayList<JuegoPartida.Evento>()).length);
    }

    /** Lo que llega junto se espacia; y si llega mas mientras aun hay sonidos esperando, se quedan los importantes. */
    @Test
    public void loQueLlegaJuntoSeEspaciaYSiSeAmontonaQuedaLoImportante() {
        MainActivity a = abrir();
        JuegoVistaArnes.alJuego(a);
        sonado();
        long t0 = android.os.SystemClock.uptimeMillis();
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 9), ev(JuegoPartida.Evento.PASADO, H, 0), ev(JuegoPartida.Evento.FIN_RONDA, RIVAL, 0)));
        List<JuegoSonido.Sonado> l = JuegoSonido.registro();
        assertEquals("el primero suena en el acto, con lo que se ve", 1, l.size());
        assertEquals(CARTA, l.get(0).cual);
        assertEquals(t0, l.get(0).cuando);
        assertEquals("y los otros dos esperan turno", 2, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(JuegoSonido.ESPACIO - 50);
        assertEquals("aun no", 1, JuegoSonido.registro().size());
        JuegoVistaArnes.pasar(100);
        assertEquals(2, JuegoSonido.registro().size());
        assertEquals(1, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(JuegoSonido.ESPACIO);
        l = JuegoSonido.registro();
        suena("uno detras de otro", CARTA, PASADO, RONDA_PERDIDA);
        assertEquals(JuegoSonido.ESPACIO, l.get(1).cuando - l.get(0).cuando);
        assertEquals(JuegoSonido.ESPACIO, l.get(2).cuando - l.get(1).cuando);
        assertEquals(0, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(2000);
        suena("y nada mas");

        // Una sola cosa suena en el acto, aunque acabe de sonar otra: es la respuesta a un toque
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 4)));
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.CARTA, H, 3)));
        assertEquals(0, JuegoSonido.enCola());
        suena("sin esperas", CARTA, MANO);

        // Amontonados: con dos esperando llega una lista de tres mas. Caben tres: se van los menos importantes
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 9), ev(JuegoPartida.Evento.PASADO, H, 0), ev(JuegoPartida.Evento.FIN_RONDA, RIVAL, 0)));
        assertEquals(2, JuegoSonido.enCola());
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 10), ev(JuegoPartida.Evento.PLANTADO, H, 1),
                ev(JuegoPartida.Evento.FIN_RONDA, H, 0), ev(JuegoPartida.Evento.FIN_PARTIDA, H, 0)));
        assertEquals("nunca mas de " + JuegoSonido.COLA_MAX + " esperando", JuegoSonido.COLA_MAX, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(4 * JuegoSonido.ESPACIO);
        l = JuegoSonido.registro();
        suena("se caen la segunda carta y el tono de pasarse; el fin de la partida suena el ultimo", CARTA, RONDA_PERDIDA, VEINTE, PARTIDA_GANADA);
        for (int i = 1; i < l.size(); i++) assertEquals("siempre espaciados", JuegoSonido.ESPACIO, l.get(i).cuando - l.get(i - 1).cuando);
        assertEquals(0, JuegoSonido.enCola());
    }

    // ------------------------------------------------------------------ apagado, fuera de la vista, al salir

    @Test
    public void elInterruptorDelVestibuloEstaEncendidoDeFabricaYSeGuardaConElJuego() {
        assertTrue("de fabrica, encendido", JuegoBanco.sonido(app));
        assertTrue(JuegoSonido.encendido(app));
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        assertNotNull(juego.filaSonido);
        assertTrue(JuegoVistaArnes.visible(juego.filaSonido));
        assertTrue(juego.sonido.isChecked());
        assertTrue("dice Sonido", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_sonido)));
        assertEquals("Sonido", app.getString(R.string.juego_sonido));
        // Para un lector de pantalla: un interruptor con nombre y estado; el dibujo del interruptor no se ofrece aparte
        assertEquals(app.getString(R.string.juego_sonido) + ". " + app.getString(R.string.juego_sonido_resumen), juego.filaSonido.getContentDescription().toString());
        AccessibilityNodeInfo info = juego.filaSonido.createAccessibilityNodeInfo();
        assertEquals(Switch.class.getName(), info.getClassName().toString());
        assertTrue(info.isCheckable() && info.isChecked() && info.isClickable());
        assertFalse(juego.sonido.isClickable());
        assertFalse(juego.sonido.isImportantForAccessibility());
        float dp = a.getResources().getDisplayMetrics().density;
        assertTrue("la fila entera se toca: 48 dp de sobra", juego.filaSonido.getHeight() >= Math.round(48 * dp) && juego.filaSonido.getWidth() >= Math.round(200 * dp));

        // Apagar: se guarda en el archivo del juego y no suena nada
        sonado();
        juego.filaSonido.performClick();
        assertFalse(juego.sonido.isChecked());
        assertFalse(JuegoBanco.sonido(app));
        assertFalse(app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).getBoolean("sonido", true));
        assertFalse(juego.filaSonido.createAccessibilityNodeInfo().isChecked());
        suena("apagar no suena");
        // Sigue apagado al reconstruir el vestibulo y al abrir la app otra vez
        juego.mostrar(JuegoPantalla.REGLAS);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertFalse(juego.sonido.isChecked());
        MainActivity otra = abrir();
        JuegoPantalla juego2 = JuegoVistaArnes.alJuego(otra);
        assertFalse(juego2.sonido.isChecked());
        sonado();
        // Encender: se guarda y suena un toque (se oye que funciona)
        juego2.filaSonido.performClick();
        assertTrue(juego2.sonido.isChecked());
        assertTrue(JuegoBanco.sonido(app));
        suena("encender suena", TOQUE);

        // El interruptor vive con los datos del juego: borrarlos lo devuelve a su valor de fabrica, y un valor estropeado tambien
        JuegoBanco.ponerSonido(app, false);
        assertFalse(JuegoBanco.sonido(app));
        JuegoBanco.borrarTodo(app);
        assertTrue(JuegoBanco.sonido(app));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("sonido", "quiza").apply();
        assertTrue(JuegoBanco.sonido(app));
        // Y no toca nada mas del juego
        JuegoBanco.borrarTodo(app);
        creditos(77);
        JuegoBanco.ponerSonido(app, false);
        assertEquals(77, JuegoBanco.creditos(app));
        assertEquals(JuegoCarta.deFabrica(), JuegoBanco.mazo(app));
    }

    @Test
    public void apagadoNoSuenaNadaNiSeCargaNada() throws Exception {
        JuegoBanco.ponerSonido(app, false);
        creditos(500);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertFalse("apagado, ni se cargan los efectos", JuegoSonido.cargado());
        assertEquals("ni se tocan las teclas de volumen", AudioManager.USE_DEFAULT_STREAM_TYPE, a.getVolumeControlStream());
        // Vestibulo, tienda y mazo
        juego.fichas.get(0).performClick();
        juego.filaTienda.performClick();
        juego.tienda.cartas.get(0).performClick();
        juego.tienda.hojaComprar.performClick();
        assertEquals(1, JuegoBanco.compradas(app).size());
        juego.mostrar(JuegoPantalla.MAZO);
        juego.mazo.vistasDentro.get(0).performClick();
        juego.mazo.vistasFuera.get(0).performClick();
        juego.mostrar(JuegoPantalla.VESTIBULO);
        // Y una ronda entera en la mesa
        JuegoMesa mesa = mesa(a, "p3,p1,p1,p1", UNOS, new int[]{10, 6}, new int[]{10, 10}, 0, 0);
        JuegoPartida p = mesa.partida();
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        mesa.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.cartas[0].performClick();
        mesa.cartas[1].performClick();
        mesa.plantar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.pasar(1500);
        assertTrue(mesa.cartelVisible());
        assertEquals(RIVAL, p.ganadorRonda());
        mesa.cartelBoton.performClick();
        assertEquals("apagado no ha sonado nada", "", nombres(sonado()));
        assertEquals(0, JuegoSonido.enCola());
        assertFalse(JuegoSonido.cargado());
        JuegoSonido.tocar(a, TOQUE);
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 3)));
        suena("ni llamando directamente");

        // Apagarlo a media espera: lo que iba a sonar ya no suena
        JuegoSonido.encender(a, true);
        suena("al encender", TOQUE);
        assertTrue(JuegoSonido.cargado());
        assertEquals(AudioManager.STREAM_MUSIC, a.getVolumeControlStream());
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 9), ev(JuegoPartida.Evento.PASADO, H, 0), ev(JuegoPartida.Evento.FIN_RONDA, RIVAL, 0)));
        assertEquals(2, JuegoSonido.enCola());
        JuegoSonido.encender(a, false);
        assertEquals(0, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(2000);
        suena("solo lo que sono antes de apagar", CARTA);
        assertEquals(AudioManager.USE_DEFAULT_STREAM_TYPE, a.getVolumeControlStream());
    }

    /** Un cartel de fin de ronda que deja dos sonidos esperando turno: la mesa preparada para las pruebas de salida. */
    private JuegoMesa conDosEsperando(MainActivity a) throws Exception {
        JuegoMesa mesa = mesa(a, "p3,p1,p1,p1", UNOS, new int[]{10, 7, 2}, new int[]{10, 9}, 0, 0);
        JuegoPartida p = mesa.partida();
        calma(mesa);
        mesa.terminar.performClick();
        calma(mesa);
        assertEquals(17, p.total(H));
        mesa.terminar.performClick();
        calma(mesa);                                     // el rival roba 9, juega su +1 y clava 20; el jugador roba 2
        assertTrue(p.plantado(RIVAL));
        assertEquals(20, p.total(RIVAL));
        assertEquals(19, p.total(H));
        assertTrue(p.esperaHumano());
        suena("hasta aqui", TOQUE, CARTA, CARTA, CARTA, CARTA, MANO, VEINTE, CARTA);
        mesa.cartas[1].performClick();                   // +1: 20 justos, plantado solo y ronda empatada, todo de una vez
        assertEquals(20, p.total(H));
        assertEquals(NADIE, p.ganadorRonda());
        suena("la carta de mano suena en el acto", MANO);
        assertEquals("los 20 y el empate esperan turno", 2, JuegoSonido.enCola());
        return mesa;
    }

    @Test
    public void fueraDeLaPaginaDelJuegoNoSuenaYNoQuedaNadaProgramado() throws Exception {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        assertFalse("en la pagina de ajustes el juego no esta a la vista", JuegoSonido.visible());
        JuegoSonido.tocar(a, TOQUE);
        suena("y no suena");
        conDosEsperando(a);
        assertTrue(JuegoSonido.visible());
        assertEquals("con el juego a la vista, las teclas de volumen son las de multimedia", AudioManager.STREAM_MUSIC, a.getVolumeControlStream());

        pg.irA(JuegoPaginador.PRINCIPAL, false);         // a los ajustes del teclado
        JuegoVistaArnes.idle();
        assertFalse(JuegoSonido.visible());
        assertEquals("nada programado", 0, JuegoSonido.enCola());
        assertEquals(AudioManager.USE_DEFAULT_STREAM_TYPE, a.getVolumeControlStream());
        JuegoVistaArnes.pasar(3000);
        suena("lo que esperaba turno no suena en la pagina de ajustes");
        JuegoSonido.tocar(a, TOQUE);
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 3), ev(JuegoPartida.Evento.PASADO, H, 0)));
        assertEquals(0, JuegoSonido.enCola());
        suena("ni nada nuevo");

        pg.irA(JuegoPaginador.JUEGO, false);             // de vuelta: vuelve a sonar, y lo viejo no resucita
        JuegoVistaArnes.pasar(1500);
        assertTrue(JuegoSonido.visible());
        suena("lo que se perdio, perdido esta");
        JuegoSonido.tocar(a, TOQUE);
        suena("pero el juego vuelve a sonar", TOQUE);
    }

    @Test
    public void conLaAppEnPausaNoSuenaYNoQuedaNadaProgramado() throws Exception {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        JuegoVistaArnes.disponer(a);
        JuegoMesa mesa = conDosEsperando(a);
        ctl.pause();                                     // la app pasa a segundo plano
        assertFalse(JuegoSonido.visible());
        assertEquals(0, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(3000);
        suena("en segundo plano no suena lo que esperaba");
        JuegoSonido.tocar(a, NO);
        suena("ni nada nuevo");
        ctl.resume();
        JuegoVistaArnes.pasar(1500);
        assertTrue(JuegoSonido.visible());
        assertTrue(mesa.cartelVisible());
        suena("al volver, silencio hasta que pase algo");
        mesa.cartelBoton.performClick();
        suena("y entonces si", TOQUE);
    }

    @Test
    public void alSalirDeLaMesaNoQuedaNadaProgramado() throws Exception {
        MainActivity a = abrir();
        conDosEsperando(a);
        a.onBackPressed();                               // de la mesa al vestibulo
        assertEquals(JuegoPantalla.VESTIBULO, JuegoVistaArnes.paginador(a).juego().pantalla());
        assertEquals(0, JuegoSonido.enCola());
        JuegoVistaArnes.pasar(3000);
        suena("ya fuera de la mesa, no suena lo que esperaba");
        assertTrue("pero el juego sigue a la vista", JuegoSonido.visible());
    }

    // ------------------------------------------------------------------ cargar, sonar por el SoundPool y liberar

    @Test
    public void losEfectosSeCarganAlLlegarAlJuegoYSeLiberanAlDestruirLaActividad() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        JuegoVistaArnes.disponer(a);
        assertFalse("al abrir la app no se carga nada", JuegoSonido.cargado());
        assertNull(JuegoSonido.pool());
        JuegoVistaArnes.alJuego(a);
        assertTrue("al llegar al juego, si", JuegoSonido.cargado());
        SoundPool pool = JuegoSonido.pool();
        assertNotNull(pool);
        AudioAttributes atributos = ReflectionHelpers.getField(pool, "mAttributes");
        assertEquals("uso de juego: suena por el volumen multimedia", AudioAttributes.USAGE_GAME, atributos.getUsage());
        assertEquals(AudioManager.STREAM_MUSIC, atributos.getVolumeControlStream());
        // Ir y volver de la pagina de ajustes, o pausar, no vuelve a cargar nada
        JuegoVistaArnes.paginador(a).irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.paginador(a).irA(JuegoPaginador.JUEGO, false);
        ctl.pause();
        ctl.resume();
        JuegoVistaArnes.idle();
        assertTrue(pool == JuegoSonido.pool());

        ctl.pause();
        ctl.stop();
        ctl.destroy();
        assertFalse("al destruir la actividad se sueltan", JuegoSonido.cargado());
        assertNull(JuegoSonido.pool());
        assertFalse(JuegoSonido.visible());
        assertEquals(0, JuegoSonido.enCola());
        JuegoSonido.tocar(a, TOQUE);
        assertFalse("y nada los resucita con el juego fuera de la vista", JuegoSonido.cargado());

        // Otra actividad (un giro, un cambio de tema): se cargan otra vez cuando hacen falta
        MainActivity otra = abrir();
        assertFalse(JuegoSonido.cargado());
        JuegoVistaArnes.alJuego(otra);
        assertTrue(JuegoSonido.cargado());
        assertTrue(pool != JuegoSonido.pool());
    }

    /** Con dos actividades de la app vivas, cerrar la vieja no deja sin sonido a la que tiene el juego en pantalla. */
    @Test
    public void destruirOtraActividadNoDejaSinSonidoALaQueTieneElJuegoALaVista() {
        ActivityController<MainActivity> vieja = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(vieja.get());
        JuegoVistaArnes.alJuego(vieja.get());
        MainActivity nueva = abrir();
        JuegoVistaArnes.alJuego(nueva);
        SoundPool pool = JuegoSonido.pool();
        assertNotNull(pool);
        sonado();
        vieja.pause();
        assertTrue("la pausa de la vieja no calla a la nueva", JuegoSonido.visible());
        vieja.stop();
        vieja.destroy();
        assertTrue(JuegoSonido.visible());
        assertTrue("ni su destruccion le quita los efectos", JuegoSonido.cargado() && pool == JuegoSonido.pool());
        JuegoSonido.tocar(nueva, TOQUE);
        suena("la nueva sigue sonando", TOQUE);
        assertEquals(AudioManager.STREAM_MUSIC, nueva.getVolumeControlStream());
    }

    @Test
    public void cadaEfectoSuenaPorSuArchivoCuandoYaEstaCargado() {
        MainActivity a = abrir();
        JuegoVistaArnes.alJuego(a);
        ShadowSoundPool sp = Shadows.shadowOf(JuegoSonido.pool());
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) {
            assertEquals("cada efecto, su archivo", "juego_" + JuegoSonido.nombre(i), app.getResources().getResourceEntryName(JuegoSonido.recurso(i)));
        }
        // Pedido antes de que acabe de cargarse: suena en cuanto se carga, si es enseguida
        JuegoSonido.tocar(a, TOQUE);
        assertFalse(sp.wasResourcePlayed(R.raw.juego_toque));
        JuegoVistaArnes.pasar(100);
        sp.notifyResourceLoaded(R.raw.juego_toque, true);
        JuegoVistaArnes.idle();
        assertTrue(sp.wasResourcePlayed(R.raw.juego_toque));
        // ... pero no si la carga tarda: un sonido a destiempo es peor que ninguno
        JuegoSonido.tocar(a, COMPRA);
        JuegoVistaArnes.pasar(JuegoSonido.ESPERA_MAX + 200);
        sp.notifyResourceLoaded(R.raw.juego_compra, true);
        JuegoVistaArnes.idle();
        assertFalse(sp.wasResourcePlayed(R.raw.juego_compra));
        // Ya cargados todos, cada uno suena por su archivo y sin repetirse: a volumen entero y a su tono, salvo lo
        // que mas se repite en una partida, que cambia un poco cada vez
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) sp.notifyResourceLoaded(JuegoSonido.recurso(i), true);
        JuegoVistaArnes.idle();
        sp.clearPlayed();
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) {
            assertFalse(sp.wasResourcePlayed(JuegoSonido.recurso(i)));
            JuegoSonido.tocar(a, i);
            assertTrue(JuegoSonido.nombre(i), sp.wasResourcePlayed(JuegoSonido.recurso(i)));
            ShadowSoundPool.Playback p = sp.getResourcePlaybacks(JuegoSonido.recurso(i)).get(0);
            assertEquals(p.leftVolume, p.rightVolume, 0f);
            assertEquals(0, p.loop);
            if (JuegoSonido.frecuente(i) || i == MANO) {
                assertTrue(JuegoSonido.nombre(i) + " a " + p.leftVolume, p.leftVolume >= JuegoSonido.FUERZA_MIN && p.leftVolume <= 1f);
                assertTrue(JuegoSonido.nombre(i) + " a " + p.rate, p.rate >= JuegoSonido.RITMO_MIN && p.rate <= JuegoSonido.RITMO_MAX);
            } else {
                assertEquals(JuegoSonido.nombre(i), 1f, p.leftVolume, 0f);
                assertEquals(JuegoSonido.nombre(i), 1f, p.rate, 0f);
            }
        }
        // La carta de cada turno no suena dos veces igual: ni siempre igual de fuerte ni siempre al mismo tono
        sp.clearPlayed();
        java.util.Set<Float> fuerzas = new java.util.HashSet<>(), ritmos = new java.util.HashSet<>();
        for (int k = 0; k < 40; k++) JuegoSonido.tocar(a, CARTA);
        List<ShadowSoundPool.Playback> veces = sp.getResourcePlaybacks(R.raw.juego_carta);
        assertEquals(40, veces.size());
        for (ShadowSoundPool.Playback p : veces) {
            assertTrue(p.leftVolume >= JuegoSonido.FUERZA_MIN && p.leftVolume <= 1f);
            assertTrue(p.rate >= JuegoSonido.RITMO_MIN && p.rate <= JuegoSonido.RITMO_MAX);
            fuerzas.add(p.leftVolume);
            ritmos.add(p.rate);
        }
        assertTrue("cuarenta cartas, " + fuerzas.size() + " fuerzas distintas", fuerzas.size() >= 10);
        assertTrue("cuarenta cartas, " + ritmos.size() + " tonos distintos", ritmos.size() >= 10);
        assertTrue("hasta cuatro a la vez", JuegoSonido.VOCES == 4);
        // Fuera de rango no revienta ni suena
        sonado();
        JuegoSonido.tocar(a, -1);
        JuegoSonido.tocar(a, JuegoSonido.CUANTOS);
        suena("un efecto que no existe");
    }

    // ------------------------------------------------------------------ vestibulo, tienda y mazo

    /** "Solo lo importante": no suenan la carta de cada turno, los botones ni el "no se puede"; lo demas, si. */
    @Test
    public void soloLoImportanteCallaLoQueMasSeRepite() {
        assertFalse("de fabrica suena todo", JuegoBanco.sonidoDiscreto(app));
        assertFalse(JuegoSonido.discreto(app));
        assertTrue(JuegoSonido.frecuente(CARTA) && JuegoSonido.frecuente(TOQUE) && JuegoSonido.frecuente(NO));
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) {
            if (i != CARTA && i != TOQUE && i != NO) assertFalse(JuegoSonido.nombre(i), JuegoSonido.frecuente(i));
        }
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        assertNotNull(juego.filaDiscreto);
        assertTrue(JuegoVistaArnes.visible(juego.filaDiscreto));
        assertFalse(juego.discreto.isChecked());
        assertEquals("Solo lo importante", app.getString(R.string.juego_sonido_poco));
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_sonido_poco)));
        assertEquals(app.getString(R.string.juego_sonido_poco) + ". " + app.getString(R.string.juego_sonido_poco_resumen),
                juego.filaDiscreto.getContentDescription().toString());
        AccessibilityNodeInfo info = juego.filaDiscreto.createAccessibilityNodeInfo();
        assertEquals(Switch.class.getName(), info.getClassName().toString());
        assertTrue(info.isCheckable() && !info.isChecked() && info.isClickable());
        float dp = a.getResources().getDisplayMetrics().density;
        assertTrue("la fila entera se toca", juego.filaDiscreto.getHeight() >= Math.round(48 * dp) && juego.filaDiscreto.getWidth() >= Math.round(200 * dp));
        assertEquals(1f, juego.filaDiscreto.getAlpha(), 0f);

        // Con todo: suenan
        sonado();
        JuegoSonido.tocar(a, TOQUE);
        JuegoSonido.tocar(a, CARTA);
        JuegoSonido.tocar(a, NO);
        suena("con todos los sonidos", TOQUE, CARTA, NO);

        // Encendido: se guarda con el juego y calla justo esos tres
        juego.filaDiscreto.performClick();
        assertTrue(juego.discreto.isChecked());
        assertTrue(JuegoBanco.sonidoDiscreto(app));
        assertTrue(app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).getBoolean("sonido_poco", false));
        assertTrue(juego.filaDiscreto.createAccessibilityNodeInfo().isChecked());
        assertTrue("el sonido sigue encendido", JuegoBanco.sonido(app));
        suena("cambiarlo no suena");
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) JuegoSonido.tocar(a, i);
        suena("solo lo importante", MANO, PLANTARSE, VEINTE, PASADO, RONDA_GANADA, RONDA_PERDIDA, EMPATE, PARTIDA_GANADA, PARTIDA_PERDIDA, COMPRA);
        // Y en la mesa: la carta que llega no suena; plantarse con 20 justos, si
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 7)));
        JuegoVistaArnes.pasar(2000);
        suena("una carta que llega");
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, H, 10), ev(JuegoPartida.Evento.PLANTADO, H, 1)));
        JuegoVistaArnes.pasar(2000);
        suena("la carta y el 20", VEINTE);
        JuegoSonido.eventos(a, Arrays.asList(ev(JuegoPartida.Evento.ROBO, RIVAL, 10), ev(JuegoPartida.Evento.PASADO, RIVAL, 0),
                ev(JuegoPartida.Evento.FIN_RONDA, H, 0)));
        JuegoVistaArnes.pasar(2000);
        suena("la carta, pasarse y la ronda", PASADO, RONDA_GANADA);

        // Sigue asi al reconstruir el vestibulo y al abrir la app otra vez
        juego.mostrar(JuegoPantalla.REGLAS);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertTrue(juego.discreto.isChecked());
        MainActivity otra = abrir();
        JuegoPantalla juego2 = JuegoVistaArnes.alJuego(otra);
        assertTrue(juego2.discreto.isChecked());
        // Sin sonido no cambia nada: su fila se apaga; y encender el sonido se sigue oyendo
        sonado();
        juego2.filaSonido.performClick();
        assertFalse(JuegoBanco.sonido(app));
        assertEquals(0.5f, juego2.filaDiscreto.getAlpha(), 0f);
        assertTrue("apagar el sonido no toca lo otro", JuegoBanco.sonidoDiscreto(app));
        suena("apagar no suena");
        juego2.filaSonido.performClick();
        assertEquals(1f, juego2.filaDiscreto.getAlpha(), 0f);
        suena("encender suena aunque solo se quiera lo importante", TOQUE);
        // Apagarlo devuelve todos los sonidos
        juego2.filaDiscreto.performClick();
        assertFalse(juego2.discreto.isChecked());
        assertFalse(JuegoBanco.sonidoDiscreto(app));
        sonado();
        JuegoSonido.tocar(otra, CARTA);
        suena("otra vez todos", CARTA);

        // Vive con los datos del juego: borrarlos lo devuelve a fabrica, y un valor estropeado tambien
        JuegoBanco.ponerSonidoDiscreto(app, true);
        JuegoBanco.borrarTodo(app);
        assertFalse(JuegoBanco.sonidoDiscreto(app));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("sonido_poco", "quiza").apply();
        assertFalse(JuegoBanco.sonidoDiscreto(app));
    }

    @Test
    public void losBotonesDelVestibuloLaTiendaYElMazoSuenan() {
        creditos(305);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        suena("llegar al juego no suena");
        // Fichas de apuesta: suena al cambiar de apuesta, no al tocar la que ya esta elegida
        JuegoCifra elegida = null, otra = null;
        for (JuegoCifra f : juego.fichas) {
            if (f.isSelected()) elegida = f;
            else if (otra == null && f.isEnabled()) otra = f;
        }
        assertNotNull(elegida);
        assertNotNull(otra);
        elegida.performClick();
        suena("la misma apuesta");
        otra.performClick();
        suena("otra apuesta", TOQUE);

        // Tienda: abrir la hoja, cancelar (callado), comprar, y una carta que no alcanza
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        suena("entrar en la tienda", TOQUE);
        JuegoTienda t = juego.tienda;
        t.cartas.get(2).performClick();                  // −3: 120
        assertTrue(t.hojaAbierta());
        suena("la hoja de compra", TOQUE);
        t.hojaCancelar.performClick();
        suena("cancelar");
        t.cartas.get(2).performClick();
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(185, JuegoBanco.creditos(app));
        suena("la hoja y la compra", TOQUE, COMPRA);
        t.cartas.get(9).performClick();                  // ±4: 175, alcanza
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(10, JuegoBanco.creditos(app));
        suena("otra compra", TOQUE, COMPRA);
        t.cartas.get(0).performClick();                  // ya no alcanza
        assertFalse(t.hojaAbierta());
        suena("sin saldo: no se puede", NO);
        t.irMazo.performClick();
        assertEquals(JuegoPantalla.MAZO, juego.pantalla());
        suena("a mi mazo", TOQUE);

        // Mazo: quitar, meter y meter con el mazo lleno
        JuegoMazo m = juego.mazo;
        m.vistasDentro.get(0).performClick();
        suena("quitar una carta", TOQUE);
        m.vistasFuera.get(0).performClick();
        suena("meterla", TOQUE);
        assertEquals(10, m.dentro().size());
        m.vistasFuera.get(0).performClick();
        assertEquals(10, m.dentro().size());
        suena("con el mazo lleno: no se puede", NO);
        a.onBackPressed();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        suena("atras no suena");

        // Reglas y Jugar
        juego.filaReglas.performClick();
        suena("las reglas", TOQUE);
        a.onBackPressed();
        juego.filaMazo.performClick();
        suena("el mazo", TOQUE);
        a.onBackPressed();
        juego.jugar.performClick();
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        suena("jugar", TOQUE);
    }

    // ------------------------------------------------------------------ los WAV y el guion que los sintetiza

    private static final File RAW = new File("../app/src/main/res/raw");
    private static final File GUION = new File("../tools/build_sonidos_juego.py");
    /** Duracion minima y maxima de cada efecto, en ms, en el orden de las constantes de JuegoSonido. */
    private static final int[][] DURACION = {{50, 100}, {150, 250}, {280, 400}, {340, 460}, {300, 420}, {340, 460}, {380, 500},
            {260, 360}, {620, 760}, {700, 800}, {20, 35}, {260, 360}, {150, 220}};

    private static File wav(int cual) {
        return new File(RAW, "juego_" + JuegoSonido.nombre(cual) + ".wav");
    }

    /** Las muestras de un WAV PCM de 16 bits mono; comprueba la cabecera de paso. Devuelve tambien la frecuencia en [0] del segundo. */
    private static short[] leer(File f, int[] frecuencia) throws IOException {
        byte[] b = Files.readAllBytes(f.toPath());
        ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        String quien = f.getName();
        assertEquals(quien, "RIFF", new String(b, 0, 4, "US-ASCII"));
        assertEquals(quien + ": el tamano de la cabecera cuadra con el archivo", b.length - 8, bb.getInt(4));
        assertEquals(quien, "WAVE", new String(b, 8, 4, "US-ASCII"));
        assertEquals(quien, "fmt ", new String(b, 12, 4, "US-ASCII"));
        assertEquals(quien + ": bloque de formato PCM", 16, bb.getInt(16));
        assertEquals(quien + ": PCM sin comprimir", 1, bb.getShort(20));
        assertEquals(quien + ": mono", 1, bb.getShort(22));
        int hz = bb.getInt(24);
        assertTrue(quien + ": 22050 o 44100 Hz, no " + hz, hz == 22050 || hz == 44100);
        assertEquals(quien + ": bytes por segundo", hz * 2, bb.getInt(28));
        assertEquals(quien + ": 16 bits", 16, bb.getShort(34));
        assertEquals(quien, "data", new String(b, 36, 4, "US-ASCII"));
        int bytes = bb.getInt(40);
        assertEquals(quien + ": los datos llegan justo hasta el final", b.length - 44, bytes);
        short[] x = new short[bytes / 2];
        for (int i = 0; i < x.length; i++) x[i] = bb.getShort(44 + 2 * i);
        frecuencia[0] = hz;
        return x;
    }

    @Test
    public void losTreceWavExistenYCumplenFormatoDuracionPicoYSilencios() throws Exception {
        assertEquals(13, JuegoSonido.CUANTOS);
        long total = 0;
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) {
            File f = wav(i);
            String quien = f.getName();
            assertTrue("falta " + f, f.isFile());
            total += f.length();
            int[] hz = new int[1];
            short[] x = leer(f, hz);
            double ms = x.length * 1000.0 / hz[0];
            assertTrue(quien + ": dura " + ms + " ms", ms >= DURACION[i][0] && ms <= DURACION[i][1]);
            assertTrue(quien + ": ningun efecto pasa de 0,8 s", ms <= 800);
            int pico = 0;
            double suma = 0;
            for (short v : x) {
                pico = Math.max(pico, Math.abs(v));
                suma += (double) v * v;
            }
            double picoDb = 20 * Math.log10(pico / 32768.0);
            double rmsDb = 20 * Math.log10(Math.sqrt(suma / x.length) / 32768.0);
            assertTrue(quien + ": pico " + picoDb + " dBFS, como mucho -9", picoDb <= -9.0);
            assertTrue(quien + ": pico " + picoDb + " dBFS, que se oiga", picoDb >= -20.0);
            assertTrue(quien + ": no satura", pico < 32767);
            assertTrue(quien + ": RMS " + rmsDb + " dBFS", rmsDb >= -36.0 && rmsDb <= -14.0);
            // Empieza y acaba en silencio: primera y ultima muestra en cero, ataque suave y final apagado
            assertEquals(quien + ": primera muestra", 0, x[0]);
            assertEquals(quien + ": ultima muestra", 0, x[x.length - 1]);
            int ms1 = hz[0] / 1000, ms2 = hz[0] * 2 / 1000, inicio = 0, fin = 0;
            for (int k = 0; k < ms1; k++) inicio = Math.max(inicio, Math.abs(x[k]));
            for (int k = x.length - ms2; k < x.length; k++) fin = Math.max(fin, Math.abs(x[k]));
            assertTrue(quien + ": el primer milisegundo va al " + 100 * inicio / pico + " % del pico", inicio <= 0.35 * pico);
            assertTrue(quien + ": los dos ultimos milisegundos van al " + 100 * fin / pico + " % del pico", fin <= 0.05 * pico);
            // El ataque dura al menos 2 ms: el pico no llega antes
            int dondePico = 0;
            for (int k = 0; k < x.length; k++) if (Math.abs(x[k]) == pico) { dondePico = k; break; }
            assertTrue(quien + ": el pico llega a los " + dondePico * 1000.0 / hz[0] + " ms", dondePico >= 2 * ms1);

            // Y es lo mismo que va dentro de la app, sin comprimir (SoundPool lo abre por descriptor)
            int id = JuegoSonido.recurso(i);
            byte[] enDisco = Files.readAllBytes(f.toPath());
            try (InputStream in = app.getResources().openRawResource(id)) {
                byte[] enApp = new byte[enDisco.length + 1];
                int n = 0, k;
                while (n < enApp.length && (k = in.read(enApp, n, enApp.length - n)) > 0) n += k;
                assertEquals(quien + ": el de la app mide lo mismo", enDisco.length, n);
                assertArrayEquals(quien + ": y es el mismo", enDisco, Arrays.copyOf(enApp, n));
            }
            try (AssetFileDescriptor afd = app.getResources().openRawResourceFd(id)) {
                assertEquals(quien + ": se abre por descriptor, entero", enDisco.length, afd.getLength());
            }
        }
        assertTrue("todos juntos pesan " + total + " bytes: menos de 220 KB", total < 220 * 1000);
        // Y no hay WAV del juego de sobra
        File[] todos = RAW.listFiles();
        assertNotNull(todos);
        int n = 0;
        for (File f : todos) if (f.getName().startsWith("juego_")) n++;
        assertEquals("solo los trece", JuegoSonido.CUANTOS, n);
    }

    /** El guion sintetiza los efectos sin azar suelto: ejecutarlo de nuevo da los mismos bytes, y sus medidas pasan. */
    @Test
    public void elGuionVuelveAProducirLosMismosBytes() throws Exception {
        assertTrue("falta " + GUION, GUION.isFile());
        File salida = Files.createTempDirectory("sonidos-juego").toFile();
        Process proceso;
        try {
            proceso = new ProcessBuilder("python3", GUION.getPath(), "--salida", salida.getPath(), "--callado")
                    .redirectErrorStream(true).start();
        } catch (IOException e) {
            Assume.assumeNoException("sin python3 en esta maquina no se puede repetir la sintesis", e);
            return;
        }
        byte[] dicho;
        try (InputStream in = proceso.getInputStream()) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int k;
            while ((k = in.read(buf)) > 0) bos.write(buf, 0, k);
            dicho = bos.toByteArray();
        }
        assertTrue("el guion no acaba", proceso.waitFor(120, TimeUnit.SECONDS));
        assertEquals("el guion mide lo que genera y todo pasa: " + new String(dicho, "UTF-8"), 0, proceso.exitValue());
        for (int i = 0; i < JuegoSonido.CUANTOS; i++) {
            File nuevo = new File(salida, wav(i).getName());
            assertTrue("el guion genera " + nuevo.getName(), nuevo.isFile());
            assertArrayEquals(nuevo.getName() + ": mismos bytes que el del arbol", Files.readAllBytes(wav(i).toPath()), Files.readAllBytes(nuevo.toPath()));
            assertTrue(nuevo.delete());
        }
        String[] resto = salida.list();
        assertEquals("y nada mas que los trece", 0, resto == null ? -1 : resto.length);
        assertTrue(salida.delete());
        // El guion no depende de nada de fuera: solo la biblioteca estandar y una semilla fija
        String fuente = new String(Files.readAllBytes(GUION.toPath()), "UTF-8");
        assertTrue(fuente.contains("random.Random(SEMILLA"));
        for (String linea : fuente.split("\n")) {
            if (!linea.startsWith("import ") && !linea.startsWith("from ")) continue;
            assertTrue("solo biblioteca estandar: " + linea, Arrays.asList("import math", "import os", "import random", "import struct", "import sys", "import wave").contains(linea.trim()));
        }
    }
}
