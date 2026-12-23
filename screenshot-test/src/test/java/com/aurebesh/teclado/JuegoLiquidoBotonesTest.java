package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Picture;
import android.graphics.Rect;
import android.os.PowerManager;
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

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El liquido de los dos botones de la mesa ("Plantarse" y "Terminar turno"): el mismo cristal con liquido de los
 * paneles y de las cartas de mano.
 *
 * <ul>
 * <li>El rotulo se lee: 4,5:1 medido sobre los pixeles, en todas las fases del bucle, en los ocho temas, sobre
 * cada fondo de la pagina, en un lienzo inmediato y en uno que graba (el de un telefono). Bajo un rotulo claro el
 * liquido nunca aclara: punto a punto, no le quita contraste.</li>
 * <li>Lo mueve el reloj de la mesa, con sus reglas: solo a la vista, con las animaciones del sistema encendidas y
 * sin ahorro de bateria.</li>
 * <li>El boton que ahora no se puede tocar no ensena su liquido (ni lo mueve): se pinta como antes.</li>
 * <li>En el tema de alto contraste, los botones no llevan liquido.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoBotonesTest {

    private static final int FASES = 16;
    private static final float DP = 2.625f;

    private Application app;
    private ActivityController<MainActivity> ctl;
    private MainActivity actividad;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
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

    private static void fase(JuegoCristal.Liquido l, double ms) throws Exception {
        Field f = JuegoCristal.Liquido.class.getDeclaredField("fase");
        f.setAccessible(true);
        f.setDouble(l, ms);
    }

    private static double avance(double antes, double despues) {
        double d = despues - antes;
        return d < 0 ? d + JuegoCristal.Liquido.BUCLE_MS : d;
    }

    private static Bitmap foto(android.view.View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, int umbral) {
        int[] pa = new int[a.getWidth() * a.getHeight()], pb = new int[pa.length];
        a.getPixels(pa, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight());
        b.getPixels(pb, 0, a.getWidth(), 0, 0, a.getWidth(), a.getHeight());
        int n = 0;
        for (int i = 0; i < pa.length; i++) {
            int p = pa[i], q = pb[i];
            if (p == q) continue;
            int d = Math.max(Math.max(Math.abs((p >>> 24) - (q >>> 24)), Math.abs(((p >> 16) & 255) - ((q >> 16) & 255))),
                    Math.max(Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)), Math.abs((p & 255) - (q & 255))));
            if (d > umbral) n++;
        }
        return n;
    }

    private static double[] fases(JuegoMesa m) {
        return new double[]{m.cristalBoton[0].liquido().fase(), m.cristalBoton[1].liquido().fase()};
    }

    private static void botonesParados(String donde, JuegoMesa m) {
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(3000);
        double[] despues = fases(m);
        for (int i = 0; i < 2; i++) assertEquals(donde + ": el liquido del boton " + i + " sigue avanzando", antes[i], despues[i], 0.0);
    }

    private static void botonesEnMarcha(String donde, JuegoMesa m) {
        assertTrue(donde + ": el reloj del liquido no esta en marcha", m.goteando());
        double[] antes = fases(m);
        JuegoVistaArnes.pasar(1000);
        double[] despues = fases(m);
        for (int i = 0; i < 2; i++) {
            double d = avance(antes[i], despues[i]);
            assertTrue(donde + ": el liquido del boton " + i + " no avanza: " + d, d > 150 && d < 2500);
        }
    }

    // ================================================================== el ciclo de vida

    @Test
    public void losDosBotonesLlevanLiquidoYLoMueveElRelojDeLaMesa() {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertEquals(2, m.cristalBoton.length);
        for (int i = 0; i < 2; i++) assertNotNull("el boton " + i + " lleva liquido", m.cristalBoton[i].liquido());
        assertNotSame("cada boton, el suyo", m.cristalBoton[0].liquido(), m.cristalBoton[1].liquido());
        assertNotSame(m.cristalBoton[0].liquido(), m.panel[JuegoPartida.HUMANO].liquido());
        assertEquals("Plantarse va sobre el cristal neutro", m.k().cartaNeutra, m.cristalBoton[0].capa());
        assertEquals("Terminar turno, sobre el acento", m.k().relleno, m.cristalBoton[1].capa());
        assertTrue(m.plantar.isEnabled() && m.terminar.isEnabled());

        Bitmap antes = foto(m.terminar), antesP = foto(m.plantar);
        botonesEnMarcha("con la mesa a la vista", m);
        JuegoVistaArnes.pasar(6000);
        assertTrue("y se ve: Terminar turno ya no se pinta igual", distintos(antes, foto(m.terminar), 4) > 300);
        assertTrue("ni Plantarse", distintos(antesP, foto(m.plantar), 4) > 150);

        // A la pagina de ajustes y de vuelta
        JuegoPaginador pg = JuegoVistaArnes.paginador(actividad);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.idle();
        assertFalse(m.goteando());
        botonesParados("en la pagina de ajustes", m);
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        botonesEnMarcha("de vuelta en el juego", m);
        // La app en segundo plano y de vuelta
        ctl.pause();
        JuegoVistaArnes.idle();
        assertFalse(m.goteando());
        botonesParados("con la app en segundo plano", m);
        ctl.resume();
        JuegoVistaArnes.idle();
        botonesEnMarcha("de vuelta de la pausa", m);
        // Destruida la actividad no queda nada corriendo
        ctl.pause().stop().destroy();
        JuegoVistaArnes.idle();
        assertFalse(m.goteando());
        botonesParados("destruida la actividad", m);
    }

    @Test
    public void elBotonQueNoSePuedeTocarNiMueveNiEnsenaSuLiquido() throws Exception {
        JuegoMesa m = mesa(Themes.NOCHE.id);
        botonesEnMarcha("de partida", m);
        for (int i = 0; i < 2; i++) {
            Button b = i == 0 ? m.plantar : m.terminar;
            JuegoCristal.Vidrio v = m.cristalBoton[i];
            assertFalse(v.apagado());
            b.setEnabled(false);
            JuegoVistaArnes.idle();
            assertTrue("apagado, su cristal lo sabe", v.apagado());
            double antes = v.liquido().fase();
            JuegoVistaArnes.pasar(2000);
            assertEquals("apagado no avanza", antes, v.liquido().fase(), 0.0);
            assertTrue("el reloj de la mesa sigue: los paneles no se paran por esto", m.goteando());
            // Y no se ve: en otra fase se pinta igual
            Bitmap uno = foto(b);
            fase(v.liquido(), (antes + JuegoCristal.Liquido.BUCLE_MS / 3.0) % JuegoCristal.Liquido.BUCLE_MS);
            b.invalidate();
            assertEquals("apagado, el liquido no se pinta", 0, distintos(uno, foto(b), 0));
            // Al volver a poder tocarse, sigue desde donde estaba
            b.setEnabled(true);
            JuegoVistaArnes.idle();
            assertFalse(v.apagado());
            double al = v.liquido().fase();
            Bitmap encendido = foto(b);
            JuegoVistaArnes.pasar(1000);
            double d = avance(al, v.liquido().fase());
            assertTrue("encendido otra vez avanza: " + d, d > 150 && d < 2500);
            // Contra el mismo boton encendido un momento antes (contra el apagado bastaria el velo para verlo distinto)
            JuegoVistaArnes.pasar(4000);
            assertTrue("y se ve: encendido, a los pocos segundos ya no se pinta igual", distintos(encendido, foto(b), 4) > 150);
        }
    }

    @Test
    public void conLasAnimacionesApagadasOEnAhorroDeBateriaElLiquidoDeLosBotonesNoSeMueve() throws Exception {
        escalaDeAnimaciones(0f);
        JuegoMesa m = mesa(Themes.NOCHE.id);
        assertNotNull("el liquido esta, quieto", m.cristalBoton[1].liquido());
        assertFalse(m.goteando());
        botonesParados("con las animaciones apagadas", m);
        // Quieto tambien se pinta
        Bitmap con = foto(m.terminar);
        JuegoCristal.Liquido l = m.cristalBoton[1].liquido();
        fase(l, (l.fase() + JuegoCristal.Liquido.BUCLE_MS / 3.0) % JuegoCristal.Liquido.BUCLE_MS);
        m.terminar.invalidate();
        assertTrue("en otra fase se pintaria distinto", distintos(con, foto(m.terminar), 4) > 300);
        ctl.pause().stop().destroy();

        escalaDeAnimaciones(1f);
        Prefs.get(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoMesa otra = mesa(Themes.NOCHE.id);
        botonesEnMarcha("de partida", otra);
        PowerManager pm = (PowerManager) actividad.getSystemService(Context.POWER_SERVICE);
        Shadows.shadowOf(pm).setIsPowerSaveMode(true);
        app.sendBroadcast(new android.content.Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.pasar(2100);
        assertFalse(otra.goteando());
        botonesParados("en ahorro de bateria", otra);
        Shadows.shadowOf(pm).setIsPowerSaveMode(false);
        app.sendBroadcast(new android.content.Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        JuegoVistaArnes.idle();
        botonesEnMarcha("al salir del ahorro de bateria", otra);
    }

    @Test
    public void enAltoContrasteLosBotonesNoLlevanLiquido() {
        JuegoMesa m = mesa(Themes.CONTRASTE.id);
        assertNull(m.cristalBoton[0].liquido());
        assertNull(m.cristalBoton[1].liquido());
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CONTRASTE), DP);
        assertNull(k.liquidoBoton(true, 0));
        assertNull(k.liquidoBoton(false, 0));
        assertEquals(0, k.botonLiquido1 >>> 24);
        assertEquals(0, k.neutroLiquido1 >>> 24);
        Bitmap a = foto(m.terminar);
        JuegoVistaArnes.pasar(3000);
        assertEquals("el boton se pinta liso, como siempre", 0, distintos(a, foto(m.terminar), 0));
    }

    // ================================================================== la lectura del rotulo

    /** El cristal de un boton pintado suelto sobre esa base, con su liquido (o sin el) en esa fase; grabando si se pide. */
    private static Bitmap cristal(JuegoCristal k, int base, boolean principal, JuegoCristal.Liquido l, boolean grabado, int w, int h) {
        JuegoCristal.Vidrio v = k.vidrio(16 * DP, principal ? k.relleno : k.cartaNeutra, true);
        v.liquido(l);
        v.setBounds(0, 0, w, h);
        v.setState(new int[]{android.R.attr.state_enabled});
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Picture g = grabado ? new Picture() : null;
        Canvas cv = grabado ? g.beginRecording(w, h) : new Canvas(b);
        cv.drawColor(base);
        v.draw(cv);
        if (grabado) {
            g.endRecording();
            new Canvas(b).drawPicture(g);
        }
        return b;
    }

    /**
     * El menor contraste del texto contra el cristal, punto a punto, en la franja donde va el rotulo. Cada punto es
     * la luz media de su vecindad de 3 x 3 (el grano del esmerilado, que el ojo no separa, se promedia).
     */
    private static double peor(Bitmap b, int texto) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        double[] luz = new double[px.length];
        for (int i = 0; i < px.length; i++) luz[i] = JuegoMedidasArnes.lum(px[i]);
        double lt = JuegoMedidasArnes.lum(texto), min = 99;
        int mx = Math.round(14 * DP), y0 = Math.round(h * 0.25f), y1 = Math.round(h * 0.70f);
        for (int y = y0; y < y1; y++) {
            for (int x = mx; x < w - mx; x++) {
                double s = 0;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) s += luz[(y + dy) * w + x + dx];
                min = Math.min(min, JuegoMedidasArnes.razon(lt, s / 9));
            }
        }
        return min;
    }

    /**
     * Suelto y con lupa: el rotulo contra el cristal con liquido, punto a punto, en 16 fases, en cada tema y sobre
     * cada fondo de la pagina, en lienzo inmediato y grabado. Nunca por debajo de 4,5:1.
     */
    @Test
    public void elRotuloSeLeeSobreElLiquidoEnTodasLasFasesYTemas() throws Exception {
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        int w = Math.round(246 * DP), h = Math.round(67 * DP);
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), DP);
            int[] bases = {k.fondo, JuegoCristal.sobre(k.manchas[0], k.fondo), JuegoCristal.sobre(k.manchas[1], k.fondo), JuegoCristal.sobre(k.manchas[2], k.fondo)};
            for (int cual = 0; cual < 2; cual++) {
                boolean principal = cual == 1;
                int texto = principal ? k.sobreRelleno : k.tintaCarta(JuegoCristal.NEUTRA);
                JuegoCristal.Liquido l = k.liquidoBoton(principal, cual);
                double sin = 99, con = 99;
                for (int base : bases) {
                    sin = Math.min(sin, peor(cristal(k, base, principal, null, false, w, h), texto));
                    if (l == null) continue;
                    for (int modo = 0; modo < 2; modo++) for (int i = 0; i < FASES; i++) {
                        fase(l, i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                        con = Math.min(con, peor(cristal(k, base, principal, l, modo == 1, w, h), texto));
                    }
                }
                String que = principal ? "Terminar turno" : "Plantarse";
                informe.append(String.format(Locale.ROOT, "MEDIDA boton %-10s %-14s sin liquido %.2f:1, con liquido %s; tonos %08X %08X%n", tema.id, que, sin,
                        l == null ? "(no lleva)" : String.format(Locale.ROOT, "%.2f:1", con), l == null ? 0 : l.tono(0), l == null ? 0 : l.tono(1)));
                // Con liquido nunca por debajo de 4,5:1; y donde el cristal liso ya iba mas justo con esta lupa (el
                // brillo de la esquina bajo un rotulo claro), el liquido no le quita nada
                if (l != null && con < 4.5 && con < sin - 0.02) fallos.add(tema.id + ", " + que + ": " + String.format(Locale.ROOT, "%.2f", con) + ":1 (sin liquido, " + String.format(Locale.ROOT, "%.2f", sin) + ")");
                if (l == null && !tema.id.equals(Themes.CONTRASTE.id)) fallos.add(tema.id + ": " + que + " no lleva liquido");
            }
        }
        System.out.print(informe);
        assertTrue("el rotulo de un boton baja de 4,5:1 sobre su liquido (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    /** La captura como la haria un lienzo que graba y reproduce despues (el de un telefono). */
    private Bitmap fotoGrabada() {
        JuegoVistaArnes.disponer(actividad);
        android.util.DisplayMetrics dm = actividad.getResources().getDisplayMetrics();
        Picture g = new Picture();
        actividad.getWindow().getDecorView().draw(g.beginRecording(dm.widthPixels, dm.heightPixels));
        g.endRecording();
        Bitmap b = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawPicture(g);
        return b;
    }

    /** Lo mismo en la mesa de verdad, con la vara de la casa: el rotulo medido en la captura de la actividad. */
    @Test
    public void enLaMesaElRotuloDeLosBotonesSeLeeEnTodasLasFasesDelLiquido() throws Exception {
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            Prefs.get(app).edit().clear().apply();
            Prefs.ui(app).edit().clear().apply();
            JuegoBanco.borrarTodo(app);
            JuegoMesa m = mesa(tema.id);
            float dp = actividad.getResources().getDisplayMetrics().density;
            Button[] boton = {m.plantar, m.terminar};
            Rect[] zona = new Rect[2];
            for (int i = 0; i < 2; i++) {
                // La franja del rotulo: el ancho de lo escrito mas un margen, y su alto de linea
                float ancho = boton[i].getPaint().measureText(boton[i].getText().toString());
                float mx = Math.max(4 * dp, (boton[i].getWidth() - ancho) / 2f - 6 * dp);
                float alto = boton[i].getLineHeight() + 8 * dp;
                float my = Math.max(4 * dp, (boton[i].getHeight() - m.cristalBoton[i].sombraPx() - alto) / 2f);
                zona[i] = JuegoMedidasArnes.dentro(boton[i], mx, my);
                zona[i].bottom -= m.cristalBoton[i].sombraPx();
            }
            double[] min = {99, 99};
            int fases = m.cristalBoton[0].liquido() == null ? 1 : FASES;
            for (int modo = 0; modo < 2; modo++) for (int i = 0; i < fases; i++) {
                for (int n = 0; n < 2; n++) if (m.cristalBoton[n].liquido() != null) fase(m.cristalBoton[n].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                for (int n = 0; n < 2; n++) boton[n].invalidate();
                Bitmap b = modo == 1 ? fotoGrabada() : JuegoVistaArnes.foto(actividad);
                for (int n = 0; n < 2; n++) min[n] = Math.min(min[n], JuegoMedidasArnes.medir(b, zona[n]).contraste);
            }
            for (int n = 0; n < 2; n++) {
                String que = n == 0 ? "Plantarse" : "Terminar turno";
                informe.append(String.format(Locale.ROOT, "MEDIDA mesa %-10s %-14s rotulo %.2f:1%n", tema.id, que, min[n]));
                if (min[n] < 4.5) fallos.add(tema.id + ", " + que + ": " + String.format(Locale.ROOT, "%.2f", min[n]) + ":1");
            }
            ctl.pause().stop().destroy();
        }
        System.out.print(informe);
        assertTrue("en la mesa, el rotulo de un boton baja de 4,5:1 en alguna fase del liquido (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    /** Apagado, el cristal de un boton se pinta exactamente igual con liquido que sin el; encendido, no. */
    @Test
    public void elCristalApagadoSePintaIgualConLiquidoQueSinEl() throws Exception {
        int w = Math.round(246 * DP), h = Math.round(67 * DP);
        for (Themes.Theme tema : Themes.ALL) {
            if (tema.id.equals(Themes.CONTRASTE.id)) continue;
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), DP);
            for (int cual = 0; cual < 2; cual++) {
                boolean principal = cual == 1;
                JuegoCristal.Liquido l = k.liquidoBoton(principal, cual);
                assertNotNull(l);
                Bitmap[] foto = new Bitmap[4];
                for (int i = 0; i < 4; i++) {
                    JuegoCristal.Vidrio v = k.vidrio(16 * DP, principal ? k.relleno : k.cartaNeutra, true);
                    if (i % 2 == 1) v.liquido(l);
                    v.setBounds(0, 0, w, h);
                    // Como le llega de una vista: apagada, el estado no trae "enabled" (pero no viene vacio)
                    v.setState(i < 2 ? new int[]{android.R.attr.state_window_focused} : new int[]{android.R.attr.state_window_focused, android.R.attr.state_enabled});
                    foto[i] = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas cv = new Canvas(foto[i]);
                    cv.drawColor(k.fondo);
                    v.draw(cv);
                }
                assertEquals(tema.id + ", apagado: igual con liquido que sin el", 0, distintos(foto[0], foto[1], 0));
                assertTrue(tema.id + ", encendido: el liquido se ve", distintos(foto[2], foto[3], 3) > 400);
            }
        }
    }
}
