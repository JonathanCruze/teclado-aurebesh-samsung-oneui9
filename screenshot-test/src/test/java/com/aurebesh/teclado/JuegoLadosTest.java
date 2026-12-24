package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
 * La mesa con cada panel hacia su lado, medida: en vertical los paneles no se pegan al borde y en la columna que
 * cada uno deja libre van la mano boca abajo del oponente y los accesos a las reglas y al sonido; el tanteo lleva sus puntos en una
 * fila, con el nombre del oponente encima de los suyos y el del jugador debajo; cada panel dice su estado en una sola pastilla que se distingue por color,
 * dibujo y texto; y la apuesta y los saldos llevan el signo de los creditos.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLadosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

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

    /** Una partida puesta a mano: lo que hay en la mesa de cada uno, quien tiene el turno y si el rival esta plantado. */
    private JuegoMesa estado(String tema, int turno, String mesaJugador, String mesaRival, boolean rivalPlantado) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", mesaJugador, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", mesaRival, rivalPlantado);
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25,
                turno == H ? JuegoPartida.FASE_DECIDIR : JuegoPartida.FASE_ROBAR, turno, false, 1, JuegoPartida.NADIE, h, r));
        return mesaGuardada(tema);
    }

    private float dp() { return abierta.get().getResources().getDisplayMetrics().density; }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static Bitmap foto(View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static double distancia(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255), dg = ((a >> 8) & 255) - ((b >> 8) & 255), db = (a & 255) - (b & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    // ================================================================== 1) cada panel hacia su lado, y su columna

    @Test
    public void enVerticalCadaPanelVaHaciaSuLadoSinPegarseAlBordeYSuColumnaNoQuedaVacia() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float dp = dp();
        int w = m.getWidth();
        assertFalse(m.pareados());
        JuegoTablero yo = m.panel[H], el = m.panel[EL];
        // Ninguno se pega al borde del telefono, y los dos se apartan lo mismo
        int borde = Math.round(JuegoMesa.DESPLAZA_BORDE_DP * dp);
        assertTrue("el del jugador, a " + yo.getLeft() / dp + " dp del borde izquierdo: 18 o mas", yo.getLeft() >= borde - 1);
        assertTrue("el del oponente, a " + (w - el.getRight()) / dp + " dp del borde derecho: 18 o mas", w - el.getRight() >= borde - 1);
        assertEquals(yo.getLeft(), w - el.getRight(), 1);
        // Cada uno hacia su lado: el del oponente, corrido a la derecha; se nota de un vistazo
        assertEquals(yo.getWidth(), el.getWidth());
        int corre = el.getLeft() - yo.getLeft();
        assertTrue("entre uno y otro hay " + corre / dp + " dp: 40 o mas", corre >= Math.round(40 * dp));
        assertEquals(Math.round(JuegoMesa.DESPLAZA_DP * dp), corre, 1);
        assertTrue("y aun asi cada panel se lleva casi todo el ancho", yo.getWidth() >= w * 0.75f);

        // La columna que deja libre cada panel no queda vacia: la mano del oponente a su izquierda; a la derecha del
        // del jugador, los accesos a las reglas y al sonido
        JuegoLado mano = m.manoRival;
        assertEquals(View.VISIBLE, mano.getVisibility());
        assertTrue("dentro de la pantalla", mano.getLeft() >= borde - 1 && mano.getRight() <= w - borde + 1);
        assertTrue("columna de " + mano.getWidth() / dp + " dp de ancho", mano.getWidth() >= Math.round(JuegoMesa.LADO_MIN_DP * dp));
        int hueco = Math.round(JuegoMesa.LADO_HUECO_DP * dp);
        assertEquals("la mano del oponente, a la izquierda de su panel", el.getLeft() - hueco, mano.getRight(), 1);
        assertEquals(yo.getLeft(), mano.getLeft(), 1);
        assertTrue("a la altura de su panel", mano.getTop() >= el.getTop() && mano.getBottom() <= el.getBottom());
        for (JuegoAcceso a : m.acceso) {
            assertEquals(View.VISIBLE, a.getVisibility());
            assertTrue("a la derecha del panel del jugador, sin pisarlo", a.getLeft() >= yo.getRight());
            assertTrue("dentro de la pantalla", a.getRight() <= w);
            assertTrue("a la altura de su panel", a.getTop() >= yo.getTop() && a.getBottom() <= yo.getBottom());
        }
        // Con la mano del oponente y el tanteo fuera, los paneles no llevan su fila de marcas: dentro no se repite nada
        for (JuegoTablero t : m.panel) {
            assertTrue(t.sinFila());
            assertNull(t.rectDorso(0));
            for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) assertTrue(t.rectRonda(i).isEmpty());
        }
        // El tanteo, la mano y los botones siguen centrados y a todo el ancho
        assertEquals(w / 2f, (m.tanteo.getLeft() + m.tanteo.getRight()) / 2f, 1.5f);
        assertEquals(w / 2f, (m.cartas[0].getLeft() + m.cartas[3].getRight()) / 2f, 1.5f);
        assertEquals(w / 2f, (m.plantar.getLeft() + m.terminar.getRight()) / 2f, 1.5f);
    }

    @Test
    public void juntoAlPanelDelJugadorVanLosAccesosALasReglasYAlSonido() {
        conTablero(JuegoBanco.TABLERO_VINTAGE);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float dp = dp();
        int w = m.getWidth();
        JuegoCristal k = m.k();
        JuegoAcceso reglas = m.acceso[JuegoAcceso.REGLAS], sonido = m.acceso[JuegoAcceso.SONIDO];
        assertEquals(JuegoAcceso.REGLAS, reglas.que());
        assertEquals(JuegoAcceso.SONIDO, sonido.que());
        // Dos botones de verdad: 48 dp para el dedo, uno encima del otro, en la columna libre y centrados a la altura del panel
        int lado = Math.round(48 * dp);
        for (JuegoAcceso a : m.acceso) {
            assertEquals(View.VISIBLE, a.getVisibility());
            assertTrue("48 dp para el dedo", a.getWidth() >= lado - 1 && a.getHeight() >= lado - 1);
            assertTrue(a.isClickable() && a.isFocusable() && a.hasOnClickListeners());
            assertTrue("a la derecha del panel del jugador, sin pisarlo", a.getLeft() >= m.panel[H].getRight());
            assertTrue("dentro de la pantalla", a.getRight() <= w);
            RectF cristal = a.rectCristal();
            assertEquals("su cristal, de 40 dp", JuegoAcceso.CRISTAL_DP * dp, cristal.width(), 1f);
            assertTrue("el cristal no llega al borde de la pantalla: queda a " + (w - a.getLeft() - cristal.right) / dp + " dp",
                    w - (a.getLeft() + cristal.right) >= 8 * dp);
            assertTrue("ni se pega al panel", a.getLeft() + cristal.left >= m.panel[H].getRight() + 4 * dp);
        }
        assertEquals("en la misma vertical", reglas.getLeft(), sonido.getLeft());
        assertTrue("las reglas, arriba; el sonido, debajo, sin pisarse", reglas.getBottom() <= sonido.getTop());
        float centro = (reglas.getTop() + sonido.getBottom()) / 2f, panel = (m.panel[H].getTop() + m.panel[H].getBottom()) / 2f;
        assertEquals("centrados a la altura del panel del jugador", panel, centro, 6 * dp);
        // Dicen lo que son a un lector de pantalla
        assertEquals(app.getString(R.string.juego_reglas), reglas.getContentDescription().toString());
        assertEquals(app.getString(R.string.juego_sonido) + ". " + app.getString(R.string.juego_sonido_si), sonido.getContentDescription().toString());
        // Y se ve su dibujo: tinta sobre el cristal
        int tinta = k.tintaCarta(JuegoCristal.NEUTRA);
        for (JuegoAcceso a : m.acceso) {
            Bitmap b = foto(a);
            RectF c = a.rectCristal();
            int n = 0;
            for (int y = Math.round(c.top); y < Math.round(c.bottom); y++) for (int x = Math.round(c.left); x < Math.round(c.right); x++) if (distancia(b.getPixel(x, y), tinta) < 30) n++;
            assertTrue("el dibujo del acceso " + a.que() + " se pinta (" + n + " px)", n > 60 * dp);
        }

        // El sonido: cada toque lo cambia, se guarda, y el dibujo del altavoz lo dice (con ondas o tachado)
        assertTrue(JuegoBanco.sonido(app));
        assertTrue(sonido.encendido());
        Bitmap encendido = foto(sonido);
        sonido.performClick();
        assertFalse("apagado", JuegoBanco.sonido(app));
        assertFalse(sonido.encendido());
        assertEquals(app.getString(R.string.juego_sonido) + ". " + app.getString(R.string.juego_sonido_no), sonido.getContentDescription().toString());
        Bitmap apagado = foto(sonido);
        int cambian = 0;
        for (int y = 0; y < apagado.getHeight(); y++) for (int x = 0; x < apagado.getWidth(); x++) if (encendido.getPixel(x, y) != apagado.getPixel(x, y)) cambian++;
        assertTrue("el dibujo cambia al apagarlo (" + cambian + " px)", cambian > 20 * dp);
        sonido.performClick();
        assertTrue("y vuelve a encenderse", JuegoBanco.sonido(app) && sonido.encendido());

        // Las reglas: se abren sin perder la partida, y Atras vuelve a esta misma mesa, no al vestibulo
        JuegoPantalla juego = JuegoVistaArnes.paginador(abierta.get()).juego();
        JuegoPartida p = m.partida();
        int total = p.total(H), enMesa = p.enMesa(H), suTotal = p.total(EL);
        reglas.performClick();
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        assertNotNull("la partida sigue en curso", JuegoBanco.partidaEnCurso(app));
        assertTrue(juego.atras());
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals("Atras vuelve a la mesa", JuegoPantalla.MESA, juego.pantalla());
        assertNotNull(juego.mesa);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        JuegoPartida q = juego.mesa.partida();
        assertEquals("con la partida como estaba", total, q.total(H));
        assertEquals(enMesa, q.enMesa(H));
        assertEquals(suTotal, q.total(EL));
        assertTrue(q.esperaHumano());
        // Abiertas desde el vestibulo, las reglas vuelven al vestibulo, como siempre
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        juego.filaReglas.performClick();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());

        // La apuesta sigue en la barra, en su ficha
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(View.VISIBLE, ((View) juego.mesa.cifraApuesta.getParent()).getVisibility());
        assertEquals("25", juego.mesa.cifraApuesta.getText().toString());
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void conLosPanelesJuntosNoHayColumnasYLosPanelesLlevanSuFila() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertTrue("en la tapa los paneles van uno junto al otro", m.pareados());
        assertEquals(View.INVISIBLE, m.manoRival.getVisibility());
        // Sin columna, los accesos siguen a mano: en la tapa, a los lados de la mano (las reglas a la izquierda, el sonido a la derecha)
        for (JuegoAcceso a : m.acceso) {
            assertEquals("sin columna, los accesos van junto a la mano", View.VISIBLE, a.getVisibility());
            assertTrue("bajo los paneles, a la altura de la mano", a.getTop() >= m.panel[H].getBottom() - JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx
                    && a.getBottom() <= m.plantar.getTop() && a.getTop() < m.cartas[0].getBottom() && a.getBottom() > m.cartas[0].getTop());
        }
        assertTrue("uno a cada lado de las cartas, sin pisarlas", m.acceso[JuegoAcceso.REGLAS].getRight() <= m.cartas[0].getLeft()
                && m.acceso[JuegoAcceso.SONIDO].getLeft() >= m.cartas[3].getRight());
        for (JuegoTablero t : m.panel) assertFalse(t.sinFila());
        assertTrue("el jugador a la izquierda y el oponente a la derecha", m.panel[H].getRight() <= m.panel[EL].getLeft());
        // Sin tanteo, cada panel dice sus rondas
        assertEquals(View.INVISIBLE, m.tanteo.getVisibility());
        for (JuegoTablero t : m.panel) assertTrue(t.conRondas() && !t.rectRonda(0).isEmpty());
        // La apuesta va en la barra, en su ficha y con el signo de los creditos
        float dp = dp();
        assertEquals(View.VISIBLE, ((View) m.cifraApuesta.getParent()).getVisibility());
        assertTrue(m.cifraApuesta.creditos());
        assertEquals("25", m.cifraApuesta.getText().toString());
        assertFalse("cabe en su ficha sin encoger", m.cifraApuesta.encogida());
        int entre = JuegoMedidasArnes.enPantalla(m.abandonar).left - JuegoMedidasArnes.enPantalla(m.cifraApuesta).right;
        assertTrue("la ficha de la apuesta no toca «Abandonar»: " + entre / dp + " dp", entre >= Math.round(JuegoMesa.ABANDONAR_APARTE_DP * dp) - 1);
    }

    // ================================================================== 2) el tanteo, como van los paneles

    @Test
    public void elTanteoLlevaSusPuntosEnUnaFilaYCadaNombreDelLadoDeSuPanel() {
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7", "8,4", false);
        float dp = dp();
        JuegoTanteo t = m.tanteo;
        assertEquals(View.VISIBLE, t.getVisibility());
        assertTrue("entre los dos paneles", t.getTop() >= m.panel[EL].getBottom() - JuegoVistaArnes.paginador(abierta.get()).juego().ui.sombraPx && t.getBottom() <= m.panel[H].getTop());
        // Los puntos, en una sola fila y a los lados del centro: los del jugador a la izquierda, los del oponente a la derecha
        float cy = t.rectPunto(H, 0).centerY();
        assertEquals("la fila, a media altura", t.getHeight() / 2f, cy, 1f);
        for (int j = 0; j < 2; j++) for (int i = 0; i < JuegoTanteo.PUNTOS; i++) {
            RectF r = t.rectPunto(j, i);
            assertTrue("puntos de " + r.width() / dp + " dp: 14 o mas", r.width() >= 14 * dp);
            assertEquals("todos en la misma fila", cy, r.centerY(), 0.5f);
            if (j == H) assertTrue("los del jugador, a la izquierda del centro", r.right < t.getWidth() / 2f);
            else assertTrue("los del oponente, a la derecha", r.left > t.getWidth() / 2f);
        }
        assertEquals("los dos grupos, igual de lejos del centro", t.getWidth() / 2f - t.rectPunto(H, JuegoTanteo.PUNTOS - 1).right,
                t.rectPunto(EL, JuegoTanteo.PUNTOS - 1).left - t.getWidth() / 2f, 0.5f);
        // Los nombres salen de la fila: el del oponente, encima de sus puntos (su panel esta arriba); el del jugador, debajo de los suyos
        assertTrue(t.escalonado());
        RectF suyo = t.rectNombre(EL), mio = t.rectNombre(H);
        float grupoEl = (t.rectPunto(EL, 0).centerX() + t.rectPunto(EL, JuegoTanteo.PUNTOS - 1).centerX()) / 2f;
        float grupoYo = (t.rectPunto(H, 0).centerX() + t.rectPunto(H, JuegoTanteo.PUNTOS - 1).centerX()) / 2f;
        assertTrue("«Oponente», encima de sus puntos", suyo.bottom <= t.rectPunto(EL, 0).top - 2 * dp && suyo.top >= -0.5f);
        assertEquals("centrado con ellos", grupoEl, suyo.centerX(), 1f);
        assertTrue("«Tu», debajo de los suyos", mio.top >= t.rectPunto(H, 0).bottom + 2 * dp && mio.bottom <= t.getHeight() + 0.5f);
        assertEquals("centrado con ellos", grupoYo, mio.centerX(), 1f);
        assertTrue("y se leen: letra de " + mio.height() / dp + " dp", mio.height() >= 9 * dp && suyo.height() >= 9 * dp);
        assertTrue("dentro de la vista", suyo.left >= 0 && suyo.right <= t.getWidth() && mio.left >= 0 && mio.right <= t.getWidth());
        // Se pintan donde dicen: hay tinta en el sitio de cada nombre y no en el sitio simetrico (encima del jugador, debajo del oponente)
        Bitmap b = foto(t);
        RectF[] con = {suyo, mio};
        RectF[] sin = {new RectF(mio.left, suyo.top, mio.right, suyo.bottom), new RectF(suyo.left, mio.top, suyo.right, mio.bottom)};
        for (int n = 0; n < 2; n++) {
            int hay = 0, noHay = 0;
            for (int y = Math.max(0, Math.round(con[n].top)); y < Math.min(b.getHeight(), Math.round(con[n].bottom)); y++)
                for (int x = Math.round(con[n].left); x < Math.round(con[n].right); x++) if ((b.getPixel(x, y) >>> 24) > 128) hay++;
            for (int y = Math.max(0, Math.round(sin[n].top)); y < Math.min(b.getHeight(), Math.round(sin[n].bottom)); y++)
                for (int x = Math.round(sin[n].left); x < Math.round(sin[n].right); x++) if ((b.getPixel(x, y) >>> 24) > 128) noHay++;
            assertTrue("el nombre " + n + " se pinta en su sitio (" + hay + " px)", hay > 40);
            assertEquals("y el sitio de enfrente queda vacio", 0, noHay);
        }

        // Los puntos ganados se rellenan desde fuera hacia el centro: relleno y hueco se distinguen por la forma
        JuegoCristal k = m.k();
        t.fijar(1, 2);
        b = foto(t);
        int[] ganadas = {1, 2};
        for (int j = 0; j < 2; j++) for (int i = 0; i < JuegoTanteo.PUNTOS; i++) {
            RectF r = t.rectPunto(j, i);
            boolean lleno = distancia(b.getPixel(Math.round(r.centerX()), Math.round(r.centerY())), k.acentoTrazo) < 30;
            assertEquals("punto " + i + " del jugador " + j, i < ganadas[j], lleno);
        }
        assertTrue("el primero del jugador, el de mas a la izquierda", t.rectPunto(H, 0).left < t.rectPunto(H, 1).left);
        assertTrue("el primero del oponente, el de mas a la derecha", t.rectPunto(EL, 0).left > t.rectPunto(EL, 1).left);
    }

    @Test
    @Config(qualifiers = "es-rMX-w914dp-h411dp-land-420dpi")
    public void conLosPanelesJuntosElTanteoVaEnUnaFilaComoEllos() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertTrue(m.pareados());
        JuegoTanteo t = m.tanteo;
        assertEquals(View.VISIBLE, t.getVisibility());
        assertFalse("con los paneles uno junto al otro, los nombres van a los lados de los puntos", t.escalonado());
        assertEquals(t.rectNombre(H).centerY(), t.rectNombre(EL).centerY(), 0.5f);
        assertTrue("el jugador a la izquierda y el oponente a la derecha, como sus paneles", t.rectPunto(H, 0).right <= t.rectPunto(EL, JuegoTanteo.PUNTOS - 1).left
                && t.rectNombre(H).right <= t.rectPunto(H, 0).left && t.rectNombre(EL).left >= t.rectPunto(EL, 0).right);
        assertEquals(View.INVISIBLE, m.manoRival.getVisibility());
        // Sin columna, los accesos van dentro del panel del jugador, en su esquina de arriba a la derecha
        for (JuegoAcceso a : m.acceso) {
            assertEquals(View.VISIBLE, a.getVisibility());
            assertTrue("dentro del panel del jugador, arriba a la derecha", a.getLeft() >= m.panel[H].getLeft() + m.panel[H].getWidth() / 2 && a.getRight() <= m.panel[H].getRight()
                    && a.getTop() >= m.panel[H].getTop() && a.getBottom() <= m.panel[H].getTop() + m.panel[H].rectContador().top);
        }
    }

    // ================================================================== 3) el estado de cada uno, de un vistazo

    private static final int[] TIPOS = {JuegoTablero.TURNO, JuegoTablero.PLANTADO, JuegoTablero.VEINTE, JuegoTablero.SOBRE,
            JuegoTablero.PASADO, JuegoTablero.GANA, JuegoTablero.PIERDE, JuegoTablero.EMPATE};
    private static final String[] NOMBRES = {"turno", "plantado", "veinte", "mas de 20", "se paso", "gana", "pierde", "empate"};

    /** Pone ese estado en el panel (como lo pondria la mesa) y lo deja pintado, sin su bote de entrada. */
    private void poner(JuegoTablero t, int tipo, String texto) {
        if (tipo == JuegoTablero.TURNO) t.estado(true, false, "", JuegoTablero.SIN_MARCA, texto, 0);
        else t.estado(false, tipo == JuegoTablero.GANA, texto, tipo, "", 0);
        JuegoVistaArnes.idle();
        JuegoVistaArnes.pasar(JuegoTablero.BOTE_MARCA_MS + 60);
    }

    /** El dibujo de la pastilla como mascara: los puntos de su cuadrado que no son del color del fondo de la pastilla. */
    private static boolean[][] mascara(Bitmap b, RectF icono, int fondo, int lado) {
        boolean[][] m = new boolean[lado][lado];
        for (int y = 0; y < lado; y++) for (int x = 0; x < lado; x++) {
            int px = Math.round(icono.left + (x + 0.5f) * icono.width() / lado), py = Math.round(icono.top + (y + 0.5f) * icono.height() / lado);
            m[y][x] = distancia(b.getPixel(px, py), fondo) > 60;
        }
        return m;
    }

    @Test
    public void cadaEstadoSeDistinguePorSuColorSuDibujoYSuTexto() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float dp = dp();
        JuegoCristal k = m.k();
        JuegoTablero t = m.panel[EL];
        t.mover(false);                                  // con el liquido parado pinta directamente
        String[] textos = {app.getString(R.string.juego_turno_rival), app.getString(R.string.juego_marca_plantado), app.getString(R.string.juego_marca_veinte),
                app.getString(R.string.juego_marca_sobre), app.getString(R.string.juego_marca_pasado), app.getString(R.string.juego_marca_gana),
                app.getString(R.string.juego_marca_pierde), app.getString(R.string.juego_marca_empate)};
        int lado = 24;
        int[] fondo = new int[TIPOS.length];
        boolean[][][] dibujo = new boolean[TIPOS.length][][];
        RectF primera = null;
        for (int n = 0; n < TIPOS.length; n++) {
            poner(t, TIPOS[n], textos[n]);
            assertEquals(NOMBRES[n], TIPOS[n], t.estadoTipo());
            assertEquals(textos[n], t.estadoTexto());
            RectF r = t.rectEstado(), icono = t.rectIconoEstado();
            assertNotNull(NOMBRES[n] + ": lleva su pastilla", r);
            // Siempre en el mismo sitio y del mismo alto: a la derecha del contador, contra el borde de su cabecera
            if (primera == null) primera = r;
            assertEquals(NOMBRES[n] + ": siempre en el mismo sitio", primera.right, r.right, 0.5f);
            assertEquals(primera.top, r.top, 0.5f);
            assertEquals(primera.height(), r.height(), 0.5f);
            assertTrue(NOMBRES[n] + ": grande, de " + r.height() / dp + " dp de alto", r.height() >= 26 * dp);
            assertTrue(NOMBRES[n] + ": en su mitad de informacion", t.rectInfo().contains(r) && r.left >= t.rectContador().right);
            assertTrue(NOMBRES[n] + ": su dibujo va dentro, antes del texto", r.contains(icono) && icono.width() >= 9 * dp && icono.centerX() < r.centerX());
            Bitmap b = foto(t);
            // El color del relleno, entre el borde y el dibujo
            fondo[n] = b.getPixel(Math.round(r.left + r.height() * 0.24f), Math.round(r.centerY()));
            dibujo[n] = mascara(b, icono, fondo[n], lado);
            int puntos = 0;
            for (boolean[] fila : dibujo[n]) for (boolean p : fila) if (p) puntos++;
            assertTrue(NOMBRES[n] + ": su dibujo se pinta (" + puntos + " de " + lado * lado + ")", puntos >= lado * lado * 0.12 && puntos <= lado * lado * 0.95);
        }
        // Los rellenos: ganar y el 20, del color de ganar; perder y pasarse, del de aviso; mas de 20, sin relleno (solo su aro)
        int iT = 0, iPl = 1, iV = 2, iS = 3, iPa = 4, iG = 5, iPi = 6, iE = 7;
        assertTrue("gana: relleno del color de ganar", distancia(fondo[iG], k.bienLleno) < 12);
        assertTrue("20 justos: tambien", distancia(fondo[iV], k.bienLleno) < 12);
        assertTrue("pierde: relleno del color de aviso", distancia(fondo[iPi], k.malLleno) < 12);
        assertTrue("se paso: tambien", distancia(fondo[iPa], k.malLleno) < 12);
        assertTrue("mas de 20, que aun tiene arreglo: sin relleno", distancia(fondo[iS], k.malLleno) > 60 && distancia(fondo[iS], k.bienLleno) > 60);
        // Turno, plantado, ganar y perder no se confunden por el color...
        int[] cuatro = {iT, iPl, iG, iPi};
        for (int a = 0; a < cuatro.length; a++) for (int c = a + 1; c < cuatro.length; c++) {
            assertTrue(NOMBRES[cuatro[a]] + " y " + NOMBRES[cuatro[c]] + ": colores distintos (" + f(distancia(fondo[cuatro[a]], fondo[cuatro[c]])) + ")",
                    distancia(fondo[cuatro[a]], fondo[cuatro[c]]) > 50);
        }
        // ... ni, sin ver los colores, por el dibujo: cada estado tiene el suyo (pasarse y perder comparten el aspa: los dos son perder la ronda)
        for (int a = 0; a < TIPOS.length; a++) for (int c = a + 1; c < TIPOS.length; c++) {
            int distintos = 0;
            for (int y = 0; y < lado; y++) for (int x = 0; x < lado; x++) if (dibujo[a][y][x] != dibujo[c][y][x]) distintos++;
            if ((a == iPa && c == iPi)) assertTrue("pasarse y perder, la misma aspa", distintos < lado * lado * 0.05);
            else assertTrue(NOMBRES[a] + " y " + NOMBRES[c] + ": dibujos distintos (" + distintos + " puntos de " + lado * lado + ")", distintos >= lado * lado * 0.10);
        }
        // Y los textos son todos distintos
        for (int a = 0; a < textos.length; a++) for (int c = a + 1; c < textos.length; c++) assertFalse(textos[a].equals(textos[c]));
        // El anillo del panel acompana: gana, del color de ganar; pierde o se pasa, del de aviso
        poner(t, JuegoTablero.GANA, textos[iG]);
        int[] aro = new int[3];
        int[] tipos = {JuegoTablero.GANA, JuegoTablero.PIERDE, JuegoTablero.PLANTADO};
        for (int n = 0; n < tipos.length; n++) {
            poner(t, tipos[n], "x");
            Bitmap b = foto(t);
            aro[n] = b.getPixel(Math.round(1.5f * dp), t.getHeight() / 2);
        }
        assertTrue("el panel de quien gana lleva su anillo del color de ganar", distancia(aro[0], k.bien) < 40);
        assertTrue("el de quien pierde, del color de aviso", distancia(aro[1], k.mal) < 40);
        assertTrue("y el de quien solo esta plantado no lleva anillo", distancia(aro[2], k.bien) > 40 && distancia(aro[2], k.mal) > 40);
    }

    private static RectF letra(RectF pastilla, RectF icono) {
        float alto = pastilla.height();
        return new RectF(icono.left, pastilla.centerY() - alto * 0.24f, pastilla.right - alto * 0.42f, pastilla.centerY() + alto * 0.24f);
    }

    @Test
    public void lasPastillasDeEstadoSeLeenEnLosOchoTemasYEnLosTresIdiomas() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            limpiar();
            JuegoMesa m = mesa(tema.id);
            JuegoCristal k = m.k();
            // Las tintas, contra su relleno: 4,5:1 por la cuenta
            if (AppPalette.contrast(k.sobreBien, k.bienLleno) < 4.5) fallos.add(tema.id + ": lo escrito sobre el color de ganar, " + f(AppPalette.contrast(k.sobreBien, k.bienLleno)) + ":1");
            if (AppPalette.contrast(k.sobreMal, k.malLleno) < 4.5) fallos.add(tema.id + ": lo escrito sobre el color de aviso, " + f(AppPalette.contrast(k.sobreMal, k.malLleno)) + ":1");
            // ... y sobre los pixeles, en los dos paneles (el que tiene el turno y el que no llevan cristal distinto)
            String[] textos = {app.getString(R.string.juego_turno_tu), app.getString(R.string.juego_marca_plantado), app.getString(R.string.juego_marca_veinte),
                    app.getString(R.string.juego_marca_sobre), app.getString(R.string.juego_marca_pasado_tu), app.getString(R.string.juego_marca_gana_tu),
                    app.getString(R.string.juego_marca_pierde_tu), app.getString(R.string.juego_marca_empate)};
            for (int j = 0; j < 2; j++) {
                JuegoTablero t = m.panel[j];
                for (int n = 0; n < TIPOS.length; n++) {
                    poner(t, TIPOS[n], textos[n]);
                    RectF r = t.rectEstado();
                    assertNotNull(r);
                    double c = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(abierta.get()), JuegoMedidasArnes.enPantalla(t, letra(r, t.rectIconoEstado()))).contraste;
                    if (c < 4.5) fallos.add(tema.id + ", panel " + j + ", " + NOMBRES[n] + ": " + f(c) + ":1");
                }
            }
        }
        assertTrue("las pastillas de estado se leen a 4,5:1 (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());

        // En los tres idiomas cada texto cabe en su pastilla sin encoger de mas y sin salirse de su mitad
        String[] idiomas = {"es-rMX", "en-rUS", "de-rDE"};
        int[] marcas = {R.string.juego_marca_plantado, R.string.juego_marca_veinte, R.string.juego_marca_sobre, R.string.juego_marca_pasado_tu, R.string.juego_marca_pasado,
                R.string.juego_marca_gana_tu, R.string.juego_marca_gana, R.string.juego_marca_pierde_tu, R.string.juego_marca_pierde, R.string.juego_marca_empate};
        for (String idioma : idiomas) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idioma + "-w411dp-h914dp-port-420dpi");
            JuegoMesa m = mesa(Themes.NOCHE.id);
            for (JuegoTablero t : m.panel) for (int id : marcas) {
                String s = app.getString(id);
                poner(t, JuegoTablero.PLANTADO, s);
                RectF r = t.rectEstado(), info = t.rectInfo();
                assertTrue(idioma + " «" + s + "»: la pastilla cabe en su mitad", r.left >= info.left - 0.5f && r.right <= info.right + 0.5f);
                assertTrue(idioma + " «" + s + "»: no pisa el contador", r.left >= t.rectContador().right);
            }
        }
    }

    @Test
    public void alAcabarLaRondaUnoGanaYElOtroPierdeYLoDiceCadaPanel() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        // Durante la ronda: el jugador tiene el turno y el oponente aun no ha hecho nada
        assertEquals(JuegoTablero.TURNO, m.panel[H].estadoTipo());
        assertEquals(app.getString(R.string.juego_turno_tu), m.panel[H].estadoTexto());
        assertEquals(JuegoTablero.SIN_MARCA, m.panel[EL].estadoTipo());
        assertNull(m.panel[EL].rectEstado());
        // 7 + 4 + 6 + 3 = 20; el oponente se planta con 17
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertEquals("el oponente, plantado", JuegoTablero.PLANTADO, m.panel[EL].estadoTipo());
        m.cartas[0].performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.cartelVisible());
        assertEquals(JuegoTablero.GANA, m.panel[H].estadoTipo());
        assertEquals("Ganaste", m.panel[H].estadoTexto());
        assertTrue(m.panel[H].ganador());
        assertEquals(JuegoTablero.PIERDE, m.panel[EL].estadoTipo());
        assertEquals("Perdió", m.panel[EL].estadoTexto());
        assertEquals("y el cartel lo dice con las mismas palabras", "Ganaste la ronda", m.cartelTitulo.getText().toString());
        // Nadie tiene ya el turno
        assertEquals("", m.panel[H].turno());
        assertEquals("", m.panel[EL].turno());
    }

    @Test
    public void quienSePasaLoLlevaEscritoYSiEmpatanLoDicenLosDos() {
        // El jugador con 23 y el turno: mas de 20, aun con arreglo (tiene un -2 en la mano)
        JuegoMesa m = estado(Themes.NOCHE.id, H, "9,7,7", "8,4,5", false);
        assertEquals(JuegoTablero.SOBRE, m.panel[H].estadoTipo());
        assertEquals(app.getString(R.string.juego_marca_sobre), m.panel[H].estadoTexto());
        // Termina el turno sin arreglarlo: se paso, y el oponente gana la ronda
        m.terminar.performClick();
        JuegoVistaArnes.hastaJugador(m);
        assertTrue(m.cartelVisible());
        assertEquals(JuegoTablero.PASADO, m.panel[H].estadoTipo());
        assertEquals(app.getString(R.string.juego_marca_pasado_tu), m.panel[H].estadoTexto());
        assertEquals(JuegoTablero.GANA, m.panel[EL].estadoTipo());
        assertEquals("Ganó", m.panel[EL].estadoTexto());

        // Empate: los dos plantados con lo mismo
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "9,8", true);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,7", true);
        assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_RONDA, H, false, 1, JuegoPartida.NADIE, h, r));
        m = mesaGuardada(Themes.NOCHE.id);
        assertTrue(m.cartelVisible());
        for (JuegoTablero t : m.panel) {
            assertEquals(JuegoTablero.EMPATE, t.estadoTipo());
            assertEquals("Empate", t.estadoTexto());
            assertFalse(t.ganador());
        }
    }

    // ================================================================== 4) el signo de los creditos

    @Test
    public void laApuestaYLosSaldosLlevanElSignoDeLosCreditosQueEsElDelTeclado() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        float dp = dp();
        // En la mesa: la apuesta lo lleva; la ronda, que no es dinero, no
        assertEquals('$', JuegoCristal.CREDITOS);
        assertTrue(m.cifraApuesta.creditos());
        assertFalse(m.cifraRonda.creditos());
        assertEquals("lo que se lee sigue siendo el numero", "25", m.cifraApuesta.getText().toString());
        assertEquals(View.VISIBLE, ((View) m.cifraApuesta.getParent()).getVisibility());
        assertFalse("y cabe en su ficha sin encoger", m.cifraApuesta.encogida());

        // El signo es el glifo de la tecla "$" del teclado, ni mas ni menos: ocupa su sitio delante y el numero se dibuja igual
        assertTrue("el teclado tiene su glifo", Glyphs.has("$"));
        JuegoUi ui = JuegoVistaArnes.paginador(abierta.get()).juego().ui;
        JuegoCristal k = ui.k;
        float alto = 20 * dp;
        float sin = k.anchoNumero("25", alto), con = k.anchoNumero(JuegoCristal.CREDITOS + "25", alto);
        assertTrue("el signo y su aire miden " + (con - sin) / alto + " veces el alto de la cifra", con - sin >= alto * 0.9f && con - sin <= alto * 1.4f);
        int w = (int) Math.ceil(con) + 8, h = (int) Math.ceil(alto * 1.4f);
        Bitmap a = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), g = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        k.numero(new Canvas(a), "25", 4 + (con - sin), h / 2f, alto, 0xFFFFFFFF);
        k.numero(new Canvas(b), JuegoCristal.CREDITOS + "25", 4, h / 2f, alto, 0xFFFFFFFF);
        // El glifo del teclado, pintado directamente con la misma caja de letra que las cifras (7,7 de alto visible, 2,3 por encima)
        float u = alto / 7.7f;
        android.graphics.Paint blanco = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        blanco.setColor(0xFFFFFFFF);
        Glyphs.draw(new Canvas(g), "$", 4, h / 2f - alto / 2f - 2.3f * u, 10f * u, blanco);
        int signo = 0, distintos = 0, noEsElGlifo = 0, corte = Math.round(4 + (con - sin) - alto * 0.04f);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (x < corte) {
                if ((b.getPixel(x, y) >>> 24) > 128) signo++;
                if (Math.abs((b.getPixel(x, y) >>> 24) - (g.getPixel(x, y) >>> 24)) > 40) noEsElGlifo++;
                assertEquals("sin signo, delante del numero no hay nada", 0, a.getPixel(x, y) >>> 24);
            } else if (a.getPixel(x, y) != b.getPixel(x, y)) distintos++;
        }
        assertTrue("el signo se pinta delante (" + signo + " px)", signo >= alto * alto * 0.12f);
        assertTrue("y es el glifo «$» del teclado (" + noEsElGlifo + " px distintos)", noEsElGlifo <= 2);
        assertTrue("y el numero, detras, es el mismo (" + distintos + " px distintos)", distintos <= 2);
        // Del alto de las cifras
        int arriba = h, abajo = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < corte; x++) if ((b.getPixel(x, y) >>> 24) > 128) {
            arriba = Math.min(arriba, y);
            abajo = Math.max(abajo, y);
        }
        assertEquals("del alto de las cifras", alto, abajo - arriba + 1, 2f);

        // En el vestibulo y en la tienda, el saldo tambien; lo que se lee no cambia
        cerrar();
        JuegoBanco.borrarTodo(app);
        MainActivity act = abrir(Themes.NOCHE.id);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(act);
        assertTrue(juego.saldo.creditos());
        assertEquals("100", juego.saldo.getText().toString());
        assertFalse("las partidas ganadas no son dinero", juego.cifraGanadas.creditos());
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(act);
        assertTrue(juego.tienda.saldo.creditos());
        assertEquals("100", juego.tienda.saldo.getText().toString());
        assertTrue("y los precios de la hoja de compra", juego.tienda.hojaPrecio.creditos() && juego.tienda.hojaQueda.creditos());
        assertFalse("pero no cuantas tienes", juego.tienda.hojaTienes.creditos());
    }
}
