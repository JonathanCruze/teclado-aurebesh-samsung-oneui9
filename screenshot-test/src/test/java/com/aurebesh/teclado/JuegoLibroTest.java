package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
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
 * La mesa de una pantalla grande (un plegable desplegado): un libro abierto. Una pagina para cada jugador y, debajo,
 * una franja con la mano, los accesos y los botones, que es tambien el sitio de la hoja de signo y del cartel. Todo se
 * mide en el plegable en sus dos posturas, en una tableta apaisada y en una pantalla casi cuadrada pequena, con la
 * letra del sistema a su tamano y grande, en los tres idiomas, y en el juego normal y en modo zen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w750dp-h832dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLibroTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final String FOLD = "w750dp-h832dp-port-420dpi", GIRADO = "w832dp-h750dp-land-420dpi", TABLETA = "w1280dp-h800dp-land-xhdpi",
            CUADRADA = "w640dp-h620dp-land-420dpi";
    private static final String[] PANTALLAS = {FOLD, GIRADO, TABLETA, CUADRADA}, IDIOMAS = {"es-rMX", "en-rUS", "de-rDE"};
    private static final float[] LETRAS = {1f, 1.3f};
    /** El ancho de una carta de la rejilla en la version anterior, en dp: el tope que tenia en cualquier pantalla. */
    private static final float CARTA_ANTES = 76f;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;
    private String tema = Themes.NOCHE.id;
    private boolean zen;
    private int apuesta = 25;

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

    private float dp() { return abierta.get().getResources().getDisplayMetrics().density; }

    private JuegoCristal k() { return JuegoVistaArnes.paginador(abierta.get()).juego().ui.k; }

    private Bitmap foto() { return JuegoVistaArnes.foto(abierta.get()); }

    /** La mesa con esas cartas; {@code mia} vacia: la ronda acaba de empezar y al jugador le llega su primera carta. */
    private JuegoMesa mesa(String mia, String suya, String usadaSuya, boolean plantado, int g0, int g1) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", mia, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p1,p2,n2,p4", usadaSuya, suya, plantado);
        h.ganadas = g0;
        r.ganadas = g1;
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, zen ? 10 : apuesta, mia.isEmpty() ? JuegoPartida.FASE_ROBAR : JuegoPartida.FASE_DECIDIR, H, false,
                g0 + g1 + 1, JuegoPartida.NADIE, h, r));
        if (zen) app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putBoolean("libre", true).commit();
        JuegoBanco.ponerChill(app, zen);
        // Con apuesta, el libro es del Vintage Board (el clasico lleva franjas: JuegoFranjasTest)
        if (!zen) app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(zen, juego.mesa.chill);
        return juego.mesa;
    }

    /** Los estados que se miran: sin cartas; tres y dos, con totales de dos cifras; pasado, con el oponente plantado; y nueve cartas, con la ronda cerrada. */
    private static final int VACIA = 0, MEDIA = 1, PASADO = 2, LLENA = 3, ESTADOS = 4;

    private JuegoMesa mesa(int estado) {
        switch (estado) {
            case VACIA: return mesa("", "", "0000", false, 1, 2);
            case MEDIA: return mesa("7,4,6", "9,8", "0100", false, 1, 1);
            case PASADO: return mesa("9,7,7", "10,8", "0100", true, 2, 1);
            default:
                JuegoMesa m = mesa("1,2,1,3,2,1,4,2", "1,3,2,2,3,1,4,2", "0100", true, 0, 1);
                jugarYAcabar(m);
                assertEquals(9, m.partida().enMesa(H));
                return m;
        }
    }

    private void jugarYAcabar(JuegoMesa m) {
        m.cartas[0].performClick();
        for (int i = 0; i < 100 && m.partida().ganadorRonda() == JuegoPartida.NADIE; i++) JuegoVistaArnes.pasar(100);
        JuegoVistaArnes.pasar(900);
        JuegoVistaArnes.disponer(abierta.get());
    }

    private JuegoMesa finDePartida() {
        JuegoMesa m = mesa("9,8", "10,9", "0100", true, 2, 2);
        jugarYAcabar(m);
        assertTrue(m.partida().terminada() && m.cartelVisible());
        return m;
    }

    private interface Caso { void mirar(String donde, String pantalla) throws Exception; }

    private void enTodas(Caso c) throws Exception {
        for (String pantalla : PANTALLAS) for (float letra : LETRAS) for (String idioma : IDIOMAS) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + pantalla);
            RuntimeEnvironment.setFontScale(letra);
            c.mirar(idioma + " " + pantalla + " letra " + letra, pantalla);
        }
    }

    private static Rect r(View v) { return JuegoMedidasArnes.enPantalla(v); }

    private static void aparte(String que, RectF a, RectF b) {
        assertFalse(que + ": " + a + " y " + b, a.width() > 0 && b.width() > 0 && RectF.intersects(a, b));
    }

    // ================================================================== (a), (b) y (c): las dos paginas

    @Test
    public void lasDosPaginasDejanUnHuecoEnElCentroYNadaSePisaDentro() throws Exception {
        final int[] casos = {0};
        for (int modo = 0; modo < 2; modo++) {
            zen = modo == 1;
            enTodas(new Caso() {
                @Override public void mirar(String donde, String pantalla) {
                    for (int estado = 0; estado < ESTADOS; estado++) {
                        JuegoMesa m = mesa(estado);
                        paginas(donde + (zen ? " zen" : "") + " estado " + estado, pantalla, m, estado);
                        casos[0]++;
                    }
                }
            });
        }
        assertEquals(2 * PANTALLAS.length * 2 * 3 * ESTADOS, casos[0]);
    }

    private void paginas(String s, String pantalla, JuegoMesa m, int estado) { paginas(s, pantalla, m, estado, CARTA_ANTES); }

    private void paginas(String s, String pantalla, JuegoMesa m, int estado, float antes) {
        float dp = dp(), centro = m.getWidth() / 2f;
        assertTrue(s, m.libro() && m.pareados() && !m.lateral());
        JuegoTablero yo = m.panel[H], el = m.panel[EL];
        assertTrue(s + ": el jugador a la izquierda del centro y el oponente a la derecha", yo.getRight() <= centro - 6 * dp && el.getLeft() >= centro + 6 * dp);
        assertEquals(s + ": el hueco, centrado", centro - yo.getRight(), el.getLeft() - centro, 1.5f);
        assertTrue(s, yo.getTop() == el.getTop() && yo.getWidth() == el.getWidth() && yo.getHeight() == el.getHeight());
        assertTrue(s + ": bajo la barra", yo.getTop() >= m.barra.getBottom());
        assertEquals(s + ": sin tanteo en la barra: las rondas van en cada pagina", View.INVISIBLE, m.tanteo.getVisibility());
        assertEquals(s + ": los dos totales, a la misma altura", yo.rectContador().centerY(), el.rectContador().centerY(), 1.5f);
        float limite = yo.getHeight() - k().vidrio(1, 0, true).sombraPx();
        int[] ganadas = {m.partida().rondasGanadas(H), m.partida().rondasGanadas(EL)};
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            String q = s + ", pagina " + j;
            assertTrue(q + ": lleva las rondas de su jugador", t.conRondas());
            assertEquals(q, ganadas[j], t.rondas());
            List<RectF> piezas = new ArrayList<>();
            List<String> nombres = new ArrayList<>();
            piezas.add(t.rectNombre()); nombres.add("nombre");
            piezas.add(t.rectContador()); nombres.add("total");
            for (int i = 0; i < 3; i++) {
                assertTrue(q + ": puntos de ronda de " + t.rectRonda(i).width() / dp + " dp", t.rectRonda(i).width() >= 14 * dp);
                piezas.add(t.rectRonda(i)); nombres.add("ronda " + i);
            }
            if (t.rectEstado() != null) { piezas.add(t.rectEstado()); nombres.add("estado"); }
            if (t.rectDestello() != null) { piezas.add(t.rectDestello()); nombres.add("destello"); }
            if (j == H) assertNull(q + ": su mano no va boca abajo", t.rectDorso(0));
            else for (int i = 0; i < 4; i++) {
                if (zen && m.partida().usada(EL, i)) continue;     // la gastada no esta
                RectF d = t.rectDorso(i);
                assertNotNull(q + ": la mano del oponente, a la vista", d);
                assertTrue(q + ": dorsos de " + d.width() / dp + " x " + d.height() / dp + " dp", d.width() >= (antes < CARTA_ANTES ? 24 : 28) * dp && d.height() >= (antes < CARTA_ANTES ? 34 : 38) * dp);
                piezas.add(d); nombres.add("dorso " + i);
            }
            for (int i = 0; i < 9; i++) {
                if (zen && i >= m.partida().enMesa(j)) break;       // en modo zen, donde no hay carta no hay nada
                piezas.add(t.rectHueco(i)); nombres.add("carta " + i);
            }
            RectF dentro = new RectF(8 * dp, 8 * dp, t.getWidth() - 8 * dp, limite - 8 * dp);
            for (int a = 0; a < piezas.size(); a++) {
                RectF p = piezas.get(a);
                assertTrue(q + ": " + nombres.get(a) + " entero dentro de la pagina " + p, p.width() > 0 && p.left >= dentro.left && p.top >= dentro.top && p.right <= dentro.right && p.bottom <= dentro.bottom);
                for (int b = a + 1; b < piezas.size(); b++) aparte(q + ": " + nombres.get(a) + " y " + nombres.get(b), p, piezas.get(b));
            }
            assertTrue(q + ": el nombre se lee: " + t.rectNombre().height() / dp, t.rectNombre().height() >= 11 * dp);
            assertTrue(q + ": el total es lo mayor de la pagina: " + t.rectContador().height() / dp, t.rectContador().height() >= 38 * dp);
            float cw = t.rectHueco(0).width() / dp, ch = t.rectHueco(0).height() / dp;
            assertTrue(q + ": mas altas que anchas: " + cw + " x " + ch, ch > cw * 1.05f && ch <= cw * 1.46f);
            boolean pequena = pantalla.equals(CUADRADA);
            assertTrue(q + ": cartas de " + cw + " dp, antes " + antes, cw >= antes * (pequena ? 1f : 1.25f));
        }
        assertEquals(s + ": el total mide lo mismo en las dos", yo.rectContador().height(), el.rectContador().height(), 1.5f);
    }

    /** Los huecos vacios del libro son grandes y con pocas cartas llamaban mas que ellas: se notan menos que en el telefono, y en alto contraste se quedan enteros. */
    @Test
    public void losHuecosVaciosSeVenMenosQueLasCartas() {
        for (String t : new String[]{Themes.ESTELAR.id, Themes.NOCHE.id, Themes.CONTRASTE.id}) {
            tema = t;
            JuegoMesa m = mesa(MEDIA);
            JuegoTablero p = m.panel[EL];
            float dp = dp();
            Bitmap libro = foto();
            RectF h = p.rectHueco(5);
            Rect z = JuegoMedidasArnes.enPantalla(p, h);
            // El canto (a 1 px de su borde de arriba) contra lo que hay entre dos filas
            double canto = JuegoMedidasArnes.lum(libro.getPixel(z.centerX(), z.top + 1)), aire = JuegoMedidasArnes.lum(libro.getPixel(z.centerX(), z.top - Math.round(4 * dp)));
            double razon = JuegoMedidasArnes.razon(canto, aire);
            System.out.println("MEDIDA hueco vacio del libro, " + t + ": canto a " + String.format(Locale.ROOT, "%.2f", razon) + ":1 de su alrededor");
            if (t.equals(Themes.CONTRASTE.id)) assertTrue(t + ": en alto contraste, como siempre: " + razon, razon > 1.5);
            else assertTrue(t + ": tenue, pero esta: " + razon, razon > 1.02 && razon < 1.45);
        }
    }

    // ================================================================== (d) la franja de la mano

    @Test
    public void laManoLosAccesosYLosBotonesCabenEnSuFranjaSinTocarsePorError() throws Exception {
        for (int modo = 0; modo < 2; modo++) {
            zen = modo == 1;
            enTodas(new Caso() {
                @Override public void mirar(String s, String pantalla) {
                    JuegoMesa m = mesa(PASADO);              // «Perder la ronda» es el rotulo mas largo
                    float dp = dp();
                    int lado = Math.round(48 * dp) - 1, arriba = Integer.MAX_VALUE, abajo = 0;
                    List<View> tocables = new ArrayList<>(java.util.Arrays.asList((View) m.terminar, m.plantar, m.acceso[0], m.acceso[1]));
                    for (JuegoCartaView c : m.cartas) tocables.add(c);
                    for (int i = 0; i < tocables.size(); i++) {
                        View v = tocables.get(i);
                        assertEquals(s, View.VISIBLE, v.getVisibility());
                        assertTrue(s + ": " + v.getClass().getSimpleName() + " de " + v.getWidth() / dp + " x " + v.getHeight() / dp + " dp", v.getWidth() >= lado && v.getHeight() >= lado);
                        assertTrue(s + ": dentro de la pantalla", v.getLeft() >= 0 && v.getRight() <= m.getWidth() && v.getBottom() <= m.getHeight());
                        assertTrue(s + ": bajo las paginas", v.getTop() >= m.panel[H].getBottom() - k().vidrio(1, 0, true).sombraPx());
                        for (int j = i + 1; j < tocables.size(); j++) assertFalse(s + ": " + i + " y " + j + " se pisan", Rect.intersects(r(v), r(tocables.get(j))));
                    }
                    // Los accesos: en columna entre la mano y los botones, y sin quedar pegados a ninguno
                    for (JuegoAcceso a : m.acceso) {
                        assertTrue(s + ": de la mano a los accesos hay " + (a.getLeft() - m.cartas[3].getRight()) / dp + " dp", a.getLeft() - m.cartas[3].getRight() >= 6 * dp);
                        assertTrue(s + ": y de los accesos a los botones, " + (m.terminar.getLeft() - a.getRight()) / dp, m.terminar.getLeft() - a.getRight() >= 8 * dp
                                && m.plantar.getLeft() - a.getRight() >= 8 * dp);
                        assertTrue(s + ": a la altura de la mano", a.getTop() >= m.cartas[0].getTop() && a.getBottom() <= m.cartas[0].getBottom());
                    }
                    assertTrue(s + ": las reglas encima del sonido", m.acceso[0].getLeft() == m.acceso[1].getLeft() && m.acceso[0].getBottom() <= m.acceso[1].getTop());
                    RectF ca = m.acceso[0].rectCristal();
                    assertTrue(s + ": entre sus cristales, 8 dp", m.acceso[1].getTop() + ca.top - (m.acceso[0].getTop() + ca.bottom) >= 7.5f * dp);
                    assertTrue(s + ": el principal, encima y mayor", m.terminar.getBottom() <= m.plantar.getTop() && m.terminar.getHeight() > m.plantar.getHeight());
                    for (TextView b : new TextView[]{m.terminar, m.plantar}) {
                        assertEquals(s, 1, b.getLayout().getLineCount());
                        assertEquals(s, 0, b.getLayout().getEllipsisCount(0));
                        assertTrue(s + ": «" + b.getText() + "» cabe", b.getLayout().getLineWidth(0) <= b.getWidth() - b.getTotalPaddingLeft() - b.getTotalPaddingRight() + 0.5f);
                    }
                }
            });
        }
    }

    // ================================================================== (e) la hoja de signo y el cartel

    private void textoEntero(String s, TextView t) {
        assertEquals(s, View.VISIBLE, t.getVisibility());
        assertTrue(s + ": «" + t.getText() + "» con texto", t.getText().length() > 0);
        for (int l = 0; l < t.getLayout().getLineCount(); l++) assertEquals(s + ": «" + t.getText() + "» sin puntos suspensivos", 0, t.getLayout().getEllipsisCount(l));
        assertTrue(s + ": «" + t.getText() + "» cabe a lo alto", t.getLayout().getHeight() <= t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom() + 1);
        View sobre = (View) t.getParent();
        assertTrue(s + ": «" + t.getText() + "» dentro de su sitio", t.getTop() >= 0 && t.getBottom() <= sobre.getHeight());
    }

    /** La hoja o el cartel, en la franja: sin tapar nada de las paginas ni salirse por abajo. */
    private void enLaFranja(String s, JuegoMesa m, View hoja) {
        assertTrue(s + ": no sube sobre las paginas: " + hoja.getTop() + " y " + m.panel[H].getBottom(), hoja.getTop() >= m.panel[H].getBottom() - k().vidrio(1, 0, true).sombraPx());
        assertTrue(s + ": dentro de la pantalla", hoja.getBottom() <= m.getHeight() && hoja.getLeft() >= 0 && hoja.getRight() <= m.getWidth());
    }

    @Test
    public void laHojaDeSignoYElCartelOcupanLaFranjaYNoTapanLasPaginas() throws Exception {
        zen = false;
        final float[] menor = {99};
        enTodas(new Caso() {
            @Override public void mirar(String s, String pantalla) {
                JuegoMesa m = mesa(PASADO);
                m.cartas[2].performClick();
                JuegoVistaArnes.disponer(abierta.get());
                assertTrue(m.eligiendoSigno());
                float dp = dp();
                enLaFranja(s + ", signo", m, m.signo);
                for (TextView t : new TextView[]{m.signoMasTexto, m.signoMenosTexto, m.signoCancelar}) textoEntero(s + ", signo", t);
                for (View v : new View[]{m.signoMas, m.signoMenos, m.signoCancelar}) assertTrue(s + ", signo: tocable de " + v.getHeight() / dp, v.getHeight() >= 48 * dp - 1 && v.getWidth() >= 48 * dp - 1);
                for (View v : new View[]{m.signoMas, m.signoMenos}) assertTrue(s + ": cada opcion, entera en la hoja", r(v).top >= r(m.signo).top && r(v).bottom <= r(m.signo).bottom);

                m = mesa(LLENA);
                assertTrue(m.cartelVisible());
                enLaFranja(s + ", fin de ronda", m, m.cartel);
                for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelBoton}) textoEntero(s + ", fin de ronda", t);
                for (JuegoAcceso a : m.acceso) sobreElCartel(s + ", fin de ronda, acceso " + a.que(), m, a);

                m = finDePartida();
                enLaFranja(s + ", fin de partida", m, m.cartel);
                for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos, m.cartelBoton}) textoEntero(s + ", fin de partida", t);
                menor[0] = Math.min(menor[0], m.cartelDetalle.getTextSize() / dp);
                assertTrue(s + ": la letra del cartel no baja de su tamano normal: " + m.cartelDetalle.getTextSize() / dp + " dp", m.cartelDetalle.getTextSize() >= 14 * dp);
                assertEquals(s + ": acabada la partida, el de las reglas se quita", View.GONE, m.acceso[JuegoAcceso.REGLAS].getVisibility());
                sobreElCartel(s + ", fin de partida, sonido", m, m.acceso[JuegoAcceso.SONIDO]);
                // Las rondas de los dos, a la vista: van en la cabecera de cada pagina, que el cartel no toca
                assertEquals(3, m.panel[H].rondas());
                assertEquals(2, m.panel[EL].rondas());
                for (int j = 0; j < 2; j++) for (int i = 0; i < 3; i++) {
                    Rect punto = JuegoMedidasArnes.enPantalla(m.panel[j], m.panel[j].rectRonda(i));
                    assertTrue(s + ": la ronda " + i + " de " + j + ", a la vista", m.panel[j].conRondas() && !punto.isEmpty() && punto.bottom < r(m.cartel).top);
                }
            }
        });
        System.out.println("MEDIDA letra menor del detalle del cartel en el libro: " + menor[0] + " dp");
    }

    private void sobreElCartel(String s, JuegoMesa m, JuegoAcceso a) {
        Rect c = JuegoMedidasArnes.enPantalla(a, a.rectCristal()), cartel = r(m.cartel);
        assertEquals(s, View.VISIBLE, a.getVisibility());
        assertTrue(s + ": entero dentro del cartel: " + c + " en " + cartel, cartel.contains(c) && a.getWidth() >= 48 * dp() - 1 && a.getHeight() >= 48 * dp() - 1);
        for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos, m.cartelBoton}) {
            if (t.getVisibility() != View.VISIBLE) continue;
            Rect q = r(t);
            if (t != m.cartelBoton) {                        // lo escrito, no toda su caja
                float ancho = 0;
                for (int l = 0; l < t.getLayout().getLineCount(); l++) ancho = Math.max(ancho, t.getLayout().getLineWidth(l));
                q = new Rect(Math.round(q.exactCenterX() - ancho / 2), q.top, Math.round(q.exactCenterX() + ancho / 2), q.bottom);
            }
            assertFalse(s + ": no pisa «" + t.getText() + "»", Rect.intersects(c, q));
        }
        assertFalse(s + ": los dos accesos no se pisan", m.acceso[0].getVisibility() == View.VISIBLE && Rect.intersects(r(m.acceso[0]), r(m.acceso[1])));
    }

    @Test
    public void losAccesosQueQuedanSobreElCartelFuncionanConElDedo() {
        for (String pantalla : PANTALLAS) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = mesa(LLENA);
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            boolean antes = JuegoBanco.sonido(app);
            JuegoVistaArnes.tocar(abierta.get(), m.acceso[JuegoAcceso.SONIDO], 0.5f, 0.5f);
            assertEquals(pantalla + ": el altavoz cambia el sonido", !antes, JuegoBanco.sonido(app));
            assertTrue(pantalla + ": y el cartel sigue", m.cartelVisible());
            JuegoVistaArnes.tocar(abierta.get(), m.acceso[JuegoAcceso.REGLAS], 0.5f, 0.5f);
            JuegoPantalla juego = JuegoVistaArnes.paginador(abierta.get()).juego();
            assertEquals(pantalla + ": el «?» abre las reglas", JuegoPantalla.REGLAS, juego.pantalla());
            assertTrue(juego.atras());
            assertTrue(pantalla + ": y se vuelve al mismo cartel", juego.pantalla() == JuegoPantalla.MESA && juego.mesa.cartelVisible());
            // Acabada la partida queda solo el del sonido
            m = finDePartida();
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            antes = JuegoBanco.sonido(app);
            JuegoVistaArnes.tocar(abierta.get(), m.acceso[JuegoAcceso.SONIDO], 0.5f, 0.5f);
            assertEquals(pantalla, !antes, JuegoBanco.sonido(app));
        }
    }

    /** Al cerrarse el cartel, el "?" y el altavoz vuelven bajo la parte izquierda de su boton: el segundo toque de un toque doble no los activa. */
    @Test
    public void unToqueDobleEnSiguienteRondaNoAbreLasReglasNiCambiaElSonido() {
        for (String pantalla : new String[]{FOLD, GIRADO}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = mesa(MEDIA);
            Rect[] sitio = {r(m.acceso[0]), r(m.acceso[1])};     // donde van mientras se juega
            for (int j = 0; j < 2; j++) for (long entre : new long[]{120, 250}) {
                m = mesa(LLENA);
                JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
                boolean sonido = JuegoBanco.sonido(app);
                String s = pantalla + ", acceso " + j + ", a los " + entre + " ms";
                Rect comun = new Rect(sitio[j]);
                assertTrue(s + ": la prueba prueba algo: el boton lo tapa", comun.intersect(r(m.cartelBoton)) && comun.width() > 8 && comun.height() > 8);
                JuegoVistaArnes.tocarDosVeces(abierta.get(), comun.exactCenterX(), comun.exactCenterY(), entre);
                assertFalse(s + ": el primer toque cierra el cartel", m.cartelVisible());
                assertEquals(s + ": no se abren las reglas", JuegoPantalla.MESA, JuegoVistaArnes.paginador(abierta.get()).juego().pantalla());
                assertEquals(s + ": el sonido, como estaba", sonido, JuegoBanco.sonido(app));
            }
        }
    }

    /** En una pantalla cuadrada mas pequena y con la apuesta mayor, el resultado sigue cabiendo en la franja. */
    @Test
    public void enUnaPantallaCuadradaPequenaElResultadoNoSubeSobreLasPaginas() {
        apuesta = 100;
        for (float letra : LETRAS) for (String idioma : IDIOMAS) {
            RuntimeEnvironment.setQualifiers(idioma + "-w600dp-h600dp-xhdpi");
            RuntimeEnvironment.setFontScale(letra);
            JuegoMesa m = finDePartida();
            assertTrue(m.libro());
            String s = idioma + " letra " + letra;
            enLaFranja(s, m, m.cartel);
            for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos, m.cartelBoton}) textoEntero(s, t);
            assertTrue(s + ": letra de " + m.cartelDetalle.getTextSize() / dp() + " dp", m.cartelDetalle.getTextSize() >= 13.4f * dp());
        }
    }

    /**
     * Con la informacion al lado de la rejilla o encima, las cartas no encogen por tener mas pantalla ni quedan por
     * debajo de las de la version anterior ({@code antes}, medidas en ella).
     */
    @Test
    public void enUnaPantallaAnchaYBajaLasCartasNoEncogen() {
        int[][] casos = {{880, 600, 65}, {920, 600, 70}, {920, 640, 72}, {960, 640, 76}, {1024, 768, 76}};
        for (int modo = 0; modo < 2; modo++) for (int[] q : casos) {
            zen = modo == 1;
            RuntimeEnvironment.setQualifiers("es-rMX-w" + q[0] + "dp-h" + q[1] + "dp-land-xhdpi");
            JuegoMesa m = mesa(PASADO);
            float carta = m.panel[H].rectHueco(0).width() / dp();
            String s = q[0] + " x " + q[1] + (zen ? " zen" : "");
            System.out.println("MEDIDA pagina ancha y baja, " + s + ": cartas de " + carta + " dp (antes " + q[2] + ")");
            assertTrue(s + ": cartas de " + carta + " dp, antes " + q[2], carta >= q[2] - 0.5f);
            paginas(s, CUADRADA, m, PASADO, q[2]);
        }
    }

    /** El "?" y el altavoz, medidos sobre lo pintado: sobre el cartel en los ocho temas y, en modo zen (que no lo lleva), en la franja. */
    @Test
    public void elDibujoDeLosAccesosSeVeSobreElCartelYEnModoZen() {
        double peor = 99;
        String donde = "";
        for (String pantalla : new String[]{FOLD, GIRADO}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            for (int i = 0; i < Themes.ALL.length + 2; i++) {
                zen = i >= Themes.ALL.length;
                tema = Themes.ALL[zen ? 0 : i].id;
                JuegoMesa m = mesa(i == Themes.ALL.length + 1 ? MEDIA : LLENA);
                assertEquals(!zen, m.cartelVisible());
                Bitmap b = foto();
                for (JuegoAcceso a : m.acceso) {
                    Rect c = JuegoMedidasArnes.enPantalla(a, a.rectCristal());
                    int d = Math.round(7 * dp());
                    JuegoMedidasArnes.Medida med = JuegoMedidasArnes.medir(b, new Rect(c.left + d, c.top + d, c.right - d, c.bottom - d));
                    String s = pantalla + " " + (zen ? "zen" : tema) + ", acceso " + a.que();
                    assertTrue(s + ": se pinta", med.nTinta > 20);
                    // El "?" es una letra: 4,5:1; el altavoz, un dibujo: 3:1
                    assertTrue(s + ": " + med, med.contraste >= (a.que() == JuegoAcceso.REGLAS ? 4.5 : 3));
                    if (med.contraste < peor) { peor = med.contraste; donde = s; }
                }
            }
        }
        System.out.println(String.format(Locale.ROOT, "MEDIDA accesos sobre el cartel y en zen, el peor: %.2f:1 (%s)", peor, donde));
    }

    // ================================================================== (f) el pliegue

    /**
     * Tal como se sujeta, el plegable tiene el pliegue en la linea vertical del centro (se supone: es lo unico que se
     * puede afirmar sin el en la mano). Ninguna carta, cifra, texto ni boton de jugar la cruza.
     */
    @Test
    public void laLineaCentralNoCortaNingunaCartaNiCifra() {
        for (int modo = 0; modo < 2; modo++) for (float letra : LETRAS) for (String idioma : IDIOMAS) {
            zen = modo == 1;
            RuntimeEnvironment.setQualifiers(idioma + "-" + FOLD);
            RuntimeEnvironment.setFontScale(letra);
            String s = idioma + " letra " + letra + (zen ? " zen" : "");
            JuegoMesa m = mesa(MEDIA);
            int centro = r(m).centerX();
            for (JuegoTablero t : m.panel) noCruza(s, centro, r(t));
            for (JuegoCartaView c : m.cartas) noCruza(s + ", mano", centro, JuegoMedidasArnes.enPantalla(c, c.rectCarta()));
            for (View v : new View[]{m.acceso[0], m.acceso[1], m.terminar, m.plantar}) noCruza(s, centro, r(v));
            m.cartas[2].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            for (View v : new View[]{m.signoMas, m.signoMenos, m.signoCancelar}) noCruza(s + ", signo", centro, r(v));
            noCruza(s + ", signo", centro, r((View) m.signoCancelar.getParent()));
            if (zen) continue;
            m = finDePartida();
            noCruza(s + ", cartel", centro, r((View) m.cartelTitulo.getParent()));
            noCruza(s + ", cartel", centro, r(m.cartelBoton));
        }
    }

    private static void noCruza(String s, int x, Rect q) { assertTrue(s + ": " + q + " cruza el centro (" + x + ")", q.right <= x || q.left >= x); }

    // ================================================================== donde no hay libro

    /**
     * Una tableta en vertical se queda con los paneles uno encima del otro: dos paginas a su tamano maximo, con la
     * mano debajo, dejarian vacio mas de un quinto del alto. El telefono, la tapa y el apaisado tampoco cambian.
     */
    @Test
    public void laTabletaEnVerticalYLosTelefonosNoPasanAlLibro() {
        for (String pantalla : new String[]{"w800dp-h1280dp-port-xhdpi", "w600dp-h960dp-port-xhdpi", "w411dp-h914dp-port-420dpi", "w411dp-h960dp-port-420dpi", "w360dp-h640dp-port-420dpi",
                "w360dp-h400dp-port-420dpi", "w914dp-h411dp-land-420dpi"}) {
            RuntimeEnvironment.setQualifiers("es-rMX-" + pantalla);
            JuegoMesa m = mesa(MEDIA);
            assertFalse(pantalla, m.libro() || m.panel[H].libro() || m.panel[EL].libro());
        }
        RuntimeEnvironment.setQualifiers("es-rMX-w800dp-h1280dp-port-xhdpi");
        JuegoMesa m = mesa(MEDIA);
        float dp = dp();
        assertFalse("uno encima del otro", m.pareados());
        assertEquals(View.VISIBLE, m.tanteo.getVisibility());
        m.panel[H].libro(true);                              // lo que ocuparia una pagina en esa pantalla
        int pagina = m.panel[H].altoMaximo(Math.round((800 - 2 * 16 - 14) / 2f * dp));
        m.panel[H].libro(false);
        float mano = 124 * 1.4f * dp, ocupa = m.barra.getHeight() + pagina + mano + 40 * dp;
        System.out.println("MEDIDA 800 x 1280 en libro: ocuparia " + ocupa / dp + " de " + m.getHeight() / dp + " dp");
        assertTrue("el libro dejaria vacio " + (m.getHeight() - ocupa) / dp + " dp", m.getHeight() - ocupa > m.getHeight() / 5f);
    }
}
