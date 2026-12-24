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
 * Lo que el modo zen (chill, por dentro) promete a la vista, medido sobre los pixeles de la pantalla: en la mesa solo
 * esta lo necesario (ni casillas vacias, ni bordes, ni anillos, ni rellenos de estado), da menos luz que el tema mas
 * oscuro del juego normal, no lleva nada de azul y aun asi se lee. Y lo que no se ve se sigue oyendo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoZenTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final String TELEFONO = "w411dp-h914dp-port-420dpi", TAPA = "w360dp-h400dp-port-420dpi", FOLD = "w750dp-h832dp-port-420dpi",
            FOLD_GIRADO = "w832dp-h750dp-land-420dpi", APAISADO = "w914dp-h411dp-land-420dpi";
    private static final String[] TRES = {TELEFONO, TAPA, FOLD};
    private static final float DP = 2.625f;
    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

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
        org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        RuntimeEnvironment.setFontScale(1f);
        animaciones(1f);
    }

    /** Las animaciones del sistema: apagadas (0) o a su paso (1). */
    private static void animaciones(float escala) {
        try {
            android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
        animaciones(0f);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private JuegoPantalla abrir(String tema) {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        return JuegoVistaArnes.alJuego(abierta.get());
    }

    private Bitmap foto() { return JuegoVistaArnes.foto(abierta.get()); }

    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(abierta.get()).juego(); }

    /** Los estados de la mesa que se miran. */
    private static final int MI_TURNO = 0, SU_TURNO = 1, MUCHAS = 2, MAS_DE_20 = 3, UNA_FILA = 4, DOS_FILAS = 5, TRES_FILAS_SUYAS = 6;

    /** La mesa en uno de esos estados: en modo zen y sin apuesta, o ({@code zen} false) la del juego normal con ese tema. */
    private JuegoMesa mesa(int cual, boolean zen, String tema) {
        limpiar();
        JuegoMedidasArnes.Lado h, r;
        int fase = JuegoPartida.FASE_DECIDIR, turno = H;
        String mano = "p3,n2,d4,p5", suya = "p2,n1,p1,p4";
        switch (cual) {
            case SU_TURNO:
                h = new JuegoMedidasArnes.Lado(mano, "1000", "7,3,p3", false);
                r = new JuegoMedidasArnes.Lado(suya, "0100", "9,3", false);
                fase = JuegoPartida.FASE_ROBAR;
                turno = EL;
                break;
            case MUCHAS:
                h = new JuegoMedidasArnes.Lado("p1,n2,d4,p5", "1010", "2,1,p1,3,d4-,2,4,5", false);
                r = new JuegoMedidasArnes.Lado(suya, "0101", "3,1,2,4", false);
                break;
            case MAS_DE_20:
                h = new JuegoMedidasArnes.Lado(mano, "0000", "9,8,5", false);
                r = new JuegoMedidasArnes.Lado(suya, "0100", "10,7", true);
                break;
            case UNA_FILA:
                h = new JuegoMedidasArnes.Lado(mano, "0000", "2", false);
                r = new JuegoMedidasArnes.Lado(suya, "0000", "4", false);
                break;
            case DOS_FILAS:
                h = new JuegoMedidasArnes.Lado(mano, "0000", "2,1,3,4,2", false);
                r = new JuegoMedidasArnes.Lado(suya, "0000", "4,2,1", false);
                break;
            case TRES_FILAS_SUYAS:
                h = new JuegoMedidasArnes.Lado(mano, "0000", "9,3", false);
                r = new JuegoMedidasArnes.Lado(suya, "0000", "4,2,1,3,1,2,1", false);
                break;
            default:
                h = new JuegoMedidasArnes.Lado(mano, "0000", "7,6", false);
                r = new JuegoMedidasArnes.Lado(suya, "0100", "9,3", false);
                break;
        }
        h.ganadas = 1;
        assertNotNull("un estado posible: " + cual, JuegoMedidasArnes.estado(app, 5, fase, turno, false, 2, H, h, r));
        if (zen) {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putInt("creditos", 100).putBoolean("libre", true).commit();
            JuegoBanco.ponerChill(app, true);
        }
        JuegoPantalla juego = abrir(tema);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        assertEquals(zen, juego.mesa.chill);
        return juego.mesa;
    }

    private JuegoMesa zen(int cual) { return mesa(cual, true, Themes.ESTELAR.id); }

    private void pantalla(String q) { RuntimeEnvironment.setQualifiers("es-rMX-" + q); }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    // ================================================================== (a) solo lo necesario

    /** El color medio de una franja, por canales. */
    private static double[] media(Bitmap b, float l, float t, float r, float d) {
        double[] s = new double[3];
        int n = 0;
        for (int y = Math.round(t); y < Math.round(d); y++) for (int x = Math.round(l); x < Math.round(r); x++) {
            int c = b.getPixel(x, y);
            s[0] += (c >> 16) & 255;
            s[1] += (c >> 8) & 255;
            s[2] += c & 255;
            n++;
        }
        for (int i = 0; i < 3; i++) s[i] /= Math.max(1, n);
        return s;
    }

    private static double lejos(double[] a, double[] b) { return Math.max(Math.abs(a[0] - b[0]), Math.max(Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2]))); }

    /** Lo que ese color se sale de lo que va de uno a otro: 0 si es un paso intermedio de un escalon; mas, si es una linea. */
    private static double linea(double[] v, double[] a, double[] b) {
        double m = 0;
        for (int i = 0; i < 3; i++) m = Math.max(m, Math.max(v[i] - Math.max(a[i], b[i]), Math.min(a[i], b[i]) - v[i]));
        return m;
    }

    /**
     * Cuanto se nota el canto de ese rectangulo (en px de la captura), de 0 a 255: lo que una linea en su borde de
     * arriba o en el de la izquierda se sale de los colores que hay a sus dos lados. Un escalon suave entre dentro y
     * fuera da 0; un borde, un anillo o un marco, no.
     */
    private static double canto(Bitmap b, RectF r) {
        float x0 = r.left + r.width() * 0.3f, x1 = r.right - r.width() * 0.3f, y0 = r.top + r.height() * 0.3f, y1 = r.bottom - r.height() * 0.3f;
        double[] fuera = media(b, x0, r.top - 9, x1, r.top - 6), dentro = media(b, x0, r.top + 16, x1, r.top + 19);
        double[] fueraX = media(b, r.left - 9, y0, r.left - 6, y1), dentroX = media(b, r.left + 16, y0, r.left + 19, y1);
        double mayor = 0;
        for (int i = -4; i < 8; i++) {
            mayor = Math.max(mayor, linea(media(b, x0, r.top + i, x1, r.top + i + 1), fuera, dentro));
            mayor = Math.max(mayor, linea(media(b, r.left + i, y0, r.left + i + 1, y1), fueraX, dentroX));
        }
        return mayor;
    }

    private static RectF en(View v, RectF r) { return new RectF(JuegoMedidasArnes.enPantalla(v, r)); }

    /** Lo que se aparta el fondo de la pastilla de estado del panel que tiene justo encima. */
    private static double relleno(Bitmap b, JuegoTablero t) {
        RectF e = en(t, t.rectEstado()), dibujo = en(t, t.rectIconoEstado());
        float alto = e.height(), x0 = dibujo.right + 1, x1 = x0 + Math.max(2, alto * 0.2f - 3);     // entre el dibujo y el texto no hay nada escrito
        return lejos(media(b, x0, e.centerY() - alto * 0.2f, x1, e.centerY() + alto * 0.2f), media(b, x0, e.top - 7, x1, e.top - 3));
    }

    @Test
    public void enLaMesaNoHayCasillasVaciasNiBordesNiAnillosNiRellenos() {
        for (String q : new String[]{TELEFONO, TAPA, FOLD, FOLD_GIRADO, APAISADO}) {
            pantalla(q);
            double casilla = 0, borde = 0, fondo = 0;
            for (int cual : new int[]{MI_TURNO, SU_TURNO, MUCHAS, MAS_DE_20}) {
                JuegoMesa m = zen(cual);
                JuegoVistaArnes.pasar(1200);             // la luz del panel, posada
                Bitmap b = foto();
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j];
                    for (int i = m.partida().enMesa(j); i < JuegoPartida.MESA_MAX; i++) {
                        // Con las cartas centradas, la ultima fila puede caer fuera del panel: ahi no se pintaria nada
                        if (t.rectHueco(i).bottom + 12 > t.getHeight()) continue;
                        casilla = Math.max(casilla, canto(b, en(t, t.rectHueco(i))));
                    }
                    RectF p = new RectF(JuegoMedidasArnes.enPantalla(t));
                    p.inset(1, 1);
                    if (p.left > 12) borde = Math.max(borde, canto(b, p));
                    if (t.rectEstado() != null) fondo = Math.max(fondo, relleno(b, t));
                    assertNull("sin destello", t.rectDestello());
                }
                assertEquals("sin RONDA en la barra", View.GONE, ((View) m.cifraRonda.getParent()).getVisibility());
            }
            // Lo mismo en el juego normal, para saber que la medida ve lo que tiene que ver
            JuegoMesa n = mesa(MI_TURNO, false, Themes.NOCHE.id);
            Bitmap b = foto();
            double casillaN = canto(b, en(n.panel[EL], n.panel[EL].rectHueco(4))), bordeN = canto(b, dentro1(n.panel[H])), fondoN = relleno(b, n.panel[H]);
            System.out.println(String.format(Locale.ROOT, "MEDIDA zen %s: canto de casilla vacia %.1f (normal %.1f), borde de panel %.1f (normal %.1f), relleno de estado %.1f (normal %.1f)",
                    q, casilla, casillaN, borde, bordeN, fondo, fondoN));
            assertTrue(q + ": la medida ve las casillas del juego normal: " + f(casillaN), casillaN > 8);
            assertTrue(q + ": y su anillo: " + f(bordeN), bordeN > 40);
            assertTrue(q + ": y su pastilla: " + f(fondoN), fondoN > 40);
            assertTrue(q + ": en modo zen no se pinta ninguna casilla vacia: " + f(casilla), casilla < 3);
            assertTrue(q + ": ni borde ni anillo de panel: " + f(borde), borde < 3);
            assertTrue(q + ": ni relleno bajo el estado: " + f(fondo), fondo < 4);
        }
    }

    private static RectF dentro1(View v) {
        RectF p = new RectF(JuegoMedidasArnes.enPantalla(v));
        p.inset(1, 1);
        return p;
    }

    /** Sin rellenos, los estados se siguen distinguiendo: cada uno con su dibujo, y con mas luz el de quien gana que el de quien pierde. */
    @Test
    public void cadaEstadoTieneSuDibujo() {
        JuegoMesa m = zen(MI_TURNO);
        JuegoTablero t = m.panel[H];
        int[] tipos = {JuegoTablero.TURNO, JuegoTablero.PLANTADO, JuegoTablero.VEINTE, JuegoTablero.SOBRE, JuegoTablero.GANA, JuegoTablero.PIERDE, JuegoTablero.EMPATE};
        List<boolean[]> dibujos = new ArrayList<>();
        double gana = 0, pierde = 0;
        for (int tipo : tipos) {
            if (tipo == JuegoTablero.TURNO) t.estado(true, false, "", JuegoTablero.SIN_MARCA, "Texto", 0);
            else t.estado(false, tipo == JuegoTablero.GANA, "Texto", tipo, "", 0);
            JuegoVistaArnes.pasar(JuegoTablero.LUZ_MS + 100);
            RectF r = en(t, t.rectIconoEstado());
            Bitmap b = foto();
            boolean[] d = new boolean[256];
            double mayor = 0;
            for (int i = 0; i < 256; i++) {
                int c = b.getPixel(Math.round(r.left + (i % 16 + 0.5f) * r.width() / 16), Math.round(r.top + (i / 16 + 0.5f) * r.height() / 16));
                d[i] = ((c >> 16) & 255) > 120;
                mayor = Math.max(mayor, JuegoMedidasArnes.lum(c));
            }
            for (int k = 0; k < dibujos.size(); k++) {
                int distintos = 0;
                for (int i = 0; i < 256; i++) if (dibujos.get(k)[i] != d[i]) distintos++;
                assertTrue("los dibujos " + tipos[k] + " y " + tipo + " no se confunden: " + distintos, distintos > 30);
            }
            dibujos.add(d);
            if (tipo == JuegoTablero.GANA) gana = mayor;
            if (tipo == JuegoTablero.PIERDE) pierde = mayor;
        }
        assertTrue("ganar, con mas luz que perder: " + gana + " y " + pierde, gana > pierde * 1.05);
    }

    // ================================================================== (b) menos luz

    private static double luz(Bitmap b) {
        double s = 0;
        int n = 0;
        for (int y = 0; y < b.getHeight(); y += 3) for (int x = 0; x < b.getWidth(); x += 3) {
            s += JuegoMedidasArnes.lum(b.getPixel(x, y));
            n++;
        }
        return s / n;
    }

    @Test
    public void daMenosLuzQueElTemaMasOscuroDelJuegoNormal() {
        for (String q : TRES) {
            pantalla(q);
            double menor = 1;
            String cual = "";
            for (Themes.Theme t : Themes.ALL) {
                mesa(MI_TURNO, false, t.id);
                double l = luz(foto());
                if (l < menor) {
                    menor = l;
                    cual = t.id;
                }
            }
            for (int estado : new int[]{MI_TURNO, SU_TURNO, MUCHAS}) {
                zen(estado);
                double l = luz(foto());
                System.out.println(String.format(Locale.ROOT, "MEDIDA zen %s estado %d: luz media %.4f; el tema mas oscuro (%s) %.4f", q, estado, l, cual, menor));
                assertTrue(q + ", estado " + estado + ": " + f(l * 100) + " %, y el tema mas oscuro (" + cual + ") " + f(menor * 100) + " %", l < menor * 0.7);
            }
        }
    }

    // ================================================================== (c) y se lee

    private static void pide(List<String> mal, String que, Bitmap b, Rect z, double minimo) {
        double hay = JuegoMedidasArnes.medir(b, z).contraste;
        if (hay < minimo) mal.add(que + ": " + f(hay) + ":1, y pide " + minimo);
    }

    private static Rect centro(View v) {
        Rect z = JuegoMedidasArnes.enPantalla(v);
        z.inset(z.width() / 6, z.height() / 4);
        return z;
    }

    /** Todo lo de los dos paneles: nombre, total, estado, cartas y sus cifras de ayuda, rondas y dorsos. */
    private void paneles(List<String> mal, String donde, JuegoMesa m) {
        Bitmap b = foto();
        for (int j = 0; j < 2; j++) {
            JuegoTablero t = m.panel[j];
            String d = donde + ", panel " + j;
            boolean conTanteo = m.tanteo.getVisibility() == View.VISIBLE && !m.tanteo.rectNombre(j).isEmpty();
            pide(mal, d + ", nombre", b, conTanteo ? JuegoMedidasArnes.enPantalla(m.tanteo, m.tanteo.rectNombre(j)) : JuegoMedidasArnes.enPantalla(t, t.rectNombre()), 4.5);
            pide(mal, d + ", ronda sin ganar", b, conTanteo ? JuegoMedidasArnes.enPantalla(m.tanteo, m.tanteo.rectPunto(j, 2)) : JuegoMedidasArnes.enPantalla(t, t.rectRonda(2)), 3);
            pide(mal, d + ", total", b, JuegoMedidasArnes.enPantalla(t, t.rectContador()), 4.5);
            if (t.rectEstado() != null) pide(mal, d + ", estado «" + t.estadoTexto() + "»", b, JuegoMedidasArnes.enPantalla(t, t.rectEstado()), 4.5);
            for (int i = 0; i < m.partida().enMesa(j); i++) {
                pide(mal, d + ", carta " + i, b, JuegoMedidasArnes.enPantalla(t, JuegoMedidasArnes.zonaCifra(t.rectHueco(i), true, DP)), 4.5);
                pide(mal, d + ", ayuda de la carta " + i, b, JuegoMedidasArnes.enPantalla(t, JuegoMedidasArnes.zonaAyuda(t.rectHueco(i), DP)), 4.5);
            }
        }
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            if (m.partida().usada(EL, i)) continue;
            if (m.manoRival.getVisibility() == View.VISIBLE && m.manoRival.getWidth() > 0) pide(mal, donde + ", dorso " + i, b, JuegoMedidasArnes.enPantalla(m.manoRival, m.manoRival.rectCarta(i)), 3);
            else if (m.panel[EL].rectDorso(i) != null) pide(mal, donde + ", dorso " + i, b, JuegoMedidasArnes.enPantalla(m.panel[EL], m.panel[EL].rectDorso(i)), 3);
        }
    }

    @Test
    public void conTanPocaLuzSeSigueLeyendo() {
        List<String> mal = new ArrayList<>();
        for (String q : TRES) {
            pantalla(q);
            JuegoMesa m = zen(MI_TURNO);
            for (int vez = 0; vez < 4; vez++) {          // el liquido se mueve: en varios momentos
                if (vez > 0) JuegoVistaArnes.pasar(7000);
                paneles(mal, q + ", mi turno (" + vez + ")", m);
            }
            Bitmap b = foto();
            for (JuegoAcceso a : m.acceso) if (a.getVisibility() == View.VISIBLE) pide(mal, q + ", acceso", b, JuegoMedidasArnes.enPantalla(a), 3);
            pide(mal, q + ", flecha", b, JuegoMedidasArnes.enPantalla(m.barra.getChildAt(0)), 3);
            pide(mal, q + ", Terminar turno", b, centro(m.terminar), 4.5);
            Rect filo = JuegoMedidasArnes.enPantalla(m.terminar);
            pide(mal, q + ", filo de Terminar turno", b, new Rect(filo.left + filo.width() / 3, filo.top - 12, filo.centerX(), filo.top + 12), 3);
            pide(mal, q + ", Plantarse", b, centro(m.plantar), 4.5);
            for (int i = 0; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, q + ", carta de mano " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 4.5);
                pide(mal, q + ", ayuda de la carta de mano " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, DP)), 4.5);
            }
            // La hoja de signo
            m.cartas[2].performClick();
            JuegoVistaArnes.idle();
            assertTrue(m.eligiendoSigno());
            b = foto();
            for (TextView t : new TextView[]{m.signoCancelar, m.signoMasTexto, m.signoMenosTexto}) pide(mal, q + ", signo: " + t.getText(), b, JuegoMedidasArnes.enPantalla(t), 4.5);
            // Lo apagado, en el turno del oponente
            m = zen(SU_TURNO);
            paneles(mal, q + ", su turno", m);
            b = foto();
            pide(mal, q + ", Terminar turno, apagado", b, centro(m.terminar), 3);
            pide(mal, q + ", Plantarse, apagado", b, centro(m.plantar), 3);
            for (int i = 1; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, q + ", carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 3);
                pide(mal, q + ", ayuda de la carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, DP)), 3);
            }
            m = zen(MUCHAS);
            for (int vez = 0; vez < 3; vez++) {
                if (vez > 0) JuegoVistaArnes.pasar(7000);
                paneles(mal, q + ", muchas cartas (" + vez + ")", m);
            }
            paneles(mal, q + ", mas de 20 y plantado", zen(MAS_DE_20));
            // Y las otras pantallas del juego
            for (int cual : new int[]{JuegoPantalla.REGLAS, JuegoPantalla.VESTIBULO, JuegoPantalla.MAZO}) {
                JuegoPantalla juego = juego();
                juego.mostrar(cual);
                JuegoVistaArnes.disponer(abierta.get());
                b = foto();
                for (View v : JuegoVistaArnes.todas(juego)) {
                    if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v) || ((TextView) v).getText().length() == 0) continue;
                    Rect z = v instanceof android.widget.Button ? centro(v) : JuegoMedidasArnes.enPantalla(v);
                    if (z.top < 0 || z.bottom > b.getHeight()) continue;
                    String s = ((TextView) v).getText().toString();
                    pide(mal, q + ", pantalla " + cual + ": " + s.substring(0, Math.min(30, s.length())), b, z, 4.5);
                }
            }
        }
        assertTrue(mal.size() + ":\n  " + String.join("\n  ", mal), mal.isEmpty());
    }

    // ================================================================== (d) nada de azul

    private void sinAzul(String donde) {
        Bitmap b = foto();
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        int mayor = 0;
        for (int p : px) mayor = Math.max(mayor, p & 255);
        assertEquals(donde + ": el canal azul, a cero en todos sus puntos", 0, mayor);
    }

    @Test
    public void noTieneNiUnPuntoDeAzul() {
        for (String q : TRES) {
            pantalla(q);
            JuegoMesa m = zen(MI_TURNO);
            sinAzul(q + ", mesa");
            m.cartas[2].performClick();
            JuegoVistaArnes.idle();
            assertTrue(m.eligiendoSigno());
            sinAzul(q + ", hoja de signo");
            zen(MUCHAS);
            sinAzul(q + ", mesa con cartas de color");
            zen(MAS_DE_20);
            sinAzul(q + ", mas de 20");
            for (int cual : new int[]{JuegoPantalla.VESTIBULO, JuegoPantalla.REGLAS, JuegoPantalla.MAZO}) {
                juego().mostrar(cual);
                JuegoVistaArnes.disponer(abierta.get());
                sinAzul(q + ", pantalla " + cual);
            }
        }
    }

    /** Los avisos que se abren sobre el juego (son ventanas aparte): el del mazo incompleto y el de abandonar una partida con apuesta. */
    @Test
    public void losAvisosTampocoLlevanAzulYSeLeen() {
        for (String q : new String[]{TELEFONO, FOLD}) {
            pantalla(q);
            zen(MI_TURNO);
            juego().mostrar(JuegoPantalla.MAZO);
            JuegoVistaArnes.disponer(abierta.get());
            juego().mazo.vistasDentro.get(0).performClick();
            JuegoVistaArnes.idle();
            assertFalse("con una carta menos no se sale sin preguntar", juego().mazo.puedeSalir());
            aviso(q + ", mazo incompleto", R.string.juego_mazo_salir_titulo);
            // Una partida con apuesta que se sigue con el modo encendido
            mesa(MI_TURNO, false, Themes.ESTELAR.id);
            JuegoBanco.ponerChill(app, true);
            JuegoPantalla juego = abrir(Themes.ESTELAR.id);
            juego.mostrar(JuegoPantalla.MESA);
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(juego.mesa.chill);
            juego.confirmarAbandono(juego.mesa.partida());
            aviso(q + ", abandonar", R.string.juego_abandonar_titulo);
        }
    }

    private void aviso(String donde, int titulo) {
        JuegoVistaArnes.idle();
        android.app.AlertDialog d = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(donde, d != null && d.isShowing());
        View v = d.getWindow().getDecorView();
        int ancho = Math.round(360 * DP);
        v.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, ancho, v.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(ancho, v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        int mayor = 0;
        for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < ancho; x++) mayor = Math.max(mayor, b.getPixel(x, y) & 255);
        assertEquals(donde + ": el canal azul, a cero en todos sus puntos", 0, mayor);
        TextView t = JuegoVistaArnes.conTexto(v, app.getString(titulo));
        assertNotNull(donde + ": el titulo", t);
        int[] en = new int[2];
        t.getLocationInWindow(en);
        double hay = JuegoMedidasArnes.medir(b, new Rect(en[0], en[1], en[0] + t.getWidth(), en[1] + t.getHeight())).contraste;
        assertTrue(donde + ": el titulo se lee: " + f(hay), hay >= 4.5);
        d.dismiss();
        JuegoVistaArnes.idle();
    }

    // ================================================================== nada que no sea verdad ni nada a ciegas

    /** Con el modo encendido solo se juega sin apuesta: la tienda no invita a ganar creditos jugando. En el juego normal, si. */
    @Test
    public void laTiendaNoPrometeCreditosPorJugarSinApuesta() {
        for (int modo = 0; modo < 2; modo++) {
            limpiar();
            JuegoBanco.ponerChill(app, modo == 1);
            JuegoPantalla juego = abrir(Themes.ESTELAR.id);
            juego.mostrar(JuegoPantalla.TIENDA);
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue("sin saldo para ninguna", JuegoBanco.creditos(app) < JuegoBanco.precioMinimo());
            int espera = modo == 1 ? View.GONE : View.VISIBLE;
            assertEquals("la invitacion, modo " + modo, espera, juego.tienda.invitacion.getVisibility());
            assertEquals("su boton, modo " + modo, espera, juego.tienda.aJugar.getVisibility());
            assertEquals("lo que falta se dice siempre", View.VISIBLE, juego.tienda.nota.getVisibility());
        }
    }

    /** Mientras se apaga: en cuanto lo que decide baja de 3:1, un toque solo la despierta. Nadie juega una carta que no ve. */
    @Test
    public void mientrasUnToqueJuegaSeVeLoQueSeToca() {
        for (String q : new String[]{TELEFONO, TAPA, FOLD, FOLD_GIRADO, APAISADO}) {
            pantalla(q);
            JuegoMesa m = zen(MI_TURNO);
            JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS);
            double peor = 99;
            float con = 0;
            for (int i = 0; i < 200 && m.sueno() < JuegoMesa.CHILL_SORDA; i++) {
                if (m.sueno() > 0.25f) {                 // antes hay luz de sobra
                    Bitmap b = foto();
                    con = m.sueno();
                    peor = Math.min(JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[H], m.panel[H].rectContador())).contraste, JuegoMedidasArnes.medir(b, centro(m.terminar)).contraste);
                    for (int c = 0; c < 4; c++) peor = Math.min(peor, JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.cartas[c], JuegoMedidasArnes.zonaCifra(new RectF(m.cartas[c].rectCarta()), true, DP))).contraste);
                }
                JuegoVistaArnes.pasar(250);
            }
            System.out.println("MEDIDA zen " + q + ": lo ultimo que aun juega, apagada al " + f(con) + ", a " + f(peor) + ":1");
            assertTrue(q + ": se ha medido", con > 0);
            assertTrue(q + ": con un toque que aun juega, " + f(peor) + ":1", peor >= 3);
            int enMesa = m.partida().enMesa(H);
            JuegoVistaArnes.tocar(abierta.get(), m.cartas[0], 0.5f, 0.5f);
            assertEquals(q + ": el toque la despierta", 0f, m.sueno(), 0f);
            assertEquals(q + ": y no juega la carta", enMesa, m.partida().enMesa(H));
        }
    }

    // ================================================================== en el Fold, una pagina tranquila

    @Test
    public void enElLibroElTotalYSusCartasVanJuntosYNoSeMueven() {
        for (String q : new String[]{FOLD, FOLD_GIRADO}) {
            pantalla(q);
            float alto = 0;
            for (int cual : new int[]{UNA_FILA, DOS_FILAS, MUCHAS, TRES_FILAS_SUYAS}) {
                JuegoMesa m = zen(cual);
                assertTrue(m.libro());
                String donde = q + ", estado " + cual;
                assertEquals(donde + ": los dos totales, a la misma altura", m.panel[H].rectContador().bottom, m.panel[EL].rectContador().bottom, 0.5f);
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j];
                    RectF total = t.rectContador(), primera = t.rectHueco(0), ultima = t.rectHueco(m.partida().enMesa(j) - 1);
                    float aire = primera.top - total.bottom;
                    assertTrue(donde + ": las cartas, justo debajo del total: " + aire, aire >= 8 * DP && aire <= 24 * DP);
                    assertEquals(donde + ": y empiezan en la misma linea", total.left, primera.left, 4 * DP);
                    assertTrue(donde + ": el nombre, encima", t.rectNombre().bottom < total.top && total.top - t.rectNombre().bottom < 28 * DP);
                    assertTrue(donde + ": todo dentro de la pagina", t.rectNombre().top >= 12 * DP && ultima.bottom <= t.getHeight() - 12 * DP);
                }
                float y = m.panel[H].rectContador().top;
                if (cual == UNA_FILA) {
                    alto = y;
                    // En la mitad de arriba, sin pegarse al borde
                    assertTrue(donde + ": con aire arriba: " + m.panel[H].rectNombre().top / DP, m.panel[H].rectNombre().top > 50 * DP);
                } else if (cual == DOS_FILAS) assertEquals(donde + ": al llegar la cuarta carta el total no se mueve", alto, y, 0.5f);
                else assertTrue(donde + ": con la tercera fila sube, para que quepa", y < alto - 30 * DP);
            }
            // La mano del oponente: las que le quedan, juntas y contra el borde
            JuegoMesa m = zen(MI_TURNO);
            RectF antes = null;
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                if (m.partida().usada(EL, i)) continue;
                RectF r = m.panel[EL].rectDorso(i);
                if (antes != null) assertTrue(q + ": sin huecos entre los dorsos: " + (r.left - antes.right), r.left - antes.right > 0 && r.left - antes.right < 10 * DP);
                antes = r;
            }
            assertEquals(m.panel[EL].rectInfo().right, antes.right, 1f);
        }
    }

    /** La tercera fila la estrena una carta de verdad: las dos paginas suben despacio, a la vez, y acaban iguales. */
    @Test
    public void alEstrenarLaTerceraFilaLasDosPaginasSubenDespacio() {
        pantalla(FOLD);
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "2,1,3,1,2,1", false), r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "4,2,1", false);
        assertNotNull(JuegoMedidasArnes.estado(app, 5, JuegoPartida.FASE_DECIDIR, H, false, 2, H, h, r));
        JuegoBanco.ponerChill(app, true);
        animaciones(1f);
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoMesa m = juego.mesa;
        float antes = m.panel[H].rectContador().bottom;
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);     // los fotogramas, uno a uno: si no, la animacion acaba de golpe
        m.cartas[0].performClick();
        JuegoVistaArnes.pasar(JuegoTablero.LUZ_MS / 2);
        assertEquals(7, m.partida().enMesa(H));
        float medio = m.panel[H].rectContador().bottom;
        assertTrue("a mitad de camino: " + antes + ", " + medio, medio < antes - 1);
        assertEquals("las dos a la vez", medio, m.panel[EL].rectContador().bottom, 2f);
        JuegoVistaArnes.pasar(JuegoTablero.LUZ_MS);
        float fin = m.panel[H].rectContador().bottom;
        assertTrue("y sigue hasta su sitio: " + antes + ", " + medio + ", " + fin, fin < medio - 1);
        assertEquals(fin, m.panel[EL].rectContador().bottom, 0.5f);
    }

    // ================================================================== lo que no se ve, se oye

    @Test
    public void unLectorDePantallaLoOyeTodo() {
        for (String q : new String[]{TELEFONO, FOLD}) {
            pantalla(q);
            JuegoMesa m = zen(MI_TURNO);
            String yo = m.panel[H].getContentDescription().toString(), el = m.panel[EL].getContentDescription().toString();
            String todo = q + ": " + yo + " // " + el;
            assertTrue(todo, yo.startsWith(app.getString(R.string.juego_a11y_zona, app.getString(R.string.juego_tu), 13, 2, 1)));
            assertTrue(todo, yo.contains(app.getString(R.string.juego_a11y_cartas, "7, 6")));
            assertTrue("quien va por delante ya no se ve, pero se oye. " + todo, yo.contains(app.getString(R.string.juego_a11y_delante_tu)));
            assertTrue("de quien es el turno. " + todo, yo.contains(app.getString(R.string.juego_turno_tu)));
            assertFalse(todo, el.contains(app.getString(R.string.juego_turno_rival)));
            assertTrue(todo, el.contains(app.getString(R.string.juego_a11y_mano_rival, 3)));
            m = zen(SU_TURNO);
            el = m.panel[EL].getContentDescription().toString();
            assertTrue(q + ": " + el, el.contains(app.getString(R.string.juego_turno_rival)));
            m = zen(MAS_DE_20);
            yo = m.panel[H].getContentDescription().toString();
            el = m.panel[EL].getContentDescription().toString();
            assertTrue(q + ": " + yo, yo.contains(app.getString(R.string.juego_marca_sobre)));
            assertTrue(q + ": " + el, el.contains(app.getString(R.string.juego_pie_planta)));
            for (JuegoAcceso a : m.acceso) assertTrue(a.getContentDescription().length() > 0);
        }
    }

    // ================================================================== el nombre

    /** Ningun texto del juego, a la vista o al oido, dice el nombre de antes, y el nuevo es el que se pidio. */
    @Test
    public void seLlamaModoZenEnLosTresIdiomas() throws Exception {
        String[][] pedido = {{"es-rMX", "Modo zen", "Sin apuestas, poca luz y sin prisas"},
                {"en-rUS", "Zen mode", "No bets, low light, no rush"},
                {"de-rDE", "Zen-Modus", "Ohne Einsatz, wenig Licht, ohne Eile"}};
        for (String[] i : pedido) {
            RuntimeEnvironment.setQualifiers(i[0] + "-" + TELEFONO);
            assertEquals(i[1], app.getString(R.string.juego_chill));
            assertEquals(i[2], app.getString(R.string.juego_chill_resumen));
            assertEquals(i[1], app.getString(R.string.juego_reglas_9_t));
            assertTrue(app.getString(R.string.juego_chill_si).startsWith(i[1]) && app.getString(R.string.juego_chill_no).startsWith(i[1]));
            for (java.lang.reflect.Field c : R.string.class.getFields()) {
                String s = app.getString(c.getInt(null));
                assertFalse(i[0] + ", " + c.getName() + ": " + s, s.toLowerCase(Locale.ROOT).matches("(?s).*\\bchill\\b.*"));
            }
        }
    }

    /** Las reglas del modo no hablan de lo que en el no se ve, y caben en una pantalla estrecha con la letra al 130 %. */
    @Test
    public void susReglasSonVerdadYCabenEnUnaPantallaEstrechaConLaLetraGrande() {
        String[][] ausente = {{"es-rMX", "destello", "etiqueta", "anillo"}, {"en-rUS", "sparkle", "tag", "ring"}, {"de-rDE", "Funkeln", "Schild", "Ring"}};
        RuntimeEnvironment.setFontScale(1.3f);
        for (String[] i : ausente) {
            limpiar();
            RuntimeEnvironment.setQualifiers(i[0] + "-w360dp-h640dp-port-420dpi");
            JuegoBanco.ponerChill(app, true);
            JuegoPantalla juego = abrir(Themes.ESTELAR.id);
            juego.mostrar(JuegoPantalla.REGLAS);
            JuegoVistaArnes.disponer(abierta.get());
            assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_reglas_9)));
            assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_chill_reglas_paneles)));
            int ancho = foto().getWidth(), textos = 0;
            for (View v : JuegoVistaArnes.todas(juego)) {
                if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v)) continue;
                TextView t = (TextView) v;
                String s = t.getText().toString();
                for (int k = 1; k < i.length; k++) assertFalse(i[0] + ": nombra " + i[k] + ": " + s, s.matches("(?s).*\\b" + i[k] + "\\b.*"));
                Rect z = JuegoMedidasArnes.enPantalla(v);
                assertTrue(i[0] + ": se sale: " + s, z.left >= 0 && z.right <= ancho);
                assertNotNull(t.getLayout());
                assertTrue(i[0] + ": cortado: " + s, t.getLayout().getHeight() + t.getPaddingTop() + t.getPaddingBottom() <= t.getHeight());
                for (int l = 0; l < t.getLayout().getLineCount(); l++) assertEquals(i[0] + ": sin puntos suspensivos: " + s, 0, t.getLayout().getEllipsisCount(l));
                textos++;
            }
            assertTrue(textos >= 18);
        }
    }
}
