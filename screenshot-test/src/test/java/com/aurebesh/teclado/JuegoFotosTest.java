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
 * con el marcador, el vestibulo, la mesa a media partida, la eleccion de signo, el fin de ronda y de partida, la
 * tienda, el mazo y las reglas, en 411 dp con un tema claro y uno oscuro; la mesa ademas en un plegable desplegado
 * (832 x 750), en apaisado, en 360 dp y con el resto de temas. Cada captura comprueba lo minimo que tiene que haber
 * en pantalla para que la foto sea la que dice ser.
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
    }

    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    /** Abre la app con ese tema (cerrando antes la que hubiera: si no, la anterior se rehace al cambiar el tema). */
    private MainActivity abrir(String tema) {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).apply();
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
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 400).apply();
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(2)));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(4)));
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "07_tienda_" + sufijo + ".png");
        juego.tienda.cartas.get(2).performClick();       // con 160 creditos: la confirmacion de compra
        JuegoVistaArnes.idle();
        android.app.AlertDialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        JuegoVistaArnes.idle();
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

    @Test
    public void mesaEnElRestoDeTemas() throws Exception {
        String[] temas = {Themes.NOCHE.id, Themes.IMPERIAL.id, Themes.ARENA.id, Themes.SANTUARIO.id, Themes.SITH.id, Themes.CONTRASTE.id};
        for (String tema : temas) {
            JuegoBanco.borrarTodo(app);
            preparar(100);
            MainActivity a = abrir(tema);
            mediaPartida(a);
            JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "10_mesa_tema_" + tema + ".png");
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
        assertNotNull(juego.pista);
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "12_sin_creditos_claro.png");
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
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_tienda_360_de.png");
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.guardar(JuegoVistaArnes.foto(a), "15_mazo_360_de.png");
    }
}
