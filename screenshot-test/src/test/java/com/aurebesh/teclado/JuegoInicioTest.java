package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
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

import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Lo de alrededor de la partida, visto por quien juega: el segundo toque de un toque doble cuando el primero cambia
 * lo que hay bajo el dedo (la hoja de compra de la tienda, que sale y se quita; otra pantalla), la apuesta elegida
 * que se recuerda aunque no se llegue a jugar, lo que la tienda dice tras comprar (a la vista tambien en una pantalla
 * pequena), el mazo que avisa de como se cambia una carta antes de que haga falta, "Jugar" a la vista en la tapa de
 * un plegable de concha, la tarjeta de las reglas que explica como leer la mesa y las reglas abiertas desde la mesa,
 * que vuelven a ella tambien despues de girar o plegar el telefono.
 *
 * <p>Los toques son de dedo ({@link JuegoVistaArnes#tocar}): llegan a lo que haya en ese punto en ese momento.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoInicioTest {

    private static final int H = JuegoPartida.HUMANO;

    private Application app;
    private ActivityController<MainActivity> ctl;
    private MainActivity act;
    private JuegoPantalla juego;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        ShadowChoreographer.setPaused(false);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(3);
    }

    private void cerrar() {
        if (ctl != null) ctl.pause().stop().destroy();
        ctl = null;
    }

    /** Abre la app (con ese estado guardado, o sin el) y deja en {@link #juego} la pagina del juego. */
    private void abrir(Bundle estado) {
        cerrar();
        ctl = estado == null ? Robolectric.buildActivity(MainActivity.class).setup() : Robolectric.buildActivity(MainActivity.class).setup(estado);
        act = ctl.get();
        JuegoVistaArnes.disponer(act);
        juego = estado == null ? JuegoVistaArnes.alJuego(act) : JuegoVistaArnes.paginador(act).juego();
        JuegoVistaArnes.disponer(act);
    }

    /** Giro o pliegue: la actividad se guarda, se destruye y se vuelve a crear con su estado. */
    private void girar() {
        Bundle estado = new Bundle();
        ctl.saveInstanceState(estado);
        abrir(estado);
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    private int alto() { return act.getResources().getDisplayMetrics().heightPixels; }

    private static ScrollView desplazable(View raiz) {
        for (View v : JuegoVistaArnes.todas(raiz)) if (v instanceof ScrollView) return (ScrollView) v;
        throw new AssertionError("no hay nada desplazable");
    }

    /** Desplaza la pagina hasta dejar esa vista a media altura (hasta donde de su recorrido). */
    private void traer(ScrollView sv, View v) {
        JuegoVistaArnes.foto(act);                       // si la pagina venia deslizandose, que se asiente antes
        int quiere = sv.getScrollY() + JuegoMedidasArnes.enPantalla(v).centerY() - (JuegoMedidasArnes.enPantalla(sv).top + alto()) / 2;
        sv.scrollTo(0, Math.max(0, Math.min(Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()), quiere)));
        JuegoVistaArnes.disponer(act);
    }

    /** True si ese punto de la ventana cae dentro de esa vista, y la vista se ve. */
    private static boolean dentro(View v, float x, float y) {
        return v != null && JuegoVistaArnes.visible(v) && JuegoMedidasArnes.enPantalla(v).contains(Math.round(x), Math.round(y));
    }

    /** La apuesta que lleva puesta el vestibulo: la de la ficha elegida. */
    private int elegida() {
        int cual = -1;
        for (JuegoCifra f : juego.fichas) {
            if (!f.isSelected()) continue;
            assertEquals("una sola ficha elegida", -1, cual);
            cual = (Integer) f.getTag();
        }
        return cual;
    }

    private JuegoCifra ficha(int cantidad) {
        for (JuegoCifra f : juego.fichas) if (((Integer) f.getTag()) == cantidad) return f;
        throw new AssertionError("no hay ficha de " + cantidad);
    }

    private static Context en(Context c, String idioma) {
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(new Locale(idioma));
        return c.createConfigurationContext(cfg);
    }

    // ================================================================== la tienda: la hoja de compra y el toque doble

    /** Abre la tienda con ese saldo y deja pasar el rato en que una pantalla recien puesta aun no atiende. */
    private JuegoTienda tienda(int saldo) {
        limpiar();
        creditos(saldo);
        abrir(null);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(act);
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
        assertNotNull(juego.tienda);
        return juego.tienda;
    }

    /**
     * La hoja de compra sale desde abajo, y «Comprar» queda encima de las cartas de la parte baja de la pagina: el
     * segundo toque de un toque doble sobre una de esas cartas caia en «Comprar» (la carta se compraba sin querer, y
     * una compra no se deshace) o en el velo (la hoja se abria y se cerraba al momento). Ahora la hoja se abre y se
     * queda abierta, sin comprar nada, hasta que se contesta.
     */
    @Test
    public void unToqueDobleSobreUnaCartaDeLaTiendaAbreLaHojaPeroNoLaCompra() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w360dp-h640dp-port-420dpi"};
        int casos = 0, sobreComprar = 0, sobreVelo = 0;
        for (String pantalla : pantallas) for (long entre : new long[]{120, 260}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoTienda t = tienda(400);
            ScrollView sv = desplazable(t.pagina());
            // Donde sale «Comprar»: se abre una vez la hoja y se mira
            t.cartas.get(0).performClick();
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act);
            Rect comprar = JuegoMedidasArnes.enPantalla(t.hojaComprar), hoja = JuegoMedidasArnes.enPantalla(t.hoja);
            assertTrue(t.atras());
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            int recorrido = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
            for (int i = 0; i < t.cartas.size(); i++) for (float parte : new float[]{0.3f, 0.6f, 0.85f}) {
                JuegoCartaView carta = t.cartas.get(i);
                // La pagina, desplazada (hasta donde da su recorrido) para que ese punto de la carta quede a la altura de
                // «Comprar» o, el de mas arriba de cada carta, por encima de la hoja, donde queda el velo
                Rect r = JuegoMedidasArnes.enPantalla(carta);
                int arriba = JuegoMedidasArnes.enPantalla(sv).top;
                int quiere = sv.getScrollY() + Math.round(r.top + r.height() * parte) - (parte == 0.3f && hoja.top > arriba + 40 ? (arriba + hoja.top) / 2 : comprar.centerY());
                sv.scrollTo(0, Math.max(0, Math.min(recorrido, quiere)));
                JuegoVistaArnes.disponer(act);
                r = JuegoMedidasArnes.enPantalla(carta);
                float x = r.exactCenterX(), y = r.top + r.height() * parte;
                if (y <= JuegoMedidasArnes.enPantalla(sv).top + 2 || y >= alto() - 2) continue;   // ese punto no esta en pantalla
                String caso = pantalla + ", toque doble (" + entre + " ms) en la carta " + JuegoUi.rotulo(t.enVenta.get(i)) + " al " + Math.round(parte * 100) + " % de su alto";
                JuegoVistaArnes.tocarDosVeces(act, x, y, entre);
                JuegoVistaArnes.disponer(act);
                casos++;
                if (comprar.contains(Math.round(x), Math.round(y))) sobreComprar++;
                else if (!hoja.contains(Math.round(x), Math.round(y))) sobreVelo++;
                assertEquals(caso + ": no se ha comprado nada", 400, JuegoBanco.creditos(app));
                assertEquals(caso, 0, JuegoBanco.compradas(app).size());
                assertTrue(caso + ": la hoja se abre y sigue abierta, esperando la respuesta", t.hojaAbierta());
                assertEquals(caso, t.enVenta.get(i), t.hojaDe());
                assertTrue(t.atras());
                JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            }
            // Pasada la guarda, la hoja atiende al primer toque: «Comprar» compra
            traer(sv, t.cartas.get(0));
            JuegoVistaArnes.tocar(act, t.cartas.get(0), 0.5f, 0.5f);
            assertTrue(pantalla + ": un toque en una carta abre su hoja", t.hojaAbierta());
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act);
            JuegoVistaArnes.tocar(act, t.hojaComprar, 0.5f, 0.5f);
            assertFalse(pantalla + ": pasada la guarda, «Comprar» compra y cierra la hoja", t.hojaAbierta());
            assertEquals(400 - JuegoBanco.PRECIO_RESTA, JuegoBanco.creditos(app));
            assertEquals(1, JuegoBanco.copias(app, JuegoCarta.negativa(1)));
        }
        System.out.println("INICIO tienda: " + casos + " toques dobles sobre una carta, " + sobreComprar + " con el segundo toque donde sale «Comprar» y " + sobreVelo + " donde queda el velo");
        assertTrue("la prueba prueba algo: el segundo toque cae donde sale «Comprar» en " + sobreComprar + " de " + casos + " casos", sobreComprar >= 12);
        assertTrue("y donde queda el velo, que cierra la hoja, en " + sobreVelo, sobreVelo >= 12);
    }

    /**
     * Y al reves: al quitarse la hoja vuelven a estar debajo las cartas de la pagina. El segundo toque de un toque
     * doble en «Comprar» o en «Cancelar» no abre la hoja de la carta que queda debajo.
     */
    @Test
    public void unToqueDobleEnComprarOEnCancelarNoAbreLaHojaDeLaCartaDeDebajo() {
        String[] pantallas = {"w411dp-h914dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w360dp-h640dp-port-420dpi"};
        int sobreCarta = 0;
        for (String pantalla : pantallas) for (int cual = 0; cual < 2; cual++) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoTienda t = tienda(400);
            ScrollView sv = desplazable(t.pagina());
            sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));   // abajo del todo: las dobles
            JuegoVistaArnes.disponer(act);
            t.cartas.get(3).performClick();              // la carta que resta 4
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act);
            assertTrue(t.hojaAbierta());
            View boton = cual == 0 ? t.hojaComprar : t.hojaCancelar;
            Rect b = JuegoMedidasArnes.enPantalla(boton);
            // Un punto del boton que tenga debajo una carta de la pagina (si la hay)
            float x = b.exactCenterX(), y = b.exactCenterY();
            for (JuegoCartaView carta : t.cartas) {
                Rect r = JuegoMedidasArnes.enPantalla(carta);
                if (!r.intersect(b)) continue;
                x = r.exactCenterX();
                y = r.exactCenterY();
                sobreCarta++;
                break;
            }
            String caso = pantalla + ", toque doble en «" + (cual == 0 ? "Comprar" : "Cancelar") + "»";
            JuegoVistaArnes.tocarDosVeces(act, x, y, 120);
            JuegoVistaArnes.disponer(act);
            assertFalse(caso + ": la hoja se cierra y no se abre la de la carta de debajo", t.hojaAbierta());
            assertEquals(caso, cual == 0 ? 1 : 0, JuegoBanco.compradas(app).size());
            assertEquals(caso, cual == 0 ? 400 - JuegoBanco.PRECIO_RESTA : 400, JuegoBanco.creditos(app));
            // Pasada la guarda, las cartas vuelven a atender
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS + 1300);    // y el saldo ya ha bajado contando
            traer(sv, t.cartas.get(1));
            JuegoVistaArnes.tocar(act, t.cartas.get(1), 0.5f, 0.5f);
            assertTrue(caso + ": pasada la guarda, un toque en una carta abre su hoja", t.hojaAbierta());
            assertEquals(JuegoCarta.negativa(2), t.hojaDe());
        }
        System.out.println("INICIO tienda: bajo «Comprar» o «Cancelar» habia una carta en " + sobreCarta + " de " + 2 * pantallas.length + " casos");
        assertTrue("la prueba prueba algo: bajo el boton hay una carta en " + sobreCarta + " casos", sobreCarta >= 4);
    }

    // ================================================================== otra pantalla bajo el dedo

    /** La mesa con la partida recien perdida y su cartel a la vista: el jugador se planto con 16 contra 19, y el oponente llevaba dos rondas. */
    private JuegoMesa finDePartida() {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "9,7", false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1010", "10,9", true);
        r.ganadas = 2;
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 3, JuegoPartida.NADIE, h, r));
        abrir(null);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act);
        JuegoMesa m = juego.mesa;
        assertNotNull(m);
        m.plantar.performClick();
        assertTrue(m.partida().terminada() && m.cartelVisible());
        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);       // el cartel ya lleva un rato a la vista: su boton atiende
        JuegoVistaArnes.disponer(act);
        return m;
    }

    /** Lo que en el vestibulo se puede tocar y esta en ese punto: 0 = nada. */
    private int bajoElPunto(float x, float y) {
        for (JuegoCifra f : juego.fichas) if (dentro(f, x, y)) return 1;
        if (dentro(juego.jugar, x, y)) return 2;
        if (dentro(juego.filaMazo, x, y) || dentro(juego.filaTienda, x, y) || dentro(juego.filaReglas, x, y)) return 3;
        return dentro(juego.filaSonido, x, y) ? 4 : 0;
    }

    /**
     * Al acabar la partida, «Continuar» lleva al vestibulo, que aparece entero bajo el dedo. El segundo toque de un
     * toque doble caia en lo que hubiera alli: apagaba el sonido (plegable desplegado), cambiaba la apuesta (la tapa)
     * o abria el mazo, la tienda o las reglas (telefonos bajos). Ahora la pantalla recien puesta no atiende el toque
     * que empieza antes de {@link JuegoMesa#GUARDA_MS}.
     */
    @Test
    public void trasContinuarElSegundoToqueDeUnToqueDobleNoTocaNadaDelVestibulo() {
        String[] pantallas = {"w750dp-h832dp-port-420dpi", "w360dp-h400dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w360dp-h780dp-port-420dpi", "w411dp-h914dp-port-420dpi"};
        int casos = 0, sobreAlgo = 0;
        for (String pantalla : pantallas) for (float fx : new float[]{0.08f, 0.3f, 0.5f, 0.7f, 0.92f}) for (float fy : new float[]{0.3f, 0.7f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = finDePartida();
            Rect boton = JuegoMedidasArnes.enPantalla(m.cartelBoton);
            float x = boton.left + boton.width() * fx, y = boton.top + boton.height() * fy;
            String caso = pantalla + ", toque doble en «Continuar» al " + Math.round(fx * 100) + " % de su ancho y al " + Math.round(fy * 100) + " % de su alto";
            JuegoVistaArnes.tocarDosVeces(act, x, y, 140);
            JuegoVistaArnes.disponer(act);
            casos++;
            assertEquals(caso + ": «Continuar» lleva al vestibulo, y el segundo toque no abre otra pantalla", JuegoPantalla.VESTIBULO, juego.pantalla());
            int debajo = bajoElPunto(x, y);
            if (debajo != 0) sobreAlgo++;
            assertTrue(caso + ": el sonido sigue encendido", JuegoBanco.sonido(app) && juego.sonido.isChecked());
            assertEquals(caso + ": la apuesta elegida no cambia", 10, elegida());
            assertNull(caso + ": no empieza otra partida", JuegoBanco.partidaEnCurso(app));
            assertEquals(caso, 75, JuegoBanco.creditos(app));
            if (debajo == 0) continue;
            // Pasada la guarda, lo que hay en ese punto atiende al primer toque
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act, x, y);
            JuegoVistaArnes.disponer(act);
            boolean hecho = debajo == 1 ? true : debajo == 2 ? juego.pantalla() == JuegoPantalla.MESA
                    : debajo == 3 ? juego.pantalla() != JuegoPantalla.VESTIBULO : !JuegoBanco.sonido(app);
            assertTrue(caso + ": pasada la guarda, el toque hace lo suyo (" + debajo + ")", hecho);
        }
        System.out.println("INICIO continuar: " + casos + " toques dobles en «Continuar», " + sobreAlgo + " con algo del vestibulo bajo el segundo toque");
        assertTrue("la prueba prueba algo: bajo el segundo toque hay algo que tocar en " + sobreAlgo + " de " + casos + " casos", sobreAlgo >= 15);
    }

    /**
     * Y de ida: «Jugar» pone la mesa, que junto al panel del jugador lleva los accesos a las reglas y al sonido. El
     * segundo toque de un toque doble en el extremo derecho de «Jugar» caia en ellos: la partida recien empezada se
     * cambiaba por las reglas, o el sonido se apagaba.
     */
    @Test
    public void trasJugarElSegundoToqueDeUnToqueDobleNoTocaLosAccesosDeLaMesa() {
        String[] pantallas = {"w411dp-h880dp-port-420dpi", "w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi"};
        int casos = 0, sobreAcceso = 0;
        for (String pantalla : pantallas) for (int saldo : new int[]{100, 2}) for (float fx : new float[]{0.9f, 0.95f, 0.985f}) for (float fy : new float[]{0.2f, 0.5f, 0.8f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            limpiar();
            creditos(saldo);                             // con 2 no se puede apostar: se reponen solos y lo dice (el boton queda mas abajo)
            abrir(null);
            assertEquals(saldo == 2, juego.rescatado != null);
            Rect boton = JuegoMedidasArnes.enPantalla(juego.jugar);
            float x = boton.left + boton.width() * fx, y = boton.top + boton.height() * fy;
            String caso = pantalla + (saldo == 2 ? ", con los creditos recien repuestos" : "") + ", toque doble en «Jugar» al " + Math.round(fx * 100) + " % de su ancho y al " + Math.round(fy * 100) + " % de su alto";
            JuegoVistaArnes.tocarDosVeces(act, x, y, 140);
            JuegoVistaArnes.disponer(act);
            casos++;
            assertEquals(caso + ": «Jugar» pone la mesa, y el segundo toque no la cambia por las reglas", JuegoPantalla.MESA, juego.pantalla());
            assertTrue(caso + ": el sonido sigue encendido", JuegoBanco.sonido(app));
            for (JuegoAcceso a : juego.mesa.acceso) if (dentro(a, x, y)) sobreAcceso++;
        }
        System.out.println("INICIO jugar: " + casos + " toques dobles en «Jugar», " + sobreAcceso + " con un acceso de la mesa bajo el segundo toque");
        assertTrue("la prueba prueba algo: el segundo toque cae sobre un acceso en " + sobreAcceso + " casos", sobreAcceso >= 2);
    }

    private static final String[] TODAS = {"w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w360dp-h400dp-port-420dpi",
            "w750dp-h832dp-port-420dpi", "w832dp-h750dp-land-420dpi", "w914dp-h411dp-land-420dpi"};

    /** Trae esa vista a la pantalla y devuelve lo que se ve de ella. */
    private Rect aLaVista(View v) {
        traer(desplazable(juego), v);
        Rect r = JuegoMedidasArnes.enPantalla(v);
        assertTrue(r.intersect(0, 0, act.getResources().getDisplayMetrics().widthPixels, alto()));
        return r;
    }

    /**
     * El modo chill y dejar una partida sin apuesta rehacen el vestibulo sin salir de el: el segundo toque de un toque
     * doble caia en lo que hubiera aparecido debajo (abria las reglas, cambiaba la apuesta o apostaba en «Jugar»).
     */
    @Test
    public void unToqueDobleQueRehaceElVestibuloNoTocaLoQueApareceDebajo() {
        int casos = 0, sobreAlgo = 0;
        for (String pantalla : TODAS) for (boolean conChill : new boolean[]{false, true}) for (boolean partida : new boolean[]{false, true}) for (float fy : new float[]{0.25f, 0.5f, 0.75f}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            limpiar();
            if (partida) {
                JuegoBanco.ponerChill(app, true);
                assertNotNull(JuegoBanco.empezarLibre(app, new Random(3)));
            }
            JuegoBanco.ponerChill(app, conChill);
            abrir(null);
            boolean sonido = JuegoBanco.sonido(app);
            Rect r = aLaVista(partida ? juego.abandonar : juego.filaChill);
            String caso = pantalla + (conChill ? ", modo chill" : "") + ", toque doble en " + (partida ? "«Abandonar»" : "«Modo chill»") + " al " + Math.round(fy * 100) + " % de su alto";
            float x = r.exactCenterX(), y = r.top + r.height() * fy;
            // Con los fotogramas en marcha, como en el telefono: parados, tras una captura el segundo toque no llegaba a dar el clic y la prueba pasaba siempre
            long sube = JuegoVistaArnes.tocar(act, x, y) + JuegoVistaArnes.TOQUE_MS;
            JuegoVistaArnes.disponer(act);
            JuegoVistaArnes.pasar(60);
            if (bajoElPunto(x, y) != 0) sobreAlgo++;
            long baja = JuegoVistaArnes.tocar(act, x, y);
            assertTrue(caso + ": es un toque doble: " + (baja - sube) + " ms", baja - sube < JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.disponer(act);
            casos++;
            assertEquals(caso + ": sigue el vestibulo", JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(caso + ": el modo cambia una vez, o ninguna", partida ? conChill : !conChill, JuegoBanco.chill(app));
            assertFalse(caso + ": no hay partida empezada", JuegoBanco.enJuego(app));
            assertEquals(caso, 100, JuegoBanco.creditos(app));
            assertEquals(caso + ": la apuesta elegida no cambia", 10, Prefs.ui(app).getInt(JuegoPantalla.UI_APUESTA, 10));
            JuegoBanco.ponerChill(app, conChill);        // cada modo tiene su sonido: se compara el del mismo
            assertEquals(caso + ": el sonido no cambia", sonido, JuegoBanco.sonido(app));
            JuegoBanco.ponerChill(app, !conChill);
            assertEquals(caso + ": ni el del otro modo", conChill, JuegoBanco.sonido(app));
        }
        System.out.println("INICIO vestibulo rehecho: " + casos + " toques dobles, " + sobreAlgo + " con algo que tocar bajo el segundo");
        assertTrue("la prueba prueba algo: " + sobreAlgo + " de " + casos, casos == 84 && sobreAlgo >= 30);
    }

    private void contestar(int boton) {
        android.app.AlertDialog d = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(d.isShowing());
        d.getButton(boton).performClick();
        JuegoVistaArnes.idle();
        assertFalse(d.isShowing());
        JuegoVistaArnes.disponer(act);
    }

    /** Un dialogo es otra ventana: al quitarse, lo que queda debajo tampoco atiende el toque que ya venia. Pasada la guarda, si. */
    @Test
    public void alQuitarseUnDialogoLoDeDebajoNoAtiendeElToqueQueYaVenia() {
        for (boolean desdeMesa : new boolean[]{false, true}) {
            limpiar();
            assertNotNull(JuegoBanco.empezar(app, 25, new Random(3)));
            abrir(null);
            if (desdeMesa) juego.mostrar(JuegoPantalla.MESA);
            JuegoVistaArnes.disponer(act);
            (desdeMesa ? juego.mesa.abandonar : juego.abandonar).performClick();
            contestar(android.app.AlertDialog.BUTTON_POSITIVE);
            assertEquals(75, JuegoBanco.creditos(app));
            JuegoVistaArnes.tocar(act, juego.jugar, 0.5f, 0.5f);
            assertEquals("abandonar, desde la mesa " + desdeMesa + ": el toque que venia no apuesta otra vez", JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(75, JuegoBanco.creditos(app));
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            JuegoVistaArnes.tocar(act, juego.jugar, 0.5f, 0.5f);
            assertEquals("pasada la guarda, «Jugar» atiende", JuegoPantalla.MESA, juego.pantalla());
        }
        // Salir del mazo incompleto
        limpiar();
        abrir(null);
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.disponer(act);
        juego.mazo.vistasDentro.get(0).performClick();
        assertFalse(juego.mazo.puedeSalir());
        contestar(android.app.AlertDialog.BUTTON_POSITIVE);
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        JuegoVistaArnes.tocar(act, juego.jugar, 0.5f, 0.5f);
        assertEquals("mazo: el toque que venia no apuesta", JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals(100, JuegoBanco.creditos(app));
        // «Seguir jugando»: vuelve la misma mesa, y el toque que venia no hace nada en ella
        limpiar();
        assertNotNull(JuegoBanco.empezar(app, 25, new Random(3)));
        abrir(null);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act);
        juego.mesa.abandonar.performClick();
        ShadowChoreographer.setPaused(true);             // la mesa se anima: en marcha, sus fotogramas gastarian la guarda antes del toque
        long quitado = android.os.SystemClock.uptimeMillis();
        contestar(android.app.AlertDialog.BUTTON_NEGATIVE);
        long baja = JuegoVistaArnes.tocar(act, juego.mesa.acceso[JuegoAcceso.REGLAS], 0.5f, 0.5f);
        assertTrue("el toque llega " + (baja - quitado) + " ms despues", baja - quitado < JuegoMesa.GUARDA_MS);
        assertEquals("seguir jugando: el toque que venia no abre las reglas", JuegoPantalla.MESA, juego.pantalla());
    }

    /** Un saldo largo (o la letra grande en la tapa) encoge antes de tocar el rotulo «Ganadas». */
    @Test
    public void elSaldoNoTocaElRotuloDeGanadas() {
        try {
            for (String idioma : new String[]{"es-rMX", "en-rUS", "de-rDE"}) for (String pantalla : new String[]{"w360dp-h400dp-port-420dpi", "w411dp-h914dp-port-420dpi"})
                for (float letra : new float[]{1f, 1.3f}) for (int saldo : new int[]{100, 1250, 10000}) {
                    RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
                    RuntimeEnvironment.setFontScale(letra);
                    limpiar();
                    creditos(saldo);
                    app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("ganadas", 24).putInt("perdidas", 18).apply();
                    abrir(null);
                    float dp = act.getResources().getDisplayMetrics().density;
                    float hueco = (JuegoMedidasArnes.enPantalla((View) juego.cifraGanadas.getParent()).left - JuegoMedidasArnes.enPantalla(juego.saldo).right) / dp;
                    assertTrue(idioma + ", " + pantalla + ", letra " + letra + ", " + saldo + " creditos: quedan " + hueco + " dp", hueco >= 11.5f);
                }
        } finally {
            RuntimeEnvironment.setFontScale(1f);
        }
    }

    /** Con mas de 20 no se puede uno plantar y el boton de terminar cambia de rotulo: las reglas lo nombran como la mesa. */
    @Test
    public void lasReglasCuentanLoQuePasaConMasDe20ComoLaMesa() {
        String[][] ya = {{"es", "te plantas con m\u00e1s de 20", "si se ven"}, {"en", "stand with more than 20", "if shown"}, {"de", "h\u00e4ltst du mit mehr als 20", "falls zu sehen"}};
        for (String[] e : ya) {
            Context c = en(app, e[0]);
            String tres = c.getString(R.string.juego_reglas_3);
            assertFalse(tres, tres.contains(e[1]));
            assertTrue(tres, tres.contains(c.getString(R.string.juego_terminar)) && tres.contains(c.getString(R.string.juego_rendir)));
            assertTrue(c.getString(R.string.juego_reglas_8), c.getString(R.string.juego_reglas_8).contains(e[2]));   // en la tapa la mesa no las ensena
        }
    }

    /** La guarda es para el dedo: quien cambia de pantalla con un lector de pantalla o con Atras no espera nada. */
    @Test
    public void laGuardaDeLasPantallasNoRetrasaAQuienNoTocaConElDedo() {
        abrir(null);
        juego.filaTienda.performClick();
        assertEquals(JuegoPantalla.TIENDA, juego.pantalla());
        JuegoVistaArnes.disponer(act);
        // Sin dedo de por medio, lo que se toca despues se atiende al momento
        JuegoVistaArnes.tocar(act, juego.tienda.cartas.get(0), 0.5f, 0.5f);
        assertFalse("con 100 creditos no alcanza: tiembla y lo dice, sin hoja", juego.tienda.hojaAbierta());
        assertEquals(View.VISIBLE, juego.tienda.nota.getVisibility());
        act.onBackPressed();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        JuegoVistaArnes.disponer(act);
        juego.filaReglas.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null);
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
    }

    // ================================================================== la apuesta elegida

    /**
     * La apuesta se guardaba solo al tocar «Jugar»: quien elegia 50 y pasaba antes por las reglas, la tienda o el
     * mazo volvia con la de antes puesta sin que nada lo dijera (y quien bajaba de 100 a 5, con 100 otra vez).
     */
    @Test
    public void laApuestaElegidaSeRecuerdaAunqueSeSalgaDelVestibuloSinJugar() {
        abrir(null);
        assertEquals("de fabrica", 10, elegida());
        ficha(50).performClick();
        assertEquals(50, elegida());
        juego.filaReglas.performClick();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals("al volver de las reglas sigue puesta la que se eligio", 50, elegida());
        assertTrue(juego.lineaRival.getText().toString().contains(app.getString(R.string.juego_nivel_veterano)));
        juego.filaTienda.performClick();
        assertTrue(juego.atras());
        assertEquals("y al volver de la tienda", 50, elegida());
        juego.filaMazo.performClick();
        assertTrue(juego.atras());
        assertEquals("y del mazo", 50, elegida());
        // Tambien si se deja la app y se vuelve a abrir
        abrir(null);
        assertEquals("y al abrir la app otra vez", 50, elegida());

        // Al reves: quien venia jugando a 100 y baja a 5 no se encuentra otra vez con 100 (y el oponente maestro)
        limpiar();
        creditos(300);
        Prefs.ui(app).edit().putInt(JuegoPantalla.UI_APUESTA, 100).apply();
        abrir(null);
        assertEquals(100, elegida());
        ficha(5).performClick();
        juego.filaTienda.performClick();
        assertTrue(juego.atras());
        assertEquals("la apuesta bajada sigue bajada", 5, elegida());
        assertTrue(juego.lineaRival.getText().toString().contains(app.getString(R.string.juego_nivel_aprendiz)));
        // Una ficha que no alcanza no se elige ni se guarda
        limpiar();
        creditos(30);
        abrir(null);
        ficha(25).performClick();
        ficha(100).performClick();
        assertEquals(25, elegida());
        assertEquals(25, Prefs.ui(app).getInt(JuegoPantalla.UI_APUESTA, -1));
    }

    // ================================================================== la tienda en una pantalla pequena

    /** True si esa vista se ve entera en la ventana, por debajo de la barra de la pagina. */
    private boolean aLaVista(View v, ScrollView sv) {
        Rect r = JuegoMedidasArnes.enPantalla(v);
        return JuegoVistaArnes.visible(v) && r.top >= JuegoMedidasArnes.enPantalla(sv).top && r.bottom <= alto();
    }

    /**
     * Lo que la tienda dice tras comprar («Carta comprada. Ponla en tu mazo para usarla.») y su boton «Mi mazo» van
     * en la cabecera. En una pantalla pequena, comprando una carta de abajo, quedaban arriba, fuera de la vista; y lo
     * mismo el «te faltan N creditos» al tocar una carta que no alcanza. Ahora la pagina sube para ensenarlo.
     */
    @Test
    public void loQueLaTiendaDiceTrasComprarOSiNoAlcanzaQuedaALaVista() {
        String[] pantallas = {"w360dp-h400dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w411dp-h914dp-port-420dpi"};
        for (String pantalla : pantallas) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            // Comprar la ultima doble, con la pagina abajo del todo
            JuegoTienda t = tienda(400);
            ScrollView sv = desplazable(t.pagina());
            int recorrido = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
            sv.scrollTo(0, recorrido);
            JuegoVistaArnes.disponer(act);
            t.cartas.get(11).performClick();
            assertTrue(t.hojaAbierta());
            t.hojaComprar.performClick();
            JuegoVistaArnes.pasar(1300);
            JuegoVistaArnes.foto(act);                   // la pagina sube deslizando: se asienta al pintarse
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.foto(act);
            assertEquals(1, JuegoBanco.copias(app, JuegoCarta.doble(6)));
            String caso = pantalla + " (recorrido de la pagina: " + recorrido + " px)";
            assertTrue(caso + ": tras comprar, el aviso de la carta comprada queda a la vista", aLaVista(t.nota, sv));
            assertTrue(t.nota.getText().toString(), t.nota.getText().toString().contains(app.getString(R.string.juego_tienda_comprada, "\u00b16")));
            assertTrue(caso + ": y el boton «Mi mazo»", aLaVista(t.irMazo, sv));
            assertTrue(caso + ": y el saldo", aLaVista(t.saldo, sv));

            // Tocar una doble que no alcanza, con la pagina abajo del todo
            t = tienda(130);
            sv = desplazable(t.pagina());
            sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));
            JuegoVistaArnes.disponer(act);
            t.cartas.get(11).performClick();
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.foto(act);
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.foto(act);
            assertFalse(t.hojaAbierta());
            assertEquals(app.getString(R.string.juego_tienda_faltan_doble, 45), t.nota.getText().toString());
            assertTrue(caso + ": cuanto falta para la carta tocada queda a la vista", aLaVista(t.nota, sv));
        }
    }

    // ================================================================== el mazo, tras comprar

    /**
     * Se llega al mazo con la carta recien comprada fuera y el mazo completo: tocarla era el gesto natural y lo
     * primero que se recibia era un error. Ahora el mazo dice antes, sin tono de error, como se cambia una por otra.
     */
    @Test
    public void conElMazoCompletoYCartasFueraElMazoDiceAntesComoSeCambiaUna() {
        creditos(305);
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(1)));
        abrir(null);
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.disponer(act);
        JuegoMazo m = juego.mazo;
        JuegoCristal k = juego.ui.k;
        assertEquals(1, m.vistasFuera.size());
        assertEquals(10, m.dentro().size());
        String pista = app.getString(R.string.juego_mazo_cambiar);
        assertEquals("al llegar, con el mazo completo y una carta fuera", pista, m.nota.getText().toString());
        assertEquals("dicho sin tono de error", k.tenue, m.nota.getCurrentTextColor());
        assertTrue("y se ve", JuegoVistaArnes.visible(m.nota) && m.nota.getHeight() > 0);
        // Tocar la de fuera sigue diciendo que no cabe, ahora si como aviso
        m.vistasFuera.get(0).performClick();
        assertEquals(app.getString(R.string.juego_mazo_lleno, 10), m.nota.getText().toString());
        assertEquals(k.mal, m.nota.getCurrentTextColor());
        // Quitar una y meter la nueva: lo que falta, y despues que esta guardado
        m.vistasDentro.get(0).performClick();
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_mazo_faltan, 1, 1), m.nota.getText().toString());
        JuegoCartaView nueva = null;
        for (JuegoCartaView v : m.vistasFuera) if (JuegoCarta.negativa(1).equals(v.carta())) nueva = v;
        assertNotNull(nueva);
        nueva.performClick();
        assertEquals(app.getString(R.string.juego_mazo_guardado), m.nota.getText().toString());
        assertTrue(JuegoBanco.mazo(app).contains(JuegoCarta.negativa(1)));
        // Al volver a entrar, con otra carta fuera, lo vuelve a decir
        juego.mostrar(JuegoPantalla.MAZO);
        assertEquals(pista, juego.mazo.nota.getText().toString());

        // Sin cartas fuera no hay nada que cambiar: no dice nada
        limpiar();
        abrir(null);
        juego.mostrar(JuegoPantalla.MAZO);
        assertEquals(0, juego.mazo.vistasFuera.size());
        assertEquals("", juego.mazo.nota.getText().toString());

        // En los tres idiomas, y cada uno en el suyo
        String es = en(app, "es").getString(R.string.juego_mazo_cambiar), ingles = en(app, "en").getString(R.string.juego_mazo_cambiar), de = en(app, "de").getString(R.string.juego_mazo_cambiar);
        assertTrue(es.length() > 10 && ingles.length() > 10 && de.length() > 10);
        assertFalse(es.equals(ingles) || es.equals(de) || ingles.equals(de));
    }

    // ================================================================== «Jugar», a la vista en la tapa

    /**
     * En la tapa de un plegable de concha la cabecera y el panel de creditos llenan la pantalla, y «Jugar» quedaba
     * debajo: habia que desplazar en cada partida nueva. Ahora el vestibulo se abre desplazado lo justo para que el
     * panel de la apuesta quepa entero, con el saldo aun a la vista; donde ya cabia, no se mueve.
     */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void enLaTapaElVestibuloSeAbreConJugarALaVista() {
        abrir(null);
        ScrollView sv = desplazable(juego);
        assertNotNull(juego.jugar);
        Rect jugar = JuegoMedidasArnes.enPantalla(juego.jugar);
        assertTrue("«Jugar» se ve entero al abrir (de " + jugar.top + " a " + jugar.bottom + " px en una ventana de " + alto() + ")", jugar.top >= 0 && jugar.bottom <= alto());
        Rect saldo = JuegoMedidasArnes.enPantalla(juego.saldo);
        assertTrue("y el saldo sigue a la vista", saldo.top >= 0 && saldo.bottom <= alto());
        for (JuegoCifra f : juego.fichas) assertTrue("y las fichas de la apuesta", JuegoMedidasArnes.enPantalla(f).top >= 0 && JuegoMedidasArnes.enPantalla(f).bottom <= alto());
        assertTrue("desplazado lo justo: " + sv.getScrollY() + " px", sv.getScrollY() > 0 && sv.getScrollY() < alto() / 2);
        // Se puede seguir subiendo a mano hasta el principio
        sv.scrollTo(0, 0);
        JuegoVistaArnes.disponer(act);
        assertEquals(0, sv.getScrollY());

        // El panel de los creditos no sube hasta quedar bajo el marcador de pagina, que flota arriba a la derecha
        Rect marcador = pastillaDelMarcador();
        Rect creditos = JuegoMedidasArnes.enPantalla((View) juego.saldo.getParent().getParent());
        assertTrue("el panel de los creditos (desde " + creditos.top + " px) queda por debajo del marcador de pagina (hasta " + marcador.bottom + " px)", creditos.top >= marcador.bottom);

        // Con los creditos recien repuestos el panel de la apuesta es mas alto y no todo cabe: el aviso se ve entero,
        // nada queda bajo el marcador de pagina y «Jugar» al menos asoma
        limpiar();
        creditos(2);
        abrir(null);
        assertNotNull(juego.rescatado);
        Rect aviso = JuegoMedidasArnes.enPantalla(juego.rescatado);
        assertTrue("el aviso de los creditos repuestos se ve entero", aviso.top >= 0 && aviso.bottom <= alto());
        marcador = pastillaDelMarcador();
        creditos = JuegoMedidasArnes.enPantalla((View) juego.saldo.getParent().getParent());
        assertTrue("tampoco aqui sube el panel de los creditos bajo el marcador de pagina", creditos.top >= marcador.bottom);
        assertTrue("y «Jugar» asoma", JuegoMedidasArnes.enPantalla(juego.jugar).top < alto());

        // Con una partida a medias ya cabia «Continuar partida»: no se mueve
        limpiar();
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        abrir(null);
        assertNotNull(juego.continuar);
        assertEquals(0, desplazable(juego).getScrollY());
        Rect continuar = JuegoMedidasArnes.enPantalla(juego.continuar);
        assertTrue(continuar.top >= 0 && continuar.bottom <= alto());
    }

    /** La pastilla del marcador de pagina (lo que se ve de el), en px de la ventana. */
    private Rect pastillaDelMarcador() {
        JuegoMarcador m = JuegoVistaArnes.paginador(act).marcador();
        return JuegoMedidasArnes.enPantalla(m, m.rectPastilla());
    }

    /** En un telefono alto todo cabia ya: el vestibulo se abre arriba del todo, como siempre. */
    @Test
    public void dondeJugarYaCabiaElVestibuloNoSeMueve() {
        for (String pantalla : new String[]{"w411dp-h914dp-port-420dpi", "w360dp-h640dp-port-420dpi", "w750dp-h832dp-port-420dpi"}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            limpiar();
            abrir(null);
            assertEquals(pantalla, 0, desplazable(juego).getScrollY());
            Rect jugar = JuegoMedidasArnes.enPantalla(juego.jugar);
            assertTrue(pantalla, jugar.top >= 0 && jugar.bottom <= alto());
        }
    }

    // ================================================================== como se juega

    /** Las reglas explicaban el juego, pero no como leer la mesa de ahora: una tarjeta mas lo cuenta, en los tres idiomas. */
    @Test
    public void lasReglasExplicanComoLeerLaMesa() {
        abrir(null);
        juego.filaReglas.performClick();
        JuegoVistaArnes.disponer(act);
        String titulo = app.getString(R.string.juego_reglas_8_t), texto = app.getString(R.string.juego_reglas_8);
        assertNotNull("la tarjeta «" + titulo + "» esta en la pantalla de las reglas", JuegoVistaArnes.conTexto(juego, titulo));
        assertNotNull(JuegoVistaArnes.conTexto(juego, texto));
        // Las demas siguen ahi, con sus datos (precios, creditos de salida)
        assertNotNull(JuegoVistaArnes.conTexto(juego, app.getString(R.string.juego_reglas_1_t)));
        assertNotNull(JuegoVistaArnes.conTexto(juego, app.getString(R.string.juego_reglas_6, JuegoBanco.PRECIO_RESTA, JuegoBanco.PRECIO_DOBLE)));
        assertNotNull(JuegoVistaArnes.conTexto(juego, app.getString(R.string.juego_reglas_7, JuegoBanco.CREDITOS_INICIALES)));
        // Cuenta lo que hay en la mesa: de quien es cada panel, el total, quien va por delante, las rondas, la
        // etiqueta de estado, la mano del oponente, los accesos y que salir no pierde la partida
        String es = en(app, "es").getString(R.string.juego_reglas_8).toLowerCase(new Locale("es"));
        for (String trozo : new String[]{"tu panel", "oponente", "total", "por delante", "rondas ganadas", "turno", "plantado", "m\u00e1s de 20", "boca abajo", "\u00ab?\u00bb", "altavoz", "se guarda"}) {
            assertTrue("en espa\u00f1ol dice «" + trozo + "»: " + es, es.contains(trozo));
        }
        String ingles = en(app, "en").getString(R.string.juego_reglas_8), de = en(app, "de").getString(R.string.juego_reglas_8);
        assertTrue(ingles, ingles.contains("Your panel") && ingles.contains("face-down") && ingles.contains("saved"));
        assertTrue(de, de.contains("Dein Feld") && de.contains("verdeckten") && de.contains("gespeichert"));
        assertFalse(en(app, "es").getString(R.string.juego_reglas_8_t).equals(en(app, "en").getString(R.string.juego_reglas_8_t)));
        assertFalse(en(app, "de").getString(R.string.juego_reglas_8_t).equals(en(app, "en").getString(R.string.juego_reglas_8_t)));
    }

    /** Los dos textos nuevos (la pista del mazo y la tarjeta de las reglas) se leen a 4,5:1 o mas en los ocho temas, medido sobre lo pintado. */
    @Test
    public void losTextosNuevosSeLeenEnLosOchoTemas() {
        java.util.List<String> fallos = new java.util.ArrayList<>();
        int temas = 0;
        for (Themes.Theme tema : Themes.ALL) {
            limpiar();
            Prefs.get(app).edit().putString(Prefs.THEME, tema.id).apply();
            creditos(305);
            assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(1)));
            abrir(null);
            juego.mostrar(JuegoPantalla.MAZO);
            JuegoVistaArnes.disponer(act);
            assertEquals(app.getString(R.string.juego_mazo_cambiar), juego.mazo.nota.getText().toString());
            JuegoMedidasArnes.Medida pista = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(act), JuegoMedidasArnes.enPantalla(juego.mazo.nota));
            if (pista.contraste < 4.5) fallos.add(tema.id + ": la pista del mazo, " + pista);
            juego.mostrar(JuegoPantalla.REGLAS);
            JuegoVistaArnes.disponer(act);
            ScrollView sv = desplazable(juego);
            android.widget.TextView texto = JuegoVistaArnes.conTexto(juego, app.getString(R.string.juego_reglas_8));
            assertNotNull(texto);
            traer(sv, texto);
            Rect r = JuegoMedidasArnes.enPantalla(texto);
            assertTrue(tema.id + ": la tarjeta, entera en pantalla", r.top >= JuegoMedidasArnes.enPantalla(sv).top && r.bottom <= alto());
            JuegoMedidasArnes.Medida regla = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(act), r);
            if (regla.contraste < 4.5) fallos.add(tema.id + ": la tarjeta de como leer la mesa, " + regla);
            System.out.println("INICIO legible " + tema.id + ": pista del mazo " + pista + "; tarjeta de las reglas " + regla);
            temas++;
        }
        assertEquals("los ocho temas", 8, temas);
        assertTrue(fallos.toString(), fallos.isEmpty());
    }

    /**
     * Las reglas abiertas desde la mesa vuelven a la misma partida con Atras. Si entre medias se giraba o se plegaba
     * el telefono (la actividad se rehace), Atras llevaba al vestibulo: el dato no se guardaba con el estado.
     */
    @Test
    public void lasReglasAbiertasDesdeLaMesaVuelvenAEllaTambienTrasUnGiro() {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        abrir(null);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        int total = juego.mesa.partida().total(H);
        juego.mesa.acceso[JuegoAcceso.REGLAS].performClick();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        girar();
        assertEquals("tras el giro se sigue en las reglas", JuegoPantalla.REGLAS, juego.pantalla());
        assertTrue(juego.atras());
        assertEquals("y Atras vuelve a la mesa, no al vestibulo", JuegoPantalla.MESA, juego.pantalla());
        JuegoVistaArnes.disponer(act);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        assertEquals("a la misma partida", total, juego.mesa.partida().total(H));

        // Abiertas desde el vestibulo, con giro o sin el, vuelven al vestibulo (aunque haya una partida a medias)
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        juego.filaReglas.performClick();
        girar();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        // Y el dato no se queda pegado: de las reglas (desde la mesa) a la mesa, y de ahi Atras va al vestibulo
        juego.mostrar(JuegoPantalla.MESA);
        juego.mesa.acceso[JuegoAcceso.REGLAS].performClick();
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        girar();
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
    }
}
