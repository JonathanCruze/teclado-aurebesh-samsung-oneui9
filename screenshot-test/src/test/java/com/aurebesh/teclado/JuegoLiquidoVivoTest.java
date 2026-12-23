package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.PowerManager;
import android.view.View;
import android.widget.Button;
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

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Que el liquido este vivo de verdad en un telefono, y solo cuando toca. Las demas pruebas del liquido pintan las
 * vistas a mano (draw), que repinta siempre; aqui se mira lo que en un telefono lo hace moverse: que cada paso del
 * reloj de la mesa PIDA repintar los dos paneles, las cuatro cartas de mano y los dos botones.
 *
 * <ul>
 * <li>Cada paso del reloj deja pendientes de repintar las ocho vistas; con el reloj parado, ninguna.</li>
 * <li>Si el reloj se para solo (se quitan las animaciones del sistema, o el ahorro de bateria entra sin aviso),
 * vuelve en cuanto puede, sin salir de la mesa; y al salir de la mesa no se queda nadie mirando.</li>
 * <li>Un cristal nace apagado, como su estado: el de una vista apagada sin ventana se pinta apagado desde el
 * principio, tambien dentro de la onda de pulsacion.</li>
 * <li>El destello de la pista es de una sola vez: no queda vivo al salir de la mesa.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoVivoTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;
    private static final float DP = 2.625f;

    private Application app;
    private ActivityController<MainActivity> ctl;
    private MainActivity actividad;

    @Before
    public void setUp() throws Exception {
        app = (Application) RuntimeEnvironment.getApplication();
        escalaDeAnimaciones(1f);                         // otra clase de pruebas pudo dejarlas apagadas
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

    /** La mesa con la mano +3, -2, +-4, +5; le toca al jugador, con 7: los dos botones se pueden tocar. */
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

    // ================================================================== cada paso pide repintar

    /** En el callback de la onda de un boton: cuenta las invalidaciones que le llegan y se las pasa al boton, como si no estuviera. */
    private static final class Espia implements Drawable.Callback {
        final View vista;
        int veces;

        Espia(View vista) { this.vista = vista; }

        @Override public void invalidateDrawable(Drawable quien) {
            veces++;
            vista.invalidateDrawable(quien);
        }

        @Override public void scheduleDrawable(Drawable quien, Runnable que, long cuando) { vista.scheduleDrawable(quien, que, cuando); }

        @Override public void unscheduleDrawable(Drawable quien, Runnable que) { vista.unscheduleDrawable(quien, que); }
    }

    /**
     * Da esos pasos del reloj, pintando la actividad entera antes de cada uno (todo queda limpio), y cuenta en
     * cuantos de ellos quedo pendiente de repintar cada vista, cuantas invalidaciones llegaron a cada boton desde su
     * cristal y, lo ultimo, en cuantos la peticion subio hasta la mesa.
     */
    private int[] pasos(JuegoMesa m, View[] vistas, Espia[] espias, int cuantos) {
        int[] veces = new int[vistas.length + espias.length + 1];
        for (int paso = 0; paso < cuantos; paso++) {
            JuegoVistaArnes.foto(actividad);
            for (int i = 0; i < vistas.length; i++) assertFalse("recien pintada, la vista " + i + " esta limpia", vistas[i].isDirty());
            int[] antes = new int[espias.length];
            for (int i = 0; i < espias.length; i++) antes[i] = espias[i].veces;
            JuegoVistaArnes.pasar(JuegoTablero.PASO_MS);
            for (int i = 0; i < vistas.length; i++) if (vistas[i].isDirty()) veces[i]++;
            for (int i = 0; i < espias.length; i++) veces[vistas.length + i] += espias[i].veces - antes[i];
            if (m.isDirty()) veces[veces.length - 1]++;
        }
        return veces;
    }

    /**
     * Lo unico que mueve el liquido en un telefono son tres invalidaciones: la del panel, la de la carta y la del
     * cristal de cada boton, que llega a su vista a traves de la onda de pulsacion. Si una se pierde, el liquido se
     * queda congelado en el telefono aunque pintado a mano se siga viendo moverse.
     */
    @Test
    public void cadaPasoDelRelojPideRepintarLosDosPanelesLasCuatroCartasYLosDosBotones() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertTrue(m.goteando() && m.plantar.isEnabled() && m.terminar.isEnabled());
        View[] vistas = {m.panel[H], m.panel[RIVAL], m.cartas[0], m.cartas[1], m.cartas[2], m.cartas[3]};
        String[] nombres = {"el panel del jugador", "el panel del rival", "la carta 0", "la carta 1", "la carta 2", "la carta 3",
                "Plantarse", "Terminar turno", "la mesa"};
        for (int i = 2; i < vistas.length; i++) assertNotNull(nombres[i] + " lleva liquido", ((JuegoCartaView) vistas[i]).liquido());
        Button[] botones = {m.plantar, m.terminar};
        Espia[] espias = new Espia[2];
        for (int i = 0; i < 2; i++) {
            // La cadena: el cristal avisa a la onda que lo envuelve y la onda, al boton
            Drawable onda = botones[i].getBackground();
            assertTrue(nombres[6 + i] + ": su fondo es la onda", onda instanceof RippleDrawable);
            assertSame(nombres[6 + i] + ": dentro de la onda va su cristal", m.cristalBoton[i], ((RippleDrawable) onda).getDrawable(0));
            assertNotNull(m.cristalBoton[i].liquido());
            assertSame(nombres[6 + i] + ": el cristal avisa a la onda", onda, m.cristalBoton[i].getCallback());
            assertSame(nombres[6 + i] + ": la onda avisa al boton", botones[i], onda.getCallback());
            espias[i] = new Espia(botones[i]);
            onda.setCallback(espias[i]);
        }
        // La onda de un boton anima su fondo un momento despues de cada cambio de estado: se la deja acabar
        for (int n = 0; n < 4; n++) {
            JuegoVistaArnes.foto(actividad);
            JuegoVistaArnes.pasar(200);
        }

        // De control: con el reloj parado nadie pide repintar nada
        m.parar();
        for (int n = 0; n < 4; n++) {
            JuegoVistaArnes.foto(actividad);
            JuegoVistaArnes.pasar(200);
        }
        int[] parado = pasos(m, vistas, espias, 10);
        for (int i = 0; i < parado.length; i++) assertEquals("con el reloj parado, " + nombres[i] + " no pide repintarse", 0, parado[i]);

        // En marcha: cada paso, cada una de las ocho
        m.arrancar();
        assertTrue(m.goteando());
        for (int n = 0; n < 4; n++) {
            JuegoVistaArnes.foto(actividad);
            JuegoVistaArnes.pasar(200);
        }
        int cuantos = 20;
        int[] veces = pasos(m, vistas, espias, cuantos);
        for (int i = 0; i < veces.length; i++) {
            assertEquals(cuantos + " pasos del reloj: " + nombres[i] + " tiene que pedir repintarse en cada uno", cuantos, veces[i]);
        }
        // Y lo pedido se pinta distinto: la peticion no es en vano
        Bitmap antes = JuegoVistaArnes.foto(actividad);
        JuegoVistaArnes.pasar(3000);
        Bitmap despues = JuegoVistaArnes.foto(actividad);
        for (int i = 0; i < 8; i++) {
            View v = i < 6 ? vistas[i] : botones[i - 6];
            android.graphics.Rect z = JuegoMedidasArnes.enPantalla(v);
            int distintos = 0;
            for (int y = z.top; y < z.bottom; y += 2) for (int x = z.left; x < z.right; x += 2) if (antes.getPixel(x, y) != despues.getPixel(x, y)) distintos++;
            assertTrue(nombres[i] + ": a los tres segundos se pinta distinto (" + distintos + " puntos)", distintos > 100);
        }
    }

    // ================================================================== el reloj que se para solo

    private static double[] fases(JuegoMesa m) {
        double[] f = new double[4 + m.cartas.length];
        f[0] = m.panel[H].liquido().fase();
        f[1] = m.panel[RIVAL].liquido().fase();
        f[2] = m.cristalBoton[0].liquido().fase();
        f[3] = m.cristalBoton[1].liquido().fase();
        for (int i = 0; i < m.cartas.length; i++) f[4 + i] = m.cartas[i].liquido() == null ? -1 : m.cartas[i].liquido().fase();
        return f;
    }

    private static void enMarcha(String donde, JuegoMesa m) {
        assertTrue(donde + ": el reloj del liquido no esta en marcha", m.goteando());
        assertTrue(donde + ": los paneles no se mueven", m.panel[H].moviendo() && m.panel[RIVAL].moviendo());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(1000);
        double[] despues = fases(m);
        for (int i = 0; i < antes.length; i++) {
            if (antes[i] < 0) continue;
            double d = despues[i] - antes[i];
            if (d < 0) d += JuegoCristal.Liquido.BUCLE_MS;
            assertTrue(donde + ": el liquido " + i + " no avanza: " + d, d > 150 && d < 2500);
        }
    }

    private static void parado(String donde, JuegoMesa m) {
        assertFalse(donde + ": el reloj del liquido sigue en marcha", m.goteando());
        assertFalse(donde + ": un panel sigue marcado como moviendose", m.panel[H].moviendo() || m.panel[RIVAL].moviendo());
        for (JuegoCartaView c : m.cartas) assertFalse(donde + ": una carta sigue marcada como moviendose", c.moviendo());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(1000);
        double[] despues = fases(m);
        for (int i = 0; i < antes.length; i++) assertEquals(donde + ": el liquido " + i + " sigue avanzando", antes[i], despues[i], 0.0);
    }

    /**
     * De quitar las animaciones del sistema no hay aviso, y el del ahorro de bateria puede no llegar: el reloj lo
     * mira cada dos segundos y se para. Parado tiene que seguir mirando: cuando ya puede, vuelve solo, sin que el
     * jugador tenga que salir de la mesa y volver a entrar.
     */
    @Test
    public void siElRelojSeParaSoloVuelveEnCuantoPuedeSinSalirDeLaMesa() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        enMarcha("de partida", m);
        escalaDeAnimaciones(0f);
        JuegoVistaArnes.pasar(2200);
        parado("con las animaciones del sistema quitadas", m);
        escalaDeAnimaciones(1f);
        JuegoVistaArnes.pasar(2500);
        enMarcha("al volver las animaciones, sin salir de la mesa", m);

        // El ahorro de bateria entra y sale sin que llegue su aviso
        PowerManager pm = (PowerManager) actividad.getSystemService(Context.POWER_SERVICE);
        Shadows.shadowOf(pm).setIsPowerSaveMode(true);
        JuegoVistaArnes.pasar(2200);
        parado("en ahorro de bateria, sin aviso", m);
        JuegoVistaArnes.pasar(7000);
        parado("y mientras dure", m);
        Shadows.shadowOf(pm).setIsPowerSaveMode(false);
        JuegoVistaArnes.pasar(2500);
        enMarcha("al salir del ahorro de bateria, sin aviso", m);
    }

    /** Lo mismo si al llegar a la mesa ya no podia moverse: arranca en cuanto puede. */
    @Test
    public void siAlLlegarALaMesaNoPodiaMoverseArrancaEnCuantoPuede() throws Exception {
        escalaDeAnimaciones(0f);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        parado("con las animaciones quitadas desde antes de llegar", m);
        escalaDeAnimaciones(1f);
        JuegoVistaArnes.pasar(2500);
        enMarcha("al volver las animaciones", m);
    }

    /** Parado y mirando, pero ya fuera de la mesa: nadie se queda mirando, y el liquido no arranca donde no se ve. */
    @Test
    public void fueraDeLaMesaNadieSeQuedaMirandoSiYaPuedeMoverse() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        escalaDeAnimaciones(0f);
        JuegoVistaArnes.pasar(2200);
        parado("con las animaciones quitadas", m);
        // A la pagina de ajustes: la mesa sigue en la ventana, pero ya no se ve
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        escalaDeAnimaciones(1f);
        JuegoVistaArnes.pasar(7000);
        parado("en la pagina de ajustes, con las animaciones de vuelta", m);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        enMarcha("de vuelta en la mesa", m);
        // La app en segundo plano
        escalaDeAnimaciones(0f);
        JuegoVistaArnes.pasar(2200);
        parado("otra vez sin animaciones", m);
        ctl.pause();
        JuegoVistaArnes.idle();
        escalaDeAnimaciones(1f);
        JuegoVistaArnes.pasar(7000);
        parado("con la app en segundo plano", m);
        ctl.resume();
        JuegoVistaArnes.idle();
        enMarcha("de vuelta de la pausa", m);
        // Y destruida la actividad
        escalaDeAnimaciones(0f);
        JuegoVistaArnes.pasar(2200);
        parado("sin animaciones por tercera vez", m);
        ctl.pause().stop().destroy();
        JuegoVistaArnes.idle();
        escalaDeAnimaciones(1f);
        JuegoVistaArnes.pasar(7000);
        parado("destruida la actividad", m);
    }

    // ================================================================== el cristal apagado desde que nace

    private static Bitmap pintar(JuegoCristal.Vidrio v, int base, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(base);
        v.draw(cv);
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n;
    }

    /**
     * El estado con el que nace un Drawable es el vacio, y el vacio es justo el de una vista corriente apagada, sin
     * foco y sin ventana: como no es un cambio, nadie avisa al cristal (y la onda que lo envuelve tampoco se lo
     * pasa). Tiene que pintarse apagado desde el principio: con el velo y sin su liquido.
     */
    @Test
    public void elCristalDeUnaVistaApagadaNaceApagadoAunqueSuEstadoSeaElVacio() {
        JuegoUi ui = new JuegoUi(app, new AppPalette(Themes.NOCHE));
        JuegoCristal k = ui.k;
        int w = Math.round(120 * DP), h = Math.round(60 * DP);

        // Suelto: con el estado vacio esta apagado, antes y despues de decirselo
        JuegoCristal.Vidrio suelto = k.vidrio(16 * DP, k.cartaNeutra, true);
        suelto.liquido(k.liquidoBoton(false, 0));
        suelto.setBounds(0, 0, w, h);
        suelto.setState(new int[0]);
        assertTrue("con el estado vacio (sin \"enabled\") el cristal esta apagado", suelto.apagado());
        JuegoCristal.Vidrio apagadoSinLiquido = k.vidrio(16 * DP, k.cartaNeutra, true);
        apagadoSinLiquido.setBounds(0, 0, w, h);
        apagadoSinLiquido.setState(new int[]{android.R.attr.state_window_focused});
        assertTrue(apagadoSinLiquido.apagado());
        Bitmap vacio = pintar(suelto, k.fondo, w, h);
        assertEquals("y se pinta como cualquier cristal apagado: con el velo y sin liquido", 0, distintos(vacio, pintar(apagadoSinLiquido, k.fondo, w, h)));
        suelto.setState(new int[]{android.R.attr.state_enabled});
        assertFalse("encendido, ya no", suelto.apagado());
        assertTrue("y se pinta distinto", distintos(vacio, pintar(suelto, k.fondo, w, h)) > w * h / 4);
        suelto.setState(new int[0]);
        assertTrue("y otra vez apagado al volver al estado vacio", suelto.apagado());
        assertEquals(0, distintos(vacio, pintar(suelto, k.fondo, w, h)));

        // De fondo de una vista apagada que aun no esta en ninguna ventana: directamente y dentro de la onda
        View directa = new View(app);
        directa.setEnabled(false);
        assertEquals("una vista corriente apagada, sin foco y sin ventana: el estado vacio", 0, directa.getDrawableState().length);
        JuegoCristal.Vidrio uno = k.vidrio(16 * DP, k.cartaNeutra, true);
        directa.setBackground(uno);
        assertTrue("de fondo de una vista apagada, el cristal nace apagado", uno.apagado());
        View conOnda = new View(app);
        conOnda.setEnabled(false);
        JuegoCristal.Vidrio dos = k.vidrio(16 * DP, k.relleno, true);
        conOnda.setBackground(ui.conOnda(dos, 16 * DP));
        assertTrue("y dentro de la onda de pulsacion, que no le pasa un estado que no cambia, tambien", dos.apagado());

        // Una vista encendida lo enciende, y luego apagarla y encenderla llega como siempre
        View viva = new View(app);
        JuegoCristal.Vidrio tres = k.vidrio(16 * DP, k.cartaNeutra, true);
        viva.setBackground(ui.conOnda(tres, 16 * DP));
        assertFalse("de fondo de una vista encendida, encendido", tres.apagado());
        viva.setEnabled(false);
        assertTrue(tres.apagado());
        viva.setEnabled(true);
        assertFalse(tres.apagado());
        // Los paneles de la mesa (vistas encendidas) siguen encendidos
        JuegoTablero panel = new JuegoTablero(ui, H);
        assertFalse("un panel no nace apagado", ((JuegoCristal.Vidrio) panel.getBackground()).apagado());
    }

    // ================================================================== el destello de la pista

    /** La mesa con 17 y un +3 en la mano: la pista marca esa carta. */
    private JuegoMesa mesaConPista() {
        Prefs.get(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,4,6", false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "9", false);
        assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE, h, r));
        Prefs.get(app).edit().putString(Prefs.THEME, Themes.NOCHE.id).putString(Prefs.HINT_MODE, "on").apply();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        actividad = ctl.get();
        JuegoVistaArnes.disponer(actividad);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(actividad);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(actividad);
        assertTrue(juego.mesa.cartas[0].senalada());
        return juego.mesa;
    }

    /** Hace aparecer la pista de nuevo: da su destello. */
    private static void destellar(JuegoCartaView c) {
        c.senalar(false);
        c.senalar(true);
        assertTrue("al aparecer, la pista destella", c.destellando());
    }

    /**
     * El destello con el que aparece la pista es una animacion de una sola vez. Al salir de la mesa no queda viva:
     * si la mesa se quita de la ventana (al vestibulo, al destruirse la actividad) se corta en el acto; si solo
     * deja de verse (otra pagina, la app en segundo plano) se acaba sola en lo que dura y no vuelve a empezar.
     */
    @Test
    public void elDestelloDeLaPistaNoQuedaVivoAlSalirDeLaMesa() {
        // Al vestibulo
        JuegoMesa m = mesaConPista();
        JuegoCartaView carta = m.cartas[0];
        destellar(carta);
        JuegoPantalla juego = JuegoVistaArnes.paginador(actividad).juego();
        assertTrue(juego.atras());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertFalse("al vestibulo: la mesa sale de la ventana y el destello se corta", carta.destellando());
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS * 3);
        assertFalse(carta.destellando());
        ctl.pause().stop().destroy();

        // A otra pagina y con la app en segundo plano: se acaba solo y no vuelve
        m = mesaConPista();
        carta = m.cartas[0];
        destellar(carta);
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 100);
        assertFalse("en otra pagina, pasado lo que dura, el destello ha acabado", carta.destellando());
        JuegoVistaArnes.pasar(5000);
        assertFalse("y no vuelve a empezar", carta.destellando());
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        assertTrue("de vuelta, la pista sigue puesta", carta.senalada());
        assertFalse("en reposo: volver a la mesa no la hace destellar otra vez", carta.destellando());
        destellar(carta);
        ctl.pause();
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 100);
        assertFalse("con la app en segundo plano, igual", carta.destellando());
        ctl.resume();
        JuegoVistaArnes.idle();
        assertFalse(carta.destellando());

        // Destruida la actividad a medio destello
        destellar(carta);
        ctl.pause().stop().destroy();
        assertFalse("destruida la actividad, el destello se corta", carta.destellando());
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS * 3);
        assertFalse(carta.destellando());
    }
}
