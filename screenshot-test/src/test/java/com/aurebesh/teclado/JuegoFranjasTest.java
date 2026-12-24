package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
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
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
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
 * La mesa de frente del tablero clasico en un telefono en vertical y en las pantallas grandes, medida: el oponente arriba y el jugador abajo, cada
 * uno en una franja a todo el ancho con su total y su estado, y sus cartas en una fila de seis casillas que pasa a
 * nueve con la septima carta; entre las dos, el tanteo con los accesos en las puntas; arriba, la mano del oponente boca
 * abajo; y la hoja de signo y el cartel, sin tapar ni los totales ni las cartas. Con los demas tableros y en modo zen,
 * la mesa sigue siendo la de las rejillas.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFranjasTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final String[] TELEFONOS = {"w411dp-h960dp-port-420dpi", "w411dp-h914dp-port-420dpi", "w360dp-h640dp-port-420dpi"};
    /** Las pantallas grandes: el plegable desplegado en sus dos posturas y las dos tabletas; y otras de 600 dp o mas por los dos lados (con las barras del sistema, ventanas, cuadradas). */
    private static final String[] GRANDES = {"w750dp-h832dp-port-420dpi", "w832dp-h750dp-land-420dpi", "w1280dp-h800dp-land-xhdpi", "w800dp-h1280dp-port-xhdpi"};
    private static final String[] OTRAS_GRANDES = {"w750dp-h770dp-port-420dpi", "w832dp-h690dp-land-420dpi", "w600dp-h960dp-port-xhdpi", "w600dp-h700dp-port-xhdpi", "w600dp-h600dp-port-xhdpi",
            "w880dp-h600dp-land-xhdpi", "w960dp-h640dp-land-xhdpi"};
    private static final String[] IDIOMAS = {"es-rMX", "en-rUS", "de-rDE"};

    private static String[] junto(String[]... listas) {
        List<String> out = new ArrayList<>();
        for (String[] l : listas) out.addAll(java.util.Arrays.asList(l));
        return out.toArray(new String[0]);
    }

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;
    private int tablero = JuegoBanco.TABLERO_CLASICO;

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
        ShadowChoreographer.setPaused(false);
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

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String mesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, mesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    private JuegoMesa abrir(int fase, int turno, JuegoMedidasArnes.Lado h, JuegoMedidasArnes.Lado r) {
        limpiar();
        if (tablero != JuegoBanco.TABLERO_CLASICO) {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        }
        assertNotNull("el estado preparado es una partida posible",
                JuegoMedidasArnes.estado(app, 25, fase, turno, false, 1 + h.ganadas + r.ganadas, JuegoPartida.NADIE, h, r));
        Prefs.get(app).edit().putString(Prefs.THEME, Themes.NOCHE.id).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(tablero, juego.mesa.tablero);
        return juego.mesa;
    }

    /** Le toca decidir al jugador; el oponente, que ya gasto dos cartas, lleva esas en la mesa. */
    private JuegoMesa decide(String mia, String suya, boolean plantado) {
        return abrir(JuegoPartida.FASE_DECIDIR, H, lado("p3,n2,d4,p5", "0000", mia, false, 1), lado("p2,n1,p1,p4", "1010", suya, plantado, 1));
    }

    private float dp() { return abierta.get().getResources().getDisplayMetrics().density; }

    private int sombra() { return JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx; }

    private static Rect en(JuegoTablero t, RectF r) { return JuegoMedidasArnes.enPantalla(t, r); }

    private static boolean pisan(View a, View b) {
        return a.getLeft() < b.getRight() && b.getLeft() < a.getRight() && a.getTop() < b.getBottom() && b.getTop() < a.getBottom();
    }

    // ================================================================== donde empieza y donde acaba

    @Test
    public void lasFranjasSonDelTableroClasicoEnElTelefonoEnVerticalYEnTodaPantallaGrande() {
        String[] telefonos = {"w411dp-h960dp-port-420dpi", "w411dp-h914dp-port-420dpi", "w411dp-h880dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w384dp-h800dp-port-420dpi",
                "w360dp-h740dp-port-420dpi", "w599dp-h960dp-port-xhdpi"};
        String[] si = junto(telefonos, GRANDES, OTRAS_GRANDES);
        String[] no = {"w360dp-h400dp-port-420dpi", "w360dp-h592dp-port-420dpi", "w914dp-h411dp-land-420dpi", "w960dp-h590dp-land-xhdpi"};
        for (String s : si) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoMesa m = decide("7,4", "8", false);
            assertTrue(s + ": de frente", m.deFrente() && m.panel[H].franja() && m.panel[EL].franja() && !m.pareados());
        }
        for (String s : no) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoMesa m = decide("7,4", "8", false);
            assertFalse(s + ": como estaba", m.deFrente() || m.panel[H].franja() || m.panel[EL].franja());
        }
        // Los demas tableros y el modo zen no las llevan en ninguna
        for (String s : si) for (int t : new int[]{JuegoBanco.TABLERO_VINTAGE, JuegoBanco.TABLERO_ZEN}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            tablero = t;
            JuegoMesa m = decide("7,4", "8", false);
            assertFalse(s + ", tablero " + t + ": rejillas", m.deFrente() || m.panel[H].franja());
            assertEquals(JuegoPartida.MESA_MAX, m.panel[H].huecos());
        }
    }

    /** Segun crece el alto de un telefono hay un solo cambio, de los paneles juntos a las franjas: nunca salen los paneles en espejo. */
    @Test
    public void deLosPanelesJuntosSePasaALasFranjasSinNadaEnMedio() {
        StringBuilder informe = new StringBuilder();
        for (int ancho : new int[]{320, 360, 411, 480}) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setFontScale(letra);
            int desde = 0;
            for (int alto = 560; alto <= 760; alto += 12) {
                RuntimeEnvironment.setQualifiers("de-rDE-w" + ancho + "dp-h" + alto + "dp-port-420dpi");
                JuegoMesa m = decide("7,4", "8", false);
                String caso = ancho + " x " + alto + " letra " + letra;
                assertEquals(caso + ": o juntos o de frente", !m.pareados(), m.deFrente());
                if (m.deFrente() && desde == 0) desde = alto;
                if (desde > 0) assertTrue(caso + ": con mas alto siguen las franjas", m.deFrente());
            }
            informe.append("MEDIDA franjas desde ").append(ancho).append(" x ").append(desde).append(" letra ").append(letra).append('\n');
        }
        System.out.print(informe);
    }

    // ================================================================== donde va cada cosa

    @Test
    public void elOponenteArribaElJugadorAbajoYLosDosTotalesEnLaMismaVertical() {
        for (String s : TELEFONOS) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoMesa m = decide("7,4,6", "8,4", false);
            float dp = dp();
            JuegoTablero yo = m.panel[H], el = m.panel[EL];
            assertEquals(s, el.getLeft(), yo.getLeft());
            assertEquals(s, el.getRight(), yo.getRight());
            assertEquals(s, el.getHeight(), yo.getHeight());
            assertTrue(s + ": a todo el ancho", yo.getLeft() <= Math.round(12 * dp) && m.getWidth() - yo.getRight() <= Math.round(12 * dp));
            // De arriba abajo: barra, mano del oponente, su franja, el tanteo, la del jugador, su mano y los botones
            int[] orden = {m.barra.getBottom(), m.manoRival.getTop(), m.manoRival.getBottom(), el.getTop(), el.getBottom() - sombra(), m.tanteo.getTop(), m.tanteo.getBottom(),
                    yo.getTop(), yo.getBottom() - sombra(), Math.round(m.cartas[0].getTop() + m.cartas[0].rectCarta().top), Math.round(m.cartas[0].getTop() + m.cartas[0].rectCarta().bottom), m.terminar.getTop()};
            for (int i = 1; i < orden.length; i++) assertTrue(s + ": en su orden (" + i + ")", orden[i] >= orden[i - 1]);
            // El aire entre lo que se ve es parejo
            float min = 999, max = 0;
            for (int i = 1; i < orden.length; i += 2) {
                float g = (orden[i] - orden[i - 1]) / dp;
                min = Math.min(min, g);
                max = Math.max(max, g);
            }
            assertTrue(s + ": aire de " + min + " a " + max + " dp", min >= 4 && max <= 30 && max - min <= 3);
            // Los dos totales empiezan en la misma vertical, del mismo tamano; y las dos filas tambien
            Rect cy = en(yo, yo.rectContador()), ce = en(el, el.rectContador());
            assertEquals(s + ": los totales, en la misma vertical", ce.left, cy.left);
            assertEquals(s, ce.height(), cy.height(), 1);
            assertTrue(s + ": total de " + cy.height() / dp + " dp", cy.height() >= (s.startsWith("w411") ? 60 : 42) * dp);
            assertEquals(s, en(el, el.rectHueco(0)).left, en(yo, yo.rectHueco(0)).left);
            for (JuegoTablero t : m.panel) {
                RectF contador = t.rectContador(), nombre = t.rectNombre(), estado = t.rectEstado();
                assertTrue(s + ": el nombre, a la derecha del total", nombre.left >= contador.right && t.rectInfo().contains(nombre));
                assertTrue(s + ": la cabecera, encima de las cartas", t.rectInfo().bottom <= t.rectHueco(0).top);
                assertEquals(s, t == yo, estado != null);
                if (estado != null) assertTrue(s + ": y el estado, debajo del nombre", estado.left >= contador.right && estado.top >= nombre.bottom && t.rectInfo().contains(estado));
                if (t.rectDestello() != null) assertTrue(s + ": el destello, junto al total y sin pisar nada", t.rectDestello().left >= contador.right && !RectF.intersects(t.rectDestello(), nombre)
                        && (estado == null || !RectF.intersects(t.rectDestello(), estado)));
            }
        }
    }

    @Test
    public void hastaSeisCartasNoSonMenoresQueLasDeLaRejilla() {
        for (String s : TELEFONOS) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            tablero = JuegoBanco.TABLERO_VINTAGE;
            RectF rejilla = decide("7,4,6", "8,4", false).panel[H].rectHueco(0);
            tablero = JuegoBanco.TABLERO_CLASICO;
            JuegoMesa m = decide("2,1,3,1,2,4", "8,4", false);
            float dp = dp();
            for (JuegoTablero t : m.panel) {
                assertEquals(s + ": seis casillas", JuegoTablero.FILA, t.huecos());
                RectF a = t.rectHueco(0);
                assertTrue(s + ": cartas de " + a.width() / dp + " x " + a.height() / dp + " dp; en la rejilla, " + rejilla.width() / dp + " x " + rejilla.height() / dp,
                        a.width() >= rejilla.width() && a.height() >= rejilla.height());
                for (int i = 1; i < t.huecos(); i++) {
                    RectF r = t.rectHueco(i);
                    assertEquals("en una fila", a.top, r.top, 0.01f);
                    assertTrue("segun llegan, de izquierda a derecha", r.left > t.rectHueco(i - 1).right);
                }
                assertTrue(t.rectHueco(5).right <= t.getWidth() - 8 * dp && t.rectHueco(5).bottom <= t.getHeight() - sombra());
            }
            // Con siete o mas, las nueve: menores, pero legibles y dentro de la franja
            m = abrir(JuegoPartida.FASE_ROBAR, EL, lado("p3,n2,d4,p5", "1100", "2,1,3,p3,1,2,n2,4,1", true, 1), lado("p2,n1,p1,p4", "1000", "3,1,2,p2,4,1,2", false, 1));
            for (JuegoTablero t : m.panel) {
                assertEquals(JuegoPartida.MESA_MAX, t.huecos());
                RectF a = t.rectHueco(0), z = t.rectHueco(8);
                assertTrue(s + ": cartas de " + a.width() / dp + " dp", a.width() >= 31 * dp && a.height() >= a.width() * 1.2f);
                assertTrue(z.right <= t.getWidth() - 8 * dp && z.bottom <= t.getHeight() - sombra() && a.top >= t.rectInfo().bottom);
            }
            System.out.println(String.format(Locale.ROOT, "MEDIDA cartas %s: rejilla %.0f x %.0f, nueve %.0f x %.0f dp", s, rejilla.width() / dp, rejilla.height() / dp,
                    m.panel[H].rectHueco(0).width() / dp, m.panel[H].rectHueco(0).height() / dp));
        }
    }

    // ================================================================== en las pantallas grandes

    /** Una mesa de cada clase: vacia no; a medias, pasada con el oponente plantado, y llena. */
    private JuegoMesa estado(int cual) {
        if (cual == 0) return decide("7,4,6", "8,4", false);
        if (cual == 1) return decide("7,9,6", "10,8", true);
        return abrir(JuegoPartida.FASE_ROBAR, EL, lado("p3,n2,d4,p5", "1100", "2,1,3,p3,1,2,n2,4,1", true, 1), lado("p2,n1,p1,p4", "1000", "3,1,2,p2,4,1,2", false, 1));
    }

    @Test
    public void enUnaPantallaGrandeCadaCosaEnSuSitioYSinPisarse() {
        StringBuilder informe = new StringBuilder();
        for (String s : junto(GRANDES, OTRAS_GRANDES)) for (String idioma : IDIOMAS) for (float letra : new float[]{1f, 1.3f}) for (int estado = 0; estado < 3; estado++) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + s);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = estado(estado);
            String caso = idioma + " " + s + " letra " + letra + " estado " + estado;
            float dp = dp(), centro = m.getWidth() / 2f;
            JuegoTablero yo = m.panel[H], el = m.panel[EL];
            assertTrue(caso, m.deFrente() && !m.libro() && !m.pareados() && !m.lateral());
            assertEquals(caso, el.getLeft(), yo.getLeft());
            assertEquals(caso, el.getRight(), yo.getRight());
            assertEquals(caso, el.getHeight(), yo.getHeight());
            assertEquals(caso + ": centradas", centro, (yo.getLeft() + yo.getRight()) / 2f, 1f);
            assertTrue(caso + ": a todo el ancho o hasta 860 dp", yo.getWidth() >= Math.min(m.getWidth() - 2 * 16 * dp, 860 * dp) - 2);
            // De arriba abajo y con el mismo aire: barra, mano del oponente, su franja, el tanteo, la del jugador y su mano
            RectF carta = m.cartas[0].rectCarta();
            int[] orden = {m.barra.getBottom(), m.manoRival.getTop(), m.manoRival.getBottom(), el.getTop(), el.getBottom() - sombra(), m.tanteo.getTop(), m.tanteo.getBottom(),
                    yo.getTop(), yo.getBottom() - sombra(), Math.round(m.cartas[0].getTop() + carta.top)};
            float min = 999, max = 0;
            for (int i = 1; i < orden.length; i += 2) {
                float g = (orden[i] - orden[i - 1]) / dp;
                min = Math.min(min, g);
                max = Math.max(max, g);
            }
            assertTrue(caso + ": aire de " + min + " a " + max + " dp", min >= 7 && max <= 48 && max - min <= 3);
            // La mano y, a su derecha, los botones uno sobre otro con su mismo alto
            for (int i = 1; i < 4; i++) assertTrue(caso, m.cartas[i].getLeft() >= m.cartas[i - 1].getRight());
            assertTrue(caso + ": cartas de mano de " + carta.width() / dp + " dp", carta.width() >= 80 * dp && carta.height() >= 1.35f * carta.width());
            assertTrue(caso, m.terminar.getLeft() >= m.cartas[3].getRight() && m.terminar.getLeft() == m.plantar.getLeft() && m.plantar.getRight() == yo.getRight() && m.terminar.getRight() == yo.getRight());
            assertTrue(caso + ": el principal arriba y mayor", m.terminar.getBottom() - sombra() < m.plantar.getTop() && m.terminar.getHeight() > m.plantar.getHeight() && m.plantar.getHeight() - sombra() >= Math.round(48 * dp));
            assertTrue(caso + ": «Terminar turno», de 150 dp o mas", m.terminar.getWidth() >= 150 * dp);
            for (android.widget.Button b : new android.widget.Button[]{m.terminar, m.plantar}) assertTrue(caso + ": «" + b.getText() + "», en una linea y entero",
                    b.getLayout().getLineCount() == 1 && b.getLayout().getLineWidth(0) <= b.getWidth() - b.getTotalPaddingLeft() - b.getTotalPaddingRight() + 0.5f);
            View[] zonas = {m.barra, m.manoRival, el, m.tanteo, yo, m.cartas[0], m.cartas[1], m.cartas[2], m.cartas[3], m.terminar, m.acceso[0], m.acceso[1]};
            for (int a = 0; a < zonas.length; a++) {
                assertTrue(caso + ": " + a + " dentro", zonas[a].getLeft() >= 0 && zonas[a].getRight() <= m.getWidth() && zonas[a].getTop() >= 0 && zonas[a].getBottom() <= m.getHeight());
                for (int b = a + 1; b < zonas.length; b++) assertFalse(caso + ": " + a + " pisa a " + b, pisan(zonas[a], zonas[b]));
            }
            assertEquals(caso + ": los totales, en la misma vertical", en(el, el.rectContador()).left, en(yo, yo.rectContador()).left);
            for (JuegoTablero t : m.panel) {
                assertEquals(caso, m.partida().enMesa(t == yo ? H : EL) > JuegoTablero.FILA ? 9 : 6, t.huecos());
                RectF c = t.rectContador(), n = t.rectNombre(), info = t.rectInfo(), z = t.rectHueco(0), e = t.rectEstado();
                float ancho = z.width() / dp, alto = z.height() / dp;
                boolean nueve = t.huecos() > JuegoTablero.FILA;
                // Ni enanas ni casi cuadradas
                assertTrue(caso + ": cartas de " + ancho + " x " + alto + " dp", ancho >= (nueve ? 39 : m.getWidth() < 700 * dp ? 58 : 66) && alto >= 1.34f * ancho && alto <= 1.7f * ancho);
                assertTrue(caso + ": total de " + c.height() / dp + " dp", c.height() >= (m.getWidth() < 700 * dp || m.getHeight() < 680 * dp ? 40 : 56) * dp);
                assertTrue(caso + ": la cabecera, dentro", info.contains(c) && info.contains(n) && (e == null || info.contains(e)));
                assertFalse(caso, RectF.intersects(c, n) || (e != null && (RectF.intersects(c, e) || RectF.intersects(n, e))));
                for (int i = 0; i < t.huecos(); i++) {
                    RectF q = t.rectHueco(i);
                    assertEquals(z.top, q.top, 0.01f);
                    if (i > 0) assertTrue(caso, q.left >= t.rectHueco(i - 1).right + 3 * dp);
                    assertFalse(caso + ": la casilla " + i + " pisa la cabecera", RectF.intersects(q, info));
                    assertTrue(caso + ": la casilla " + i + ", dentro", q.left >= 8 * dp && q.right <= t.getWidth() - 8 * dp && q.top >= 8 * dp && q.bottom <= t.getHeight() - sombra() - 8 * dp);
                    // El centro (el pliegue de un plegable desplegado) cae entre dos cartas, salvo con la cabecera encima (tabletas) y en las ventanas bajas
                    if (info.bottom > z.top && m.getHeight() >= 680 * dp) {
                        Rect p = en(t, q);
                        assertTrue(caso + ": la casilla " + i + " cruza el centro", p.right <= centro + 1 || p.left >= centro - 1);
                    }
                }
            }
            if (idioma.startsWith("es") && letra == 1f) informe.append(String.format(Locale.ROOT, "MEDIDA %s estado %d: franja %.0f x %.0f, carta %.0f x %.0f, total %.0f, mano %.0f, dorso %.0f, aire %.0f a %.0f dp%n", s, estado,
                    yo.getWidth() / dp, yo.getHeight() / dp, yo.rectHueco(0).width() / dp, yo.rectHueco(0).height() / dp, yo.rectContador().height() / dp, carta.width() / dp, m.manoRival.getHeight() / dp, min, max));
        }
        System.out.print(informe);
    }

    /** En el plegable desplegado, lo que cae sobre el pliegue: en vertical, solo huecos; en horizontal, la fila del tanteo y su aire. */
    @Test
    public void elPlieguePasaEntreLasCartasOEntreLasFranjas() {
        RuntimeEnvironment.setQualifiers("es-rMX-" + GRANDES[0]);
        JuegoMesa m = decide("7,4,6", "8,4", false);
        int centro = m.getWidth() / 2;
        for (JuegoCartaView c : m.cartas) {
            RectF r = c.rectCarta();
            assertTrue("ninguna carta de la mano cruza el centro", c.getLeft() + r.right <= centro + 1 || c.getLeft() + r.left >= centro - 1);
        }
        for (int i = 0; i < 4; i++) {
            RectF r = m.manoRival.rectCarta(i);
            assertTrue("ni de la del oponente", m.manoRival.getLeft() + r.right <= centro || m.manoRival.getLeft() + r.left >= centro);
        }
        RuntimeEnvironment.setQualifiers("es-rMX-" + GRANDES[1]);
        m = decide("7,4,6", "8,4", false);
        assertTrue("girado, el centro cae entre las dos franjas", m.panel[EL].getBottom() - sombra() < m.getHeight() / 2 && m.panel[H].getTop() > m.getHeight() / 2);
    }

    /** De una pantalla grande a otra nada salta: la cabecera pasa a ir encima de las cartas solo donde asi son mayores. */
    @Test
    public void laCabeceraVaEncimaSoloDondeLasCartasGanan() {
        for (String s : junto(GRANDES, OTRAS_GRANDES)) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoTablero t = decide("7,4,6", "8,4", false).panel[H];
            boolean encima = t.rectInfo().bottom <= t.rectHueco(0).top;
            assertEquals(s, s.startsWith("w800dp-h1280dp") || s.startsWith("w600dp-h960dp"), encima);
            if (encima) {
                RectF e = t.rectHueco(0);
                float porArea = e.width() * e.height();
                t.layout(t.getLeft(), t.getTop(), t.getRight(), t.getTop() + Math.round(210 * dp()));      // la misma, a lo ancho y baja
                t.measure(View.MeasureSpec.makeMeasureSpec(t.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(t.getHeight(), View.MeasureSpec.EXACTLY));
                RectF l = t.rectHueco(0);
                assertTrue(s + ": encima, " + porArea + "; a un lado, " + l.width() * l.height(), porArea > 1.3f * l.width() * l.height());
            }
        }
    }

    // ================================================================== la mano del oponente, arriba

    @Test
    public void laManoDelOponenteVaArribaYSeCuenta() {
        for (String s : junto(TELEFONOS, GRANDES)) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoMesa m = decide("9,7", "8,4", false);
            float dp = dp();
            JuegoLado l = m.manoRival;
            assertEquals(View.VISIBLE, l.getVisibility());
            assertTrue(s + ": entre la barra y su franja", l.getTop() >= m.barra.getBottom() && l.getBottom() <= m.panel[EL].getTop());
            assertEquals(s + ": centrada", m.getWidth() / 2f, (l.getLeft() + l.getRight()) / 2f, 1.5f);
            Bitmap b = Bitmap.createBitmap(l.getWidth(), l.getHeight(), Bitmap.Config.ARGB_8888);
            l.draw(new Canvas(b));
            int quedan = 0, acento = m.k().acentoTrazo;
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                RectF r = l.rectCarta(i);
                assertTrue(s + ": carta de " + r.width() / dp + " dp", r.width() >= 30 * dp && r.height() > r.width());
                assertTrue(s + ": dentro", r.left >= 0 && r.right <= l.getWidth() && r.top >= 0 && r.bottom <= l.getHeight());
                if (i > 0) assertTrue(s + ": una al lado de otra, sin tocarse", r.left >= l.rectCarta(i - 1).right + 6 * dp && r.top == l.rectCarta(0).top);
                int c = b.getPixel(Math.round(r.centerX()), Math.round(r.centerY()));
                boolean dorso = Math.abs((c >> 16 & 255) - (acento >> 16 & 255)) + Math.abs((c >> 8 & 255) - (acento >> 8 & 255)) + Math.abs((c & 255) - (acento & 255)) < 40;
                assertEquals(s + ": de dorso las que quedan y un hueco las gastadas", !m.partida().usada(EL, i), dorso);
                if (dorso) quedan++;
            }
            assertEquals(2, quedan);
            assertNull("el panel no la repite", m.panel[EL].rectDorso(0));
            assertTrue("y se dice", m.panel[EL].getContentDescription().toString().contains(app.getString(R.string.juego_a11y_mano_rival, 2)));
        }
    }

    // ================================================================== el tanteo y sus accesos

    @Test
    public void elTanteoVaEnMedioConLosAccesosEnSusPuntasYSeTocanEnteros() {
        for (String s : junto(TELEFONOS, GRANDES)) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + s);
            JuegoMesa m = decide("9,7", "8,4", false);
            float dp = dp();
            JuegoTanteo t = m.tanteo;
            assertEquals(View.VISIBLE, t.getVisibility());
            assertEquals("los nombres, encima y debajo en el telefono y a los lados donde sobra ancho", m.getWidth() < 600 * dp, t.escalonado());
            assertEquals(s + ": centrado", m.getWidth() / 2f, (t.getLeft() + t.getRight()) / 2f, 1.5f);
            View reglas = m.acceso[JuegoAcceso.REGLAS], sonido = m.acceso[JuegoAcceso.SONIDO];
            assertTrue(s + ": las reglas a la izquierda y el sonido a la derecha", reglas.getRight() <= t.getLeft() && sonido.getLeft() >= t.getRight());
            for (JuegoAcceso a : m.acceso) {
                assertEquals(View.VISIBLE, a.getVisibility());
                assertTrue(s + ": 48 dp", a.getWidth() >= Math.round(48 * dp) && a.getHeight() >= Math.round(48 * dp));
                assertTrue(s + ": dentro de la pantalla", a.getLeft() >= 0 && a.getRight() <= m.getWidth());
                assertEquals(s + ": a la altura del tanteo", (t.getTop() + t.getBottom()) / 2f, (a.getTop() + a.getBottom()) / 2f, 1.5f);
                assertFalse(s + ": sin pisar las franjas", pisan(a, m.panel[H]) || a.getTop() < m.panel[EL].getBottom() - sombra());
            }
            // Su cristal, a ras de las franjas
            assertEquals(m.panel[H].getLeft(), reglas.getLeft() + m.acceso[JuegoAcceso.REGLAS].rectCristal().left, 1.5f);
            assertEquals(m.panel[H].getRight(), sonido.getLeft() + m.acceso[JuegoAcceso.SONIDO].rectCristal().right, 1.5f);
            // Con el dedo de verdad: el centro y cerca de las cuatro esquinas de sus 48 dp
            float[][] puntos = {{0.5f, 0.5f}, {0.06f, 0.06f}, {0.94f, 0.06f}, {0.06f, 0.94f}, {0.94f, 0.94f}};
            for (float[] xy : puntos) {
                boolean antes = JuegoBanco.sonido(app);
                JuegoVistaArnes.tocar(abierta.get(), sonido, xy[0], xy[1]);
                assertEquals(s + ": el sonido responde en " + xy[0] + ", " + xy[1], !antes, JuegoBanco.sonido(app));
            }
            JuegoPantalla juego = JuegoVistaArnes.paginador(abierta.get()).juego();
            JuegoVistaArnes.tocar(abierta.get(), reglas, 0.06f, 0.94f);
            assertEquals(s + ": las reglas se abren", JuegoPantalla.REGLAS, juego.pantalla());
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(juego.atras());
            assertEquals("y Atras vuelve a la mesa", JuegoPantalla.MESA, juego.pantalla());
        }
    }

    /** El cartel que sale no deja que un toque doble llegue a los accesos, que siguen a la vista; y al quitarse, tampoco. */
    @Test
    public void losAccesosTambienTienenLaGuardaAlSalirYAlQuitarseElCartel() { guarda(); }

    @Test @Config(qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void losAccesosTambienTienenLaGuardaAlSalirYAlQuitarseElCartelEnElPlegable() { guarda(); }

    private void guarda() {
        JuegoMesa m = decide("7,4,6", "10,7", true);
        View sonido = m.acceso[JuegoAcceso.SONIDO];
        boolean si = JuegoBanco.sonido(app);
        ShadowChoreographer.setPaused(true);             // los fotogramas parados: entre toque y toque pasa el tiempo que se pide
        m.cartas[0].performClick();                      // 20 contra 17: acaba la ronda y sale el cartel
        assertTrue(m.cartelVisible());
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals("con el cartel de una ronda, los accesos siguen", View.VISIBLE, sonido.getVisibility());
        assertEquals(View.VISIBLE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
        for (JuegoAcceso a : m.acceso) assertFalse("y el cartel no los tapa", pisan(a, m.cartel));
        JuegoVistaArnes.tocar(abierta.get(), sonido, 0.5f, 0.5f);
        assertEquals("recien salido el cartel, el toque se traga", si, JuegoBanco.sonido(app));
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMesa.GUARDA_MS));
        JuegoVistaArnes.tocar(abierta.get(), sonido, 0.5f, 0.5f);
        assertEquals("pasada la guarda, responde", !si, JuegoBanco.sonido(app));
        // Al quitarse, otra vez
        JuegoVistaArnes.tocar(abierta.get(), m.cartelBoton, 0.5f, 0.5f);
        assertFalse(m.cartelVisible());
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.tocar(abierta.get(), sonido, 0.5f, 0.5f);
        assertEquals("recien quitado el cartel, el toque se traga", !si, JuegoBanco.sonido(app));
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMesa.GUARDA_MS));
        JuegoVistaArnes.tocar(abierta.get(), sonido, 0.5f, 0.5f);
        assertEquals("y despues responde", si, JuegoBanco.sonido(app));
    }

    // ================================================================== de seis casillas a nueve

    private static void fotograma() { ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(17)); }

    /** Deja correr la mesa, fotograma a fotograma, hasta que el jugador tenga esas cartas en la mesa. */
    private void hastaTener(JuegoMesa m, int cartas) {
        for (int i = 0; i < 400 && m.partida().enMesa(H) < cartas; i++) fotograma();
        assertEquals(cartas, m.partida().enMesa(H));
    }

    private static float[] izquierdas(JuegoTablero t) {
        float[] x = new float[JuegoTablero.FILA];
        for (int i = 0; i < x.length; i++) x[i] = t.rectHuecoAhora(i).left;
        return x;
    }

    /** Sigue el cambio hasta el final: ninguna casilla salta, todas van en el mismo sentido y acaban en su sitio. */
    private int seguirCambio(JuegoTablero t, float[] antes, int sentido) {
        int pasos = 0;
        float dp = dp(), ancho = t.rectHuecoAhora(0).width();
        for (int n = 0; n < 60 && t.estrechando(); n++) {
            fotograma();
            float[] ahora = izquierdas(t);
            float w = t.rectHuecoAhora(0).width();
            for (int i = 0; i < ahora.length; i++) {
                float d = (ahora[i] - antes[i]) * sentido;
                assertTrue("la casilla " + i + " no retrocede (" + d / dp + " dp)", d >= -0.5f);
                assertTrue("la casilla " + i + " no salta: " + d / dp + " dp en un fotograma", d <= 24 * dp);
            }
            assertTrue("el ancho tampoco salta", Math.abs(w - ancho) <= 6 * dp);
            if (Math.abs(ahora[5] - antes[5]) > 0.5f) pasos++;
            t.draw(new Canvas(Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888)));
            antes = ahora;
            ancho = w;
        }
        assertFalse(t.estrechando());
        for (int i = 0; i < JuegoTablero.FILA; i++) assertEquals(t.rectHueco(i), t.rectHuecoAhora(i));
        return pasos;
    }

    @Test
    public void conLaSeptimaCartaLaFilaSeEstrechaSinSaltosYConLaRondaSiguienteVuelve() { septimaYVuelta(); }

    @Test @Config(qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void conLaSeptimaCartaLaFilaSeEstrechaSinSaltosYConLaRondaSiguienteVuelveEnElPlegable() { septimaYVuelta(); }

    private void septimaYVuelta() {
        JuegoMesa m = abrir(JuegoPartida.FASE_ROBAR, H, lado("p3,n2,d4,p5", "0000", "2,1,3,1,2,4", false, 0), lado("p2,n1,p1,p4", "0000", "10,9", true, 0));
        JuegoTablero t = m.panel[H];
        assertEquals(JuegoTablero.FILA, t.huecos());
        assertFalse(t.estrechando());
        ShadowChoreographer.setPaused(true);             // los fotogramas, uno a uno
        float[] antes = izquierdas(t);
        hastaTener(m, 7);
        assertTrue("al llegar la septima, la fila se estrecha", t.estrechando());
        assertEquals("y su sitio final ya es el de las nueve", JuegoPartida.MESA_MAX, t.huecos());
        int pasos = seguirCambio(t, antes, -1);
        assertTrue("en varios fotogramas: " + pasos, pasos >= 5);
        assertFalse("la del oponente no cambia", m.panel[EL].estrechando());
        assertEquals(JuegoTablero.FILA, m.panel[EL].huecos());
        // Se rinde la ronda: con el cartel a la vista la mesa sigue ensenando sus cartas; con la siguiente, vuelven las seis
        for (int i = 0; i < 60 && !m.partida().esperaHumano(); i++) fotograma();
        m.plantar.performClick();
        assertTrue(m.cartelVisible());
        assertEquals(JuegoPartida.MESA_MAX, t.huecos());
        m.cartelBoton.performClick();
        antes = izquierdas(t);
        for (int i = 0; i < 200 && m.partida().enMesa(H) > 0; i++) fotograma();
        assertEquals("ronda nueva", 0, m.partida().enMesa(H));
        assertEquals(JuegoTablero.FILA, t.huecos());
        assertTrue("la fila se ensancha otra vez, animada", t.estrechando());
        seguirCambio(t, antes, 1);
    }

    /** La octava carta cae cuando la fila aun se esta estrechando para la septima: el cambio sigue donde iba, sin saltar al final. */
    @Test
    public void siLaOctavaLlegaAMedioCambioLaFilaNoSalta() {
        JuegoMesa m = abrir(JuegoPartida.FASE_ROBAR, H, lado("p3,n2,d4,p5", "0000", "2,1,3,1,2,4", false, 0), lado("p2,n1,p1,p4", "0000", "10,9", true, 0));
        JuegoTablero t = m.panel[H];
        ShadowChoreographer.setPaused(true);
        hastaTener(m, 7);
        for (int i = 0; i < 4; i++) fotograma();
        assertTrue(t.estrechando());
        float[] antes = izquierdas(t);
        float final5 = t.rectHueco(5).left;
        assertTrue("esta a medias", antes[5] > final5 + 4 * dp());
        m.cartas[1].performClick();                      // -2: la octava
        assertEquals(8, m.partida().enMesa(H));
        assertTrue("sigue cambiando", t.estrechando());
        assertEquals("desde donde iba", antes[5], t.rectHuecoAhora(5).left, 0.5f);
        seguirCambio(t, antes, -1);
    }

    /** El dedo baja sobre una carta de la mano antes de que llegue la septima y sube con la fila a medio estrechar: la pulsacion vale. */
    @Test
    public void unaPulsacionAMediasDuranteElCambioNoSePierde() {
        JuegoMesa m = abrir(JuegoPartida.FASE_ROBAR, H, lado("p3,n2,d4,p5", "0000", "2,1,3,1,2,4", false, 0), lado("p2,n1,p1,p4", "0000", "10,9", true, 0));
        ShadowChoreographer.setPaused(true);
        View raiz = abierta.get().getWindow().getDecorView();
        Rect r = JuegoMedidasArnes.enPantalla(m.cartas[1]);
        long t0 = SystemClock.uptimeMillis();
        JuegoVistaArnes.enviar(raiz, MotionEvent.ACTION_DOWN, t0, t0, r.centerX(), r.centerY());
        hastaTener(m, 7);
        for (int i = 0; i < 3; i++) fotograma();
        assertTrue(m.panel[H].estrechando());
        assertFalse("el cambio no recoloca la mesa: nada se mueve bajo el dedo", m.isLayoutRequested());
        assertEquals(r, JuegoMedidasArnes.enPantalla(m.cartas[1]));
        JuegoVistaArnes.enviar(raiz, MotionEvent.ACTION_UP, t0, SystemClock.uptimeMillis(), r.centerX(), r.centerY());
        fotograma();
        assertTrue("la carta tocada se juega", m.partida().usada(H, 1));
        assertEquals(8, m.partida().enMesa(H));
    }

    @Test
    public void sinAnimacionesEnElSistemaLasNueveCasillasSalenYYa() throws Exception {
        escalaDeAnimacion(0f);
        JuegoMesa m = abrir(JuegoPartida.FASE_ROBAR, H, lado("p3,n2,d4,p5", "0000", "2,1,3,1,2,4", false, 0), lado("p2,n1,p1,p4", "0000", "10,9", true, 0));
        JuegoTablero t = m.panel[H];
        for (int i = 0; i < 100 && m.partida().enMesa(H) < 7; i++) JuegoVistaArnes.pasar(50);
        assertEquals(JuegoPartida.MESA_MAX, t.huecos());
        assertFalse(t.estrechando());
        for (int i = 0; i < 6; i++) assertEquals(t.rectHueco(i), t.rectHuecoAhora(i));
    }

    // ================================================================== la hoja de signo y el cartel

    /** Lo que sale abajo no tapa ni un total ni una carta de la mesa, y sus textos salen enteros. */
    private void noTapa(String caso, JuegoMesa m, View hoja) {
        Rect h = JuegoMedidasArnes.enPantalla(hoja);
        for (JuegoTablero t : m.panel) {
            assertFalse(caso + ": tapa un total", Rect.intersects(h, en(t, t.rectContador())));
            for (int i = 0; i < t.huecos(); i++) assertFalse(caso + ": tapa la casilla " + i + " por " + (en(t, t.rectHueco(i)).bottom - h.top) / dp() + " dp", Rect.intersects(h, en(t, t.rectHueco(i))));
        }
        float aire = (h.top - JuegoMedidasArnes.enPantalla(m.panel[H]).bottom + sombra()) / dp();
        assertTrue(caso + ": toca la franja del jugador (aire de " + aire + " dp)", aire >= 4);
        assertFalse(caso + ": tapa el tanteo", Rect.intersects(h, JuegoMedidasArnes.enPantalla(m.tanteo)));
        assertTrue(caso + ": dentro de la pantalla", hoja.getLeft() >= 0 && hoja.getRight() <= m.getWidth() && hoja.getBottom() <= m.getHeight());
        for (View v : JuegoVistaArnes.todas(hoja)) {
            if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v)) continue;
            TextView tv = (TextView) v;
            android.text.Layout l = tv.getLayout();
            for (int i = 0; i < l.getLineCount(); i++) {
                assertEquals(caso + ": «" + tv.getText() + "» entero", 0, l.getEllipsisCount(i));
                assertTrue(caso + ": «" + tv.getText() + "» cabe a lo ancho", l.getLineWidth(i) <= tv.getWidth() - tv.getTotalPaddingLeft() - tv.getTotalPaddingRight() + 1);
            }
            assertTrue(caso + ": «" + tv.getText() + "» cabe a lo alto", l.getHeight() <= tv.getHeight() - tv.getCompoundPaddingTop() - tv.getCompoundPaddingBottom() + 1);
            // Por mucho que encoja, no baja de nueve decimos de lo que mide con la letra del sistema a su tamano
            float base = tv == m.cartelTitulo ? 22 : tv == m.cartelDetalle ? 15 : tv == m.cartelCreditos ? 19 : 0;
            if (base > 0) assertTrue(caso + ": «" + tv.getText() + "» de " + tv.getTextSize() / dp() + " dp", tv.getTextSize() >= base * 0.89f * dp());
        }
        Rect fuera = new Rect(0, 0, m.getWidth(), m.getHeight());
        for (View v : JuegoVistaArnes.todas(hoja)) if (v.isClickable() && v != hoja && JuegoVistaArnes.visible(v)) {
            assertTrue(caso + ": lo que se toca mide 48 dp: " + v.getWidth() / dp() + " x " + v.getHeight() / dp(), v.getWidth() >= Math.round(48 * dp()) - 1 && v.getHeight() >= Math.round(48 * dp()) - 1);
            assertTrue(fuera.contains(JuegoVistaArnes.visible(v) ? new Rect(v.getLeft(), v.getTop(), v.getRight(), v.getBottom()) : fuera));
        }
    }

    @Test
    public void niLaHojaDeSignoNiLosCartelesTapanLosTotalesNiLasCartas() {
        StringBuilder informe = new StringBuilder();
        String[] telefonos = junto(TELEFONOS, new String[]{"w384dp-h700dp-port-420dpi"}, GRANDES, OTRAS_GRANDES);
        for (String s : telefonos) for (String idioma : IDIOMAS) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + s);
            RuntimeEnvironment.setFontScale(letra);
            String caso = idioma + " " + s + " letra " + letra;
            JuegoMesa m = decide("7,9,6", "10,8", true);
            m.cartas[2].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(m.eligiendoSigno());
            noTapa(caso + ", hoja de signo", m, m.signo);
            informe.append(String.format(Locale.ROOT, "MEDIDA %s: carta de la hoja %.0f dp, aire %.0f dp", caso, m.signoMasCarta.getWidth() / dp(),
                    (m.signo.getTop() - m.panel[H].getBottom() + sombra()) / dp()));
            for (int fin = 0; fin < 2; fin++) for (int gana = 0; gana < 2; gana++) {
                m = abrir(JuegoPartida.FASE_DECIDIR, H, lado("p3,n2,d4,p5", "0000", "7,4,6", false, fin == 1 ? 2 : 0), lado("p2,n1,p1,p4", "1010", "10,9", true, fin == 1 ? 2 : 0));
                if (gana == 1) m.cartas[0].performClick();       // +3: 20 contra 19
                else {
                    m.cartas[3].performClick();                  // +5: 22, se pasa
                    if (!m.cartelVisible()) m.terminar.performClick();
                }
                JuegoVistaArnes.disponer(abierta.get());
                assertTrue(m.cartelVisible());
                assertEquals(fin == 1, m.partida().terminada());
                assertEquals(gana == 1 ? H : EL, m.partida().ganadorRonda());
                noTapa(caso + (fin == 1 ? ", fin de partida" : ", fin de ronda") + (gana == 1 ? " ganada" : " perdida"), m, m.cartel);
                informe.append(String.format(Locale.ROOT, "; titulo del cartel %.0f dp", m.cartelTitulo.getTextSize() / dp()));
            }
            informe.append('\n');
        }
        System.out.print(informe);
    }

    // ================================================================== tres idiomas, letra grande y todos los estados

    @Test
    public void enLosTresIdiomasYConLaLetraGrandeLaCabeceraNoSePisa() {
        int[][] textos = {{R.string.juego_turno_tu, R.string.juego_turno_rival}, {R.string.juego_marca_plantado, R.string.juego_marca_plantado}, {R.string.juego_marca_veinte, R.string.juego_marca_veinte},
                {R.string.juego_marca_sobre, R.string.juego_marca_sobre}, {R.string.juego_marca_pasado_tu, R.string.juego_marca_pasado}, {R.string.juego_marca_gana_tu, R.string.juego_marca_gana},
                {R.string.juego_marca_pierde_tu, R.string.juego_marca_pierde}, {R.string.juego_marca_empate, R.string.juego_marca_empate}};
        for (String s : junto(TELEFONOS, GRANDES, OTRAS_GRANDES)) for (String idioma : IDIOMAS) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + s);
            RuntimeEnvironment.setFontScale(letra);
            // Los totales mas anchos: 20 y 18
            JuegoMesa m = decide("8,10", "10,10", true);
            float dp = dp();
            for (int j = 0; j < 2; j++) for (int[] par : textos) {
                JuegoTablero t = m.panel[j];
                String dice = app.getString(par[j]), caso = idioma + " " + s + " letra " + letra + ", panel " + j + " «" + dice + "»";
                t.estado(true, false, dice, JuegoTablero.PLANTADO, "", 1);
                RectF r = t.rectEstado(), c = t.rectContador(), n = t.rectNombre(), d = t.rectDestello(), info = t.rectInfo();
                assertNotNull(caso, r);
                assertNotNull(caso, d);
                RectF ayuda = new RectF(c.right + 7 * dp, d.bottom, c.right + 7 * dp + 24 * dp, c.bottom);      // la cifra normal, junto al total
                assertTrue(caso + ": en su cabecera", info.contains(r) && info.contains(n) && info.contains(c));
                assertTrue(caso + ": pastilla de " + r.height() / dp + " dp", r.height() >= 24 * dp);
                assertTrue(caso + ": nombre con letra de " + n.height() / 1.24f / dp + " dp", n.height() / 1.24f >= 8 * dp);
                RectF[] todo = {r, c, n, d};
                for (int a = 0; a < todo.length; a++) for (int b = a + 1; b < todo.length; b++) assertFalse(caso + ": " + a + " pisa a " + b, RectF.intersects(todo[a], todo[b]));
                assertFalse(caso + ": la pastilla pisa la cifra de ayuda", RectF.intersects(r, ayuda));
            }
        }
    }

    // ================================================================== lo que oye un lector de pantalla

    /** Todo lo que un lector de pantalla puede decir de la mesa: de cada vista a la que llega, su descripcion o su texto. */
    private static void dichos(View v, List<String> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        int modo = v.getImportantForAccessibility();
        if (modo == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) return;
        if (modo != View.IMPORTANT_FOR_ACCESSIBILITY_NO) {
            if (v.getContentDescription() != null) out.add(v.getContentDescription().toString());
            else if (v instanceof TextView && ((TextView) v).getText().length() > 0) out.add(((TextView) v).getText().toString());
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) dichos(((ViewGroup) v).getChildAt(i), out);
    }

    @Test
    public void unLectorDePantallaOyeLoMismoQueConLasRejillas() {
        for (String s : new String[]{TELEFONOS[0], TELEFONOS[2], GRANDES[0]}) for (String idioma : IDIOMAS) for (int estado = 0; estado < 4; estado++) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + s);
            List<String> antes = null;
            for (int t : new int[]{JuegoBanco.TABLERO_VINTAGE, JuegoBanco.TABLERO_CLASICO}) {
                tablero = t;
                JuegoMesa m = estado == 3
                        ? abrir(JuegoPartida.FASE_ROBAR, EL, lado("p3,n2,d4,p5", "1100", "2,1,3,p3,1,2,n2,4,1", true, 1), lado("p2,n1,p1,p4", "1000", "3,1,2,p2,4,1,2", false, 1))
                        : decide("7,4,6", "10,7", true);
                if (estado == 1) m.cartas[2].performClick();
                if (estado == 2) m.cartas[0].performClick();
                JuegoVistaArnes.disponer(abierta.get());
                assertEquals(t == JuegoBanco.TABLERO_CLASICO, m.deFrente());
                List<String> dicho = new ArrayList<>();
                dichos(m, dicho);
                assertTrue(dicho.size() >= 8);
                if (antes == null) antes = dicho;
                else for (String d : antes) assertTrue(idioma + " " + s + ", estado " + estado + ": falta «" + d + "» en " + dicho, dicho.contains(d));      // y alguno mas: aqui la hoja no quita los accesos
                for (int j = 0; j < 2; j++) assertTrue("cada franja dice sus cartas", m.panel[j].isFocusable() && m.panel[j].getContentDescription().length() > 20);
            }
        }
    }
}
