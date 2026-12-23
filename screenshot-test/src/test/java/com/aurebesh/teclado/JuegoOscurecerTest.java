package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
import static org.junit.Assert.assertTrue;

/**
 * El oscurecimiento de la mesa: lo que ahora no se puede usar y quien no tiene el turno se oscurecen con un velo
 * (no con transparencia, que sobre un tema claro aclara en vez de oscurecer).
 *
 * <ul>
 * <li>Solo se juega una carta de mano por turno: en cuanto se juega una, las demas se oscurecen, no responden y se
 * lo dicen a un lector de pantalla; en el turno siguiente vuelven.</li>
 * <li>En el turno del rival, la mano y los botones del jugador estan oscurecidos; el panel con el turno es el unico
 * sin velo.</li>
 * <li>Quien se planta queda con su panel y sus cartas oscurecidos.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoOscurecerTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(3);
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    /** La mesa con la mano +3, −2, ±4, +5; el jugador roba 7, 4, 6 y el rival 9, 8. Le toca al jugador, con 7. */
    private JuegoMesa mesa(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).apply();
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        return juego.mesa;
    }

    /**
     * La luz media de lo que pinta una vista (0 negro, 255 blanco), contando solo lo que no es transparente. Una
     * carta de mano lleva liquido dentro, que se mueve: se mide siempre con el liquido en el mismo punto de su
     * bucle, para comparar la carta consigo misma y no con donde pillen sus manchas.
     */
    private static double luz(View v) {
        if (v instanceof JuegoCartaView && ((JuegoCartaView) v).liquido() != null) {
            try {
                java.lang.reflect.Field fase = JuegoCristal.Liquido.class.getDeclaredField("fase");
                fase.setAccessible(true);
                fase.setDouble(((JuegoCartaView) v).liquido(), 0.0);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        double suma = 0, peso = 0;
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a == 0) continue;
            double l = 0.2126 * ((px[i] >> 16) & 0xFF) + 0.7152 * ((px[i] >> 8) & 0xFF) + 0.0722 * (px[i] & 0xFF);
            suma += l * a;
            peso += a;
        }
        return peso == 0 ? 0 : suma / peso;
    }

    private void trasJugarUnaLasDemasSeOscurecen(String tema) {
        JuegoMesa mesa = mesa(tema);
        JuegoPartida p = mesa.partida();
        for (int i = 0; i < 4; i++) assertFalse("con el turno, la mano esta encendida", mesa.cartas[i].apagada());
        double antes = luz(mesa.cartas[3]);
        String nombre = mesa.cartas[3].getContentDescription().toString();

        mesa.cartas[0].performClick();                   // +3
        assertEquals(10, p.total(H));
        assertTrue(mesa.cartas[0].gastada());
        for (int i = 1; i < 4; i++) {
            assertTrue("jugada una, las demas se oscurecen (" + tema + ")", mesa.cartas[i].apagada());
            assertFalse("y ya no se pueden jugar", p.puedeJugarCarta(i));
        }
        double despues = luz(mesa.cartas[3]);
        assertTrue("oscurecer es un velo oscuro, no transparencia: " + antes + " -> " + despues + " (" + tema + ")", despues < antes * 0.8);
        assertEquals("y se lo dice a quien no la ve", app.getString(R.string.juego_a11y_apagada, nombre),
                mesa.cartas[3].getContentDescription().toString());

        mesa.cartas[3].performClick();                   // no entra: solo una por turno
        assertFalse(p.usada(H, 3));
        assertEquals(10, p.total(H));
        assertEquals(app.getString(R.string.juego_una_por_turno), mesa.anunciado);

        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertTrue(p.esperaHumano());
        for (int i = 1; i < 4; i++) assertFalse("en el turno siguiente vuelven", mesa.cartas[i].apagada());
        assertEquals(antes, luz(mesa.cartas[3]), 2.0);
        assertEquals(nombre, mesa.cartas[3].getContentDescription().toString());
    }

    @Test
    public void trasJugarUnaCartaLasDemasSeOscurecenEnUnTemaClaro() {
        trasJugarUnaLasDemasSeOscurecen(Themes.DEFAULT.id);
        assertFalse("el tema de fabrica es claro: ahi la transparencia aclararia", new AppPalette(Themes.DEFAULT).dark);
    }

    @Test
    public void trasJugarUnaCartaLasDemasSeOscurecenEnUnTemaOscuro() {
        trasJugarUnaLasDemasSeOscurecen(Themes.NOCHE.id);
    }

    @Test
    public void enElTurnoDelRivalLaManoYLosBotonesSeOscurecenYSuPanelEsElQueSeVe() {
        JuegoMesa mesa = mesa(Themes.DEFAULT.id);
        JuegoPartida p = mesa.partida();
        assertTrue("con el turno, el panel del jugador es el que se ve", !mesa.panel[H].oscurecido() && mesa.panel[RIVAL].oscurecido());
        double boton = luz(mesa.terminar), panelMio = luz(mesa.panel[H]), panelSuyo = luz(mesa.panel[RIVAL]);

        mesa.terminar.performClick();
        boolean visto = false;
        for (int i = 0; i < 60 && !visto; i++) {
            visto = !p.esperaHumano() && mesa.panel[RIVAL].activo() && !mesa.cartelVisible();
            if (!visto) JuegoVistaArnes.pasar(50);
        }
        assertTrue("el turno del rival se llega a ver", visto);
        for (int i = 0; i < 4; i++) assertTrue("en el turno del rival la mano esta oscurecida", mesa.cartas[i].apagada());
        assertFalse(mesa.terminar.isEnabled());
        assertFalse(mesa.plantar.isEnabled());
        assertTrue("los botones se oscurecen", luz(mesa.terminar) < boton * 0.8);
        assertTrue("el panel del jugador se oscurece", mesa.panel[H].oscurecido());
        assertFalse("y el del rival se enciende", mesa.panel[RIVAL].oscurecido());
        assertTrue("el velo del panel se nota", luz(mesa.panel[H]) < panelMio - 8);
        assertTrue(luz(mesa.panel[RIVAL]) > panelSuyo + 8);

        JuegoVistaArnes.hastaJugador(mesa);
        assertTrue(p.esperaHumano());
        assertTrue("al volver el turno, al reves", !mesa.panel[H].oscurecido() && mesa.panel[RIVAL].oscurecido());
        assertTrue(mesa.terminar.isEnabled());
    }

    @Test
    public void quienSePlantaQuedaConSuPanelYSusCartasOscurecidos() {
        JuegoMesa mesa = mesa(Themes.NOCHE.id);
        assertFalse(mesa.panel[H].cerrado());
        double antes = luz(mesa.panel[H]);

        mesa.plantar.performClick();
        boolean visto = false;
        for (int i = 0; i < 60 && !visto; i++) {
            visto = mesa.panel[H].marcaTipo() == JuegoTablero.PLANTADO && !mesa.cartelVisible();
            if (!visto) JuegoVistaArnes.pasar(50);
        }
        assertTrue("se llega a ver plantado antes de que acabe la ronda", visto);
        assertTrue(mesa.panel[H].cerrado());
        assertTrue("plantado: su panel se oscurece", mesa.panel[H].oscurecido());
        assertTrue(luz(mesa.panel[H]) < antes - 4);
        for (int i = 0; i < 4; i++) assertTrue("y su mano", mesa.cartas[i].apagada() || mesa.cartas[i].gastada());
    }
}
