package com.aurebesh.teclado;

import android.app.Application;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Parcel;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Lo que tiene que aguantar una partida (y lo de alrededor) cuando la pantalla cambia: rehaciendo la actividad, como al
 * girar, o cambiando de tamano en el sitio, como al desplegar o al mover el divisor de la pantalla partida. Y los avisos y
 * la pista en los temas claros.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoPartidas32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    /** Los tableros van de 0 a 2; este cuarto caso es el modo zen. */
    private static final int MODO_ZEN = 3;
    private static final String FLIP = "w411dp-h960dp-port", TAPA = "w360dp-h400dp-port", GIRO = "w914dp-h411dp-land", CERRADO = "w360dp-h780dp-port",
            FOLD = "w750dp-h832dp-port", TERCIOS = "w500dp-h832dp-port", VENTANA = "w360dp-h700dp-port";
    private static final boolean REHACER = true, EN_EL_SITIO = false;
    private static final Themes.Theme[] CLAROS = {Themes.ESTELAR, Themes.ARENA, Themes.SANTUARIO};

    private Application app;
    private ActivityController<MainActivity> ctl;
    private String tema = Themes.NOCHE.id;
    private final List<String> mal = new ArrayList<>();

    @Before
    public void preparar() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
    }

    @After
    public void recoger() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        ShadowChoreographer.setPaused(false);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(1));
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().commit();
        Prefs.ui(app).edit().clear().commit();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
    }

    private void cerrar() {
        if (ctl != null) ctl.pause().stop().destroy();
        ctl = null;
    }

    private SharedPreferences banco() { return app.getSharedPreferences(JuegoBanco.ARCHIVO, 0); }

    private void conTablero(int t) {
        if (t == MODO_ZEN) JuegoBanco.ponerChill(app, true);
        else banco().edit().putInt("tableros", 6).putInt("tablero", t).commit();
    }

    private MainActivity act() { return ctl.get(); }
    private JuegoPaginador paginas() { return JuegoVistaArnes.paginador(act()); }
    private JuegoPantalla juego() { return paginas().juego(); }
    private JuegoMesa mesa() { return juego().mesa; }
    private static void pasar(long ms) { ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(ms)); }
    private void disponer() { JuegoVistaArnes.disponer(act()); }

    private void abrir(String q) {
        cerrar();
        RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
        Prefs.get(app).edit().putString(Prefs.THEME, tema).commit();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        disponer();
    }

    private void abrirJuego(String q) {
        abrir(q);
        paginas().irA(JuegoPaginador.JUEGO, false);
        disponer();
    }

    /** La pantalla pasa a medir eso: rehaciendo la actividad (con su estado por un Parcel, como el sistema) o en el sitio. */
    private void cambiar(String q, boolean rehacer) {
        if (!rehacer) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
            Configuration cfg = new Configuration(app.getResources().getConfiguration());
            act().getResources().updateConfiguration(cfg, app.getResources().getDisplayMetrics());
            act().onConfigurationChanged(cfg);
            View raiz = act().getWindow().getDecorView();
            raiz.dispatchConfigurationChanged(cfg);
            act().getWindowManager().updateViewLayout(raiz, act().getWindow().getAttributes());     // la ventana, con su tamano nuevo
            disponer();
            return;
        }
        Bundle b = new Bundle();
        ctl.pause().saveInstanceState(b).stop().destroy();
        Parcel p = Parcel.obtain();
        p.writeBundle(b);
        p.setDataPosition(0);
        b = p.readBundle(getClass().getClassLoader());
        p.recycle();
        RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
        ctl = Robolectric.buildActivity(MainActivity.class).setup(b);
        disponer();
    }

    /** Un toque de dedo en el centro de esa vista, bajando la lista hasta ella si hace falta. */
    private void tocar(View v) {
        disponer();
        assertTrue("se ve lo que se va a tocar: " + v.getContentDescription(), JuegoVistaArnes.visible(v));
        int alto = act().getWindow().getDecorView().getHeight();
        Rect r = JuegoMedidasArnes.enPantalla(v);
        if (r.centerY() < 0 || r.centerY() >= alto) {
            lista().scrollBy(0, r.centerY() - alto / 2);
            r = JuegoMedidasArnes.enPantalla(v);
        }
        JuegoVistaArnes.tocar(act(), r.exactCenterX(), r.exactCenterY());
        pasar(40);
    }

    private ScrollView lista() {
        for (View v : JuegoVistaArnes.todas(juego())) if (v instanceof ScrollView) return (ScrollView) v;
        return null;
    }

    private String cuentas() {
        return "creditos " + JuegoBanco.creditos(app) + ", apuesta " + JuegoBanco.apuestaEnCurso(app) + ", ganadas " + JuegoBanco.ganadas(app)
                + ", perdidas " + JuegoBanco.perdidas(app) + ", en juego " + JuegoBanco.enJuego(app);
    }

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String enMesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, enMesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    private float dp() { return app.getResources().getDisplayMetrics().density; }

    private void pide(String que, double hay, double minimo) {
        if (!(hay >= minimo)) mal.add(String.format(java.util.Locale.ROOT, "%s: %.2f (pide %.2f)", que, hay, minimo));
    }

    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }

    // ------------------------------------------------------------------ P1: la ventana cambia de ancho en el sitio

    private static final int HOJA = 9;

    private void ir(int cual, String q, boolean zen) {
        limpiar();
        banco().edit().putInt("creditos", 900).commit();
        if (zen) JuegoBanco.ponerChill(app, true);
        abrirJuego(q);
        juego().mostrar(cual == HOJA ? JuegoPantalla.TIENDA : cual);
        pasar(500);
        if (cual == HOJA) tocar(juego().tienda.filaTablero[1]);
        pasar(600);
        disponer();
    }

    /** Todo lo que se ve en la pagina del juego, con su sitio. */
    private String donde() {
        StringBuilder b = new StringBuilder();
        for (View v : JuegoVistaArnes.todas(juego())) {
            if (JuegoVistaArnes.visible(v)) b.append(v.getClass().getSimpleName()).append(' ').append(v.getContentDescription()).append(' ').append(JuegoMedidasArnes.enPantalla(v)).append('\n');
        }
        return b.toString();
    }

    /** Al desplegar, plegar o mover el divisor, cada pantalla queda como si se hubiera abierto ya con ese ancho. */
    @Test
    public void alCambiarDeAnchoEnElSitioCadaPantallaQuedaComoRecienAbierta() {
        String[][] pares = {{CERRADO, FOLD}, {FOLD, TERCIOS}, {FOLD, CERRADO}, {FLIP, VENTANA}, {TERCIOS, FOLD}};
        for (int modo = 0; modo < 2; modo++) for (String[] p : pares) for (int cual : new int[]{JuegoPantalla.VESTIBULO, JuegoPantalla.TIENDA, JuegoPantalla.MAZO, JuegoPantalla.REGLAS, HOJA}) {
            String d = (modo == 1 ? "zen, " : "") + "pantalla " + cual + ", " + p[0] + " a " + p[1];
            ir(cual, p[0], modo == 1);
            cambiar(p[1], EN_EL_SITIO);
            pasar(600);
            disponer();
            String hay = donde();
            Bitmap a = JuegoVistaArnes.foto(act());
            if (cual == HOJA) assertEquals(d, 1, juego().tienda.hojaTablero());
            ir(cual, p[1], modo == 1);
            // (la hoja, tocando el tablero, puede haber bajado la lista: aqui solo importa lo que se ve)
            if (!hay.equals(donde())) mal.add(d + ": no queda en su sitio");
            else if (!a.sameAs(JuegoVistaArnes.foto(act()))) mal.add(d + ": se ve distinta");
        }
        nadaMal();
    }

    /** Y conserva lo que tenia abierto: por donde iba la lista, la hoja de compra, el mazo a medias y de donde se abrieron las reglas. */
    @Test
    public void alCambiarDeAnchoEnElSitioSigueLoAbierto() {
        for (String[] p : new String[][]{{CERRADO, FOLD}, {FOLD, TERCIOS}}) {
            ir(JuegoPantalla.TIENDA, p[0], false);
            tocar(juego().tienda.cartas.get(9));
            pasar(600);
            JuegoCarta carta = juego().tienda.hojaDe();
            assertNotNull(carta);
            loQueSeLeeArriba(p[1], EN_EL_SITIO);
            assertEquals("la hoja sigue abierta", carta, juego().tienda.hojaDe());
            assertEquals(View.VISIBLE, juego().tienda.hojaCarta.getVisibility());
            assertEquals(900, JuegoBanco.creditos(app));
            pasar(500);
            tocar(juego().tienda.hojaComprar);
            assertEquals("y vende lo suyo, una vez", 900 - JuegoBanco.precio(carta), JuegoBanco.creditos(app));
            assertEquals(1, JuegoBanco.copias(app, carta));

            ir(JuegoPantalla.MAZO, p[0], false);
            tocar(juego().mazo.vistasDentro.get(0));
            tocar(juego().mazo.vistasDentro.get(0));
            String dentro = JuegoCarta.codigoLista(juego().mazo.dentro());
            assertEquals(8, juego().mazo.dentro().size());
            cambiar(p[1], EN_EL_SITIO);
            assertEquals("el mazo a medias", dentro, JuegoCarta.codigoLista(juego().mazo.dentro()));

            ir(JuegoPantalla.REGLAS, p[0], false);
            lista().scrollTo(0, Math.round(500 * dp()));
            loQueSeLeeArriba(p[1], EN_EL_SITIO);

            limpiar();
            abrirJuego(p[0]);
            assertTrue(juego().empezar(5));
            pasar(500);
            juego().reglasDesdeLaMesa();
            disponer();
            cambiar(p[1], EN_EL_SITIO);
            act().onBackPressed();
            assertEquals("Atras vuelve a la partida", JuegoPantalla.MESA, juego().pantalla());
            JuegoMesa m = mesa();
            cambiar(p[0], EN_EL_SITIO);
            assertSame("la mesa se mide sola: no se rehace", m, mesa());
        }
    }

    /** Cambia de pantalla y comprueba que el panel de la lista que quedaba arriba sigue arriba, a la misma altura de su texto. */
    private void loQueSeLeeArriba(String q, boolean rehacer) {
        int[] antes = arriba();
        assertTrue("la lista se ha movido", lista().getScrollY() > 0);
        cambiar(q, rehacer);
        pasar(300);
        disponer();
        int[] ahora = arriba();
        boolean alFinal = !lista().canScrollVertically(1);
        if (!alFinal) {
            assertEquals("el mismo panel arriba", antes[0], ahora[0]);
            assertTrue("y por la misma parte: " + antes[1] + " y " + ahora[1], Math.abs(antes[1] - ahora[1]) <= 2);
        }
        assertTrue("no vuelve al principio", lista().getScrollY() > 0);
    }

    /** El panel que queda arriba en la lista y cuanto de el ha pasado ya, en tantos por ciento. */
    private int[] arriba() {
        ViewGroup col = (ViewGroup) ((ViewGroup) lista().getChildAt(0)).getChildAt(0);
        int y = lista().getScrollY();
        for (int i = 0; i < col.getChildCount(); i++) {
            View v = col.getChildAt(i);
            if (y < v.getBottom()) return new int[]{i, Math.round(100f * Math.max(0, y - v.getTop()) / v.getHeight())};
        }
        throw new AssertionError();
    }

    // ------------------------------------------------------------------ P2: el cartel del final

    /** A falta de plantarse para ganar (o perder) la partida, con todos los creditos apostados. */
    private void casiAcabada(int tablero, boolean gana, String q) {
        limpiar();
        conTablero(tablero);
        banco().edit().putInt("creditos", 100).commit();
        assertNotNull(JuegoMedidasArnes.estado(app, 100, JuegoPartida.FASE_DECIDIR, H, false, 5, JuegoPartida.NADIE,
                lado("d4,p3,n2,p5", "0000", gana ? "10,9" : "10,9,3", false, 2), lado("p2,n1,p1,p4", "1010", gana ? "10,6" : "10,9", true, 2)));
        assertEquals(0, JuegoBanco.creditos(app));
        abrirJuego(q);
        juego().mostrar(JuegoPantalla.MESA);
        pasar(600);
        tocar(gana ? mesa().plantar : mesa().terminar);   // con 22, terminar el turno pierde
        pasar(300);
        assertTrue(mesa().cartelVisible() && mesa().partida().terminada());
        assertEquals(gana ? H : EL, mesa().partida().ganador());
    }

    /** Lo que dice el cartel, entero. */
    private String cartel() {
        JuegoMesa m = mesa();
        assertNotNull("sigue la mesa", m);
        assertTrue("sigue el cartel", m.cartelVisible());
        assertEquals(View.VISIBLE, m.cartelCreditos.getVisibility());
        return m.cartelTitulo.getText() + " / " + m.cartelDetalle.getText() + " / " + m.cartelCreditos.getText() + " / " + m.cartelRondas.getText() + " / " + m.cartelBoton.getText();
    }

    @Test
    public void elCartelDelFinalSigueTrasRehacerseLaActividadYNadaSePagaDosVeces() {
        for (int t = 0; t < 3; t++) for (int g = 0; g < 2; g++) {
            casiAcabada(t, g == 0, FLIP);
            String dice = cartel(), cuentas = cuentas();
            assertEquals(g == 0 ? 200 : 0, JuegoBanco.creditos(app));
            assertTrue(dice, dice.contains(act().getString(g == 0 ? R.string.juego_fin_ganada : R.string.juego_fin_perdida)));
            for (String q : new String[]{GIRO, TAPA, FOLD, FLIP}) {
                cambiar(q, REHACER);
                pasar(1500);
                assertEquals(q, dice, cartel());
                assertEquals("las cuentas ya estaban hechas", cuentas, cuentas());
                assertEquals(t, mesa().tablero);
            }
            cambiar(FOLD, EN_EL_SITIO);
            // Ni con la app en segundo plano, ni dandole a todo lo que hay debajo del cartel
            ctl.pause().stop().start().resume();
            disponer();
            pasar(2000);
            JuegoMesa m = mesa();
            m.terminar.performClick();
            m.plantar.performClick();
            for (int i = 0; i < 4; i++) m.cartas[i].performClick();
            pasar(2000);
            assertEquals(dice, cartel());
            assertEquals(cuentas, cuentas());
            tocar(mesa().cartelBoton);
            assertEquals("y «Continuar» lleva al vestibulo", JuegoPantalla.VESTIBULO, juego().pantalla());
            assertEquals(g == 0 ? 200 : JuegoBanco.CREDITOS_RESCATE, JuegoBanco.creditos(app));
            assertEquals(g == 0 ? 1 : 0, JuegoBanco.ganadas(app));
            assertEquals(g, JuegoBanco.perdidas(app));
            cambiar(FLIP, REHACER);
            assertEquals("visto, no vuelve", JuegoPantalla.VESTIBULO, juego().pantalla());
        }
    }

    /** Tambien si al girar se estaba en los ajustes: al volver al juego sigue lo que tenia abierto, el cartel incluido. */
    @Test
    public void loAbiertoEnElJuegoSigueAunqueSeGireConLosAjustesDelante() {
        casiAcabada(0, true, FLIP);
        String dice = cartel(), cuentas = cuentas();
        paginas().irA(JuegoPaginador.PRINCIPAL, false);
        cambiar(GIRO, REHACER);
        cambiar(FOLD, REHACER);
        assertEquals(JuegoPaginador.PRINCIPAL, paginas().pagina());
        assertNull("el juego no se crea hasta que hace falta", juego());
        paginas().irA(JuegoPaginador.JUEGO, false);
        pasar(500);
        assertEquals(dice, cartel());
        assertEquals(cuentas, cuentas());
    }

    /** Lo que venga estropeado (o si ya hay otra partida en juego), como si no estuviera: ni se cae ni se toca una cuenta. */
    @Test
    public void unResultadoGuardadoQueNoValeSeDeja() {
        casiAcabada(0, true, FLIP);
        Bundle b = new Bundle();
        juego().guardar(b);
        assertNotNull(b.getString(JuegoPantalla.ESTADO_FIN));
        String cuentas = cuentas();
        Bundle roto = new Bundle(b);
        roto.putString(JuegoPantalla.ESTADO_FIN, "{}");
        JuegoPantalla p = new JuegoPantalla(act(), AppPalette.of(act()), roto);
        assertEquals(JuegoPantalla.VESTIBULO, p.pantalla());
        assertEquals(cuentas, cuentas());
        JuegoPartida otra = JuegoBanco.empezar(app, 25, new Random(3));
        p = new JuegoPantalla(act(), AppPalette.of(act()), b);
        assertEquals("manda la partida en juego", otra.guardar(), p.mesa.partida().guardar());
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
        assertFalse(p.mesa.cartelVisible());
    }

    // ------------------------------------------------------------------ P3: lo abierto, al rehacerse la actividad

    @Test
    public void laHojaDeCompraYLaListaSiguenAlRehacerseLaActividad() {
        for (int cual = 0; cual < 2; cual++) {
            ir(JuegoPantalla.TIENDA, FLIP, false);
            if (cual == 1) lista().scrollTo(0, Math.round(150 * dp()));
            tocar(cual == 0 ? juego().tienda.cartas.get(9) : juego().tienda.filaTablero[2]);
            pasar(500);
            JuegoCarta carta = juego().tienda.hojaDe();
            assertEquals(cual == 0, carta != null);
            assertTrue(juego().tienda.hojaAbierta());
            CharSequence titulo = juego().tienda.hojaTitulo.getText();
            loQueSeLeeArriba(CERRADO, REHACER);
            assertTrue("la hoja sigue abierta", juego().tienda.hojaAbierta());
            assertEquals(carta, juego().tienda.hojaDe());
            assertEquals(cual == 0 ? -1 : 2, juego().tienda.hojaTablero());
            assertTrue(titulo.toString().contentEquals(juego().tienda.hojaTitulo.getText()));
            assertEquals("sin cobrar nada", 900, JuegoBanco.creditos(app));
            // Cerrada, cerrada se queda; y la que ya no se puede pagar no se abre
            act().onBackPressed();
            assertFalse(juego().tienda.hojaAbierta());
            cambiar(FLIP, REHACER);
            assertEquals(JuegoPantalla.TIENDA, juego().pantalla());
            assertFalse(juego().tienda.hojaAbierta());
            juego().tienda.reabrir(carta != null ? carta.codigo() : "2");
            assertTrue(juego().tienda.hojaAbierta());
            Bundle b = new Bundle();
            juego().guardar(b);
            banco().edit().putInt("creditos", 20).commit();
            JuegoPantalla p = new JuegoPantalla(act(), AppPalette.of(act()), b);
            assertFalse(p.tienda.hojaAbierta());
            for (String raro : new String[]{"", "0", "7", "x9", "p3"}) p.tienda.reabrir(raro);
            assertFalse(p.tienda.hojaAbierta());
        }
    }

    @Test
    public void lasReglasYElMazoSiguenPorDondeIbanAlRehacerseLaActividad() {
        ir(JuegoPantalla.REGLAS, FLIP, false);
        lista().scrollTo(0, 2500);
        loQueSeLeeArriba(CERRADO, REHACER);
        loQueSeLeeArriba(FLIP, REHACER);
        ir(JuegoPantalla.MAZO, GIRO, false);
        lista().scrollTo(0, Math.round(80 * dp()));
        loQueSeLeeArriba(TAPA, REHACER);
        // El vestibulo de la tapa se abre bajado el solo hasta «Jugar»: eso no es de quien juega y no se arrastra a la otra pantalla
        ir(JuegoPantalla.VESTIBULO, TAPA, false);
        assertTrue(lista().getScrollY() > 0);
        cambiar(GIRO, REHACER);
        int y = lista().getScrollY();
        ir(JuegoPantalla.VESTIBULO, GIRO, false);
        assertEquals("como recien abierto", lista().getScrollY(), y);
        lista().scrollTo(0, lista().getScrollY() + Math.round(130 * dp()));
        loQueSeLeeArriba(TAPA, REHACER);
    }

    @Test
    public void elAvisoDeCreditosRepuestosSigueHastaSalirDelVestibulo() {
        for (int modo = 0; modo < 2; modo++) {
            limpiar();
            banco().edit().putInt("creditos", 2).commit();
            abrirJuego(FLIP);
            assertNotNull(juego().rescatado);
            for (String q : new String[]{CERRADO, FOLD}) {
                cambiar(q, modo == 0);
                assertNotNull("el aviso sigue", juego().rescatado);
                assertTrue(JuegoVistaArnes.visible(juego().rescatado));
                assertEquals(JuegoBanco.CREDITOS_RESCATE, JuegoBanco.creditos(app));
            }
            juego().mostrar(JuegoPantalla.REGLAS);
            juego().mostrar(JuegoPantalla.VESTIBULO);
            cambiar(FLIP, modo == 0);
            assertNull("dicho una vez, no vuelve", juego().rescatado);
        }
    }

    // ------------------------------------------------------------------ P4: la guarda tras un cambio de pantalla

    @Test
    public void trasUnCambioDePantallaElPrimerToqueNoJuegaNada() {
        for (int modo = 0; modo < 2; modo++) for (int t = 0; t < 4; t++) for (String[] p : new String[][]{{FLIP, TAPA}, {CERRADO, FOLD}, {FLIP, GIRO}}) {
            limpiar();
            conTablero(t);
            abrirJuego(p[0]);
            juego().mostrar(JuegoPantalla.VESTIBULO);
            juego().jugar.performClick();
            for (int i = 0; i < 40 && !mesa().partida().esperaHumano(); i++) pasar(100);
            pasar(500);
            cambiar(p[1], modo == 0);
            assertTrue(mesa().partida().esperaHumano());
            String d = (modo == 0 ? "rehecha" : "en el sitio") + ", tablero " + t + ", " + p[0] + " a " + p[1], antes = mesa().partida().guardar();
            pasar(50);
            tocar(mesa().terminar);
            if (!antes.equals(mesa().partida().guardar())) mal.add(d + ": juega a los 50 ms");
            pasar(JuegoMesa.GUARDA_MS);
            tocar(mesa().terminar);
            assertFalse(d + ": despues, si", antes.equals(mesa().partida().guardar()));
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ P5: el dedo en "?" cuando acaba la partida

    @Test
    public void lasReglasNoTapanElResultadoSiLaPartidaAcabaConElDedoPuesto() {
        for (int t = 0; t < 4; t++) for (int acaba = 0; acaba < 2; acaba++) {
            limpiar();
            conTablero(t);
            // El oponente, con 19 contra 15: plantarse le da la ronda y, si ya llevaba dos, la partida
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, EL, false, 5, JuegoPartida.NADIE,
                    lado("d4,p3,n2,p5", "0000", "10,5", true, 2), lado("p2,n1,p1,p4", "1111", "10,9", false, acaba == 1 ? 2 : 1)));
            abrirJuego(FLIP);
            juego().mostrar(JuegoPantalla.MESA);
            disponer();
            JuegoPartida p = mesa().partida();
            Rect q = JuegoMedidasArnes.enPantalla(mesa().acceso[JuegoAcceso.REGLAS]);
            View raiz = act().getWindow().getDecorView();
            pasar(500);
            assertFalse(p.terminada());
            int rondas = p.rondasGanadas(EL);
            long t0 = SystemClock.uptimeMillis();
            JuegoVistaArnes.enviar(raiz, MotionEvent.ACTION_DOWN, t0, t0, q.exactCenterX(), q.exactCenterY());
            for (int ms = 0; p.rondasGanadas(EL) == rondas && ms < 450; ms += 10) pasar(10);
            assertEquals(acaba == 1, p.terminada());
            assertEquals("la ronda acaba con el dedo puesto", rondas + 1, p.rondasGanadas(EL));
            JuegoVistaArnes.enviar(raiz, MotionEvent.ACTION_UP, t0, SystemClock.uptimeMillis(), q.exactCenterX(), q.exactCenterY());
            pasar(60);
            if (acaba == 1) {
                if (juego().pantalla() != JuegoPantalla.MESA) mal.add("tablero " + t + ": se abren las reglas");
                else if (t != MODO_ZEN && !mesa().cartelVisible()) mal.add("tablero " + t + ": no esta el cartel");
            } else {
                assertEquals("a mitad de partida las reglas se abren igual", JuegoPantalla.REGLAS, juego().pantalla());
            }
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ la pagina de ajustes, con el mismo cambio

    /** Los ajustes tambien reparten su contenido segun el ancho: si cambia en el sitio, la pantalla se rehace (una vez) con lo abierto. */
    @Test
    public void losAjustesSeRehacenAlCambiarDeAnchoEnElSitio() {
        ShadowChoreographer.setPaused(false);            // con los fotogramas a mano, el simulador no llega a rehacer la actividad
        for (String[] p : new String[][]{{CERRADO, FOLD}, {FOLD, TERCIOS}}) {
            limpiar();
            abrir(p[0]);
            SettingsTest.openCategory(act(), R.string.nav_cat_style, MainActivity.PAGE_STYLE);
            disponer();
            MainActivity a = act();
            cambiar(p[0], EN_EL_SITIO);
            cambiar(p[0].replaceAll("h\\d+dp", "h800dp"), EN_EL_SITIO);
            assertSame("con el mismo ancho no se rehace nada", a, act());
            cambiar(p[1], EN_EL_SITIO);
            disponer();
            assertNotSame(p[0] + " a " + p[1] + ": se rehace", a, act());
            assertEquals("con su pagina abierta", MainActivity.PAGE_STYLE, act().openPageKey());
            a = act();
            Rect ventana = new Rect(0, 0, act().getWindow().getDecorView().getWidth(), 1 << 20);
            for (View v : JuegoVistaArnes.todas(act().getWindow().getDecorView())) {
                if (v instanceof TextView && JuegoVistaArnes.visible(v) && !enListaDeLado(v)) {
                    Rect r = JuegoMedidasArnes.enPantalla(v);
                    if (r.left < ventana.left || r.right > ventana.right) mal.add(p[1] + ": cortado " + ((TextView) v).getText() + " " + r);
                }
            }
            pasar(500);
            disponer();
            assertSame("y una sola vez", a, act());
            // Con el juego a la vista no: el se arregla solo, y los ajustes esperan a que se vuelva a ellos
            limpiar();
            abrirJuego(p[0]);
            assertTrue(juego().empezar(5));
            pasar(300);
            a = act();
            cambiar(p[1], EN_EL_SITIO);
            pasar(300);
            assertSame("jugando, no se rehace", a, act());
            assertEquals(JuegoPantalla.MESA, juego().pantalla());
            paginas().irA(JuegoPaginador.PRINCIPAL, false);
            pasar(100);
            assertNotSame("al volver, si", a, act());
            assertEquals(JuegoPaginador.PRINCIPAL, paginas().pagina());
            assertNotNull("y la partida sigue guardada", JuegoBanco.partidaEnCurso(app));
        }
        nadaMal();
    }

    private static boolean enListaDeLado(View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) if (p instanceof android.widget.HorizontalScrollView) return true;
        return false;
    }

    // ------------------------------------------------------------------ L1: los avisos en los temas claros

    private static boolean roja(int c) { return Color.red(c) > 2.5 * Color.green(c) && Color.red(c) > 2.5 * Color.blue(c); }

    private void aviso(String d, Bitmap b, TextView v) {
        android.text.Layout l = v.getLayout();
        RectF zona = new RectF(v.getPaddingLeft() + l.getLineLeft(0), v.getPaddingTop() + l.getLineTop(0), v.getPaddingLeft() + l.getLineRight(0), v.getPaddingTop() + l.getLineBottom(0));
        JuegoMedidasArnes.Medida m = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(v, zona));
        pide(d + ": se lee", m.contraste, 4.5);
        int tinta = v.getCurrentTextColor();
        pide(d + String.format(": es rojo (%06X; en la captura %06X)", tinta & 0xFFFFFF, m.tinta & 0xFFFFFF), roja(tinta) && roja(m.tinta) ? 1 : 0, 1);
    }

    @Test
    public void enLosTemasClarosLosAvisosSeVenRojosYSeLeen() {
        for (String q : new String[]{FLIP, FOLD, TAPA, GIRO}) for (Themes.Theme t : CLAROS) {
            tema = t.id;
            String d = q + " " + t.id;
            limpiar();
            banco().edit().putInt("creditos", 100).commit();
            abrirJuego(q);
            juego().mostrar(JuegoPantalla.TIENDA);
            disponer();
            pasar(300);
            assertEquals(View.VISIBLE, juego().tienda.nota.getVisibility());
            aviso(d + ", te faltan (al abrir)", JuegoVistaArnes.foto(act()), juego().tienda.nota);
            juego().tienda.filaTablero[1].performClick();
            pasar(500);
            disponer();
            aviso(d + ", te faltan (al tocar)", JuegoVistaArnes.foto(act()), juego().tienda.nota);
            // El cartel del final, en el Classic y en el Zensational
            for (int tablero : new int[]{JuegoBanco.TABLERO_CLASICO, JuegoBanco.TABLERO_ZEN}) {
                casiAcabada(tablero, false, q);
                pasar(600);
                JuegoMesa m = mesa();
                assertTrue(m.cartelCreditos.getText().toString().contains("100"));
                aviso(d + ", creditos perdidos, tablero " + tablero, JuegoVistaArnes.foto(act()), m.cartelCreditos);
            }
        }
        nadaMal();
    }

    /** Los temas oscuros, el de alto contraste, el modo zen y el Vintage siguen con el aviso que tenian. */
    @Test
    public void elAvisoSoloCambiaEnLosTemasClaros() {
        for (Themes.Theme t : Themes.ALL) for (int a : new int[]{JuegoCristal.ACABADO_CRISTAL, JuegoCristal.ACABADO_MINIMO, JuegoCristal.ACABADO_RETRO}) {
            JuegoCristal k = new JuegoCristal(new AppPalette(t), dp(), a);
            boolean cambia = java.util.Arrays.asList(CLAROS).contains(t) && a != JuegoCristal.ACABADO_RETRO;
            assertEquals(t.id + " " + a, cambia, k.aviso != k.mal);
        }
        JuegoCristal zen = new JuegoCristal(new AppPalette(Themes.CHILL), dp());
        assertEquals(zen.mal, zen.aviso);
    }

    // ------------------------------------------------------------------ L2: la pista del Classic en los temas claros

    /** La carta que deja en 20 justos lleva un halo que se recorta de la pagina; las demas, no. */
    @Test
    public void laPistaSeRecortaEnElClassicEnLosTemasClaros() {
        String[] mesas = {"9,8", "10,7,5", "9,7"};       // con 17, la que suma 3; con 22, la que resta 2; con 16, la doble de 4
        for (String q : new String[]{FLIP, FOLD, TAPA, GIRO}) for (Themes.Theme t : CLAROS) for (int i = 0; i < 3; i++) {
            limpiar();
            tema = t.id;
            conTablero(JuegoBanco.TABLERO_CLASICO);
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 2, H,
                    lado("p3,n2,d4,p5", "0000", mesas[i], false, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0)));
            abrirJuego(q);
            juego().mostrar(JuegoPantalla.MESA);
            disponer();
            pasar(JuegoCartaView.DESTELLO_MS + 600);
            Bitmap b = JuegoVistaArnes.foto(act());
            JuegoCartaView v = mesa().cartas[i];
            assertTrue(v.senalada());
            Rect c = JuegoMedidasArnes.enPantalla(v, new RectF(v.rectCarta()));
            int cerca = Math.round(0.8f * dp()), lejos = Math.round(3.6f * dp());
            // (por debajo toda carta del Classic tiene su sombra de color: ahi el halo cae sobre ella)
            double halo = Math.min(halo(b, c.left, c.centerY(), -1, 0, cerca, lejos), Math.min(halo(b, c.right - 1, c.centerY(), 1, 0, cerca, lejos), halo(b, c.centerX(), c.top, 0, -1, cerca, lejos)));
            pide(q + " " + t.id + ", carta " + i + ": su halo", halo, 3);
        }
        nadaMal();
    }

    private static double halo(Bitmap b, int x, int y, int dx, int dy, int cerca, int lejos) {
        return AppPalette.contrast(b.getPixel(x + dx * cerca, y + dy * cerca), b.getPixel(x + dx * lejos, y + dy * lejos));
    }
}
