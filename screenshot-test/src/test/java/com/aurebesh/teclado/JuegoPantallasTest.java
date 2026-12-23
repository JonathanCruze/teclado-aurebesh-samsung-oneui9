package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.RectF;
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
import org.robolectric.shadows.ShadowToast;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Las pantallas del juego en los tamanos dificiles: un telefono de 360 dp con la letra al 130 % (ningun rotulo de
 * la mesa sale cortado, en los tres idiomas), la tapa de un plegable de concha (el marcador de pagina no pisa los
 * paneles) y las fichas de apuesta (las cinco cifras del mismo tamano, sin encoger y con aire). Tambien la tienda
 * cuando el saldo cambia fuera de ella y cuando la coleccion llega a su tope.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoPantallasTest {

    private Application app;
    private ActivityController<MainActivity> ctl;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(17);
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        if (ctl != null) ctl.pause().stop().destroy();
        JuegoPantalla.azarFijo = null;
        RuntimeEnvironment.setFontScale(1f);
    }

    private MainActivity abrir() {
        if (ctl != null) ctl.pause().stop().destroy();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    private JuegoMesa mesa(MainActivity a) {
        JuegoBanco.borrarTodo(app);
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        return juego.mesa;
    }

    /** El texto cabe entero en su vista: una sola linea, sin recortar por la derecha. */
    private static void entero(String donde, TextView t) {
        Layout l = t.getLayout();
        assertNotNull(donde, l);
        assertEquals(donde + ": «" + t.getText() + "» en una linea", 1, l.getLineCount());
        float sitio = t.getWidth() - t.getTotalPaddingLeft() - t.getTotalPaddingRight();
        assertTrue(donde + ": «" + t.getText() + "» cabe (" + l.getLineWidth(0) + " en " + sitio + ")", l.getLineWidth(0) <= sitio + 0.5f);
        assertEquals(donde + ": sin puntos suspensivos", 0, l.getEllipsisCount(0));
    }

    private void laBarraDeLaMesaCabe(String donde) {
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a);
        entero(donde, mesa.abandonar);
        for (View v : JuegoVistaArnes.todas(mesa.barra)) {
            if (v instanceof TextView && JuegoVistaArnes.visible(v)) entero(donde, (TextView) v);
        }
        entero(donde, mesa.terminar);
        entero(donde, mesa.plantar);
        JuegoMarcador m = JuegoVistaArnes.paginador(a).marcador();
        int[] suya = new int[2], otra = new int[2];
        m.getLocationInWindow(suya);
        mesa.abandonar.getLocationInWindow(otra);
        assertTrue(donde + ": Abandonar acaba antes de la pastilla del marcador",
                otra[0] + mesa.abandonar.getWidth() - mesa.abandonar.getPaddingRight() <= suya[0] + m.rectPastilla().left);
        float dp = a.getResources().getDisplayMetrics().density;
        assertTrue(donde + ": Abandonar sigue midiendo 48 dp", mesa.abandonar.getWidth() >= Math.round(48 * dp) && mesa.abandonar.getHeight() >= Math.round(48 * dp));
    }

    @Test
    public void conLaLetraGrandeNingunRotuloDeLaMesaSaleCortado() {
        laBarraDeLaMesaCabe("360 dp");
        RuntimeEnvironment.setFontScale(1.3f);
        laBarraDeLaMesaCabe("360 dp, letra al 130 %");
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h640dp-xhdpi")
    public void conLaLetraGrandeNingunRotuloDeLaMesaSaleCortadoEnIngles() {
        RuntimeEnvironment.setFontScale(1.3f);
        laBarraDeLaMesaCabe("360 dp, ingles, letra al 130 %");
    }

    @Test
    @Config(qualifiers = "de-rDE-w360dp-h640dp-xhdpi")
    public void conLaLetraGrandeNingunRotuloDeLaMesaSaleCortadoEnAleman() {
        RuntimeEnvironment.setFontScale(1.3f);
        laBarraDeLaMesaCabe("360 dp, aleman, letra al 130 %");
    }

    // ------------------------------------------------------------------ la tapa

    private static RectF enVentana(View v, RectF r) {
        int[] p = new int[2];
        v.getLocationInWindow(p);
        RectF out = new RectF(r);
        out.offset(p[0], p[1]);
        return out;
    }

    private void elMarcadorNoPisaLosPaneles(String donde) {
        MainActivity a = abrir();
        JuegoMesa mesa = mesa(a);
        JuegoMarcador m = JuegoVistaArnes.paginador(a).marcador();
        RectF pastilla = enVentana(m, m.rectPastilla());
        for (int j = 0; j < 2; j++) {
            View panel = mesa.panel[j];
            RectF r = enVentana(panel, new RectF(0, 0, panel.getWidth(), panel.getHeight()));
            assertFalse(donde + ": la pastilla del marcador no pisa el panel " + j + " (" + pastilla + " / " + r + ")", RectF.intersects(pastilla, r));
        }
        float dp = a.getResources().getDisplayMetrics().density;
        for (JuegoCartaView v : mesa.cartas) assertTrue(donde + ": cartas de 48 dp", v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp) - 1);
        assertTrue(donde + ": los botones caben", mesa.terminar.getBottom() <= mesa.getHeight());
        if (!mesa.lateral()) assertTrue(donde + ": la mano no pisa el panel", mesa.panel[JuegoPartida.HUMANO].getBottom() <= mesa.cartas[0].getTop());
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void enLaTapaElMarcadorNoPisaLosPaneles() {
        elMarcadorNoPisaLosPaneles("tapa");
        RuntimeEnvironment.setFontScale(1.3f);
        elMarcadorNoPisaLosPaneles("tapa, letra al 130 %");
    }

    @Test
    @Config(qualifiers = "es-rMX-w914dp-h411dp-land-420dpi")
    public void enApaisadoElMarcadorNoPisaLosPaneles() {
        elMarcadorNoPisaLosPaneles("apaisado");
    }

    @Test
    public void enVerticalElMarcadorNoPisaLosPaneles() {
        elMarcadorNoPisaLosPaneles("360 x 640");
    }

    // ------------------------------------------------------------------ fichas de apuesta

    private void lasFichasVanHolgadas(String donde) {
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        float dp = a.getResources().getDisplayMetrics().density;
        assertEquals(5, juego.fichas.size());
        for (JuegoCifra f : juego.fichas) {
            assertFalse(donde + ": la cifra " + f.getText() + " no va encogida", f.encogida());
            assertTrue(donde + ": la cifra " + f.getText() + " deja al menos 6 dp a cada lado (" + f.holgura() / dp + ")", f.holgura() >= 6 * dp - 0.5f);
            assertTrue(donde + ": ficha de 48 dp", f.getWidth() >= Math.round(48 * dp) && f.getHeight() >= Math.round(48 * dp));
        }
    }

    @Test
    public void lasCincoFichasDeApuestaLlevanSuCifraEnteraYConAire() {
        lasFichasVanHolgadas("360 dp");
    }

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h914dp-420dpi")
    public void lasCincoFichasDeApuestaLlevanSuCifraEnteraYConAireA411() {
        lasFichasVanHolgadas("411 dp");
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void lasCincoFichasDeApuestaLlevanSuCifraEnteraYConAireEnLaTapa() {
        lasFichasVanHolgadas("tapa");
    }

    // ------------------------------------------------------------------ tienda

    @Test
    public void laTiendaVeElSaldoQueCambioFueraDeElla() {
        creditos(30);
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        assertEquals("30", t.saldo.getText().toString());
        assertEquals(app.getString(R.string.juego_tienda_faltan, 90), t.nota.getText().toString());
        // A los ajustes, el saldo cambia mientras el juego no se ve (al restaurar un respaldo, por ejemplo), y de
        // vuelta al juego: la tienda sigue abierta
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        creditos(100);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.pasar(900);
        assertEquals(JuegoPantalla.TIENDA, juego.pantalla());
        assertEquals("la tienda ensena el saldo de ahora", "100", juego.tienda.saldo.getText().toString());
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_a11y_creditos, 100, 100),
                ((View) juego.tienda.saldo.getParent()).getContentDescription().toString());
        assertEquals("y cuanto falta de verdad", app.getString(R.string.juego_tienda_faltan, 20), juego.tienda.nota.getText().toString());
    }

    @Test
    public void conLaColeccionLlenaLaTiendaLoDiceEnVezDeHablarDeCreditos() {
        creditos(500);
        StringBuilder llenas = new StringBuilder();
        for (int i = 0; i < JuegoBanco.COMPRADAS_MAX; i++) llenas.append(i == 0 ? "" : ",").append("n1");
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("compradas", llenas.toString()).apply();
        assertEquals(JuegoBanco.COMPRADAS_MAX, JuegoBanco.compradas(app).size());
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        t.cartas.get(3).performClick();
        JuegoVistaArnes.pasar(400);
        assertFalse("no se abre la hoja de una compra imposible", t.hojaAbierta());
        assertEquals(500, JuegoBanco.creditos(app));
        assertEquals(View.VISIBLE, t.nota.getVisibility());
        String dicho = t.nota.getText().toString();
        assertFalse("con saldo de sobra no se habla de creditos que faltan: " + dicho, dicho.equals(app.getString(R.string.juego_tienda_faltan, 0)));
        assertEquals(app.getString(R.string.juego_tienda_tope, JuegoBanco.COMPRADAS_MAX), dicho);
        assertTrue("y las cartas se ven apagadas", t.cartas.get(3).apagada());
        assertNull(ShadowToast.getLatestToast());
    }

    /** Nada de lo que un lector de pantalla ofrece como pulsable va sin nombre: ni fondos, ni hojas, ni carteles. */
    private static int sinBotonesSinNombre(String donde, View raiz) {
        int n = 0;
        for (View v : JuegoVistaArnes.todas(raiz)) {
            if (!JuegoVistaArnes.visible(v) || !v.isClickable() || !v.isImportantForAccessibility()) continue;
            CharSequence nombre = v.getContentDescription();
            if (nombre == null && v instanceof TextView) nombre = ((TextView) v).getText();
            assertTrue(donde + ": pulsable sin nombre: " + v, nombre != null && nombre.length() > 0);
            n++;
        }
        return n;
    }

    @Test
    public void losFondosLasHojasYLosCartelesNoSonBotonesSinNombre() {
        creditos(300);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertTrue(sinBotonesSinNombre("vestibulo", juego) >= 9);
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        t.cartas.get(0).performClick();
        JuegoVistaArnes.pasar(400);
        assertTrue(t.hojaAbierta());
        assertEquals("con la hoja abierta solo se ofrecen Cancelar y Comprar", 2, sinBotonesSinNombre("hoja de compra", juego));
        // La hoja sigue parando los toques (no se cierra al tocarla) y fuera de ella un toque la cierra
        long t0 = android.os.SystemClock.uptimeMillis();
        JuegoVistaArnes.enviar(t.hoja, android.view.MotionEvent.ACTION_DOWN, t0, t0, 10, 10);
        JuegoVistaArnes.enviar(t.hoja, android.view.MotionEvent.ACTION_UP, t0, t0 + 40, 10, 10);
        JuegoVistaArnes.idle();
        assertTrue(t.hojaAbierta());
        JuegoVistaArnes.enviar(t.velo, android.view.MotionEvent.ACTION_DOWN, t0, t0 + 100, 10, 10);
        JuegoVistaArnes.enviar(t.velo, android.view.MotionEvent.ACTION_UP, t0, t0 + 140, 10, 10);
        JuegoVistaArnes.idle();
        assertFalse("tocar fuera cierra la hoja", t.hojaAbierta());
        assertEquals(300, JuegoBanco.creditos(app));

        JuegoMesa mesa = mesa(a);
        assertTrue(sinBotonesSinNombre("mesa", juego) >= 8);
        mesa.cartas[2].performClick();
        JuegoVistaArnes.disponer(a);
        assertTrue(mesa.eligiendoSigno());
        assertTrue(sinBotonesSinNombre("eleccion de signo", juego) >= 3);
        // La hoja del signo tambien para los toques: uno en su fondo no juega ni cierra nada
        JuegoVistaArnes.enviar(mesa.signo, android.view.MotionEvent.ACTION_DOWN, t0, t0 + 200, 6, 6);
        JuegoVistaArnes.enviar(mesa.signo, android.view.MotionEvent.ACTION_UP, t0, t0 + 240, 6, 6);
        JuegoVistaArnes.idle();
        assertTrue(mesa.eligiendoSigno());
        mesa.signoMas.performClick();                    // 7 + 4
        mesa.plantar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        for (int i = 0; i < 40 && !mesa.cartelVisible(); i++) {
            if (mesa.partida().esperaHumano()) mesa.plantar.performClick();
            JuegoVistaArnes.hastaJugador(mesa);
        }
        assertTrue(mesa.cartelVisible());
        assertTrue(sinBotonesSinNombre("cartel", juego) >= 2);
    }
}
