package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Picture;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.PowerManager;
import android.view.View;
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
import org.robolectric.shadows.ShadowDialog;

import java.lang.reflect.Field;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * El liquido del cristal, mirado de cerca: el ciclo de vida de su reloj (que no se quede corriendo), lo que cuesta
 * pintarlo, que se pinte igual en un lienzo que graba (el de un telefono) que en uno inmediato (el de las pruebas)
 * y que lo escrito en los paneles se lea con el liquido en cualquier momento de su bucle.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoFasesTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;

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
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    private void abrir(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).apply();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        actividad = ctl.get();
        JuegoVistaArnes.disponer(actividad);
    }

    /** La mesa con una partida a medias; le toca al jugador, con 7. */
    private JuegoMesa mesa(String tema) {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertTrue(juego.mesa.partida().esperaHumano());
        assertTrue("de partida, el liquido se mueve", mueven(juego.mesa));
        return juego.mesa;
    }

    /** Todo el liquido de la mesa se mueve: el reloj de la mesa, los dos paneles y cada carta de mano que lo lleva. */
    private static boolean mueven(JuegoMesa m) {
        if (!(m.goteando() && m.panel[H].moviendo() && m.panel[RIVAL].moviendo())) return false;
        for (JuegoCartaView c : m.cartas) if (c.liquido() != null && !c.moviendo()) return false;
        return true;
    }

    /** Algo del liquido de la mesa sigue en marcha: el reloj, un panel o una carta de mano. */
    private static boolean alguno(JuegoMesa m) {
        if (m.goteando() || m.panel[H].moviendo() || m.panel[RIVAL].moviendo()) return true;
        for (JuegoCartaView c : m.cartas) if (c.moviendo()) return true;
        return false;
    }

    private static double[] fasesDe(JuegoMesa m) {
        double[] f = new double[2 + m.cartas.length];
        f[0] = m.panel[H].liquido().fase();
        f[1] = m.panel[RIVAL].liquido().fase();
        for (int i = 0; i < m.cartas.length; i++) f[2 + i] = m.cartas[i].liquido() == null ? -1 : m.cartas[i].liquido().fase();
        return f;
    }

    /** El liquido de esa mesa esta parado de verdad: ni la bandera ni la fase (de paneles y cartas) se mueven aunque pase el tiempo. */
    private static void parada(String donde, JuegoMesa m) {
        assertFalse(donde + ": el liquido sigue marcado como moviendose", alguno(m));
        double[] antes = fasesDe(m);
        JuegoVistaArnes.pasar(3000);
        double[] despues = fasesDe(m);
        for (int i = 0; i < antes.length; i++) assertEquals(donde + ": el reloj sigue corriendo (liquido " + i + ")", antes[i], despues[i], 0.0);
        assertFalse(donde, alguno(m));
    }

    /** El liquido de esa mesa se mueve de verdad: la fase avanza con el tiempo. */
    private static void enMarcha(String donde, JuegoMesa m) {
        assertTrue(donde + ": el liquido no arranca (reloj " + m.goteando() + ", H " + m.panel[H].moviendo() + ", rival " + m.panel[RIVAL].moviendo() + ")", mueven(m));
        double a = m.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(1000);
        double d = m.panel[H].liquido().fase() - a;
        if (d < 0) d += JuegoCristal.Liquido.BUCLE_MS;
        assertTrue(donde + ": la fase no avanza: " + d, d > 200 && d < 2500);
    }

    // ================================================================== a) el ciclo de vida del reloj

    @Test
    public void pausaYVueltaDeLaActividad() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        ctl.pause();
        JuegoVistaArnes.idle();
        parada("en pausa", m);
        ctl.resume();
        JuegoVistaArnes.idle();
        enMarcha("de vuelta de la pausa", m);
        ctl.pause().stop();
        JuegoVistaArnes.idle();
        parada("detenida", m);
        ctl.restart().start().resume();
        JuegoVistaArnes.idle();
        enMarcha("de vuelta de detenida", m);
    }

    @Test
    public void atrasAlVestibuloContinuarTiendaYMazo() {
        JuegoMesa vieja = mesa(Themes.DEFAULT.id);
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        JuegoPantalla juego = pg.juego();
        assertTrue(pg.atras());
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        parada("en el vestibulo", vieja);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.idle();
        parada("en la tienda", vieja);
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.idle();
        parada("en el mazo", vieja);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.idle();
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        assertNotSame(vieja, juego.mesa);
        enMarcha("al continuar", juego.mesa);
        parada("la mesa vieja, con la nueva puesta", vieja);
    }

    @Test
    public void paginadorIdaYVueltaConLaMesaPuesta() {
        JuegoMesa m = mesa(Themes.SITH.id);
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        parada("en la pagina de ajustes", m);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        enMarcha("de vuelta en el juego", m);
        // Y con la animacion del paginador
        pg.irA(JuegoPaginador.PRINCIPAL, true);
        JuegoVistaArnes.pasar(600);
        parada("en ajustes (animado)", m);
        pg.irA(JuegoPaginador.JUEGO, true);
        JuegoVistaArnes.pasar(600);
        enMarcha("de vuelta (animado)", m);
        // En pausa estando en ajustes y de vuelta: no arranca a escondidas
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        ctl.pause();
        ctl.resume();
        JuegoVistaArnes.idle();
        parada("reanudada en la pagina de ajustes", m);
    }

    @Test
    public void abandonarLaPartida() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.abandonar.performClick();
        JuegoVistaArnes.idle();
        AlertDialog d = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(d);
        assertTrue("con el dialogo delante la mesa sigue a la vista", mueven(m));
        d.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, JuegoVistaArnes.paginador(actividad).juego().pantalla());
        parada("abandonada", m);
    }

    @Test
    public void finDeRondaFinDePartidaYVueltaAlVestibulo() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.paginador(actividad).juego();
        boolean vistoCartelDeRonda = false;
        for (int i = 0; i < 300 && !m.partida().terminada(); i++) {
            JuegoVistaArnes.hastaJugador(m);
            if (m.cartelVisible()) {
                if (m.partida().terminada()) break;
                assertTrue("con el cartel de fin de ronda, los dos paneles igual", m.panel[H].moviendo() == m.panel[RIVAL].moviendo());
                assertTrue("con el cartel de fin de ronda la mesa sigue a la vista: el liquido sigue", mueven(m));
                vistoCartelDeRonda = true;
                m.cartelBoton.performClick();
                JuegoVistaArnes.idle();
            } else if (m.plantar.isEnabled()) {
                m.plantar.performClick();
                JuegoVistaArnes.idle();
            } else {
                m.terminar.performClick();
                JuegoVistaArnes.idle();
            }
        }
        assertTrue(vistoCartelDeRonda);
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.partida().terminada() && m.cartelVisible());
        assertTrue("con el cartel final los dos paneles igual", m.panel[H].moviendo() == m.panel[RIVAL].moviendo());
        System.out.println("MEDIDA cartel final: moviendo=" + mueven(m));
        m.cartelBoton.performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        parada("acabada la partida, en el vestibulo", m);
    }

    @Test
    public void partidaNuevaDesdeJugar() {
        abrir(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        assertNotNull(juego.jugar);
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(actividad);
        assertNotNull(juego.mesa);
        enMarcha("partida nueva", juego.mesa);
    }

    @Test
    public void destruirLaActividad() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        ctl.pause().stop().destroy();
        JuegoVistaArnes.idle();
        parada("destruida", m);
    }

    /** tras recrear la actividad en la mesa (giro, cambio de tema, modo oscuro) el liquido se queda parado. */
    @Test
    public void alGirarLaMesaNuevaArrancaYLaViejaSePara() {
        JuegoMesa vieja = mesa(Themes.NOCHE.id);
        ctl.recreate();
        MainActivity nueva = ctl.get();
        assertNotSame(actividad, nueva);
        JuegoVistaArnes.disponer(nueva);
        JuegoVistaArnes.idle();
        JuegoPantalla juego = JuegoVistaArnes.paginador(nueva).juego();
        assertNotNull(juego);
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        assertNotSame(vieja, juego.mesa);
        parada("la mesa de antes del giro", vieja);
        assertTrue("la mesa nueva ya esta en la ventana", juego.mesa.panel[H].isAttachedToWindow());
        assertTrue("y la partida sigue (el reloj de la mesa si arranca)", juego.mesa.partida().esperaHumano());
        enMarcha("tras el giro", juego.mesa);
    }

    /**
     * arrancar() antes de unir la mesa a la ventana la dejaba parada para siempre. El reloj del liquido es ahora uno
     * solo, el de la mesa: una mesa que se ensena antes de estar en la ventana arranca al unirse a ella.
     */
    @Test
    public void arrancarAntesDeUnirseALaVentanaArrancaAlUnirse() {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        abrir(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        JuegoMesa m = new JuegoMesa(juego, JuegoBanco.partidaEnCurso(app), 25);
        assertFalse(m.isAttachedToWindow());
        m.arrancar();                                    // la mesa a la vista, aun sin ventana
        assertFalse("sin ventana no corre nada", m.goteando() || alguno(m));
        juego.addView(m, new android.widget.FrameLayout.LayoutParams(1000, 2000));
        JuegoVistaArnes.pasar(500);
        assertTrue(m.isAttachedToWindow() && m.panel[H].isAttachedToWindow());
        assertTrue("unida a la ventana con la mesa a la vista, el liquido deberia moverse", m.goteando() && mueven(m));
        double fase = m.panel[H].liquido().fase();
        JuegoVistaArnes.pasar(1000);
        assertTrue("y avanza", m.panel[H].liquido().fase() != fase);
        // Un panel suelto, sin mesa, no tiene reloj: no se queda nada corriendo por su cuenta
        JuegoTablero t = new JuegoTablero(juego.ui, H);
        t.mover(true);
        juego.addView(t, new android.widget.FrameLayout.LayoutParams(600, 400));
        double suelta = t.liquido().fase();
        JuegoVistaArnes.pasar(1000);
        assertEquals("un panel sin mesa no avanza solo", suelta, t.liquido().fase(), 0.0);
        juego.removeView(m);
        JuegoVistaArnes.pasar(200);
        parada("quitada de la ventana", m);
    }

    /** el ahorro de bateria solo se mira al arrancar; si se activa con la mesa a la vista, el reloj sigue. */
    @Test
    public void alActivarElAhorroDeBateriaConLaMesaALaVistaElLiquidoSePara() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        PowerManager pm = (PowerManager) m.panel[H].getContext().getSystemService(Context.POWER_SERVICE);
        Shadows.shadowOf(pm).setIsPowerSaveMode(true);
        assertTrue(pm.isPowerSaveMode());
        app.sendBroadcast(new android.content.Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.pasar(2000);
        assertFalse("ahorro de bateria activado hace 2 s y el liquido sigue a 20 pasos por segundo", alguno(m));
    }

    /** Lo que si hace bien: con el ahorro ya activo al abrir la mesa, no arranca. */
    @Test
    public void conElAhorroDeBateriaYaActivoNoArranca() {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        abrir(Themes.NOCHE.id);
        Shadows.shadowOf((PowerManager) actividad.getSystemService(Context.POWER_SERVICE)).setIsPowerSaveMode(true);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(actividad);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        parada("en ahorro de bateria", juego.mesa);
    }

    // ================================================================== b) el coste

    private static Bitmap foto(View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, int umbral) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getPixel(x, y), q = b.getPixel(x, y);
                int d = Math.max(Math.max(Math.abs((p >>> 24) - (q >>> 24)), Math.abs(((p >> 16) & 255) - ((q >> 16) & 255))),
                        Math.max(Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)), Math.abs((p & 255) - (q & 255))));
                if (d > umbral) n++;
            }
        }
        return n;
    }

    private static Object campo(Object de, Class<?> clase, String nombre) throws Exception {
        Field f = clase.getDeclaredField(nombre);
        f.setAccessible(true);
        return f.get(de);
    }

    /** Lo comprobado: el reloj no pide medida ni disposicion, los mapas de bits no se rehacen y cuanto cuesta un dibujo. */
    @Test
    public void elRelojNoPideDisposicionYLosMapasDeBitsNoSeRehacen() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        JuegoVistaArnes.disponer(actividad);
        JuegoTablero t = m.panel[H];
        foto(t);
        JuegoCristal.Liquido l = t.liquido();
        Object campo0 = campo(l, JuegoCristal.Liquido.class, "campo"), forma0 = ((Object[]) campo(l, JuegoCristal.Liquido.class, "formas"))[0], forma1 = ((Object[]) campo(l, JuegoCristal.Liquido.class, "formas"))[1];
        assertNotNull(campo0);
        java.util.Set<View> yaPedian = new java.util.HashSet<>();
        for (View v : JuegoVistaArnes.todas(actividad.getWindow().getDecorView())) if (v.isLayoutRequested()) yaPedian.add(v);
        for (int i = 0; i < 40; i++) {
            JuegoVistaArnes.pasar(50);
            for (View v : JuegoVistaArnes.todas(actividad.getWindow().getDecorView())) {
                assertFalse("el reloj del liquido ha pedido disposicion en " + v.getClass().getSimpleName(), v.isLayoutRequested() && !yaPedian.contains(v));
            }
            foto(t);
        }
        assertSame("el mapa de bits de la suma se rehace al dibujar", campo0, campo(l, JuegoCristal.Liquido.class, "campo"));
        assertSame("el mapa de bits de la forma se rehace al dibujar", forma0, ((Object[]) campo(l, JuegoCristal.Liquido.class, "formas"))[0]);
        assertSame(forma1, ((Object[]) campo(l, JuegoCristal.Liquido.class, "formas"))[1]);
        assertTrue("cada tono tiene su mapa de bits", forma0 != forma1 && forma0 != null && forma1 != null);
        System.out.println("MEDIDA mapas de bits: " + ((Bitmap) campo0).getWidth() + "x" + ((Bitmap) campo0).getHeight()
                + " para un panel de " + t.getWidth() + "x" + t.getHeight());

        // Coste: 200 dibujos del panel con liquido y sin el (JVM de escritorio, lienzo por software: solo orientativo)
        Bitmap b = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        JuegoCristal.Vidrio vidrio = (JuegoCristal.Vidrio) t.getBackground();
        for (int i = 0; i < 60; i++) t.draw(cv);
        long t0 = System.nanoTime();
        for (int i = 0; i < 200; i++) t.draw(cv);
        long con = System.nanoTime() - t0;
        vidrio.liquido(null);
        for (int i = 0; i < 60; i++) t.draw(cv);
        t0 = System.nanoTime();
        for (int i = 0; i < 200; i++) t.draw(cv);
        long sin = System.nanoTime() - t0;
        vidrio.liquido(l);
        System.out.println("MEDIDA coste por dibujo del panel: con liquido " + con / 200 / 1000 + " us, sin el " + sin / 200 / 1000 + " us");
    }

    /** "no se crea ningun objeto al pintar" no es verdad: cada mancha rehace el sombreador nativo. */
    @Test
    public void pintarNoRehaceElSombreadorDeLasManchas() throws Exception {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        JuegoCristal.Liquido l = k.liquido(0);
        RectF r = new RectF(0, 0, 400, 220);
        Path forma = new Path();
        forma.addRoundRect(r, 40, 40, Path.Direction.CW);
        Canvas cv = new Canvas(Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888));
        long t = 1000;
        l.avanzar(t, 1f);
        for (int i = 0; i < 50; i++) {
            l.avanzar(t += 50, 1f);
            l.pintar(cv, r, forma);
        }
        Shader bola = (Shader) campo(l, JuegoCristal.Liquido.class, "bola");
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long hilo = Thread.currentThread().getId();
        int rehechos = 0;
        Object limpiador = campo(bola, Shader.class, "mCleaner");
        long antes = mx.getThreadAllocatedBytes(hilo);
        for (int i = 0; i < 200; i++) {
            l.avanzar(t += 50, 1f);
            l.pintar(cv, r, forma);
            Object ahora = campo(bola, Shader.class, "mCleaner");
            if (ahora != limpiador) rehechos++;
            limpiador = ahora;
        }
        long bytes = (mx.getThreadAllocatedBytes(hilo) - antes) / 200;
        System.out.println("MEDIDA pintar: " + bytes + " bytes de monton por dibujo; sombreador rehecho en " + rehechos + " de 200 dibujos");
        assertEquals("dibujos en los que se rehizo el sombreador nativo de las manchas (y su limpiador)", 0, rehechos);
    }

    // ================================================================== el lienzo de un telefono graba; el de las pruebas, no

    /**
     * en un lienzo que graba (el de cualquier vista con aceleracion por hardware) los dos tonos comparten
     * un solo mapa de bits, que se borra y se repinta entre un dibujo y otro; al reproducirse la grabacion los dos
     * dibujos ensenan lo ultimo que hubo en el: el segundo tono, dos veces.
     */
    @Test
    public void enUnLienzoQueGrabaElLiquidoSaleIgualQueEnUnoInmediato() {
        for (Themes.Theme tema : new Themes.Theme[]{Themes.NOCHE, Themes.DEFAULT}) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), 2.625f);
            RectF r = new RectF(0, 0, 400, 220);
            Path forma = new Path();
            forma.addRoundRect(r, 40, 40, Path.Direction.CW);
            Bitmap directo = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
            k.liquido(0).pintar(new Canvas(directo), r, forma);
            Picture grabacion = new Picture();
            k.liquido(0).pintar(grabacion.beginRecording(400, 220), r, forma);   // misma semilla: mismas manchas
            grabacion.endRecording();
            Bitmap grabado = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
            new Canvas(grabado).drawPicture(grabacion);
            int n = distintos(directo, grabado, 6);
            System.out.println("MEDIDA lienzo que graba, " + tema.id + ": " + n + " px distintos de " + 400 * 220);
            assertTrue(tema.id + ": grabado y reproducido, el liquido no es el mismo: " + n + " px distintos de " + 400 * 220, n < 400);
        }
    }

    /** Lo mismo que la anterior, con las piezas de verdad de un telefono: RenderNode y HardwareRenderer. */
    @Test
    public void enUnRenderNodeElLiquidoSaleIgualQueEnUnoInmediato() throws Exception {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        int w = 400, h = 220;
        RectF r = new RectF(0, 0, w, h);
        Path forma = new Path();
        forma.addRoundRect(r, 40, 40, Path.Direction.CW);
        Bitmap directo = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cd = new Canvas(directo);
        cd.drawColor(k.fondo | 0xFF000000);
        k.liquido(0).pintar(cd, r, forma);

        android.graphics.RenderNode nodo = new android.graphics.RenderNode("liquido");
        nodo.setPosition(0, 0, w, h);
        android.graphics.RecordingCanvas rc = nodo.beginRecording();
        rc.drawColor(k.fondo | 0xFF000000);
        k.liquido(0).pintar(rc, r, forma);
        nodo.endRecording();
        android.media.ImageReader lector = android.media.ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 1);
        android.graphics.HardwareRenderer hr = new android.graphics.HardwareRenderer();
        hr.setSurface(lector.getSurface());
        android.media.Image imagen = lector.acquireNextImage();
        hr.setContentRoot(nodo);
        hr.createRenderRequest().syncAndDraw();
        int[] px = new int[w * h];
        imagen.getPlanes()[0].getBuffer().asIntBuffer().get(px);
        hr.destroy();
        Bitmap a = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        a.setPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) px[i] = (px[i] & 0xFF00FF00) | ((px[i] >> 16) & 0xFF) | ((px[i] & 0xFF) << 16);
        b.setPixels(px, 0, w, 0, 0, w, h);
        Picture grabacion = new Picture();
        Canvas pc = grabacion.beginRecording(w, h);
        pc.drawColor(k.fondo | 0xFF000000);
        k.liquido(0).pintar(pc, r, forma);
        grabacion.endRecording();
        Bitmap grabado = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(grabado).drawPicture(grabacion);
        System.out.println("MEDIDA RenderNode frente a Picture (los dos graban): " + Math.min(distintos(grabado, a, 8), distintos(grabado, b, 8)) + " px distintos de " + w * h);
        int n = Math.min(distintos(directo, a, 8), distintos(directo, b, 8));
        System.out.println("MEDIDA RenderNode + HardwareRenderer, noche: " + n + " px distintos de " + w * h);
        assertTrue("con RenderNode y HardwareRenderer el liquido no es el mismo: " + n + " px distintos de " + w * h, n < 400);
    }

    // ================================================================== c) legibilidad sobre pixeles, fase a fase

    private static void fase(JuegoCristal.Liquido l, double ms) throws Exception {
        Field f = JuegoCristal.Liquido.class.getDeclaredField("fase");
        f.setAccessible(true);
        f.setDouble(l, ms);
    }

    private static Object ponerPartida(JuegoTablero t, Object p) throws Exception {
        Field f = JuegoTablero.class.getDeclaredField("p");
        f.setAccessible(true);
        Object antes = f.get(t);
        f.set(t, p);
        return antes;
    }

    /** La captura como la haria un lienzo que graba y reproduce despues (el de un telefono). */
    private static Bitmap fotoGrabada(android.app.Activity a) {
        JuegoVistaArnes.disponer(a);
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        Picture g = new Picture();
        a.getWindow().getDecorView().draw(g.beginRecording(dm.widthPixels, dm.heightPixels));
        g.endRecording();
        Bitmap b = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawPicture(g);
        return b;
    }

    /** Luz de cada pixel de la zona (con el velo encima si toca), promediada en cajas de 3x3 (el grano de un pixel). */
    private static double[] luces(Bitmap b, android.graphics.Rect z, int velo, int[] wh) {
        int w = z.width(), h = z.height();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, z.left, z.top, w, h);
        double[] l = new double[w * h];
        for (int i = 0; i < px.length; i++) l[i] = AppPalette.luminance(velo == 0 ? px[i] : JuegoCristal.sobre(velo, px[i]));
        double[] m = new double[w * h];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                double s = 0;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) s += l[(y + dy) * w + x + dx];
                m[y * w + x] = s / 9;
            }
        }
        wh[0] = w; wh[1] = h;
        return m;
    }

    /** El peor contraste de esa tinta contra cualquier punto de la zona. */
    private static double peor(double[] luz, int[] wh, int tinta) {
        double lt = AppPalette.luminance(tinta), min = 99;
        for (int y = 1; y < wh[1] - 1; y++) {
            for (int x = 1; x < wh[0] - 1; x++) {
                double lf = luz[y * wh[0] + x];
                double c = lt > lf ? (lt + 0.05) / (lf + 0.05) : (lf + 0.05) / (lt + 0.05);
                if (c < min) min = c;
            }
        }
        return min;
    }

    /**
     * Donde se escribe en el panel: toda su mitad de informacion (nombre, marcas, contador, pastilla) o solo donde
     * van el acento y el aviso (el contador y, debajo, la marca escrita).
     */
    private static android.graphics.Rect zonaEscrita(JuegoTablero t, float dp, boolean soloContador) {
        RectF info = t.rectInfo();
        if (!soloContador) return JuegoMedidasArnes.enPantalla(t, info);
        RectF rc = t.rectContador();
        return JuegoMedidasArnes.enPantalla(t, new RectF(info.left, rc.top - 4 * dp, info.right, info.bottom));
    }

    /**
     * Con una vara mas dura que la de la casa: el peor contraste de cada tinta del panel
     * contra CUALQUIER punto (media de 3x3 px) de la zona donde se escribe, con el liquido en 16 fases del bucle, en
     * el panel con el turno y en el panel con velo. Se pinta el panel sin lo escrito y se mide el fondo, dos veces:
     * como lo pinta un lienzo inmediato y como sale grabado y reproducido. Falla lo que sin liquido llega a 4,5:1 y
     * con el no: hoy, solo grabado (el segundo tono dos veces oscurece los temas claros mas de lo que se calculo).
     */
    @Test
    public void loEscritoSeLeeSobreElLiquidoEnTodasLasFasesYTemas() throws Exception {
        StringBuilder informe = new StringBuilder();
        double peorInmediato = 99, peorGrabado = 99;
        String donde = "", dondeGrabado = "";
        int fases = 16;
        for (Themes.Theme tema : Themes.ALL) {
            if (tema.id.equals(Themes.CONTRASTE.id)) continue;       // sin liquido
            JuegoBanco.borrarTodo(app);
            JuegoMesa m = mesa(tema.id);
            JuegoCristal k = JuegoVistaArnes.paginador(actividad).juego().ui.k;
            float dp = actividad.getResources().getDisplayMetrics().density;
            assertTrue(m.panel[H].activo() && m.panel[RIVAL].oscurecido());
            android.graphics.Rect zH = zonaEscrita(m.panel[H], dp, false), zR = zonaEscrita(m.panel[RIVAL], dp, false);
            // El acento y el aviso solo se escriben en la fila del contador (el contador y la pastilla), no en la del nombre
            android.graphics.Rect cH = zonaEscrita(m.panel[H], dp, true), cR = zonaEscrita(m.panel[RIVAL], dp, true);
            Object pH = ponerPartida(m.panel[H], null), pR = ponerPartida(m.panel[RIVAL], null);
            int[] tintasVivo = {k.tinta, k.tenue, k.acento, k.mal}, tintasVelo = {k.tinta, k.tenue, k.acento, k.mal};
            String[] nombres = {"tinta", "tenue", "acento", "aviso"};
            double[][] min = new double[3][8];           // [inmediato, grabado, sin liquido][vivo x4, velo x4]
            int[][] faseDe = new int[3][8];
            for (double[] f : min) java.util.Arrays.fill(f, 99);
            int[] wh = new int[2];
            for (int modo = 0; modo < 3; modo++) {
                if (modo == 2) {
                    ((JuegoCristal.Vidrio) m.panel[H].getBackground()).liquido(null);
                    ((JuegoCristal.Vidrio) m.panel[RIVAL].getBackground()).liquido(null);
                }
                for (int i = 0; i < (modo == 2 ? 1 : fases); i++) {
                    fase(m.panel[H].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                    fase(m.panel[RIVAL].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                    Bitmap b = modo == 1 ? fotoGrabada(actividad) : JuegoVistaArnes.foto(actividad);
                    for (int t = 0; t < 4; t++) {
                        double[] lv = luces(b, t < 2 ? zH : cH, 0, wh);
                        double c = peor(lv, wh, tintasVivo[t]);
                        if (c < min[modo][t]) { min[modo][t] = c; faseDe[modo][t] = i; }
                        double[] lo = luces(b, t < 2 ? zR : cR, k.veloPanel, wh);
                        c = peor(lo, wh, tintasVelo[t]);
                        if (c < min[modo][4 + t]) { min[modo][4 + t] = c; faseDe[modo][4 + t] = i; }
                    }
                }
            }
            ((JuegoCristal.Vidrio) m.panel[H].getBackground()).liquido(m.panel[H].liquido());
            ((JuegoCristal.Vidrio) m.panel[RIVAL].getBackground()).liquido(m.panel[RIVAL].liquido());
            ponerPartida(m.panel[H], pH);
            ponerPartida(m.panel[RIVAL], pR);
            for (int t = 0; t < 8; t++) {
                String que = tema.id + (t < 4 ? " con turno, " : " con velo, ") + nombres[t % 4];
                informe.append(String.format(java.util.Locale.ROOT, "MEDIDA legible %-34s sin liquido %.2f | inmediato %.2f (fase %d/%d) | grabado %.2f (fase %d/%d)%n",
                        que, min[2][t], min[0][t], faseDe[0][t], fases, min[1][t], faseDe[1][t], fases));
                if (min[2][t] < 4.5) continue;           // ya no llegaba sin liquido (el brillo del panel): no es cosa suya
                if (min[0][t] < peorInmediato) { peorInmediato = min[0][t]; donde = que + ", fase " + faseDe[0][t] + "/" + fases; }
                if (min[1][t] < peorGrabado) { peorGrabado = min[1][t]; dondeGrabado = que + ", fase " + faseDe[1][t] + "/" + fases; }
            }
            ctl.pause().stop().destroy();
        }
        System.out.print(informe);
        System.out.println(String.format(java.util.Locale.ROOT, "MEDIDA legible PEOR inmediato %.2f (%s); PEOR grabado %.2f (%s)", peorInmediato, donde, peorGrabado, dondeGrabado));
        assertTrue("con el liquido debajo algo baja de 4,5:1: " + peorInmediato + " en " + donde, peorInmediato >= 4.5);
        assertTrue("grabado y reproducido (como en un telefono) algo baja de 4,5:1: " + peorGrabado + " en " + dondeGrabado, peorGrabado >= 4.5);
    }

    // ================================================================== d) capturas para mirar

    /** Capturas: los dos paneles pintados de inmediato (izquierda) y grabados y reproducidos (derecha), y la esquina ampliada. */
    @Test
    public void capturasParaMirar() throws Exception {
        for (Themes.Theme tema : Themes.ALL) {
            JuegoBanco.borrarTodo(app);
            JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
            abrir(tema.id);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
            juego.continuar.performClick();
            JuegoVistaArnes.disponer(actividad);
            JuegoVistaArnes.hastaJugador(juego.mesa);
            JuegoMesa m = juego.mesa;
            JuegoVistaArnes.pasar(3000);
            Bitmap a = JuegoVistaArnes.foto(actividad), g = fotoGrabada(actividad);
            android.graphics.Rect arriba = JuegoMedidasArnes.enPantalla(m.panel[RIVAL]), abajo = JuegoMedidasArnes.enPantalla(m.panel[H]);
            int alto = abajo.bottom - arriba.top + 16, y0 = arriba.top - 8;
            Bitmap par = Bitmap.createBitmap(a.getWidth() * 2 + 12, alto, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(par);
            cv.drawColor(0xFFFF00FF);
            cv.drawBitmap(a, new android.graphics.Rect(0, y0, a.getWidth(), y0 + alto), new android.graphics.Rect(0, 0, a.getWidth(), alto), null);
            cv.drawBitmap(g, new android.graphics.Rect(0, y0, a.getWidth(), y0 + alto), new android.graphics.Rect(a.getWidth() + 12, 0, 2 * a.getWidth() + 12, alto), null);
            JuegoVistaArnes.guardar(par, "rev_inmediato_y_grabado_" + tema.id + ".png");
            // La esquina de arriba a la izquierda del panel del jugador y un trozo del centro, ampliados
            JuegoMedidasArnes.recortar(a, new android.graphics.Rect(abajo.left - 10, abajo.top - 10, abajo.left + 150, abajo.top + 150), 5, "rev_esquina_" + tema.id + ".png");
            JuegoMedidasArnes.recortar(a, new android.graphics.Rect(abajo.left + 300, abajo.top + 10, abajo.left + 700, abajo.top + 250), 3, "rev_centro_" + tema.id + ".png");
            ctl.pause().stop().destroy();
        }
    }

    // ================================================================== c) con la vara de medir de la casa

    private JuegoMesa mesaGuardada(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        actividad = ctl.get();
        JuegoVistaArnes.disponer(actividad);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(actividad);
        JuegoVistaArnes.pasar(600);
        return juego.mesa;
    }

    /**
     * Lo escrito de verdad, medido como lo miden las pruebas de la casa (JuegoMedidasArnes.medir), pero
     * con el liquido en 16 fases del bucle y no solo en la que sale al abrir la mesa. Dos estados: el jugador con
     * mas de 20 y el turno (contador y "Mas de 20" en la tinta de aviso sobre el panel vivo) y el rival plantado
     * (contador de acento y "Plantado" en el panel con velo). Falla lo que con liquido baja de 4,5:1 y sin el no.
     */
    @Test
    public void conLaVaraDeLaCasaLoEscritoSeLeeEnTodasLasFasesDelLiquido() throws Exception {
        java.util.List<String> fallos = new java.util.ArrayList<>(), fallosGrabado = new java.util.ArrayList<>();
        StringBuilder informe = new StringBuilder();
        int fases = 16;
        String[] que = {"H contador", "H marca", "H nombre", "H carta", "H ayuda", "R contador", "R marca", "R nombre", "R carta", "R ayuda"};
        for (Themes.Theme tema : Themes.ALL) {
            if (tema.id.equals(Themes.CONTRASTE.id)) continue;
            for (int estado = 0; estado < 2; estado++) {
                Prefs.get(app).edit().clear().apply();
                Prefs.ui(app).edit().clear().apply();
                JuegoBanco.borrarTodo(app);
                JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", estado == 0 ? "10,9,5" : "7,6", false);
                JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", estado == 0 ? "0000" : "1100", estado == 0 ? "9,8" : "9,8,p2,n1", estado == 1);
                assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE, h, r));
                JuegoMesa m = mesaGuardada(tema.id);
                float dp = actividad.getResources().getDisplayMetrics().density, sp = actividad.getResources().getDisplayMetrics().scaledDensity;
                assertTrue(m.panel[H].activo() && m.panel[RIVAL].oscurecido());
                android.graphics.Rect[] z = new android.graphics.Rect[10];
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j == 0 ? H : RIVAL];
                    z[j * 5] = JuegoMedidasArnes.enPantalla(t, t.rectContador());
                    z[j * 5 + 1] = t.marcaTipo() == JuegoTablero.SIN_MARCA ? null : JuegoMedidasArnes.zonaPastilla(t, dp, sp);
                    z[j * 5 + 2] = JuegoMedidasArnes.zonaNombre(t, dp);
                    z[j * 5 + 3] = JuegoMedidasArnes.enPantalla(t, JuegoMedidasArnes.zonaCifra(t.rectHueco(0), true, dp));
                    z[j * 5 + 4] = JuegoMedidasArnes.enPantalla(t, JuegoMedidasArnes.zonaAyuda(t.rectHueco(0), dp));
                }
                double[][] min = new double[3][10];
                int[][] faseDe = new int[3][10];
                for (double[] f : min) java.util.Arrays.fill(f, 99);
                for (int modo = 0; modo < 3; modo++) {
                    if (modo == 2) {
                        ((JuegoCristal.Vidrio) m.panel[H].getBackground()).liquido(null);
                        ((JuegoCristal.Vidrio) m.panel[RIVAL].getBackground()).liquido(null);
                    }
                    for (int i = 0; i < (modo == 2 ? 1 : fases); i++) {
                        fase(m.panel[H].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                        fase(m.panel[RIVAL].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                        Bitmap b = modo == 1 ? fotoGrabada(actividad) : JuegoVistaArnes.foto(actividad);
                        for (int q = 0; q < 10; q++) {
                            if (z[q] == null) continue;
                            double c = JuegoMedidasArnes.medir(b, z[q]).contraste;
                            if (c < min[modo][q]) { min[modo][q] = c; faseDe[modo][q] = i; }
                        }
                    }
                }
                for (int q = 0; q < 10; q++) {
                    if (z[q] == null) continue;
                    String donde = tema.id + (estado == 0 ? ", pasado de 20 con turno, " : ", rival plantado, ") + que[q];
                    informe.append(String.format(java.util.Locale.ROOT, "MEDIDA casa %-52s sin liquido %.2f | inmediato %.2f (fase %d/%d) | grabado %.2f (fase %d/%d)%n",
                            donde, min[2][q], min[0][q], faseDe[0][q], fases, min[1][q], faseDe[1][q], fases));
                    if (min[0][q] < 4.5 && min[2][q] >= 4.5) fallos.add(String.format(java.util.Locale.ROOT, "%s: %.2f:1 en la fase %d/%d (sin liquido %.2f)", donde, min[0][q], faseDe[0][q], fases, min[2][q]));
                    if (min[1][q] < 4.5 && min[2][q] >= 4.5) fallosGrabado.add(String.format(java.util.Locale.ROOT, "%s: %.2f:1 en la fase %d/%d (sin liquido %.2f)", donde, min[1][q], faseDe[1][q], fases, min[2][q]));
                }
                ctl.pause().stop().destroy();
            }
        }
        System.out.print(informe);
        System.out.println("MEDIDA casa FALLOS inmediato (" + fallos.size() + "):\n  " + String.join("\n  ", fallos));
        System.out.println("MEDIDA casa FALLOS grabado (" + fallosGrabado.size() + "):\n  " + String.join("\n  ", fallosGrabado));
        assertTrue("con el liquido debajo baja de 4,5:1 lo que sin el si llega (" + fallos.size() + "):\n  " + String.join("\n  ", fallos)
                + "\ny grabado y reproducido, como en un telefono (" + fallosGrabado.size() + "):\n  " + String.join("\n  ", fallosGrabado),
                fallos.isEmpty() && fallosGrabado.isEmpty());
    }
}
