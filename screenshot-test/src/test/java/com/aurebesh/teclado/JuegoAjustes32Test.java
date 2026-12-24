package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.Layout;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDialog;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Los ultimos ajustes antes de publicar la 3.2, cada uno con su prueba. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoAjustes32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE, ZEN = JuegoBanco.TABLERO_ZEN;
    private static final Themes.Theme[] CLAROS = {Themes.ESTELAR, Themes.ARENA, Themes.SANTUARIO};
    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;
    private JuegoPantalla juego;
    private final List<String> mal = new ArrayList<>();

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        ShadowChoreographer.setPaused(false);
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        RuntimeEnvironment.setFontScale(1f);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().commit();
        Prefs.ui(app).edit().clear().commit();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private static void pantalla(String idioma, int w, int h) {
        RuntimeEnvironment.setQualifiers(idioma + "-w" + w + "dp-h" + h + "dp-" + (w > h ? "land" : "port") + "-420dpi");
    }

    private void abrir(String tema, int pantalla) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").commit();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(pantalla);
        JuegoVistaArnes.disponer(abierta.get());
    }

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String mesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, mesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    private static final String MANO = "p3,n2,d4,p5", SUYA = "p2,n1,p1,p4";

    private JuegoMesa mesa(int tablero, String tema, int turno, JuegoMedidasArnes.Lado h, JuegoMedidasArnes.Lado r) {
        limpiar();
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, turno, false, 2, H, h, r));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        abrir(tema, JuegoPantalla.MESA);
        JuegoVistaArnes.pasar(60);
        return juego.mesa;
    }

    private JuegoMesa miTurno(int tablero, String tema) {
        return mesa(tablero, tema, H, lado(MANO, "0000", "7,6", false, 1), lado(SUYA, "0100", "9,3", false, 0));
    }

    /** El jugador clava 20 y gana la ronda al oponente, que se habia plantado con 17. */
    private JuegoMesa rondaGanada(int tablero, String tema) {
        JuegoMesa m = mesa(tablero, tema, H, lado(MANO, "0000", "9,8", false, 1), lado(SUYA, "1010", "10,7", true, 0));
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(1300);
        assertEquals(JuegoTablero.GANA, m.panel[H].estadoTipo());
        assertEquals(JuegoTablero.PIERDE, m.panel[EL].estadoTipo());
        return m;
    }

    private float dp() { return app.getResources().getDisplayMetrics().density; }

    private void pide(String que, double hay, double minimo) {
        if (!(hay >= minimo)) mal.add(String.format(java.util.Locale.ROOT, "%s: %.2f (pide %.2f)", que, hay, minimo));
    }

    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }

    private static double medir(Bitmap b, View v, RectF r) { return JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(v, r)).contraste; }

    private static Object campo(Object o, String nombre) {
        try {
            Field f = o.getClass().getDeclaredField(nombre);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void poner(Object o, String nombre, Object valor) {
        try {
            Field f = o.getClass().getDeclaredField(nombre);
            f.setAccessible(true);
            f.set(o, valor);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ el Classic, legible en todas partes

    /** Lo mismo que ya cumplian las franjas, donde los paneles van uno junto al otro: la tapa, el apaisado y un telefono muy pequeno. */
    @Test
    public void conLosPanelesJuntosLoApagadoYLosDibujosSeVen() {
        for (int[] q : new int[][]{{360, 400}, {914, 411}, {320, 480}}) for (Themes.Theme t : Themes.ALL) for (int turno = 0; turno < 2; turno++) {
            pantalla("es-rMX", q[0], q[1]);
            JuegoMesa m = turno == H ? miTurno(CLASICO, t.id)
                    : mesa(CLASICO, t.id, EL, lado(MANO, "0000", "10,8", true, 1), lado(SUYA, "0100", "9,3", false, 1));
            String d = q[0] + "x" + q[1] + " " + t.id + (turno == H ? " mi turno" : " su turno");
            assertFalse(d, m.deFrente());
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            for (int i = 0; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                boolean apagada = m.cartas[i].apagada();
                assertEquals(d, turno == EL, apagada);
                pide(d + ", cifra de mano " + i, medir(b, m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, dp())), apagada ? 3 : 4.5);
                if (c.height() >= 30 * dp()) pide(d + ", ayuda de mano " + i, medir(b, m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, dp())), apagada ? 3 : 4.5);
                if (!m.partida().usada(EL, i)) {
                    // (en los dos telefonos mas pequenos la mano del oponente no cabe en su panel y no se ensena)
                    if (q[0] == 914) assertNotNull(d, m.panel[EL].rectDorso(i));
                    if (m.panel[EL].rectDorso(i) != null) pide(d + ", dorso " + i, medir(b, m.panel[EL], m.panel[EL].rectDorso(i)), 3);
                }
            }
            assertNotNull(d, m.panel[H].rectDestello());
            pide(d + ", destello", medir(b, m.panel[H], m.panel[H].rectDestello()), 3);
            for (int j = 0; j < 2; j++) if (m.partida().rondasGanadas(j) > 0) {
                RectF ronda = m.panel[j].conRondas() ? m.panel[j].rectRonda(0) : m.tanteo.rectPunto(j, 0);
                assertTrue(d, ronda.width() > 5 * dp());
                pide(d + ", ronda ganada del panel " + j, medir(b, m.panel[j].conRondas() ? m.panel[j] : m.tanteo, ronda), 3);
            }
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ los estados del Classic en los temas claros

    private static double[] lab(int c) {
        double r = lin(Color.red(c)), g = lin(Color.green(c)), b = lin(Color.blue(c));
        double x = f((0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.9505), y = f(0.2126 * r + 0.7152 * g + 0.0722 * b), z = f((0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.089);
        return new double[]{116 * y - 16, 500 * (x - y), 200 * (y - z)};
    }

    private static double lin(int v) { return v <= 10 ? v / 255.0 / 12.92 : Math.pow((v / 255.0 + 0.055) / 1.055, 2.4); }

    private static double f(double t) { return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116.0; }

    /** Lo que separa dos colores a la vista: 2 apenas se nota; con 20 no se confunden. */
    private static double distancia(int a, int b) {
        double[] p = lab(a), q = lab(b);
        return Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]));
    }

    private static boolean verde(int c) { return Color.green(c) > 1.5 * Color.red(c) && Color.green(c) > 1.3 * Color.blue(c); }

    private static boolean roja(int c) { return Color.red(c) > 2.5 * Color.green(c) && Color.red(c) > 2.5 * Color.blue(c); }

    /** El relleno de la pastilla de estado, su texto y su anillo, medidos en la captura. Devuelve {relleno, anillo}. */
    private int[] estado(String d, Bitmap b, JuegoTablero t) {
        RectF e = t.rectEstado();
        assertNotNull(d, e);
        Rect o = JuegoMedidasArnes.enPantalla(t);
        float h = e.height();
        int y = Math.round(o.top + e.centerY()), medio = o.top + t.getHeight() / 2;
        int relleno = b.getPixel(Math.round(o.left + e.left + h * 0.24f), y), junto = b.getPixel(Math.round(o.left + e.left - 2.5f * dp()), y);
        int filo = b.getPixel(Math.round(o.left + e.left + 0.8f * dp()), y);      // su canto: basta con que uno de los dos se recorte
        pide(d + ", la pastilla se recorta", Math.max(AppPalette.contrast(relleno, junto), AppPalette.contrast(filo, junto)), 3);
        pide(d + ", texto de la pastilla", medir(b, t, new RectF(e.left + h * 0.45f, e.centerY() - h * 0.24f, e.right - h * 0.45f, e.centerY() + h * 0.24f)), 4.5);
        int anillo = b.getPixel(Math.round(o.left + 1.4f * dp()), medio);
        pide(d + ", el anillo contra su panel", AppPalette.contrast(anillo, b.getPixel(Math.round(o.left + 6 * dp()), medio)), 3);
        pide(d + ", el anillo contra la pagina", AppPalette.contrast(anillo, b.getPixel(Math.round(o.left - 2.5f * dp()), medio)), 3);
        return new int[]{relleno, anillo};
    }

    @Test
    public void enLosTemasClarosTurnoGanarYPerderSeDistinguenPorElColor() {
        for (int[] q : new int[][]{{411, 960}, {750, 832}, {360, 400}, {914, 411}}) for (Themes.Theme t : CLAROS) {
            pantalla("es-rMX", q[0], q[1]);
            String d = q[0] + "x" + q[1] + " " + t.id;
            JuegoMesa m = miTurno(CLASICO, t.id);
            int[] turno = estado(d + " turno", JuegoVistaArnes.foto(abierta.get()), m.panel[H]);
            assertEquals(d + ": el turno, en el acento del tema", m.k().acentoTrazo, turno[1]);
            m = rondaGanada(CLASICO, t.id);
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            int[] gana = estado(d + " gana", b, m.panel[H]), pierde = estado(d + " pierde", b, m.panel[EL]);
            for (int i = 0; i < 2; i++) {
                String c = d + (i == 0 ? ", pastilla" : ", anillo") + String.format(" (turno %06X, gana %06X, pierde %06X)", turno[i] & 0xFFFFFF, gana[i] & 0xFFFFFF, pierde[i] & 0xFFFFFF);
                pide(c + ": turno y gana", distancia(turno[i], gana[i]), 20);
                pide(c + ": turno y pierde", distancia(turno[i], pierde[i]), 20);
                pide(c + ": gana y pierde", distancia(gana[i], pierde[i]), 45);
                pide(c + ": ganar es verde", verde(gana[i]) ? 1 : 0, 1);
                pide(c + ": perder es rojo", roja(pierde[i]) ? 1 : 0, 1);
            }
            // Mas de 20 y con arreglo: su total y su aro, del mismo rojo que perder; y tambien el de quien ya se paso, bajo el velo
            m = mesa(CLASICO, t.id, H, lado(MANO, "0000", "9,8,5", false, 1), lado(SUYA, "0100", "10,7", true, 0));
            for (int paso = 0; paso < 2; paso++) {
                if (paso == 1) {
                    m.terminar.performClick();
                    JuegoVistaArnes.pasar(1500);
                    assertEquals(JuegoTablero.PASADO, m.panel[H].estadoTipo());
                }
                b = JuegoVistaArnes.foto(abierta.get());
                JuegoMedidasArnes.Medida total = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[H], m.panel[H].rectContador()));
                pide(d + " total pasado, paso " + paso, total.contraste, 4.5);
                pide(d + String.format(" total pasado, paso %d, rojo (%06X, %06X)", paso, total.tinta & 0xFFFFFF, total.fondo & 0xFFFFFF), roja(total.tinta) || roja(total.fondo) ? 1 : 0, 1);      // (en una cifra tan gruesa puede mandar la tinta)
                if (paso == 0) {
                    RectF e = m.panel[H].rectEstado();
                    float h = e.height();
                    pide(d + " texto de mas de 20", medir(b, m.panel[H], new RectF(e.left + h * 0.45f, e.centerY() - h * 0.24f, e.right - h * 0.45f, e.centerY() + h * 0.24f)), 4.5);
                }
            }
        }
        nadaMal();
    }

    /** Los temas oscuros y los otros dos tableros siguen con sus colores de siempre. */
    @Test
    public void enLosTemasOscurosGanarYPerderNoCambianDeColor() {
        pantalla("es-rMX", 411, 960);
        for (Themes.Theme t : new Themes.Theme[]{Themes.NOCHE, Themes.DATAPAD, Themes.IMPERIAL, Themes.SITH, Themes.CONTRASTE}) {
            JuegoMesa m = rondaGanada(CLASICO, t.id);
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            assertEquals(t.id, m.k().bienLleno, estado(t.id, b, m.panel[H])[0]);
            assertEquals(t.id, m.k().malLleno, estado(t.id, b, m.panel[EL])[0]);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ la pista en el Zensational

    /** La carta que deja en 20 justos lleva alrededor un halo que se recorta de la pagina, en los ocho temas y con los tres tipos de carta. */
    @Test
    public void laPistaBrillaEnElZensational() {
        String[] mesas = {"9,8", "10,7,5", "9,7"};       // con 17, la que suma 3; con 22, la que resta 2; con 16, la doble de 4
        for (int[] q : new int[][]{{411, 960}, {750, 832}}) for (Themes.Theme t : Themes.ALL) for (int i = 0; i < 3; i++) {
            pantalla("es-rMX", q[0], q[1]);
            JuegoMesa m = mesa(ZEN, t.id, H, lado(MANO, "0000", mesas[i], false, 1), lado(SUYA, "0100", "9,3", false, 0));
            JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            for (int j = 0; j < 4; j++) {
                String d = q[0] + "x" + q[1] + " " + t.id + ", mesa " + mesas[i] + ", carta " + j;
                assertEquals(d, i == j, m.cartas[j].senalada());
                Rect c = JuegoMedidasArnes.enPantalla(m.cartas[j], new RectF(m.cartas[j].rectCarta()));
                double halo = 21;                        // el lado que peor se vea de los cuatro
                for (int k = 0; k < 4; k++) {
                    int dx = k == 0 ? -1 : k == 1 ? 1 : 0, dy = k == 2 ? -1 : k == 3 ? 1 : 0;
                    int x = k == 0 ? c.left : k == 1 ? c.right - 1 : c.centerX(), y = k == 2 ? c.top : k == 3 ? c.bottom - 1 : c.centerY();
                    int cerca = Math.round(0.8f * dp()), lejos = Math.round(3.6f * dp());
                    halo = Math.min(halo, AppPalette.contrast(b.getPixel(x + dx * cerca, y + dy * cerca), b.getPixel(x + dx * lejos, y + dy * lejos)));
                }
                if (i == j) pide(d + ": su halo", halo, 3);
                else pide(d + ": sin halo", -halo, -1.35);
            }
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ la luz de los paneles (A1, A4)

    private JuegoTablero panelZensational() { return panel(false, Themes.NOCHE.id); }

    /** El panel del oponente, sin el turno y quieto, en el tablero Zensational o en el modo zen. */
    private JuegoTablero panel(boolean chill, String tema) {
        ShadowChoreographer.setPaused(false);
        pantalla("es-rMX", 750, 832);
        JuegoMesa m = miTurno(ZEN, tema);
        if (chill) {
            // la misma partida, seguida con el modo zen encendido
            juego.ponerChill(true);
            m = juego.mesa;
            JuegoVistaArnes.disponer(abierta.get());
        }
        assertEquals(chill, m.k().calma);
        JuegoVistaArnes.pasar(1500);
        m.parar();                                       // el reloj de la mesa, quieto: aqui solo se mueve lo que se pide
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        JuegoTablero t = m.panel[EL];
        assertFalse(t.activo());
        return t;
    }

    /** Deja correr ese tiempo, fotograma a fotograma. */
    private static void correr(int ms) {
        for (int i = 0; i < ms; i += 16) JuegoVistaArnes.pasar(16);
    }

    private static Bitmap pintar(JuegoTablero t) {
        Bitmap b = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFF000000);                        // opaco: en un punto casi transparente un paso de mas o de menos parece otro color
        t.draw(new Canvas(b));
        return b;
    }

    /** Lo que se apartan dos capturas: {el punto que mas, la media de todos, la parte de puntos que se apartan mas de 2}, en pasos de 255. */
    private static double[] diferencia(Bitmap a, Bitmap b) {
        int max = 0, lejos = 0, n = a.getWidth() * a.getHeight();
        long suma = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            int p = a.getPixel(x, y), q = b.getPixel(x, y);
            if (p == q) continue;
            int d = Math.max(Math.abs(Color.red(p) - Color.red(q)), Math.max(Math.abs(Color.green(p) - Color.green(q)), Math.abs(Color.blue(p) - Color.blue(q))));
            max = Math.max(max, d);
            suma += d;
            if (d > 2) lejos++;
        }
        return new double[]{max, suma / (double) n, lejos / (double) n};
    }

    /** A1: mientras la luz pasa de un panel a otro, el panel se pinta directamente; en reposo, desde lo guardado. Y se ve igual. */
    @Test
    public void mientrasPasaLaLuzElPanelNoSeGuardaEnCadaFotograma() {
        for (int v = 0; v < 3; v++) mientrasPasaLaLuz(panel(v == 0, v == 2 ? Themes.ESTELAR.id : Themes.NOCHE.id));
    }

    private void mientrasPasaLaLuz(JuegoTablero t) {
        t.mover(true);
        pintar(t);
        assertTrue("en reposo, lo guardado vale", (Boolean) campo(t, "fijoAlDia"));
        t.estado(true, false, "", 0, "Su turno", 0);
        for (int ms = 480; ms < 850; ms += 160) {
            correr(ms == 480 ? 480 : 160);
            assertFalse("solo queda la luz", t.animando() || t.marcaBotando());
            assertNotNull(campo(t, "animLuz"));
            Bitmap directo = pintar(t);
            assertFalse(ms + " ms: no se rehace el mapa de bits en cada fotograma", (Boolean) campo(t, "fijoAlDia"));
            // Lo mismo por el camino de antes: a la vista no hay diferencia
            Object luz = campo(t, "animLuz");
            poner(t, "animLuz", null);
            Bitmap guardado = pintar(t);
            assertTrue((Boolean) campo(t, "fijoAlDia"));
            poner(t, "animLuz", luz);
            t.invalidate();
            double[] hay = diferencia(directo, guardado);
            System.out.println("LUZ " + ms + " " + java.util.Arrays.toString(hay));
            assertTrue(ms + " ms: se ve igual " + java.util.Arrays.toString(hay), hay[0] <= 4 && hay[1] <= 1);
        }
        correr(400);
        pintar(t);
        assertTrue("acabada, vuelve a guardarse", (Boolean) campo(t, "fijoAlDia"));
        int van = t.pintadas();
        t.gota(android.os.SystemClock.uptimeMillis());
        pintar(t);
        assertEquals("y el liquido no repinta el contenido", van, t.pintadas());
    }

    /** A1, la otra: el bloque que sube al estrenar la tercera fila. */
    @Test
    public void mientrasSubeElBloqueElPanelNoSeGuardaEnCadaFotograma() {
        pantalla("es-rMX", 750, 832);
        JuegoMesa m = mesa(ZEN, Themes.NOCHE.id, H, lado(MANO, "0000", "2,1,3,1,2,1", false, 0), lado(SUYA, "0000", "4,2,1", false, 0));
        JuegoVistaArnes.pasar(1500);
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        m.cartas[0].performClick();
        correr(750);
        JuegoTablero t = m.panel[H];
        t.mover(true);
        assertFalse("solo queda lo que sube", t.animando() || t.marcaBotando());
        pintar(t);
        assertFalse((Boolean) campo(t, "fijoAlDia"));
        correr(400);
        pintar(t);
        assertTrue("acabado, vuelve a guardarse", (Boolean) campo(t, "fijoAlDia"));
    }

    /** A4: si el turno cambia a medio camino, la luz da la vuelta desde donde iba. */
    @Test
    public void laLuzNoSaltaSiElTurnoCambiaAMedioCamino() {
        JuegoTablero t = panelZensational();
        assertEquals(0f, (Float) campo(t, "luzPanel"), 0f);
        t.estado(true, false, "", 0, "Su turno", 0);
        correr(520);
        float iba = (Float) campo(t, "luzPanel");
        assertTrue("a medio camino: " + iba, iba > 0.3f && iba < 0.95f);
        t.estado(false, false, "", 0, "", 0);
        assertEquals("sigue donde iba", iba, (Float) campo(t, "luzPanel"), 0.001f);
        float antes = iba;
        for (int i = 0; i < 10; i++) {
            correr(64);
            float va = (Float) campo(t, "luzPanel");
            assertTrue("se va apagando, sin saltos: " + antes + ", " + va, va <= antes + 0.001f && antes - va < 0.2f);
            antes = va;
        }
        correr(600);
        assertEquals(0f, (Float) campo(t, "luzPanel"), 0f);
    }

    // ------------------------------------------------------------------ el fondo de la pagina (A5) y el dialogo (C2)

    /** A5: entrar y salir de la mesa del Vintage no vuelve a calcular ningun fondo. */
    @Test
    public void elFondoDeLaPaginaSeCalculaUnaSolaVez() {
        JuegoMesa m = miTurno(VINTAGE, Themes.ESTELAR.id);
        JuegoVistaArnes.foto(abierta.get());
        Drawable deLaMesa = juego.getBackground();
        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.foto(abierta.get());
        Drawable deLaCasa = juego.getBackground();
        assertNotSame(deLaMesa, deLaCasa);
        assertNotNull(((JuegoCristal.Fondo) deLaCasa).guardado());
        Bitmap antes = ((JuegoCristal.Fondo) deLaCasa).guardado(), antesMesa = ((JuegoCristal.Fondo) deLaMesa).guardado();
        // Entre medias cambian las letras de ayuda: las piezas que se guardan no se quedan con lo de antes
        Prefs.get(app).edit().putString(Prefs.HINT_MODE, "off").commit();
        juego.mostrar(JuegoPantalla.MESA);
        assertNotSame(m, juego.mesa);
        assertFalse(juego.mesa.ui().ayuda());
        JuegoVistaArnes.foto(abierta.get());
        assertSame("el de la mesa, el mismo", deLaMesa, juego.getBackground());
        assertSame(antesMesa, ((JuegoCristal.Fondo) deLaMesa).guardado());
        juego.mostrar(JuegoPantalla.VESTIBULO);
        JuegoVistaArnes.foto(abierta.get());
        assertSame("el de la casa, el mismo", deLaCasa, juego.getBackground());
        assertSame(antes, ((JuegoCristal.Fondo) deLaCasa).guardado());
        // Otro tablero no se queda con las piezas de este
        JuegoBanco.ponerTablero(app, ZEN);
        juego.mostrar(JuegoPantalla.MESA);
        assertTrue(juego.mesa.k().minimo && juego.mesa.k().retro == null);
    }

    /** C2: el dialogo de abandonar lleva los colores de la mesa sobre la que sale. */
    @Test
    public void elDialogoDeAbandonarVaConLosColoresDeSuMesa() {
        for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) for (String tema : new String[]{Themes.SITH.id, Themes.ESTELAR.id}) {
            JuegoMesa m = miTurno(tablero, tema);
            m.abandonar.performClick();
            JuegoVistaArnes.idle();
            AlertDialog d = (AlertDialog) ShadowDialog.getLatestDialog();
            assertTrue(d.isShowing());
            AppPalette pal = tablero == VINTAGE ? m.ui().pal : juego.ui.pal;
            String s = tema + ", tablero " + tablero;
            GradientDrawable tarjeta = (GradientDrawable) ((InsetDrawable) d.getWindow().getDecorView().getBackground()).getDrawable();
            assertEquals(s + ": la tarjeta", pal.card, tarjeta.getColor().getDefaultColor());
            assertEquals(s + ": el mensaje", pal.text, ((TextView) d.findViewById(android.R.id.message)).getCurrentTextColor());
            assertEquals(s + ": los botones", pal.accentText, d.getButton(AlertDialog.BUTTON_POSITIVE).getCurrentTextColor());
            // (con la mesa del color del tema, en uno casi negro la tarjeta puede coincidir con la de la casa: ahi solo cuenta de quien es la paleta)
            if (tablero == VINTAGE) assertTrue(s + ": no son los de la casa", pal != juego.ui.pal && (JuegoRetro.variante == JuegoRetro.TEMA || pal.card != juego.ui.pal.card));
            d.dismiss();
            JuegoVistaArnes.idle();
        }
    }

    // ------------------------------------------------------------------ la hoja de compra con la letra muy grande (C1)

    @Test
    public void laHojaDeCompraConservaSusBotonesConLaLetraMuyGrande() {
        int[][] pantallas = {{360, 400}, {914, 411}, {320, 480}, {411, 960}};
        for (String idioma : new String[]{"es-rMX", "en-rUS", "de-rDE"}) for (float letra : new float[]{1f, 1.3f, 1.6f, 2f}) for (int[] q : pantallas) {
            pantalla(idioma, q[0], q[1]);
            RuntimeEnvironment.setFontScale(letra);
            limpiar();
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 700).commit();
            abrir(Themes.ESTELAR.id, JuegoPantalla.TIENDA);
            JuegoTienda t = juego.tienda;
            View[] piden = {t.filaTablero[VINTAGE], t.filaTablero[ZEN], t.cartas.get(0), t.cartas.get(11)};
            for (int i = 0; i < piden.length; i++) {
                String d = idioma + " " + letra + " " + q[0] + "x" + q[1] + ", " + i;
                JuegoVistaArnes.pasar(600);
                piden[i].performClick();
                JuegoVistaArnes.pasar(600);
                JuegoVistaArnes.disponer(abierta.get());
                assertTrue(d, t.hojaAbierta());
                Rect hoja = JuegoMedidasArnes.enPantalla(t.hoja), velo = JuegoMedidasArnes.enPantalla(t.velo);
                pide(d + ": la hoja no se sale por arriba", hoja.top - velo.top, 0);
                for (Button b : new Button[]{t.hojaCancelar, t.hojaComprar}) {
                    pide(d + ": " + b.getText() + " se toca entero", b.getHeight() / dp(), 47.9);
                    pide(d + ": " + b.getText() + " no se sale", hoja.bottom - JuegoMedidasArnes.enPantalla(b).bottom, 0);
                    Layout l = b.getLayout();
                    pide(d + ": " + b.getText() + " en una linea", -l.getLineCount(), -1);
                    pide(d + ": " + b.getText() + " se lee, en dp", b.getTextSize() / dp(), 14);
                    pide(d + ": los dos a la misma altura", -Math.abs(t.hojaCancelar.getTop() - t.hojaComprar.getTop()), 0);
                    pide(d + ": " + b.getText() + " cabe a lo alto", b.getHeight() - b.getPaddingTop() - b.getPaddingBottom() - l.getHeight(), 0);
                }
                // Lo que se vende se ve entero o se desplaza hasta el final
                android.widget.ScrollView sv = (android.widget.ScrollView) t.hoja.getChildAt(0);
                pide(d + ": queda sitio para verlo", sv.getHeight() / dp(), 72);
                if (letra == 1f && q[1] != 411) assertFalse(d + ": con la letra normal cabe entero", sv.canScrollVertically(1));
                sv.scrollTo(0, 100000);
                pide(d + ": se llega al precio", sv.getHeight() + sv.getScrollY() - sv.getChildAt(0).getHeight(), 0);
                t.atras();
            }
        }
        nadaMal();
        // Y se compra
        pantalla("es-rMX", 360, 400);
        RuntimeEnvironment.setFontScale(2f);
        limpiar();
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 700).commit();
        abrir(Themes.ESTELAR.id, JuegoPantalla.TIENDA);
        juego.tienda.filaTablero[VINTAGE].performClick();
        JuegoVistaArnes.pasar(900);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.tocar(abierta.get(), juego.tienda.hojaComprar, 0.5f, 0.5f);
        assertEquals(VINTAGE, JuegoBanco.tablero(app));
    }

    // ------------------------------------------------------------------ los textos

    private String texto(String idioma, int res, Object... con) {
        RuntimeEnvironment.setQualifiers(idioma);
        return app.getString(res, con).replace('\u00a0', ' ');
    }

    private void dice(String idioma, int res, String... trozos) {
        String s = texto(idioma, res, 120, 175);
        for (String t : trozos) assertTrue(idioma + ": falta \u00ab" + t + "\u00bb en \u00ab" + s + "\u00bb", s.contains(t));
    }

    private void calla(String idioma, int res, String trozo) {
        String s = texto(idioma, res, 120, 175);
        assertFalse(idioma + ": sobra \u00ab" + trozo + "\u00bb en \u00ab" + s + "\u00bb", s.contains(trozo));
    }

    /** X1: el vestibulo y el buscador cuentan que la tienda vende tableros. */
    @Test
    public void elVestibuloYElBuscadorDicenQueHayTableros() throws Exception {
        dice("es-rMX", R.string.juego_tienda_resumen, "120", "175", "tableros");
        dice("en-rUS", R.string.juego_tienda_resumen, "120", "175", "boards");
        dice("de-rDE", R.string.juego_tienda_resumen, "120", "175", "Spieltische");
        pantalla("es-rMX", 411, 960);
        for (String busca : new String[]{"tablero", "tableros", "zen", "board", "boards", "Spieltisch"}) {
            limpiar();
            abrir(Themes.ESTELAR.id, JuegoPantalla.VESTIBULO);
            assertTrue(JuegoVistaArnes.hayTexto(juego, "tableros"));
            assertTrue("y se oye", juego.filaTienda.getContentDescription().toString().contains("tableros"));
            MainActivity a = abierta.get();
            JuegoVistaArnes.paginador(a).irA(JuegoPaginador.PRINCIPAL, false);
            JuegoVistaArnes.idle();
            ((EditText) campo(a, "searchField")).setText(busca);
            JuegoVistaArnes.pasar(500);
            View fila = null;
            for (View v : JuegoVistaArnes.todas(a.getWindow().getDecorView())) {
                if (v.getTag() instanceof SettingsSearch.Entry && "juego_nombre".equals(((SettingsSearch.Entry) v.getTag()).id) && JuegoVistaArnes.visible(v)) fila = v;
            }
            assertNotNull("buscar \u00ab" + busca + "\u00bb lleva al juego", fila);
        }
    }

    /** X2 a X6: lo que dicen los tableros y las reglas es verdad y se entiende suelto. */
    @Test
    public void losTextosDeLosTablerosYDelModoZenSonVerdad() {
        calla("es-rMX", R.string.juego_tablero_zen_que, "nada m\u00e1s");
        calla("en-rUS", R.string.juego_tablero_zen_que, "nothing else");
        calla("de-rDE", R.string.juego_tablero_zen_que, "sonst nichts");
        String[] idiomas = {"es-rMX", "en-rUS", "de-rDE"};
        // La lista de estados lleva tambien el empate y de quien es la partida
        dice(idiomas[0], R.string.juego_chill_reglas_paneles, "empate", "de qui\u00e9n es la partida");
        dice(idiomas[1], R.string.juego_chill_reglas_paneles, "a few words on each panel", "tie", "whose match it is");
        dice(idiomas[2], R.string.juego_chill_reglas_paneles, texto(idiomas[2], R.string.juego_marca_empate), "wessen Partie es ist");
        // En ingles una partida es siempre "match" ("game" es el juego entero)
        for (int res : new int[]{R.string.juego_chill_titulo, R.string.juego_chill_jugar_a11y, R.string.juego_chill_otra}) {
            dice(idiomas[1], res, "match");
            calla(idiomas[1], res, "game");
        }
        calla(idiomas[1], R.string.juego_reglas_9, "games");
        calla(idiomas[1], R.string.juego_reglas_9, "unhurried game");
        // El parrafo de los tableros dice quien los vende, y la ultima frase del modo zen, que es lo que se enciende
        assertTrue(texto(idiomas[0], R.string.juego_reglas_6_tableros, 400, 600).startsWith("La tienda tambi\u00e9n vende tableros"));
        assertTrue(texto(idiomas[1], R.string.juego_reglas_6_tableros, 400, 600).startsWith("The shop also sells boards"));
        dice(idiomas[0], R.string.juego_reglas_9, "El modo zen se enciende y se apaga");
        dice(idiomas[1], R.string.juego_reglas_9, "Turn Zen mode on and off");
        dice(idiomas[2], R.string.juego_reglas_9, "Den Zen-Modus schaltest du");
    }
}
