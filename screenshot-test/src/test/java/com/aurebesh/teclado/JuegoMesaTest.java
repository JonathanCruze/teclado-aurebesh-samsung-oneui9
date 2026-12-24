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

    /** El tablero con el que se juegan las partidas de la prueba: el clasico, si no pide otro. */
    private int tablero = JuegoBanco.TABLERO_CLASICO;

    private void conTablero(int cual) {
        tablero = cual;
        if (cual == JuegoBanco.TABLERO_CLASICO) app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("tablero").commit();
        else app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", cual).commit();
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        conTablero(tablero);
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
        conTablero(JuegoBanco.TABLERO_VINTAGE);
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
        lasRondasSeDicenUnaSolaVez();
    }

    @Test
    public void conElTableroVintageLasRondasTambienSeDicenUnaSolaVez() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        lasRondasSeDicenUnaSolaVez();
    }

    private void lasRondasSeDicenUnaSolaVez() {
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false, 1, 2);
        float dp = dp();
        JuegoCristal k = m.k();
        int[] ganadas = {1, 2};
        // Con el tanteo a la vista (el telefono en vertical) los paneles no llevan marcas: seria decirlo dos veces
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            assertFalse("con el tanteo a la vista, el panel " + j + " no lleva marcas de rondas", t.conRondas());
            assertEquals("pero sigue sabiendo las rondas (las dice a un lector de pantalla)", ganadas[j], t.rondas());
            for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) assertTrue("sin marcas no ocupan sitio", t.rectRonda(i).isEmpty());
            assertTrue("ni lleva la fila donde irian: la mesa ensena fuera el tanteo y la mano del oponente", t.sinFila());
            assertEquals(tablero == JuegoBanco.TABLERO_CLASICO, t.franja());
            if (t.franja()) continue;                    // una franja no lleva marcas en ningun caso: siempre va con el tanteo
            Bitmap sin = foto(t);
            t.sinFila(false);
            t.conRondas(true);
            assertTrue("y con ellas el panel se pinta distinto: ahora no estaban", distintos(sin, foto(t), new RectF(0, 0, t.getWidth(), t.getHeight())) > 200);
        }
        // Donde no hay tanteo (los paneles uno junto al otro en una pantalla pequena) la mesa las pone: grandes, y
        // rellenas las ganadas
        for (int j = 0; j < 2 && !m.deFrente(); j++) {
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
                boolean rellena = distancia(centro, k.retro != null ? k.retro.visorTinta : k.acentoTrazo) < 40;     // en el Vintage, una lampara encendida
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
                boolean relleno = distancia(centro, k.retro != null ? k.retro.visorTinta : k.acentoTrazo) < 40;
                assertEquals("jugador " + j + ", punto " + i + (i < llevan[j] ? ": relleno" : ": hueco") + " (" + Integer.toHexString(centro) + ")", i < llevan[j], relleno);
                // El hueco no es invisible: su aro se pinta
                int borde = bt.getPixel(Math.round(r.left + 1.2f * dp), Math.round(r.centerY()));
                int fuera = bt.getPixel(Math.round(r.centerX()), Math.round(Math.max(0, r.top - 3 * dp)));
                assertTrue("el aro del punto se ve", distancia(borde, fuera) > 25);
                if (i > 0) {
                    // Se rellenan desde fuera hacia el centro: el primero del jugador es el de mas a la izquierda; el del oponente, el de mas a la derecha
                    RectF anterior = m.tanteo.rectPunto(j, i - 1);
                    if (j == H) assertTrue(r.left >= anterior.right + 3 * dp);
                    else assertTrue(r.right <= anterior.left - 3 * dp);
                }
            }
        }
        assertTrue("los puntos del jugador, a la izquierda del centro; los del oponente, a la derecha",
                m.tanteo.rectPunto(H, JuegoTanteo.PUNTOS - 1).right < m.tanteo.getWidth() / 2f && m.tanteo.rectPunto(EL, JuegoTanteo.PUNTOS - 1).left > m.tanteo.getWidth() / 2f);
        assertEquals("todos en una fila", m.tanteo.rectPunto(H, 0).centerY(), m.tanteo.rectPunto(EL, 0).centerY(), 0.5f);
        // Los nombres, escritos en Aurebesh y fuera de la fila: el del oponente encima de sus puntos (del lado de su
        // panel, que esta arriba) y el del jugador debajo de los suyos
        assertEquals(app.getString(R.string.juego_tu), m.tanteo.nombre(H));
        assertEquals(JuegoRival.nombre(app), m.tanteo.nombre(EL));
        assertTrue(m.tanteo.escalonado());
        RectF nh = m.tanteo.rectNombre(H), ne = m.tanteo.rectNombre(EL);
        RectF ph0 = m.tanteo.rectPunto(H, 0), phN = m.tanteo.rectPunto(H, JuegoTanteo.PUNTOS - 1);
        RectF pe0 = m.tanteo.rectPunto(EL, 0), peN = m.tanteo.rectPunto(EL, JuegoTanteo.PUNTOS - 1);
        assertTrue("el nombre del oponente, encima de sus puntos", ne.bottom <= pe0.top - 2 * dp && ne.top >= -0.5f);
        assertEquals("y centrado con ellos", (pe0.centerX() + peN.centerX()) / 2f, ne.centerX(), 1f);
        assertTrue("el del jugador, debajo de los suyos", nh.top >= ph0.bottom + 2 * dp && nh.bottom <= m.tanteo.getHeight() + 0.5f);
        assertEquals("y centrado con ellos", (ph0.centerX() + phN.centerX()) / 2f, nh.centerX(), 1f);
        assertTrue("los dos caben en la vista", ne.left >= 0 && ne.right <= m.tanteo.getWidth() && nh.left >= 0 && nh.right <= m.tanteo.getWidth());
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
        assertTrue(m.panel[H].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_delante_tu)));
        assertFalse("al jugador se le habla de tu", m.panel[H].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_delante)));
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
            assertTrue("en su cabecera, a la derecha del contador y debajo del nombre", m.panel[H].rectInfo().contains(pastilla) && pastilla.left >= m.panel[H].rectContador().right
                    && pastilla.top >= m.panel[H].rectNombre().bottom);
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
        // El telefono en vertical y dos pantallas donde el panel sale estrecho: un telefono pequeno (paneles juntos) y uno pequeno apaisado
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w320dp-h568dp-port-xhdpi", "w640dp-h360dp-land-xhdpi"};
        StringBuilder informe = new StringBuilder();
        for (String pantalla : pantallas) for (String[] e : esperado) {
            limpiar();
            RuntimeEnvironment.setQualifiers(e[0] + "-" + pantalla);
            JuegoMesa m = mesa(Themes.DEFAULT.id);
            float dp = dp();
            boolean holgado = pantalla.startsWith("w411dp");
            for (int j = 0; j < 2; j++) {
                if (j == EL) m.terminar.performClick();  // el turno pasa al oponente
                JuegoTablero t = m.panel[j];
                String caso = e[0] + " " + pantalla + (j == H ? ", turno del jugador" : ", turno del oponente");
                assertEquals(caso, e[1 + j], t.turno());
                assertTrue(caso + ": el anillo del panel lo marca siempre", t.activo() && !m.panel[1 - j].activo());
                RectF info = t.rectInfo(), nombre = t.rectNombre(), senal = t.rectTurno();
                // Donde hay sitio, la senal escrita cabe en su panel (la dice la pastilla de estado); en un panel estrecho puede faltar (queda el anillo)
                if (holgado) assertNotNull(caso + ": cabe en su panel", senal);
                if (senal != null) {
                    assertTrue(caso + ": la senal, dentro de su mitad", senal.left >= info.left - 0.5f && senal.right <= info.right + 0.5f);
                    assertFalse(caso + ": y no pisa el nombre", RectF.intersects(senal, nombre));
                }
                // El nombre va en Aurebesh: no se recorta ni lleva puntos suspensivos. Si no cabe a su tamano encoge
                // entero; en un panel estrecho se queda pequeno (unos 6 dp de letra), pero no desaparece
                float letra = nombre.height() / 1.24f / dp;
                assertTrue(caso + ": el nombre sale entero dentro de su mitad", nombre.width() > 0 && nombre.left >= info.left - 0.5f && nombre.right <= info.right + 0.5f);
                assertTrue(caso + ": letra del nombre de " + letra + " dp", letra >= (holgado ? 11f : 5.5f));
                informe.append(String.format(Locale.ROOT, "MEDIDA nombre %-48s letra %.1f dp, senal %s%n", caso, letra, senal != null ? "si" : "no"));
            }
        }
        System.out.print(informe);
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
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        // Al rival le quedan dos cartas de mano (gasto la primera y la tercera)
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false, 0, 0);
        float dp = dp();
        JuegoCristal k = m.k();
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
        JuegoLado lado = m.manoRival;
        assertEquals(View.VISIBLE, lado.getVisibility());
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
            // El rombo del centro (el laton de este tablero) solo lo llevan las que quedan
            boolean dorso = distancia(b.getPixel(Math.round(r.centerX()), Math.round(r.centerY())), k.retro.rombo) < 40;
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
            if (distancia(dentro.getPixel(Math.round(r.centerX()), Math.round(r.centerY())), k.retro.rombo) < 40) quedan++;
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
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        sinFranjasVacias("411 x 914");
    }

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h960dp-420dpi")
    public void en411x960NoQuedanFranjasVaciasGrandes() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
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

    /** El turno del jugador con el oponente plantado, el turno del oponente y el cartel de fin de partida. */
    private static final int TURNO_JUGADOR = 0, TURNO_OPONENTE = 1, CARTEL = 2;

    @Test
    public void enCualquierPantallaTodoCabeSinDesplazarYNadaSePisa() {
        todoCabeYNadaSePisa();
    }

    @Test
    public void conElTableroVintageTambienTodoCabeYNadaSePisa() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        todoCabeYNadaSePisa();
    }

    private void todoCabeYNadaSePisa() {
        // Telefonos en vertical; la tapa de un plegable de concha, entera y con el alto que dejan las barras; pantallas
        // casi cuadradas; una tableta; apaisados; y el plegable grande desplegado en sus dos posturas (la natural,
        // mas alta que ancha, entera y con el alto que dejan las barras)
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w384dp-h800dp-port-420dpi", "w360dp-h740dp-port-420dpi", "w360dp-h640dp-port-xhdpi",
                "w320dp-h568dp-port-xhdpi", "w360dp-h400dp-port-420dpi", "w360dp-h375dp-port-420dpi", "w360dp-h340dp-port-420dpi", "w480dp-h480dp-port-420dpi", "w600dp-h600dp-port-xhdpi", "w600dp-h960dp-port-xhdpi",
                "w914dp-h411dp-land-420dpi", "w740dp-h360dp-land-420dpi", "w640dp-h360dp-land-xhdpi", "w832dp-h750dp-land-420dpi", "w750dp-h832dp-port-420dpi", "w750dp-h770dp-port-420dpi",
                "w1280dp-h800dp-land-xhdpi"};
        String[] idiomas = {"es-rMX", "en-rUS", "de-rDE"};
        StringBuilder informe = new StringBuilder();
        List<String> tapados = new ArrayList<>();
        int casos = 0;
        for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) for (String idioma : idiomas) for (int estado = TURNO_JUGADOR; estado <= CARTEL; estado++) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m;
            if (estado == TURNO_OPONENTE) {
                // Le toca al oponente, que lleva una carta; el jugador, tres
                m = estado(Themes.NOCHE.id, EL, "3,2,4", "10", false, 1, 2);
                assertTrue(m.partida().turno() == EL && !m.partida().esperaHumano());
            } else {
                // El rival plantado con 19 y el jugador con cinco cartas y el turno: marcas, pastillas y rejilla a medio llenar
                m = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
                if (estado == CARTEL) {
                    m.plantar.performClick();            // 12 contra 19: pierde la ronda y, con ella, la partida
                    JuegoVistaArnes.disponer(abierta.get());
                    assertTrue(m.partida().terminada() && m.cartelVisible());
                }
            }
            String caso = idioma + " " + pantalla + " letra " + letra + (estado == TURNO_JUGADOR ? ", turno del jugador" : estado == TURNO_OPONENTE ? ", turno del oponente" : ", cartel de fin de partida");
            float dp = dp();
            casos++;
            List<View> zonas = new ArrayList<>(java.util.Arrays.asList((View) m.barra, m.panel[EL], m.panel[H]));
            if (estado != CARTEL) {
                zonas.add(m.plantar);
                zonas.add(m.terminar);
                for (JuegoCartaView c : m.cartas) zonas.add(c);
            }
            // Con el tablero clasico llevan siempre las franjas un telefono en vertical con los paneles uno encima del otro
            // y toda pantalla de 600 dp o mas por los dos lados; con el vintage, nunca
            boolean grande = m.getWidth() >= Math.round(600 * dp) && m.getHeight() >= Math.round(600 * dp);
            assertEquals(caso + ": franjas", tablero == JuegoBanco.TABLERO_CLASICO && (grande || !m.pareados()), m.deFrente());
            if (m.deFrente()) {
                zonas.add(m.manoRival);
                for (JuegoAcceso a : m.acceso) if (a.getVisibility() == View.VISIBLE) {
                    zonas.add(a);
                    assertTrue(caso + ": accesos de 48 dp", a.getWidth() >= Math.round(48 * dp) && a.getHeight() >= Math.round(48 * dp));
                }
            }
            boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE;
            if (conTanteo && m.tanteo.getTop() >= m.barra.getBottom()) zonas.add(m.tanteo);
            for (int i = 0; i < zonas.size(); i++) {
                View v = zonas.get(i);
                assertTrue(caso + ": " + v.getClass().getSimpleName() + " dentro de la pantalla", v.getLeft() >= 0 && v.getTop() >= 0 && v.getRight() <= m.getWidth() && v.getBottom() <= m.getHeight());
                assertTrue(caso + ": " + v.getClass().getSimpleName() + " con tamano", v.getWidth() > 0 && v.getHeight() > 0);
                assertEquals(caso + ": " + v.getClass().getSimpleName() + " a la vista", View.VISIBLE, v.getVisibility());
                for (int j = i + 1; j < zonas.size(); j++) assertFalse(caso + ": " + v.getClass().getSimpleName() + " " + i + " pisa a " + zonas.get(j).getClass().getSimpleName() + " " + j, pisan(v, zonas.get(j)));
            }
            if (conTanteo && m.tanteo.getTop() < m.barra.getBottom()) {
                // El tanteo en la barra: dentro de ella y con sus dos nombres legibles (si no, no se pone)
                assertTrue(caso + ": el tanteo de la barra, dentro de ella", m.tanteo.getLeft() >= 0 && m.tanteo.getRight() <= m.getWidth() && m.tanteo.getBottom() <= m.barra.getBottom());
                float nh = m.tanteo.rectNombre(H).height(), ne = m.tanteo.rectNombre(EL).height();
                assertTrue(caso + ": los nombres del tanteo de la barra se leen: " + nh / dp + " y " + ne / dp + " dp", Math.min(nh, ne) >= JuegoTanteo.NOMBRE_MIN * Math.max(nh, ne) - 0.5f && Math.min(nh, ne) >= 8 * dp);
            }
            assertEquals(caso + ": los dos paneles, iguales", m.panel[EL].getWidth(), m.panel[H].getWidth());
            assertEquals(m.panel[EL].getHeight(), m.panel[H].getHeight());
            if (m.pareados()) assertTrue(caso + ": uno junto al otro, el jugador a la izquierda y el oponente a la derecha", m.panel[H].getRight() <= m.panel[EL].getLeft());
            else assertTrue(caso + ": el rival arriba y el jugador abajo", m.panel[EL].getBottom() <= m.panel[H].getTop());
            // La tapa con menos alto del que tiene entera: la rejilla encoge mas (23 a 25 dp); se mide y se pide que no baje de ahi
            boolean tapaBaja = pantalla.startsWith("w360dp-h375dp") || pantalla.startsWith("w360dp-h340dp");
            for (int j = 0; j < 2; j++) {
                JuegoTablero t = m.panel[j];
                RectF info = t.rectInfo(), contador = t.rectContador();
                assertTrue(caso + ": huecos de la rejilla legibles: " + t.rectHueco(0).width() / dp + " dp", t.rectHueco(0).width() >= (tapaBaja ? 22 : 26) * dp && t.rectHueco(0).height() >= t.rectHueco(0).width());
                assertTrue(caso + ": la rejilla, dentro del panel", t.rectHueco(0).left >= 0 && t.rectHueco(0).top >= 0 && t.rectHueco(t.huecos() - 1).right <= t.getWidth() + 0.5f && t.rectHueco(t.huecos() - 1).bottom <= t.getHeight());
                assertTrue(caso + ": el contador, dentro de su mitad y de buen tamano (" + contador.height() / dp + " dp)", contador.left >= info.left - 0.5f && contador.right <= info.right + 0.5f
                        && contador.top >= info.top - 0.5f && contador.bottom <= info.bottom + 0.5f && contador.height() >= 20 * dp);
                for (int i = 0; i < t.huecos(); i++) assertFalse(caso + ": el contador no pisa la rejilla", RectF.intersects(contador, t.rectHueco(i)));
                RectF nombre = t.rectNombre();
                assertFalse(caso + ": el contador no pisa el nombre", RectF.intersects(contador, nombre));
                assertTrue(caso + ": el nombre, entero dentro de su mitad", nombre.width() > 0 && nombre.left >= info.left - 0.5f && nombre.right <= info.right + 0.5f);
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
                // La marca escrita: el oponente plantado; con el cartel, ademas, «Gana» y la del jugador
                RectF marca = t.rectMarca();
                if (estado == TURNO_OPONENTE || (estado == TURNO_JUGADOR && j == H)) assertNull(caso + ": sin marca escrita", marca);
                else assertNotNull(caso + ": plantado o ganador llevan su marca escrita", marca);
                if (marca != null) {
                    assertTrue(caso + ": la marca, dentro de su mitad", marca.left >= info.left - 0.5f && marca.right <= info.right + 0.5f && marca.top >= info.top - 0.5f && marca.bottom <= info.bottom + 0.5f);
                    assertFalse(caso + ": la marca no pisa el contador", RectF.intersects(marca, contador));
                    assertFalse(caso + ": ni el nombre", RectF.intersects(marca, nombre));
                }
                if (t.rectDorso(0) != null) for (int i = 0; i < 4; i++) {
                    assertEquals(caso + ": la mano boca abajo solo la ensena el panel del oponente", EL, j);
                    assertFalse(caso + ": la mano boca abajo no pisa el contador", RectF.intersects(t.rectDorso(i), contador));
                    if (marca != null) assertFalse(caso + ": ni la marca", RectF.intersects(t.rectDorso(i), marca));
                    if (t.conRondas()) assertFalse(caso + ": ni las marcas de rondas", RectF.intersects(t.rectDorso(i), t.rectRonda(2)));
                }
                // La senal de turno: solo en el panel de quien lo tiene (y solo si cabe: si no, queda el anillo)
                boolean suTurno = estado != CARTEL && j == (estado == TURNO_JUGADOR ? H : EL);
                assertEquals(caso + ": el anillo del turno", suTurno, t.activo());
                if (!suTurno) assertNull(caso + ": sin el turno no hay senal", t.rectTurno());
                if (t.rectTurno() != null) {
                    assertFalse(caso + ": la senal de turno no pisa el contador", RectF.intersects(t.rectTurno(), contador));
                    assertFalse(caso + ": ni el nombre", RectF.intersects(t.rectTurno(), nombre));
                    assertTrue(caso + ": y cabe en su mitad", t.rectTurno().right <= info.right + 0.5f);
                }
            }
            if (estado == CARTEL) {
                // El cartel: dentro de la pantalla, sin tapar el contador de ningun panel, con sus textos enteros y su boton de 48 dp
                assertTrue(caso + ": el cartel, dentro de la pantalla y bajo la barra", m.cartel.getLeft() >= 0 && m.cartel.getRight() <= m.getWidth() && m.cartel.getTop() >= m.barra.getBottom()
                        && m.cartel.getBottom() <= m.getHeight());
                for (int j = 0; j < 2; j++) {
                    Rect contador = JuegoMedidasArnes.enPantalla(m.panel[j], m.panel[j].rectContador());
                    // Con la letra del sistema a su tamano el cartel deja a la vista los dos contadores. Con la letra
                    // grande crece y en las pantallas mas bajas llega a taparlos (el resultado y los totales van escritos en el): se mide
                    boolean tapa = Rect.intersects(JuegoMedidasArnes.enPantalla(m.cartel), contador);
                    if (tapa) tapados.add(caso + ", panel " + j);
                    if ((letra == 1f || m.deFrente()) && !tapaBaja) assertFalse(caso + ": el cartel no tapa el contador del panel " + j, tapa);
                }
                for (android.widget.TextView texto : new android.widget.TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos, m.cartelBoton}) {
                    assertEquals(caso + ": «" + texto.getText() + "» a la vista", View.VISIBLE, texto.getVisibility());
                    assertTrue(caso + ": «" + texto.getText() + "» con texto", texto.getText().length() > 0 && texto.getLayout() != null);
                    for (int l = 0; l < texto.getLayout().getLineCount(); l++) assertEquals(caso + ": «" + texto.getText() + "» sin puntos suspensivos", 0, texto.getLayout().getEllipsisCount(l));
                    assertTrue(caso + ": «" + texto.getText() + "» cabe a lo alto", texto.getLayout().getHeight() <= texto.getHeight() - texto.getCompoundPaddingTop() - texto.getCompoundPaddingBottom() + 1);
                }
                assertTrue(caso + ": el boton del cartel, de 48 dp o mas", m.cartelBoton.getHeight() >= Math.round(48 * dp));
                // Las rondas de los dos, siempre a la vista: en el tanteo, en las paginas del libro (que el cartel no tapa) o escritas en el
                assertEquals(caso + ": con las rondas escritas solo donde no se ven", conTanteo || m.libro() ? View.GONE : View.VISIBLE, m.cartelRondas.getVisibility());
                if (m.libro()) for (JuegoTablero t : m.panel) for (int i = 0; i < 3; i++) {
                    assertFalse(caso + ": el cartel no tapa las rondas de la pagina", Rect.intersects(JuegoMedidasArnes.enPantalla(m.cartel), JuegoMedidasArnes.enPantalla(t, t.rectRonda(i))));
                }
                continue;
            }
            for (JuegoCartaView c : m.cartas) assertTrue(caso + ": cartas de mano tocables de 48 dp", c.getWidth() >= Math.round(48 * dp) && c.getHeight() >= Math.round(48 * dp) - 1);
            assertTrue(caso + ": botones de 48 dp o mas", m.terminar.getHeight() >= Math.round(48 * dp) && m.plantar.getHeight() >= Math.round(48 * dp));
            assertTrue(caso + ": «Terminar turno» nunca es el pequeno", m.terminar.getWidth() >= m.plantar.getWidth());
            for (android.widget.Button boton : new android.widget.Button[]{m.terminar, m.plantar}) {
                assertEquals(caso + ": rotulos en una linea", 1, boton.getLayout().getLineCount());
                assertEquals(caso + ": y enteros", 0, boton.getLayout().getEllipsisCount(0));
                assertTrue(caso + ": «" + boton.getText() + "» cabe en su boton", boton.getLayout().getLineWidth(0) <= boton.getWidth() - boton.getTotalPaddingLeft() - boton.getTotalPaddingRight() + 0.5f);
            }
            assertTrue(caso + ": «Abandonar», entero", m.abandonar.getLayout().getLineCount() == 1 && m.abandonar.getLayout().getEllipsisCount(0) == 0
                    && m.abandonar.getLayout().getLineWidth(0) <= m.abandonar.getWidth() - m.abandonar.getTotalPaddingLeft() - m.abandonar.getTotalPaddingRight() + 0.5f);
            if (estado == TURNO_JUGADOR && idioma.startsWith("es")) {
                informe.append(String.format(Locale.ROOT, "MEDIDA pantalla %-34s %s rejilla %.0f dp, contador %.0f dp, mano %.0f dp, terminar %.0f x %.0f dp, tanteo %s%n", pantalla + " letra " + letra,
                        m.lateral() ? "apaisada  " : m.pareados() ? "juntos    " : m.deFrente() ? "de frente " : "vertical  ", m.panel[H].rectHueco(0).width() / dp, m.panel[H].rectContador().height() / dp,
                        m.cartas[0].rectCarta().width() / dp, m.terminar.getWidth() / dp, m.terminar.getHeight() / dp, conTanteo ? "si" : "no"));
            }
        }
        System.out.print(informe);
        System.out.println("MEDIDA pantallas: " + casos + " casos (" + pantallas.length + " pantallas, 2 tamanos de letra, 3 idiomas y 3 estados)");
        System.out.println("MEDIDA cartel que tapa un contador (" + tapados.size() + "):\n  " + String.join("\n  ", tapados));
        assertEquals(pantallas.length * 2 * 3 * 3, casos);
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-xhdpi")
    public void enUnTelefonoPequenoTodoEncogeConProporcion() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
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
            // El centro de la pastilla, que va algo mas abajo que el centro de su vista (ABANDONAR_BAJA_DP)
            float cy = (ab.getTop() + ab.getBottom()) / 2f + JuegoMesa.ABANDONAR_BAJA_DP * dp;
            assertTrue("la pastilla es fina: " + JuegoUi.PASTILLA_DP + " dp de alto", JuegoUi.PASTILLA_DP <= 30 && JuegoUi.PASTILLA_DP >= 26);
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
    // ================================================================== el plegable desplegado, mas alto que ancho

    /**
     * Un plegable grande desplegado tal como se sujeta mide unos 750 x 832 dp (750 x 770 sin las barras del sistema):
     * ancho de sobra, pero algo mas alto que ancho. Con los paneles apilados las cartas de la rejilla salen mas
     * pequenas que en un telefono; la mesa los pone juntos, que es como salen grandes.
     */
    @Test
    public void enElPlegableDesplegadoMasAltoQueAnchoLosPanelesVanJuntosConLasCartasGrandes() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        limpiar();
        RuntimeEnvironment.setQualifiers("es-rMX-w411dp-h914dp-port-420dpi");
        JuegoMesa telefono = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
        float enTelefono = telefono.panel[H].rectHueco(0).width() / dp();
        assertFalse("el telefono, como siempre: apilados", telefono.pareados());
        for (String pantalla : new String[]{"w750dp-h832dp-port-420dpi", "w750dp-h770dp-port-420dpi"}) {
            limpiar();
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
            float dp = dp();
            assertTrue(pantalla + ": los paneles, uno junto al otro; la mano y los botones, debajo", m.pareados() && !m.lateral());
            assertTrue(pantalla + ": el jugador a la izquierda y el oponente a la derecha", m.panel[H].getRight() <= m.panel[EL].getLeft());
            float rejilla = m.panel[H].rectHueco(0).width() / dp, mano = m.cartas[0].rectCarta().width() / dp;
            assertTrue(pantalla + ": cartas de la rejilla de " + rejilla + " dp: no mas pequenas que en el telefono (" + enTelefono + " dp)", rejilla >= enTelefono && rejilla >= 95);
            assertTrue(pantalla + ": cartas de mano de " + mano + " dp", mano >= 100);
            assertTrue(pantalla + ": los paneles usan el ancho", m.panel[H].getWidth() + m.panel[EL].getWidth() >= 0.9f * m.getWidth());
            assertTrue(pantalla + ": la mano y los botones, bajo los paneles y dentro de la pantalla", m.cartas[0].getTop() >= m.panel[H].getBottom() - JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx
                    && m.cartas[0].getBottom() <= m.getHeight() && m.plantar.getBottom() <= m.getHeight());
            // Las rondas, una sola vez: en la cabecera de cada pagina, junto a un nombre legible
            assertEquals(pantalla + ": sin tanteo en la barra", View.INVISIBLE, m.tanteo.getVisibility());
            assertTrue(m.panel[H].conRondas() && m.panel[EL].conRondas());
            assertTrue(pantalla + ": con el nombre del oponente legible: " + m.panel[EL].rectNombre().height() / dp + " dp", m.panel[EL].rectNombre().height() >= 11 * dp);
            for (int i = 0; i < 3; i++) assertTrue(pantalla + ": puntos de ronda grandes", m.panel[EL].rectRonda(i).width() >= 14 * dp && m.panel[H].rectRonda(i).width() >= 14 * dp);
            System.out.println("MEDIDA plegable " + pantalla + ": juntos, rejilla " + f(rejilla) + " dp (telefono " + f(enTelefono) + "), mano " + f(mano) + " dp, panel " + f(m.panel[H].getWidth() / dp) + " x " + f(m.panel[H].getHeight() / dp) + " dp");
        }
        // Girado (mas ancho que alto) ya iban juntos, y siguen
        limpiar();
        RuntimeEnvironment.setQualifiers("es-rMX-w832dp-h750dp-land-420dpi");
        assertTrue(estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2).pareados());
        // Una tableta en vertical tiene alto para dos paneles grandes uno encima del otro: siguen apilados, que aprovechan mejor el alto
        for (String pantalla : new String[]{"w600dp-h960dp-port-xhdpi", "w800dp-h1280dp-port-xhdpi"}) {
            limpiar();
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = estado(Themes.NOCHE.id, H, "3,2,4,1,2", "10,9", true, 1, 2);
            assertFalse(pantalla + ": apilados", m.pareados() || m.lateral());
            assertTrue(pantalla + ": con cartas de rejilla grandes: " + m.panel[H].rectHueco(0).width() / dp() + " dp", m.panel[H].rectHueco(0).width() >= 58 * dp());     // (el marco del Vintage se queda con 1 dp y medio)
            assertTrue(pantalla + ": y el tanteo entre los paneles", m.panel[EL].getBottom() <= m.tanteo.getTop() && m.tanteo.getBottom() <= m.panel[H].getTop());
        }
    }

    // ================================================================== la hoja de signo y el tanteo de la barra, con poco ancho

    @Test
    public void laHojaDeSignoDiceSiempreElTotalEnQueDejaCadaOpcion() {
        String[] idiomas = {"es-rMX", "en-rUS", "de-rDE"};
        // Apaisados pequenos (alli la hoja es una columna estrecha), el apaisado del telefono, el vertical y uno estrecho
        String[] pantallas = {"w640dp-h360dp-land-xhdpi", "w740dp-h360dp-land-420dpi", "w568dp-h320dp-land-xhdpi", "w914dp-h411dp-land-420dpi", "w411dp-h914dp-port-420dpi", "w320dp-h568dp-port-xhdpi",
                "w360dp-h400dp-port-420dpi"};
        int encogidos = 0;
        for (String pantalla : pantallas) for (String idioma : idiomas) for (float letra : new float[]{1f, 1.3f}) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = estado(Themes.NOCHE.id, H, "9,3", "9", false, 0, 0);   // 12: la doble de 4 deja en 16 o en 8
            String caso = idioma + " " + pantalla + " letra " + letra;
            m.cartas[2].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(caso, m.eligiendoSigno());
            android.util.DisplayMetrics dm = abierta.get().getResources().getDisplayMetrics();
            android.widget.TextView[] textos = {m.signoMasTexto, m.signoMenosTexto};
            int[] total = {16, 8};
            for (int i = 0; i < 2; i++) {
                android.widget.TextView t = textos[i];
                String dice = abierta.get().getString(R.string.juego_signo_queda, total[i]);
                assertEquals(caso, dice, t.getText().toString());
                assertTrue(caso + ": lleva el total", dice.contains(String.valueOf(total[i])));
                android.text.Layout l = t.getLayout();
                String primera = l.getText().subSequence(l.getLineStart(0), l.getLineVisibleEnd(0)).toString();
                assertEquals(caso + ": «" + dice + "» se ve entero en su linea (se ve «" + primera + "»)", dice, primera);
                assertEquals(caso + ": sin puntos suspensivos", 0, l.getEllipsisCount(0));
                assertTrue(caso + ": y cabe a lo ancho", l.getLineWidth(0) <= t.getWidth() - t.getTotalPaddingLeft() - t.getTotalPaddingRight() + 0.5f);
                // A su tamano (14 sp) salvo donde no cabe; y encogida, nunca por debajo de 10 dp
                float normal = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14f, dm);
                assertTrue(caso + ": con letra legible: " + t.getTextSize() / dm.density + " dp", t.getTextSize() >= Math.min(normal, 10 * dm.density) - 0.5f && t.getTextSize() <= normal + 0.01f);
                assertEquals(caso + ": las dos opciones, con la misma letra", m.signoMasTexto.getTextSize(), m.signoMenosTexto.getTextSize(), 0f);
                if (t.getTextSize() < normal - 0.25f) encogidos++;
                else assertEquals(caso + ": donde cabe, a su tamano de siempre", normal, t.getTextSize(), 0.01f);
            }
            assertTrue(caso + ": la hoja, dentro de la pantalla", m.signo.getTop() >= 0 && m.signo.getBottom() <= m.getHeight() && m.signo.getLeft() >= 0 && m.signo.getRight() <= m.getWidth());
            assertTrue(caso + ": las dos opciones, de 48 dp", m.signoMas.getHeight() >= Math.round(48 * dm.density) && m.signoMenos.getHeight() >= Math.round(48 * dm.density));
        }
        System.out.println("MEDIDA hoja de signo: " + encogidos + " textos encogidos para caber en su linea");
        assertTrue("la prueba prueba algo: en algun caso el texto no cabia a su tamano y ha encogido, y en casi todos no hace falta (" + encogidos + ")", encogidos > 0 && encogidos <= 12);
    }

    @Test
    public void elTanteoSoloVaALaBarraSiSusNombresSeLeen() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        String[] idiomas = {"es-rMX", "en-rUS", "de-rDE"};
        String[] pantallas = {"w640dp-h360dp-land-xhdpi", "w740dp-h360dp-land-420dpi", "w914dp-h411dp-land-420dpi", "w832dp-h750dp-land-420dpi", "w750dp-h832dp-port-420dpi", "w700dp-h800dp-port-420dpi"};
        int enLaBarra = 0, sinEl = 0;
        for (String pantalla : pantallas) for (String idioma : idiomas) for (float letra : new float[]{1f, 1.3f}) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false, 1, 2);
            String caso = idioma + " " + pantalla + " letra " + letra;
            float dp = dp();
            assertTrue(caso + ": paneles juntos", m.pareados());
            if (m.tanteo.getVisibility() == View.VISIBLE) {
                enLaBarra++;
                assertTrue(caso + ": en la barra, sin salirse", m.tanteo.getBottom() <= m.barra.getBottom() && m.tanteo.getLeft() >= 0 && m.tanteo.getRight() <= m.abandonar.getLeft() + m.barra.getLeft());
                float nh = m.tanteo.rectNombre(H).height(), ne = m.tanteo.rectNombre(EL).height();
                // Ningun nombre encoge a menos de cuatro quintos: los dos se leen (antes el del oponente bajaba a 4 dp, y a 1,5 con la letra grande)
                assertTrue(caso + ": nombres del tanteo de " + nh / dp + " y " + ne / dp + " dp", Math.min(nh, ne) >= JuegoTanteo.NOMBRE_MIN * Math.max(nh, ne) - 0.5f && Math.min(nh, ne) >= 8 * dp);
                assertFalse(caso + ": con el tanteo, los paneles no repiten las rondas", m.panel[H].conRondas() || m.panel[EL].conRondas());
            } else {
                sinEl++;
                // Sin sitio para el tanteo, las rondas las dicen las marcas de cada panel
                assertTrue(caso + ": sin tanteo, cada panel lleva sus marcas de rondas", m.panel[H].conRondas() && m.panel[EL].conRondas());
                for (int i = 0; i < 3; i++) assertTrue(caso + ": marca de ronda a la vista", m.panel[H].rectRonda(i).width() >= 10 * dp && m.panel[EL].rectRonda(i).width() >= 10 * dp);
                assertEquals(1, m.panel[H].rondas());
                assertEquals(2, m.panel[EL].rondas());
            }
            // Lo que pedia el apaisado pequeno en espanol: alli el nombre largo no cabe ni encogido un quinto
            if (pantalla.startsWith("w640dp") && idioma.startsWith("es")) assertEquals(caso + ": no hay sitio para el tanteo", View.INVISIBLE, m.tanteo.getVisibility());
            // En una pantalla grande (el libro) el tanteo no va en la barra: cada pagina lleva las rondas junto al nombre de su jugador
            if (m.libro()) {
                assertEquals(caso + ": en el libro, las rondas en cada pagina", View.INVISIBLE, m.tanteo.getVisibility());
                for (JuegoTablero t : m.panel) {
                    RectF nombre = t.rectNombre();
                    assertTrue(caso + ": con el nombre legible: " + nombre.height() / dp + " dp", nombre.height() >= 11 * dp);
                    for (int i = 0; i < 3; i++) assertTrue(caso + ": punto de ronda de 14 dp, en la linea del nombre", t.rectRonda(i).width() >= 14 * dp && t.rectRonda(i).left >= nombre.right && Math.abs(t.rectRonda(i).centerY() - nombre.centerY()) < 1);
                }
            }
            assertEquals(caso + ": el libro, solo en las pantallas grandes con alto", !pantalla.contains("-h360dp") && !pantalla.contains("-h411dp"), m.libro());
            if (pantalla.startsWith("w914dp")) assertEquals(caso + ": aqui cabe de sobra", View.VISIBLE, m.tanteo.getVisibility());
        }
        System.out.println("MEDIDA tanteo en la barra: " + enLaBarra + " casos con tanteo y " + sinEl + " sin el (con las marcas de cada panel)");
        assertTrue(enLaBarra > 0 && sinEl > 0);
    }

    // ================================================================== lo que oye quien usa un lector de pantalla

    @Test
    public void lasFrasesDeLosPanelesHablanBienEnLosTresIdiomas() {
        // idioma; «vas por delante»; «va por delante»; «ganaste la ronda»; «gano la ronda»
        String[][] frases = {
                {"es-rMX", "Vas por delante en la ronda.", "Va por delante en la ronda.", "Ganaste la ronda.", "Ganó la ronda."},
                {"en-rUS", "You are ahead in this round.", "Ahead in this round.", "You won the round.", "Won the round."},
                {"de-rDE", "Du liegst in dieser Runde vorn.", "Liegt in dieser Runde vorn.", "Du hast die Runde gewonnen.", "Hat die Runde gewonnen."}};
        for (String[] e : frases) {
            limpiar();
            RuntimeEnvironment.setQualifiers(e[0] + "-w411dp-h914dp-port-420dpi");
            // El jugador por delante, con UNA carta en la mesa; el oponente aun no tiene ninguna
            JuegoMesa m = estado(Themes.NOCHE.id, H, "8", "", false, 0, 0);
            android.content.Context c = abierta.get();
            assertEquals(e[1], c.getString(R.string.juego_a11y_delante_tu));
            assertEquals(e[2], c.getString(R.string.juego_a11y_delante));
            assertEquals(e[3], c.getString(R.string.juego_a11y_ganaste));
            assertEquals(e[4], c.getString(R.string.juego_a11y_gano));
            String mio = m.panel[H].getContentDescription().toString(), suyo = m.panel[EL].getContentDescription().toString();
            assertTrue(e[0] + ": al jugador se le habla de tu: " + mio, mio.contains(e[1]) && mio.endsWith(c.getString(R.string.juego_turno_tu) + ".") && !mio.contains(e[2]));
            assertFalse(e[0] + ": " + suyo, suyo.contains(e[1]) || suyo.contains(e[2]));
            // Los numeros concuerdan con lo que cuentan: nada de «1 cartas»
            for (String dicho : new String[]{mio, suyo}) {
                assertFalse(e[0] + ": numero y nombre no concuerdan: " + dicho, dicho.matches(".*\\b1 (cartas|cards|Karten|Handkarten|rondas|rounds|Runden)\\b.*"));
            }
            assertTrue(e[0] + ": dice cuantas cartas hay en la mesa: " + mio, mio.contains(c.getString(R.string.juego_a11y_zona, c.getString(R.string.juego_tu), 8, 1, 0)));

            // El oponente por delante (plantado con 17 contra 8): de el se habla en tercera persona
            m = estado(Themes.NOCHE.id, H, "8", "9,8", true, 0, 0);
            mio = m.panel[H].getContentDescription().toString();
            suyo = m.panel[EL].getContentDescription().toString();
            assertTrue(e[0] + ": " + suyo, suyo.contains(e[2]) && !suyo.contains(e[1]));
            assertFalse(e[0] + ": " + mio, mio.contains(e[1]) || mio.contains(e[2]));

            // Acabada la ronda ya no «va por delante»: la gano. Aqui el jugador se planta con 8 y la pierde
            m.plantar.performClick();
            assertTrue(m.cartelVisible() && m.partida().ganadorRonda() == EL);
            mio = m.panel[H].getContentDescription().toString();
            suyo = m.panel[EL].getContentDescription().toString();
            assertTrue(e[0] + ": " + suyo, suyo.contains(e[4]) && !suyo.contains(e[2]));
            assertFalse(e[0] + ": " + mio, mio.contains(e[1]) || mio.contains(e[3]));
            // ... y aqui la gana: se planta con 19 contra 17
            m = estado(Themes.NOCHE.id, H, "10,9", "9,8", true, 0, 0);
            m.plantar.performClick();
            assertTrue(m.cartelVisible() && m.partida().ganadorRonda() == H);
            mio = m.panel[H].getContentDescription().toString();
            suyo = m.panel[EL].getContentDescription().toString();
            assertTrue(e[0] + ": " + mio, mio.contains(e[3]) && !mio.contains(e[1]) && !mio.contains(e[4]));
            assertFalse(e[0] + ": " + suyo, suyo.contains(e[2]) || suyo.contains(e[4]));

            // Los anuncios de los robos: en ingles el articulo no puede ser «a» delante de un 8 o de un 11
            for (int valor = 1; valor <= 10; valor++) {
                String robas = c.getString(R.string.juego_ev_robas, valor, valor + 3), roba = c.getString(R.string.juego_ev_roba, JuegoRival.nombre(c), valor, valor + 3);
                assertTrue(e[0] + ": " + robas, robas.contains(String.valueOf(valor)) && robas.contains(String.valueOf(valor + 3)));
                assertTrue(e[0] + ": " + roba, roba.contains(String.valueOf(valor)) && roba.contains(String.valueOf(valor + 3)));
                assertFalse(e[0] + ": articulo mal puesto: " + robas + " / " + roba, (robas + " " + roba).matches(".*\\ba (8|11)\\b.*"));
            }

            // Las reglas llaman al otro jugador igual que la mesa («oponente»): no con otra palabra
            String oponente = c.getString(R.string.juego_oponente).toLowerCase(Locale.ROOT);
            int[] reglas = {R.string.juego_reglas_1, R.string.juego_reglas_2, R.string.juego_reglas_3, R.string.juego_reglas_4, R.string.juego_reglas_5, R.string.juego_reglas_6,
                    R.string.juego_reglas_7, R.string.juego_reglas_1_t, R.string.juego_reglas_2_t, R.string.juego_reglas_3_t, R.string.juego_reglas_4_t, R.string.juego_reglas_5_t,
                    R.string.juego_reglas_6_t, R.string.juego_reglas_7_t};
            for (int id : reglas) assertFalse(e[0] + ": las reglas dicen «rival» y la mesa «" + oponente + "»: " + c.getString(id), c.getString(id).toLowerCase(Locale.ROOT).contains("rival"));
            assertTrue(e[0] + ": " + c.getString(R.string.juego_reglas_1), c.getString(R.string.juego_reglas_1).toLowerCase(Locale.ROOT).contains(oponente));
            assertTrue(e[0] + ": " + c.getString(R.string.juego_reglas_3), c.getString(R.string.juego_reglas_3).toLowerCase(Locale.ROOT).contains(oponente));
            assertTrue(e[0] + ": " + c.getString(R.string.juego_reglas_7_t), c.getString(R.string.juego_reglas_7_t).toLowerCase(Locale.ROOT).contains(oponente));
        }
    }
}
