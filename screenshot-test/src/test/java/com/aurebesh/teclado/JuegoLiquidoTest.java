package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El liquido del cristal: dentro de cada panel de la mesa, unas manchas del color del tema que se mueven despacio y
 * se funden como algo viscoso, para que la mesa no se quede quieta mientras pasan los turnos.
 *
 * <ul>
 * <li>Se mueve solo con la mesa a la vista: al salir de su pagina se para y al volver sigue desde donde estaba.</li>
 * <li>Mas vivo en el panel con el turno que en el otro.</li>
 * <li>El movimiento es un bucle cerrado: al acabar empalma con el principio sin salto.</li>
 * <li>Con las animaciones del sistema apagadas no se mueve, y en el tema de alto contraste no hay liquido.</li>
 * <li>Lo escrito en los paneles se sigue leyendo con el liquido debajo y con el velo de quien no tiene el turno, en
 * los ocho temas.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoTest {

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
    public void tearDown() throws Exception {
        JuegoPantalla.azarFijo = null;
        escalaDeAnimaciones(1f);
    }

    private static void escalaDeAnimaciones(float escala) throws Exception {
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
    }

    private MainActivity actividad;
    private org.robolectric.android.controller.ActivityController<MainActivity> control;

    /** La mesa con la mano +3, −2, ±4, +5; le toca al jugador, con 7. */
    private JuegoMesa mesa(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).apply();
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        control = Robolectric.buildActivity(MainActivity.class).setup();
        actividad = control.get();
        JuegoVistaArnes.disponer(actividad);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        return juego.mesa;
    }

    private static Bitmap foto(JuegoTablero panel) {
        Bitmap b = Bitmap.createBitmap(panel.getWidth(), panel.getHeight(), Bitmap.Config.ARGB_8888);
        panel.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y += 2) for (int x = 0; x < a.getWidth(); x += 2) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n;
    }

    /** Lo que avanza la fase en el bucle entre dos lecturas (el bucle es circular). */
    private static double avance(double antes, double despues) {
        double d = despues - antes;
        return d < 0 ? d + JuegoCristal.Liquido.BUCLE_MS : d;
    }

    @Test
    public void elLiquidoSeMueveConLaMesaALaVistaYMasEnElPanelConElTurno() {
        JuegoMesa mesa = mesa(Themes.NOCHE.id);
        assertNotNull("cada panel lleva su liquido", mesa.panel[H].liquido());
        assertNotNull(mesa.panel[RIVAL].liquido());
        assertTrue("con la mesa a la vista se mueve", mesa.panel[H].moviendo() && mesa.panel[RIVAL].moviendo());
        assertTrue(mesa.panel[H].activo());

        double mio = mesa.panel[H].liquido().fase(), suyo = mesa.panel[RIVAL].liquido().fase();
        Bitmap antes = foto(mesa.panel[H]);
        JuegoVistaArnes.pasar(4000);
        double dMio = avance(mio, mesa.panel[H].liquido().fase()), dSuyo = avance(suyo, mesa.panel[RIVAL].liquido().fase());
        assertTrue("el liquido avanza con el tiempo: " + dMio, dMio > 3000);
        assertTrue("mas vivo en el panel con el turno: " + dMio + " frente a " + dSuyo, dMio > dSuyo * 1.5 && dSuyo > 500);
        Bitmap despues = foto(mesa.panel[H]);
        assertTrue("y se ve: el panel ya no se pinta igual", distintos(antes, despues) > 500);
        assertTrue("avanza a pasos: unos veinte por segundo como mucho", JuegoTablero.PASO_MS >= 40);
    }

    @Test
    public void alSalirDeLaMesaElLiquidoSeParaYAlVolverSigueDondeEstaba() {
        JuegoMesa mesa = mesa(Themes.DEFAULT.id);
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        JuegoVistaArnes.pasar(1000);

        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        assertFalse("fuera de la pagina del juego no se mueve", mesa.panel[H].moviendo() || mesa.panel[RIVAL].moviendo());
        double parado = mesa.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(5000);
        assertEquals("ni avanza a escondidas", parado, mesa.panel[H].liquido().fase(), 0.0);

        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        assertTrue("al volver, sigue", mesa.panel[H].moviendo());
        JuegoVistaArnes.pasar(1000);
        double d = avance(parado, mesa.panel[H].liquido().fase());
        assertTrue("desde donde estaba, sin el salto del tiempo que paso fuera: " + d, d > 500 && d < 3000);
    }

    @Test
    public void conLaAppEnSegundoPlanoElLiquidoSeParaYAlVolverSigue() {
        JuegoMesa mesa = mesa(Themes.NOCHE.id);
        assertTrue(mesa.panel[H].moviendo());
        control.pause();
        JuegoVistaArnes.idle();
        assertFalse("con la app en segundo plano no queda ningun reloj del liquido", mesa.panel[H].moviendo() || mesa.panel[RIVAL].moviendo());
        double parado = mesa.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(4000);
        assertEquals(parado, mesa.panel[H].liquido().fase(), 0.0);
        control.resume();
        JuegoVistaArnes.idle();
        assertTrue("al volver, sigue", mesa.panel[H].moviendo() && mesa.panel[RIVAL].moviendo());
    }

    @Test
    public void trasGirarLaPantallaElLiquidoDeLaMesaNuevaSeMueveYElDeLaViejaNo() {
        JuegoMesa vieja = mesa(Themes.NOCHE.id);
        control.recreate();
        MainActivity nuevaActividad = control.get();
        JuegoVistaArnes.disponer(nuevaActividad);
        JuegoVistaArnes.idle();
        JuegoMesa nueva = JuegoVistaArnes.paginador(nuevaActividad).juego().mesa;
        assertTrue(nueva != null && nueva != vieja);
        assertFalse("la mesa vieja no deja relojes", vieja.panel[H].moviendo() || vieja.panel[RIVAL].moviendo());
        assertTrue("la mesa nueva se enseña antes de estar en la ventana: su liquido arranca al unirse a ella",
                nueva.panel[H].moviendo() && nueva.panel[RIVAL].moviendo());
        double fase = nueva.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(2000);
        assertTrue(avance(fase, nueva.panel[H].liquido().fase()) > 500);
    }

    @Test
    public void losPasosDelLiquidoNoRepintanElContenidoDelPanel() {
        JuegoMesa mesa = mesa(Themes.NOCHE.id);
        JuegoTablero panel = mesa.panel[H];
        foto(panel);
        int antes = panel.pintadas();
        for (int i = 0; i < 20; i++) {
            JuegoVistaArnes.pasar(JuegoTablero.PASO_MS);
            foto(panel);
        }
        assertEquals("veinte pasos del liquido, veinte repintados: el contenido (contador, cartas) se pinta una sola vez", antes, panel.pintadas());
        // En cuanto cambia algo del panel, se rehace
        mesa.cartas[0].performClick();                   // +3: llega una carta
        JuegoVistaArnes.pasar(1000);
        foto(panel);
        assertTrue("al llegar una carta el contenido se vuelve a pintar", panel.pintadas() > antes);
        assertEquals(10, panel.total());
        Bitmap conCarta = foto(panel);
        JuegoVistaArnes.pasar(JuegoTablero.PASO_MS * 3);
        int despues = panel.pintadas();
        foto(panel);
        assertEquals(despues, panel.pintadas());
        assertTrue("y lo guardado es lo de ahora: cuatro cartas en la fila", distintos(conCarta, foto(panel)) < conCarta.getWidth() * conCarta.getHeight() / 4);
    }

    @Test
    public void cadaTonoDelLiquidoSePintaConSuPropioMapaDeBits() {
        // El lienzo de una vista no copia el mapa de bits al dibujarlo: si los dos tonos compartieran uno, en el
        // telefono se verian los dos con la forma del ultimo
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        JuegoCristal.Liquido l = k.liquido(0);
        final java.util.List<Bitmap> vistos = new java.util.ArrayList<>();
        Bitmap b = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        Canvas espia = new Canvas(b) {
            @Override public void drawBitmap(Bitmap bm, android.graphics.Rect src, RectF dst, android.graphics.Paint p) {
                vistos.add(bm);
                super.drawBitmap(bm, src, dst, p);
            }
        };
        RectF r = new RectF(0, 0, 400, 220);
        Path forma = new Path();
        forma.addRoundRect(r, 40, 40, Path.Direction.CW);
        l.pintar(espia, r, forma);
        assertEquals("dos tonos, dos dibujos", 2, vistos.size());
        assertTrue("cada uno con su mapa de bits", vistos.get(0) != vistos.get(1));
        l.avanzar(1000, 1f);
        l.avanzar(1200, 1f);
        l.pintar(espia, r, forma);
        assertTrue("y los mismos en cada paso: no se crea nada al pintar", vistos.get(2) == vistos.get(0) && vistos.get(3) == vistos.get(1));
    }

    @Test
    public void conLasAnimacionesDelSistemaApagadasElLiquidoNoSeMueve() throws Exception {
        escalaDeAnimaciones(0f);
        JuegoMesa mesa = mesa(Themes.NOCHE.id);
        assertNotNull("el liquido esta, quieto", mesa.panel[H].liquido());
        assertFalse(mesa.panel[H].moviendo() || mesa.panel[RIVAL].moviendo());
        double fase = mesa.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(3000);
        assertEquals(fase, mesa.panel[H].liquido().fase(), 0.0);
    }

    @Test
    public void enAltoContrasteNoHayLiquido() {
        JuegoMesa mesa = mesa(Themes.CONTRASTE.id);
        assertNull(mesa.panel[H].liquido());
        assertNull(mesa.panel[RIVAL].liquido());
        assertFalse(mesa.panel[H].moviendo());
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CONTRASTE), 2.625f);
        assertEquals(0, k.liquido1 >>> 24);
        assertEquals(0, k.liquido2 >>> 24);
        assertNull(k.liquido(0));
    }

    @Test
    public void elMovimientoEsUnBucleCerradoYCadaPanelTieneElSuyo() {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        JuegoCristal.Liquido l = k.liquido(0);
        RectF r = new RectF(0, 0, 400, 220);
        Path forma = new Path();
        forma.addRoundRect(r, 40, 40, Path.Direction.CW);
        Bitmap principio = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        l.pintar(new Canvas(principio), r, forma);
        double fase = l.fase();

        long t = 1000;
        l.avanzar(t, 1f);
        // Un cuarto de bucle: se ha movido
        for (int i = 0; i < JuegoCristal.Liquido.BUCLE_MS / 4 / 200; i++) l.avanzar(t += 200, 1f);
        Bitmap cuarto = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        l.pintar(new Canvas(cuarto), r, forma);
        assertTrue("a un cuarto del bucle las manchas estan en otro sitio", distintos(principio, cuarto) > 1000);
        // El bucle entero: vuelve exactamente a donde empezo
        for (int i = 0; i < JuegoCristal.Liquido.BUCLE_MS * 3 / 4 / 200; i++) l.avanzar(t += 200, 1f);
        assertEquals(fase, l.fase(), 1e-6);
        Bitmap fin = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        l.pintar(new Canvas(fin), r, forma);
        assertEquals("el final del bucle empalma con el principio", 0, distintos(principio, fin));

        // Un parón no produce salto: el tiempo que pasa parado no cuenta
        l.parar();
        l.avanzar(t + 60000, 1f);
        assertEquals(fase, l.fase(), 1e-6);

        // El liquido no se sale de su cristal: fuera de la esquina redondeada no pinta nada
        assertEquals(0, fin.getPixel(1, 1) >>> 24);
        assertEquals(0, fin.getPixel(398, 218) >>> 24);
        boolean algo = false;
        for (int y = 10; y < 210 && !algo; y += 10) for (int x = 10; x < 390 && !algo; x += 10) algo = (fin.getPixel(x, y) >>> 24) != 0;
        assertTrue("y dentro si", algo);

        // Cada panel, el suyo
        Bitmap otro = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        k.liquido(1).pintar(new Canvas(otro), r, forma);
        assertTrue("el liquido del otro panel no es un calco", distintos(principio, otro) > 1000);
    }

    @Test
    public void loEscritoEnLosPanelesSeLeeConElLiquidoDebajoYConElVeloEnLosOchoTemas() {
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), 2.625f);
            String t = tema.id + ": ";
            if (k.contraste) {
                assertEquals(0, k.interiores.length);
                continue;
            }
            assertEquals("pagina y tres manchas x panel con turno o sin el x liquido (nada, uno, otro, los dos) x con velo o sin el",
                    4 * 2 * 4 * 2, k.interiores.length);
            assertTrue(t + "hay liquido y es translucido: " + Integer.toHexString(k.liquido1),
                    (k.liquido1 >>> 24) >= 0x14 && (k.liquido1 >>> 24) < 0xA0 && (k.liquido2 >>> 24) < 0xA0);
            if (k.oscuro) {
                // Sobre fondo oscuro el liquido es hondo: nunca mas claro que el cristal del panel con el turno
                double tope = AppPalette.luminance(JuegoCristal.sobre(k.panelVivo, k.fondo));
                assertTrue(t + "el liquido no aclara el panel", AppPalette.luminance(k.liquido1 | 0xFF000000) <= tope + 1e-9
                        && AppPalette.luminance(k.liquido2 | 0xFF000000) <= tope + 1e-9);
            }
            for (int s : k.interiores) {
                assertTrue(t + "texto principal " + AppPalette.contrast(k.tinta, s), AppPalette.contrast(k.tinta, s) >= 4.5);
                assertTrue(t + "texto secundario " + AppPalette.contrast(k.tenue, s), AppPalette.contrast(k.tenue, s) >= 4.5);
                assertTrue(t + "el contador plantado (acento) " + AppPalette.contrast(k.acento, s), AppPalette.contrast(k.acento, s) >= 4.5);
                assertTrue(t + "el aviso " + AppPalette.contrast(k.mal, s), AppPalette.contrast(k.mal, s) >= 4.5);
                assertTrue(t + "marcas y anillo " + AppPalette.contrast(k.acentoTrazo, s), AppPalette.contrast(k.acentoTrazo, s) >= 3.0);
            }
            for (int s : k.interioresCarta) {
                assertTrue(t + "cifra de carta en la fila " + AppPalette.contrast(k.tintaCarta(JuegoCristal.NEUTRA), s),
                        AppPalette.contrast(k.tintaCarta(JuegoCristal.NEUTRA), s) >= 4.5);
                assertTrue(t + "su letra de ayuda " + AppPalette.contrast(k.tenue, s), AppPalette.contrast(k.tenue, s) >= 4.5);
            }
        }
    }
}
