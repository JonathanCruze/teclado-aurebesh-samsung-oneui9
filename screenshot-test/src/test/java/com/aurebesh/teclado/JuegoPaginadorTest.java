package com.aurebesh.teclado;

import android.app.Application;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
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
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * El paginador de dos paginas de la app (la principal y el juego) y su marcador. Arrastrar hacia la izquierda desde
 * la principal pasa al juego y el contenido sigue al dedo; un arrastre corto y lento vuelve a su sitio; uno vertical
 * sigue siendo de la lista; con una pagina de ajustes abierta, sobre el teclado de prueba o sobre un control
 * horizontal no se arrastra. Atras desde el juego vuelve a la principal y, en la principal, todo sigue con su orden
 * de siempre. El marcador existe, mide lo que debe, se puede tocar y deja de llamar la atencion tras la primera
 * visita. El juego no se crea hasta que hace falta y la pagina en la que se esta sobrevive al giro.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoPaginadorTest {

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
    }

    @After
    public void tearDown() {
        ShadowChoreographer.setPaused(false);
    }

    private static MainActivity abrir() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private static View campo(MainActivity a, String nombre) throws Exception {
        Field f = MainActivity.class.getDeclaredField(nombre);
        f.setAccessible(true);
        return (View) f.get(a);
    }

    /** Arrastre horizontal rapido sobre la lista (a un tercio del alto, lejos del teclado de prueba). */
    private static void deslizar(JuegoPaginador pg, float desde, float hasta) {
        float y = pg.getHeight() * 0.3f;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * desde, y, pg.getWidth() * hasta, y, 12, 160);
    }

    // ------------------------------------------------------------------ enganche

    @Test
    public void elContenidoDeLaVentanaEsLaPaginaUnoYSigueIntacto() throws Exception {
        MainActivity a = abrir();
        FrameLayout contenido = (FrameLayout) a.findViewById(android.R.id.content);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        assertSame("el paginador envuelve al contenido de la ventana", pg, contenido.getParent());
        assertSame(contenido, pg.getChildAt(0));
        assertTrue("la principal sigue siendo el primer hijo del contenido", contenido.getChildAt(0) instanceof ScrollView);
        assertSame("el panel del teclado de prueba sigue colgando del contenido", contenido, campo(a, "previewPanel").getParent());
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull("el juego no se crea al arrancar la app", pg.juego());
        assertEquals(pg.getWidth(), contenido.getWidth());
        assertEquals(pg.getHeight(), contenido.getHeight());
        assertEquals(0f, contenido.getTranslationX(), 0f);
        assertNotNull("el campo del panel conserva el foco tras cambiar de padre", contenido.findFocus());
    }

    // ------------------------------------------------------------------ gesto

    @Test
    public void arrastrarALaIzquierdaPasaAlJuego() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        deslizar(pg, 0.85f, 0.2f);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals(1f, pg.posicion(), 0f);
        assertNotNull(pg.juego());
        assertEquals(View.VISIBLE, pg.juego().getVisibility());
        assertEquals("el juego queda en su sitio", 0f, pg.juego().getTranslationX(), 0.5f);
        assertEquals("y la principal, fuera por la izquierda", -pg.getWidth(), a.findViewById(android.R.id.content).getTranslationX(), 0.5f);
        assertEquals(JuegoPantalla.VESTIBULO, pg.juego().pantalla());
        assertTrue(Prefs.ui(app).getBoolean(JuegoPaginador.UI_VISTO, false));
    }

    @Test
    public void elContenidoSigueAlDedoMientrasSeArrastra() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        int w = pg.getWidth();
        float y = pg.getHeight() * 0.3f;
        long t0 = android.os.SystemClock.uptimeMillis();
        JuegoVistaArnes.enviar(pg, android.view.MotionEvent.ACTION_DOWN, t0, t0, w * 0.9f, y);
        JuegoVistaArnes.enviar(pg, android.view.MotionEvent.ACTION_MOVE, t0, t0 + 20, w * 0.8f, y);   // aqui se decide: ya es un arrastre
        assertNotNull("el juego se crea al empezar a arrastrar", pg.juego());
        float base = pg.posicion();
        JuegoVistaArnes.enviar(pg, android.view.MotionEvent.ACTION_MOVE, t0, t0 + 40, w * 0.6f, y);
        assertEquals("un quinto de ancho de dedo, un quinto de pagina", base + 0.2f, pg.posicion(), 0.01f);
        assertEquals(-pg.posicion() * w, a.findViewById(android.R.id.content).getTranslationX(), 1f);
        assertEquals((1f - pg.posicion()) * w, pg.juego().getTranslationX(), 1f);
        JuegoVistaArnes.enviar(pg, android.view.MotionEvent.ACTION_MOVE, t0, t0 + 60, w * 0.7f, y);
        assertEquals("y vuelve con el dedo", base + 0.1f, pg.posicion(), 0.01f);
        JuegoVistaArnes.enviar(pg, android.view.MotionEvent.ACTION_CANCEL, t0, t0 + 80, w * 0.7f, y);
        JuegoVistaArnes.idle();
        assertEquals("un gesto cancelado deja la pagina donde estaba", JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
    }

    @Test
    public void unArrastreCortoYLentoVuelveASuSitioYUnoLargoPasaAunqueSeaLento() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        float y = pg.getHeight() * 0.3f;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.8f, y, pg.getWidth() * 0.6f, y, 20, 1500);
        assertEquals("menos de un tercio y sin velocidad: se queda", JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.9f, y, pg.getWidth() * 0.4f, y, 30, 3000);
        assertEquals("mas de un tercio del ancho: pasa", JuegoPaginador.JUEGO, pg.pagina());
        // De vuelta: hacia la derecha desde el juego
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.2f, y, pg.getWidth() * 0.9f, y, 12, 160);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertEquals(View.INVISIBLE, pg.juego().getVisibility());
    }

    @Test
    public void haciaLaDerechaDesdeLaPrincipalNoHayNada() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        deslizar(pg, 0.2f, 0.85f);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull(pg.juego());
    }

    @Test
    public void unArrastreVerticalSigueSiendoDeLaLista() throws Exception {
        MainActivity a = abrir();
        a.setPanelOpen(false);                           // mas lista a la vista
        JuegoVistaArnes.disponer(a);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        ScrollView lista = (ScrollView) campo(a, "scroll");
        assertEquals(0, lista.getScrollY());
        float x = pg.getWidth() * 0.5f;
        JuegoVistaArnes.arrastrar(pg, x, pg.getHeight() * 0.6f, x + pg.getWidth() * 0.1f, pg.getHeight() * 0.2f, 12, 200);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull("ni siquiera se crea el juego", pg.juego());
        assertTrue("la lista se ha desplazado", lista.getScrollY() > 0);
        // En diagonal (tanto de vertical como de horizontal) tampoco
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.8f, pg.getHeight() * 0.6f, pg.getWidth() * 0.4f, pg.getHeight() * 0.3f, 12, 200);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertNull(pg.juego());
    }

    @Test
    public void conUnaPaginaDeAjustesAbiertaNoSeArrastraYElMarcadorSeEsconde() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        assertEquals(View.VISIBLE, pg.marcador().getVisibility());
        SettingsTest.openCategory(a, R.string.nav_cat_style, MainActivity.PAGE_STYLE);
        JuegoVistaArnes.pasar(400);
        JuegoVistaArnes.disponer(a);
        assertEquals("con una pagina abierta no hay marcador", View.GONE, pg.marcador().getVisibility());
        deslizar(pg, 0.85f, 0.2f);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull(pg.juego());
        assertEquals(MainActivity.PAGE_STYLE, a.openPageKey());
        a.closePage(false);
        JuegoVistaArnes.disponer(a);
        assertEquals("de vuelta en la lista, el marcador vuelve", View.VISIBLE, pg.marcador().getVisibility());
        deslizar(pg, 0.85f, 0.2f);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
    }

    @Test
    public void sobreElTecladoDePruebaLosDeslizamientosSonDelTeclado() throws Exception {
        MainActivity a = abrir();
        a.setPanelOpen(true);
        JuegoVistaArnes.disponer(a);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        View panel = campo(a, "previewPanel");
        View teclado = campo(a, "preview");
        int[] pos = new int[2], mio = new int[2];
        pg.getLocationInWindow(mio);
        // Sobre las teclas
        teclado.getLocationInWindow(pos);
        float y = pos[1] - mio[1] + teclado.getHeight() * 0.5f;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull(pg.juego());
        // Sobre el asa del panel (el campo donde se ve lo escrito)
        panel.getLocationInWindow(pos);
        y = pos[1] - mio[1] + 20;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertNull(pg.juego());
        // Justo encima del panel, sobre la lista, si
        y = pos[1] - mio[1] - 40;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
    }

    @Test
    public void sobreUnControlHorizontalNoSeArrastraLaPagina() throws Exception {
        MainActivity a = abrir();
        a.setPanelOpen(false);
        // Un deslizador en lo alto de la lista principal (los de la app viven en las paginas de ajustes, donde ya no se arrastra)
        android.widget.LinearLayout columna = (android.widget.LinearLayout) campo(a, "homeColumn");
        android.widget.SeekBar barra = new android.widget.SeekBar(a);
        barra.setMax(100);
        float dp = a.getResources().getDisplayMetrics().density;
        columna.addView(barra, 0, new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, Math.round(48 * dp)));
        JuegoVistaArnes.disponer(a);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        int[] pos = new int[2], mio = new int[2];
        barra.getLocationInWindow(pos);
        pg.getLocationInWindow(mio);
        float y = pos[1] - mio[1] + barra.getHeight() / 2f;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
        assertEquals("el gesto es del deslizador", JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(0f, pg.posicion(), 0f);
        assertNull(pg.juego());
        // Un poco mas abajo, fuera del deslizador, si
        y = pos[1] - mio[1] + barra.getHeight() + 30 * dp;
        JuegoVistaArnes.arrastrar(pg, pg.getWidth() * 0.85f, y, pg.getWidth() * 0.2f, y, 12, 160);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
    }

    // ------------------------------------------------------------------ atras

    @Test
    public void atrasEnElJuegoVuelveALaPrincipalYAlliSigueElOrdenDeSiempre() {
        MainActivity a = abrir();
        a.setPanelOpen(true);
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.REGLAS);
        a.onBackPressed();
        JuegoVistaArnes.idle();
        assertEquals("primero, lo que el juego tenga abierto", JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        a.onBackPressed();
        JuegoVistaArnes.idle();
        assertEquals("despues, a la pagina principal", JuegoPaginador.PRINCIPAL, pg.pagina());
        assertFalse(a.isFinishing());
        assertTrue("el panel del teclado no se ha tocado", a.isPanelOpen());
        a.onBackPressed();
        assertFalse("en la principal, el primer Atras recoge el teclado de prueba", a.isPanelOpen());
        assertFalse(a.isFinishing());
        a.onBackPressed();
        assertTrue("y el siguiente sale", a.isFinishing());
    }

    // ------------------------------------------------------------------ marcador

    @Test
    public void elMarcadorExisteSePuedeTocarYDiceADondeLleva() {
        MainActivity a = abrir();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoMarcador m = pg.marcador();
        float dp = a.getResources().getDisplayMetrics().density;
        assertEquals(View.VISIBLE, m.getVisibility());
        assertTrue("48 dp de alto como minimo", m.getHeight() >= Math.round(48 * dp));
        assertTrue("y de ancho", m.getWidth() >= Math.round(48 * dp));
        assertTrue("arriba, en la zona de la cabecera", m.getBottom() <= Math.round(72 * dp));
        assertTrue("pegado a la derecha", m.getRight() > pg.getWidth() - Math.round(24 * dp) && m.getRight() <= pg.getWidth());
        assertTrue(m.isClickable());
        String nombre = a.getString(R.string.juego_nombre);
        assertEquals(a.getString(R.string.juego_marcador_ir, nombre), m.getContentDescription().toString());
        assertTrue("el segundo punto avisa de que hay algo", m.avisando());

        m.performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals(a.getString(R.string.juego_marcador_volver), m.getContentDescription().toString());
        assertEquals("en el juego, el mismo marcador", View.VISIBLE, m.getVisibility());
        assertFalse("tras la primera visita ya no avisa", m.avisando());
        assertFalse(m.latiendo());
        assertEquals(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                a.findViewById(android.R.id.content).getImportantForAccessibility());

        m.performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        assertEquals(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, a.findViewById(android.R.id.content).getImportantForAccessibility());
        assertFalse(m.avisando());

        // Otra apertura de la app: el juego ya se visito, el marcador queda quieto
        MainActivity b = abrir();
        assertFalse(JuegoVistaArnes.paginador(b).marcador().avisando());
        JuegoVistaArnes.pasar(JuegoMarcador.ESPERA_MS + 200);
        assertFalse(JuegoVistaArnes.paginador(b).marcador().latiendo());
    }

    @Test
    public void elMarcadorLateAlAbrirLaAppYSeParaAlEntrarAlJuego() {
        ShadowChoreographer.setPaused(true);             // fotograma a fotograma: si no, Robolectric acaba la animacion de golpe
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        JuegoMarcador m = pg.marcador();
        assertTrue(m.avisando());
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
        assertTrue("al poco de abrir, el segundo punto late", m.latiendo());
        pg.irA(JuegoPaginador.JUEGO, false);
        assertFalse(m.latiendo());
        assertFalse(m.avisando());
    }

    @Test
    public void lasLlamadasDelMarcadorSeAcabanSolas() {
        MainActivity a = abrir();
        JuegoMarcador m = JuegoVistaArnes.paginador(a).marcador();
        JuegoVistaArnes.pasar(JuegoMarcador.ESPERA_MS + 100);   // arranca y, sin pausa, Robolectric la lleva hasta el final
        assertFalse("ocho llamadas y se queda quieto", m.latiendo());
        assertTrue("pero el punto sigue marcado hasta que se visite el juego", m.avisando());
    }

    @Test
    public void trasVariasAperturasSinEntrarElMarcadorDejaDeMoverse() {
        ShadowChoreographer.setPaused(true);
        for (int i = 0; i < JuegoPaginador.AVISOS_MAX; i++) {
            ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
            JuegoMarcador m = JuegoVistaArnes.paginador(c.get()).marcador();
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
            assertTrue("apertura " + (i + 1), m.latiendo());
            c.pause().stop().destroy();
        }
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoMarcador m = JuegoVistaArnes.paginador(a).marcador();
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
        assertFalse("a la sexta ya no se mueve", m.latiendo());
        assertTrue("aunque sigue marcado", m.avisando());
    }

    @Test
    public void conLasAnimacionesApagadasNoHayPing() throws Exception {
        escalaDeAnimaciones(0f);                         // lo que hace "quitar animaciones" en los ajustes del telefono
        try {
            ShadowChoreographer.setPaused(true);
            MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            JuegoPaginador pg = JuegoVistaArnes.paginador(a);
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(JuegoMarcador.ESPERA_MS + 600));
            assertTrue(pg.marcador().avisando());
            assertFalse("quitar animaciones: ni bote ni anillo", pg.marcador().latiendo());
            pg.marcador().performClick();
            assertEquals("y el cambio de pagina es inmediato", JuegoPaginador.JUEGO, pg.pagina());
        } finally {
            escalaDeAnimaciones(1f);
        }
    }

    private static void escalaDeAnimaciones(float escala) throws Exception {
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
    }

    // ------------------------------------------------------------------ estado

    @Test
    public void laPaginaYLoQueElJuegoTieneAbiertoSobrevivenAlGiro() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.TIENDA);
        Bundle estado = new Bundle();
        c.saveInstanceState(estado);
        assertEquals(JuegoPaginador.JUEGO, estado.getInt(JuegoPaginador.ESTADO_PAGINA));
        c.pause().stop().destroy();

        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup(estado).get();
        JuegoVistaArnes.disponer(b);
        JuegoPaginador pg = JuegoVistaArnes.paginador(b);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals(1f, pg.posicion(), 0f);
        assertNotNull(pg.juego());
        assertEquals(JuegoPantalla.TIENDA, pg.juego().pantalla());
        assertEquals(-pg.getWidth(), b.findViewById(android.R.id.content).getTranslationX(), 0.5f);
        b.onBackPressed();
        assertEquals(JuegoPantalla.VESTIBULO, pg.juego().pantalla());

        // En la principal, el estado guardado no crea el juego
        Bundle otro = new Bundle();
        MainActivity d = Robolectric.buildActivity(MainActivity.class).setup().get();
        d.onSaveInstanceState(otro);
        assertEquals(JuegoPaginador.PRINCIPAL, otro.getInt(JuegoPaginador.ESTADO_PAGINA));
        MainActivity e = Robolectric.buildActivity(MainActivity.class).setup(otro).get();
        assertEquals(JuegoPaginador.PRINCIPAL, JuegoVistaArnes.paginador(e).pagina());
        assertNull(JuegoVistaArnes.paginador(e).juego());
    }

    @Test
    public void todoLoPulsableDelVestibuloMideAlMenos48dpYTieneNombre() {
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        float dp = a.getResources().getDisplayMetrics().density;
        int n = 0;
        for (View v : JuegoVistaArnes.todas(juego)) {
            if (!v.isClickable() || v == juego || !JuegoVistaArnes.visible(v)) continue;
            n++;
            String quien = v.getClass().getSimpleName() + " " + v.getContentDescription();
            assertTrue(quien + ": alto " + v.getHeight(), v.getHeight() >= Math.round(48 * dp) - 1);
            assertTrue(quien + ": ancho " + v.getWidth(), v.getWidth() >= Math.round(48 * dp) - 1);
            boolean nombre = v.getContentDescription() != null
                    || (v instanceof android.widget.TextView && ((android.widget.TextView) v).getText().length() > 0);
            assertTrue(quien + ": sin nombre para lectores de pantalla", nombre);
        }
        assertTrue("fichas, jugar y tres enlaces", n >= 9);
        assertTrue(juego.getParent() instanceof ViewGroup);
    }
}
