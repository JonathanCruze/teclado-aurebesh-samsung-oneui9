package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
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
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Lo que se cruza entre el Vintage Board, que sigue al tema, y el resto de la 3.2: el dialogo de abandonar, los colores de estado de
 * los temas claros, el fondo de la pagina y las barras al salir por cualquier camino (tambien tras cambiar de pantalla) y el
 * total en una ventana estrecha y baja. Siempre con sus dos variantes.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFusion32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE;
    private static final int[] VARIANTES = {JuegoRetro.TEMA, JuegoRetro.LUCES};
    private static final String FLIP = "w411dp-h960dp-port", TAPA = "w360dp-h400dp-port", GIRO = "w914dp-h411dp-land", FOLD = "w750dp-h832dp-port";
    private final int deSerie = JuegoRetro.variante;
    private final List<String> mal = new ArrayList<>();
    private Application app;
    private ActivityController<MainActivity> ctl;

    @Before
    public void preparar() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void recoger() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        JuegoRetro.variante = deSerie;
        RuntimeEnvironment.setFontScale(1f);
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

    private MainActivity act() { return ctl.get(); }
    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(act()).juego(); }
    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }
    private static String nombre(int variante) { return variante == JuegoRetro.TEMA ? "TEMA" : "LUCES"; }

    private void contraste(String que, int encima, int debajo, double minimo) {
        double c = AppPalette.contrast(encima | 0xFF000000, debajo | 0xFF000000);
        if (c < minimo) mal.add(String.format(Locale.ROOT, "%s: %.2f (pide %.1f)", que, c, minimo));
    }

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String enMesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, enMesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    /** Abre la mesa de una partida con apuesta, con ese tablero, esas cartas sobre ella y a un toque de acabar si {@code casi}. */
    private JuegoMesa mesa(int tablero, String tema, String q, String mias, String suyas, boolean casi) {
        limpiar();
        RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, casi ? 5 : 2, casi ? JuegoPartida.NADIE : H,
                lado("d4,p3,n2,p5", "0000", mias, false, casi ? 2 : 1), lado("p2,n1,p1,p4", "1010", suyas, casi, casi ? 2 : 0)));
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").commit();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(act()).mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act());
        JuegoVistaArnes.pasar(300);
        assertEquals(tablero, juego().mesa.tablero);
        return juego().mesa;
    }

    /** La pantalla pasa a medir eso: con la actividad rehecha o en el sitio. */
    private void cambiar(String q, boolean rehacer) {
        if (rehacer) {
            Bundle b = new Bundle();
            ctl.pause().saveInstanceState(b).stop().destroy();
            RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
            ctl = Robolectric.buildActivity(MainActivity.class).setup(b);
        } else {
            RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
            Configuration cfg = new Configuration(app.getResources().getConfiguration());
            act().getResources().updateConfiguration(cfg, app.getResources().getDisplayMetrics());
            act().onConfigurationChanged(cfg);
            View raiz = act().getWindow().getDecorView();
            raiz.dispatchConfigurationChanged(cfg);
            act().getWindowManager().updateViewLayout(raiz, act().getWindow().getAttributes());
        }
        JuegoVistaArnes.disponer(act());
        JuegoVistaArnes.pasar(1200);
    }

    // ------------------------------------------------------------------ el dialogo de abandonar

    @Test
    public void elDialogoDeAbandonarSeLeeConLaPaletaDeLaMesaEnLosOchoTemas() {
        for (int variante : VARIANTES) for (Themes.Theme t : Themes.ALL) {
            JuegoRetro.variante = variante;
            String d = nombre(variante) + ", " + t.id;
            JuegoMesa m = mesa(VINTAGE, t.id, FLIP, "9,4", "9,3", false);
            m.abandonar.performClick();
            JuegoVistaArnes.idle();
            AlertDialog dialogo = (AlertDialog) ShadowDialog.getLatestDialog();
            assertTrue(d, dialogo != null && dialogo.isShowing());
            AppPalette pal = m.ui().pal;
            // El fondo, tal como se pinta: su centro
            View raiz = dialogo.getWindow().getDecorView();
            Drawable fondo = raiz.getBackground();
            Bitmap b = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888);
            fondo.setBounds(0, 0, 900, 600);
            fondo.draw(new android.graphics.Canvas(b));
            int tarjeta = b.getPixel(450, 300);
            assertEquals(d + ": la tarjeta es de la mesa", pal.card | 0xFF000000, tarjeta);
            TextView titulo = dialogo.findViewById(dialogo.getContext().getResources().getIdentifier("alertTitle", "id", "android"));
            TextView texto = dialogo.findViewById(android.R.id.message);
            contraste(d + ": el titulo", JuegoCristal.sobre(titulo.getCurrentTextColor(), tarjeta), tarjeta, 4.5);
            contraste(d + ": el texto", texto.getCurrentTextColor(), tarjeta, 4.5);
            for (int cual : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE}) contraste(d + ": el boton " + cual, dialogo.getButton(cual).getCurrentTextColor(), tarjeta, 4.5);
            dialogo.dismiss();
            JuegoVistaArnes.idle();
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ los colores de estado

    /** Lo corregido para el cristal de los temas claros se queda alli: el metal lleva los suyos, y su aviso se lee en la hoja del cartel. */
    @Test
    public void losEstadosDeLosTemasClarosNoTocanElRetro() {
        for (int variante : VARIANTES) for (Themes.Theme t : Themes.ALL) {
            JuegoRetro.variante = variante;
            String d = nombre(variante) + ", " + t.id;
            Prefs.get(app).edit().putString(Prefs.THEME, t.id).commit();
            JuegoUi casa = new JuegoUi(app, AppPalette.of(app));
            JuegoCristal k = casa.conAcabado(JuegoCristal.ACABADO_RETRO).k;
            assertEquals(d, k.bienLleno, k.estadoBien);
            assertEquals(d, k.malLleno, k.estadoMal);
            assertEquals(d, k.mal, k.estadoMalTexto);
            assertEquals(d, k.mal, k.aviso);
            contraste(d + ": el aviso en la hoja", k.aviso, k.hoja, 4.5);
            contraste(d + ": el aviso en una zona", k.aviso, k.retro.chapa, 4.5);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ el fondo y las barras

    private void vestida(String d, boolean deLaMesa) {
        JuegoPantalla j = juego();
        JuegoCristal k = deLaMesa ? j.mesa.k() : j.ui.k;
        if (deLaMesa) assertNotNull(d, k.retro);
        assertEquals(d + ": la barra de estado", k.fondo | 0xFF000000, act().getWindow().getStatusBarColor() | 0xFF000000);
        assertEquals(d + ": la de navegacion", k.fondo | 0xFF000000, act().getWindow().getNavigationBarColor() | 0xFF000000);
        assertTrue(d + ": el fondo de la pagina", j.getBackground() == k.fondoPagina());
    }

    /** Las salidas de la mesa del Vintage: la flecha, Atras, abandonar, las reglas y los ajustes. */
    @Test
    public void alSalirDeLaMesaPorCualquierCaminoVuelvenElFondoYLasBarras() {
        for (int variante : VARIANTES) for (String tema : new String[]{Themes.NOCHE.id, Themes.ARENA.id}) for (int cambio = 0; cambio < 3; cambio++) for (int salida = 0; salida < 5; salida++) {
            JuegoRetro.variante = variante;
            String d = nombre(variante) + ", " + tema + ", cambio " + cambio + ", salida " + salida;
            mesa(VINTAGE, tema, FLIP, "9,4", "9,3", false);
            int distinta = juego().mesa.k().fondo;
            vestida(d + ", al entrar", true);
            if (cambio > 0) {
                cambiar(FOLD, cambio == 1);
                vestida(d + ", tras cambiar", true);
            }
            switch (salida) {
                case 0: juego().mesa.barra.getChildAt(0).performClick(); break;
                case 1: act().onBackPressed(); break;
                case 2:
                    juego().mesa.abandonar.performClick();
                    JuegoVistaArnes.idle();
                    ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                    break;
                case 3:
                    juego().reglasDesdeLaMesa();
                    JuegoVistaArnes.idle();
                    assertEquals(d, JuegoPantalla.REGLAS, juego().pantalla());
                    vestida(d + ", en las reglas", false);
                    act().onBackPressed();
                    JuegoVistaArnes.idle();
                    assertEquals(d, JuegoPantalla.MESA, juego().pantalla());
                    vestida(d + ", otra vez en la mesa", true);
                    continue;
                default:
                    JuegoVistaArnes.paginador(act()).irA(JuegoPaginador.PRINCIPAL, false);
                    JuegoVistaArnes.idle();
                    assertEquals(d + ": en los ajustes, las de la app", AppPalette.of(act()).bg, act().getWindow().getStatusBarColor());
                    JuegoVistaArnes.paginador(act()).irA(JuegoPaginador.JUEGO, false);
                    JuegoVistaArnes.idle();
                    vestida(d + ", de vuelta", true);
                    continue;
            }
            JuegoVistaArnes.idle();
            assertEquals(d, JuegoPantalla.VESTIBULO, juego().pantalla());
            vestida(d + ", fuera", false);
            if (variante == JuegoRetro.LUCES) assertNotEquals(d + ": eran otros", distinta, act().getWindow().getStatusBarColor());
        }
    }

    /** El cartel del final sigue al girar, con la mesa y las barras del Vintage; y al continuar vuelve todo a lo de siempre. */
    @Test
    public void elCartelDelFinalSigueAlGirarConElVintage() {
        for (int variante : VARIANTES) for (String tema : new String[]{Themes.NOCHE.id, Themes.ESTELAR.id}) for (int g = 0; g < 2; g++) {
            JuegoRetro.variante = variante;
            String d = nombre(variante) + ", " + tema + (g == 0 ? ", ganada" : ", perdida");
            JuegoMesa m = mesa(VINTAGE, tema, FLIP, g == 0 ? "10,9" : "10,9,3", g == 0 ? "10,6" : "10,9", true);
            (g == 0 ? m.plantar : m.terminar).performClick();
            JuegoVistaArnes.pasar(1500);
            assertTrue(d, m.cartelVisible() && m.partida().terminada());
            String dice = m.cartelTitulo.getText() + " / " + m.cartelCreditos.getText();
            int creditos = JuegoBanco.creditos(app);
            for (String q : new String[]{GIRO, TAPA, FOLD, FLIP}) for (boolean rehacer : new boolean[]{true, false}) {
                cambiar(q, rehacer);
                m = juego().mesa;
                assertNotNull(d + ", " + q, m);
                assertTrue(d + ", " + q, m.cartelVisible());
                assertEquals(VINTAGE, m.tablero);
                assertEquals(d + ", " + q, dice, m.cartelTitulo.getText() + " / " + m.cartelCreditos.getText());
                assertEquals(creditos, JuegoBanco.creditos(app));
                vestida(d + ", " + q, true);
            }
            m.cartelBoton.performClick();
            JuegoVistaArnes.idle();
            assertEquals(JuegoPantalla.VESTIBULO, juego().pantalla());
            vestida(d + ", al continuar", false);
        }
    }

    // ------------------------------------------------------------------ el total en una ventana estrecha y baja

    /** La pantalla de tapa no es una de esas ventanas: en los ocho temas su tanteo sigue en fila y su total, legible. */
    @Test
    public void enLaTapaElTanteoSigueEnFila() {
        for (int variante : VARIANTES) for (Themes.Theme t : Themes.ALL) {
            JuegoRetro.variante = variante;
            JuegoMesa m = mesa(VINTAGE, t.id, TAPA, "10,8", "9,3", false);
            for (int j = 0; j < 2; j++) {
                String d = nombre(variante) + ", " + t.id + ", panel " + j;
                assertTrue(d, m.panel[j].rectRonda(1).left > m.panel[j].rectRonda(0).right);
                assertTrue(d + ": " + m.panel[j].rectContador().height(), m.panel[j].rectContador().height() >= 20 * m.ui().dp);
            }
        }
    }

    /** El total no baja del tamano que tiene con el Classic en esa misma ventana, y todo lo que lleva el lector cabe dentro. */
    @Test
    public void enUnaVentanaEstrechaYBajaElTotalNoSeEncoge() {
        for (int alto : new int[]{400, 450}) for (int ancho : new int[]{360, 340, 320, 300, 280, 260, 240, 220}) for (float letra : new float[]{1f, 1.3f}) {
            RuntimeEnvironment.setFontScale(letra);
            String q = "w" + ancho + "dp-h" + alto + "dp-port";
            for (String[] cartas : new String[][]{{"10,8", "9,3"}, {"10,10", "10,10"}, {"7", "2,6"}, {"9,8,5", "10,8,4"}}) {
                float[] clasico = new float[2];
                for (int b = CLASICO; b <= VINTAGE; b++) {
                    JuegoMesa m = mesa(b, Themes.NOCHE.id, q, cartas[0], cartas[1], false);
                    float dp = m.ui().dp;
                    for (int j = 0; j < 2; j++) {
                        JuegoTablero t = m.panel[j];
                        String d = q + " x" + letra + ", " + cartas[j] + ", panel " + j;
                        RectF c = t.rectContador();
                        if (b == CLASICO) {
                            clasico[j] = c.height();
                            continue;
                        }
                        // La pantalla de tapa (360 x 400) cabe con el tanteo en fila y se queda como estaba: a menos de 2,5 dp del Classic
                        float suelo = clasico[j] - (ancho == 360 && alto == 400 ? 2.5f * dp : 1f);
                        if (c.height() < suelo) mal.add(d + String.format(Locale.ROOT, ": el total mide %.1f dp y en el Classic %.1f", c.height() / dp, clasico[j] / dp));
                        RectF v = t.rectVisor(), dentro = new RectF(v);
                        dentro.inset(1.2f * dp, 1.2f * dp);
                        if (!dentro.contains(c)) mal.add(d + ": el total se sale del lector " + c + " " + v);
                        if (v.left < 5 * dp || v.right > t.getWidth() - 5 * dp) mal.add(d + ": el lector pisa el canal " + v);
                        RectF e = t.rectDestello();
                        if (e != null && (!dentro.contains(e) || RectF.intersects(e, c) || e.width() < 6 * dp)) mal.add(d + ": el destello " + e + " con el total " + c + " en " + v);
                        for (int i = 0; i < 3; i++) if (t.rectRonda(i).width() < 7.5f * dp || RectF.intersects(v, t.rectRonda(i))) mal.add(d + ": la ronda " + i + " " + t.rectRonda(i));
                        for (int i = 0; i < 2; i++) if (RectF.intersects(t.rectRonda(i), t.rectRonda(i + 1))) mal.add(d + ": las rondas se pisan");
                        for (int i = 0; i < 9; i++) if (RectF.intersects(v, t.rectHueco(i))) mal.add(d + ": pisa la casilla " + i);
                        if (RectF.intersects(v, t.rectNombre())) mal.add(d + ": pisa el nombre");
                        if (t.rectEstado() != null && RectF.intersects(v, t.rectEstado())) mal.add(d + ": pisa el estado " + v + " " + t.rectEstado());
                        if (ancho == 360 && alto == 400) assertTrue(d + ": en la tapa, el tanteo sigue en fila", t.rectRonda(1).left > t.rectRonda(0).right);
                    }
                }
            }
        }
        nadaMal();
    }
}
