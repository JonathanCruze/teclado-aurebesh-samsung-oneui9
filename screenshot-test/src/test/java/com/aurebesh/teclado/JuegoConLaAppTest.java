package com.aurebesh.teclado;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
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

import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El juego conviviendo con la app: el marcador de pagina no tapa nada de la pantalla principal (cabecera con el
 * teclado elegido, cabecera de instalacion nueva y barra fina con la lupa; en un telefono estrecho, con la letra
 * grande y en la tapa de un plegable); con una busqueda a la vista no se pasa de pagina ni hay marcador; los toques
 * de los accesos rapidos siguen siendo suyos; el resultado del buscador lleva al juego, y el engrane del teclado
 * (que pide la pagina del asistente con la app abierta) saca del juego sin perder la partida.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoConLaAppTest {

    private Application app;
    private ActivityController<MainActivity> ctl;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(21);
        elegido(true);
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        RuntimeEnvironment.setFontScale(1f);
        org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        elegido(true);
    }

    private void elegido(boolean si) {
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, si ? app.getPackageName() + "/.AurebeshIME" : null);
    }

    private MainActivity abrir() {
        cerrar();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private void cerrar() {
        if (ctl != null) ctl.pause().stop().destroy();
        ctl = null;
    }

    private static Object campo(MainActivity a, String nombre) {
        try {
            Field f = MainActivity.class.getDeclaredField(nombre);
            f.setAccessible(true);
            return f.get(a);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ el marcador no tapa nada

    /**
     * Pinta la principal sin el marcador y mira lo que queda debajo de su pastilla (con 4 dp de respiro alrededor):
     * tiene que ser fondo liso. Devuelve cuantos pixeles de ahi no son del color del fondo.
     */
    private static int tapados(MainActivity a) {
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoMarcador m = pg.marcador();
        assertEquals("el marcador esta a la vista", View.VISIBLE, m.getVisibility());
        float dp = a.getResources().getDisplayMetrics().density;
        m.setAlpha(0f);
        Bitmap b = JuegoVistaArnes.foto(a);
        m.setAlpha(1f);
        int[] suya = new int[2];
        m.getLocationInWindow(suya);
        RectF r = m.rectPastilla();
        r.offset(suya[0], suya[1]);
        r.inset(-4 * dp, -4 * dp);
        int x0 = Math.max(0, Math.round(r.left)), x1 = Math.min(b.getWidth() - 1, Math.round(r.right));
        int y0 = Math.max(0, Math.round(r.top)), y1 = Math.min(b.getHeight() - 1, Math.round(r.bottom));
        int fondo = b.getPixel(x1, y0);
        int distintos = 0;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int c = b.getPixel(x, y);
                int d = Math.abs(((c >> 16) & 255) - ((fondo >> 16) & 255)) + Math.abs(((c >> 8) & 255) - ((fondo >> 8) & 255)) + Math.abs((c & 255) - (fondo & 255));
                if (d > 18) distintos++;
            }
        }
        return distintos;
    }

    private void elMarcadorNoTapaNada(String donde) {
        // Con el teclado elegido: cabecera compacta arriba del todo
        elegido(true);
        MainActivity a = abrir();
        assertEquals(donde + ": bajo el marcador, en la cabecera con el teclado elegido", 0, tapados(a));
        // Lista desplazada: la barra fina con el titulo y la lupa
        ScrollView lista = (ScrollView) campo(a, "scroll");
        lista.scrollTo(0, Math.round(500 * a.getResources().getDisplayMetrics().density));
        JuegoVistaArnes.pasar(600);
        assertEquals(donde + ": bajo el marcador, con la barra fina", 0, tapados(a));
        // Instalacion nueva: cabecera grande con el lema
        elegido(false);
        a = abrir();
        assertEquals(donde + ": bajo el marcador, en la cabecera de instalacion nueva", 0, tapados(a));
    }

    @Test
    public void elMarcadorNoTapaNadaDeLaPrincipal() {
        elMarcadorNoTapaNada("411 dp");
        RuntimeEnvironment.setFontScale(1.3f);
        elMarcadorNoTapaNada("411 dp, letra al 130 %");
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
    public void elMarcadorNoTapaNadaEnUnTelefonoEstrecho() {
        elMarcadorNoTapaNada("360 dp");
        RuntimeEnvironment.setFontScale(1.3f);
        elMarcadorNoTapaNada("360 dp, letra al 130 %");
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void elMarcadorNoTapaNadaEnLaTapa() {
        elMarcadorNoTapaNada("tapa");
    }

    @Test
    @Config(qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void elMarcadorNoTapaNadaEnUnPlegableDesplegado() {
        elMarcadorNoTapaNada("plegable");
    }

    @Test
    @Config(qualifiers = "es-rMX-w914dp-h411dp-land-420dpi")
    public void elMarcadorNoTapaNadaEnApaisado() {
        elMarcadorNoTapaNada("apaisado");
    }

    // ------------------------------------------------------------------ buscador

    private static void deslizar(JuegoPaginador pg, float yFraccion) {
        float y = pg.getHeight() * yFraccion;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
    }

    @Test
    public void conUnaBusquedaALaVistaNoSePasaDePaginaNiHayMarcador() {
        MainActivity a = abrir();
        a.setPanelOpen(false);
        JuegoVistaArnes.disponer(a);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        EditText buscador = (EditText) campo(a, "searchField");
        buscador.setText("tema");
        JuegoVistaArnes.pasar(400);
        JuegoVistaArnes.disponer(a);
        assertEquals("buscando no hay marcador", View.GONE, pg.marcador().getVisibility());
        deslizar(pg, 0.5f);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull("ni se crea el juego", pg.juego());
        assertEquals("la busqueda sigue puesta", "tema", buscador.getText().toString());
        // Atras borra la busqueda; con la principal otra vez a la vista vuelven el marcador y el gesto
        a.onBackPressed();
        JuegoVistaArnes.pasar(400);
        JuegoVistaArnes.disponer(a);
        assertEquals("", buscador.getText().toString());
        assertEquals(View.VISIBLE, pg.marcador().getVisibility());
        deslizar(pg, 0.5f);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
    }

    @Test
    public void elResultadoDelBuscadorLlevaAlJuego() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        EditText buscador = (EditText) campo(a, "searchField");
        String[] consultas = {a.getString(R.string.juego_nombre), "cartas", "20"};
        for (String q : consultas) {
            buscador.setText(q);
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.disponer(a);
            View fila = null;
            for (View v : JuegoVistaArnes.todas((View) campo(a, "searchResults"))) {
                if (v.getTag() instanceof SettingsSearch.Entry && "juego_nombre".equals(((SettingsSearch.Entry) v.getTag()).id) && JuegoVistaArnes.visible(v)) fila = v;
            }
            assertNotNull("«" + q + "» encuentra el juego", fila);
            fila.performClick();
            JuegoVistaArnes.pasar(600);
            assertEquals("«" + q + "»: el resultado lleva al juego", JuegoPaginador.JUEGO, pg.pagina());
            assertEquals(JuegoPantalla.VESTIBULO, pg.juego().pantalla());
            assertEquals("y la busqueda se quita", "", buscador.getText().toString());
            a.onBackPressed();
            JuegoVistaArnes.pasar(600);
            assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
            assertFalse(a.isFinishing());
        }
    }

    // ------------------------------------------------------------------ toques

    @Test
    public void losToquesDeLosAccesosRapidosSiguenSiendoSuyos() {
        MainActivity a = abrir();
        a.setPanelOpen(false);
        JuegoVistaArnes.disponer(a);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        @SuppressWarnings("unchecked")
        List<View> accesos = (List<View>) campo(a, "quickTiles");
        assertFalse(accesos.isEmpty());
        View acceso = accesos.get(0);
        int[] suya = new int[2], mia = new int[2];
        acceso.getLocationInWindow(suya);
        pg.getLocationInWindow(mia);
        float x = suya[0] - mia[0] + acceso.getWidth() / 2f, y = suya[1] - mia[1] + acceso.getHeight() / 2f;
        long t = android.os.SystemClock.uptimeMillis();
        JuegoVistaArnes.enviar(pg, MotionEvent.ACTION_DOWN, t, t, x, y);
        JuegoVistaArnes.enviar(pg, MotionEvent.ACTION_MOVE, t, t + 20, x + 2, y + 1);   // el dedo nunca esta quieto del todo
        JuegoVistaArnes.enviar(pg, MotionEvent.ACTION_UP, t, t + 60, x + 2, y + 1);
        JuegoVistaArnes.pasar(400);
        assertNotNull("el toque abre la pagina del acceso", a.openPageKey());
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertNull(pg.juego());
        // Un arrastre horizontal que empieza sobre un acceso si pasa de pagina (no hay nada horizontal debajo)
        a.closePage(false);
        JuegoVistaArnes.disponer(a);
        JuegoVistaArnes.arrastrar(pg, x, y, x - pg.getWidth() * 0.6f, y, 12, 160);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertNull("y no abre el acceso", a.openPageKey());
    }

    // ------------------------------------------------------------------ el engrane del teclado con el juego abierto

    @Test
    public void elEngraneDelTecladoSacaDelJuegoSinPerderLaPartida() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoMesa mesa = juego.mesa;
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();                    // le toca al rival
        int apuesta = JuegoBanco.apuestaEnCurso(app);
        String antes = mesa.partida().guardar();

        Intent i = new Intent(app, MainActivity.class).putExtra("section", "ai");
        ctl.newIntent(i);
        JuegoVistaArnes.pasar(4000);
        assertEquals("el engrane lleva a la pagina de ajustes", JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(MainActivity.PAGE_AI, a.openPageKey());
        assertEquals("con una pagina abierta no hay marcador", View.GONE, pg.marcador().getVisibility());
        assertEquals("la partida no ha corrido a escondidas", antes, mesa.partida().guardar());
        assertEquals(antes, JuegoBanco.partidaEnCurso(app).guardar());
        assertEquals(apuesta, JuegoBanco.apuestaEnCurso(app));
        // Atras cierra la pagina (no vuelve al juego ni sale) y el marcador devuelve a la partida
        a.onBackPressed();
        JuegoVistaArnes.pasar(600);
        JuegoVistaArnes.disponer(a);
        assertNull(a.openPageKey());
        assertFalse(a.isFinishing());
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(View.VISIBLE, pg.marcador().getVisibility());
        pg.marcador().performClick();
        JuegoVistaArnes.pasar(600);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue("y la partida sigue", juego.mesa.partida().esperaHumano() || juego.mesa.cartelVisible());
    }

    // ------------------------------------------------------------------ relojes

    @Test
    public void elAvisoDelMarcadorNoLateConLaAppEnSegundoPlano() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);   // fotograma a fotograma: si no, la animacion acaba de golpe
        cerrar();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoMarcador m = JuegoVistaArnes.paginador(ctl.get()).marcador();
        org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
        assertTrue("al poco de abrir, late", m.latiendo() && m.moviendose());
        ctl.pause();
        assertFalse("con la app en segundo plano se detiene", m.moviendose());
        org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(5000));
        assertFalse(m.moviendose());
        ctl.resume();
        assertTrue("y al volver sigue donde iba", m.latiendo() && m.moviendose());
        // Si la app se va antes de que el latido arranque, arranca ya detenido
        ctl.pause().stop().destroy();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        m = JuegoVistaArnes.paginador(ctl.get()).marcador();
        ctl.pause();
        org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
        assertFalse(m.moviendose());
        ctl.resume();
        org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
        assertTrue(m.moviendose());
    }

    @Test
    public void laMesaNoDaPasosConLaAppEnSegundoPlanoNiTrasDestruirLaActividad() {
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoMesa mesa = juego.mesa;
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();                    // le toca al rival: hay un paso programado
        String antes = mesa.partida().guardar();
        ctl.pause();
        JuegoVistaArnes.pasar(6000);
        assertEquals("en segundo plano la partida no corre", antes, mesa.partida().guardar());
        ctl.resume();
        JuegoVistaArnes.hastaJugador(mesa);
        assertFalse("al volver, sigue", antes.equals(mesa.partida().guardar()));
        if (!mesa.cartelVisible() && mesa.partida().esperaHumano()) mesa.terminar.performClick();
        String despues = mesa.partida().guardar();
        ctl.pause().stop().destroy();
        ctl = null;
        JuegoVistaArnes.pasar(8000);
        assertEquals("tras destruir la actividad no queda ningun reloj dando pasos", despues, mesa.partida().guardar());
        assertEquals(despues, JuegoBanco.partidaEnCurso(app).guardar());
    }
}
