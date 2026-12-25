package com.aurebesh.teclado;

import android.app.Application;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.View;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * La racha del modo zen: las partidas sin apuesta que el jugador lleva ganadas seguidas. Que cada partida acabada
 * cuenta una sola vez y las dejadas a medias y las que van con apuesta no la tocan; que se ve junto a los puntos del
 * jugador, solo en el modo zen y con una o mas, sin pisar ni mover nada; y lo que oye un lector de pantalla.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoRachaTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final String CLAVE = "racha_libre", MANO = "p3,n2,d4,p5", SUYA = "p2,n1,p1,p4";
    /** Las disposiciones de la mesa zen: telefono, tapa, telefono pequeno, apaisado, plegable de las dos formas y tabletas. */
    private static final String[] TAMANOS = {"411x960", "360x400", "360x640", "914x411", "750x832", "832x750", "800x1280", "1280x800"};
    private static final int[] NUMEROS = {1, 9, 10, 99, 100, 999};

    private Application app;
    private ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        RuntimeEnvironment.setFontScale(1f);
        animaciones(1f);
    }

    private static void animaciones(float escala) {
        try {
            android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().commit();
        Prefs.ui(app).edit().clear().commit();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
        animaciones(0f);                                 // con el cristal quieto, dos capturas de lo mismo son iguales
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private SharedPreferences datos() { return app.getSharedPreferences(JuegoBanco.ARCHIVO, 0); }

    private int racha() { return JuegoBanco.racha(app); }

    private void racha(int n) { datos().edit().putInt(CLAVE, n).commit(); }

    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(abierta.get()).juego(); }

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String mesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, mesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    // Los estados de la mesa que se miran
    private static final int MI_TURNO = 0, SU_TURNO = 1, SOBRE = 2, LLENA = 3, VEINTE = 4, PLANTADO = 5, A_PUNTO_DE_GANAR = 6, A_PUNTO_DE_PERDER = 7;

    /** Deja guardada una partida en ese estado: sin apuesta o, con {@code apuesta}, por esos creditos. */
    private void guardada(int cual, int apuesta) {
        JuegoMedidasArnes.Lado h = lado(MANO, "0000", "7,6", false, 1), r = lado(SUYA, "0100", "9,3", false, 0);
        int fase = JuegoPartida.FASE_DECIDIR, turno = H, ronda = 2;
        switch (cual) {
            case SU_TURNO: h = lado(MANO, "1000", "7,3,p3", false, 1); fase = JuegoPartida.FASE_ROBAR; turno = EL; break;
            case SOBRE: h = lado(MANO, "0000", "9,8,5", false, 1); r = lado(SUYA, "0100", "10,7", true, 1); ronda = 3; break;
            case LLENA: h = lado("p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,8", false, 1); r = lado(SUYA, "0101", "3,1,2,p1,1,4,n1", true, 1); ronda = 3; break;
            case VEINTE: h = lado(MANO, "0000", "10,10", false, 1); break;
            case PLANTADO: h = lado(MANO, "1000", "9,6,p3", true, 1); fase = JuegoPartida.FASE_ROBAR; turno = EL; break;
            case A_PUNTO_DE_GANAR: h = lado(MANO, "0000", "10,9", false, 2); r = lado(SUYA, "1010", "10,6", true, 2); ronda = 5; break;
            case A_PUNTO_DE_PERDER: h = lado(MANO, "0000", "10,9,3", false, 2); r = lado(SUYA, "1010", "10,9", true, 2); ronda = 5; break;
            default: break;
        }
        assertNotNull("un estado posible: " + cual, JuegoMedidasArnes.estado(app, apuesta == 0 ? 5 : apuesta, fase, turno, false, ronda, H, h, r));
        if (apuesta == 0) datos().edit().remove("apuesta").putInt("creditos", 100).putBoolean("libre", true).commit();
    }

    private JuegoMesa abrir() {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, Themes.ESTELAR.id).putString(Prefs.HINT_MODE, "on").commit();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(abierta.get()).mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego().mesa);
        return juego().mesa;
    }

    /** La mesa del modo zen en ese estado, con esa racha. */
    private JuegoMesa zen(int cual, int racha) {
        limpiar();
        guardada(cual, 0);
        JuegoBanco.ponerChill(app, true);
        if (racha != 0) racha(racha);
        JuegoMesa m = abrir();
        assertTrue(m.chill);
        return m;
    }

    /** Acaba la partida: gana o pierde quien juega, segun el estado de partida. */
    private static void acabar(JuegoMesa m) {
        (m.partida().total(H) > JuegoPartida.OBJETIVO ? m.terminar : m.plantar).performClick();
        JuegoVistaArnes.pasar(1500);
        assertTrue("la partida ha acabado", m.partida().terminada());
    }

    private void pantalla(String wh) {
        String[] t = wh.split("x");
        int w = Integer.parseInt(t[0]), h = Integer.parseInt(t[1]);
        RuntimeEnvironment.setQualifiers("es-rMX-w" + w + "dp-h" + h + "dp-" + (w > h ? "land" : "port") + "-420dpi");
    }

    // ================================================================== la cuenta

    @Test
    public void ganarSumaUnaYPerderLaDejaACero() {
        assertEquals("quien llega sin el dato empieza en cero", 0, racha());
        for (int i = 1; i <= 3; i++) {
            guardada(A_PUNTO_DE_GANAR, 0);
            JuegoBanco.ponerChill(app, true);
            acabar(abrir());
            assertEquals(i, racha());
        }
        guardada(A_PUNTO_DE_PERDER, 0);
        acabar(abrir());
        assertEquals(0, racha());
        assertEquals("ni las ganadas ni las perdidas de siempre se enteran", 0, JuegoBanco.ganadas(app) + JuegoBanco.perdidas(app));
        assertEquals(100, JuegoBanco.creditos(app));
        assertFalse("y no queda partida abierta", JuegoBanco.enJuego(app));
    }

    @Test
    public void laPartidaQueSeDejaAMediasNoLaCambia() {
        JuegoMesa m = zen(MI_TURNO, 4);
        String antes = datos().getString("partida", null);
        // Salir con la flecha y volver
        juego().mostrar(JuegoPantalla.VESTIBULO);
        assertEquals(4, racha());
        juego().mostrar(JuegoPantalla.MESA);
        // Cerrar la app y abrirla
        abrir();
        assertEquals(4, racha());
        assertEquals("es la misma partida", antes, datos().getString("partida", null));
        // La mesa que se duerme
        m = juego().mesa;
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS + 2000);
        assertTrue(m.dormida());
        assertEquals(4, racha());
        // Apagar el modo zen con ella a medias
        juego().ponerChill(false);
        assertEquals(4, racha());
        // Dejarla del todo y empezar una con apuesta
        juego().confirmarAbandono(juego().mesa == null ? null : juego().mesa.partida());
        assertFalse(JuegoBanco.enJuego(app));
        assertEquals(4, racha());
        assertTrue(juego().empezar(25));
        assertEquals(4, racha());
        // Y una con apuesta sin haber cerrado la otra
        limpiar();
        racha(4);
        guardada(MI_TURNO, 0);
        assertNotNull(JuegoBanco.empezar(app, 25, new Random(3)));
        assertEquals(4, racha());
        // Ni una que no se puede leer
        limpiar();
        racha(4);
        datos().edit().putBoolean("libre", true).putString("partida", "{roto").commit();
        assertNull(JuegoBanco.partidaEnCurso(app));
        JuegoBanco.cerrarLibre(app);
        assertEquals(4, racha());
    }

    @Test
    public void lasPartidasConApuestaNoLaTocan() {
        for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) for (int cual : new int[]{A_PUNTO_DE_GANAR, A_PUNTO_DE_PERDER}) {
            limpiar();
            guardada(cual, 25);
            datos().edit().putInt("tableros", 6).putInt("tablero", tablero).putInt(CLAVE, 6).commit();
            JuegoMesa m = abrir();
            assertEquals(tablero, m.tablero);
            assertNull("fuera del modo zen ni siquiera hay vista", m.racha);
            acabar(m);
            assertEquals(1, JuegoBanco.ganadas(app) + JuegoBanco.perdidas(app));
            assertEquals(6, racha());
        }
        // Abandonada
        limpiar();
        racha(6);
        JuegoPartida p = JuegoBanco.empezar(app, 25, new Random(3));
        p.avanzar();
        p.abandonar();
        JuegoBanco.liquidar(app, p);
        assertEquals(6, racha());
    }

    /** Una partida con apuesta empezada antes de encender el modo zen se acaba en su mesa: la racha se ve, pero no cuenta. */
    @Test
    public void unaConApuestaAcabadaEnLaMesaZenTampocoCuenta() {
        guardada(A_PUNTO_DE_PERDER, 25);
        racha(6);
        JuegoBanco.ponerChill(app, true);
        JuegoMesa m = abrir();
        assertTrue(m.chill && !m.libre);
        acabar(m);
        assertEquals(6, racha());
        // Y en ningun tamano pisa la ficha de la apuesta ni "Abandonar", que alli siguen
        for (float letra : new float[]{1f, 1.3f}) for (String t : TAMANOS) for (int n : new int[]{3, 999}) {
            RuntimeEnvironment.setFontScale(letra);
            pantalla(t);
            limpiar();
            guardada(MI_TURNO, 100);
            racha(n);
            JuegoBanco.ponerChill(app, true);
            m = abrir();
            JuegoVistaArnes.disponer(abierta.get());
            assertEquals(View.VISIBLE, m.datoApuesta.getVisibility());
            if (m.racha.getVisibility() != View.VISIBLE) {
                System.out.println("NO CABE CON APUESTA " + t + " x" + letra + " racha " + n);
                continue;
            }
            Rect r = JuegoMedidasArnes.enPantalla(m.racha);
            float dp = app.getResources().getDisplayMetrics().density;
            for (View v : new View[]{m.datoApuesta, m.abandonar}) assertTrue(t + " x" + letra + " racha " + n + " " + r + " con " + JuegoMedidasArnes.enPantalla(v),
                    lejos(r, JuegoMedidasArnes.enPantalla(v)) >= 8 * dp - 1.01);
        }
    }

    @Test
    public void cadaPartidaCuentaUnaSolaVez() {
        // Dos avisos seguidos, y cerrar lo ya cerrado
        guardada(A_PUNTO_DE_GANAR, 0);
        JuegoPartida p = JuegoBanco.partidaEnCurso(app);
        p.ejecutar(JuegoPartida.Jugada.PLANTARSE_YA);
        while (!p.terminada()) p.avanzar();
        JuegoBanco.guardarPartida(app, p);
        assertEquals("hasta que se liquida no cuenta", 0, racha());
        assertEquals(0, JuegoBanco.liquidar(app, p));
        assertEquals(1, racha());
        JuegoBanco.liquidar(app, p);
        JuegoBanco.cerrarLibre(app);
        assertEquals(1, racha());

        // Se mato el proceso con la partida acabada y guardada, pero sin liquidar: cuenta al abrirla, y una vez
        limpiar();
        guardada(MI_TURNO, 0);
        JuegoBanco.guardarPartida(app, p);
        JuegoBanco.ponerChill(app, true);
        racha(2);
        JuegoMesa m = abrir();
        assertTrue(m.partida().terminada());
        assertEquals(3, racha());
        assertEquals("y ya se ve", 3, m.racha.partidas());
        abrir2();
        assertEquals(3, racha());
        // Lo mismo si lo que se hace con ella es dejarla
        limpiar();
        guardada(MI_TURNO, 0);
        JuegoBanco.guardarPartida(app, p);
        JuegoBanco.cerrarLibre(app);
        JuegoBanco.cerrarLibre(app);
        assertEquals(1, racha());
    }

    /** Abre la app otra vez, sin ir a ninguna pantalla en concreto. */
    private void abrir2() {
        cerrar();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(abierta.get());
        JuegoVistaArnes.pasar(500);
    }

    /** La actividad se rehace (girar, plegar, un proceso que vuelve) con lo que tenia abierto. */
    private void rehacer(String wh) {
        Bundle b = new Bundle();
        abierta.pause().saveInstanceState(b).stop().destroy();
        pantalla(wh);
        abierta = Robolectric.buildActivity(MainActivity.class).setup(b);
        JuegoVistaArnes.alJuego(abierta.get());
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
    }

    @Test
    public void girarOPlegarConElResultadoALaVistaNoCuentaOtraVez() {
        // En modo zen, al rehacerse empieza la siguiente
        JuegoMesa m = zen(A_PUNTO_DE_GANAR, 3);
        acabar(m);
        assertEquals(4, racha());
        rehacer("360x400");
        assertEquals(4, racha());
        assertEquals(4, juego().mesa.racha.partidas());
        assertFalse("es otra partida", juego().mesa.partida().terminada());
        rehacer("411x960");
        assertEquals(4, racha());

        // Con el modo zen apagado a media partida, la partida sin apuesta acaba con su cartel, que sobrevive a girar
        limpiar();
        guardada(A_PUNTO_DE_GANAR, 0);
        racha(3);
        m = abrir();
        assertTrue(m.libre && !m.chill);
        assertNull(m.racha);
        acabar(m);
        assertEquals(4, racha());
        for (String wh : new String[]{"914x411", "750x832", "360x400", "411x960"}) {
            rehacer(wh);
            assertTrue("el cartel sigue: " + wh, juego().mesa != null && juego().mesa.cartelVisible());
            assertEquals(4, racha());
        }
    }

    @Test
    public void laMesaQueSigueSolaCuentaCadaPartidaUnaVez() {
        JuegoMesa m = zen(A_PUNTO_DE_GANAR, 3);
        acabar(m);
        assertEquals("cambia en cuanto acaba", 4, m.racha.partidas());
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_PAUSA_PARTIDA);
        assertTrue("sigue sola con otra", juego().mesa != m && !juego().mesa.partida().terminada());
        assertEquals(4, racha());
        assertEquals(4, juego().mesa.racha.partidas());

        m = zen(A_PUNTO_DE_PERDER, 3);
        assertEquals(View.VISIBLE, m.racha.getVisibility());
        acabar(m);
        assertEquals(0, racha());
        assertFalse("con cero, nada a la vista", m.racha.getVisibility() == View.VISIBLE);
        assertFalse(String.valueOf(m.tanteo.getContentDescription()).contains("Racha"));
    }

    @Test
    public void losDatosEstropeadosSonCeroYHayTope() {
        // Los de la 3.1: sin la clave nueva
        datos().edit().putInt("creditos", 340).putInt("ganadas", 12).putInt("perdidas", 5).putBoolean("chill", true).commit();
        assertEquals(0, racha());
        datos().edit().putString(CLAVE, "siete").commit();
        assertEquals(0, racha());
        datos().edit().putBoolean(CLAVE, true).commit();
        assertEquals(0, racha());
        racha(-3);
        assertEquals(0, racha());
        // Y desde un dato estropeado se sigue contando
        datos().edit().putString(CLAVE, "siete").commit();
        ganarUna();
        assertEquals(1, racha());
        racha(9998);
        ganarUna();
        assertEquals(9999, racha());
        ganarUna();
        assertEquals(9999, racha());
        racha(Integer.MAX_VALUE);
        assertEquals(9999, racha());
        ganarUna();
        assertEquals(9999, racha());
        assertEquals("en pantalla, 999", "999", zen(MI_TURNO, 1000).racha.texto());
    }

    private void ganarUna() {
        guardada(A_PUNTO_DE_GANAR, 0);
        JuegoPartida p = JuegoBanco.partidaEnCurso(app);
        p.ejecutar(JuegoPartida.Jugada.PLANTARSE_YA);
        while (!p.terminada()) p.avanzar();
        assertEquals(H, p.ganador());
        JuegoBanco.liquidar(app, p);
    }

    // ================================================================== lo que se ve

    private Bitmap foto() { return JuegoVistaArnes.foto(abierta.get()); }

    private static Rect en(View v, RectF r) { return JuegoMedidasArnes.enPantalla(v, r); }

    /** Todo lo que hay a la vista cerca del tanteo, en px de la captura. */
    private List<Rect> loDemas(JuegoMesa m) {
        List<Rect> l = new ArrayList<>();
        boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE;
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            if (conTanteo) {
                for (int i = 0; i < JuegoTanteo.PUNTOS; i++) l.add(en(m.tanteo, m.tanteo.rectPunto(j, i)));
                l.add(en(m.tanteo, m.tanteo.rectNombre(j)));
                l.add(JuegoMedidasArnes.enPantalla(t));
            } else {
                for (int i = 0; i < 3; i++) l.add(en(t, t.rectRonda(i)));
                l.add(en(t, t.rectNombre()));
                l.add(en(t, t.rectContador()));
                if (t.rectMarca() != null) l.add(en(t, t.rectMarca()));
                if (t.rectTurno() != null) l.add(en(t, t.rectTurno()));
                for (int i = 0; i < m.partida().enMesa(j); i++) l.add(en(t, t.rectHueco(i)));
                if (j == EL) l.add(JuegoMedidasArnes.enPantalla(t));
            }
            if (m.acceso[j].getVisibility() == View.VISIBLE) l.add(JuegoMedidasArnes.enPantalla(m.acceso[j]));
        }
        if (m.manoRival.getVisibility() == View.VISIBLE) l.add(JuegoMedidasArnes.enPantalla(m.manoRival));
        for (JuegoCartaView c : m.cartas) l.add(JuegoMedidasArnes.enPantalla(c));
        for (View v : JuegoVistaArnes.todas(JuegoVistaArnes.paginador(abierta.get()))) {
            if (!JuegoVistaArnes.visible(v)) continue;
            if (v instanceof JuegoMarcador) l.add(en(v, ((JuegoMarcador) v).rectPastilla()));
            if (v instanceof android.widget.ImageView && String.valueOf(v.getContentDescription()).equals(app.getString(R.string.aj_back))) l.add(JuegoMedidasArnes.enPantalla(v));
        }
        return l;
    }

    /** Lo que separa dos rectangulos, en px (0 si se tocan o se pisan). */
    private static double lejos(Rect a, Rect b) {
        int dx = Math.max(0, Math.max(a.left - b.right, b.left - a.right)), dy = Math.max(0, Math.max(a.top - b.bottom, b.top - a.bottom));
        return Math.hypot(dx, dy);
    }

    /**
     * Mira la racha puesta en esa mesa: a 8 dp o mas de todo, sin mover un pixel fuera de ella, sin azul y con su
     * contraste contra lo que tiene detras. {@code sin}: la misma mesa con la racha a cero.
     */
    private void mirar(String donde, JuegoMesa m, Bitmap sin, Bitmap con) {
        float dp = app.getResources().getDisplayMetrics().density;
        assertEquals(donde + ": a la vista", View.VISIBLE, m.racha.getVisibility());
        Rect r = JuegoMedidasArnes.enPantalla(m.racha);
        assertTrue(donde + ": dentro de la pantalla " + r, r.left >= 8 * dp && r.top >= 0 && r.right <= con.getWidth());
        for (Rect o : loDemas(m)) if (!o.isEmpty()) assertTrue(donde + ": a 8 dp de todo; " + r + " con " + o + " a " + lejos(r, o) / dp, lejos(r, o) >= 8 * dp - 1.01);
        boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE;
        // Junto a los puntos del jugador y a su altura; solo si no cabe entre ellos y el total, encima de su panel, en la barra
        boolean enLaBarra = !conTanteo && r.bottom < JuegoMedidasArnes.enPantalla(m.panel[H]).top;
        if (donde.startsWith("360x400")) assertEquals(donde + ": en la tapa, solo con tres cifras", m.racha.partidas() > 99, enLaBarra);
        else if (!donde.contains("rara")) assertFalse(donde, enLaBarra);
        Rect punto = conTanteo ? en(m.tanteo, m.tanteo.rectPunto(H, 0)) : en(m.panel[H], m.panel[H].rectRonda(2));
        Rect nombre = conTanteo ? en(m.tanteo, m.tanteo.rectNombre(H)) : null;
        if (!enLaBarra) assertEquals(donde + ": a la altura de los puntos", punto.exactCenterY(), r.exactCenterY(), 2.0);
        Rect vecino = conTanteo && !m.tanteo.escalonado() ? nombre : punto;
        if (!enLaBarra) assertTrue(donde + ": a su lado, " + lejos(r, vecino) / dp + " dp", lejos(r, vecino) <= 16 * dp);
        if (!enLaBarra) assertTrue(donde + ": por su lado de fuera donde lo hay", conTanteo ? r.right < vecino.left : r.left > vecino.right);
        // El numero, del tamano de los numeros pequenos, y todo del alto de un punto, mas o menos
        assertTrue(donde + ": no es otro total, " + r.height() / dp, r.height() <= punto.height() * 1.5f + 3);
        // Los pixeles: fuera, ni uno distinto; dentro, sin azul
        int w = con.getWidth(), h = con.getHeight(), fuera = 0, azul = 0, cambian = 0;
        int[] a = new int[w * h], b = new int[w * h];
        sin.getPixels(a, 0, w, 0, 0, w, h);
        con.getPixels(b, 0, w, 0, 0, w, h);
        for (int i = 0; i < a.length; i++) {
            azul = Math.max(azul, b[i] & 255);
            if (a[i] == b[i]) continue;
            if (r.contains(i % w, i / w)) cambian++;
            else fuera++;
        }
        assertEquals(donde + ": no se mueve nada", 0, fuera);
        assertEquals(donde + ": sin azul", 0, azul);
        assertTrue(donde + ": se pinta", cambian > 20 * dp);
        double marca = contraste(a, b, w, en(m.racha, m.racha.rectLlama())), numero = contraste(a, b, w, en(m.racha, m.racha.rectNumero()));
        assertTrue(donde + ": la llama a " + marca, marca >= 3);
        assertTrue(donde + ": el numero a " + numero, numero >= 4.5);
        // Y lo que hay alrededor, a menos de 8 dp, es solo fondo liso
        int m8 = (int) (8 * dp) - 1;
        double claro = 0, oscuro = 9;
        for (int y = Math.max(0, r.top - m8); y < r.bottom + m8; y++) for (int x = r.left - m8; x < Math.min(w, r.right + m8); x++) {
            double l = JuegoMedidasArnes.lum(a[y * w + x]);
            claro = Math.max(claro, l);
            oscuro = Math.min(oscuro, l);
        }
        assertTrue(donde + ": nada pintado a menos de 8 dp, " + JuegoMedidasArnes.razon(claro, oscuro), JuegoMedidasArnes.razon(claro, oscuro) < 1.5);
    }

    /** El contraste del nucleo de lo pintado en esa zona contra lo que habia exactamente debajo. */
    private static double contraste(int[] a, int[] b, int w, Rect z) {
        double max = 0, tinta = 0, fondo = 0;
        for (int y = z.top; y < z.bottom; y++) for (int x = z.left; x < z.right; x++) max = Math.max(max, JuegoMedidasArnes.lum(b[y * w + x]));
        int n = 0;
        for (int y = z.top; y < z.bottom; y++) for (int x = z.left; x < z.right; x++) {
            double l = JuegoMedidasArnes.lum(b[y * w + x]);
            if (l < max * 0.9) continue;
            tinta += l;
            fondo += JuegoMedidasArnes.lum(a[y * w + x]);
            n++;
        }
        return JuegoMedidasArnes.razon(tinta / n, fondo / n);
    }

    @Test
    public void enCadaDisposicionTodosLosNumerosSinPisarNada() {
        for (float letra : new float[]{1f, 1.3f}) for (String t : TAMANOS) {
            RuntimeEnvironment.setFontScale(letra);
            pantalla(t);
            JuegoMesa m = zen(MI_TURNO, 0);
            assertFalse(m.racha.getVisibility() == View.VISIBLE);
            Bitmap sin = foto();
            // Con cero, lo mismo que si la vista no existiera
            m.removeView(m.racha);
            assertTrue(t + ": con la racha a cero no se pinta nada", sin.sameAs(foto()));
            for (int n : NUMEROS) mirar(t + " x" + letra + " racha " + n, zen(MI_TURNO, n), sin, foto());
        }
    }

    @Test
    public void enCadaEstadoSinPisarNada() {
        for (float letra : new float[]{1f, 1.3f}) for (String t : TAMANOS) for (int cual = SU_TURNO; cual <= A_PUNTO_DE_PERDER; cual++) {
            RuntimeEnvironment.setFontScale(letra);
            pantalla(t);
            zen(cual, 0);
            Bitmap sin = foto();
            mirar(t + " x" + letra + " estado " + cual, zen(cual, 999), sin, foto());
        }
    }

    /** El fin de la partida, con lo mas ancho que dice un panel y con la racha recien subida. */
    @Test
    public void alGanarLaPartidaSubeYSigueSinPisarNada() {
        for (float letra : new float[]{1f, 1.3f}) for (String t : TAMANOS) {
            RuntimeEnvironment.setFontScale(letra);
            pantalla(t);
            JuegoMesa m = zen(A_PUNTO_DE_GANAR, 998);
            acabar(m);
            Bitmap con = foto();
            assertEquals("999", m.racha.texto());
            m.removeView(m.racha);
            Bitmap sin = foto();
            m.addView(m.racha);
            foto();                                      // vuelve a su sitio
            mirar(t + " x" + letra + " ganada", m, sin, con);
        }
    }

    /** En una ventana cualquiera: o cabe entera y a su distancia de todo, o no sale. */
    @Test
    public void enVentanasRarasOCabeONoSale() {
        int salen = 0;
        String[] raras = {"340x400", "320x480", "300x400", "360x480", "480x480", "600x600", "600x400", "700x500", "673x841", "360x300", "411x700"};
        for (float letra : new float[]{1f, 1.3f}) for (String t : raras) {
            RuntimeEnvironment.setFontScale(letra);
            pantalla(t);
            zen(MI_TURNO, 0);
            Bitmap sin = foto();
            for (int n : new int[]{3, 999}) {
                JuegoMesa m = zen(MI_TURNO, n);
                Bitmap con = foto();
                if (m.racha.getVisibility() == View.VISIBLE) {
                    salen++;
                    mirar("rara " + t + " x" + letra + " racha " + n, m, sin, con);
                } else {
                    System.out.println("NO CABE " + t + " x" + letra + " racha " + n);
                    assertTrue(sin.sameAs(con));
                }
            }
        }
        assertTrue("casi siempre cabe: " + salen, salen >= 2 * raras.length * 2 * 0.7);
    }

    @Test
    public void seApagaConLaMesaYVuelveConElla() {
        JuegoMesa m = zen(MI_TURNO, 3);
        Rect r = JuegoMedidasArnes.enPantalla(m.racha);
        double despierta = brillo(foto(), r);
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 2);
        assertTrue(m.sueno() > 0.2f && m.sueno() < 0.9f);
        double medio = brillo(foto(), r);
        assertTrue(despierta + " > " + medio, medio < despierta * 0.7 && medio > 0);
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_APAGA_MS + 2000);
        assertTrue(m.dormida());
        assertEquals("a oscuras del todo", 0, brillo(foto(), r), 0);
        JuegoVistaArnes.tocar(abierta.get(), 200, 400);
        assertEquals(despierta, brillo(foto(), r), 0);
    }

    private static double brillo(Bitmap b, Rect z) {
        double max = 0;
        for (int y = z.top; y < z.bottom; y++) for (int x = z.left; x < z.right; x++) max = Math.max(max, JuegoMedidasArnes.lum(b.getPixel(x, y)));
        return max;
    }

    /** Fuera del modo zen no cambia ni un pixel, tampoco con el tablero que lleva la misma mesa. */
    @Test
    public void conApuestaNoSaleEnNingunTablero() {
        for (String t : new String[]{"411x960", "360x400", "750x832"}) for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            pantalla(t);
            Bitmap[] b = new Bitmap[2];
            for (int i = 0; i < 2; i++) {
                limpiar();
                guardada(MI_TURNO, 25);
                datos().edit().putInt("tableros", 6).putInt("tablero", tablero).putInt(CLAVE, i * 7).commit();
                JuegoMesa m = abrir();
                assertEquals(tablero, m.tablero);
                assertNull(m.racha);
                assertFalse((m.tanteo.getContentDescription() + " " + m.panel[H].getContentDescription()).contains("Racha"));
                b[i] = foto();
            }
            assertTrue(t + " tablero " + tablero, b[0].sameAs(b[1]));
        }
    }

    // ================================================================== lo que se lee

    @Test
    public void elLectorDiceLaRachaUnaVezEnLosTresIdiomas() {
        String[][] dice = {{"es-rMX", "Racha: 1 partida ganada seguida", "Racha: 3 partidas ganadas seguidas", "llama"},
                {"en-rUS", "Streak: 1 match won in a row", "Streak: 3 matches won in a row", "flame"},
                {"de-rDE", "Serie: 1 Partie in Folge gewonnen", "Serie: 3 Partien in Folge gewonnen", "Flamme"}};
        for (String[] d : dice) for (String t : new String[]{"w411dp-h960dp-port", "w750dp-h832dp-port"}) for (int n : new int[]{0, 1, 3}) {
            RuntimeEnvironment.setQualifiers(d[0] + "-" + t + "-420dpi");
            JuegoMesa m = zen(MI_TURNO, n);
            foto();
            String tanteo = String.valueOf(m.tanteo.getContentDescription()), panel = String.valueOf(m.panel[H].getContentDescription());
            boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE;
            String lleva = conTanteo ? tanteo : panel, otra = conTanteo ? panel : tanteo, racha = d[1].substring(0, d[1].indexOf(':') + 1);
            assertFalse("una sola vez: " + otra, otra.contains(racha));
            if (n == 0) assertFalse(lleva, lleva.contains(racha));
            else assertTrue(lleva, lleva.endsWith(conTanteo ? ". " + d[n == 1 ? 1 : 2] : " " + d[n == 1 ? 1 : 2] + "."));
            assertEquals("la vista no se ofrece aparte", View.IMPORTANT_FOR_ACCESSIBILITY_NO, m.racha.getImportantForAccessibility());
            assertTrue("y las reglas la explican", app.getString(R.string.juego_chill_reglas_paneles).contains(d[3]));
        }
    }

    /** Las reglas del modo zen, con la frase de la llama, enteras en un telefono pequeno y con la letra grande. */
    @Test
    public void lasReglasCabenConLaLetraGrande() throws Exception {
        for (String idioma : new String[]{"es-rMX", "en-rUS", "de-rDE"}) for (float letra : new float[]{1f, 1.3f, 2f}) {
            RuntimeEnvironment.setFontScale(letra);
            RuntimeEnvironment.setQualifiers(idioma + "-w360dp-h640dp-port-420dpi");
            limpiar();
            JuegoBanco.ponerChill(app, true);
            abierta = Robolectric.buildActivity(MainActivity.class).setup();
            JuegoVistaArnes.alJuego(abierta.get()).mostrar(JuegoPantalla.REGLAS);
            JuegoVistaArnes.disponer(abierta.get());
            android.widget.TextView t = JuegoVistaArnes.conTexto(juego(), app.getString(R.string.juego_chill_reglas_paneles));
            assertNotNull(t);
            assertEquals("ninguna linea recortada", t.getText().length(), t.getLayout().getLineEnd(t.getLineCount() - 1));
            for (int i = 0; i < t.getLineCount(); i++) assertEquals(0, t.getLayout().getEllipsisCount(i));
            assertTrue(t.getLayout().getHeight() <= t.getHeight() - t.getPaddingTop() - t.getPaddingBottom());
            Rect r = JuegoMedidasArnes.enPantalla(t);
            assertTrue(r.left >= 0 && r.right <= app.getResources().getDisplayMetrics().widthPixels);
            android.widget.ScrollView s = null;
            for (View v : JuegoVistaArnes.todas(juego())) if (v instanceof android.widget.ScrollView) s = (android.widget.ScrollView) v;
            assertNotNull(s);
            s.scrollTo(0, r.top - app.getResources().getDisplayMetrics().heightPixels / 6);
            r = JuegoMedidasArnes.enPantalla(t);
            assertTrue("se llega hasta el", r.top < app.getResources().getDisplayMetrics().heightPixels / 2);
            if (System.getProperty("fotos.dir") != null) JuegoVistaArnes.guardar(foto(), "reglas/racha_reglas_" + idioma.substring(0, 2) + "_" + Math.round(letra * 100) + ".png");
        }
    }

    // ================================================================== capturas

    private void foto(String nombre) throws Exception { JuegoVistaArnes.guardar(foto(), "modo_zen_racha" + nombre + ".png"); }

    /** Las capturas de la racha, con nombres {@code modo_zen_racha<N>_<estado>_<ancho>x<alto>.png}, en la carpeta de fotos.dir. */
    @Test
    public void capturas() throws Exception {
        for (int n : new int[]{1, 3, 12, 999}) {
            zen(MI_TURNO, n);
            foto(n + "_mi_turno_411x960");
        }
        for (String t : new String[]{"360x400", "360x640", "914x411", "750x832", "832x750", "800x1280", "1280x800"}) {
            pantalla(t);
            zen(MI_TURNO, 3);
            foto("3_mi_turno_" + t);
        }
        pantalla("360x400");
        zen(MI_TURNO, 999);
        foto("999_mi_turno_360x400");
        for (String t : new String[]{"411x960", "750x832"}) {
            pantalla(t);
            acabar(zen(A_PUNTO_DE_GANAR, 3));
            foto("4_partida_ganada_" + t);
        }
        pantalla("411x960");
        JuegoMesa m = zen(MI_TURNO, 3);
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS / 2);
        assertTrue(m.sueno() > 0.2f && m.sueno() < 0.9f);
        foto("3_mi_turno_411x960_dormida");
        RuntimeEnvironment.setFontScale(1.3f);
        zen(MI_TURNO, 3);
        foto("3_mi_turno_411x960_letra130");
    }
}
