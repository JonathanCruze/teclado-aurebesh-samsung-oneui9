package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * La mesa en dos mitades, medida: cada panel con su informacion a un lado y sus cartas en una rejilla de 3 x 3; quien
 * va ganando, de un vistazo (marcas de rondas grandes, el tanteo entre los paneles, el destello de quien va por
 * delante en la ronda y la senal de turno); "Terminar turno" como boton principal, abajo; la mano grande; y el alto
 * de la pantalla repartido sin franjas vacias. Lo del liquido de las cartas de mano esta en
 * {@link JuegoLiquidoCartasTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoMesaTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() throws Exception {
        cerrar();
        JuegoPantalla.azarFijo = null;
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

    /** Abre la mesa con la partida que haya guardada. */
    private JuegoMesa mesaGuardada(String tema) {
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    /** Mano +3, -2, ±4, +5; el jugador roba 7, 4, 6 y el rival 9, 8. Le toca al jugador, con 7. */
    private JuegoMesa mesa(String tema) {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        JuegoMesa m = mesaGuardada(tema);
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.partida().esperaHumano());
        return m;
    }

    /** Una partida puesta a mano: lo que hay en la mesa de cada uno, quien tiene el turno y las rondas que llevan. */
    private JuegoMesa estado(String tema, int turno, String mesaJugador, String mesaRival, boolean rivalPlantado, int ganadasJugador, int ganadasRival) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", mesaJugador, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", mesaRival, rivalPlantado);
        h.ganadas = ganadasJugador;
        r.ganadas = ganadasRival;
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25,
                turno == H ? JuegoPartida.FASE_DECIDIR : JuegoPartida.FASE_ROBAR, turno, false, 1 + ganadasJugador + ganadasRival, JuegoPartida.NADIE, h, r));
        return mesaGuardada(tema);
    }

    private float dp() { return abierta.get().getResources().getDisplayMetrics().density; }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static Bitmap foto(View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, RectF z) {
        int n = 0;
        for (int y = Math.max(0, Math.round(z.top)); y < Math.min(a.getHeight(), Math.round(z.bottom)); y++) {
            for (int x = Math.max(0, Math.round(z.left)); x < Math.min(a.getWidth(), Math.round(z.right)); x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        }
        return n;
    }

    /** Lienzo que apunta donde se pinta cada texto que es solo un numero: la cifra de ayuda de cada carta y del contador. */
    private static final class Apuntador extends Canvas {
        final List<String> textos = new ArrayList<>();
        final List<float[]> donde = new ArrayList<>();

        Apuntador(Bitmap b) { super(b); }

        @Override public void drawText(String text, float x, float y, Paint paint) {
            apuntar(text, x, y);
            super.drawText(text, x, y, paint);
        }

        @Override public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) {
            apuntar(text.subSequence(start, end).toString(), x, y);
            super.drawText(text, start, end, x, y, paint);
        }

        private void apuntar(String s, float x, float y) {
            if (!s.matches("[0-9]+")) return;
            textos.add(s);
            donde.add(new float[]{x, y});
        }
    }

    // ================================================================== 1) el panel en dos mitades y la rejilla de 3 x 3

    @Test
    public void cadaPanelLlevaSuInformacionAUnLadoYSusCartasEnUnaRejillaDeTresPorTres() {
        // El jugador, con cinco cartas en la mesa (3, 2, 4, 1 y 2): llenan la primera fila y dos huecos de la segunda
        JuegoMesa m = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
        float dp = dp();
        assertFalse("en un telefono en vertical, el rival arriba y el jugador abajo", m.pareados() || m.lateral());
        assertTrue(m.panel[EL].getBottom() <= m.panel[H].getTop());
        // Cada panel, hacia su lado: el del jugador pegado a la izquierda y el del oponente a la derecha
        assertEquals(m.panel[EL].getWidth(), m.panel[H].getWidth());
        int corre = Math.round(JuegoMesa.DESPLAZA_DP * dp), borde = Math.round(JuegoMesa.DESPLAZA_BORDE_DP * dp);
        assertTrue("el del jugador, pegado a la izquierda: a " + m.panel[H].getLeft() / dp + " dp del borde", m.panel[H].getLeft() >= borde - 1 && m.panel[H].getLeft() <= borde + corre);
        assertTrue("el del oponente, pegado a la derecha", m.getWidth() - m.panel[EL].getRight() >= borde - 1 && m.getWidth() - m.panel[EL].getRight() <= borde + corre);
        assertEquals("los dos se corren lo mismo", m.panel[H].getLeft(), m.getWidth() - m.panel[EL].getRight(), 1);
        assertTrue("y se nota: entre uno y otro hay " + (m.panel[EL].getLeft() - m.panel[H].getLeft()) / dp + " dp", m.panel[EL].getLeft() - m.panel[H].getLeft() >= Math.round(12 * dp));
        assertEquals("el tanteo sigue centrado", m.getWidth() / 2f, (m.tanteo.getLeft() + m.tanteo.getRight()) / 2f, 1.5f);
        assertEquals("los dos paneles, iguales", m.panel[EL].getHeight(), m.panel[H].getHeight());
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            assertEquals(9, t.huecos());
            assertEquals(3, JuegoTablero.LADO);
            assertFalse(t.compacto());
            RectF info = t.rectInfo();
            RectF primero = t.rectHueco(0), ultimo = t.rectHueco(8);
            assertTrue("cartas de la rejilla de 48 dp de ancho o mas: " + primero.width() / dp, primero.width() >= 48 * dp);
            assertTrue("y con forma de carta", primero.height() >= primero.width() * 1.25f && primero.height() <= primero.width() * 1.5f);
            // El panel del jugador va en espejo del del oponente: su rejilla a la izquierda y la informacion a la derecha
            if (j == H) assertTrue("el jugador: la rejilla, a la izquierda; la informacion, a la derecha", t.espejo() && ultimo.right <= info.left);
            else assertTrue("el oponente: la informacion, a la izquierda; la rejilla, a la derecha", !t.espejo() && info.right <= primero.left);
            assertTrue("la informacion mide " + info.width() / dp + " dp de ancho", info.width() >= 120 * dp);
            assertTrue("la rejilla ocupa el alto del panel", ultimo.bottom - primero.top >= t.getHeight() * 0.8f);
            for (int i = 0; i < 9; i++) {
                RectF r = t.rectHueco(i);
                assertEquals("columna " + i % 3, primero.left + (i % 3) * (r.width() + (t.rectHueco(1).left - primero.right)), r.left, 0.5f);
                assertEquals("fila " + i / 3, primero.top + (i / 3) * (r.height() + (t.rectHueco(3).top - primero.bottom)), r.top, 0.5f);
            }
            // El contador, enorme: es lo que mas se mira
            RectF contador = t.rectContador();
            // (con los paneles mas estrechos, cada uno hacia su lado, cabe algo menor que a todo el ancho)
            assertTrue("el contador mide " + contador.height() / dp + " dp de alto", contador.height() >= 44 * dp);
            assertTrue("mas alto que una cifra de las cartas de la mano", contador.height() > m.cartas[0].rectCarta().height() * 0.31f);
            assertTrue(info.contains(contador));
        }
        // Se llenan de izquierda a derecha y de arriba abajo: la cifra de ayuda de la carta i cae en el hueco i
        JuegoTablero t = m.panel[H];
        t.mover(false);                                  // con el liquido parado pinta directamente (y deja ver sus textos)
        Apuntador ap = new Apuntador(Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888));
        t.draw(ap);
        t.mover(true);
        String[] valores = {"3", "2", "4", "1", "2"};
        for (int i = 0; i < valores.length; i++) {
            RectF r = t.rectHueco(i);
            boolean dentro = false;
            for (int n = 0; n < ap.textos.size(); n++) if (ap.textos.get(n).equals(valores[i]) && r.contains(ap.donde.get(n)[0], ap.donde.get(n)[1])) dentro = true;
            assertTrue("la carta " + i + " (un " + valores[i] + ") esta en el hueco " + i + ": fila " + i / 3 + ", columna " + i % 3, dentro);
        }
        for (int i = valores.length; i < 9; i++) {
            RectF r = t.rectHueco(i);
            for (float[] xy : ap.donde) assertFalse("el hueco " + i + " esta vacio", r.contains(xy[0], xy[1]));
        }
        assertEquals("el total, en su mitad de informacion", "12", ap.textos.get(indiceEn(ap, t.rectInfo())));
    }

    private static int indiceEn(Apuntador ap, RectF zona) {
        for (int n = 0; n < ap.donde.size(); n++) if (zona.contains(ap.donde.get(n)[0], ap.donde.get(n)[1])) return n;
        throw new AssertionError("ningun numero pintado en " + zona);
    }

    // ================================================================== 2a) las rondas ganadas, grandes, y el tanteo

    private static double distancia(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255), dg = ((a >> 8) & 255) - ((b >> 8) & 255), db = (a & 255) - (b & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    @Test
    public void lasRondasSeDicenUnaSolaVezElTanteoOLasMarcasGrandes() {
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false, 1, 2);
        float dp = dp();
        JuegoCristal k = JuegoVistaArnes.paginador(abierta.get()).juego().ui.k;
        int[] ganadas = {1, 2};
        // Con el tanteo a la vista (el telefono en vertical) los paneles no llevan marcas: seria decirlo dos veces
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            assertFalse("con el tanteo a la vista, el panel " + j + " no lleva marcas de rondas", t.conRondas());
            assertEquals("pero sigue sabiendo las rondas (las dice a un lector de pantalla)", ganadas[j], t.rondas());
            for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) assertTrue("sin marcas no ocupan sitio", t.rectRonda(i).isEmpty());
            assertTrue("ni lleva la fila donde irian: la mesa ensena fuera el tanteo y la mano del oponente", t.sinFila());
            Bitmap sin = foto(t);
            t.sinFila(false);
            t.conRondas(true);
            assertTrue("y con ellas el panel se pinta distinto: ahora no estaban", distintos(sin, foto(t), new RectF(0, 0, t.getWidth(), t.getHeight())) > 200);
        }
        // Donde no hay tanteo (los paneles uno junto al otro en una pantalla pequena) la mesa las pone: grandes, y
        // rellenas las ganadas
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            assertTrue(t.conRondas());
            assertEquals(ganadas[j], t.rondas());
            Bitmap b = foto(t);
            RectF anterior = null;
            for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) {
                RectF r = t.rectRonda(i);
                assertTrue("marca de ronda de " + r.width() / dp + " dp: 16 o mas", r.width() >= 16 * dp && r.height() >= 16 * dp);
                if (anterior != null) assertTrue("separadas", r.left >= anterior.right + 3 * dp);
                anterior = r;
                int centro = b.getPixel(Math.round(r.centerX()), Math.round(r.centerY()));
                boolean rellena = distancia(centro, k.acentoTrazo) < 40;
                assertEquals("jugador " + j + ", marca " + i + (i < ganadas[j] ? ": rellena" : ": hueca") + " (" + Integer.toHexString(centro) + ")", i < ganadas[j], rellena);
                // La hueca no es invisible: su aro se pinta
                int borde = b.getPixel(Math.round(r.left + 1.2f * dp), Math.round(r.centerY()));
                assertTrue("el aro de la marca se ve", distancia(borde, b.getPixel(Math.round(r.right + 2 * dp), Math.round(r.centerY()))) > 25);
            }
        }
        // El tanteo, entre los dos paneles: las rondas de cada uno y, rellena, la ficha de quien va ganando
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        assertTrue("entre los paneles", m.panel[EL].getBottom() <= m.tanteo.getTop() && m.tanteo.getBottom() <= m.panel[H].getTop());
        assertEquals(1, m.tanteo.rondas(H));
        assertEquals(2, m.tanteo.rondas(EL));
        assertEquals("va ganando el rival", EL, m.tanteo.delante());
        assertEquals(app.getString(R.string.juego_rondas_marcador, 1, JuegoRival.nombre(app), 2), m.tanteo.getContentDescription().toString());
        // Las rondas van en puntos que se rellenan, tres por jugador: grandes, y rellenos los ganados
        assertEquals(JuegoPartida.RONDAS_PARA_GANAR, JuegoTanteo.PUNTOS);
        Bitmap bt = foto(m.tanteo);
        int[] llevan = {1, 2};
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < JuegoTanteo.PUNTOS; i++) {
                RectF r = m.tanteo.rectPunto(j, i);
                assertTrue("punto del tanteo de " + r.width() / dp + " dp: 14 o mas", r.width() >= 14 * dp && r.height() >= 14 * dp);
                int centro = bt.getPixel(Math.round(r.centerX()), Math.round(r.centerY()));
                boolean relleno = distancia(centro, k.acentoTrazo) < 40;
                assertEquals("jugador " + j + ", punto " + i + (i < llevan[j] ? ": relleno" : ": hueco") + " (" + Integer.toHexString(centro) + ")", i < llevan[j], relleno);
                // El hueco no es invisible: su aro se pinta
                int borde = bt.getPixel(Math.round(r.left + 1.2f * dp), Math.round(r.centerY()));
                int fuera = bt.getPixel(Math.round(r.centerX()), Math.round(Math.max(0, r.top - 3 * dp)));
                assertTrue("el aro del punto se ve", distancia(borde, fuera) > 25);
                if (i > 0) {
                    // Se rellenan desde el nombre: en dos filas (los paneles uno encima del otro), los dos de izquierda a derecha
                    RectF anterior = m.tanteo.rectPunto(j, i - 1);
                    assertTrue(m.tanteo.apilado());
                    assertTrue(r.left >= anterior.right + 3 * dp);
                }
            }
        }
        assertTrue("los puntos del oponente, en la fila de arriba; los del jugador, en la de abajo (como sus paneles)",
                m.tanteo.rectPunto(EL, 0).bottom <= m.tanteo.rectPunto(H, 0).top && m.tanteo.rectPunto(EL, 0).centerY() < m.tanteo.getHeight() / 2f
                        && m.tanteo.rectPunto(H, 0).centerY() > m.tanteo.getHeight() / 2f);
        // Los nombres, delante de sus puntos y escritos en Aurebesh
        assertEquals(app.getString(R.string.juego_tu), m.tanteo.nombre(H));
        assertEquals(JuegoRival.nombre(app), m.tanteo.nombre(EL));
        RectF nh = m.tanteo.rectNombre(H), ne = m.tanteo.rectNombre(EL);
        assertTrue("el nombre del jugador acaba antes de sus puntos", nh.right <= m.tanteo.rectPunto(H, 0).left - 6 * dp && nh.left >= 0);
        assertTrue("y el del oponente, antes de los suyos", ne.right <= m.tanteo.rectPunto(EL, 0).left - 6 * dp && ne.left >= 0);
        assertTrue("letra de " + nh.height() / dp + " dp", nh.height() >= 8 * dp && ne.height() >= 8 * dp);
    }

    @Test
    public void alGanarUnaRondaElTanteoCambiaConUnPulso() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(17, m.partida().total(H));
        assertEquals(0, m.panel[H].rondas());
        assertEquals(0, m.tanteo.rondas(H));
        assertEquals(JuegoPartida.NADIE, m.tanteo.delante());
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);     // los fotogramas, uno a uno
        try {
            m.cartas[0].performClick();                  // +3: 20 justos; el rival, plantado con 17: gana la ronda
            assertTrue(m.cartelVisible());
            assertEquals(1, m.panel[H].rondas());
            assertFalse("con el tanteo a la vista los paneles no llevan marcas: el gesto lo da el tanteo", m.panel[H].celebrando() || m.panel[EL].celebrando());
            assertTrue("la ficha del tanteo da su pulso", m.tanteo.pulsando());
            assertEquals(1, m.tanteo.rondas(H));
            assertEquals(H, m.tanteo.delante());
            // Con los fotogramas parados cada espera da un solo fotograma: el primero arranca el pulso y el segundo,
            // pasado su tiempo, lo acaba. El punto medio se pone a mano
            org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(260));
            java.lang.reflect.Field ft = JuegoTanteo.class.getDeclaredField("t");
            ft.setAccessible(true);
            ft.setFloat(m.tanteo, 0.5f);
            Bitmap medio = foto(m.tanteo);
            org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(1200));
            assertFalse("el pulso es breve", m.tanteo.pulsando());
            Bitmap fin = foto(m.tanteo);
            RectF r = new RectF(m.tanteo.rectPunto(H, 0));
            r.inset(-r.width(), -r.height());
            assertTrue("a medio gesto el punto recien ganado no se pinta como al acabar", distintos(medio, fin, r) > 20);
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        }
    }

    /** Donde no hay tanteo (la tapa), la ronda ganada se ve en la marca del panel, que se rellena con su gesto. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void sinTanteoLaMarcaRecienGanadaHaceSuGesto() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertEquals(View.INVISIBLE, m.tanteo.getVisibility());
        assertTrue("sin tanteo, cada panel lleva sus marcas", m.panel[H].conRondas() && m.panel[EL].conRondas());
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(17, m.partida().total(H));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);     // los fotogramas, uno a uno
        try {
            m.cartas[0].performClick();                  // +3: 20 justos; el rival, plantado con 17: gana la ronda
            assertEquals(1, m.panel[H].rondas());
            assertTrue("la marca recien ganada hace su gesto", m.panel[H].celebrando());
            assertFalse("la del otro, no", m.panel[EL].celebrando());
            org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(300));
            Bitmap medio = foto(m.panel[H]);
            org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(1200));
            assertFalse("el gesto es breve", m.panel[H].celebrando());
            Bitmap fin = foto(m.panel[H]);
            RectF r = new RectF(m.panel[H].rectRonda(0));
            assertFalse(r.isEmpty());
            r.inset(-r.width(), -r.height());
            assertTrue("a medio gesto la marca no se pinta como al acabar", distintos(medio, fin, r) > 20);
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        }
    }

    @Test
    public void conLasAnimacionesApagadasLaMarcaSeRellenaSinGesto() throws Exception {
        escalaDeAnimacion(0f);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        assertTrue(m.cartelVisible());
        assertEquals(1, m.panel[H].rondas());
        assertFalse(m.panel[H].celebrando() || m.tanteo.pulsando());
        assertEquals(1, m.tanteo.rondas(H));
    }

    // ================================================================== 2b) quien va por delante en la ronda

    /** El destello pintado: los px del acento dentro del sitio del destello. */
    private int pxDeDestello(JuegoTablero t, JuegoCristal k) {
        RectF r = t.rectDestello();
        if (r == null) return 0;
        Bitmap b = foto(t);
        int n = 0;
        for (int y = Math.round(r.top); y < r.bottom; y++) for (int x = Math.round(r.left); x < r.right; x++) if (distancia(b.getPixel(x, y), k.acentoTrazo) < 40) n++;
        return n;
    }

    @Test
    public void elDestelloSigueAQuienVaPorDelanteYNoEstaEnEmpate() {
        JuegoMesa m = mesa(Themes.DATAPAD.id);
        JuegoCristal k = JuegoVistaArnes.paginador(abierta.get()).juego().ui.k;
        JuegoPartida p = m.partida();
        // 7 a 0: va por delante el jugador
        assertEquals(7, p.total(H));
        assertEquals(H, m.ventaja());
        assertTrue(m.panel[H].delante() && !m.panel[EL].delante());
        assertTrue("quien va por detras pierde luz", m.panel[EL].detras() && !m.panel[H].detras());
        assertNotNull(m.panel[H].rectDestello());
        assertNull(m.panel[EL].rectDestello());
        assertTrue("el destello se pinta junto al contador", pxDeDestello(m.panel[H], k) > 40);
        RectF d = m.panel[H].rectDestello(), c = m.panel[H].rectContador();
        assertTrue("junto a su contador, sin pisarlo", d.left >= c.right && d.left - c.right <= 12 * dp() && d.top >= c.top - 1 && d.bottom <= c.bottom);
        assertTrue("y dentro de su mitad", m.panel[H].rectInfo().contains(d));
        assertTrue("es una forma de buen tamano, no un punto", d.width() >= 14 * dp());
        // Es una forma, no solo un color: con el destello el panel no se pinta igual que sin el
        Bitmap con = foto(m.panel[H]);

        // El rival roba un 9: 7 a 9, la ventaja cambia de panel
        m.terminar.performClick();
        JuegoVistaArnes.pasar(JuegoMesa.PAUSA_ROBO + 400);
        assertEquals(9, p.total(EL));
        assertEquals(EL, m.ventaja());
        assertTrue("la ventaja cambia de panel", m.panel[EL].delante() && !m.panel[H].delante());
        assertTrue(m.panel[H].detras());
        assertNull(m.panel[H].rectDestello());
        assertTrue(pxDeDestello(m.panel[EL], k) > 40);
        Bitmap sin = foto(m.panel[H]);
        assertTrue("sin el destello, su sitio se pinta de otra manera", distintos(con, sin, d) > 60);

        // El jugador roba un 4: 11 a 9, vuelve
        JuegoVistaArnes.hastaJugador(m);
        assertEquals(11, p.total(H));
        assertEquals(H, m.ventaja());
        assertTrue(m.panel[H].delante() && !m.panel[EL].delante());
        // Su descripcion para lectores de pantalla tambien lo dice
        assertTrue(m.panel[H].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_delante)));
        assertFalse(m.panel[EL].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_delante)));

        // Empate a 17: nadie lleva destello ni pierde luz
        m = estado(Themes.DATAPAD.id, H, "9,8", "10,7", true, 0, 0);
        assertEquals(JuegoPartida.NADIE, m.ventaja());
        for (int j = 0; j < 2; j++) {
            assertFalse("en empate no hay destello", m.panel[j].delante() || m.panel[j].detras());
            assertNull(m.panel[j].rectDestello());
        }
        // Pasado de 20 (aunque aun pueda salvarse) no va por delante: va el que sigue por debajo
        m = estado(Themes.DATAPAD.id, H, "9,7,7", "8,4", false, 0, 0);
        assertEquals(23, m.partida().total(H));
        assertEquals(EL, m.ventaja());
        assertTrue(m.panel[EL].delante() && !m.panel[H].delante());
        // Los dos pasados: nadie
        m = estado(Themes.DATAPAD.id, H, "9,7,7", "8,7,7", false, 0, 0);
        assertEquals(JuegoPartida.NADIE, m.ventaja());
        // Acabada la ronda, el destello es de quien la gano
        limpiar();
        m = mesa(Themes.DATAPAD.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.cartelVisible() && m.partida().ganadorRonda() == H);
        assertTrue(m.panel[H].delante() && !m.panel[EL].delante());
    }

    // ================================================================== 2c) de quien es el turno

    @Test
    public void laSenalDeTurnoEstaEnElPanelDeQuienLoTieneYSeLee() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            limpiar();
            JuegoMesa m = mesa(tema.id);
            JuegoPartida p = m.partida();
            assertEquals(app.getString(R.string.juego_turno_tu), m.panel[H].turno());
            assertEquals("Tu turno", m.panel[H].turno());
            assertEquals("", m.panel[EL].turno());
            assertTrue("ademas del anillo del panel", m.panel[H].activo());
            RectF pastilla = m.panel[H].rectTurno();
            assertNotNull(tema.id + ": la pastilla del turno se pinta", pastilla);
            assertNull(m.panel[EL].rectTurno());
            // La dice la pastilla de estado del panel (la misma que dira "Plantado" o "Ganaste"): debajo del contador
            assertEquals(JuegoTablero.TURNO, m.panel[H].estadoTipo());
            assertEquals(JuegoTablero.SIN_MARCA, m.panel[H].marcaTipo());
            assertEquals(pastilla, m.panel[H].rectEstado());
            assertTrue("en su mitad de informacion, debajo del contador", m.panel[H].rectInfo().contains(pastilla) && pastilla.top >= m.panel[H].rectContador().bottom);
            assertFalse("sin pisar el nombre", RectF.intersects(pastilla, m.panel[H].rectNombre()));
            assertTrue("grande, se ve de un vistazo: " + pastilla.height() / dp() + " dp", pastilla.height() >= 26 * dp() && pastilla.height() <= 34 * dp());
            double mio = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(abierta.get()), JuegoMedidasArnes.enPantalla(m.panel[H], insetPastilla(pastilla))).contraste;

            m.terminar.performClick();                   // el turno pasa al rival
            assertFalse(p.esperaHumano());
            assertEquals("", m.panel[H].turno());
            assertEquals(app.getString(R.string.juego_turno_rival), m.panel[EL].turno());
            assertNull(m.panel[H].rectTurno());
            RectF suya = m.panel[EL].rectTurno();
            assertNotNull(suya);
            double suyo = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(abierta.get()), JuegoMedidasArnes.enPantalla(m.panel[EL], insetPastilla(suya))).contraste;
            if (mio < 4.5 || suyo < 4.5) fallos.add(tema.id + ": «Tu turno» " + f(mio) + ":1, «Su turno» " + f(suyo) + ":1");
        }
        assertTrue("la senal de turno se lee a 4,5:1 sobre los pixeles (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());

        // Con la ronda acabada (el cartel a la vista) nadie tiene el turno: no hay senal
        limpiar();
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.cartelVisible());
        assertEquals("", m.panel[H].turno());
        assertEquals("", m.panel[EL].turno());
        // No es un texto mas en la mesa (no hay linea de estado): va pintada en el panel
        for (View v : JuegoVistaArnes.todas(m)) {
            if (v instanceof android.widget.TextView) assertFalse(((android.widget.TextView) v).getText().toString().contains("turno")
                    && !((android.widget.TextView) v).getText().toString().equals(app.getString(R.string.juego_terminar)));
        }
    }

    private static RectF insetPastilla(RectF m) {
        float alto = m.height();
        return new RectF(m.left + alto * 0.45f, m.centerY() - alto * 0.24f, m.right - alto * 0.45f, m.centerY() + alto * 0.24f);
    }

    @Test
    public void laSenalDeTurnoEstaEnLosTresIdiomas() {
        String[][] esperado = {{"es-rMX", "Tu turno", "Su turno"}, {"en-rUS", "Your turn", "Their turn"}, {"de-rDE", "Du bist dran", "Am Zug"}};
        for (String[] e : esperado) {
            limpiar();
            RuntimeEnvironment.setQualifiers(e[0] + "-w411dp-h914dp-port-420dpi");
            JuegoMesa m = mesa(Themes.DEFAULT.id);
            assertEquals(e[1], m.panel[H].turno());
            assertNotNull(e[0] + ": cabe en su panel", m.panel[H].rectTurno());
            assertTrue(m.panel[H].rectInfo().contains(m.panel[H].rectTurno()));
            m.terminar.performClick();
            assertEquals(e[2], m.panel[EL].turno());
            assertNotNull(e[0] + ": cabe en el panel del oponente", m.panel[EL].rectTurno());
            assertTrue(m.panel[EL].rectInfo().contains(m.panel[EL].rectTurno()));
            assertFalse("y no pisa su nombre, que sale entero", RectF.intersects(m.panel[EL].rectTurno(), m.panel[EL].rectNombre()));
        }
    }

    // ================================================================== 3) los botones

    @Test
    public void terminarTurnoEsElBotonPrincipalGrandeYAbajo() {
        MainActivity a;
        JuegoMesa m = mesa(Themes.ESTELAR.id);
        a = abierta.get();
        float dp = dp();
        int sombra = JuegoVistaArnes.paginador(a).juego().ui.sombraPx;
        assertTrue("«Terminar turno» mide " + (m.terminar.getHeight() - sombra) / dp + " dp de alto: 64 o mas", m.terminar.getHeight() - sombra >= Math.round(64 * dp));
        assertTrue("y " + 100f * m.terminar.getWidth() / m.getWidth() + " % del ancho: 60 o mas", m.terminar.getWidth() >= 0.6f * m.getWidth());
        assertTrue("«Plantarse», a su lado, de 56 dp o mas", m.plantar.getHeight() - sombra >= Math.round(56 * dp) && m.plantar.getWidth() >= Math.round(88 * dp));
        assertEquals("a la misma altura", m.terminar.getTop(), m.plantar.getTop());
        assertTrue("separados 12 dp o mas: " + (m.terminar.getLeft() - m.plantar.getRight()) / dp, m.terminar.getLeft() - m.plantar.getRight() >= Math.round(12 * dp));
        assertTrue("«Terminar turno» es mas ancho que «Plantarse»", m.terminar.getWidth() > m.plantar.getWidth() * 1.5f);
        assertTrue("abajo, al alcance del pulgar", m.getHeight() - m.terminar.getBottom() <= Math.round(16 * dp) && m.terminar.getTop() > m.getHeight() * 0.85f);
        assertTrue("debajo de la mano", m.cartas[0].getBottom() <= m.terminar.getTop());
        // El principal lleva el acento del tema; el secundario, cristal neutro
        Bitmap b = JuegoVistaArnes.foto(a);
        Rect rt = JuegoMedidasArnes.enPantalla(m.terminar), rp = JuegoMedidasArnes.enPantalla(m.plantar);
        int principal = b.getPixel(rt.left + Math.round(20 * dp), rt.centerY()), secundario = b.getPixel(rp.left + Math.round(8 * dp), rp.centerY());
        assertTrue("el principal y el secundario no se confunden", distancia(principal, secundario) > 80);
        // Y sus rotulos salen enteros, en una linea
        for (android.widget.Button boton : new android.widget.Button[]{m.terminar, m.plantar}) {
            assertEquals(1, boton.getLayout().getLineCount());
            assertEquals(0, boton.getLayout().getEllipsisCount(0));
            assertTrue(boton.getLayout().getLineWidth(0) <= boton.getWidth() - boton.getTotalPaddingLeft() - boton.getTotalPaddingRight() + 0.5f);
        }
        assertTrue("el rotulo del principal, mas grande", m.terminar.getTextSize() > m.plantar.getTextSize());
        // Siguen haciendo lo suyo
        m.plantar.performClick();
        assertTrue(m.partida().plantado(H));
    }

    // ================================================================== 4 y 5) la mano del jugador y la del rival

    @Test
    public void laManoDelJugadorEsGrandeYLaDelRivalSeCuentaDeUnVistazo() {
        // Al rival le quedan dos cartas de mano (gasto la primera y la tercera)
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false, 0, 0);
        float dp = dp();
        JuegoCristal k = JuegoVistaArnes.paginador(abierta.get()).juego().ui.k;
        for (int i = 0; i < 4; i++) {
            RectF c = m.cartas[i].rectCarta();
            assertTrue("carta de mano de " + c.width() / dp + " dp de ancho: 72 o mas", c.width() >= 72 * dp);
            assertEquals("con su proporcion", JuegoUi.PROPORCION, c.width() / c.height(), 0.01f);
            if (i > 0) {
                assertEquals("en una fila", m.cartas[0].getTop(), m.cartas[i].getTop());
                assertTrue("sin pisarse", m.cartas[i].getLeft() >= m.cartas[i - 1].getRight());
            }
        }
        assertTrue("mas grandes que las de la rejilla", m.cartas[0].rectCarta().width() > m.panel[H].rectHueco(0).width() * 1.3f);
        assertTrue("la mano usa el ancho: " + (m.cartas[3].getRight() - m.cartas[0].getLeft()) / (float) m.getWidth(), m.cartas[3].getRight() - m.cartas[0].getLeft() >= m.getWidth() * 0.85f);

        // La mano boca abajo del rival: cuatro sitios de 20 dp o mas; de dorso las que le quedan, hueco las gastadas.
        // En vertical va fuera del panel, en la columna que deja libre a su izquierda, una carta debajo de otra
        assertEquals(2, m.partida().enMano(EL));
        assertNull("el panel del jugador no ensena mano boca abajo", m.panel[H].rectDorso(0));
        assertNull("ni el del oponente, que la lleva al lado", m.panel[EL].rectDorso(0));
        JuegoLado lado = m.lado[EL];
        assertEquals(View.VISIBLE, lado.getVisibility());
        assertEquals(JuegoLado.MANO, lado.que());
        assertTrue("a la izquierda de su panel", lado.getRight() <= m.panel[EL].getLeft() && lado.getLeft() >= 0);
        assertTrue("a su altura", lado.getTop() >= m.panel[EL].getTop() && lado.getBottom() <= m.panel[EL].getBottom());
        Bitmap b = foto(lado);
        int quedan = 0;
        RectF anterior = null;
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            RectF r = lado.rectCarta(i);
            assertTrue("carta boca abajo de " + r.width() / dp + " dp de ancho: 20 o mas", r.width() >= 20 * dp && r.height() > r.width());
            assertTrue("dentro de su columna", r.left >= 0 && r.right <= lado.getWidth() && r.top >= 0 && r.bottom <= lado.getHeight());
            if (anterior != null) assertTrue("una debajo de otra", r.top >= anterior.bottom && r.left == anterior.left);
            anterior = r;
            // El rombo de acento en el centro solo lo llevan las que quedan
            boolean dorso = distancia(b.getPixel(Math.round(r.centerX()), Math.round(r.centerY())), k.acentoTrazo) < 40;
            assertEquals("carta " + i + " del rival: " + (m.partida().usada(EL, i) ? "gastada, hueco" : "le queda, de dorso"), !m.partida().usada(EL, i), dorso);
            if (dorso) quedan++;
        }
        assertEquals("de dorso, tantas como le quedan", m.partida().enMano(EL), quedan);
        assertTrue("las cuatro llenan la columna: " + (lado.rectCarta(3).bottom - lado.rectCarta(0).top) / lado.getHeight(), lado.rectCarta(3).bottom - lado.rectCarta(0).top >= lado.getHeight() * 0.9f);
        assertTrue(m.panel[EL].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_mano_rival, 2)));

        // Donde no hay columna (los paneles uno junto al otro) la lleva dentro, en su fila de marcas
        JuegoTablero t = m.panel[EL];
        t.sinFila(false);
        Bitmap dentro = foto(t);
        quedan = 0;
        anterior = null;
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            RectF r = t.rectDorso(i);
            assertNotNull(r);
            assertTrue("carta boca abajo de " + r.width() / dp + " dp de ancho: 14 o mas", r.width() >= 14 * dp && r.height() > r.width());
            assertTrue(t.rectInfo().contains(r));
            if (anterior != null) assertTrue(r.left >= anterior.right);
            anterior = r;
            if (distancia(dentro.getPixel(Math.round(r.centerX()), Math.round(r.centerY())), k.acentoTrazo) < 40) quedan++;
        }
        assertEquals(m.partida().enMano(EL), quedan);
        // Sin marcas de rondas (el tanteo a la vista), la mano boca abajo empieza donde empezaban ellas
        assertFalse(t.conRondas());
        assertEquals(t.rectInfo().left, t.rectDorso(0).left, 0.5f);
        t.conRondas(true);
        assertTrue("con marcas, no las pisan", t.rectDorso(0).left >= t.rectRonda(2).right + 8 * dp);
    }

    // ================================================================== 6) el alto, bien repartido

    /** Los respiros de arriba abajo, en dp: barra-rival, rival-tanteo, tanteo-jugador, jugador-mano, mano-botones y botones-fondo. */
    private float[] respiros(JuegoMesa m) {
        float dp = dp();
        int sombra = JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx;
        float manoArriba = m.cartas[0].getTop() + m.cartas[0].rectCarta().top, manoAbajo = m.cartas[0].getTop() + m.cartas[0].rectCarta().bottom;
        return new float[]{
                (m.panel[EL].getTop() - m.barra.getBottom()) / dp,
                (m.tanteo.getTop() - (m.panel[EL].getBottom() - sombra)) / dp,
                (m.panel[H].getTop() - m.tanteo.getBottom()) / dp,
                (manoArriba - (m.panel[H].getBottom() - sombra)) / dp,
                (m.terminar.getTop() - manoAbajo) / dp,
                (m.getHeight() - (m.terminar.getBottom() - sombra)) / dp};
    }

    private void sinFranjasVacias(String donde) {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float[] g = respiros(m);
        float min = 999, max = 0;
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < g.length; i++) {
            s.append(f(g[i])).append(i < g.length - 1 ? ", " : "");
            assertTrue(donde + ": nada se pisa (respiro " + i + ": " + g[i] + " dp)", g[i] >= 4);
            assertTrue(donde + ": ninguna franja vacia grande (respiro " + i + ": " + g[i] + " dp)", g[i] <= 30);
            if (i < g.length - 1) {
                min = Math.min(min, g[i]);
                max = Math.max(max, g[i]);
            }
        }
        System.out.println("MEDIDA respiros " + donde + " (dp): " + s);
        assertTrue(donde + ": el aire entre las zonas es parejo: de " + min + " a " + max + " dp", max - min <= 3);
        // Lo que se usa del alto: barra, paneles, tanteo, mano y botones suman casi todo
        float usado = m.barra.getHeight() + m.panel[EL].getHeight() + m.panel[H].getHeight() + m.tanteo.getHeight() + m.cartas[0].getHeight() + m.terminar.getHeight();
        assertTrue(donde + ": las zonas ocupan el " + 100 * usado / m.getHeight() + " % del alto", usado >= 0.84f * m.getHeight());
        // Y los paneles se llevan la mayor parte (no crecen mas alla de lo que piden sus cartas: lo que sobra en una pantalla muy alta va al aire entre zonas)
        assertTrue("los paneles ocupan el " + 100f * (m.panel[EL].getHeight() + m.panel[H].getHeight()) / m.getHeight() + " % del alto",
                m.panel[EL].getHeight() + m.panel[H].getHeight() >= 0.52f * m.getHeight());
    }

    @Test
    public void en411x914NoQuedanFranjasVaciasGrandes() {
        sinFranjasVacias("411 x 914");
    }

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void en411x960NoQuedanFranjasVaciasGrandes() {
        sinFranjasVacias("411 x 960");
        float dp = dp();
        JuegoMesa m = JuegoVistaArnes.paginador(abierta.get()).juego().mesa;
        assertTrue(m.panel[H].rectHueco(0).width() >= 48 * dp && m.cartas[0].rectCarta().width() >= 72 * dp);
        assertTrue(m.terminar.getHeight() >= Math.round(64 * dp) && m.terminar.getWidth() >= 0.6f * m.getWidth());
    }

    // ================================================================== 6) otras pantallas: todo cabe y nada se pisa

    private static boolean pisan(View a, View b) {
        return a.getLeft() < b.getRight() && b.getLeft() < a.getRight() && a.getTop() < b.getBottom() && b.getTop() < a.getBottom();
    }

    @Test
    public void enCualquierPantallaTodoCabeSinDesplazarYNadaSePisa() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w384dp-h800dp-port-420dpi", "w360dp-h740dp-port-420dpi", "w360dp-h640dp-port-xhdpi",
                "w320dp-h568dp-port-xhdpi", "w360dp-h400dp-port-420dpi", "w480dp-h480dp-port-420dpi", "w600dp-h960dp-port-xhdpi", "w914dp-h411dp-land-420dpi", "w740dp-h360dp-land-420dpi",
                "w640dp-h360dp-land-xhdpi", "w832dp-h750dp-land-420dpi", "w1280dp-h800dp-land-xhdpi"};
        StringBuilder informe = new StringBuilder();
        for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) {
            limpiar();
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            // El rival plantado con 19 y el jugador con cinco cartas y el turno: marcas, pastillas y rejilla a medio llenar
            JuegoMesa m = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
            String caso = pantalla + " letra " + letra;
            float dp = dp();
            List<View> zonas = new ArrayList<>(java.util.Arrays.asList((View) m.barra, m.panel[EL], m.panel[H], m.plantar, m.terminar));
            for (JuegoCartaView c : m.cartas) zonas.add(c);
            boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE;
            if (conTanteo && m.tanteo.getTop() >= m.barra.getBottom()) zonas.add(m.tanteo);
            for (int i = 0; i < zonas.size(); i++) {
                View v = zonas.get(i);
                assertTrue(caso + ": " + v.getClass().getSimpleName() + " dentro de la pantalla", v.getLeft() >= 0 && v.getTop() >= 0 && v.getRight() <= m.getWidth() && v.getBottom() <= m.getHeight());
                assertTrue(caso + ": " + v.getClass().getSimpleName() + " con tamano", v.getWidth() > 0 && v.getHeight() > 0);
                for (int j = i + 1; j < zonas.size(); j++) assertFalse(caso + ": " + v.getClass().getSimpleName() + " " + i + " pisa a " + zonas.get(j).getClass().getSimpleName() + " " + j, pisan(v, zonas.get(j)));
            }
            assertEquals(caso + ": los dos paneles, iguales", m.panel[EL].getWidth(), m.panel[H].getWidth());
            assertEquals(m.panel[EL].getHeight(), m.panel[H].getHeight());
            if (m.pareados()) assertTrue(caso + ": uno junto al otro, el jugador a la izquierda y el oponente a la derecha", m.panel[H].getRight() <= m.panel[EL].getLeft());
            else assertTrue(caso + ": el rival arriba y el jugador abajo", m.panel[EL].getBottom() <= m.panel[H].getTop());
            for (int j = 0; j < 2; j++) {
                JuegoTablero t = m.panel[j];
                RectF info = t.rectInfo(), contador = t.rectContador();
                assertTrue(caso + ": huecos de la rejilla legibles: " + t.rectHueco(0).width() / dp + " dp", t.rectHueco(0).width() >= 26 * dp && t.rectHueco(0).height() >= t.rectHueco(0).width());
                assertTrue(caso + ": la rejilla, dentro del panel", t.rectHueco(0).left >= 0 && t.rectHueco(0).top >= 0 && t.rectHueco(8).right <= t.getWidth() + 0.5f && t.rectHueco(8).bottom <= t.getHeight());
                assertTrue(caso + ": el contador, dentro de su mitad y de buen tamano (" + contador.height() / dp + " dp)", contador.left >= info.left - 0.5f && contador.right <= info.right + 0.5f
                        && contador.top >= info.top - 0.5f && contador.bottom <= info.bottom + 0.5f && contador.height() >= 20 * dp);
                for (int i = 0; i < 9; i++) assertFalse(caso + ": el contador no pisa la rejilla", RectF.intersects(contador, t.rectHueco(i)));
                RectF nombre = t.rectNombre();
                assertFalse(caso + ": el contador no pisa el nombre", RectF.intersects(contador, nombre));
                assertEquals(caso + ": las rondas se dicen una sola vez: marcas en el panel solo donde no hay tanteo", !conTanteo, t.conRondas());
                for (int i = 0; i < 3; i++) {
                    RectF r = t.rectRonda(i);
                    if (!t.conRondas()) {
                        assertTrue(caso + ": sin marcas, no ocupan sitio", r.isEmpty());
                        continue;
                    }
                    assertTrue(caso + ": marcas de rondas de 10 dp o mas, dentro de su mitad", r.width() >= 10 * dp && r.left >= info.left - 0.5f && r.right <= info.right + 0.5f && r.bottom <= info.bottom + 0.5f);
                    assertFalse(caso + ": las marcas no pisan el contador", RectF.intersects(r, contador));
                    assertFalse(caso + ": ni el nombre", RectF.intersects(r, nombre));
                }
                RectF marca = t.rectMarca();
                if (j == EL) {
                    assertNotNull(caso + ": plantado lleva su marca escrita", marca);
                    assertTrue(caso + ": la marca, dentro de su mitad", marca.left >= info.left - 0.5f && marca.right <= info.right + 0.5f && marca.top >= info.top - 0.5f && marca.bottom <= info.bottom + 0.5f);
                    assertFalse(caso + ": la marca no pisa el contador", RectF.intersects(marca, contador));
                    assertFalse(caso + ": ni el nombre", RectF.intersects(marca, nombre));
                    if (t.rectDorso(0) != null) for (int i = 0; i < 4; i++) {
                        assertFalse(caso + ": la mano boca abajo no pisa el contador", RectF.intersects(t.rectDorso(i), contador));
                        assertFalse(caso + ": ni la marca", RectF.intersects(t.rectDorso(i), marca));
                        if (t.conRondas()) assertFalse(caso + ": ni las marcas de rondas", RectF.intersects(t.rectDorso(i), t.rectRonda(2)));
                    }
                } else if (t.rectTurno() != null) {
                    assertFalse(caso + ": la senal de turno no pisa el contador", RectF.intersects(t.rectTurno(), contador));
                    assertFalse(caso + ": ni el nombre", RectF.intersects(t.rectTurno(), nombre));
                    assertTrue(caso + ": y cabe en su mitad", t.rectTurno().right <= info.right + 0.5f);
                }
            }
            for (JuegoCartaView c : m.cartas) assertTrue(caso + ": cartas de mano tocables de 48 dp", c.getWidth() >= Math.round(48 * dp) && c.getHeight() >= Math.round(48 * dp) - 1);
            assertTrue(caso + ": botones de 48 dp o mas", m.terminar.getHeight() >= Math.round(48 * dp) && m.plantar.getHeight() >= Math.round(48 * dp));
            assertTrue(caso + ": «Terminar turno» nunca es el pequeno", m.terminar.getWidth() >= m.plantar.getWidth());
            assertEquals(caso + ": rotulos en una linea", 1, m.terminar.getLayout().getLineCount());
            assertEquals(1, m.plantar.getLayout().getLineCount());
            assertEquals(0, m.plantar.getLayout().getEllipsisCount(0));
            informe.append(String.format(Locale.ROOT, "MEDIDA pantalla %-34s %s rejilla %.0f dp, contador %.0f dp, mano %.0f dp, terminar %.0f x %.0f dp, tanteo %s%n", caso,
                    m.lateral() ? "apaisada  " : m.pareados() ? "juntos    " : "vertical  ", m.panel[H].rectHueco(0).width() / dp, m.panel[H].rectContador().height() / dp,
                    m.cartas[0].rectCarta().width() / dp, m.terminar.getWidth() / dp, m.terminar.getHeight() / dp, conTanteo ? "si" : "no"));
        }
        System.out.print(informe);
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
    public void enUnTelefonoPequenoTodoEncogeConProporcion() {
        JuegoMesa m = mesa(Themes.ARENA.id);
        float dp = dp();
        int sombra = JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx;
        assertFalse("sigue en vertical: el rival arriba y el jugador abajo", m.pareados() || m.lateral());
        assertTrue(m.panel[EL].getBottom() <= m.tanteo.getTop() && m.tanteo.getBottom() <= m.panel[H].getTop());
        assertTrue(m.panel[H].getBottom() <= m.cartas[0].getTop() && m.cartas[0].getBottom() <= m.terminar.getTop());
        assertFalse(m.panel[H].compacto());
        assertTrue("rejilla de " + m.panel[H].rectHueco(0).width() / dp + " dp", m.panel[H].rectHueco(0).width() >= 30 * dp);
        assertTrue("mano de " + m.cartas[0].rectCarta().width() / dp + " dp", m.cartas[0].rectCarta().width() >= 64 * dp);
        assertTrue("«Terminar turno» sigue siendo el grande", m.terminar.getHeight() - sombra >= Math.round(64 * dp) && m.terminar.getWidth() >= 0.6f * m.getWidth());
        assertTrue(m.terminar.getLeft() - m.plantar.getRight() >= Math.round(12 * dp));
        assertTrue("el contador sigue siendo lo mas grande del panel", m.panel[H].rectContador().height() >= 40 * dp);
        float[] g = respiros(m);
        for (float x : g) assertTrue("respiro de " + x + " dp", x >= 4 && x <= 20);
    }

    // ================================================================== 7) el tanteo se lee y el cartel no lo repite

    @Test
    public void elTanteoSeLeeEnLosOchoTemas() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoMesa m = estado(tema.id, H, "9,7", "8,4", false, 1, 2);
            float dp = dp();
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            // Los nombres (en Aurebesh), a 4,5:1; los puntos (rellenos y huecos), que son dibujo, a 3:1
            RectF nh = m.tanteo.rectNombre(H), ne = m.tanteo.rectNombre(EL);
            nh.inset(-3 * dp, -3 * dp);
            ne.inset(-3 * dp, -3 * dp);
            double tu = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.tanteo, nh)).contraste;
            double rival = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.tanteo, ne)).contraste;
            RectF lleno = m.tanteo.rectPunto(EL, 0), hueco = m.tanteo.rectPunto(H, 2);
            lleno.inset(-3 * dp, -3 * dp);
            hueco.inset(-3 * dp, -3 * dp);
            double relleno = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.tanteo, lleno)).contraste;
            double aro = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.tanteo, hueco)).contraste;
            if (Math.min(tu, rival) < 4.5 || Math.min(relleno, aro) < 3.0) {
                fallos.add(tema.id + ": nombre del jugador " + f(tu) + ":1, nombre del oponente " + f(rival) + ":1, punto relleno " + f(relleno) + ":1, punto hueco " + f(aro) + ":1");
            }
        }
        assertTrue("el tanteo se lee sobre los pixeles: nombres a 4,5:1 y puntos a 3:1 (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    @Test
    public void conElTanteoALaVistaElCartelNoRepiteLasRondasPeroLasSigueDiciendo() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        JuegoVistaArnes.disponer(abierta.get());
        assertTrue(m.cartelVisible());
        String rondas = app.getString(R.string.juego_rondas_marcador, 1, JuegoRival.nombre(app), 0);
        assertEquals(rondas, m.cartelRondas.getText().toString());
        assertEquals("el tanteo esta a la vista, justo encima: el cartel no lo repite", View.GONE, m.cartelRondas.getVisibility());
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        assertTrue("pero el cartel se lo sigue diciendo a un lector de pantalla", m.cartel.getContentDescription().toString().contains(rondas));
        assertTrue(m.anunciado.contains(rondas));
        // El cartel ocupa el sitio de la mano y los botones, sin tapar el contador del jugador
        assertTrue(m.cartel.getBottom() <= m.getHeight() && m.cartel.getTop() >= m.panel[H].getTop() + m.panel[H].rectContador().bottom);
        float dp = dp();
        assertTrue("su boton, grande y abajo", m.cartelBoton.getHeight() >= Math.round(60 * dp) && m.getHeight() - m.cartel.getBottom() <= Math.round(16 * dp));
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void enLaTapaElCartelSiDiceLasRondasPorqueNoHayTanteo() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        JuegoVistaArnes.disponer(abierta.get());
        assertTrue(m.cartelVisible() && m.pareados());
        assertEquals(View.INVISIBLE, m.tanteo.getVisibility());
        assertEquals(View.VISIBLE, m.cartelRondas.getVisibility());
        assertEquals("las marcas de cada panel siguen contando las rondas", 1, m.panel[H].rondas());
    }

    // ================================================================== la eleccion de signo, en el sitio de la mano

    @Test
    public void laEleccionDeSignoOcupaElSitioDeLaManoYNoTapaElContador() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float dp = dp();
        m.cartas[2].performClick();
        JuegoVistaArnes.disponer(abierta.get());
        assertTrue(m.eligiendoSigno());
        assertEquals(View.VISIBLE, m.signo.getVisibility());
        assertTrue("pegada abajo", m.getHeight() - m.signo.getBottom() <= Math.round(16 * dp));
        assertTrue("sin tapar el contador ni la primera fila de la rejilla del jugador",
                m.signo.getTop() >= m.panel[H].getTop() + Math.max(m.panel[H].rectContador().bottom, m.panel[H].rectHueco(0).bottom));
        assertTrue("las dos opciones y cancelar, de 48 dp", m.signoMas.getHeight() >= Math.round(48 * dp) && m.signoMenos.getHeight() >= Math.round(48 * dp)
                && m.signoCancelar.getHeight() >= Math.round(48 * dp) && m.signoCancelar.getWidth() >= Math.round(48 * dp));
        assertTrue(m.signoMasCarta.rectCarta().width() >= 60 * dp);
        m.signoCancelar.performClick();
        assertFalse(m.eligiendoSigno());
    }

    /** La ronda y la apuesta pesan en la barra, y "Abandonar" es un boton que se ve como tal, apartado a la derecha. */
    @Test
    public void laBarraDaPesoALaRondaYLaApuestaYAbandonarEsUnBoton() {
        for (String tema : new String[]{Themes.NOCHE.id, Themes.ESTELAR.id}) {
            JuegoMesa m = mesa(tema);
            float dp = dp();
            assertTrue("cifra de la ronda de " + m.cifraRonda.getHeight() / dp + " dp de alto: 20", m.cifraRonda.getHeight() >= Math.round(JuegoMesa.CIFRA_BARRA_DP * dp) - 1);
            assertTrue("y la de la apuesta", m.cifraApuesta.getHeight() >= Math.round(JuegoMesa.CIFRA_BARRA_DP * dp) - 1);
            assertEquals(20f, JuegoMesa.CIFRA_BARRA_DP, 0f);
            // Abandonar: una pastilla de cristal con 48 dp para el dedo, a la derecha y sin pisar los datos
            View ab = m.abandonar;
            assertEquals(app.getString(R.string.juego_abandonar), m.abandonar.getText().toString());
            assertTrue("48 dp para el dedo", ab.getHeight() >= Math.round(48 * dp) && ab.getWidth() >= Math.round(48 * dp));
            assertTrue("dentro de la barra", ab.getTop() >= 0 && ab.getBottom() <= m.barra.getHeight());
            assertTrue("apartado: a la derecha de la ronda y la apuesta, con aire", ab.getLeft() >= m.cifraApuesta.getRight() + Math.round(24 * dp)
                    || ab.getLeft() >= ((View) m.cifraApuesta.getParent()).getRight() + Math.round(24 * dp));
            assertTrue(ab.getBackground() instanceof android.graphics.drawable.InsetDrawable);
            Bitmap b = foto(m.barra);
            float cy = ab.getBottom() - dp - JuegoUi.PASTILLA_DP * dp / 2f;      // el centro de la pastilla, que va abajo en su vista
            int dentro = b.getPixel(Math.round(ab.getLeft() + 8 * dp), Math.round(cy));
            int fuera = b.getPixel(Math.round(ab.getLeft() + 8 * dp), Math.round(ab.getTop() + 2 * dp));
            assertTrue(tema + ": la pastilla se pinta: no es solo texto (" + Integer.toHexString(dentro) + " frente a " + Integer.toHexString(fuera) + ")", distancia(dentro, fuera) > 8);
            // A la altura de la pastilla del marcador de pagina (su centro, a 38 dp de arriba)
            assertEquals(tema + ": la pastilla, a la altura del marcador de pagina", 38f, cy / dp, 2.5f);
            // Su rotulo se lee sobre el cristal
            JuegoCristal k = m.k();
            assertTrue(AppPalette.contrast(m.abandonar.getCurrentTextColor(), JuegoCristal.sobre(k.cartaNeutra, k.fondo)) >= 4.5);
            cerrar();
            limpiar();
        }
    }
}
