package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.RectF;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * El modo chill, medido: se enciende en la pantalla principal del juego y cambia el juego entero (paleta oscura y
 * calida, sea cual sea el tema de la app); sus partidas van sin apuesta y no tocan creditos ni estadisticas; la mesa
 * sigue sola de ronda en ronda y de partida en partida, sin carteles; si nadie la toca se apaga hasta quedar a
 * oscuras y un toque la devuelve; su sonido va aparte, apagado de fabrica y en susurro; y todo se sigue leyendo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoChillTest {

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

    private float dp() { return abierta.get().getResources().getDisplayMetrics().density; }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static double luz(int color) { return AppPalette.luminance(color | 0xFF000000); }

    /** La luz media y la mayor de una captura (0 a 1). */
    private static double[] luces(Bitmap b) {
        double suma = 0, mayor = 0;
        int n = 0;
        for (int y = 0; y < b.getHeight(); y += 3) for (int x = 0; x < b.getWidth(); x += 3) {
            double l = luz(b.getPixel(x, y));
            suma += l;
            mayor = Math.max(mayor, l);
            n++;
        }
        return new double[]{suma / n, mayor};
    }

    // ================================================================== 1) se enciende y cambia el juego entero

    @Test
    public void seEnciendeEnLaPantallaPrincipalDelJuegoYLoCambiaEntero() {
        MainActivity a = abrir(Themes.ESTELAR.id);       // el tema de la app, claro
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        // De fabrica, apagado: el juego de siempre
        assertFalse(JuegoBanco.chill(app));
        assertFalse(juego.chill());
        assertEquals(Themes.ESTELAR.id, juego.ui.pal.themeId);
        assertNotNull("el interruptor esta en la lista", juego.filaChill);
        assertFalse(juego.interruptorChill.isChecked());
        assertEquals(app.getString(R.string.juego_chill) + ". " + app.getString(R.string.juego_chill_resumen), juego.filaChill.getContentDescription().toString());
        assertTrue("48 dp para el dedo", juego.filaChill.getHeight() >= Math.round(48 * dp()));
        assertNotNull(juego.filaTienda);
        assertEquals(5, juego.fichas.size());
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_creditos)));
        double[] antes = luces(JuegoVistaArnes.foto(a));
        assertTrue("con el tema claro, la pagina es clara", antes[0] > 0.5);

        // Encendido: el juego entero cambia en el acto
        juego.filaChill.performClick();
        JuegoVistaArnes.disponer(a);
        assertTrue(JuegoBanco.chill(app));
        assertTrue(juego.chill());
        assertEquals("el juego se pinta con su paleta", Themes.CHILL.id, juego.ui.pal.themeId);
        assertTrue(juego.ui.k.calma);
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertTrue(juego.interruptorChill.isChecked());
        double[] despues = luces(JuegoVistaArnes.foto(a));
        assertTrue("la pagina pasa a ser oscura: luz media " + f(despues[0]), despues[0] < 0.08);
        // El tema de la app no se toca: es solo del juego
        assertEquals(Themes.ESTELAR.id, Prefs.theme(app));
        // No hay nada en juego: ni creditos, ni apuestas que elegir, ni tienda
        assertFalse("sin la tarjeta de creditos", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_creditos)));
        assertTrue(juego.fichas.isEmpty());
        assertNull("sin tienda", juego.filaTienda);
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_chill_titulo)));
        assertTrue("una linea dice que es", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_chill_resumen)));
        assertFalse("y no hay mas que leer: ni el lema", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_lema)));
        assertEquals("el resumen del interruptor lo sigue oyendo un lector de pantalla",
                app.getString(R.string.juego_chill) + ". " + app.getString(R.string.juego_chill_resumen), juego.filaChill.getContentDescription().toString());
        assertNotNull(juego.jugar);
        assertEquals(app.getString(R.string.juego_chill_jugar_a11y), juego.jugar.getContentDescription().toString());
        assertNotNull("el mazo y las reglas siguen a mano", juego.filaMazo);
        assertNotNull(juego.filaReglas);
        // El marcador de pagina y las barras del sistema van con la paleta del juego mientras se ve
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        assertEquals(Themes.CHILL.bg, a.getWindow().getStatusBarColor());
        assertEquals(Themes.CHILL.bg, a.getWindow().getNavigationBarColor());
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        assertEquals("y al volver a los ajustes, las de la app", Themes.ESTELAR.bg, a.getWindow().getStatusBarColor());
        double[] ajustes = luces(JuegoVistaArnes.foto(a));
        assertTrue("los ajustes del teclado siguen con su tema claro", ajustes[0] > 0.5);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        assertEquals(Themes.CHILL.bg, a.getWindow().getStatusBarColor());

        // Se queda guardado: al abrir otra vez la app, sigue puesto
        cerrar();
        a = abrir(Themes.ESTELAR.id);
        juego = JuegoVistaArnes.alJuego(a);
        assertTrue(juego.chill());
        assertEquals(Themes.CHILL.id, juego.ui.pal.themeId);
        assertTrue(juego.interruptorChill.isChecked());

        // Apagado: vuelve el juego de siempre
        juego.filaChill.performClick();
        JuegoVistaArnes.disponer(a);
        assertFalse(JuegoBanco.chill(app));
        assertEquals(Themes.ESTELAR.id, juego.ui.pal.themeId);
        assertNotNull(juego.filaTienda);
        assertEquals(5, juego.fichas.size());
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_creditos)));
        assertEquals(Themes.ESTELAR.bg, a.getWindow().getStatusBarColor());
    }

    @Test
    public void suTemaNoEsUnTemaDelTeclado() {
        for (Themes.Theme t : Themes.ALL) assertNotSame(Themes.CHILL, t);
        assertSame("un id guardado que no es de la lista cae en el de fabrica, tambien el suyo", Themes.DEFAULT, Themes.byId(Themes.CHILL.id));
        assertEquals(app.getString(R.string.juego_chill), app.getString(Themes.CHILL.name));
    }

    // ================================================================== 2) partidas sin apuesta

    @Test
    public void susPartidasNoTocanLosCreditosNiCuentanComoGanadasOPerdidas() {
        int creditos = JuegoBanco.creditos(app);
        assertEquals(JuegoBanco.CREDITOS_INICIALES, creditos);
        // Empezar no descuenta nada
        JuegoPartida p = JuegoBanco.empezarLibre(app, new Random(5));
        assertNotNull(p);
        assertEquals("contra el oponente mas tranquilo", JuegoBanco.NIVEL_LIBRE, p.nivel());
        assertEquals(0, JuegoRival.nivelDeApuesta(5));
        assertTrue(JuegoBanco.libre(app));
        assertTrue(JuegoBanco.enJuego(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertEquals(creditos, JuegoBanco.creditos(app));
        // Se guarda y se recupera como cualquier partida
        p.avanzar();
        JuegoBanco.guardarPartida(app, p);
        JuegoPartida q = JuegoBanco.partidaEnCurso(app);
        assertNotNull(q);
        assertEquals(p.guardar(), q.guardar());
        // Acabarla (aqui, dejandola) no paga ni cobra, ni suma a ganadas o perdidas
        p.abandonar();
        assertTrue(p.terminada());
        assertEquals(0, JuegoBanco.liquidar(app, p));
        assertEquals(creditos, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.perdidas(app));
        assertFalse(JuegoBanco.libre(app));
        assertFalse(JuegoBanco.enJuego(app));
        assertNull(JuegoBanco.partidaEnCurso(app));

        // Con una apuesta en juego no se empieza una sin apuesta: esa va antes
        assertNotNull(JuegoBanco.empezar(app, 10, new Random(1)));
        assertNull(JuegoBanco.empezarLibre(app, new Random(2)));
        assertFalse(JuegoBanco.libre(app));
        assertEquals(10, JuegoBanco.apuestaEnCurso(app));
        // Y apostar con una sin apuesta a medias la da por dejada
        JuegoBanco.borrarTodo(app);
        assertNotNull(JuegoBanco.empezarLibre(app, new Random(2)));
        assertNotNull(JuegoBanco.empezar(app, 5, new Random(3)));
        assertFalse(JuegoBanco.libre(app));
        assertEquals(5, JuegoBanco.apuestaEnCurso(app));
        // Una partida sin apuesta que no se puede leer se olvida sin mas
        JuegoBanco.borrarTodo(app);
        assertNotNull(JuegoBanco.empezarLibre(app, new Random(2)));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("partida", "{no es una partida").apply();
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertFalse(JuegoBanco.libre(app));
        assertEquals(JuegoBanco.CREDITOS_INICIALES, JuegoBanco.creditos(app));
    }

    @Test
    public void laMesaDeUnaPartidaSinApuestaNoEnsenaApuestaNiAbandonarYSeDejaSinPreguntar() {
        JuegoMesa m = mesaLibre(Themes.NOCHE.id);
        JuegoPantalla juego = juego();
        assertTrue(m.chill && m.libre);
        assertTrue(JuegoBanco.libre(app));
        assertEquals(JuegoBanco.CREDITOS_INICIALES, JuegoBanco.creditos(app));
        assertEquals("sin apuesta que ensenar", View.GONE, ((View) m.cifraApuesta.getParent()).getVisibility());
        assertEquals("ni el numero de ronda", View.GONE, ((View) m.cifraRonda.getParent()).getVisibility());
        // Las rondas ganadas se ven y se oyen en el tanteo
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        assertEquals(app.getString(R.string.juego_rondas_marcador, 0, app.getString(R.string.juego_rival), 0), m.tanteo.getContentDescription().toString());
        assertFalse("ni nada que abandonar", m.abandonar.getVisibility() == View.VISIBLE);
        // Los accesos y la mano del oponente, como siempre
        assertEquals(View.VISIBLE, m.manoRival.getVisibility());
        for (JuegoAcceso acceso : m.acceso) assertEquals(View.VISIBLE, acceso.getVisibility());
        // Salir con la flecha la deja a medias: el vestibulo la ofrece para seguir, sin apuesta
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        int enMesa = m.partida().enMesa(H);
        assertTrue(juego.atras());
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertTrue(JuegoBanco.libre(app));
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_chill_en_curso, 0, 0)));
        assertNotNull(juego.continuar);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(abierta.get());
        assertNotNull(juego.mesa);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertEquals("sigue donde iba", enMesa, juego.mesa.partida().enMesa(H));
        // Dejarla del todo no pregunta nada (no hay nada que perder) y no cuenta
        assertTrue(juego.atras());
        JuegoVistaArnes.disponer(abierta.get());
        assertNotNull(juego.abandonar);
        juego.abandonar.performClick();
        JuegoVistaArnes.disponer(abierta.get());
        assertNull("sin dialogo", org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());
        assertFalse(JuegoBanco.enJuego(app));
        assertEquals(JuegoBanco.CREDITOS_INICIALES, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.perdidas(app));
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertTrue("y el vestibulo ofrece otra partida tranquila", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_chill_titulo)));
    }

    // ================================================================== 3) la mesa sigue sola, sin carteles

    @Test
    public void acabadaUnaRondaLaSiguienteEmpiezaSolaYSinCartel() {
        JuegoBanco.ponerChill(app, true);
        JuegoMesa m = mesaPreparada(Themes.NOCHE.id);
        JuegoPartida p = m.partida();
        assertTrue(m.chill);
        assertFalse("la partida preparada lleva su apuesta: el modo es de la mesa, no de la partida", m.libre);
        // 7 + 4 + 6 + 3 = 20; el oponente se planta con 17: gana la ronda el jugador
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(1, p.ronda());
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(700);
        assertEquals("la ronda acabo", JuegoPartida.FASE_RONDA, p.fase());
        assertEquals(1, p.rondasGanadas(H));
        // Sin cartel: lo dicen los paneles y el tanteo; la mano y los botones siguen en su sitio, apagados
        assertFalse(m.cartelVisible());
        assertEquals(JuegoTablero.GANA, m.panel[H].estadoTipo());
        assertEquals(JuegoTablero.PIERDE, m.panel[EL].estadoTipo());
        assertEquals(1, m.tanteo.rondas(H));
        assertEquals(View.VISIBLE, m.terminar.getVisibility());
        assertEquals(View.VISIBLE, m.plantar.getVisibility());
        assertFalse(m.terminar.isEnabled() || m.plantar.isEnabled());
        for (JuegoCartaView c : m.cartas) assertEquals(View.VISIBLE, c.getVisibility());
        // Un lector de pantalla lo oye igual: el resultado se dice
        assertTrue(m.cartel.getContentDescription().toString().contains(app.getString(R.string.juego_ronda_ganada)));
        // Aun no ha pasado la pausa: la ronda siguiente no ha empezado
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_PAUSA_RONDA - 1200);
        assertEquals(1, p.ronda());
        assertEquals(JuegoPartida.FASE_RONDA, p.fase());
        // Pasada la pausa, empieza sola: nadie ha tocado nada
        JuegoVistaArnes.pasar(1200);
        JuegoVistaArnes.hastaJugador(m);
        assertEquals("la ronda 2, sin tocar nada", 2, p.ronda());
        assertTrue(p.esperaHumano());
        assertFalse(m.cartelVisible());
        assertEquals(JuegoTablero.TURNO, m.panel[H].estadoTipo());
        assertTrue(m.terminar.isEnabled());

        // Fuera del modo chill, la misma ronda acabada espera con su cartel
        limpiar();
        m = mesaPreparada(Themes.NOCHE.id);
        assertFalse(m.chill);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.cartelVisible());
        JuegoVistaArnes.pasar(3 * JuegoMesa.CHILL_PAUSA_RONDA);
        assertTrue("y no sigue sola", m.cartelVisible());
        assertEquals(1, m.partida().ronda());
    }

    @Test
    public void acabadaLaPartidaEmpiezaOtraSolaSinApuesta() {
        // El jugador lleva dos rondas y va a ganar la tercera: 17 en la mesa y un +3 en la mano
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "9,8", false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,7", true);
        h.ganadas = 2;
        assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 3, EL, h, r));
        assertEquals(JuegoBanco.CREDITOS_INICIALES - 25, JuegoBanco.creditos(app));
        JuegoBanco.ponerChill(app, true);
        MainActivity a = abrir(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        JuegoMesa primera = juego.mesa;
        assertNotNull(primera);
        assertTrue(primera.partida().esperaHumano());
        primera.cartas[0].performClick();                 // +3: 20 justos, gana la ronda y la partida
        JuegoVistaArnes.pasar(700);
        assertTrue(primera.partida().terminada());
        assertEquals(H, primera.partida().ganador());
        // La apuesta de esa partida se liquida como siempre, y sin cartel
        assertEquals(JuegoBanco.CREDITOS_INICIALES + 25, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.ganadas(app));
        assertFalse(primera.cartelVisible());
        assertEquals(JuegoTablero.GANA, primera.panel[H].estadoTipo());
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        // Aun no: la mesa deja ver como acabo
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_PAUSA_PARTIDA - 1500);
        assertSame(primera, juego.mesa);
        // Pasada la pausa, otra partida empieza sola, sin pasar por el vestibulo y sin apuesta
        JuegoVistaArnes.pasar(1600);
        JuegoVistaArnes.disponer(a);
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        assertNotNull(juego.mesa);
        assertNotSame("una mesa nueva", primera, juego.mesa);
        assertTrue(juego.mesa.libre && juego.mesa.chill);
        assertTrue(JuegoBanco.libre(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertFalse(juego.mesa.partida().terminada());
        assertEquals(0, juego.mesa.partida().rondasGanadas(H));
        assertEquals("los creditos no se han movido mas", JuegoBanco.CREDITOS_INICIALES + 25, JuegoBanco.creditos(app));
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());

        // Si entre tanto se sale de la mesa, no empieza nada sola
        JuegoBanco.borrarTodo(app);
        JuegoBanco.ponerChill(app, true);
        h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "9,8", false);
        r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,7", true);
        h.ganadas = 2;
        assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 3, EL, h, r));
        cerrar();
        a = abrir(Themes.NOCHE.id);
        juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        juego.mesa.cartas[0].performClick();
        JuegoVistaArnes.pasar(700);
        assertTrue(juego.mesa.partida().terminada());
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        JuegoVistaArnes.pasar(3 * JuegoMesa.CHILL_PAUSA_PARTIDA);
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertFalse(JuegoBanco.enJuego(app));
    }

    // ================================================================== 4) se apaga sola

    @Test
    public void siNadieLaTocaSeApagaPocoAPocoYUnToqueLaDevuelveSinJugarNada() {
        JuegoMesa m = mesaLibre(Themes.NOCHE.id);
        MainActivity a = abierta.get();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoPartida p = m.partida();
        JuegoVistaArnes.tocar(a, m.tanteo, 0.5f, 0.5f);   // un toque cualquiera: el reloj empieza a contar desde aqui
        assertEquals(0f, m.sueno(), 0f);
        Bitmap despierta = JuegoVistaArnes.foto(a);
        double luzDespierta = luces(despierta)[0];
        // Mientras no pasa el tiempo de espera, nada
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS - 2000);
        assertEquals(0f, m.sueno(), 0f);
        assertEquals(1f, pg.marcador().getAlpha(), 0f);
        assertTrue(m.goteando());
        // Despues se va apagando, despacio: a mitad de camino esta a medias
        JuegoVistaArnes.pasar(2000 + JuegoMesa.CHILL_APAGA_MS / 2);
        assertTrue("a medio apagar: " + m.sueno(), m.sueno() > 0.3f && m.sueno() < 0.7f);
        assertFalse(m.dormida());
        double luzMedia = luces(JuegoVistaArnes.foto(a))[0];
        assertTrue("se ve mas oscura: " + f(luzMedia) + " frente a " + f(luzDespierta), luzMedia < luzDespierta * 0.75);
        assertEquals("el marcador de pagina se apaga con ella", 1f - m.sueno(), pg.marcador().getAlpha(), 0.01f);
        // Y acaba a oscuras del todo y quieta
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_APAGA_MS / 2 + 2000);
        assertEquals(1f, m.sueno(), 0f);
        assertTrue(m.dormida());
        assertFalse("ya no se mueve nada", m.goteando());
        assertEquals(0f, pg.marcador().getAlpha(), 0.01f);
        Bitmap oscura = JuegoVistaArnes.foto(a);
        android.graphics.Rect zona = JuegoMedidasArnes.enPantalla(m);
        double mayor = 0;
        for (int y = zona.top; y < zona.bottom; y += 2) for (int x = zona.left; x < zona.right; x += 2) mayor = Math.max(mayor, luz(oscura.getPixel(x, y)));
        assertTrue("la mesa, negra del todo: el punto mas claro da " + mayor, mayor < 0.001);
        // Y asi se queda: no hay nada programado que la despierte ni la haga sonar
        JuegoVistaArnes.pasar(5 * 60 * 1000);
        assertTrue(m.dormida());
        assertTrue(p.esperaHumano());

        // Un toque la devuelve en el acto... y ese toque no juega nada, aunque caiga en un boton
        int enMesa = p.enMesa(H);
        JuegoVistaArnes.tocar(a, m.terminar, 0.5f, 0.5f);
        assertEquals(0f, m.sueno(), 0f);
        assertFalse(m.dormida());
        assertTrue("el liquido vuelve a moverse", m.goteando());
        assertEquals(1f, pg.marcador().getAlpha(), 0f);
        assertTrue("el toque que la despierta no termina el turno", p.esperaHumano());
        assertEquals(enMesa, p.enMesa(H));
        assertTrue(luces(JuegoVistaArnes.foto(a))[0] > luzDespierta * 0.9);
        // El siguiente ya juega
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS + 100);
        JuegoVistaArnes.tocar(a, m.terminar, 0.5f, 0.5f);
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(enMesa + 1, p.enMesa(H));

        // Apenas empezada a apagar, un toque en un boton si cuenta (y la despierta)
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 5);
        assertTrue("apenas atenuada: " + m.sueno(), m.sueno() > 0f && m.sueno() < JuegoMesa.CHILL_SORDA);
        enMesa = p.enMesa(H);
        JuegoVistaArnes.tocar(a, m.terminar, 0.5f, 0.5f);
        assertEquals(0f, m.sueno(), 0f);
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(enMesa + 1, p.enMesa(H));

        // Al salir de la mesa a medio apagar, el marcador vuelve
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 2);
        assertTrue(pg.marcador().getAlpha() < 0.8f);
        assertTrue(juego().atras());
        assertEquals(1f, pg.marcador().getAlpha(), 0f);
    }

    @Test
    public void fueraDelModoChillLaMesaNoSeApagaNunca() {
        JuegoMesa m = mesaPreparada(Themes.NOCHE.id);
        assertFalse(m.chill);
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS + 60000);
        assertEquals(0f, m.sueno(), 0f);
        assertFalse(m.dormida());
        assertTrue(m.goteando());
        assertEquals(1f, JuegoVistaArnes.paginador(abierta.get()).marcador().getAlpha(), 0f);
    }

    // ================================================================== 5) su sonido

    @Test
    public void suSonidoVaAparteApagadoDeFabricaYEnSusurro() {
        // El del juego normal, encendido de fabrica; el del modo chill, apagado
        assertTrue(JuegoBanco.sonido(app));
        JuegoBanco.ponerChill(app, true);
        assertFalse("en modo chill, de fabrica, silencio", JuegoBanco.sonido(app));
        // Cada uno guarda el suyo
        JuegoBanco.ponerSonido(app, true);
        assertTrue(JuegoBanco.sonido(app));
        JuegoBanco.ponerChill(app, false);
        assertTrue(JuegoBanco.sonido(app));
        JuegoBanco.ponerSonido(app, false);
        assertFalse(JuegoBanco.sonido(app));
        JuegoBanco.ponerChill(app, true);
        assertTrue("apagar el del juego normal no apaga el del modo chill", JuegoBanco.sonido(app));
        JuegoBanco.ponerSonido(app, false);
        JuegoBanco.ponerChill(app, false);
        JuegoBanco.ponerSonido(app, true);

        // En la mesa: el acceso del sonido dice y cambia el del modo puesto, y lo que suena, suena en susurro
        JuegoBanco.ponerChill(app, true);
        MainActivity a = abrir(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertFalse("el interruptor del vestibulo, apagado", juego.sonido.isChecked());
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoMesa m = juego.mesa;
        JuegoVistaArnes.hastaJugador(m);
        JuegoAcceso altavoz = m.acceso[JuegoAcceso.SONIDO];
        assertFalse(altavoz.encendido());
        JuegoSonido.olvidar();
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        // (el registro apunta lo pedido; con el sonido apagado no se pide nada)
        assertTrue("en silencio no suena nada", JuegoSonido.registro().isEmpty());
        altavoz.performClick();
        assertTrue(JuegoBanco.sonido(app));
        assertTrue(altavoz.encendido());
        assertFalse(JuegoSonido.registro().isEmpty());
        assertEquals("y suena muy bajo", JuegoSonido.FUERZA_CHILL, JuegoSonido.susurro(), 0f);
        assertTrue(JuegoSonido.FUERZA_CHILL <= 0.35f && JuegoSonido.FUERZA_CHILL >= 0.15f);
        // Al apagar el modo, el sonido del juego normal sigue como estaba y a su fuerza
        assertTrue(juego.atras());
        juego.filaChill.performClick();
        JuegoVistaArnes.disponer(a);
        assertFalse(juego.chill());
        assertTrue(juego.sonido.isChecked());
        JuegoSonido.tocar(a, JuegoSonido.TOQUE);
        assertEquals(1f, JuegoSonido.susurro(), 0f);
    }

    // ================================================================== 6) su paleta: oscura, calida y legible

    /** Del rojo al amarillo: el rojo es el canal mas alto y el azul el mas bajo. */
    private static boolean calido(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return r >= g && g >= b;
    }

    /** Sin azul: su canal azul es cero. */
    private static boolean sinAzul(int c) {
        return (c & 255) == 0;
    }

    private static float tono(int c) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(c | 0xFF000000, hsv);
        return hsv[0];
    }

    private static double lin(int v) {
        double x = v / 255.0;
        return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
    }

    /**
     * De una captura, en luz lineal de 0 a 1: la luz media, la luz azul media, el mayor canal azul de sus puntos (de
     * 0 a 255) y una estimacion de lo que estimula al reloj interno (la melanopsina del ojo responde sobre todo al
     * azul, bastante menos al verde y casi nada al rojo: aqui, con pesos tipicos de los tres colores de una pantalla,
     * 0,69 el azul, 0,30 el verde y 0,01 el rojo). Es una estimacion para comparar paletas entre si, no una medida
     * de la luz que da un telefono.
     */
    private static double[] luzAzul(Bitmap b) {
        double luzMedia = 0, azul = 0, reloj = 0;
        int n = 0, mayor = 0;
        for (int y = 0; y < b.getHeight(); y += 3) for (int x = 0; x < b.getWidth(); x += 3) {
            int c = b.getPixel(x, y), r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
            luzMedia += 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(bl);
            azul += lin(bl);
            reloj += 0.01 * lin(r) + 0.30 * lin(g) + 0.69 * lin(bl);
            mayor = Math.max(mayor, bl);
            n++;
        }
        return new double[]{luzMedia / n, azul / n, mayor, reloj / n};
    }

    /**
     * La paleta del modo chill esta hecha para la ultima hora del dia: poca luz y ni un punto de azul. La luz azul
     * es la que mas despierta y la verde la sigue de lejos; la roja, casi nada. Todos sus colores van del rojo al
     * amarillo con el canal azul a cero, y nada es blanco: ni lo escrito ni los brillos del cristal.
     */
    @Test
    public void suPaletaVaALaLuzDeUnasBrasasSinNadaDeAzulYConPocaLuz() {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CHILL), 2.625f);
        JuegoCristal noche = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        assertTrue(k.calma);
        assertFalse(noche.calma);
        assertTrue("fondo casi negro: " + luz(k.fondo), luz(k.fondo) < 0.012);
        int[] colores = {k.fondo, k.tinta, k.tenue, k.acento, k.acentoTrazo, k.claro, k.lumbre, k.relleno | 0xFF000000, k.bien, k.mal,
                k.azul | 0xFF000000, k.rojo | 0xFF000000, k.sobreRelleno, k.sobreTinte};
        for (int c : colores) {
            assertTrue("del rojo al amarillo: " + Integer.toHexString(c), calido(c));
            assertTrue("sin azul: " + Integer.toHexString(c), sinAzul(c));
        }
        assertTrue("lo mas claro que se escribe no es blanco: " + Integer.toHexString(k.claro), k.claro != 0xFFFFFFFF && luz(k.claro) < 0.75);
        assertTrue("ni lo es la luz del cristal: " + Integer.toHexString(k.lumbre), k.lumbre != 0xFFFFFFFF);
        assertEquals(0xFFFFFFFF, noche.lumbre);
        assertEquals(0xFFFFFFFF, noche.claro);
        assertEquals(k.claro, k.sobreTinte);
        // Las cartas que suman y las que restan ya no son azul y rojo: bronce y vino, que se distinguen (y llevan su signo)
        float bronce = tono(k.azul), vino = tono(k.rojo);
        assertTrue("las que suman, en ambar tostado: tono " + bronce, bronce >= 22f && bronce <= 48f);
        assertTrue("las que restan, en rojo hondo: tono " + vino, vino <= 16f || vino >= 350f);
        assertTrue("y no se confunden: " + bronce + " y " + vino, Math.abs(bronce - (vino > 180f ? vino - 360f : vino)) >= 15f);
        assertTrue("la cifra se lee sobre las dos", AppPalette.contrast(k.claro, JuegoCristal.sobre(k.azul, k.fondo)) >= 4.5
                && AppPalette.contrast(k.claro, JuegoCristal.sobre(k.rojo, k.fondo)) >= 4.5);
        // Los estados no llevan relleno ni anillo: lo que pide algo o sale bien va en la tinta y lo demas, tenue. La tinta
        // es claramente mas clara, y ninguna de las dos pasa de lo que hace falta para leerse
        assertTrue("la tinta, mas clara que lo tenue: " + f(luz(k.tinta)) + " y " + f(luz(k.tenue)), luz(k.tinta) > luz(k.tenue) * 1.05);
        // El total de quien se pasa va mas rojo que los demas
        assertTrue("el aviso, hacia el rojo: tonos " + tono(k.mal) + " y " + tono(k.tinta), tono(k.mal) < tono(k.tinta) - 2f);
        // El boton principal es una brasa apagada: se lee, se recorta por su filo y no da mas luz que una carta
        int boton = JuegoCristal.sobre(k.relleno, k.fondo);
        assertTrue("su rotulo se lee", AppPalette.contrast(k.sobreRelleno, boton) >= 4.5);
        assertTrue("su filo lo recorta de la pagina", AppPalette.contrast(k.rellenoAnillo, k.fondo) >= 3.0);
        assertTrue(calido(k.rellenoAnillo) && sinAzul(k.rellenoAnillo));
        assertTrue("apagado: " + luz(boton), luz(boton) < 0.03);
        assertTrue("la tinta se lee con holgura y sin deslumbrar: " + f(AppPalette.contrast(k.tinta, k.fondo)),
                AppPalette.contrast(k.tinta, k.fondo) >= 5.5 && luz(k.tinta) < 0.4);
        assertTrue(AppPalette.contrast(k.tenue, k.fondo) >= 4.5);

        // En pantalla: la mesa, el fin de ronda, el vestibulo y las reglas dan poca luz y casi nada de azul, sea
        // cual sea el tema de la app; mucho menos que con los temas oscuros de siempre
        double[] deNoche;
        {
            JuegoMesa m = mesaPreparada(Themes.NOCHE.id);
            deNoche = luzAzul(JuegoVistaArnes.foto(abierta.get()));
            assertFalse(m.chill);
        }
        for (Themes.Theme tema : new Themes.Theme[]{Themes.ESTELAR, Themes.DATAPAD, Themes.SITH}) {
            limpiar();
            JuegoMesa m = mesaLibre(tema.id);
            assertTrue(m.k().calma);
            List<Bitmap> fotos = new ArrayList<>();
            List<String> nombres = new ArrayList<>();
            fotos.add(JuegoVistaArnes.foto(abierta.get()));
            nombres.add("mesa");
            m.cartas[0].performClick();                  // una carta jugada: su cristal de color, en la rejilla
            JuegoVistaArnes.pasar(700);
            fotos.add(JuegoVistaArnes.foto(abierta.get()));
            nombres.add("mesa con carta jugada");
            juego().mostrar(JuegoPantalla.REGLAS);
            JuegoVistaArnes.disponer(abierta.get());
            fotos.add(JuegoVistaArnes.foto(abierta.get()));
            nombres.add("reglas");
            juego().mostrar(JuegoPantalla.VESTIBULO);
            JuegoVistaArnes.disponer(abierta.get());
            fotos.add(JuegoVistaArnes.foto(abierta.get()));
            nombres.add("vestibulo");
            juego().mostrar(JuegoPantalla.MAZO);
            JuegoVistaArnes.disponer(abierta.get());
            fotos.add(JuegoVistaArnes.foto(abierta.get()));
            nombres.add("mazo");
            for (int n = 0; n < fotos.size(); n++) {
                double[] l = luzAzul(fotos.get(n));
                String donde = tema.id + ", " + nombres.get(n);
                System.out.println(String.format(Locale.ROOT, "MEDIDA chill %s: luz media %.4f, azul medio %.5f, mayor canal azul %.0f, reloj (est.) %.4f; Noche: luz %.4f, azul %.4f, reloj %.4f",
                        donde, l[0], l[1], l[2], l[3], deNoche[0], deNoche[1], deNoche[3]));
                assertTrue(donde + ": poca luz: " + f(l[0]), l[0] < 0.07);
                assertTrue(donde + ": ni un punto de azul: el mayor canal azul da " + l[2] + " de 255", l[2] <= 6);
                assertTrue(donde + ": azul medio " + l[1], l[1] < 0.0005);
                if (n == 0) {
                    assertTrue(donde + ": cientos de veces menos azul que el tema Noche (" + l[1] + " frente a " + deNoche[1] + ")", l[1] < deNoche[1] / 300);
                    assertTrue(donde + ": y, contando tambien el verde, mas de doce veces menos de lo que despierta (" + l[3] + " frente a " + deNoche[3] + ")",
                            l[3] < deNoche[3] / 12);
                    assertTrue(donde + ": con menos de la mitad de luz", l[0] < deNoche[0] / 2);
                }
            }
        }
    }

    private static RectF letra(RectF pastilla, RectF icono) {
        float alto = pastilla.height();
        return new RectF(icono.left, pastilla.centerY() - alto * 0.24f, pastilla.right - alto * 0.42f, pastilla.centerY() + alto * 0.24f);
    }

    @Test
    public void conSuPaletaTodoSeSigueLeyendo() {
        List<String> fallos = new ArrayList<>();
        JuegoMesa m = mesaLibre(Themes.ESTELAR.id);
        MainActivity a = abierta.get();
        // Los contadores, los rotulos de los botones y las cifras de las cartas de mano
        Bitmap b = JuegoVistaArnes.foto(a);
        for (int j = 0; j < 2; j++) {
            double c = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[j], m.panel[j].rectContador())).contraste;
            if (c < 4.5) fallos.add("contador del panel " + j + ": " + f(c) + ":1");
        }
        for (View v : new View[]{m.terminar, m.plantar}) {
            android.graphics.Rect r = JuegoMedidasArnes.enPantalla(v);
            r.inset(r.width() / 5, r.height() / 4);
            double c = JuegoMedidasArnes.medir(b, r).contraste;
            if (c < 4.5) fallos.add("rotulo de " + ((android.widget.Button) v).getText() + ": " + f(c) + ":1");
        }
        for (int i = 0; i < m.cartas.length; i++) {
            RectF carta = m.cartas[i].rectCarta();
            RectF cifra = new RectF(carta.left + carta.width() * 0.15f, carta.top + carta.height() * 0.28f, carta.right - carta.width() * 0.15f, carta.top + carta.height() * 0.58f);
            double c = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.cartas[i], cifra)).contraste;
            if (c < 4.5) fallos.add("cifra de la carta de mano " + i + ": " + f(c) + ":1");
        }
        // Los estados (un dibujo y un texto), en los dos paneles
        int[] tipos = {JuegoTablero.TURNO, JuegoTablero.PLANTADO, JuegoTablero.VEINTE, JuegoTablero.SOBRE, JuegoTablero.PASADO, JuegoTablero.GANA,
                JuegoTablero.PIERDE, JuegoTablero.EMPATE};
        String[] textos = {app.getString(R.string.juego_turno_tu), app.getString(R.string.juego_marca_plantado), app.getString(R.string.juego_marca_veinte),
                app.getString(R.string.juego_marca_sobre), app.getString(R.string.juego_marca_pasado_tu), app.getString(R.string.juego_marca_gana_tu),
                app.getString(R.string.juego_marca_pierde_tu), app.getString(R.string.juego_marca_empate)};
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            for (int n = 0; n < tipos.length; n++) {
                if (tipos[n] == JuegoTablero.TURNO) t.estado(true, false, "", JuegoTablero.SIN_MARCA, textos[n], 0);
                else t.estado(false, tipos[n] == JuegoTablero.GANA, textos[n], tipos[n], "", 0);
                JuegoVistaArnes.idle();
                JuegoVistaArnes.pasar(JuegoTablero.BOTE_MARCA_MS + 60);
                RectF r = t.rectEstado();
                assertNotNull(r);
                double c = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(a), JuegoMedidasArnes.enPantalla(t, letra(r, t.rectIconoEstado()))).contraste;
                if (c < 4.5) fallos.add("panel " + j + ", pastilla «" + textos[n] + "»: " + f(c) + ":1");
            }
        }
        // El vestibulo: el titulo y el texto de la partida tranquila, y el rotulo de Jugar
        JuegoPantalla juego = juego();
        assertTrue(juego.atras());
        juego.abandonar.performClick();
        JuegoVistaArnes.disponer(a);
        b = JuegoVistaArnes.foto(a);
        for (String s : new String[]{app.getString(R.string.juego_chill_titulo), app.getString(R.string.juego_chill), app.getString(R.string.juego_chill_resumen)}) {
            View v = JuegoVistaArnes.conTexto(juego, s);
            assertNotNull(s, v);
            double c = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(v)).contraste;
            if (c < 4.5) fallos.add("vestibulo, «" + s + "»: " + f(c) + ":1");
        }
        android.graphics.Rect jr = JuegoMedidasArnes.enPantalla(juego.jugar);
        jr.inset(jr.width() / 3, jr.height() / 4);
        double cj = JuegoMedidasArnes.medir(b, jr).contraste;
        if (cj < 4.5) fallos.add("vestibulo, rotulo de Jugar: " + f(cj) + ":1");
        assertTrue("con la paleta del modo chill todo se lee a 4,5:1 (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    // ================================================================== 7) y se explica

    @Test
    public void lasReglasLoExplicanEnLosTresIdiomas() {
        for (String idioma : new String[]{"es-rMX", "en-rUS", "de-rDE"}) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idioma + "-w411dp-h914dp-port-420dpi");
            MainActivity a = abrir(Themes.NOCHE.id);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            juego.filaReglas.performClick();
            JuegoVistaArnes.disponer(a);
            assertTrue(idioma + ": las reglas tienen su apartado", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_reglas_9_t)));
            assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_reglas_9)));
            assertFalse(idioma + ": sin huecos de formato", app.getString(R.string.juego_reglas_9).contains("%"));
            for (int id : new int[]{R.string.juego_chill, R.string.juego_chill_resumen, R.string.juego_chill_titulo,
                    R.string.juego_chill_jugar_a11y, R.string.juego_chill_dormida, R.string.juego_chill_despierta, R.string.juego_chill_otra,
                    R.string.juego_chill_si, R.string.juego_chill_no}) {
                assertTrue(idioma + ": texto " + id, app.getString(id).trim().length() > 3);
            }
            assertTrue(app.getString(R.string.juego_chill_en_curso, 1, 2).contains("1") && app.getString(R.string.juego_chill_en_curso, 1, 2).contains("2"));
        }
    }
}
