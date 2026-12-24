package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
 * El acabado retro del Vintage Board: que se lee en los ocho temas (el texto a 4,5:1 y lo grafico y lo apagado a 3:1, medido
 * sobre los pixeles), que cada estado se distingue por su color, su dibujo y su texto, que el visor no pisa nada, que lo
 * tocable no encoge, que es otro tablero y no otro color, y que al salir de la mesa el juego vuelve a ser el de siempre.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoVintageTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE;
    private static final float DP = 420 / 160f;
    private static final String TELEFONO = "w411dp-h960dp-420dpi", TAPA = "w360dp-h400dp-420dpi", FOLD = "w750dp-h832dp-420dpi",
            APAISADO = "w914dp-h411dp-420dpi", PEQUENO = "w360dp-h640dp-420dpi", GIRADO = "w832dp-h750dp-420dpi", BAJO = "w411dp-h914dp-420dpi";
    /** Las dos maneras de seguir al tema: la mesa entera o solo sus luces. */
    private static final int[] VARIANTES = {JuegoRetro.TEMA, JuegoRetro.LUCES};
    private final int deSerie = JuegoRetro.variante;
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
        JuegoRetro.variante = deSerie;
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

    private void pantalla(String q) { RuntimeEnvironment.setQualifiers("es-rMX-" + q); }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static void sinFallos(String que, List<String> mal) { assertTrue(que + " (" + mal.size() + "):\n  " + String.join("\n  ", mal), mal.isEmpty()); }

    private static final int MI_TURNO = 0, SU_TURNO = 1, MUCHAS = 2, MAS_DE_20 = 3, GANO_RONDA = 4, PIERDO_RONDA = 5, GANO_PARTIDA = 6;

    /** La mesa de una partida con apuesta de 5 en ese estado, con ese tablero puesto. */
    private JuegoMesa mesa(int cual, int tablero, String tema) {
        limpiar();
        String mano = "p3,n2,d4,p5", suya = "p2,n1,p1,p4";
        int fase = JuegoPartida.FASE_DECIDIR, turno = H, ronda = 2;
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(mano, "0000", "7,6", false), r = new JuegoMedidasArnes.Lado(suya, "0100", "9,3", false);
        h.ganadas = 1;
        switch (cual) {
            case SU_TURNO:
                h.usada = "1000";
                h.mesa = "7,3,p3";
                fase = JuegoPartida.FASE_ROBAR;
                turno = EL;
                break;
            case MUCHAS:
                h.mano = "p1,n2,d4,p5";
                h.usada = "1010";
                h.mesa = "2,1,p1,3,d4-,2,4,5";
                r.usada = "0101";
                r.mesa = "3,1,2,4";
                r.plantado = true;
                break;
            case MAS_DE_20:
                h.mesa = "9,8,5";
                r.mesa = "10,7";
                r.plantado = true;
                break;
            case GANO_RONDA: case GANO_PARTIDA:
                h.mesa = "9,8";
                r.usada = "1010";
                r.mesa = "10,7";
                r.plantado = true;
                if (cual == GANO_PARTIDA) {
                    h.ganadas = 2;
                    r.ganadas = 1;
                    ronda = 4;
                }
                break;
            case PIERDO_RONDA:
                h.mesa = "10,9,5";
                r.mesa = "9,8";
                r.ganadas = 1;
                fase = JuegoPartida.FASE_RONDA;
                break;
            default:
                break;
        }
        assertNotNull("un estado posible: " + cual, JuegoMedidasArnes.estado(app, 5, fase, turno, false, ronda, cual == PIERDO_RONDA ? EL : H, h, r));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        JuegoPantalla juego = abrir(tema);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(60);
        assertNotNull(juego.mesa);
        assertEquals(tablero, juego.mesa.tablero);
        if (cual == GANO_RONDA || cual == GANO_PARTIDA) {
            juego.mesa.cartas[0].performClick();         // 17 y un +3: 20 contra un plantado con 17
            JuegoVistaArnes.pasar(1300);
            JuegoVistaArnes.disponer(abierta.get());
        }
        return juego.mesa;
    }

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

    /** En los ocho temas y tres pantallas: el texto a 4,5:1 y lo grafico y lo apagado a 3:1, medido sobre los pixeles. */
    @Test
    public void seLeeEnLosOchoTemas() {
        List<String> mal = new ArrayList<>();
        for (int variante : VARIANTES) for (Themes.Theme tema : Themes.ALL) for (String q : new String[]{TELEFONO, TAPA, FOLD}) {
            JuegoRetro.variante = variante;
            pantalla(q);
            String d = "variante " + variante + ", " + tema.id + " " + q.substring(0, 12);
            JuegoMesa m = mesa(MI_TURNO, VINTAGE, tema.id);
            paneles(mal, d + ", mi turno", m);
            Bitmap b = foto();
            for (int j = 0; j < 2; j++) {
                JuegoTablero t = m.panel[j];
                Rect total = JuegoMedidasArnes.enPantalla(t, new RectF(t.rectContador().right + 1, t.rectContador().bottom - 9 * DP, t.rectVisor().right - 3 * DP, t.rectVisor().bottom - 3 * DP));
                pide(mal, d + ", total en cifras normales, panel " + j, b, total, 4.5);
            }
            for (JuegoAcceso a : m.acceso) if (a.getVisibility() == View.VISIBLE) pide(mal, d + ", acceso", b, JuegoMedidasArnes.dentro(a, 13 * DP, 13 * DP), 3);
            pide(mal, d + ", flecha", b, JuegoMedidasArnes.enPantalla(m.barra.getChildAt(0)), 3);
            pide(mal, d + ", ronda", b, JuegoMedidasArnes.enPantalla(m.cifraRonda), 4.5);
            pide(mal, d + ", apuesta", b, JuegoMedidasArnes.dentro(m.cifraApuesta, 8 * DP, 4 * DP), 4.5);
            Rect ab = JuegoMedidasArnes.enPantalla(m.abandonar);
            pide(mal, d + ", Abandonar", b, new Rect(ab.left + 26, ab.centerY() + Math.round(1 * DP), ab.right - 26, ab.centerY() + Math.round(11 * DP)), 4.5);
            pide(mal, d + ", Terminar turno", b, centro(m.terminar), 4.5);
            pide(mal, d + ", Plantarse", b, centro(m.plantar), 4.5);
            for (int i = 0; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, d + ", carta de mano " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 4.5);
                pide(mal, d + ", ayuda de la carta de mano " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, DP)), 4.5);
            }
            m.cartas[2].performClick();
            JuegoVistaArnes.idle();
            assertTrue(m.eligiendoSigno());
            b = foto();
            for (TextView t : new TextView[]{m.signoCancelar, m.signoMasTexto, m.signoMenosTexto}) pide(mal, d + ", signo: " + t.getText(), b, JuegoMedidasArnes.enPantalla(t), 4.5);

            m = mesa(SU_TURNO, VINTAGE, tema.id);
            paneles(mal, d + ", su turno", m);
            b = foto();
            pide(mal, d + ", Terminar turno, apagado", b, centro(m.terminar), 3);
            pide(mal, d + ", Plantarse, apagado", b, centro(m.plantar), 3);
            for (int i = 1; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, d + ", carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 3);
                pide(mal, d + ", ayuda de la carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, DP)), 3);
            }
            paneles(mal, d + ", muchas cartas", mesa(MUCHAS, VINTAGE, tema.id));
            paneles(mal, d + ", mas de 20", mesa(MAS_DE_20, VINTAGE, tema.id));
            for (int cual : new int[]{GANO_RONDA, PIERDO_RONDA, GANO_PARTIDA}) {
                m = mesa(cual, VINTAGE, tema.id);
                assertTrue(m.cartelVisible());
                if (!q.equals(TAPA)) paneles(mal, d + ", fin " + cual, m);     // (en la tapa el cartel tapa las cartas de abajo)
                b = foto();
                for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos}) {
                    if (JuegoVistaArnes.visible(t)) pide(mal, d + ", cartel: " + t.getText(), b, JuegoMedidasArnes.enPantalla(t), 4.5);
                }
                pide(mal, d + ", boton del cartel", b, centro(m.cartelBoton), 4.5);
            }
        }
        sinFallos("la mesa Vintage", mal);
    }

    /** Las cartas azules y rojas se recortan de lo que las rodea, y el blanco se lee encima; en los ocho temas. */
    @Test
    public void lasCartasDiceLoSuyoYSeRecortan() {
        List<String> mal = new ArrayList<>();
        for (int variante : VARIANTES) for (Themes.Theme tema : Themes.ALL) {
            JuegoRetro.variante = variante;
            JuegoCristal k = mesa(MI_TURNO, VINTAGE, tema.id).k();
            for (int capa : new int[]{k.azul, k.rojo}) {
                if (AppPalette.contrast(k.sobreTinte, capa) < 4.5) mal.add(tema.id + ": la cifra sobre " + Integer.toHexString(capa));
                if (k.contraste) continue;               // ahi las separa su canto blanco
                for (int s : new int[]{k.fondo, k.panel, k.hoja}) if (AppPalette.contrast(capa, s) < 3) mal.add(tema.id + ": " + Integer.toHexString(capa) + " sobre " + Integer.toHexString(s) + ", " + f(AppPalette.contrast(capa, s)));
            }
            assertTrue("la que suma es azul", (k.azul & 255) > ((k.azul >> 16) & 255) + 60);
            assertTrue("la que resta es roja", ((k.rojo >> 16) & 255) > (k.rojo & 255) + 60);
            // La doble lleva los dos colores, cada uno en su mitad
            Bitmap b = Bitmap.createBitmap(200, 280, Bitmap.Config.ARGB_8888);
            k.carta(new Canvas(b), new RectF(0, 0, 200, 280), JuegoCarta.DOBLE, "", "", false);
            assertTrue(tema.id + ": arriba a la izquierda, azul", cerca(k.azul, b.getPixel(50, 110)));
            assertTrue(tema.id + ": abajo a la derecha, roja", cerca(k.rojo, b.getPixel(150, 190)));
        }
        sinFallos("las cartas", mal);
    }

    private static boolean cerca(int a, int b) {
        for (int i = 0; i < 24; i += 8) if (Math.abs(((a >> i) & 255) - ((b >> i) & 255)) > 12) return false;
        return true;
    }

    private static double lejos(int a, int b) {
        double s = 0;
        for (int i = 0; i < 24; i += 8) s += Math.pow(((a >> i) & 255) - ((b >> i) & 255), 2);
        return Math.sqrt(s);
    }

    /** El recorte de la pastilla de estado con ese estado y ese texto, pintado en el propio panel. */
    private static Bitmap pastilla(JuegoTablero t, int tipo, String texto) {
        boolean turno = tipo == JuegoTablero.TURNO;
        t.estado(turno, tipo == JuegoTablero.GANA, turno ? "" : texto, turno ? JuegoTablero.SIN_MARCA : tipo, turno ? texto : "", 0);
        Bitmap b = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
        t.draw(new Canvas(b));
        RectF r = t.rectEstado();
        assertNotNull(r);
        return Bitmap.createBitmap(b, Math.round(r.left), Math.round(r.top), Math.round(r.width()), Math.round(r.height()));
    }

    /** El color que luce en esa tesela, a la derecha de su dibujo: el de su cara, si va iluminada, o el de lo escrito, si no. */
    private static int luz(Bitmap b) {
        JuegoMedidasArnes.Medida m = JuegoMedidasArnes.medir(b, new Rect(Math.round(b.getHeight() * 1.25f), 6, b.getWidth() - 8, b.getHeight() - 6));
        return JuegoMedidasArnes.lum(m.tinta) > JuegoMedidasArnes.lum(m.fondo) ? m.tinta : m.fondo;
    }

    /** Con el mismo texto en todos, cada estado se sigue distinguiendo: por su dibujo y, por grupos, por su color. */
    @Test
    public void cadaEstadoSeDistinguePorColorDibujoYTexto() {
        int[] tipos = {JuegoTablero.TURNO, JuegoTablero.PLANTADO, JuegoTablero.VEINTE, JuegoTablero.SOBRE, JuegoTablero.PASADO, JuegoTablero.GANA, JuegoTablero.PIERDE, JuegoTablero.EMPATE};
        int[] color = {0, 1, 2, 3, 3, 2, 3, 1};          // turno; ni bien ni mal; bien; mal
        for (int variante : VARIANTES) for (Themes.Theme tema : Themes.ALL) {
            JuegoRetro.variante = variante;
            JuegoTablero t = mesa(MI_TURNO, VINTAGE, tema.id).panel[H];
            Bitmap[] b = new Bitmap[tipos.length];
            for (int i = 0; i < tipos.length; i++) b[i] = pastilla(t, tipos[i], "Hola");
            for (int i = 0; i < tipos.length; i++) for (int j = 0; j < i; j++) {
                String d = tema.id + ", estados " + tipos[i] + " y " + tipos[j];
                assertEquals(b[i].getWidth(), b[j].getWidth());
                int lado = b[i].getHeight(), distintos = 0;
                for (int y = 0; y < lado; y++) for (int x = 0; x < lado * 1.2f; x++) {
                    // La forma, no el color: donde hay luz en uno y no en el otro
                    boolean uno = JuegoMedidasArnes.lum(b[i].getPixel(x, y)) > 0.18, otro = JuegoMedidasArnes.lum(b[j].getPixel(x, y)) > 0.18;
                    if (uno != otro) distintos++;
                }
                boolean mismos = (tipos[i] == JuegoTablero.PIERDE && tipos[j] == JuegoTablero.PASADO);    // los dos son un aspa: la ronda se perdio
                if (!mismos) assertTrue(d + ": el mismo dibujo, " + distintos + " px", distintos > lado * lado * 0.03);
                if (color[i] != color[j]) assertTrue(d + ": casi el mismo color, " + Integer.toHexString(luz(b[i])) + " y " + Integer.toHexString(luz(b[j])), lejos(luz(b[i]), luz(b[j])) > 45);
                else assertTrue(d, lejos(luz(b[i]), luz(b[j])) < 20);
            }
        }
        // Y cada uno con su texto, el de siempre
        JuegoMesa m = mesa(MI_TURNO, VINTAGE, Themes.NOCHE.id);
        assertEquals(app.getString(R.string.juego_turno_tu), m.panel[H].estadoTexto());
        m = mesa(MAS_DE_20, VINTAGE, Themes.NOCHE.id);
        assertEquals(app.getString(R.string.juego_marca_sobre), m.panel[H].estadoTexto());
        assertEquals(app.getString(R.string.juego_marca_plantado), m.panel[EL].estadoTexto());
    }

    /** El visor rodea el total y no pisa nada: ni la rejilla, ni el nombre, ni las rondas, ni el estado, ni la mano del oponente. */
    @Test
    public void elVisorNoPisaNadaEnNingunTamano() {
        List<String> mal = new ArrayList<>();
        for (float letra : new float[]{1f, 1.3f}) for (String q : new String[]{TELEFONO, BAJO, PEQUENO, TAPA, APAISADO, FOLD, GIRADO, "w1280dp-h800dp-420dpi", "w800dp-h1280dp-420dpi"}) {
            pantalla(q);
            RuntimeEnvironment.setFontScale(letra);
            for (int cual : new int[]{MI_TURNO, SU_TURNO, MUCHAS, MAS_DE_20, GANO_RONDA}) {
                JuegoMesa m = mesa(cual, VINTAGE, Themes.ESTELAR.id);
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j];
                    String d = q.substring(0, 12) + " x" + letra + ", estado " + cual + ", panel " + j;
                    RectF v = t.rectVisor(), dentro = new RectF(v);
                    dentro.inset(1.5f * DP, 1.5f * DP);
                    if (!dentro.contains(t.rectContador())) mal.add(d + ": el total se sale " + t.rectContador() + " de " + v);
                    if (t.rectDestello() != null && !dentro.contains(t.rectDestello())) mal.add(d + ": el destello se sale " + t.rectDestello() + " de " + v);
                    if (t.rectDestello() != null && RectF.intersects(t.rectDestello(), t.rectContador())) mal.add(d + ": el destello pisa el total");
                    if (v.left < 5 * DP || v.right > t.getWidth() - 5 * DP) mal.add(d + ": el visor pisa el marco " + v);
                    for (int i = 0; i < JuegoPartida.MESA_MAX; i++) if (RectF.intersects(v, t.rectHueco(i))) mal.add(d + ": pisa la casilla " + i + " " + v + " " + t.rectHueco(i));
                    if (t.rectEstado() != null && RectF.intersects(v, t.rectEstado())) mal.add(d + ": pisa el estado " + v + " " + t.rectEstado());
                    if (RectF.intersects(v, t.rectNombre())) mal.add(d + ": pisa el nombre " + v + " " + t.rectNombre());
                    for (int i = 0; i < 3; i++) if (!t.rectRonda(i).isEmpty() && t.rectRonda(i).width() > 1 && RectF.intersects(v, t.rectRonda(i))) mal.add(d + ": pisa la ronda " + i);
                    for (int i = 0; i < 4; i++) if (t.rectDorso(i) != null && RectF.intersects(v, t.rectDorso(i))) mal.add(d + ": pisa la mano del oponente " + v + " " + t.rectDorso(i));
                }
            }
        }
        sinFallos("el visor", mal);
    }

    @Test
    public void loTocableSigueMidiendo48() {
        for (String q : new String[]{TELEFONO, PEQUENO, TAPA, APAISADO, FOLD, GIRADO}) {
            pantalla(q);
            JuegoMesa m = mesa(MI_TURNO, VINTAGE, Themes.ESTELAR.id);
            List<View> tocables = new ArrayList<>();
            tocables.add(m.barra.getChildAt(0));
            tocables.add(m.abandonar);
            tocables.add(m.terminar);
            tocables.add(m.plantar);
            for (JuegoAcceso a : m.acceso) if (a.getVisibility() == View.VISIBLE && a.getWidth() > 0) tocables.add(a);
            for (JuegoCartaView c : m.cartas) tocables.add(c);
            for (View v : tocables) assertTrue(q + ": " + v.getContentDescription() + " " + v.getWidth() + "x" + v.getHeight(), v.isClickable() && v.getWidth() >= 48 * DP - 1 && v.getHeight() >= 48 * DP - 1);
            m.cartas[2].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            for (View v : new View[]{m.signoMas, m.signoMenos, m.signoCancelar}) assertTrue(q, v.getWidth() >= 48 * DP - 1 && v.getHeight() >= 48 * DP - 1);
        }
    }

    /** El metal no ondula: ni liquido ni reloj que lo mueva, tampoco con las animaciones puestas. */
    @Test
    public void nadaSeMueveSolo() {
        JuegoMesa m = mesa(MI_TURNO, VINTAGE, Themes.NOCHE.id);
        animaciones(1f);
        juego().alOcultar();
        juego().alMostrar();
        JuegoVistaArnes.pasar(500);
        assertFalse("sin reloj", m.goteando());
        for (int j = 0; j < 2; j++) assertNull(m.panel[j].liquido());
        for (JuegoCartaView c : m.cartas) assertNull(c.liquido());
        for (JuegoCristal.Vidrio v : m.cristalBoton) assertNull(v.liquido());
        Bitmap antes = foto();
        JuegoVistaArnes.pasar(3000);
        assertTrue("tres segundos despues, la misma imagen", foto().sameAs(antes));
    }

    /** La parte de los pixeles en la que dos capturas se apartan de verdad. */
    private static double distinto(Bitmap a, Bitmap b) {
        int n = 0, d = 0;
        for (int y = 0; y < a.getHeight(); y += 3) for (int x = 0; x < a.getWidth(); x += 3, n++) if (lejos(a.getPixel(x, y), b.getPixel(x, y)) > 24) d++;
        return d / (double) n;
    }

    @Test
    public void esOtroTableroYAlSalirTodoVuelveASerElDeSiempre() {
        for (String tema : new String[]{Themes.ESTELAR.id, Themes.NOCHE.id}) {
            Bitmap[][] b = new Bitmap[2][];
            for (int cual = CLASICO; cual <= VINTAGE; cual++) {
                JuegoMesa m = mesa(MI_TURNO, cual, tema);
                JuegoPantalla juego = juego();
                b[cual] = new Bitmap[5];
                b[cual][0] = foto();
                assertEquals(cual == VINTAGE, m.k().retro != null);
                assertEquals("las barras del sistema van con la pagina", m.k().fondo, abierta.get().getWindow().getStatusBarColor());
                int n = 1;
                for (int p : new int[]{JuegoPantalla.VESTIBULO, JuegoPantalla.REGLAS, JuegoPantalla.MAZO, JuegoPantalla.VESTIBULO}) {
                    juego.mostrar(p);
                    JuegoVistaArnes.idle();
                    b[cual][n++] = foto();
                    assertEquals(juego.ui.k.fondo, abierta.get().getWindow().getStatusBarColor());
                }
            }
            assertTrue(tema + ": la mesa es otra, " + f(distinto(b[0][0], b[1][0])), distinto(b[0][0], b[1][0]) > 0.6);
            for (int i = 1; i < 5; i++) assertTrue(tema + ": la pantalla " + i + " no cambia con el tablero", b[1][i].sameAs(b[0][i]));
        }
    }

    /** Lo mas parecidas que son dos mesas de ese grupo de temas: la parte de los pixeles que se aparta, y la distancia entre sus luces. */
    private void seDistinguen(List<String> mal, Themes.Theme... temas) {
        Bitmap[] b = new Bitmap[temas.length];
        JuegoCristal[] k = new JuegoCristal[temas.length];
        for (int i = 0; i < temas.length; i++) {
            k[i] = mesa(MI_TURNO, VINTAGE, temas[i].id).k();
            b[i] = foto();
        }
        for (int i = 0; i < temas.length; i++) for (int j = 0; j < i; j++) {
            String d = temas[i].id + " y " + temas[j].id;
            int n = 0, otros = 0;
            for (int y = 0; y < b[i].getHeight(); y += 3) for (int x = 0; x < b[i].getWidth(); x += 3, n++) if (lejos(b[i].getPixel(x, y), b[j].getPixel(x, y)) > 8) otros++;
            if (otros < n * 0.6) mal.add(d + ": solo cambia el " + 100 * otros / n + " %");
            double todo = lejos(k[i].fondo, k[j].fondo) + lejos(k[i].cartaNeutra, k[j].cartaNeutra) + lejos(k[i].tinta, k[j].tinta) + lejos(k[i].retro.visorTinta, k[j].retro.visorTinta);
            if (todo < 90) mal.add(d + ": mesa, cartas, tinta y luz a " + f(todo));
        }
    }

    /** Con la mesa del tema: su color es el del fondo del teclado, y dos temas no dan la misma mesa. */
    @Test
    public void laMesaCambiaConElTema() {
        JuegoRetro.variante = JuegoRetro.TEMA;
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = mesa(MI_TURNO, VINTAGE, tema.id).k();
            assertEquals("no deja de saber que tema hay puesto", tema.id, k.pal.themeId);
            assertEquals(tema.id + ": la mesa, del color del fondo del teclado", tema.bg, k.fondo);
            assertEquals(tema.id + ": la tecla grande, en el acento", tema.accent, k.relleno);
            if (k.contraste) continue;
            assertEquals(new AppPalette(tema).dark, k.oscuro);
            // Los numerales del lector son el acento, con la luz que haga falta: el mismo tono
            float[] a = new float[3], v = new float[3];
            android.graphics.Color.colorToHSV(tema.accent, a);
            android.graphics.Color.colorToHSV(k.retro.visorTinta, v);
            float giro = Math.abs(a[0] - v[0]);
            assertTrue(tema.id + ": otro tono, " + a[0] + " y " + v[0], Math.min(giro, 360f - giro) < 4f);
            assertTrue(tema.id + ": " + f(AppPalette.contrast(k.retro.visorTinta, k.retro.visor)), AppPalette.contrast(k.retro.visorTinta, k.retro.visor) >= 6);
        }
        List<String> mal = new ArrayList<>();
        seDistinguen(mal, Themes.NOCHE, Themes.DATAPAD, Themes.IMPERIAL, Themes.SITH);
        seDistinguen(mal, Themes.ESTELAR, Themes.ARENA, Themes.SANTUARIO);
        sinFallos("las mesas de dos temas", mal);
    }

    /** Con solo las luces: los materiales, los mismos en todos los oscuros y en todos los claros; el fosforo, el de cada tema. */
    @Test
    public void conSoloLasLucesLosMaterialesNoCambian() {
        JuegoRetro.variante = JuegoRetro.LUCES;
        JuegoCristal[] primero = new JuegoCristal[2];
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = mesa(MI_TURNO, VINTAGE, tema.id).k();
            assertEquals(tema.id + ": la tecla grande, en el acento", tema.accent, k.relleno);
            if (k.contraste) {
                assertEquals(0xFF000000, k.fondo);
                continue;
            }
            JuegoCristal otro = primero[k.oscuro ? 0 : 1];
            if (otro == null) {
                primero[k.oscuro ? 0 : 1] = k;
                continue;
            }
            assertEquals(otro.fondo, k.fondo);
            assertEquals(otro.panel, k.panel);
            assertEquals(otro.cartaNeutra, k.cartaNeutra);
            assertEquals(otro.retro.oxido, k.retro.oxido);
            assertTrue(tema.id + ": su propia luz", otro.retro.visorTinta != k.retro.visorTinta);
        }
    }

    /** Quien tiene el turno y quien pierde no se confunden, tampoco donde el acento es rojo; ni las luces con las cartas de sumar y de restar. */
    @Test
    public void elTurnoYElAvisoNoSeConfunden() {
        List<String> mal = new ArrayList<>();
        for (int variante : VARIANTES) for (Themes.Theme tema : Themes.ALL) {
            JuegoRetro.variante = variante;
            JuegoCristal k = mesa(MI_TURNO, VINTAGE, tema.id).k();
            JuegoRetro m = k.retro;
            String d = "variante " + variante + ", " + tema.id;
            if (lejos(m.filoTurno, m.filoMal) < 40) mal.add(d + ": el canal del turno y el del aviso, " + f(lejos(m.filoTurno, m.filoMal)));
            if (lejos(m.visorTurno, m.visorMal) < 60) mal.add(d + ": la tesela del turno y la del aviso, " + f(lejos(m.visorTurno, m.visorMal)));
            if (lejos(m.filoTurno, m.filoBien) < 40) mal.add(d + ": el canal del turno y el de ganar, " + f(lejos(m.filoTurno, m.filoBien)));
            for (int c : new int[]{m.filoTurno, m.filoBien, m.filoMal}) for (int s : new int[]{m.mesa, m.chapa}) if (AppPalette.contrast(c, s) < 3) mal.add(d + ": el canal " + Integer.toHexString(c) + " en la mesa, " + f(AppPalette.contrast(c, s)));
        }
        sinFallos("las luces", mal);
    }

    /** Sin nada que decir no hay tesela: en su sitio no queda nada pintado, solo el metal de su zona. */
    @Test
    public void sinEstadoNoSePintaLaTesela() {
        for (int variante : VARIANTES) for (Themes.Theme tema : new Themes.Theme[]{Themes.NOCHE, Themes.ESTELAR, Themes.CONTRASTE}) for (String q : new String[]{TELEFONO, FOLD, GIRADO, APAISADO, TAPA}) {
            JuegoRetro.variante = variante;
            pantalla(q);
            JuegoTablero t = mesa(MI_TURNO, VINTAGE, tema.id).panel[EL];
            String d = tema.id + " " + q;
            assertNull(d, t.rectEstado());
            Bitmap callada = Bitmap.createBitmap(t.getWidth(), t.getHeight(), Bitmap.Config.ARGB_8888);
            t.draw(new Canvas(callada));
            // El sitio que ocuparia, preguntado al propio panel
            t.estado(false, false, "Hola", JuegoTablero.PLANTADO, "", 0);
            RectF sitio = t.rectEstado();
            assertNotNull(d, sitio);
            if (q.equals(TAPA) || q.equals(APAISADO)) continue;     // ahi la tesela comparte su linea con otras cosas; basta con que no la haya
            double baja = 1, alta = 0;
            for (int y = Math.round(sitio.top) - 2; y < sitio.bottom + 2; y++) for (int x = Math.round(sitio.left) + 2; x < sitio.right - 2; x++) {
                double l = JuegoMedidasArnes.lum(callada.getPixel(x, y));
                baja = Math.min(baja, l);
                alta = Math.max(alta, l);
            }
            assertTrue(d + ": hay algo pintado, " + f((alta + 0.05) / (baja + 0.05)), (alta + 0.05) / (baja + 0.05) < 1.25);
        }
    }

    /** En modo zen la mesa es la suya, con el Vintage elegido tambien. */
    @Test
    public void elModoZenNoSeEntera() {
        limpiar();
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", VINTAGE).commit();
        JuegoBanco.ponerChill(app, true);
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        assertTrue(juego.empezarLibre());
        assertNull(juego.mesa.k().retro);
        assertTrue(juego.mesa.k().calma);
    }
}
