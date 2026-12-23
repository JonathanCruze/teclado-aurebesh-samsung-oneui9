package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

import java.io.PrintWriter;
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
 * Lo pintado en la mesa, medido: el esmerilado, el halo, el velo de oscurecimiento y la cabecera. Cada prueba deja
 * sus numeros en la carpeta de la propiedad medidas.dir (por defecto target/), en bien_*.txt. Lo que tiene que leerse
 * bajo el velo esta en {@link JuegoLegibleTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoMedidasTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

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
        RuntimeEnvironment.setFontScale(1f);
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, null);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(3);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private MainActivity abrir(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        return abierta.get();
    }

    private JuegoMesa mesa(String tema) {
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        return juego.mesa;
    }

    private static PrintWriter salida(String nombre) throws Exception {
        return new PrintWriter(System.getProperty("medidas.dir", "target") + "/" + nombre, "UTF-8");
    }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    // ------------------------------------------------------------------ e) la regla del oscurecimiento, en partidas enteras

    private int comprobaciones;

    private static String foto(JuegoMesa m) {
        JuegoPartida p = m.partida();
        StringBuilder s = new StringBuilder();
        s.append("fase=").append(p.fase()).append(" turno=").append(p.turno()).append(" ronda=").append(p.ronda()).append(" jugada=").append(p.cartaJugada()).append(" cartel=").append(m.cartelVisible());
        for (int j = 0; j < 2; j++) {
            s.append(j == H ? " | YO" : " | EL").append(" total=").append(p.total(j)).append(" plant=").append(p.plantado(j)).append(" osc=").append(m.panel[j].oscurecido())
                    .append(" cerr=").append(m.panel[j].cerrado()).append(" act=").append(m.panel[j].activo()).append(" gan=").append(m.panel[j].ganador()).append(" marca=").append(m.panel[j].marcaTipo());
        }
        s.append(" | mano:");
        for (int i = 0; i < 4; i++) s.append(m.cartas[i].gastada() ? 'g' : m.cartas[i].apagada() ? 'a' : 'E');
        return s.append(" botones=").append(m.terminar.isEnabled()).append('/').append(m.plantar.isEnabled()).toString();
    }

    /** La regla, en el estado en que esta la mesa ahora (todo menos cerrado(), que tiene sus dos fallos en JuegoLegibleTest). */
    private void regla(JuegoMesa m, String donde) {
        comprobaciones++;
        JuegoPartida p = m.partida();
        String d = donde + " :: " + foto(m);
        if (!m.cartelVisible() && !p.terminada()) {
            if (p.fase() != JuegoPartida.FASE_RONDA) {
                assertFalse("el panel de quien tiene el turno no lleva velo. " + d, m.panel[p.turno()].oscurecido());
                assertTrue("el panel de quien no tiene el turno lleva velo. " + d, m.panel[1 - p.turno()].oscurecido());
            }
            boolean mio = p.esperaHumano();
            for (int i = 0; i < 4; i++) {
                if (m.cartas[i].gastada()) continue;
                assertEquals("carta de mano apagada = ahora no se puede jugar. " + d, !mio || p.cartaJugada(), m.cartas[i].apagada());
                String nombre = JuegoPantalla.nombre(app, m.cartas[i].carta());
                // La pista: la carta que ahora deja en 20 justos lo dice (contado aqui a mano, no con la cuenta de la mesa)
                JuegoCarta carta = m.cartas[i].carta();
                int t = p.total(JuegoPartida.HUMANO);
                boolean clava = !m.cartas[i].apagada() && (t + carta.efecto(true) == JuegoPartida.OBJETIVO || t + carta.efecto(false) == JuegoPartida.OBJETIVO);
                assertEquals("la pista del 20 solo en la carta que lo clava. " + d, clava, m.cartas[i].senalada());
                assertEquals("la descripcion de la carta sigue a su estado. " + d,
                        m.cartas[i].apagada() ? app.getString(R.string.juego_a11y_apagada, nombre)
                                : clava ? app.getString(R.string.juego_a11y_clava, nombre) : nombre, m.cartas[i].getContentDescription().toString());
            }
            assertEquals("botones encendidos solo en el turno del jugador. " + d, mio, m.terminar.isEnabled());
            // "Plantarse" se apaga ademas cuando seria perder la ronda: con mas de 20, o por debajo del oponente
            assertEquals(d, mio && p.total(JuegoPartida.HUMANO) <= JuegoPartida.OBJETIVO && !p.plantarsePierde(), m.plantar.isEnabled());
        }
        for (int j = 0; j < 2; j++) {
            if (p.plantado(j) && p.total(j) != JuegoPartida.OBJETIVO) assertTrue("plantado (sin 20 justos) = cerrado. " + d, m.panel[j].cerrado());
            if (!p.plantado(j) && p.total(j) <= JuegoPartida.OBJETIVO) assertFalse("sin plantarse ni pasarse no esta cerrado. " + d, m.panel[j].cerrado());
        }
        if (m.cartelVisible() && !p.abandonada() && p.ganadorRonda() != JuegoPartida.NADIE) {
            assertFalse("al acabar la ronda el ganador no lleva velo. " + d, m.panel[p.ganadorRonda()].oscurecido());
            assertTrue("y el perdedor si. " + d, m.panel[1 - p.ganadorRonda()].oscurecido());
        }
    }

    @Test
    public void laReglaDelOscurecimientoSeCumpleEnTreintaPartidasEnteras() throws Exception {
        int[] apuestas = {5, 10, 25, 50, 100};
        int carteles = 0, empates = 0, recreadas = 0, cartasJugadas = 0, segundas = 0, empatesConVelo = 0, repartos = 0;
        for (int semilla = 1; semilla <= 30; semilla++) {
            limpiar();
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
            Random azar = new Random(semilla * 7919L);
            JuegoPantalla.azarFijo = new Random(semilla);
            MainActivity a = abrir(Themes.ALL[semilla % Themes.ALL.length].id);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            assertNotNull(JuegoBanco.empezar(app, apuestas[semilla % apuestas.length], new Random(semilla)));
            juego.mostrar(JuegoPantalla.MESA);
            JuegoVistaArnes.disponer(a);
            JuegoMesa m = juego.mesa;
            boolean recreada = false;
            for (int guarda = 0; !m.partida().terminada(); guarda++) {
                assertTrue("la partida acaba", guarda < 4000);
                JuegoPartida p = m.partida();
                regla(m, "semilla " + semilla);
                if (m.cartelVisible()) {
                    carteles++;
                    if (p.ganadorRonda() == JuegoPartida.NADIE) {
                        empates++;
                        if (m.panel[H].oscurecido() && m.panel[EL].oscurecido()) empatesConVelo++;
                    }
                    m.cartelBoton.performClick();
                    JuegoVistaArnes.idle();
                    if (!m.cartelVisible() && p.fase() == JuegoPartida.FASE_RONDA && m.panel[H].oscurecido() && m.panel[EL].oscurecido()) repartos++;
                    JuegoVistaArnes.pasar(100);
                    continue;
                }
                if (!p.esperaHumano()) {
                    JuegoVistaArnes.pasar(90);
                    continue;
                }
                JuegoVistaArnes.pasar(500);
                if (!p.esperaHumano() || m.cartelVisible()) continue;
                regla(m, "semilla " + semilla + ", turno del jugador");
                if (!recreada && p.ronda() >= 2 && azar.nextInt(3) == 0) {
                    String antes = foto(m);
                    abierta.recreate();
                    a = abierta.get();
                    JuegoVistaArnes.disponer(a);
                    juego = JuegoVistaArnes.paginador(a).juego();
                    assertNotNull("tras recrear la actividad sigue en el juego", juego);
                    m = juego.mesa;
                    assertNotNull("y en la mesa", m);
                    p = m.partida();
                    recreada = true;
                    recreadas++;
                    assertEquals("recrear la actividad a media partida deja el mismo estado de velos", antes, foto(m));
                    regla(m, "semilla " + semilla + ", tras recrear");
                }
                if (p.enMano(H) > 0 && (p.total(H) > 20 || azar.nextInt(3) == 0)) {
                    List<Integer> libres = new ArrayList<>();
                    for (int i = 0; i < 4; i++) if (!p.usada(H, i)) libres.add(i);
                    int i = libres.get(azar.nextInt(libres.size()));
                    assertFalse("con el turno y sin haber jugado, la carta esta encendida", m.cartas[i].apagada());
                    m.cartas[i].performClick();
                    JuegoVistaArnes.idle();
                    if (m.eligiendoSigno()) {
                        (azar.nextBoolean() ? m.signoMas : m.signoMenos).performClick();
                        JuegoVistaArnes.idle();
                    }
                    assertTrue("la carta encendida se pudo jugar", p.usada(H, i));
                    cartasJugadas++;
                    JuegoVistaArnes.pasar(500);
                    if (m.cartelVisible() || !p.esperaHumano()) continue;
                    regla(m, "semilla " + semilla + ", tras jugar una carta de mano");
                    libres.clear();
                    for (int j = 0; j < 4; j++) if (!p.usada(H, j)) libres.add(j);
                    if (!libres.isEmpty()) {
                        int otra = libres.get(azar.nextInt(libres.size()));
                        int enMesa = p.enMesa(H);
                        assertTrue("jugada una, las demas estan apagadas", m.cartas[otra].apagada());
                        m.cartas[otra].performClick();
                        JuegoVistaArnes.idle();
                        assertTrue("una carta apagada no entra ni abre la eleccion de signo", p.enMesa(H) == enMesa && !m.eligiendoSigno() && !p.usada(H, otra));
                        segundas++;
                        JuegoVistaArnes.pasar(300);
                    }
                }
                if (!p.esperaHumano() || m.cartelVisible()) continue;
                if (p.total(H) >= 17 && p.total(H) <= 20 && azar.nextInt(4) != 0) m.plantar.performClick();
                else m.terminar.performClick();
                JuegoVistaArnes.idle();
                regla(m, "semilla " + semilla + ", justo tras el boton");
            }
            regla(m, "semilla " + semilla + ", fin de partida");
            assertEquals(0, m.partida().jugadasIlegales());
        }
        PrintWriter w = salida("bien_estados.txt");
        w.println("30 partidas enteras tocando la interfaz (5 apuestas, 8 temas): " + comprobaciones + " comprobaciones de la regla, " + carteles + " carteles de ronda ("
                + empates + " empates, " + empatesConVelo + " con los dos paneles con velo), " + recreadas + " recreaciones de la actividad a media partida, "
                + cartasJugadas + " cartas de mano jugadas y " + segundas + " segundas cartas rechazadas; " + repartos + " repartos de ronda vistos con los dos paneles con velo.");
        w.close();
        assertTrue("se recorrio lo que se queria recorrer", carteles > 60 && empates > 0 && recreadas > 15 && cartasJugadas > 40 && segundas > 20);
    }

    // ------------------------------------------------------------------ b) el color sigue siendo color y la bruma acaba antes de la cifra

    /** De tono azul (205 a 245 grados) con esa saturacion como poco. */
    private static boolean azul(int c, float saturacion) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        return hsv[0] >= 205 && hsv[0] <= 245 && hsv[1] >= saturacion;
    }

    /** De tono rojo (345 a 15 grados) con esa saturacion como poco. */
    private static boolean rojo(int c, float saturacion) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        return (hsv[0] >= 345 || hsv[0] <= 15) && hsv[1] >= saturacion;
    }

    /** Fraccion de la superficie de la carta (sin su rotulo) que es de ese color; apagada: con el velo. */
    private static double fraccion(JuegoCristal k, int tipo, float wPx, float hPx, boolean apagada, boolean quiereAzul, float saturacion) {
        int w = Math.round(wPx) + 24, h = Math.round(hPx) + 24;
        RectF r = new RectF(12, 12, 12 + wPx, 12 + hPx);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(k.fondo);
        k.carta(cv, r, tipo, "", "", false, apagada);
        float dentro = Math.max(k.radioCarta(r) * 0.4f, k.cantoPx + 1f);     // la superficie, sin el canto
        int si = 0, n = 0;
        for (int y = Math.round(r.top + dentro); y < r.bottom - dentro; y++) {
            for (int x = Math.round(r.left + dentro); x < r.right - dentro; x++) {
                int c = b.getPixel(x, y);
                if (quiereAzul ? azul(c, saturacion) : rojo(c, saturacion)) si++;
                n++;
            }
        }
        return si / (double) n;
    }

    @Test
    public void elAzulSigueSiendoAzulElRojoRojoYLaBrumaAcabaAntesDeLaCifra() throws Exception {
        PrintWriter w = salida("bien_color_y_bruma.txt");
        float dp = 2.625f;
        float[][] tam = {{26, 30}, {26, 37}, {30, 43}, {34, 48}, {40, 57}, {40, 60}, {64, 90}, {72, 101}, {80, 112}, {90, 126}};
        Object[][] cartas = {{JuegoCarta.POSITIVA, "+", "3"}, {JuegoCarta.NEGATIVA, "\u2212", "2"}, {JuegoCarta.DOBLE, "\u00b1", "4"}, {JuegoCristal.NEUTRA, "", "7"}, {JuegoCristal.NEUTRA, "", "10"}};
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            double minAzul = 1, minRojo = 1, vivoAzul = 1, vivoRojo = 1, minAzulApagada = 1, minRojoApagada = 1, minMargen = 999;
            for (float[] t : tam) {
                float cw = t[0] * dp, ch = t[1] * dp;
                // De su tono (aunque sea palido, como en la franja de la bruma) y, aparte, de color vivo (saturacion >= 0,45)
                minAzul = Math.min(minAzul, fraccion(k, JuegoCarta.POSITIVA, cw, ch, false, true, 0.12f));
                minRojo = Math.min(minRojo, fraccion(k, JuegoCarta.NEGATIVA, cw, ch, false, false, 0.12f));
                vivoAzul = Math.min(vivoAzul, fraccion(k, JuegoCarta.POSITIVA, cw, ch, false, true, 0.45f));
                vivoRojo = Math.min(vivoRojo, fraccion(k, JuegoCarta.NEGATIVA, cw, ch, false, false, 0.45f));
                minAzulApagada = Math.min(minAzulApagada, fraccion(k, JuegoCarta.POSITIVA, cw, ch, true, true, 0.12f));
                minRojoApagada = Math.min(minRojoApagada, fraccion(k, JuegoCarta.NEGATIVA, cw, ch, true, false, 0.12f));
                assertEquals(tema.id + ": la que suma no es roja en ningun punto", 0.0, fraccion(k, JuegoCarta.POSITIVA, cw, ch, false, false, 0.12f), 0.0);
                assertEquals(tema.id + ": la que resta no es azul en ningun punto", 0.0, fraccion(k, JuegoCarta.NEGATIVA, cw, ch, false, true, 0.12f), 0.0);
                for (Object[] c : cartas) for (int ay = 0; ay < 2; ay++) {
                    double[] m = JuegoMedidasArnes.cifraDeCarta(k, k.fondo, cw, ch, (Integer) c[0], (String) c[1], (String) c[2], ay == 1, false);
                    assertTrue("la cifra se pinta", m[1] > 0);
                    minMargen = Math.min(minMargen, m[2]);
                }
            }
            w.println(tema.id + ": de tono azul el " + f(minAzul * 100) + " % de la carta que suma (color vivo " + f(vivoAzul * 100) + " %; apagada " + f(minAzulApagada * 100) + " %); de tono rojo el "
                    + f(minRojo * 100) + " % de la que resta (vivo " + f(vivoRojo * 100) + " %; apagada " + f(minRojoApagada * 100) + " %); la cifra empieza " + f(minMargen) + " px por debajo del fin de la bruma, como poco");
            w.flush();
            assertTrue(tema.id + ": la carta que suma es de tono azul en toda su superficie: " + minAzul, minAzul >= 0.99);
            assertTrue(tema.id + ": la que resta, de tono rojo: " + minRojo, minRojo >= 0.99);
            assertTrue(tema.id + ": y de color vivo en su mayor parte: " + vivoAzul + ", " + vivoRojo, vivoAzul >= 0.60 && vivoRojo >= 0.60);
            assertTrue(tema.id + ": apagadas siguen siendo azul y roja: " + minAzulApagada + ", " + minRojoApagada, minAzulApagada >= 0.97 && minRojoApagada >= 0.97);
            assertTrue(tema.id + ": la bruma acaba antes de donde empieza la cifra: " + minMargen, minMargen >= 0);
        }
        w.close();
    }

    // ------------------------------------------------------------------ c) alto contraste, halo y esquinas

    @Test
    public void enAltoContrasteNoHayBrumaGranoNiHalo() {
        float dp = 2.625f;
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.CONTRASTE), dp);
        int[] tipos = {JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCristal.NEUTRA};
        for (int tipo : tipos) {
            RectF r = new RectF(30, 30, 30 + 80 * dp, 30 + 112 * dp);
            Bitmap b = Bitmap.createBitmap(Math.round(r.right) + 30, Math.round(r.bottom) + 30, Bitmap.Config.ARGB_8888);
            new Canvas(b).drawColor(k.fondo);
            k.carta(new Canvas(b), r, tipo, "", "", false);
            int plano = k.capaCarta(tipo, true);
            float m = 0.3f * k.radioCarta(r) + k.cantoPx + 3;   // por dentro del canto, tambien en la esquina redondeada
            for (int y = Math.round(r.top + m); y < r.bottom - m; y += 2) for (int x = Math.round(r.left + m); x < r.right - m; x += 2) {
                assertEquals("alto contraste: el interior de la carta es su color liso, sin bruma ni grano", plano, b.getPixel(x, y));
            }
            for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
                if (x < r.left - 1 || x > r.right + 1 || y < r.top - 1 || y > r.bottom + 1) assertEquals("alto contraste: sin halo ni sombra", k.fondo, b.getPixel(x, y));
            }
        }
    }

    @Test
    public void elHaloCabeEnElMargenDeLaVistaYNadaSeSaleDeLaEsquina() throws Exception {
        PrintWriter w = salida("bien_halo_y_esquinas.txt");
        float[] densidades = {1f, 1.5f, 2f, 2.625f, 3f, 3.5f};
        float[][] tam = {{26, 37}, {40, 57}, {64, 90}, {72, 101}, {90, 126}};
        double peor = 0;
        for (float dp : densidades) {
            JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), dp);
            for (float[] t : tam) for (int tipo = 0; tipo < 3; tipo++) {
                int margen = Math.round(12 * dp);
                RectF r = new RectF(margen, margen, margen + t[0] * dp, margen + t[1] * dp);
                Bitmap b = Bitmap.createBitmap(Math.round(r.right) + margen, Math.round(r.bottom) + margen, Bitmap.Config.ARGB_8888);
                k.carta(new Canvas(b), r, tipo, "", "", false);
                float abajo = 0, lados = 0, arriba = 0;
                for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
                    if ((b.getPixel(x, y) >>> 24) < 8) continue;
                    abajo = Math.max(abajo, y + 1 - r.bottom);
                    arriba = Math.max(arriba, r.top - y);
                    lados = Math.max(lados, Math.max(r.left - x, x + 1 - r.right));
                }
                peor = Math.max(peor, abajo / dp);
                assertTrue("el halo no baja mas de los 3 dp que la vista deja a la carta: " + abajo / dp + " dp a " + dp + " px/dp", abajo <= 3f * dp + 0.5f);
                assertTrue("ni se abre mas de 3 dp a los lados (" + lados / dp + ") ni sube (" + arriba / dp + ")", lados <= 3f * dp + 0.5f && arriba <= 1f);
            }
        }
        w.println("halo: lo mas que asoma bajo la carta, " + f(peor) + " dp (la vista le deja 3 dp), en 6 densidades y 5 tamanos, cartas que suman, restan y dobles");
        // Las esquinas: el velo del panel, el del boton apagado y el de la carta apagada no pintan fuera de la forma redondeada
        limpiar();
        assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_ROBAR, EL, false, 1, JuegoPartida.NADIE,
                new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,6", true), new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "9", false)));
        JuegoMesa m = mesa(Themes.DEFAULT.id);
        assertTrue(m.panel[H].oscurecido() && m.panel[H].cerrado() && m.cartas[0].apagada() && !m.plantar.isEnabled());
        View[] vistas = {m.panel[H], m.plantar, m.terminar, m.cartas[0]};
        for (View v : vistas) {
            Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(b));
            int[][] esquinas = {{0, 0}, {v.getWidth() - 1, 0}, {1, 1}, {v.getWidth() - 2, 1}};
            for (int[] e : esquinas) assertEquals(v.getClass().getSimpleName() + ": nada pintado en la esquina, fuera de la forma redondeada", 0, b.getPixel(e[0], e[1]) >>> 24);
            assertTrue("y si en el centro", (b.getPixel(v.getWidth() / 2, v.getHeight() / 2) >>> 24) > 60);
        }
        w.println("esquinas: panel con velo, botones apagados y carta apagada dibujados solos sobre transparente: las cuatro esquinas quedan sin pintar");
        w.close();
    }

    // ------------------------------------------------------------------ d) el cristal es liso: sin grano

    /** El mayor salto de color entre dos puntos vecinos del interior de la captura (sin los bordes, que si cambian). */
    private static int mayorSalto(Bitmap b, int margen) {
        int salto = 0;
        for (int y = margen; y < b.getHeight() - margen - 1; y++) {
            for (int x = margen; x < b.getWidth() - margen - 1; x++) {
                int p = b.getPixel(x, y), q = b.getPixel(x + 1, y), r = b.getPixel(x, y + 1);
                for (int c = 0; c < 24; c += 8) {
                    salto = Math.max(salto, Math.abs(((p >> c) & 0xFF) - ((q >> c) & 0xFF)));
                    salto = Math.max(salto, Math.abs(((p >> c) & 0xFF) - ((r >> c) & 0xFF)));
                }
            }
        }
        return salto;
    }

    /**
     * El cristal se ve liso, como cristal: ni un panel, ni un boton, ni una carta sin cifra, ni la pagina llevan
     * motas. Entre dos puntos vecinos de su interior el color cambia, como mucho, lo que cambia un degradado suave.
     */
    @Test
    public void elCristalYLaPaginaSonLisosSinGrano() {
        float dp = 2.625f;
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            int w = Math.round(240 * dp), h = Math.round(120 * dp), margen = Math.round(26 * dp);
            int[] capas = {k.panel, k.panelVivo, k.cartaNeutra, k.relleno};
            for (int capa : capas) {
                JuegoCristal.Vidrio v = k.vidrio(20 * dp, capa, true);
                v.setBounds(0, 0, w, h);
                v.setState(new int[]{android.R.attr.state_enabled, android.R.attr.state_window_focused});
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                cv.drawColor(k.fondo | 0xFF000000);
                v.draw(cv);
                int salto = mayorSalto(b, margen);
                assertTrue(tema.id + ": el cristal " + Integer.toHexString(capa) + " tiene motas (salto de " + salto + " niveles entre vecinos)", salto <= 3);
            }
            // Una carta de cada color, sin nada escrito: su esmerilado es bruma y resplandor, no grano
            for (int capa : new int[]{k.azul, k.rojo, k.cartaNeutra}) {
                RectF r = new RectF(20, 20, 20 + 87 * dp, 20 + 126 * dp);
                Bitmap b = Bitmap.createBitmap(Math.round(r.right + 20), Math.round(r.bottom + 20), Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                cv.drawColor(k.fondo | 0xFF000000);
                k.lamina(cv, r, k.radioCarta(r), capa, false);
                int salto = mayorSalto(b, Math.round(20 + 12 * dp));
                assertTrue(tema.id + ": la carta " + Integer.toHexString(capa) + " tiene motas (salto de " + salto + ")", salto <= 4);
            }
            // Y la pagina
            android.graphics.drawable.Drawable f = k.fondoPagina();
            f.setBounds(0, 0, 540, 1200);
            Bitmap pagina = Bitmap.createBitmap(540, 1200, Bitmap.Config.ARGB_8888);
            f.draw(new Canvas(pagina));
            int salto = mayorSalto(pagina, 0);
            assertTrue(tema.id + ": la pagina tiene motas (salto de " + salto + ")", salto <= 3);
        }
    }

    // ------------------------------------------------------------------ a) lo que si se lee bajo el velo

    @Test
    public void loQueSiSeLeeBajoElVelo() throws Exception {
        PrintWriter w = salida("bien_legible_bajo_el_velo.txt");
        for (Themes.Theme tema : Themes.ALL) {
            // El rival sin plantarse (14) en el turno del jugador: su panel con velo, sus cartas sin el
            limpiar();
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE,
                    new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,6", false), new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "9,5", false)));
            JuegoMesa m = mesa(tema.id);
            float dp = abierta.get().getResources().getDisplayMetrics().density, sp = abierta.get().getResources().getDisplayMetrics().scaledDensity;
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            assertTrue(m.panel[EL].oscurecido() && !m.panel[EL].cerrado());
            double total = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[EL], m.panel[EL].rectContador())).contraste;
            double carta = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[EL], JuegoMedidasArnes.zonaCifra(m.panel[EL].rectHueco(0), true, dp))).contraste;
            // Juega una carta: las demas de la mano, apagadas
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(600);
            Bitmap b2 = JuegoVistaArnes.foto(abierta.get());
            double mano = 99;
            for (int i = 1; i < 4; i++) {
                assertTrue(m.cartas[i].apagada());
                mano = Math.min(mano, JuegoMedidasArnes.medir(b2, JuegoMedidasArnes.enPantalla(m.cartas[i], JuegoMedidasArnes.zonaCifra(new RectF(m.cartas[i].rectCarta()), true, dp))).contraste);
            }
            // El rival plantado: la marca "Plantado" en su pastilla
            limpiar();
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE,
                    new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,6", false), new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "1100", "9,8,p2,n1", true)));
            m = mesa(tema.id);
            b = JuegoVistaArnes.foto(abierta.get());
            double marca = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.zonaPastilla(m.panel[EL], dp, sp)).contraste;
            w.println(tema.id + ": total del rival sin plantar (tinta principal) bajo el velo " + f(total) + ":1; su carta neutra sin velo " + f(carta) + ":1; marca «Plantado» " + f(marca)
                    + ":1; cifra de la carta de mano apagada (control desactivado) " + f(mano) + ":1");
            assertTrue(tema.id + ": el total de quien no tiene el turno y no se ha plantado se lee: " + total, total >= 4.5);
            assertTrue(tema.id + ": la marca «Plantado» se lee: " + marca, marca >= 4.5);
            assertTrue(tema.id + ": la cifra de una carta de mano apagada se sigue distinguiendo: " + mano, mano >= 1.9);
        }
        w.close();
    }

    // ------------------------------------------------------------------ f) la cabecera de la principal y el buscador

    private static Object campo(MainActivity a, String nombre) {
        try {
            java.lang.reflect.Field c = MainActivity.class.getDeclaredField(nombre);
            c.setAccessible(true);
            return c.get(a);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private MainActivity principal(String cualificadores, float letra) {
        limpiar();
        RuntimeEnvironment.setQualifiers(cualificadores);
        RuntimeEnvironment.setFontScale(letra);
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, app.getPackageName() + "/.AurebeshIME");
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        return abierta.get();
    }

    @Test
    public void laCabeceraCompactaDejaSitioAlMarcadorYLaMarcaSoloEstaSiCabe() throws Exception {
        PrintWriter w = salida("bien_cabecera.txt");
        String[] pantallas = {"w320dp-h640dp-port-xhdpi", "w360dp-h740dp-port-420dpi", "w384dp-h800dp-port-420dpi", "w411dp-h914dp-port-420dpi", "w480dp-h900dp-port-420dpi",
                "w832dp-h750dp-land-420dpi", "w914dp-h411dp-land-420dpi", "w740dp-h360dp-land-420dpi", "w600dp-h960dp-port-xhdpi", "w700dp-h840dp-port-xhdpi"};
        String[] idiomas = {"es-rES", "en-rUS", "de-rDE"};
        int conMarca = 0, casos = 0;
        for (String idioma : idiomas) for (String pantalla : pantallas) for (float letra : new float[]{1f, 1.3f}) {
            MainActivity a = principal(idioma + "-" + pantalla, letra);
            String caso = idioma + " " + pantalla + " letra " + letra;
            float dp = a.getResources().getDisplayMetrics().density;
            ViewGroup compacta = (ViewGroup) campo(a, "compactHeader");
            assertTrue(caso + ": la cabecera compacta esta puesta", compacta.getParent() != null && compacta.getWidth() > 0);
            JuegoMarcador marcador = JuegoVistaArnes.paginador(a).marcador();
            assertEquals(View.VISIBLE, marcador.getVisibility());
            int[] suya = new int[2];
            marcador.getLocationInWindow(suya);
            RectF pastilla = marcador.rectPastilla();
            pastilla.offset(suya[0], suya[1]);
            pastilla.inset(-4 * dp, -4 * dp);
            TextView nombre = (TextView) compacta.getChildAt(0);
            Rect rn = JuegoMedidasArnes.enPantalla(nombre);
            float pide = nombre.getPaint().measureText(nombre.getText().toString());
            boolean cortado = nombre.getLayout().getEllipsisCount(0) > 0;
            // El unico corte: ingles, 320 dp, letra al 130 % (esta en JuegoLegibleTest: cabe por 3 dp y aun asi se corta)
            if (!(idioma.startsWith("en") && pantalla.startsWith("w320") && letra > 1f)) assertFalse(caso + ": el nombre sale entero", cortado);
            assertFalse(caso + ": el nombre no queda bajo el marcador", RectF.intersects(new RectF(rn), pastilla));
            String marca = "sin marca";
            if (compacta.getChildCount() > 1) {
                View m = compacta.getChildAt(1);
                Rect rm = JuegoMedidasArnes.enPantalla(m);
                assertTrue(caso + ": la marca en Aurebesh esta entera", rm.width() >= m.getLayoutParams().width && rm.right <= JuegoMedidasArnes.enPantalla(compacta).right - compacta.getPaddingRight() + 1);
                assertFalse(caso + ": y no queda bajo el marcador", RectF.intersects(new RectF(rm), pastilla));
                assertFalse(cortado);
                marca = "marca a " + f((pastilla.left - rm.right) / dp) + " dp del sitio del marcador";
                conMarca++;
            }
            casos++;
            w.println(caso + ": nombre " + f(pide / dp) + " dp" + (cortado ? " (CORTADO, en " + f(rn.width() / dp) + " dp)" : "") + ", " + marca);
        }
        w.println(casos + " casos; con marca " + conMarca);
        w.close();
        assertEquals(60, casos);
    }

    @Test
    public void elResultadoDelJuegoEnElBuscadorDiceLoQueEsYLlevaAlJuegoEnLosTresIdiomas() throws Exception {
        PrintWriter w = salida("bien_buscador.txt");
        for (String idioma : new String[]{"es-rES", "en-rUS", "de-rDE"}) {
            MainActivity a = principal(idioma + "-w411dp-h914dp-port-420dpi", 1f);
            JuegoPaginador pg = JuegoVistaArnes.paginador(a);
            EditText buscador = (EditText) campo(a, "searchField");
            for (String q : new String[]{a.getString(R.string.juego_nombre), "20", idioma.startsWith("es") ? "teclado" : idioma.startsWith("en") ? "keyboard" : "Tastatur"}) {
                buscador.setText(q);
                JuegoVistaArnes.pasar(400);
                JuegoVistaArnes.disponer(a);
                View juego = null, cambiar = null;
                for (View v : JuegoVistaArnes.todas((View) campo(a, "searchResults"))) {
                    if (!(v.getTag() instanceof SettingsSearch.Entry) || !JuegoVistaArnes.visible(v)) continue;
                    String id = ((SettingsSearch.Entry) v.getTag()).id;
                    if ("juego_nombre".equals(id)) juego = v;
                    if ("setup_done_change".equals(id)) cambiar = v;
                }
                if (cambiar != null) {
                    assertEquals("«Cambiar de teclado» sigue diciendo lo que hace", a.getString(R.string.setup_done_change) + ". " + a.getString(R.string.nav_result_action), cambiar.getContentDescription().toString());
                    w.println(idioma + " «" + q + "»: " + cambiar.getContentDescription());
                }
                if (q.equals("20") || q.equals(a.getString(R.string.juego_nombre))) {
                    assertNotNull(idioma + ": «" + q + "» encuentra el juego", juego);
                    assertEquals(a.getString(R.string.juego_nombre) + ". " + a.getString(R.string.juego_buscar), juego.getContentDescription().toString());
                    assertTrue("la descripcion se ve en la fila", JuegoVistaArnes.hayTexto(juego, a.getString(R.string.juego_buscar)));
                    w.println(idioma + " «" + q + "»: " + juego.getContentDescription());
                    juego.performClick();
                    JuegoVistaArnes.pasar(600);
                    assertEquals(JuegoPaginador.JUEGO, pg.pagina());
                    assertEquals(JuegoPantalla.VESTIBULO, pg.juego().pantalla());
                    assertEquals("", buscador.getText().toString());
                    a.onBackPressed();
                    JuegoVistaArnes.pasar(600);
                    assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
                }
            }
        }
        w.close();
    }

    // ------------------------------------------------------------------ g) la carta apagada lo dice en los tres idiomas

    @Test
    public void laCartaApagadaLoDiceEnLosTresIdiomasYDejaDeDecirloAlVolverElTurno() throws Exception {
        PrintWriter w = salida("bien_a11y.txt");
        String[] esperado = {"+5, ahora no se puede jugar", "+5, not playable right now", "+5, jetzt nicht spielbar"};
        String[] idiomas = {"es-rES", "en-rUS", "de-rDE"};
        for (int n = 0; n < idiomas.length; n++) {
            limpiar();
            RuntimeEnvironment.setQualifiers(idiomas[n] + "-w411dp-h914dp-port-420dpi");
            // El rival plantado: al terminar el turno, repite el jugador
            assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE,
                    new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,1", false), new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "9,8", true)));
            JuegoMesa m = mesa(Themes.DEFAULT.id);
            String nombre = m.cartas[3].getContentDescription().toString();
            assertFalse(m.cartas[3].apagada());
            m.cartas[0].performClick();
            JuegoVistaArnes.pasar(600);
            assertTrue(m.cartas[3].apagada());
            String dicho = m.cartas[3].getContentDescription().toString();
            assertEquals(app.getString(R.string.juego_a11y_apagada, nombre), dicho);
            assertTrue(idiomas[n] + ": «" + dicho + "» acaba como «" + esperado[n] + "»", dicho.endsWith(esperado[n].substring(4)) && dicho.startsWith(nombre));
            m.terminar.performClick();
            JuegoVistaArnes.hastaJugador(m);
            assertTrue(m.partida().esperaHumano() && !m.cartas[3].apagada());
            assertEquals("al volver el turno deja de decirlo", nombre, m.cartas[3].getContentDescription().toString());
            // Nada pulsable se queda sin nombre en la mesa con cartas apagadas
            for (View v : JuegoVistaArnes.todas(m)) {
                if (v.isClickable() && JuegoVistaArnes.visible(v)) {
                    CharSequence d = v.getContentDescription() != null ? v.getContentDescription() : v instanceof TextView ? ((TextView) v).getText() : null;
                    assertTrue("pulsable con nombre: " + v, d != null && d.length() > 0);
                }
            }
            w.println(idiomas[n] + ": «" + nombre + "» -> apagada «" + dicho + "» -> al volver el turno «" + m.cartas[3].getContentDescription() + "»");
        }
        w.close();
    }
}
