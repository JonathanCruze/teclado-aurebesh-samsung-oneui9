package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Los tableros. En la tienda: lo que se ve en cada estado (precio, "Usar", "En uso"), comprar y usar, sin saldo, el toque
 * doble, el modo zen, los tres idiomas y la letra grande. En la mesa: cada tablero pinta con su acabado y el resto del juego
 * no cambia; y el Zensational, una partida normal con la mesa de menos cosas: sin casillas, bordes ni anillos, con su
 * apuesta y su "Abandonar", con los colores del tema y legible en los ocho, y con el fin de ronda y de partida a mano.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoTablerosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE, ZEN = JuegoBanco.TABLERO_ZEN;
    private static final String TELEFONO = "w411dp-h960dp-port-420dpi", TAPA = "w360dp-h400dp-port-420dpi", FOLD = "w750dp-h832dp-port-420dpi",
            APAISADO = "w914dp-h411dp-land-420dpi", PEQUENO = "w360dp-h640dp-port-420dpi";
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

    private void pantalla(String q) { RuntimeEnvironment.setQualifiers("es-rMX-" + q); }

    private void prefs(int creditos, int tableros, int puesto) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", creditos).putInt("tableros", tableros).putInt("tablero", puesto).commit();
    }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static void sinFallos(String que, List<String> mal) { assertTrue(que + " (" + mal.size() + "):\n  " + String.join("\n  ", mal), mal.isEmpty()); }

    // ================================================================== la tienda

    private JuegoTienda tienda(String tema, int creditos, int tableros, int puesto) {
        limpiar();
        prefs(creditos, tableros, puesto);
        JuegoPantalla juego = abrir(tema);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(abierta.get());
        return juego.tienda;
    }

    /** Que forma de estado ensena la fila: "precio", "usar" o "en uso"; siempre una y solo una. */
    private static String estado(JuegoTienda t, int cual) {
        View[] v = {t.precioTablero[cual], t.usarTablero[cual], t.enUsoTablero[cual]};
        String[] que = {"precio", "usar", "en uso"};
        String hay = "";
        for (int i = 0; i < 3; i++) if (v[i].getVisibility() == View.VISIBLE) hay += que[i];
        return hay;
    }

    @Test
    public void cadaTableroDiceLoQueEsYSuEstado() {
        JuegoTienda t = tienda(Themes.ESTELAR.id, 450, 0, CLASICO);
        String[] nombres = {"Classic Board", "Vintage Board", "Zensational Board"};
        for (int i = 0; i < 3; i++) {
            assertTrue(JuegoVistaArnes.hayTexto(juego(), nombres[i]));
            assertTrue(JuegoVistaArnes.hayTexto(juego(), app.getString(JuegoTienda.QUE_TABLERO[i])));
            assertTrue("la fila se toca entera y mide mas de 48 dp", t.filaTablero[i].isClickable() && t.filaTablero[i].getHeight() >= 48 * DP);
            assertEquals(i, t.miniTablero[i].tablero());
            String dicho = t.filaTablero[i].getContentDescription().toString();
            assertTrue(dicho, dicho.startsWith(nombres[i] + ". " + app.getString(JuegoTienda.QUE_TABLERO[i])));
        }
        assertEquals("en uso", estado(t, CLASICO));
        assertEquals("precio", estado(t, VINTAGE));
        assertEquals("precio", estado(t, ZEN));
        assertEquals("400", t.precioTablero[VINTAGE].getText().toString());
        assertEquals("600", t.precioTablero[ZEN].getText().toString());
        assertTrue("con el signo de los creditos", t.precioTablero[VINTAGE].creditos());
        assertTrue("con 450 alcanza el Vintage", t.precioTablero[VINTAGE].isEnabled() && !t.miniTablero[VINTAGE].apagada());
        assertTrue("y no el Zensational, que se ve apagado", !t.precioTablero[ZEN].isEnabled() && t.miniTablero[ZEN].apagada());
        assertNotNull("el que esta en uso se distingue tambien por su palomita", t.enUsoTablero[CLASICO].getCompoundDrawables()[0]);
        assertTrue(t.filaTablero[CLASICO].getContentDescription().toString().endsWith(app.getString(R.string.juego_tablero_en_uso) + "."));
        assertTrue(t.filaTablero[VINTAGE].getContentDescription().toString().contains("400"));
        assertTrue(t.filaTablero[CLASICO].isSelected());

        t = tienda(Themes.ESTELAR.id, 450, 2, VINTAGE);
        assertEquals("usar", estado(t, CLASICO));
        assertEquals("en uso", estado(t, VINTAGE));
        assertEquals("precio", estado(t, ZEN));
        assertTrue(t.filaTablero[CLASICO].getContentDescription().toString().contains("Es tuyo"));
        // La novedad se ve sin buscarla: por encima de las cartas y entera en la primera pantalla
        Rect ultima = JuegoMedidasArnes.enPantalla(t.filaTablero[ZEN]), carta = JuegoMedidasArnes.enPantalla(t.cartas.get(0));
        assertTrue(ultima.bottom < carta.top);
        assertTrue("y las cartas siguen a mano: la primera fila se ve entera sin deslizar", carta.bottom < 960 * DP);
    }

    @Test
    public void unTableroSeCompraPorLaHojaYQuedaPuesto() {
        JuegoTienda t = tienda(Themes.ESTELAR.id, 700, 0, CLASICO);
        t.filaTablero[ZEN].performClick();
        JuegoVistaArnes.pasar(400);
        assertTrue(t.hojaAbierta());
        assertEquals(ZEN, t.hojaTablero());
        assertNull("no vende una carta", t.hojaDe());
        assertEquals(View.GONE, t.hojaCarta.getVisibility());
        assertTrue(JuegoVistaArnes.visible(t.hojaMini) && t.hojaMini.tablero() == ZEN);
        assertEquals("Zensational Board", t.hojaTitulo.getText().toString());
        assertEquals(app.getString(R.string.juego_tablero_zen_que), t.hojaHace.getText().toString());
        assertEquals("600", t.hojaPrecio.getText().toString());
        assertEquals("100", t.hojaQueda.getText().toString());
        assertFalse("un tablero no se tiene varias veces", JuegoVistaArnes.visible(t.hojaTienes));
        assertEquals(app.getString(R.string.juego_tienda_hoja_a11y, "Zensational Board", 600, 100), t.hojaComprar.getContentDescription().toString());
        t.hojaCancelar.performClick();
        assertFalse(t.hojaAbierta());
        assertEquals(700, JuegoBanco.creditos(app));
        t.filaTablero[ZEN].performClick();
        abierta.get().onBackPressed();
        assertFalse("Atras cierra la hoja", t.hojaAbierta());
        assertEquals("y no sale de la tienda", JuegoPantalla.TIENDA, juego().pantalla());
        assertFalse(JuegoBanco.tieneTablero(app, ZEN));

        t.filaTablero[ZEN].performClick();
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertFalse(t.hojaAbierta());
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals("100", t.saldo.getText().toString());
        assertEquals(ZEN, JuegoBanco.tablero(app));
        assertEquals("en uso", estado(t, ZEN));
        assertEquals("usar", estado(t, CLASICO));
        assertTrue(JuegoVistaArnes.visible(t.nota));
        assertEquals(app.getString(R.string.juego_tablero_comprado, "Zensational Board"), t.nota.getText().toString());
        assertFalse("un tablero no va al mazo", JuegoVistaArnes.visible(t.irMazo));

        // Con la hoja ya usada para un tablero, una carta vuelve a salir como carta
        limpiar();
        t = tienda(Themes.ESTELAR.id, 700, 0, CLASICO);
        t.filaTablero[VINTAGE].performClick();
        t.hojaCancelar.performClick();
        t.cartas.get(2).performClick();
        assertEquals(JuegoCarta.negativa(3), t.hojaDe());
        assertEquals(-1, t.hojaTablero());
        assertTrue(JuegoVistaArnes.visible(t.hojaCarta) && !JuegoVistaArnes.visible(t.hojaMini) && JuegoVistaArnes.visible(t.hojaTienes));
        t.hojaComprar.performClick();
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.negativa(3)));
        assertFalse(JuegoBanco.tieneTablero(app, VINTAGE));
    }

    @Test
    public void usarOtroLoCambiaEnElActo() {
        JuegoTienda t = tienda(Themes.ESTELAR.id, 1000, 2, CLASICO);
        t.filaTablero[ZEN].performClick();
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertTrue(JuegoVistaArnes.visible(t.nota));
        t.filaTablero[VINTAGE].performClick();
        assertFalse("sin hoja", t.hojaAbierta());
        assertEquals(VINTAGE, JuegoBanco.tablero(app));
        assertEquals("en uso", estado(t, VINTAGE));
        assertEquals("usar", estado(t, ZEN));
        assertEquals("el aviso de la compra ya no es verdad: ahora confirma el que se usa", app.getString(R.string.juego_tablero_puesto, app.getString(R.string.juego_tablero_vintage)), t.nota.getText().toString());
        t.filaTablero[VINTAGE].performClick();           // el que ya esta puesto: nada
        assertEquals(VINTAGE, JuegoBanco.tablero(app));
        assertEquals(400, JuegoBanco.creditos(app));
        t.filaTablero[CLASICO].performClick();
        assertEquals(CLASICO, JuegoBanco.tablero(app));
    }

    @Test
    public void sinSaldoDiceCuantoFaltaParaEseTablero() {
        JuegoTienda t = tienda(Themes.ESTELAR.id, 130, 0, CLASICO);
        assertFalse("de entrada, sin aviso: alcanza una carta que resta", JuegoVistaArnes.visible(t.nota));
        t.filaTablero[VINTAGE].performClick();
        assertFalse(t.hojaAbierta());
        assertEquals(app.getString(R.string.juego_tablero_faltan, 270, "Vintage Board"), t.nota.getText().toString());
        assertTrue(JuegoVistaArnes.visible(t.nota));
        t.filaTablero[ZEN].performClick();
        assertEquals(app.getString(R.string.juego_tablero_faltan, 470, "Zensational Board"), t.nota.getText().toString());
        t.cartas.get(8).performClick();                  // y una doble: el aviso pasa a hablar de ella
        assertEquals(app.getString(R.string.juego_tienda_faltan_doble, 45), t.nota.getText().toString());
        t.filaTablero[ZEN].performClick();
        t.cartas.get(1).performClick();                  // una que si alcanza: la hoja, y el aviso se quita
        assertTrue(t.hojaAbierta());
        assertFalse(JuegoVistaArnes.visible(t.nota));
        assertEquals(130, JuegoBanco.creditos(app));
        assertEquals(CLASICO, JuegoBanco.tablero(app));
    }

    @Test
    public void unToqueDobleNoCompraNiCambiaDosCosas() {
        for (String q : new String[]{TELEFONO, PEQUENO, FOLD}) {
            pantalla(q);
            // En un punto de la fila y, en el mismo, 80 ms despues: se abre la hoja y no se compra
            for (int cual = VINTAGE; cual <= ZEN; cual++) {
                for (float fy = 0.2f; fy < 0.9f; fy += 0.3f) {
                    JuegoTienda t = tienda(Themes.ESTELAR.id, 1000, 0, CLASICO);
                    Rect r = JuegoMedidasArnes.enPantalla(t.filaTablero[cual]);
                    float y = r.top + r.height() * fy;
                    if (y > app.getResources().getDisplayMetrics().heightPixels - 4) continue;
                    JuegoVistaArnes.tocarDosVeces(abierta.get(), r.left + r.width() * 0.8f, y, 80);
                    assertEquals(q + ": " + cual, 1000, JuegoBanco.creditos(app));
                    assertTrue("la hoja sigue abierta", t.hojaAbierta() && t.hojaTablero() == cual);
                }
            }
            // Usar otro: cambia una vez, y la segunda no hace nada
            JuegoTienda t = tienda(Themes.ESTELAR.id, 1000, 2, VINTAGE);
            JuegoVistaArnes.tocarDosVeces(abierta.get(), t.filaTablero[CLASICO], 0.8f, 0.5f, 80);
            assertEquals(CLASICO, JuegoBanco.tablero(app));
            assertEquals(1000, JuegoBanco.creditos(app));
            // Comprar en la hoja: la segunda no toca lo que queda debajo
            t.filaTablero[ZEN].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            JuegoVistaArnes.pasar(1000);
            JuegoVistaArnes.tocarDosVeces(abierta.get(), t.hojaComprar, 0.5f, 0.5f, 80);
            assertEquals(400, JuegoBanco.creditos(app));
            assertEquals(ZEN, JuegoBanco.tablero(app));
            assertFalse(t.hojaAbierta());
        }
    }

    @Test
    public void conElModoZenLaTiendaSigueEnBrasasYLoCuenta() {
        limpiar();
        prefs(700, 2, VINTAGE);
        JuegoBanco.ponerChill(app, true);
        JuegoPantalla juego = abrir(Themes.ESTELAR.id);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoTienda t = juego.tienda;
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_tableros_zen)));
        Bitmap b = foto();
        int azul = 0;
        for (int y = 0; y < b.getHeight(); y += 2) for (int x = 0; x < b.getWidth(); x += 2) azul = Math.max(azul, b.getPixel(x, y) & 255);
        assertTrue("sin azul: " + azul, azul <= 2);
        t.filaTablero[CLASICO].performClick();
        assertEquals("se eligen igual", CLASICO, JuegoBanco.tablero(app));
        t.filaTablero[ZEN].performClick();
        t.hojaComprar.performClick();
        assertEquals("y se compran", ZEN, JuegoBanco.tablero(app));
        // Pero su mesa es la suya, elija lo que elija
        for (int cual = CLASICO; cual <= ZEN; cual++) {
            assertTrue(JuegoBanco.tieneTablero(app, cual) || cual != ZEN);
            prefs(100, 6, cual);
            if (JuegoBanco.enJuego(app)) JuegoBanco.cerrarLibre(app);
            assertTrue(juego.empezarLibre());
            assertEquals(ZEN, juego.mesa.tablero);
            assertTrue(juego.mesa.k().calma && juego.mesa.k().minimo);
            assertSame("con las piezas de la casa", juego.ui.k, juego.mesa.k());
        }
    }

    /** Los textos de la seccion y de la hoja, sin cortes: cada uno cabe en su vista y ninguno pisa a otro. */
    @Test
    public void enLosTresIdiomasYConLetraGrandeNadaSeCortaNiSePisa() {
        List<String> mal = new ArrayList<>();
        for (String idioma : new String[]{"es-rMX", "en-rUS", "de-rDE"}) for (String q : new String[]{PEQUENO, TELEFONO, FOLD}) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setQualifiers(idioma + "-" + q);
            RuntimeEnvironment.setFontScale(letra);
            JuegoTienda t = tienda(Themes.ESTELAR.id, 1000, 2, VINTAGE);
            String d = idioma + " " + q + " " + letra;
            for (int i = 0; i < 3; i++) {
                sinCortes(mal, d + ", tablero " + i, t.filaTablero[i]);
                View e = i == CLASICO ? t.usarTablero[i] : i == VINTAGE ? t.enUsoTablero[i] : t.precioTablero[i];
                assertTrue(JuegoVistaArnes.visible(e));
                Rect fila = JuegoMedidasArnes.enPantalla(t.filaTablero[i]), re = JuegoMedidasArnes.enPantalla(e);
                if (!fila.contains(re)) mal.add(d + ": el estado " + i + " se sale de su fila " + re + " de " + fila);
                for (View v : JuegoVistaArnes.todas(t.filaTablero[i])) {
                    if (v == e || !JuegoVistaArnes.visible(v) || !(v instanceof TextView || v instanceof JuegoMiniatura)) continue;
                    if (Rect.intersects(re, JuegoMedidasArnes.enPantalla(v))) mal.add(d + ": el estado " + i + " pisa a " + (v instanceof TextView ? ((TextView) v).getText() : "la miniatura"));
                }
                if (i == ZEN && ((JuegoCifra) e).encogida()) mal.add(d + ": el precio se encoge");
            }
            Rect panel = JuegoMedidasArnes.enPantalla((View) t.filaTablero[0].getParent());
            if (panel.width() > app.getResources().getDisplayMetrics().widthPixels) mal.add(d + ": la seccion no cabe de ancho");
            t.filaTablero[ZEN].performClick();
            JuegoVistaArnes.disponer(abierta.get());
            sinCortes(mal, d + ", hoja", t.hoja);
            Rect h = JuegoMedidasArnes.enPantalla(t.hoja);
            if (h.top < 0 || h.bottom > app.getResources().getDisplayMetrics().heightPixels) mal.add(d + ": la hoja no cabe: " + h);
            // Y la tarjeta de las reglas
            JuegoPantalla juego = juego();
            juego.mostrar(JuegoPantalla.REGLAS);
            JuegoVistaArnes.disponer(abierta.get());
            String linea = app.getString(R.string.juego_reglas_6_tableros, 400, 600);
            assertTrue(linea, linea.contains("400") && linea.contains("600") && linea.contains("Classic Board"));
            assertTrue(d + ": las reglas cuentan los tableros", JuegoVistaArnes.hayTexto(juego, linea));
            for (View v : JuegoVistaArnes.todas(juego)) if (v instanceof TextView && ((TextView) v).getText().toString().contains(linea)) sinCortes(mal, d + ", reglas", (ViewGroup) v.getParent());
        }
        sinFallos("textos de los tableros", mal);
    }

    private static void sinCortes(List<String> mal, String d, View raiz) {
        for (View v : JuegoVistaArnes.todas(raiz)) {
            if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v) || ((TextView) v).getText().length() == 0) continue;
            TextView t = (TextView) v;
            android.text.Layout l = t.getLayout();
            int alto = t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom(), ancho = t.getWidth() - t.getCompoundPaddingLeft() - t.getCompoundPaddingRight();
            if (l == null || l.getHeight() > alto + 1) mal.add(d + ": «" + t.getText() + "» no cabe de alto");
            for (int i = 0; l != null && i < l.getLineCount(); i++) {
                if (l.getEllipsisCount(i) > 0 || l.getLineMax(i) > ancho + 1) mal.add(d + ": «" + t.getText() + "» se corta");
                int fin = l.getLineEnd(i);               // ninguna palabra partida por la mitad
                if (fin < t.getText().length() && Character.isLetter(t.getText().charAt(fin - 1)) && Character.isLetter(t.getText().charAt(fin))) mal.add(d + ": «" + t.getText() + "» parte una palabra");
            }
        }
    }

    /** Lo de la seccion se lee en los ocho temas: los textos a 4,5:1 y lo apagado a 3:1. */
    @Test
    public void laSeccionSeLeeEnLosOchoTemas() {
        List<String> mal = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoTienda t = tienda(tema.id, 450, 2, VINTAGE);
            Bitmap b = foto();
            for (int i = 0; i < 3; i++) for (View v : JuegoVistaArnes.todas(t.filaTablero[i])) {
                if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v)) continue;
                Rect r = JuegoMedidasArnes.enPantalla(v);
                if (v == t.usarTablero[i]) r.inset(Math.round(14 * DP), Math.round(6 * DP));
                pide(mal, tema.id + ", «" + ((TextView) v).getText() + "»", b, r, 4.5);
            }
            pide(mal, tema.id + ", precio que no alcanza", b, JuegoMedidasArnes.dentro(t.precioTablero[ZEN], 9 * DP, 8 * DP), 3);
        }
        sinFallos("la seccion de los tableros", mal);
    }

    // ================================================================== la mesa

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

    @Test
    public void cadaTableroPintaConSuAcabadoYElRestoDelJuegoNoCambia() {
        int[] acabados = {JuegoCristal.ACABADO_CRISTAL, JuegoCristal.ACABADO_RETRO, JuegoCristal.ACABADO_MINIMO};
        Bitmap[][] otras = new Bitmap[3][];
        for (int cual = CLASICO; cual <= ZEN; cual++) {
            JuegoMesa m = mesa(MI_TURNO, cual, Themes.ESTELAR.id);
            JuegoPantalla juego = juego();
            assertEquals(acabados[cual], m.k().acabado);
            assertEquals(cual == ZEN, m.k().minimo);
            assertFalse("los colores son los del tema, no los del modo zen", m.k().calma);
            assertEquals(Themes.ESTELAR.id, m.k().pal.themeId);
            assertEquals("la casa sigue en cristal", JuegoCristal.ACABADO_CRISTAL, juego.ui.k.acabado);
            if (cual == CLASICO) assertSame("el clasico usa las piezas de la casa", juego.ui.k, m.k());
            limpiar();
            prefs(100, 6, cual);
            juego = abrir(Themes.ESTELAR.id);
            otras[cual] = new Bitmap[2];
            otras[cual][0] = foto();
            juego.mostrar(JuegoPantalla.MAZO);
            JuegoVistaArnes.idle();
            otras[cual][1] = foto();
            for (int i = 0; i < 2 && cual > 0; i++) assertTrue("vestibulo y mazo, iguales con el tablero " + cual, otras[cual][i].sameAs(otras[0][i]));
        }
    }

    @Test
    public void cambiarDeTableroAMediaPartidaNoLaMueve() {
        JuegoMesa m = mesa(MUCHAS, CLASICO, Themes.ESTELAR.id);
        String antes = m.partida().guardar();
        JuegoPantalla juego = juego();
        juego.mostrar(JuegoPantalla.TIENDA);
        juego.tienda.filaTablero[ZEN].performClick();
        assertEquals(antes, JuegoBanco.partidaEnCurso(app).guardar());
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertNotNull(juego.continuar);
        juego.continuar.performClick();
        assertEquals(ZEN, juego.mesa.tablero);
        assertTrue(juego.mesa.k().minimo);
        assertEquals("la partida sigue donde estaba", antes, juego.mesa.partida().guardar());
        assertEquals(5, JuegoBanco.apuestaEnCurso(app));
        assertTrue(juego.mesa.partida().esperaHumano());
    }

    /** Las letras de ayuda del teclado, cambiadas con la mesa puesta: tambien las sigue una mesa con piezas propias. */
    @Test
    public void lasLetrasDeAyudaLleganALaMesa() {
        JuegoMesa m = mesa(MI_TURNO, ZEN, Themes.ESTELAR.id);
        assertTrue(m.cartas[0].conAyuda());
        juego().alOcultar();
        Prefs.get(app).edit().putString(Prefs.HINT_MODE, "off").apply();
        juego().alMostrar();
        assertFalse(m.cartas[0].conAyuda());
    }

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
    public void laMesaZensationalNoTieneCasillasNiBordesNiAnillosYSiSuApuesta() {
        for (String tema : new String[]{Themes.NOCHE.id, Themes.CONTRASTE.id, Themes.ESTELAR.id}) for (String q : new String[]{TELEFONO, TAPA, FOLD, APAISADO}) {
            pantalla(q);
            double casilla = 0, borde = 0, fondo = 0;
            for (int cual : new int[]{MI_TURNO, SU_TURNO, MUCHAS, MAS_DE_20}) {
                JuegoMesa m = mesa(cual, ZEN, tema);
                JuegoVistaArnes.pasar(1200);
                Bitmap b = foto();
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j];
                    for (int i = m.partida().enMesa(j); i < JuegoPartida.MESA_MAX; i++) {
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
                assertTrue("con su apuesta", JuegoVistaArnes.visible(m.cifraApuesta) && m.cifraApuesta.creditos() && "5".contentEquals(m.cifraApuesta.getText()));
                assertTrue("y Abandonar", JuegoVistaArnes.visible(m.abandonar) && m.abandonar.getHeight() >= 48 * DP - 1);
            }
            System.out.println(String.format(Locale.ROOT, "MEDIDA zensational %s %s: canto de casilla vacia %.1f, borde de panel %.1f, relleno de estado %.1f", tema, q, casilla, borde, fondo));
            assertTrue(tema + " " + q + ": ninguna casilla vacia: " + f(casilla), casilla < 3);
            assertTrue(tema + " " + q + ": ni borde ni anillo: " + f(borde), borde < 3);
            assertTrue(tema + " " + q + ": ni relleno bajo el estado: " + f(fondo), fondo < 8);     // (el brillo del cristal, cerca de su borde de arriba; una pastilla da mas de 40)
        }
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
    public void laMesaZensationalSeLeeEnLosOchoTemas() {
        List<String> mal = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) for (String q : new String[]{TELEFONO, TAPA, FOLD}) {
            pantalla(q);
            String d = tema.id + " " + q.substring(0, 12);
            JuegoMesa m = mesa(MI_TURNO, ZEN, tema.id);
            JuegoVistaArnes.pasar(1200);
            paneles(mal, d + ", mi turno", m);
            Bitmap b = foto();
            for (JuegoAcceso a : m.acceso) if (a.getVisibility() == View.VISIBLE) pide(mal, d + ", acceso", b, JuegoMedidasArnes.enPantalla(a), 3);
            pide(mal, d + ", flecha", b, JuegoMedidasArnes.enPantalla(m.barra.getChildAt(0)), 3);
            pide(mal, d + ", apuesta", b, JuegoMedidasArnes.dentro(m.cifraApuesta, 8 * DP, 3 * DP), 4.5);
            Rect ab = JuegoMedidasArnes.enPantalla(m.abandonar);
            pide(mal, d + ", Abandonar", b, new Rect(ab.left + 26, ab.centerY() + Math.round(1 * DP), ab.right - 26, ab.centerY() + Math.round(11 * DP)), 4.5);
            pide(mal, d + ", Terminar turno", b, centro(m.terminar), 4.5);
            pide(mal, d + ", Plantarse", b, centro(m.plantar), 4.5);
            for (int i = 0; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, d + ", carta de mano " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 4.5);
            }
            m.cartas[2].performClick();
            JuegoVistaArnes.idle();
            assertTrue(m.eligiendoSigno());
            b = foto();
            for (TextView t : new TextView[]{m.signoCancelar, m.signoMasTexto, m.signoMenosTexto}) pide(mal, d + ", signo: " + t.getText(), b, JuegoMedidasArnes.enPantalla(t), 4.5);

            m = mesa(SU_TURNO, ZEN, tema.id);
            JuegoVistaArnes.pasar(300);
            paneles(mal, d + ", su turno", m);
            b = foto();
            pide(mal, d + ", Terminar turno, apagado", b, centro(m.terminar), 3);
            pide(mal, d + ", Plantarse, apagado", b, centro(m.plantar), 3);
            for (int i = 1; i < 4; i++) {
                RectF c = new RectF(m.cartas[i].rectCarta());
                pide(mal, d + ", carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(c, true, DP)), 3);
                pide(mal, d + ", ayuda de la carta apagada " + i, b, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaAyuda(c, DP)), 3);
            }
            m = mesa(MUCHAS, ZEN, tema.id);
            paneles(mal, d + ", muchas cartas", m);
            m = mesa(MAS_DE_20, ZEN, tema.id);
            paneles(mal, d + ", mas de 20", m);
            for (int cual : new int[]{GANO_RONDA, PIERDO_RONDA, GANO_PARTIDA}) {
                m = mesa(cual, ZEN, tema.id);
                JuegoVistaArnes.pasar(1000);
                assertTrue(m.cartelVisible());
                if (!q.equals(TAPA)) paneles(mal, d + ", fin " + cual, m);     // (en la tapa el cartel tapa las cartas de abajo)
                b = foto();
                for (TextView t : new TextView[]{m.cartelTitulo, m.cartelDetalle, m.cartelCreditos}) {
                    if (JuegoVistaArnes.visible(t)) pide(mal, d + ", cartel: " + t.getText(), b, JuegoMedidasArnes.enPantalla(t), 4.5);
                }
                pide(mal, d + ", boton del cartel", b, centro(m.cartelBoton), 4.5);
            }
        }
        sinFallos("la mesa Zensational", mal);
    }

    private static boolean cerca(int a, int b) {
        for (int i = 0; i < 24; i += 8) if (Math.abs(((a >> i) & 255) - ((b >> i) & 255)) > 10) return false;
        return true;
    }

    /** Los colores del tema: el azul del cristal sigue ahi, y cada estado se distingue tambien por su color. */
    @Test
    public void llevaLosColoresDelTema() {
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = mesa(MI_TURNO, ZEN, tema.id).k(), casa = juego().ui.k;
            assertEquals(tema.id, casa.pal.themeId);
            assertEquals("el fondo es el del tema", casa.fondo, k.fondo);
            assertTrue("las cartas que suman siguen siendo azules", cerca(casa.azul, k.azul));
            assertTrue("y las que restan, rojas", cerca(casa.rojo, k.rojo));
            assertEquals(casa.relleno, k.relleno);
            assertTrue("ganar y perder, de distinto color en " + tema.id, k.bienBrillo != k.malBrillo && k.malBrillo != k.tenue);
        }
    }

    @Test
    public void elFinDeRondaYDePartidaFuncionanTocando() {
        for (String q : new String[]{TELEFONO, TAPA, FOLD, APAISADO}) {
            pantalla(q);
            JuegoMesa m = mesa(GANO_RONDA, ZEN, Themes.ESTELAR.id);
            assertFalse(m.chill);
            assertTrue("dice como acabo la ronda", m.cartelVisible());
            assertEquals(app.getString(R.string.juego_ronda_ganada), m.cartelTitulo.getText().toString());
            assertEquals(app.getString(R.string.juego_siguiente_ronda), m.cartelBoton.getText().toString());
            JuegoVistaArnes.pasar(20000);
            assertTrue(q + ": no sigue sola", m.cartelVisible());
            assertEquals(2, m.partida().ronda());
            for (int j = 0; j < 2; j++) {
                Rect r = JuegoMedidasArnes.enPantalla(m.cartel), p = JuegoMedidasArnes.enPantalla(m.panel[j]);
                if (!q.equals(TAPA)) assertFalse(q + ": el cartel no tapa los paneles", Rect.intersects(r, p));
            }
            JuegoVistaArnes.tocar(abierta.get(), m.cartelBoton, 0.5f, 0.5f);
            JuegoVistaArnes.hastaJugador(m);
            assertFalse(m.cartelVisible());
            assertEquals(q + ": la siguiente ronda", 3, m.partida().ronda());

            m = mesa(GANO_PARTIDA, ZEN, Themes.ESTELAR.id);
            assertTrue(m.partida().terminada() && m.cartelVisible());
            assertEquals(app.getString(R.string.juego_fin_ganada), m.cartelTitulo.getText().toString());
            assertTrue("y los creditos: " + m.cartelCreditos.getText(), m.cartelCreditos.getText().toString().startsWith("+5"));
            assertTrue(JuegoVistaArnes.visible(m.cartelCreditos));
            int tengo = JuegoBanco.creditos(app);
            JuegoVistaArnes.pasar(20000);
            assertSame("no empieza otra sola", m, juego().mesa);
            JuegoVistaArnes.tocar(abierta.get(), m.cartelBoton, 0.5f, 0.5f);
            assertEquals(q, JuegoPantalla.VESTIBULO, juego().pantalla());
            assertEquals(tengo, JuegoBanco.creditos(app));
        }
    }

    @Test
    public void noSeApagaNiSeDuerme() {
        JuegoMesa m = mesa(MI_TURNO, ZEN, Themes.ESTELAR.id);
        JuegoVistaArnes.pasar(JuegoMesa.CHILL_QUIETA_MS + JuegoMesa.CHILL_APAGA_MS + 5000);
        assertEquals(0f, m.sueno(), 0f);
        assertFalse(m.dormida());
        assertFalse(m.soloDespierta());
    }

    /** Se ve menos y se oye todo: la descripcion de cada panel dice tambien su estado. */
    @Test
    public void unLectorDePantallaOyeElEstadoDeCadaPanel() {
        JuegoMesa m = mesa(MI_TURNO, ZEN, Themes.ESTELAR.id);
        String mio = m.panel[H].getContentDescription().toString();
        assertTrue(mio, mio.contains(app.getString(R.string.juego_turno_tu)));
        m = mesa(MAS_DE_20, ZEN, Themes.ESTELAR.id);
        mio = m.panel[H].getContentDescription().toString();
        assertTrue(mio, mio.contains(app.getString(R.string.juego_marca_sobre)));
        String suyo = m.panel[EL].getContentDescription().toString();
        assertTrue(suyo, suyo.contains(app.getString(R.string.juego_pie_planta)));
        assertTrue("la barra tambien: " + ((View) m.cifraApuesta.getParent()).getContentDescription(),
                ((View) m.cifraApuesta.getParent()).getContentDescription().toString().contains("5"));
    }

    /** Las reglas cuentan la mesa que se tiene puesta: con el Zensational no hay destello del que hablar. */
    @Test
    public void lasReglasNoHablanDelDestelloConElZensational() {
        for (int cual = CLASICO; cual <= ZEN; cual++) {
            limpiar();
            prefs(100, 6, cual);
            JuegoPantalla juego = abrir(Themes.ESTELAR.id);
            juego.mostrar(JuegoPantalla.REGLAS);
            assertEquals(cual != ZEN, JuegoVistaArnes.hayTexto(juego, "destello"));
        }
    }
}
