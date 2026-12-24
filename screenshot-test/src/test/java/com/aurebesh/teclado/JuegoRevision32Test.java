package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Lo que encontro la revision de los tableros de la 3.2, cada cosa con su prueba. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoRevision32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE, ZEN = JuegoBanco.TABLERO_ZEN;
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
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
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
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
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

    private JuegoMesa mesa(int tablero, String tema, int turno, int ronda, JuegoMedidasArnes.Lado h, JuegoMedidasArnes.Lado r) {
        limpiar();
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, turno, false, ronda, H, h, r));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        abrir(tema, JuegoPantalla.MESA);
        JuegoVistaArnes.pasar(60);
        return juego.mesa;
    }

    private JuegoMesa miTurno(int tablero, String tema) {
        return mesa(tablero, tema, H, 2, lado("p3,n2,d4,p5", "0000", "7,6", false, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0));
    }

    private float dp() { return app.getResources().getDisplayMetrics().density; }

    private void pide(String que, double hay, double minimo) {
        if (hay < minimo) mal.add(String.format(java.util.Locale.ROOT, "%s: %.2f (pide %.2f)", que, hay, minimo));
    }

    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }

    // ------------------------------------------------------------------ la tienda

    private JuegoTienda tienda(int creditos, int tableros, int tablero) {
        limpiar();
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", creditos).putInt("tableros", tableros).putInt("tablero", tablero).commit();
        abrir(Themes.ESTELAR.id, JuegoPantalla.TIENDA);
        return juego.tienda;
    }

    private void usar(JuegoTienda t, int cual, String d) {
        JuegoVistaArnes.pasar(600);
        JuegoVistaArnes.disponer(abierta.get());
        int antes = JuegoMedidasArnes.enPantalla(t.filaTablero[cual]).top;
        t.filaTablero[cual].performClick();
        JuegoVistaArnes.pasar(600);
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(d, cual, JuegoBanco.tablero(app));
        assertTrue(d + ": la cabecera lo confirma", JuegoVistaArnes.visible(t.nota));
        assertEquals(d, app.getString(R.string.juego_tablero_puesto, app.getString(JuegoTienda.NOMBRE_TABLERO[cual])), t.nota.getText().toString());
        assertEquals(d + ": no es un aviso", juego.ui.k.tinta, t.nota.getCurrentTextColor());
        assertFalse(d + ": sin mandar a jugar", JuegoVistaArnes.visible(t.aJugar));
        assertEquals(d + ": la fila que se toco no se mueve de debajo del dedo", antes, JuegoMedidasArnes.enPantalla(t.filaTablero[cual]).top, 6 * dp());
    }

    /** T1: usar otro tablero es algo que sale bien: ni error sobre cartas ni la lista saltando bajo el dedo. */
    @Test
    public void usarOtroTableroLoConfirmaSinMoverLaLista() {
        int[][] pantallas = {{411, 960}, {360, 640}, {360, 400}, {914, 411}, {750, 832}};
        for (int[] q : pantallas) for (int creditos : new int[]{420, 700}) {
            pantalla("es-rMX", q[0], q[1]);
            String d = q[0] + "x" + q[1] + " con " + creditos;
            JuegoTienda t = tienda(creditos, 0, CLASICO);
            t.filaTablero[VINTAGE].performClick();
            JuegoVistaArnes.pasar(600);
            t.hojaComprar.performClick();
            JuegoVistaArnes.pasar(900);
            assertEquals(d, VINTAGE, JuegoBanco.tablero(app));
            usar(t, CLASICO, d);
            usar(t, VINTAGE, d + ", y de vuelta");
            // Y despues, el aviso de lo que no alcanza sigue saliendo como aviso
            t.filaTablero[ZEN].performClick();
            assertEquals(d, juego.ui.k.aviso, t.nota.getCurrentTextColor());
            assertTrue(d, t.nota.getText().toString().contains("Zensational"));
            // con saldo para cartas, usar uno que se tiene tampoco mueve la lista al irse ese aviso
            if (creditos == 700) usar(t, CLASICO, d + ", tras no alcanzar");
        }
    }

    /** T2: la invitacion a reunir creditos vale para una carta y para un tablero. */
    @Test
    public void laInvitacionNoHablaSoloDeCartas() {
        String[][] idiomas = {{"es-rMX", "carta"}, {"en-rUS", "card"}, {"de-rDE", "Karte"}};
        for (String[] i : idiomas) {
            pantalla(i[0], 411, 960);
            JuegoTienda t = tienda(100, 0, CLASICO);
            t.filaTablero[VINTAGE].performClick();
            assertTrue(i[0], JuegoVistaArnes.visible(t.invitacion));
            assertFalse(i[0] + ": " + t.invitacion.getText(), t.invitacion.getText().toString().contains(i[1]));
        }
    }

    // ------------------------------------------------------------------ el Classic, en franjas

    /** M1 y M5: con el turno del oponente la mano se lee, y el rombo de los dorsos y el destello se ven, en todos los temas. */
    @Test
    public void enFranjasLoApagadoYLosDibujosSeVen() {
        for (int[] q : new int[][]{{411, 960}, {750, 832}}) for (Themes.Theme t : Themes.ALL) for (int turno = 0; turno < 2; turno++) {
            pantalla("es-rMX", q[0], q[1]);
            JuegoMesa m = turno == H ? miTurno(CLASICO, t.id)
                    : mesa(CLASICO, t.id, EL, 2, lado("p3,n2,d4,p5", "0000", "10,8", true, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0));
            assertTrue(m.deFrente());
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            String d = q[0] + "x" + q[1] + " " + t.id + (turno == H ? " mi turno" : " su turno");
            for (int i = 0; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                boolean apagada = m.cartas[i].apagada();
                assertEquals(d, turno == EL, apagada);
                pide(d + ", cifra de mano " + i, JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, dp()))).contraste, apagada ? 3 : 4.5);
                pide(d + ", ayuda de mano " + i, JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, dp()))).contraste, apagada ? 3 : 4.5);
                if (!m.partida().usada(EL, i)) pide(d + ", dorso " + i, JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.manoRival, m.manoRival.rectCarta(i))).contraste, 3);
            }
            RectF destello = m.panel[H].rectDestello();
            assertNotNull(d, destello);
            pide(d + ", destello", JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[H], destello)).contraste, 3);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ el Vintage

    /** M2: entre el filo encendido del marco y lo que lleva dentro el panel queda aire, y tambien alrededor del visor. */
    @Test
    public void elVintageDejaAireJuntoAlFilo() {
        int[][] pantallas = {{411, 960}, {411, 914}, {360, 640}, {360, 400}, {914, 411}, {750, 832}, {832, 750}, {1280, 800}};
        for (int[] q : pantallas) {
            pantalla("es-rMX", q[0], q[1]);
            JuegoTablero t = miTurno(VINTAGE, Themes.ESTELAR.id).panel[H];
            String d = q[0] + "x" + q[1];
            float dp = dp(), w = t.getWidth(), h = t.getHeight() - juego.mesa.ui().sombraPx;
            Bitmap b = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
            t.draw(new Canvas(b));
            int filo = -1, y = t.getHeight() / 2;
            for (int x = 0; x < 12 * dp; x++) {
                int c = b.getPixel(x, y);
                if (Math.abs(Color.red(c) - 0xF0) + Math.abs(Color.green(c) - 0x9A) + Math.abs(Color.blue(c) - 0x1E) < 30) filo = x + 1;
            }
            assertTrue(d + ": el filo se ve", filo > 0);
            double pide = q[1] < 480 ? 4.5 : 5.8;
            RectF primera = t.rectHueco(0), ultima = t.rectHueco(8), visor = t.rectVisor(), estado = t.rectEstado();
            pide(d + " casillas, izquierda", (primera.left - filo) / dp, pide);
            pide(d + " casillas, derecha", (w - ultima.right - filo) / dp, pide);
            pide(d + " casillas, arriba", (primera.top - filo) / dp, pide);
            pide(d + " casillas, abajo", (h - ultima.bottom - filo) / dp, pide);
            pide(d + " visor, izquierda", (visor.left - filo) / dp, pide);
            pide(d + " visor, derecha", (w - visor.right - filo) / dp, pide);
            pide(d + " estado, derecha", (w - estado.right - filo) / dp, pide);
            pide(d + " estado, abajo", (h - estado.bottom - filo) / dp, pide);
            for (int i = 0; i < 9; i++) {
                RectF c = t.rectHueco(i);
                assertFalse(d + ": el visor no pisa las casillas", RectF.intersects(c, visor));
                if (c.left < visor.right && c.right > visor.left && c.top > visor.top) pide(d + " del visor a la casilla " + i, (c.top - visor.bottom) / dp, 3);
            }
            if (estado.bottom <= visor.top) pide(d + " del estado al visor", (visor.top - estado.bottom) / dp, 3);
            RectF total = t.rectContador();
            pide(d + " del total al borde de arriba del visor", (total.top - visor.top) / dp, 3.5);
            pide(d + " del total al borde de abajo del visor", (visor.bottom - total.bottom) / dp, 3.5);
            RectF destello = t.rectDestello();
            pide(d + " del destello al borde del visor", Math.min(destello.left - visor.left, visor.right - destello.right) / dp, 2.9);
            JuegoTablero r = juego.mesa.panel[EL];
            for (int i = 0; i < 4; i++) if (r.rectDorso(i) != null) {
                RectF c = r.rectDorso(i);
                assertFalse(d + ": el visor no pisa los dorsos", RectF.intersects(c, r.rectVisor()));
                if (c.bottom <= r.rectVisor().top && c.right > r.rectVisor().left) pide(d + " de los dorsos al visor", (r.rectVisor().top - c.bottom) / dp, 3);
            }
        }
        nadaMal();
    }

    /** Cuantos pixeles de esa zona llevan el color del total encendido. */
    private static int encendidos(Bitmap b, float x0, float y0, float x1, float y1) {
        int n = 0;
        for (int y = Math.max(0, Math.round(y0)); y < Math.min(b.getHeight(), y1); y++) for (int x = Math.max(0, Math.round(x0)); x < Math.min(b.getWidth(), x1); x++) {
            int c = b.getPixel(x, y);
            if (Math.abs(Color.red(c) - 0xFF) + Math.abs(Color.green(c) - 0xB8) + Math.abs(Color.blue(c) - 0x4A) < 40) n++;
        }
        return n;
    }

    /** M4: el latido del total, con el retro, no sale de su sitio: ni su cifra de ayuda ni el destello quedan pisados. */
    @Test
    public void elLatidoDelVintageNoPisaNada() {
        for (int[] q : new int[][]{{411, 960}, {750, 832}, {360, 400}, {914, 411}}) for (int carta : new int[]{3, 0}) {
            pantalla("es-rMX", q[0], q[1]);
            JuegoMesa m = mesa(VINTAGE, Themes.NOCHE.id, H, 2, lado("p3,n2,d4,p5", "0000", carta == 3 ? "7,6" : "9,8", false, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0));
            ShadowChoreographer.setPaused(true);
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
            m.cartas[carta].performClick();
            JuegoTablero t = m.panel[H];
            for (int i = 1; i <= 8; i++) {
                ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(32));
                if (!t.animando()) continue;
                Bitmap b = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
                t.draw(new Canvas(b));
                float dp = dp();
                RectF total = t.rectContador(), destello = t.rectDestello(), visor = t.rectVisor();
                String d = q[0] + "x" + q[1] + ", carta " + carta + ", " + i * 32 + " ms";
                if (t.rectEscala().isEmpty()) {
                    // la ayuda, a la derecha del total y abajo
                    pide(d + ", sobre la ayuda", -encendidos(b, total.right + (q[1] == 400 ? 3 : 6) * dp, total.bottom - 9 * dp, visor.right - 4 * dp, total.bottom), 0);
                } else pide(d + ", sobre la ayuda", -encendidos(b, total.left, total.bottom + 2 * dp, total.right, total.bottom + 4 * dp), 0);
                if (destello == null) continue;
                float x = destello.left > total.left ? destello.left - 1.2f * dp : destello.right + 0.4f * dp;
                pide(d + ", junto al destello", -encendidos(b, x, visor.top + 3 * dp, x + 0.8f * dp, visor.bottom - 3 * dp), 0);
            }
            ShadowChoreographer.setPaused(false);
        }
        nadaMal();
    }

    /** M6: con el telefono apaisado, el estado no se monta en el visor aunque su texto sea largo y la letra grande. */
    @Test
    public void elEstadoDelVintageNoPisaElVisorEnApaisado() {
        for (String idioma : new String[]{"de-rDE", "es-rMX", "en-rUS"}) for (float letra : new float[]{1f, 1.3f}) for (int e = 0; e < 3; e++) {
            pantalla(idioma, 914, 411);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = e == 0 ? miTurno(VINTAGE, Themes.NOCHE.id)
                    : mesa(VINTAGE, Themes.NOCHE.id, e == 1 ? H : EL, 2, lado("p3,n2,d4,p5", "0000", e == 1 ? "9,8,5" : "10,8", e == 2, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0));
            for (int j = 0; j < 2; j++) if (m.panel[j].rectEstado() != null) {
                RectF estado = m.panel[j].rectEstado(), visor = m.panel[j].rectVisor();
                if (estado.bottom > visor.top) pide(idioma + " " + letra + " " + m.panel[j].estadoTexto(), (estado.left - visor.right) / dp(), 4);
            }
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ las rejillas en un telefono bajo

    /** M3: ni la hoja de signo ni el cartel suben sobre el panel del jugador: ahi estan sus cartas y su estado. */
    @Test
    public void enLasRejillasLaHojaYElCartelNoTapanElPanel() {
        int[][] pantallas = {{360, 640}, {360, 740}, {384, 800}, {393, 851}, {411, 860}, {411, 914}, {411, 960}};
        for (int[] q : pantallas) for (int tablero : new int[]{VINTAGE, ZEN}) for (int e = 0; e < 3; e++) for (float letra : new float[]{1f, 1.3f}) {
            pantalla("es-rMX", q[0], q[1]);
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = e == 0 ? miTurno(tablero, Themes.ESTELAR.id)
                    : mesa(tablero, Themes.ESTELAR.id, H, e == 1 ? 2 : 4, lado("p3,n2,d4,p5", "0000", "9,8", false, e), lado("p2,n1,p1,p4", "1010", "10,7", true, e - 1));
            m.cartas[e == 0 ? 2 : 0].performClick();
            JuegoVistaArnes.pasar(1300);
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(e == 0 ? m.eligiendoSigno() : m.cartelVisible());
            int arriba = JuegoMedidasArnes.enPantalla(e == 0 ? m.signo : m.cartel).top;
            Rect panel = JuegoMedidasArnes.enPantalla(m.panel[H]);
            String d = q[0] + "x" + q[1] + " tablero " + tablero + " letra " + letra + (e == 0 ? " hoja" : e == 1 ? " ronda" : " partida");
            pide(d, (arriba - panel.bottom + m.ui().sombraPx) / dp(), 0);
            if (e == 0) for (View v : new View[]{m.signoMas, m.signoMenos, m.signoCancelar}) assertTrue(d + ": se toca", v.getHeight() >= Math.floor(48 * dp()));
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ lo que se oye y donde se toca

    /** M8: el panel dice su estado a un lector de pantalla con los tres tableros, y una sola vez. */
    @Test
    public void losTresTablerosDicenElEstadoDelPanel() {
        for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            assertTrue(oido(miTurno(tablero, Themes.ESTELAR.id)).contains(app.getString(R.string.juego_turno_tu) + "."));
            JuegoMesa m = mesa(tablero, Themes.ESTELAR.id, H, 2, lado("p3,n2,d4,p5", "0000", "9,8,5", false, 1), lado("p2,n1,p1,p4", "0100", "9,3", false, 0));
            assertTrue(oido(m).contains(app.getString(R.string.juego_marca_sobre) + "."));
            m = mesa(tablero, Themes.ESTELAR.id, H, 4, lado("p3,n2,d4,p5", "0000", "9,8", false, 2), lado("p2,n1,p1,p4", "1010", "10,7", true, 1));
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(1300);
            String dice = oido(m);
            assertEquals("gano, una vez: " + dice, dice.indexOf("Ganaste"), dice.lastIndexOf("Ganaste"));
            assertTrue(dice, dice.contains("Ganaste"));
        }
    }

    private static String oido(JuegoMesa m) { return m.panel[H].getContentDescription().toString(); }

    /** M9: con el telefono apaisado, toda la segunda carta de la mano responde: el marcador de pagina no se queda con su esquina. */
    @Test
    public void enApaisadoLaEsquinaDeLaCartaEsDeLaCarta() {
        pantalla("es-rMX", 914, 411);
        for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            JuegoMesa m = miTurno(tablero, Themes.ESTELAR.id);
            JuegoMarcador marca = JuegoVistaArnes.paginador(abierta.get()).marcador();
            float dp = dp();
            assertTrue("el marcador sigue midiendo 48 dp", marca.getHeight() >= Math.floor(48 * dp) && marca.getWidth() >= Math.floor(48 * dp));
            Rect pastilla = JuegoMedidasArnes.enPantalla(marca, marca.rectPastilla());
            assertEquals("y su pastilla, en su sitio", 25 * dp, pastilla.top, 1.5f);
            assertEquals(51 * dp, pastilla.bottom, 1.5f);
            JuegoVistaArnes.tocar(abierta.get(), m.cartas[1], 0.94f, 0.06f);
            JuegoVistaArnes.pasar(400);
            assertTrue("tablero " + tablero + ": la carta se juega", m.partida().usada(H, 1));
            assertEquals(JuegoPaginador.JUEGO, JuegoVistaArnes.paginador(abierta.get()).pagina());
        }
        // Y el marcador responde en toda su pastilla
        JuegoMarcador marca = JuegoVistaArnes.paginador(abierta.get()).marcador();
        Rect p = JuegoMedidasArnes.enPantalla(marca, marca.rectPastilla());
        JuegoVistaArnes.tocar(abierta.get(), p.exactCenterX(), p.bottom - 2 * dp());
        JuegoVistaArnes.pasar(900);
        assertEquals(JuegoPaginador.PRINCIPAL, JuegoVistaArnes.paginador(abierta.get()).pagina());
    }
}
