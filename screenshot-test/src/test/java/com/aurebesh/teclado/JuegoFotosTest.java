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
 * Capturas del juego para revisarlas a ojo (carpeta target/fotos-juego, o la de la propiedad fotos.dir): la principal
 * con el marcador, el vestibulo, la mesa a media partida (y con ventaja de uno y de otro, rondas ganadas y el turno
 * del rival), la eleccion de signo, el fin de ronda y de partida, la
 * tienda con su hoja de compra, el mazo y las reglas, en 411 dp con un tema claro y uno oscuro; la mesa, la eleccion
 * de signo, la tienda y el vestibulo con el resto de temas; y ademas un plegable desplegado (832 x 750), apaisado,
 * 360 dp en aleman, la tapa de un plegable de concha (360 x 400) y las letras de ayuda apagadas. Cada captura
 * comprueba lo minimo que tiene que haber en pantalla para que la foto sea la que dice ser.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFotosTest {

    private Application app;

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
        tecladoElegido(false);
    }

    /** Con el teclado ya elegido la principal lleva la cabecera compacta (el nombre y la marca en una linea). */
    private void tecladoElegido(boolean si) {
        android.provider.Settings.Secure.putString(app.getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD,
                si ? app.getPackageName() + "/.AurebeshIME" : null);
    }

    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;
    private boolean sinAyuda;

    /** Abre la app con ese tema (cerrando antes la que hubiera: si no, la anterior se rehace al cambiar el tema). */
    private MainActivity abrir(String tema) {
        cerrar();
        // Las letras de ayuda, como vienen de fabrica (encendidas) salvo que la prueba las quiera apagadas
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, sinAyuda ? "off" : "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        return abierta.get();
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    /** Partida preparada: mano +3, -2, ±4, +5; el jugador roba 7, 4, 6 y el rival 9, 8. */
    private void preparar(int apuesta) {
        JuegoVistaArnes.prepararPartida(app, apuesta, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
    }

    /** Lleva la mesa preparada a media partida: el jugador con 7, 4 y 6 (17) y el rival plantado con 9 y 8 (17). */
    private JuegoMesa mediaPartida(MainActivity a) {
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoMesa mesa = juego.mesa;
        assertNotNull(mesa);
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertEquals(17, mesa.partida().total(JuegoVistaArnes.H));
        return mesa;
    }

    private void serie(String tema, String sufijo) throws Exception {
        // Principal con el marcador
        MainActivity a = abrir(tema);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "01_principal_" + sufijo + ".png");
        assertTrue(JuegoVistaArnes.paginador(a).marcador().avisando());

        // Vestibulo
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "02_vestibulo_" + sufijo + ".png");

        // Mesa a media partida, eleccion de signo y fin de ronda
        preparar(25);
        JuegoMesa mesa = mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "03_mesa_" + sufijo + ".png");
        mesa.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertTrue(mesa.eligiendoSigno());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "04_signo_" + sufijo + ".png");
        mesa.signoCancelar.performClick();
        mesa.cartas[0].performClick();                   // +3: 20 justos, se planta solo y gana la ronda
        JuegoVistaArnes.hastaJugador(mesa);
        assertTrue(mesa.cartelVisible());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "05_fin_ronda_" + sufijo + ".png");

        // Vestibulo con la partida a medias
        juego.atras();
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "06_vestibulo_en_curso_" + sufijo + ".png");

        // Tienda (con saldo para comprar) y mazo con cartas compradas
        JuegoBanco.borrarTodo(app);
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 455).apply();
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(2)));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(4)));
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "07_tienda_" + sufijo + ".png");
        juego.tienda.cartas.get(2).performClick();       // con 160 creditos: la hoja de compra
        JuegoVistaArnes.pasar(400);
        assertTrue(juego.tienda.hojaAbierta());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "07_tienda_hoja_" + sufijo + ".png");
        juego.tienda.hojaComprar.performClick();
        JuegoVistaArnes.pasar(900);
        assertTrue(!juego.tienda.hojaAbierta());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "07_tienda_comprada_" + sufijo + ".png");
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.idle();
        juego.mazo.vistasDentro.get(0).performClick();   // un hueco libre: el contador avisa
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "08_mazo_" + sufijo + ".png");
        juego.mazo.vistasFuera.get(0).performClick();
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "09_reglas_" + sufijo + ".png");
    }

    /** El marcador de cerca en cuatro momentos de una llamada: quieto, el bote, el anillo abriendose y casi desvanecido. */
    @Test
    public void marcadorDeCerca() throws Exception {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);   // los fotogramas, uno a uno: si no, la animacion acaba de golpe
        try {
            for (String tema : new String[]{Themes.ESTELAR.id, Themes.DATAPAD.id}) {
                Prefs.ui(app).edit().clear().apply();
                MainActivity a = abrir(tema);
                JuegoMarcador m = JuegoVistaArnes.paginador(a).marcador();
                long[] esperas = {JuegoMarcador.ESPERA_MS, 250, 250, 250, 250, 250};
                android.graphics.Bitmap tira = null;
                android.graphics.Canvas lienzo = null;
                int zoom = 4;
                for (int i = 0; i < esperas.length; i++) {
                    org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(esperas[i]));
                    android.graphics.Bitmap todo = JuegoVistaArnes.foto(a);
                    int[] pos = new int[2];
                    m.getLocationInWindow(pos);
                    android.graphics.Bitmap trozo = android.graphics.Bitmap.createBitmap(todo, pos[0], pos[1], m.getWidth(), m.getHeight());
                    if (tira == null) {
                        tira = android.graphics.Bitmap.createBitmap(m.getWidth() * zoom * esperas.length, m.getHeight() * zoom, android.graphics.Bitmap.Config.ARGB_8888);
                        lienzo = new android.graphics.Canvas(tira);
                    }
                    lienzo.drawBitmap(trozo, null, new android.graphics.Rect(i * m.getWidth() * zoom, 0, (i + 1) * m.getWidth() * zoom, m.getHeight() * zoom), null);
                }
                assertTrue(m.latiendo());
                JuegoVistaArnes.guardar(tira, "00_marcador_" + tema + ".png");
            }
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        }
    }

    @Test
    public void serieClara() throws Exception {
        serie(Themes.ESTELAR.id, "claro");
    }

    @Test
    public void serieOscura() throws Exception {
        serie(Themes.DATAPAD.id, "oscuro");
    }

    /** El modo chill: el juego entero con su paleta oscura y calida, sea cual sea el tema de la app (aqui, uno claro). */
    @Test
    public void modoChill() throws Exception {
        JuegoBanco.ponerChill(app, true);
        MainActivity a = abrir(Themes.ESTELAR.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "21_chill_vestibulo.png");
        juego.jugar.performClick();
        JuegoVistaArnes.idle();
        JuegoMesa mesa = juego.mesa;
        assertNotNull(mesa);
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "21_chill_mesa.png");
        // Sin tocarla, se va apagando: a medio camino
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 2);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "21_chill_medio_apagada.png");
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "21_chill_reglas.png");
        // Una ronda acabada: lo dicen los paneles, sin cartel
        JuegoBanco.borrarTodo(app);
        JuegoBanco.ponerChill(app, true);
        preparar(25);
        cerrar();
        a = abrir(Themes.ESTELAR.id);
        mesa = mediaPartida(a);
        mesa.cartas[0].performClick();
        JuegoVistaArnes.pasar(900);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "21_chill_fin_ronda.png");
    }

    @Test
    public void mesaEnElRestoDeTemas() throws Exception {
        String[] temas = {Themes.NOCHE.id, Themes.IMPERIAL.id, Themes.ARENA.id, Themes.SANTUARIO.id, Themes.SITH.id, Themes.CONTRASTE.id};
        for (String tema : temas) {
            JuegoBanco.borrarTodo(app);
            preparar(100);
            MainActivity a = abrir(tema);
            JuegoMesa mesa = mediaPartida(a);
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "10_mesa_tema_" + tema + ".png");
            mesa.cartas[2].performClick();
            JuegoVistaArnes.idle();
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "10_signo_tema_" + tema + ".png");
            JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
            JuegoBanco.borrarTodo(app);
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 400).apply();
            assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(3)));
            juego.mostrar(JuegoPantalla.TIENDA);
            JuegoVistaArnes.idle();
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "10_tienda_tema_" + tema + ".png");
            juego.mostrar(JuegoPantalla.VESTIBULO);
            JuegoVistaArnes.idle();
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "10_vestibulo_tema_" + tema + ".png");
        }
    }

    @Test
    public void sinCreditosYFinDePartida() throws Exception {
        // Fin de partida: el jugador gana la ronda que le faltaba
        preparar(50);
        JuegoPartida p = JuegoBanco.partidaEnCurso(app);
        org.json.JSONObject o = new org.json.JSONObject(p.guardar());
        o.getJSONArray("jugadores").getJSONObject(0).put("ganadas", 2);
        o.getJSONArray("jugadores").getJSONObject(1).put("ganadas", 1);
        JuegoPartida q = JuegoPartida.recuperar(o.toString());
        if (q != null) JuegoBanco.guardarPartida(app, q);
        MainActivity a = abrir(Themes.ESTELAR.id);
        JuegoMesa mesa = mediaPartida(a);
        mesa.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "11_fin_partida_claro.png");

        // Sin creditos
        JuegoBanco.borrarTodo(app);
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 3).apply();
        JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        assertNotNull("sin creditos, se reponen solos y el vestibulo lo dice", juego.rescatado);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "12_creditos_repuestos_claro.png");
    }

    @Test
    @Config(qualifiers = "es-rES-w832dp-h750dp-420dpi")
    public void mesaEnPlegableDesplegado() throws Exception {
        for (String tema : new String[]{Themes.ESTELAR.id, Themes.DATAPAD.id}) {
            JuegoBanco.borrarTodo(app);
            preparar(25);
            MainActivity a = abrir(tema);
            JuegoMesa mesa = mediaPartida(a);
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_mesa_plegable_" + tema + ".png");
            mesa.cartas[2].performClick();
            JuegoVistaArnes.idle();
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_signo_plegable_" + tema + ".png");
            mesa.signoCancelar.performClick();
            mesa.cartas[0].performClick();               // +3: 20 justos, gana la ronda
            JuegoVistaArnes.hastaJugador(mesa);
            assertTrue(mesa.cartelVisible());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_fin_ronda_plegable_" + tema + ".png");
        }
        MainActivity a = abrir(Themes.ESTELAR.id);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_principal_plegable.png");
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_vestibulo_plegable.png");
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13_tienda_plegable.png");
    }

    /** El plegable desplegado tal como se sujeta: ancho, pero algo mas alto que ancho. */
    @Test
    @Config(qualifiers = "es-rES-w750dp-h832dp-420dpi")
    public void mesaEnPlegableDesplegadoMasAltoQueAncho() throws Exception {
        for (String tema : new String[]{Themes.ESTELAR.id, Themes.DATAPAD.id}) {
            JuegoBanco.borrarTodo(app);
            preparar(25);
            MainActivity a = abrir(tema);
            JuegoMesa mesa = mediaPartida(a);
            assertTrue("la mesa de frente del tablero clasico", mesa.deFrente() && !mesa.pareados());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13v_mesa_plegable_vertical_" + tema + ".png");
            mesa.cartas[2].performClick();
            JuegoVistaArnes.idle();
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13v_signo_plegable_vertical_" + tema + ".png");
            mesa.signoCancelar.performClick();
            mesa.cartas[0].performClick();               // +3: 20 justos, gana la ronda
            JuegoVistaArnes.hastaJugador(mesa);
            assertTrue(mesa.cartelVisible());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "13v_fin_ronda_plegable_vertical_" + tema + ".png");
        }
    }

    @Test
    @Config(qualifiers = "es-rES-w914dp-h411dp-land-420dpi")
    public void mesaApaisada() throws Exception {
        preparar(25);
        MainActivity a = abrir(Themes.DATAPAD.id);
        JuegoMesa mesa = mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "14_mesa_apaisada.png");
        mesa.cartas[2].performClick();
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "14_signo_apaisada.png");
        mesa.signoCancelar.performClick();
        mesa.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "14_fin_ronda_apaisada.png");
    }

    /** Una partida avanzada puesta a mano: rondas ganadas de cada uno, quien va por delante y de quien es el turno. */
    private JuegoMesa avanzada(String tema, int turno, String mesaJugador, String mesaRival, boolean rivalPlantado, int ganadasJugador, int ganadasRival) {
        JuegoBanco.borrarTodo(app);
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0100", mesaJugador, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", mesaRival, rivalPlantado);
        h.ganadas = ganadasJugador;
        r.ganadas = ganadasRival;
        assertNotNull(JuegoMedidasArnes.estado(app, 50, turno == JuegoVistaArnes.H ? JuegoPartida.FASE_DECIDIR : JuegoPartida.FASE_ROBAR, turno, false, 4, JuegoPartida.NADIE, h, r));
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        return juego.mesa;
    }

    /** Quien va ganando, de un vistazo: el tanteo, las marcas de rondas, el destello de quien va por delante y la senal de turno. */
    @Test
    public void quienVaGanando() throws Exception {
        for (String tema : new String[]{Themes.DATAPAD.id, Themes.ESTELAR.id}) {
            // El jugador, por delante (16 a 12) y con el turno; en rondas va perdiendo 1 a 2
            JuegoMesa mesa = avanzada(tema, JuegoVistaArnes.H, "9,7", "8,4", false, 1, 2);
            assertTrue(mesa.panel[JuegoVistaArnes.H].delante() && !mesa.panel[JuegoVistaArnes.R].delante());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), "20_ventaja_jugador_" + tema + ".png");
            // El rival, por delante (19 a 12), plantado; el jugador con mas cartas en la rejilla
            mesa = avanzada(tema, JuegoVistaArnes.H, "3,2,4,1,2", "10,9", true, 2, 1);
            assertTrue(mesa.panel[JuegoVistaArnes.R].delante());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), "20_ventaja_rival_" + tema + ".png");
            // El jugador se ha pasado (23) y aun puede salvarse con una carta que reste
            mesa = avanzada(tema, JuegoVistaArnes.H, "9,7,7", "8,4,5", false, 0, 0);
            assertEquals("mas de 20, pero aun decidiendo: el aviso, sin relleno", JuegoTablero.SOBRE, mesa.panel[JuegoVistaArnes.H].marcaTipo());
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), "20_mas_de_veinte_" + tema + ".png");
        }
        // El turno del rival: la mano y los botones del jugador, oscurecidos
        JuegoMesa mesa = avanzada(Themes.NOCHE.id, JuegoVistaArnes.R, "9,7", "8,4", false, 1, 1);
        assertTrue(mesa.panel[JuegoVistaArnes.R].activo());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), "20_turno_rival_noche.png");
    }

    /** El liquido del cristal en movimiento: la misma mesa cada seis segundos, en un tema oscuro y en uno claro. */
    @Test
    public void elLiquidoEnMovimiento() throws Exception {
        for (String tema : new String[]{Themes.NOCHE.id, Themes.DEFAULT.id, Themes.SITH.id}) {
            JuegoBanco.borrarTodo(app);
            preparar(25);
            MainActivity a = abrir(tema);
            JuegoMesa mesa = mediaPartida(a);
            assertTrue(mesa.panel[JuegoVistaArnes.H].moviendo());
            for (int i = 0; i < 4; i++) {
                JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_liquido_" + tema + "_" + i + ".png");
                JuegoVistaArnes.pasar(6000);
            }
        }
    }

    /** Con las letras de ayuda del teclado apagadas, las cartas y los contadores van solo en Aurebesh. */
    @Test
    public void sinLetrasDeAyuda() throws Exception {
        sinAyuda = true;
        try {
            for (String tema : new String[]{Themes.NOCHE.id, Themes.SANTUARIO.id}) {
                JuegoBanco.borrarTodo(app);
                preparar(25);
                MainActivity a = abrir(tema);
                JuegoMesa mesa = mediaPartida(a);
                assertTrue(!mesa.cartas[0].conAyuda());
                JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "17_mesa_sin_ayuda_" + tema + ".png");
                JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
                juego.mostrar(JuegoPantalla.MAZO);
                JuegoVistaArnes.idle();
                JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "17_mazo_sin_ayuda_" + tema + ".png");
            }
        } finally {
            sinAyuda = false;
        }
    }

    /** La pantalla exterior de un plegable de concha (unos 360 x 400 dp): que la mesa no se rompa. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void mesaEnLaTapa() throws Exception {
        preparar(25);
        MainActivity a = abrir(Themes.NOCHE.id);
        JuegoMesa mesa = mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "16_mesa_tapa.png");
        float dp = a.getResources().getDisplayMetrics().density;
        for (JuegoCartaView v : mesa.cartas) assertTrue(v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp) - 1);
        assertTrue(mesa.terminar.getBottom() <= mesa.getHeight());
        assertTrue(mesa.panel[JuegoVistaArnes.H].getBottom() <= mesa.cartas[0].getTop());
        mesa.cartas[2].performClick();
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "16_signo_tapa.png");
        mesa.signoCancelar.performClick();
        mesa.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "16_fin_ronda_tapa.png");
        JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
        juego.atras();
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "16_vestibulo_tapa.png");
    }

    @Test
    @Config(qualifiers = "de-rDE-w360dp-h640dp-xhdpi")
    public void pantallaPequenaEnAleman() throws Exception {
        preparar(25);
        MainActivity a = abrir(Themes.ARENA.id);
        JuegoMesa mesa = mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_mesa_360_de.png");
        mesa.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_fin_ronda_360_de.png");
        JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
        juego.atras();
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_vestibulo_360_de.png");
        JuegoBanco.borrarTodo(app);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_vestibulo_nuevo_360_de.png");
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_tienda_sin_saldo_360_de.png");
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 300).apply();
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        juego.tienda.cartas.get(9).performClick();       // la doble de 4
        JuegoVistaArnes.pasar(400);
        assertTrue(juego.tienda.hojaAbierta());
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_tienda_hoja_360_de.png");
        juego.atras();
        assertTrue(!juego.tienda.hojaAbierta());
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_mazo_360_de.png");
    }

    /** Un telefono de 360 dp con la letra al 130 %: la barra de la mesa entera, las fichas de apuesta y la tienda. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
    public void telefonoEstrechoConLetraGrande() throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        MainActivity a = abrir(Themes.DATAPAD.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_vestibulo_360_letra130.png");
        preparar(25);
        JuegoMesa mesa = mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_mesa_360_letra130.png");
        mesa.cartas[2].performClick();
        JuegoVistaArnes.idle();
        mesa.signoMas.performClick();                    // 21 con la carta ya jugada: se pasa
        JuegoVistaArnes.hastaJugador(mesa);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_fin_ronda_360_letra130.png");
        JuegoBanco.borrarTodo(app);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_tienda_sin_saldo_360_letra130.png");
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "18_reglas_360_letra130.png");
    }

    /** La principal con el marcador en un telefono estrecho: cabecera con el teclado elegido, barra fina y letra grande. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
    public void principalEstrechaConElMarcador() throws Exception {
        tecladoElegido(true);
        MainActivity a = abrir(Themes.ESTELAR.id);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "19_principal_360.png");
        RuntimeEnvironment.setFontScale(1.3f);
        a = abrir(Themes.DATAPAD.id);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "19_principal_360_letra130.png");
    }

    /** Lo mismo en la tapa de un plegable de concha, y la mesa alli con la letra grande. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void tapaConElMarcadorYLetraGrande() throws Exception {
        tecladoElegido(true);
        MainActivity a = abrir(Themes.ESTELAR.id);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "19_principal_tapa.png");
        RuntimeEnvironment.setFontScale(1.3f);
        preparar(25);
        a = abrir(Themes.CONTRASTE.id);
        mediaPartida(a);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "16_mesa_tapa_letra130.png");
    }
}
