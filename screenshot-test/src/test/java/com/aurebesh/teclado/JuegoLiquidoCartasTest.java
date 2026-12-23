package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Picture;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.PowerManager;
import org.junit.After;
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

import java.lang.reflect.Field;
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
 * El liquido de las cartas de mano: como los paneles, cada carta de la mano lleva dentro unas manchas de un tono mas
 * hondo de su propio color que se mueven despacio bajo el esmerilado.
 *
 * <ul>
 * <li>REGLA DE ORO: el liquido nunca aclara lo que hay bajo la cifra blanca. Se mide sobre los pixeles, en todas las
 * fases del bucle, en los ocho temas, en un lienzo inmediato y en uno que graba (el de un telefono).</li>
 * <li>Se mueve solo con la mesa a la vista, con el mismo reloj que el liquido de los paneles: al salir de la mesa,
 * con las animaciones del sistema apagadas o en ahorro de bateria, no queda nada corriendo.</li>
 * <li>Mientras se mueve, de la carta solo se repinta el color y el liquido: lo de encima se pinta una vez.</li>
 * <li>Cada tono tiene su mapa de bits, y cada carta los suyos; en la carta doble, cada tono se queda en su mitad.</li>
 * <li>En el tema de alto contraste, las cartas no llevan liquido.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoCartasTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;
    private static final int FASES = 16;

    private Application app;
    private ActivityController<MainActivity> ctl;
    private MainActivity actividad;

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

    /** La mesa con la mano +3, −2, ±4, +5; le toca al jugador, con 7. */
    private JuegoMesa mesa(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        actividad = ctl.get();
        JuegoVistaArnes.disponer(actividad);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        return juego.mesa;
    }

    private static Bitmap foto(android.view.View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, int umbral) {
        int[] pa = new int[a.getWidth() * a.getHeight()], pb = new int[pa.length];
        a.getPixels(pa, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight());
        b.getPixels(pb, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight());
        int n = 0;
        for (int i = 0; i < pa.length; i++) {
            int p = pa[i], q = pb[i];
            if (p == q) continue;
            int d = Math.max(Math.max(Math.abs((p >>> 24) - (q >>> 24)), Math.abs(((p >> 16) & 255) - ((q >> 16) & 255))),
                    Math.max(Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)), Math.abs((p & 255) - (q & 255))));
            if (d > umbral) n++;
        }
        return n;
    }

    private static double avance(double antes, double despues) {
        double d = despues - antes;
        return d < 0 ? d + JuegoCristal.Liquido.BUCLE_MS : d;
    }

    private static void fase(JuegoCristal.Liquido l, double ms) throws Exception {
        Field f = JuegoCristal.Liquido.class.getDeclaredField("fase");
        f.setAccessible(true);
        f.setDouble(l, ms);
    }

    private static Object campo(Object de, String nombre) throws Exception {
        Field f = de.getClass().getDeclaredField(nombre);
        f.setAccessible(true);
        return f.get(de);
    }

    private static double[] fases(JuegoMesa m) {
        double[] out = new double[m.cartas.length + 2];
        for (int i = 0; i < m.cartas.length; i++) out[i] = m.cartas[i].liquido() == null ? -1 : m.cartas[i].liquido().fase();
        out[m.cartas.length] = m.panel[H].liquido().fase();
        out[m.cartas.length + 1] = m.panel[RIVAL].liquido().fase();
        return out;
    }

    /** No queda nada corriendo: ni el reloj de la mesa, ni un panel, ni una carta; y las fases no cambian aunque pase el tiempo. */
    private static void todoParado(String donde, JuegoMesa m) {
        assertFalse(donde + ": el reloj del liquido sigue en marcha", m.goteando());
        assertFalse(donde + ": un panel sigue marcado como moviendose", m.panel[H].moviendo() || m.panel[RIVAL].moviendo());
        for (int i = 0; i < m.cartas.length; i++) assertFalse(donde + ": la carta " + i + " sigue marcada como moviendose", m.cartas[i].moviendo());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(3000);
        double[] despues = fases(m);
        for (int i = 0; i < antes.length; i++) assertEquals(donde + ": el liquido " + i + " sigue avanzando", antes[i], despues[i], 0.0);
        assertFalse(donde, m.goteando());
    }

    /** Todo el liquido de la mesa se mueve: los dos paneles y cada carta de mano que lo lleva. */
    private static void todoEnMarcha(String donde, JuegoMesa m) {
        assertTrue(donde + ": el reloj del liquido no arranca", m.goteando());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(1000);
        double[] despues = fases(m);
        for (int i = 0; i < antes.length; i++) {
            if (antes[i] < 0) continue;
            double d = avance(antes[i], despues[i]);
            assertTrue(donde + ": el liquido " + i + " no avanza: " + d, d > 150 && d < 2500);
        }
    }

    // ================================================================== el ciclo de vida: un solo reloj, el de la mesa

    @Test
    public void lasCartasDeManoLlevanLiquidoYSeMueveSoloConLaMesaALaVista() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        for (int i = 0; i < 4; i++) {
            assertNotNull("la carta " + i + " de la mano lleva liquido", m.cartas[i].liquido());
            assertTrue("y se mueve con la mesa a la vista", m.cartas[i].moviendo());
            for (int j = 0; j < i; j++) assertNotSame("cada carta, el suyo", m.cartas[i].liquido(), m.cartas[j].liquido());
        }
        Bitmap antes = foto(m.cartas[0]);
        todoEnMarcha("con la mesa a la vista", m);
        JuegoVistaArnes.pasar(5000);
        assertTrue("y se ve: la carta ya no se pinta igual", distintos(antes, foto(m.cartas[0]), 6) > 300);

        // A la pagina de ajustes y de vuelta
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        double parado = m.cartas[0].liquido().fase();
        todoParado("en la pagina de ajustes", m);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        todoEnMarcha("de vuelta en el juego", m);
        double d = avance(parado, m.cartas[0].liquido().fase());
        assertTrue("sigue desde donde estaba, sin el salto del tiempo que paso fuera: " + d, d > 300 && d < 3000);

        // La app en segundo plano y de vuelta
        ctl.pause();
        JuegoVistaArnes.idle();
        todoParado("con la app en segundo plano", m);
        ctl.resume();
        JuegoVistaArnes.idle();
        todoEnMarcha("de vuelta de la pausa", m);

        // Atras, al vestibulo: la mesa deja de verse
        assertTrue(pg.atras());
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, pg.juego().pantalla());
        todoParado("en el vestibulo", m);
        pg.juego().mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        todoParado("en la tienda", m);
        // Y al continuar, la mesa nueva arranca y la vieja sigue parada
        pg.juego().mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        pg.juego().continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        JuegoMesa nueva = pg.juego().mesa;
        assertNotSame(m, nueva);
        todoEnMarcha("al continuar", nueva);
        todoParado("la mesa vieja", m);
        ctl.pause().stop().destroy();
        JuegoVistaArnes.idle();
        todoParado("destruida la actividad", nueva);
    }

    @Test
    public void trasGirarLaPantallaLasCartasDeLaMesaNuevaSeMuevenYLasDeLaViejaNo() {
        JuegoMesa vieja = mesa(Themes.DEFAULT.id);
        ctl.recreate();
        MainActivity otra = ctl.get();
        JuegoVistaArnes.disponer(otra);
        JuegoVistaArnes.idle();
        JuegoMesa nueva = JuegoVistaArnes.paginador(otra).juego().mesa;
        assertTrue(nueva != null && nueva != vieja);
        todoParado("la mesa de antes del giro", vieja);
        for (int i = 0; i < 4; i++) assertTrue("la carta " + i + " de la mesa nueva se mueve", nueva.cartas[i].moviendo());
        todoEnMarcha("tras el giro", nueva);
    }

    @Test
    public void unSoloRelojMueveLosPanelesYLasCartasALaVez() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertTrue(m.panel[H].activo());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(4000);
        double[] despues = fases(m);
        double panel = avance(antes[4], despues[4]);
        assertTrue(panel > 3000);
        for (int i = 0; i < 4; i++) {
            // El mismo reloj: en el mismo tiempo, cada liquido avanza lo que marca su velocidad (1,25 las cartas; 1,7 el panel con el turno)
            double carta = avance(antes[i], despues[i]);
            assertEquals("la carta " + i + " avanza a los mismos pasos que el panel", 1.25 / 1.7, carta / panel, 0.02);
        }
        assertEquals("y el panel sin el turno", 0.8 / 1.7, avance(antes[5], despues[5]) / panel, 0.02);
        // Ni los paneles ni las cartas tienen reloj propio: no programan nada por su cuenta
        for (String clase : new String[]{"JuegoTablero", "JuegoCartaView"}) {
            String fuente = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../app/src/main/java/com/aurebesh/teclado/" + clase + ".java")), "UTF-8");
            assertFalse(clase + " no programa pasos por su cuenta: el reloj del liquido es el de la mesa", fuente.contains("postDelayed") || fuente.contains("Handler"));
        }
        String fuente = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../app/src/main/java/com/aurebesh/teclado/JuegoMesa.java")), "UTF-8");
        assertEquals("un solo sitio donde se programa el paso siguiente del liquido (y otro, el primero)", 2, fuente.split("postDelayed\\((gotear|this), JuegoTablero\\.PASO_MS\\)", -1).length - 1);
        // Una carta suelta (la tienda, el mazo, las reglas) no lleva liquido ni se mueve
        JuegoCartaView suelta = new JuegoCartaView(JuegoVistaArnes.paginador(actividad).juego().ui);
        suelta.poner(JuegoCarta.positiva(3), false);
        assertNull(suelta.liquido());
        assertFalse(suelta.moviendo());
        assertNull("ni las de la eleccion de signo", m.signoMasCarta.liquido());
    }

    @Test
    public void laCartaQueNoSePuedeJugarVaMasDespacioYLaGastadaYaNoLlevaLiquido() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        double a = m.cartas[3].liquido().fase();
        JuegoVistaArnes.pasar(2000);
        double jugable = avance(a, m.cartas[3].liquido().fase());
        m.cartas[0].performClick();                      // +3: gastada; las demas, apagadas hasta el turno siguiente
        JuegoVistaArnes.pasar(600);
        assertTrue(m.cartas[0].gastada());
        assertNull("la carta gastada es un hueco: sin liquido", m.cartas[0].liquido());
        assertFalse(m.cartas[0].moviendo());
        assertTrue(m.cartas[3].apagada() && m.cartas[3].moviendo());
        a = m.cartas[3].liquido().fase();
        JuegoVistaArnes.pasar(2000);
        double apagada = avance(a, m.cartas[3].liquido().fase());
        assertTrue("apagada se mueve, pero mas despacio: " + apagada + " frente a " + jugable, apagada > 300 && apagada < jugable * 0.6);
    }

    @Test
    public void conLasAnimacionesDelSistemaApagadasElLiquidoDeLasCartasNoSeMueve() throws Exception {
        escalaDeAnimaciones(0f);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        for (int i = 0; i < 4; i++) assertNotNull("el liquido esta, quieto", m.cartas[i].liquido());
        todoParado("con las animaciones apagadas", m);
        // Quieto tambien se pinta: la carta no es un color liso
        Bitmap con = foto(m.cartas[0]);
        JuegoCristal.Liquido l = m.cartas[0].liquido();
        fase(l, (l.fase() + JuegoCristal.Liquido.BUCLE_MS / 3.0) % JuegoCristal.Liquido.BUCLE_MS);
        m.cartas[0].invalidate();
        assertTrue("en otra fase se pintaria distinto: el liquido se esta pintando", distintos(con, foto(m.cartas[0]), 6) > 300);
    }

    @Test
    public void enAhorroDeBateriaElLiquidoDeLasCartasSeParaYAlSalirDeElVuelve() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        todoEnMarcha("de partida", m);
        PowerManager pm = (PowerManager) actividad.getSystemService(Context.POWER_SERVICE);
        Shadows.shadowOf(pm).setIsPowerSaveMode(true);
        app.sendBroadcast(new android.content.Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.pasar(2100);
        todoParado("en ahorro de bateria", m);
        Shadows.shadowOf(pm).setIsPowerSaveMode(false);
        app.sendBroadcast(new android.content.Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.idle();
        todoEnMarcha("al salir del ahorro de bateria", m);
        // Sin el aviso del sistema tambien se entera: lo vuelve a mirar cada dos segundos
        Shadows.shadowOf(pm).setIsPowerSaveMode(true);
        JuegoVistaArnes.pasar(2100);
        todoParado("en ahorro de bateria, sin aviso", m);
    }

    @Test
    public void enAltoContrasteLasCartasNoLlevanLiquido() {
        JuegoMesa m = mesa(Themes.CONTRASTE.id);
        for (int i = 0; i < 4; i++) {
            assertNull(m.cartas[i].liquido());
            assertFalse(m.cartas[i].moviendo());
        }
        assertFalse("y no hay reloj que mover", m.goteando());
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CONTRASTE), 2.625f);
        assertEquals(0, k.azulHondo1 >>> 24);
        assertEquals(0, k.rojoHondo1 >>> 24);
        for (int tipo : new int[]{JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCarta.DOBLE}) assertNull(k.liquidoCarta(tipo, 0));
        // Las del mazo principal no llevan liquido en ningun tema
        assertNull(new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f).liquidoCarta(JuegoCristal.NEUTRA, 0));
        // La carta se pinta lisa, como siempre
        Bitmap a = foto(m.cartas[0]);
        JuegoVistaArnes.pasar(3000);
        assertEquals(0, distintos(a, foto(m.cartas[0]), 0));
    }

    // ================================================================== el coste

    @Test
    public void losPasosDelLiquidoNoRepintanLoDeEncimaDeLaCarta() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        JuegoCartaView carta = m.cartas[3];
        Bitmap primero = foto(carta);
        int antes = carta.pintadas();
        List<android.view.View> yaPedian = new ArrayList<>();
        for (android.view.View v : JuegoVistaArnes.todas(actividad.getWindow().getDecorView())) if (v.isLayoutRequested()) yaPedian.add(v);
        for (int i = 0; i < 40; i++) {
            JuegoVistaArnes.pasar(JuegoTablero.PASO_MS);
            foto(carta);
            for (android.view.View v : JuegoVistaArnes.todas(actividad.getWindow().getDecorView())) {
                assertFalse("el reloj del liquido ha pedido disposicion en " + v.getClass().getSimpleName(), v.isLayoutRequested() && !yaPedian.contains(v));
            }
        }
        assertEquals("cuarenta pasos del liquido, cuarenta repintados: lo de encima (esmerilado, canto, cifra) se pinta una sola vez", antes, carta.pintadas());
        JuegoVistaArnes.pasar(4000);
        Bitmap despues = foto(carta);
        assertEquals(antes, carta.pintadas());
        assertTrue("y aun asi el liquido se ha movido", distintos(primero, despues, 6) > 300);

        // Lo guardado es lo mismo que pintaria directamente: con el liquido parado (misma fase), la carta sale igual
        carta.mover(false);
        Bitmap directo = foto(carta);
        assertTrue("pinta directamente con el liquido parado", carta.pintadas() > antes);
        assertTrue("guardado o directo, la carta es la misma: " + distintos(despues, directo, 3) + " px distintos", distintos(despues, directo, 3) < 40);
        carta.mover(true);

        // En cuanto cambia algo de la carta, lo de encima se rehace: jugar otra la apaga
        foto(carta);
        int ahora = carta.pintadas();
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(600);
        assertTrue(carta.apagada());
        Bitmap apagada = foto(carta);
        assertTrue("al apagarse se vuelve a pintar lo de encima (el velo)", carta.pintadas() > ahora);
        assertTrue("y se ve oscurecida", distintos(despues, apagada, 30) > carta.getWidth() * carta.getHeight() / 3);
        int fin = carta.pintadas();
        for (int i = 0; i < 10; i++) {
            JuegoVistaArnes.pasar(JuegoTablero.PASO_MS);
            foto(carta);
        }
        assertEquals(fin, carta.pintadas());
    }

    @Test
    public void cadaTonoDelLiquidoDeUnaCartaTieneSuMapaDeBitsYNoSeCreaNadaAlPintar() throws Exception {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        for (int tipo : new int[]{JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCarta.DOBLE}) {
            JuegoCristal.Liquido l = k.liquidoCarta(tipo, 0);
            assertNotNull(l);
            final List<Bitmap> vistos = new ArrayList<>();
            Canvas espia = new Canvas(Bitmap.createBitmap(260, 360, Bitmap.Config.ARGB_8888)) {
                @Override public void drawBitmap(Bitmap bm, Rect src, RectF dst, android.graphics.Paint p) {
                    vistos.add(bm);
                    super.drawBitmap(bm, src, dst, p);
                }
            };
            RectF r = new RectF(10, 10, 250, 346);
            k.cartaLiquido(espia, r, tipo, l);
            assertEquals("dos tonos, dos dibujos", 2, vistos.size());
            assertTrue("cada uno con su mapa de bits (el lienzo de un telefono no los copia al dibujarlos)", vistos.get(0) != vistos.get(1));
            Object campo0 = campo(l, "campo");
            long t = 1000;
            l.avanzar(t, 1f);
            for (int i = 0; i < 30; i++) {
                l.avanzar(t += 50, 1f);
                k.cartaLiquido(espia, r, tipo, l);
            }
            assertEquals(62, vistos.size());
            for (int i = 2; i < vistos.size(); i++) assertSame("los mismos en cada paso: no se crea nada al pintar", vistos.get(i % 2), vistos.get(i));
            assertSame(campo0, campo(l, "campo"));
            // Y son pequenos: el liquido es barato a proposito
            assertTrue(vistos.get(0).getWidth() <= 64 && vistos.get(0).getHeight() <= 64);
            // Dos cartas no comparten mapas de bits
            JuegoCristal.Liquido otro = k.liquidoCarta(tipo, 1);
            k.cartaLiquido(espia, r, tipo, otro);
            assertTrue(vistos.get(vistos.size() - 1) != vistos.get(1) && vistos.get(vistos.size() - 2) != vistos.get(0));
        }
    }

    // ================================================================== REGLA DE ORO: nunca aclara bajo la cifra

    /** Pinta el fondo de una carta (y su liquido, si se da) sobre esa base; grabando y reproduciendo si se pide. */
    private static Bitmap fondo(JuegoCristal k, int base, RectF r, int tipo, JuegoCristal.Liquido l, boolean grabado, String signo, String cifras, boolean encima) {
        int w = Math.round(r.right + r.left), h = Math.round(r.bottom + r.top);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Picture g = grabado ? new Picture() : null;
        Canvas cv = grabado ? g.beginRecording(w, h) : new Canvas(b);
        cv.drawColor(base);
        k.cartaFondo(cv, r, tipo, true);
        if (l != null) k.cartaLiquido(cv, r, tipo, l);
        if (encima) k.cartaEncima(cv, r, tipo, signo, cifras, true, false, 0);
        if (grabado) {
            g.endRecording();
            new Canvas(b).drawPicture(g);
        }
        return b;
    }

    private static double lum(int c) { return AppPalette.luminance(c | 0xFF000000); }

    private static final double[] LINEAL = new double[256];
    static {
        for (int i = 0; i < 256; i++) {
            double v = i / 255.0;
            LINEAL[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
    }

    /** La luminancia de un pixel opaco (la misma cuenta que {@link AppPalette#luminance}, con tabla: se llama millones de veces). */
    private static double luz(int c) {
        return 0.2126 * LINEAL[(c >> 16) & 255] + 0.7152 * LINEAL[(c >> 8) & 255] + 0.0722 * LINEAL[c & 255];
    }

    private static int[] pixeles(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    @Test
    public void losTonosDelLiquidoSonMasHondosQueSuCarta() {
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), 2.625f);
            if (k.contraste) continue;
            String t = tema.id + ": ";
            double azul = k.luzMinima(k.azul), rojo = k.luzMinima(k.rojo);
            for (int tono : new int[]{k.azulHondo1, k.azulHondo2}) {
                assertTrue(t + "el liquido de la carta que suma no es mas claro que la carta: " + lum(tono) + " frente a " + azul, lum(tono) <= azul);
                assertTrue(t + "y es translucido, pero se ve", (tono >>> 24) >= 0x60 && (tono >>> 24) < 0xE0);
                assertTrue(t + "es azul: " + Integer.toHexString(tono), Color.blue(tono) > Color.red(tono) + 20 && Color.blue(tono) > Color.green(tono));
                assertTrue(t + "claramente mas hondo que la carta", lum(tono) <= azul * 0.75);
            }
            for (int tono : new int[]{k.rojoHondo1, k.rojoHondo2}) {
                assertTrue(t + "el liquido de la carta que resta no es mas claro que la carta: " + lum(tono) + " frente a " + rojo, lum(tono) <= rojo);
                assertTrue((tono >>> 24) >= 0x60 && (tono >>> 24) < 0xE0);
                assertTrue(t + "es rojo: " + Integer.toHexString(tono), Color.red(tono) > Color.blue(tono) + 20 && Color.red(tono) > Color.green(tono) + 20);
                assertTrue(t + "claramente mas hondo que la carta", lum(tono) <= rojo * 0.75);
            }
            // La doble pasa del azul al rojo en un fundido: su liquido es uno solo, de la mezcla honda de los dos, y
            // no es mas claro que ninguno de sus dos colores
            for (int tono : new int[]{k.dobleHondo1, k.dobleHondo2}) {
                assertTrue(t + "el liquido de la doble no es mas claro que su azul ni que su rojo: " + lum(tono), lum(tono) <= Math.min(azul, rojo));
                assertTrue((tono >>> 24) >= 0x60 && (tono >>> 24) < 0xE0);
                assertTrue(t + "claramente mas hondo que la carta", lum(tono) <= Math.min(azul, rojo) * 0.92);
            }
            // Cada carta, los suyos: azul hondo la que suma, rojo hondo la que resta y la mezcla en la doble
            assertEquals(k.azulHondo1, k.liquidoCarta(JuegoCarta.POSITIVA, 0).tono(0));
            assertEquals(k.azulHondo2, k.liquidoCarta(JuegoCarta.POSITIVA, 0).tono(1));
            assertEquals(k.rojoHondo1, k.liquidoCarta(JuegoCarta.NEGATIVA, 0).tono(0));
            assertEquals(k.rojoHondo2, k.liquidoCarta(JuegoCarta.NEGATIVA, 0).tono(1));
            assertEquals(k.dobleHondo1, k.liquidoCarta(JuegoCarta.DOBLE, 0).tono(0));
            assertEquals(k.dobleHondo2, k.liquidoCarta(JuegoCarta.DOBLE, 0).tono(1));
        }
    }

    /**
     * La regla de oro, sobre los pixeles: la carta con liquido, comparada punto a punto con la misma carta sin el,
     * nunca es mas clara. En todas las fases del bucle, en los temas con liquido, sobre la pagina y sobre sus manchas,
     * en tres tamanos de carta de mano, en un lienzo inmediato y en uno que graba y reproduce despues.
     */
    @Test
    public void elLiquidoDeUnaCartaNuncaAclaraNingunPunto() throws Exception {
        assertEquals("la tabla da la misma luminancia que la casa", AppPalette.luminance(0xFF3366CC), luz(0xFF3366CC), 1e-9);
        float dp = 2.625f;
        float[][] tam = {{64, 90}, {88, 123}, {120, 168}};
        int[] tipos = {JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCarta.DOBLE};
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            if (k.contraste) continue;
            double peor = 0, masOscuro = 0;
            int cubre = 0;
            for (int nt = 0; nt < tam.length; nt++) for (int tipo : tipos) {
                float[] t = tam[nt];
                RectF r = new RectF(8, 8, 8 + t[0] * dp, 8 + t[1] * dp);
                JuegoCristal.Liquido l = k.liquidoCarta(tipo, nt);
                // Debajo de la carta: la pagina y, en el tamano de en medio, tambien sus tres manchas
                for (int nb = 0; nb < (nt == 1 ? k.superficies.length : 6); nb += 6) {
                    int base = k.superficies[nb];
                    Bitmap bSin = fondo(k, base, r, tipo, null, false, "", "", false);
                    int w = bSin.getWidth();
                    int[] sin = pixeles(bSin);
                    for (int i = 0; i < FASES; i++) for (int modo = 0; modo < (nb == 0 ? 2 : 1); modo++) {
                        fase(l, i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                        int[] con = pixeles(fondo(k, base, r, tipo, l, modo == 1, "", "", false));
                        int oscurecidos = 0, n = 0;
                        for (int y = Math.round(r.top); y < r.bottom; y++) for (int x = Math.round(r.left); x < r.right; x++) {
                            int ps = sin[y * w + x], pc = con[y * w + x];
                            n++;
                            if (ps == pc) continue;
                            double a = luz(ps), b = luz(pc);
                            if (b - a > peor) peor = b - a;
                            if (a - b > masOscuro) masOscuro = a - b;
                            if (a - b > 0.004) oscurecidos++;
                        }
                        cubre = Math.max(cubre, 100 * oscurecidos / n);
                        assertTrue(tema.id + ", carta de tipo " + tipo + " de " + t[0] + " dp, fase " + i + "/" + FASES + (modo == 1 ? " (grabado)" : "")
                                + ": el liquido aclara algun punto de la carta (" + peor + " de luminancia)", peor <= 0.0008);
                        // Fuera de la carta no pinta nada (el halo y la pagina, intactos)
                        assertEquals(sin[2 * w + 2], con[2 * w + 2]);
                        int fuera = Math.round(r.centerY()) * w + Math.round(r.right) + 6;
                        assertEquals(sin[fuera], con[fuera]);
                    }
                }
            }
            informe.append(String.format(Locale.ROOT, "MEDIDA liquido de carta %-10s lo mas que aclara un punto %.5f; lo mas que oscurece %.3f; llega a cubrir el %d %% de la carta%n", tema.id, peor, masOscuro, cubre));
            assertTrue(tema.id + ": el liquido se nota (oscurece hasta " + masOscuro + " y cubre hasta el " + cubre + " %)", masOscuro >= 0.008 && cubre >= 15);
        }
        System.out.print(informe);
    }

    /**
     * La carta doble pasa del azul al rojo en un fundido suave que sigue su diagonal, sin linea que la parta: azul en
     * su esquina de arriba a la izquierda, roja en la de abajo a la derecha, y entre una y otra el color cambia poco
     * a poco. Su liquido es uno solo y pasa por toda la carta.
     */
    @Test
    public void laCartaDoblePasaDelAzulAlRojoEnUnFundidoSinLineaYConUnSoloLiquido() throws Exception {
        float dp = 2.625f;
        for (Themes.Theme tema : new Themes.Theme[]{Themes.NOCHE, Themes.DEFAULT, Themes.SITH, Themes.ARENA}) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            RectF r = new RectF(8, 8, 8 + 88 * dp, 8 + 123 * dp);
            JuegoCristal.Liquido l = k.liquidoCarta(JuegoCarta.DOBLE, 2);
            Bitmap bSin = fondo(k, k.fondo, r, JuegoCarta.DOBLE, null, false, "", "", false);
            int w = bSin.getWidth();
            int[] sin = pixeles(bSin);
            // De la esquina azul a la roja, cruzando la diagonal por el centro: empieza azul, acaba roja y no da saltos
            int pasos = 200, anterior = 0, mayorSalto = 0;
            for (int n = 0; n <= pasos; n++) {
                float f = 0.12f + 0.76f * n / pasos;
                int c = sin[Math.round(r.top + r.height() * f) * w + Math.round(r.left + r.width() * f)];
                if (n == 0) assertTrue(tema.id + ": arriba a la izquierda es azul (" + Integer.toHexString(c) + ")", Color.blue(c) > Color.red(c) + 20);
                if (n == pasos) assertTrue(tema.id + ": abajo a la derecha es roja (" + Integer.toHexString(c) + ")", Color.red(c) > Color.blue(c) + 20);
                if (n > 0) mayorSalto = Math.max(mayorSalto, (int) Math.round(distancia(c, anterior)));
                anterior = c;
            }
            assertTrue(tema.id + ": el color salta " + mayorSalto + " niveles de un punto al siguiente: hay una linea", mayorSalto <= 10);
            // Y a lo largo de la propia diagonal el color es el mismo de punta a punta: el fundido la sigue
            int unExtremo = sin[Math.round(r.top + r.height() * 0.30f) * w + Math.round(r.left + r.width() * 0.70f)];
            int otroExtremo = sin[Math.round(r.top + r.height() * 0.70f) * w + Math.round(r.left + r.width() * 0.30f)];
            assertTrue(tema.id + ": a lo largo de la diagonal el color no cambia", distancia(unExtremo, otroExtremo) <= 6);

            // El liquido: uno solo, que pasa por los dos lados
            assertEquals(k.dobleHondo1, l.tono(0));
            assertEquals(k.dobleHondo2, l.tono(1));
            int cambiadosAzul = 0, cambiadosRojo = 0;
            for (int i = 0; i < FASES; i++) {
                fase(l, i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                int[] con = pixeles(fondo(k, k.fondo, r, JuegoCarta.DOBLE, l, false, "", "", false));
                int borde = Math.round(k.radioCarta(r) * 0.4f) + 2;
                for (int y = Math.round(r.top) + borde; y < r.bottom - borde; y += 2) for (int x = Math.round(r.left) + borde; x < r.right - borde; x += 2) {
                    float lado = (x - r.left) / r.width() + (y - r.top) / r.height() - 1f;
                    if (distancia(con[y * w + x], sin[y * w + x]) <= 12) continue;
                    if (lado < 0) cambiadosAzul++;
                    else cambiadosRojo++;
                }
            }
            assertTrue(tema.id + ": el liquido pasa por los dos lados (" + cambiadosAzul + " y " + cambiadosRojo + ")", cambiadosAzul > 200 && cambiadosRojo > 200);
        }
        // En alto contraste sigue partida en dos, con su diagonal marcada: ahi no hay fundido
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CONTRASTE), dp);
        RectF r = new RectF(8, 8, 8 + 88 * dp, 8 + 123 * dp);
        Bitmap b = fondo(k, k.fondo, r, JuegoCarta.DOBLE, null, false, "", "", false);
        int unLado = b.getPixel(Math.round(r.left + r.width() * 0.44f), Math.round(r.top + r.height() * 0.44f));
        int otroLado = b.getPixel(Math.round(r.left + r.width() * 0.56f), Math.round(r.top + r.height() * 0.56f));
        assertTrue("alto contraste: a un lado y a otro de la diagonal, dos colores", distancia(unLado, otroLado) > 40);
    }

    private static double distancia(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255), dg = ((a >> 8) & 255) - ((b >> 8) & 255), db = (a & 255) - (b & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /**
     * El contraste de la cifra blanca contra lo que tiene EXACTAMENTE debajo, con el liquido: la carta se pinta con
     * su rotulo y sin el; los px que cambian son la tinta y lo que habia en ellos, su fondo. Devuelve {contraste
     * contra la luz media del fondo, contraste contra el punto mas claro del fondo (media de 3 x 3 px), px de tinta}.
     */
    private static double[] cifra(JuegoCristal k, int base, RectF r, int tipo, String signo, String cifras, JuegoCristal.Liquido l, boolean grabado) {
        Bitmap bCon = fondo(k, base, r, tipo, l, grabado, signo, cifras, true);
        int w = bCon.getWidth(), h = bCon.getHeight();
        int[] con = pixeles(bCon), sin = pixeles(fondo(k, base, r, tipo, l, grabado, "", "", true));
        float corte = r.top + r.height() * 0.66f;        // por debajo va la cifra de ayuda
        double suma = 0, masClaro = 0;
        int n = 0;
        java.util.HashMap<Integer, Integer> veces = new java.util.HashMap<>();
        for (int y = 1; y < Math.min(h - 1, corte); y++) for (int x = 1; x < w - 1; x++) {
            int i = y * w + x;
            if (con[i] == sin[i]) continue;
            veces.merge(con[i], 1, Integer::sum);
            suma += luz(sin[i]);
            double media = 0;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) media += luz(sin[i + dy * w + dx]);
            masClaro = Math.max(masClaro, media / 9);
            n++;
        }
        if (n == 0) return new double[]{0, 0, 0};
        int tinta = 0, max = 0;
        for (java.util.Map.Entry<Integer, Integer> e : veces.entrySet()) if (e.getValue() > max) { max = e.getValue(); tinta = e.getKey(); }
        double lt = luz(tinta);
        return new double[]{(lt + 0.05) / (suma / n + 0.05), (lt + 0.05) / (masClaro + 0.05), n};
    }

    /**
     * El blanco de la cifra sigue a 4,5:1 sobre los pixeles con el liquido en cualquier momento del bucle, en los
     * ocho temas (el de alto contraste no lleva liquido), en las tres clases de carta de mano, en un lienzo inmediato
     * y en uno que graba. Y nunca peor que sin liquido: ni contra la luz media de lo que tiene debajo ni contra su
     * punto mas claro.
     */
    @Test
    public void elBlancoDeLaCifraSeLeeSobreElLiquidoEnTodasLasFasesYTemas() throws Exception {
        float dp = 2.625f;
        float[][] tam = {{64, 90}, {88, 123}, {120, 168}};
        Object[][] cartas = {{JuegoCarta.POSITIVA, "+", "3"}, {JuegoCarta.NEGATIVA, "\u2212", "2"}, {JuegoCarta.DOBLE, "\u00b1", "4"}, {JuegoCarta.POSITIVA, "+", "5"}};
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            if (k.contraste) {
                assertNull(k.liquidoCarta(JuegoCarta.POSITIVA, 0));
                continue;
            }
            double peor = 99, peorSin = 99, peorPunto = 99, peorPuntoSin = 99;
            String donde = "";
            for (int nt = 0; nt < tam.length; nt++) for (int nc = 0; nc < cartas.length; nc++) {
                float[] t = tam[nt];
                Object[] c = cartas[nc];
                int tipo = (Integer) c[0];
                RectF r = new RectF(8, 8, 8 + t[0] * dp, 8 + t[1] * dp);
                JuegoCristal.Liquido l = k.liquidoCarta(tipo, nc);
                // Debajo de la carta: la pagina y, en el tamano de en medio, tambien sus tres manchas
                for (int nb = 0; nb < (nt == 1 ? k.superficies.length : 6); nb += 6) {
                    int base = k.superficies[nb];
                    double[] sin = cifra(k, base, r, tipo, (String) c[1], (String) c[2], null, false);
                    assertTrue("la cifra se pinta", sin[2] > 50);
                    peorSin = Math.min(peorSin, sin[0]);
                    peorPuntoSin = Math.min(peorPuntoSin, sin[1]);
                    for (int i = 0; i < FASES; i++) for (int modo = 0; modo < (nb == 0 ? 2 : 1); modo++) {
                        fase(l, i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                        double[] con = cifra(k, base, r, tipo, (String) c[1], (String) c[2], l, modo == 1);
                        String caso = tema.id + ", " + c[1] + c[2] + " de " + Math.round(t[0]) + " dp, fase " + i + "/" + FASES + (modo == 1 ? ", grabado" : "");
                        if (con[0] < peor) { peor = con[0]; donde = caso; }
                        peorPunto = Math.min(peorPunto, con[1]);
                        if (con[0] < 4.5) fallos.add(caso + ": " + String.format(Locale.ROOT, "%.2f", con[0]) + ":1");
                        if (con[0] < sin[0] - 0.02 || con[1] < sin[1] - 0.02) {
                            fallos.add(caso + String.format(Locale.ROOT, ": con liquido %.2f:1 (punto mas claro %.2f), sin el %.2f:1 (%.2f)", con[0], con[1], sin[0], sin[1]));
                        }
                    }
                }
            }
            informe.append(String.format(Locale.ROOT, "MEDIDA cifra sobre liquido %-10s peor con liquido %.2f:1 (%s); sin liquido %.2f:1 | contra el punto mas claro: con %.2f, sin %.2f%n",
                    tema.id, peor, donde, peorSin, peorPunto, peorPuntoSin));
        }
        System.out.print(informe);
        assertTrue("con el liquido debajo, el blanco de la cifra baja de 4,5:1 o queda peor que sin el (" + fallos.size() + "):\n  "
                + String.join("\n  ", fallos.subList(0, Math.min(20, fallos.size()))), fallos.isEmpty());
    }

    /** Lo mismo en la mesa de verdad, con la vara de la casa: la captura de la actividad en 16 fases, inmediata y grabada. */
    @Test
    public void enLaMesaLaCifraDeLasCartasDeManoSeLeeEnTodasLasFasesDelLiquido() throws Exception {
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        String[] que = {"+3", "\u22122", "\u00b14", "+5"};
        for (Themes.Theme tema : Themes.ALL) {
            Prefs.get(app).edit().clear().apply();
            Prefs.ui(app).edit().clear().apply();
            JuegoBanco.borrarTodo(app);
            JuegoMesa m = mesa(tema.id);
            float dp = actividad.getResources().getDisplayMetrics().density;
            Rect[] cifra = new Rect[4], ayuda = new Rect[4];
            for (int i = 0; i < 4; i++) {
                RectF r = new RectF(m.cartas[i].rectCarta());
                cifra[i] = JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(r, true, dp));
                ayuda[i] = JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(r, dp));
            }
            double[] minC = {99, 99, 99, 99}, minA = {99, 99, 99, 99};
            int fases = tema.id.equals(Themes.CONTRASTE.id) ? 1 : FASES;
            for (int modo = 0; modo < 2; modo++) for (int i = 0; i < fases; i++) {
                for (int n = 0; n < 4; n++) if (m.cartas[n].liquido() != null) fase(m.cartas[n].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                Bitmap b = modo == 1 ? fotoGrabada() : JuegoVistaArnes.foto(actividad);
                for (int n = 0; n < 4; n++) {
                    if (n != 2) minC[n] = Math.min(minC[n], JuegoMedidasArnes.medir(b, cifra[n]).contraste);   // la doble tiene dos fondos: se mide en la prueba de arriba
                    minA[n] = Math.min(minA[n], JuegoMedidasArnes.medir(b, ayuda[n]).contraste);
                }
            }
            for (int n = 0; n < 4; n++) {
                informe.append(String.format(Locale.ROOT, "MEDIDA mano %-10s %s: cifra %.2f:1, cifra de ayuda %.2f:1%n", tema.id, que[n], minC[n], minA[n]));
                if (n != 2 && minC[n] < 4.5) fallos.add(tema.id + ", " + que[n] + ": cifra " + String.format(Locale.ROOT, "%.2f", minC[n]) + ":1");
                if (n != 2 && minA[n] < 4.5) fallos.add(tema.id + ", " + que[n] + ": cifra de ayuda " + String.format(Locale.ROOT, "%.2f", minA[n]) + ":1");
            }
            ctl.pause().stop().destroy();
        }
        System.out.print(informe);
        assertTrue("en la mesa, la cifra de una carta de mano baja de 4,5:1 en alguna fase del liquido (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    /** La captura como la haria un lienzo que graba y reproduce despues (el de un telefono). */
    private Bitmap fotoGrabada() {
        JuegoVistaArnes.disponer(actividad);
        android.util.DisplayMetrics dm = actividad.getResources().getDisplayMetrics();
        Picture g = new Picture();
        actividad.getWindow().getDecorView().draw(g.beginRecording(dm.widthPixels, dm.heightPixels));
        g.endRecording();
        Bitmap b = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawPicture(g);
        return b;
    }

    /** En un lienzo que graba, la carta con su liquido sale igual que en uno inmediato (cada tono, con su forma). */
    @Test
    public void enUnLienzoQueGrabaLaCartaSaleIgualQueEnUnoInmediato() throws Exception {
        float dp = 2.625f;
        for (Themes.Theme tema : new Themes.Theme[]{Themes.NOCHE, Themes.DEFAULT}) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            for (int tipo : new int[]{JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCarta.DOBLE}) {
                RectF r = new RectF(8, 8, 8 + 88 * dp, 8 + 123 * dp);
                Bitmap directo = fondo(k, k.fondo, r, tipo, k.liquidoCarta(tipo, 0), false, "+", "3", true);
                Bitmap grabado = fondo(k, k.fondo, r, tipo, k.liquidoCarta(tipo, 0), true, "+", "3", true);   // misma semilla: mismas manchas
                int n = distintos(directo, grabado, 6);
                assertTrue(tema.id + ", tipo " + tipo + ": grabada y reproducida, la carta no es la misma: " + n + " px distintos", n < 200);
            }
        }
    }
}
