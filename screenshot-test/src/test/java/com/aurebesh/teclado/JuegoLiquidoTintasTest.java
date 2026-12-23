package com.aurebesh.teclado;

import android.app.Application;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;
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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Las tintas de aviso y de acento sobre el cristal de un panel, medidas donde de verdad se pintan: sobre el cristal
 * con su brillo, con el liquido en cualquier momento de su bucle y sin el (cuando ninguna mancha pasa por debajo).
 *
 * <ul>
 * <li>El contador y la marca de quien pasa de 20 ("Mas de 20", un aro con el aviso escrito; "Se paso", rellena del
 * color de aviso) y la marca rellena del acento ("Plantado", "Gana") se leen a 4,5:1 en los ocho temas, con la vara
 * de la casa ({@link JuegoMedidasArnes#medir}), en un telefono en vertical y en un plegable desplegado (alli el panel
 * es mas ancho y lo escrito cae en lo mas vivo del brillo).</li>
 * <li>No vale "no empeora con el liquido": el suelo es absoluto.</li>
 * <li>Pulsado, el rotulo de los dos botones de la mesa se sigue leyendo: la onda de pulsacion va bajo el rotulo y,
 * con toda su opacidad, no lo baja de 4,5:1 en ninguna fase del liquido (y se sigue viendo).</li>
 * <li>Con un acento rojo, el segundo tono del liquido del boton principal gira hacia el vino, no hacia el pardo.</li>
 * <li>La carta doble: el blanco de su cifra y de su cifra de ayuda se lee a 4,5:1 en todo su fundido, del azul al
 * rojo, con el liquido en cualquier fase, y su color se recorta 3:1 de la pagina.</li>
 * <li>El brillo de la pista no cambia nada de lo escrito: ni en su carta ni fuera de ella.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLiquidoTintasTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int FASES = 8;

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

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String mesa, boolean plantado, int ganadas) {
        JuegoMedidasArnes.Lado l = new JuegoMedidasArnes.Lado(mano, usada, mesa, plantado);
        l.ganadas = ganadas;
        return l;
    }

    /** Abre la mesa con la partida que se haya dejado guardada, en ese tema y con la cifra de ayuda encendida. */
    private JuegoMesa mesa(String tema) {
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        JuegoVistaArnes.pasar(600);                      // el bote con el que entra la marca
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    private static void fase(JuegoCristal.Liquido l, double ms) throws Exception {
        Field f = JuegoCristal.Liquido.class.getDeclaredField("fase");
        f.setAccessible(true);
        f.setDouble(l, ms);
    }

    /**
     * Los cuatro estados en que el aviso o el acento se escriben en un panel. Devuelve, por jugador, el tipo de
     * marca que debe llevar.
     */
    private int[] preparar(int estado) {
        limpiar();
        JuegoMedidasArnes.Lado h, r;
        int fase = JuegoPartida.FASE_DECIDIR, ultima = JuegoPartida.NADIE;
        int[] marcas;
        switch (estado) {
            case 0:                                      // el jugador, con 24 y el turno: aun puede salvarse
                h = lado("p3,n2,d4,p5", "0000", "10,9,5", false, 0);
                r = lado("p2,n1,p1,p4", "0000", "9,8", false, 0);
                marcas = new int[]{JuegoTablero.SOBRE, JuegoTablero.SIN_MARCA};
                break;
            case 1:                                      // fin de ronda: el jugador se paso con 24 y gana el rival
                h = lado("p3,n2,d4,p5", "0000", "10,9,5", false, 0);
                r = lado("p2,n1,p1,p4", "0000", "9,8", false, 1);
                fase = JuegoPartida.FASE_RONDA;
                ultima = EL;
                marcas = new int[]{JuegoTablero.PASADO, JuegoTablero.GANA};
                break;
            case 2:                                      // el rival plantado con 18 y el turno del jugador
                h = lado("p3,n2,d4,p5", "0000", "7,6", false, 0);
                r = lado("p2,n1,p1,p4", "1100", "9,8,p2,n1", true, 0);
                marcas = new int[]{JuegoTablero.SIN_MARCA, JuegoTablero.PLANTADO};
                break;
            default:                                     // fin de ronda: el jugador, plantado con 19, gana; el rival se paso
                h = lado("p3,n2,d4,p5", "0000", "10,9", true, 1);
                r = lado("p2,n1,p1,p4", "0000", "10,9,5", false, 0);
                fase = JuegoPartida.FASE_RONDA;
                ultima = H;
                marcas = new int[]{JuegoTablero.GANA, JuegoTablero.PASADO};
                break;
        }
        assertNotNull("el estado " + estado + " es una partida posible", JuegoMedidasArnes.estado(app, 25, fase, H, false, 1, ultima, h, r));
        return marcas;
    }

    private static final String[] ESTADOS = {"mas de 20 con el turno", "se paso y gana el rival", "rival plantado", "gana plantado y el rival se paso"};

    /** Mide, en los ocho temas y los cuatro estados, el contador y la marca de cada panel; devuelve lo que baja de 4,5:1. */
    private List<String> medirTodo(String donde) throws Exception {
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            for (int estado = 0; estado < ESTADOS.length; estado++) {
                int[] marcas = preparar(estado);
                JuegoMesa m = mesa(tema.id);
                float dp = abierta.get().getResources().getDisplayMetrics().density, sp = abierta.get().getResources().getDisplayMetrics().scaledDensity;
                Rect[] z = new Rect[4];
                for (int j = 0; j < 2; j++) {
                    JuegoTablero t = m.panel[j == 0 ? H : EL];
                    assertEquals(tema.id + ", " + ESTADOS[estado] + ": la marca del panel " + j, marcas[j], t.marcaTipo());
                    z[j * 2] = JuegoMedidasArnes.enPantalla(t, t.rectContador());
                    z[j * 2 + 1] = t.marcaTipo() == JuegoTablero.SIN_MARCA ? null : JuegoMedidasArnes.zonaPastilla(t, dp, sp);
                }
                boolean conLiquido = m.panel[H].liquido() != null;
                double[] min = {99, 99, 99, 99}, liso = {99, 99, 99, 99};
                // Con el liquido en varias fases y, lo ultimo, sin el: lo que queda cuando ninguna mancha pasa por debajo
                for (int i = 0; i <= (conLiquido ? FASES : 0); i++) {
                    boolean sin = i == (conLiquido ? FASES : 0);
                    if (conLiquido && !sin) {
                        fase(m.panel[H].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                        fase(m.panel[EL].liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / FASES);
                    } else if (conLiquido) {
                        ((JuegoCristal.Vidrio) m.panel[H].getBackground()).liquido(null);
                        ((JuegoCristal.Vidrio) m.panel[EL].getBackground()).liquido(null);
                    }
                    m.panel[H].invalidate();
                    m.panel[EL].invalidate();
                    Bitmap b = JuegoVistaArnes.foto(abierta.get());
                    for (int q = 0; q < 4; q++) {
                        if (z[q] == null) continue;
                        double c = JuegoMedidasArnes.medir(b, z[q]).contraste;
                        if (sin) liso[q] = c;
                        min[q] = Math.min(min[q], c);
                    }
                }
                String[] que = {"contador del jugador", "marca del jugador «" + m.panel[H].marca() + "»", "contador del rival", "marca del rival «" + m.panel[EL].marca() + "»"};
                for (int q = 0; q < 4; q++) {
                    if (z[q] == null) continue;
                    informe.append(String.format(Locale.ROOT, "MEDIDA tintas %-9s %-10s %-34s %-34s peor %.2f:1 (sin liquido %.2f)%n", donde, tema.id, ESTADOS[estado], que[q], min[q], liso[q]));
                    if (min[q] < 4.5) fallos.add(String.format(Locale.ROOT, "%s, %s, %s: %.2f:1 (sin liquido %.2f)", tema.id, ESTADOS[estado], que[q], min[q], liso[q]));
                }
            }
        }
        System.out.print(informe);
        return fallos;
    }

    @Test
    public void elContadorYLaMarcaDeQuienSePasaYLaMarcaDelAcentoSeLeenSobreElCristalConSuBrillo() throws Exception {
        List<String> fallos = medirTodo("telefono");
        assertTrue("en un telefono en vertical, algo escrito en un panel baja de 4,5:1 sobre el cristal con su brillo (" + fallos.size() + "):\n  "
                + String.join("\n  ", fallos), fallos.isEmpty());
    }

    /** En el plegable desplegado el panel es mucho mas ancho: el contador y la marca caen mas cerca de la esquina del brillo. */
    @Test
    @Config(sdk = 35, qualifiers = "es-rES-w750dp-h832dp-xhdpi")
    public void tambienEnElPlegableDesplegadoDondeElPanelEsMasAncho() throws Exception {
        List<String> fallos = medirTodo("plegable");
        assertTrue("en el plegable desplegado, algo escrito en un panel baja de 4,5:1 sobre el cristal con su brillo (" + fallos.size() + "):\n  "
                + String.join("\n  ", fallos), fallos.isEmpty());
    }

    // ================================================================== pulsado: la onda bajo el rotulo

    private static Object campo(Object de, Class<?> clase, String nombre) throws Exception {
        Field f = clase.getDeclaredField(nombre);
        f.setAccessible(true);
        return f.get(de);
    }

    /** El color de la onda de pulsacion que lleva de verdad el fondo de esa vista. */
    private static int onda(View v) throws Exception {
        Drawable fondo = v.getBackground();
        assertTrue("el fondo es la onda de pulsacion", fondo instanceof RippleDrawable);
        Object estado = campo(fondo, RippleDrawable.class, "mState");
        return ((ColorStateList) campo(estado, estado.getClass(), "mColor")).getDefaultColor();
    }

    /**
     * El boton como queda pulsado, compuesto a mano (en el lienzo de las pruebas la onda no se pinta): sobre la
     * pagina que tiene debajo, su cristal con su liquido, la onda con toda su opacidad recortada a la forma del
     * cristal (0 = sin pulsar) y, encima, el rotulo.
     */
    private static Bitmap pulsado(Button b, JuegoCristal.Vidrio cristal, Bitmap pagina, int onda, float radio) throws Exception {
        Rect en = JuegoMedidasArnes.enPantalla(b);
        Bitmap out = Bitmap.createBitmap(pagina, en.left, en.top, en.width(), en.height()).copy(Bitmap.Config.ARGB_8888, true);
        Canvas cv = new Canvas(out);
        cristal.draw(cv);
        if (onda != 0) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(onda);
            cv.drawRoundRect(new RectF(0, 0, en.width(), en.height() - cristal.sombraPx()), radio, radio, p);
        }
        Method rotulo = TextView.class.getDeclaredMethod("onDraw", Canvas.class);
        rotulo.setAccessible(true);
        rotulo.invoke(b, cv);
        return out;
    }

    /**
     * La onda de pulsacion se pinta sobre el cristal y su liquido, debajo del rotulo. Con el color "pulsado" del tema
     * tal cual, el rotulo de "Terminar turno" bajaba a 2,4-3,5:1 mientras se pulsaba en Estelar, Noche y Datapad.
     * Medido con la vara de la casa sobre el boton pulsado, con la onda a toda su opacidad, en 16 fases del liquido.
     */
    @Test
    public void pulsadoElRotuloDeLosBotonesDeLaMesaSeSigueLeyendo() throws Exception {
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        int fases = 16;
        for (Themes.Theme tema : Themes.ALL) {
            limpiar();
            Prefs.get(app).edit().putString(Prefs.THEME, tema.id).putString(Prefs.HINT_MODE, "on").apply();
            JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
            abierta = Robolectric.buildActivity(MainActivity.class).setup();
            JuegoVistaArnes.disponer(abierta.get());
            JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
            juego.continuar.performClick();
            JuegoVistaArnes.disponer(abierta.get());
            JuegoVistaArnes.hastaJugador(juego.mesa);
            JuegoMesa m = juego.mesa;
            assertTrue(m.plantar.isEnabled() && m.terminar.isEnabled());
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            Button[] boton = {m.plantar, m.terminar};
            // La pagina que los botones tienen debajo: la captura sin ellos
            for (Button b : boton) b.setAlpha(0f);
            Bitmap pagina = JuegoVistaArnes.foto(abierta.get());
            for (Button b : boton) b.setAlpha(1f);
            for (int n = 0; n < 2; n++) {
                Button b = boton[n];
                JuegoCristal.Vidrio cristal = m.cristalBoton[n];
                assertFalse(cristal.apagado());
                int onda = onda(b);
                float ancho = b.getPaint().measureText(b.getText().toString());
                float mx = Math.max(4 * dp, (b.getWidth() - ancho) / 2f - 6 * dp);
                float alto = b.getLineHeight() + 8 * dp;
                float my = Math.max(4 * dp, (b.getHeight() - cristal.sombraPx() - alto) / 2f);
                Rect zona = new Rect(Math.round(mx), Math.round(my), b.getWidth() - Math.round(mx), b.getHeight() - cristal.sombraPx() - Math.round(my));
                double sin = 99, con = 99, seVe = 99;
                for (int i = 0; i < (cristal.liquido() == null ? 1 : fases); i++) {
                    if (cristal.liquido() != null) fase(cristal.liquido(), i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                    Bitmap suelto = pulsado(b, cristal, pagina, 0, 16 * dp), apretado = pulsado(b, cristal, pagina, onda, 16 * dp);
                    JuegoMedidasArnes.Medida a = JuegoMedidasArnes.medir(suelto, zona), z = JuegoMedidasArnes.medir(apretado, zona);
                    sin = Math.min(sin, a.contraste);
                    con = Math.min(con, z.contraste);
                    // Que la onda se siga viendo: lo que cambia el cristal bajo el rotulo al pulsar
                    seVe = Math.min(seVe, JuegoMedidasArnes.razon(JuegoMedidasArnes.lum(a.fondo), JuegoMedidasArnes.lum(z.fondo)));
                    // Para mirarlo: el boton principal suelto y pulsado, uno sobre otro
                    if (i == 0 && n == 1 && System.getProperty("fotos.dir") != null) {
                        Bitmap par = Bitmap.createBitmap(suelto.getWidth(), suelto.getHeight() * 2, Bitmap.Config.ARGB_8888);
                        Canvas cv = new Canvas(par);
                        cv.drawBitmap(suelto, 0f, 0f, null);
                        cv.drawBitmap(apretado, 0f, suelto.getHeight(), null);
                        JuegoVistaArnes.guardar(par, "rev_pulsado_" + tema.id + ".png");
                    }
                }
                String que = tema.id + ", " + (n == 0 ? "Plantarse" : "Terminar turno");
                informe.append(String.format(Locale.ROOT, "MEDIDA pulsado %-26s onda %08X: sin pulsar %.2f:1, pulsado %.2f:1; el cristal cambia %.2f:1%n", que, onda, sin, con, seVe));
                if (con < 4.5 && con < sin - 0.02) fallos.add(String.format(Locale.ROOT, "%s: pulsado %.2f:1 (sin pulsar %.2f)", que, con, sin));
                // La del boton principal, que es la que se elige mirando al rotulo, tiene que seguir notandose
                if (n == 1 && seVe < 1.15) fallos.add(String.format(Locale.ROOT, "%s: la onda apenas se ve (el cristal cambia %.2f:1)", que, seVe));
            }
        }
        System.out.print(informe);
        assertTrue("pulsado, el rotulo de un boton de la mesa baja de 4,5:1 o la onda deja de verse (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    // ================================================================== el segundo tono del boton principal

    private static float tinte(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        return hsv[0];
    }

    /**
     * El segundo tono del liquido de "Terminar turno" es el acento mas hondo con el tinte algo girado. Con un acento
     * rojo (Imperial, Templo Sith), girado hacia el naranja salia pardo y sobre el boton rojo se veia como una
     * mancha: gira hacia el vino, como el de las cartas que restan. Los demas acentos giran como siempre.
     */
    @Test
    public void conUnAcentoRojoElSegundoTonoDelBotonPrincipalGiraHaciaElVino() throws Exception {
        float dp = 2.625f;
        int rojos = 0;
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            if (k.contraste) continue;
            float base = tinte(k.relleno);
            float giro = ((tinte(k.botonLiquido2) - base + 540f) % 360f) - 180f;
            float giroUno = ((tinte(k.botonLiquido1) - base + 540f) % 360f) - 180f;
            assertTrue(tema.id + ": el primer tono es del color del acento (gira " + giroUno + ")", Math.abs(giroUno) < 3f);
            if (base < 345f && base > 15f) {
                assertTrue(tema.id + ": su acento no es rojo y el segundo tono gira como siempre (" + giro + ")", giro > 8f && giro < 30f);
                continue;
            }
            rojos++;
            assertTrue(tema.id + ": con el acento rojo el segundo tono gira hacia el vino, no hacia el pardo (gira " + giro + ")", giro < -8f && giro > -30f);
            int dos = k.botonLiquido2;
            assertTrue(tema.id + ": es un rojo vino, con mas azul que verde: " + Integer.toHexString(dos), Color.blue(dos) > Color.green(dos) && Color.red(dos) > Color.blue(dos) + 20);
            // Sobre los pixeles: el boton con su liquido, en 16 fases, no ensena ningun punto pardo (mas verde que azul)
            int w = Math.round(246 * dp), h = Math.round(67 * dp), margen = Math.round(6 * dp);
            JuegoCristal.Liquido l = k.liquidoBoton(true, 1);
            assertNotNull(l);
            int pardo = 0, vino = 0;
            for (int i = 0; i < 16; i++) {
                fase(l, i * (double) JuegoCristal.Liquido.BUCLE_MS / 16);
                JuegoCristal.Vidrio v = k.vidrio(16 * dp, k.relleno, true);
                v.liquido(l);
                v.setBounds(0, 0, w, h);
                v.setState(new int[]{android.R.attr.state_enabled});
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                cv.drawColor(k.fondo | 0xFF000000);
                v.draw(cv);
                for (int y = margen; y < h - v.sombraPx() - margen; y++) for (int x = margen; x < w - margen; x++) {
                    int p = b.getPixel(x, y);
                    pardo = Math.max(pardo, Color.green(p) - Color.blue(p));
                    vino = Math.max(vino, Color.blue(p) - Color.green(p));
                }
            }
            System.out.println(String.format(Locale.ROOT, "MEDIDA segundo tono %-9s tonos %08X %08X; en el boton, lo mas pardo (verde - azul) %d, lo mas vino (azul - verde) %d", tema.id, k.botonLiquido1, dos, pardo, vino));
            assertTrue(tema.id + ": en el boton hay puntos pardos (el verde pasa al azul en " + pardo + ")", pardo <= 6);
            assertTrue(tema.id + ": y el segundo tono se ve (el azul pasa al verde en " + vino + ")", vino >= 12);
        }
        assertEquals("los temas de acento rojo: Imperial y Templo Sith", 2, rojos);
    }

    // ================================================================== la carta doble

    private static Bitmap doble(JuegoCristal k, int base, RectF r, JuegoCristal.Liquido l, String signo, String cifras, boolean encima) {
        Bitmap b = Bitmap.createBitmap(Math.round(r.right + r.left), Math.round(r.bottom + r.top), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(base);
        k.cartaFondo(cv, r, JuegoCarta.DOBLE, true);
        if (l != null) k.cartaLiquido(cv, r, JuegoCarta.DOBLE, l);
        if (encima) k.cartaEncima(cv, r, JuegoCarta.DOBLE, signo, cifras, true, false, 0);
        return b;
    }

    /**
     * La carta doble pasa del azul al rojo en un fundido y lleva un solo liquido. El blanco de su cifra y el de su
     * cifra de ayuda, contra lo que tienen EXACTAMENTE debajo (la carta pintada con el rotulo y sin el), punto a
     * punto (media de 3 x 3 px): 4,5:1 en todo el fundido, en 16 fases del liquido y sin el, en tres tamanos, sobre
     * cada color de la pagina. Y su color, en cada punto del fundido, se recorta 3:1 de la pagina.
     */
    @Test
    public void elBlancoDeLaDobleSeLeeEnTodoSuFundidoYSuColorSeRecortaDeLaPagina() throws Exception {
        float dp = 2.625f;
        float[][] tam = {{64, 90}, {88, 123}, {120, 168}};
        String[] valores = {"4", "6", "1"};
        List<String> fallos = new ArrayList<>();
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            double blanco = JuegoMedidasArnes.lum(k.sobreTinte);
            double peorCifra = 99, peorAyuda = 99, mediaCifra = 99, mediaAyuda = 99, pagina = 99;
            for (int nt = 0; nt < tam.length; nt++) {
                RectF r = new RectF(8, 8, 8 + tam[nt][0] * dp, 8 + tam[nt][1] * dp);
                JuegoCristal.Liquido l = k.liquidoCarta(JuegoCarta.DOBLE, nt);
                assertEquals(tema.id + ": lleva liquido salvo en alto contraste", !k.contraste, l != null);
                for (int base : k.malla) {
                    int fases = l == null ? 0 : 16;
                    for (int i = 0; i <= fases; i++) {
                        JuegoCristal.Liquido usa = i == fases ? null : l;
                        if (usa != null) fase(usa, i * (double) JuegoCristal.Liquido.BUCLE_MS / fases);
                        Bitmap con = doble(k, base, r, usa, "\u00b1", valores[nt], true), sin = doble(k, base, r, usa, "", "", true);
                        int w = con.getWidth(), h = con.getHeight();
                        int[] a = new int[w * h], b = new int[w * h];
                        con.getPixels(a, 0, w, 0, 0, w, h);
                        sin.getPixels(b, 0, w, 0, 0, w, h);
                        float corte = r.top + r.height() * 0.66f;       // por debajo va la cifra de ayuda
                        double[] suma = new double[2];
                        int[] n = new int[2];
                        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
                            int p = y * w + x;
                            if (a[p] == b[p]) continue;
                            double media = 0;
                            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) media += JuegoMedidasArnes.lum(b[p + dy * w + dx]);
                            double c = JuegoMedidasArnes.razon(blanco, media / 9);
                            int z = y >= corte ? 1 : 0;
                            suma[z] += JuegoMedidasArnes.lum(b[p]);
                            n[z]++;
                            if (z == 0) peorCifra = Math.min(peorCifra, c);
                            else peorAyuda = Math.min(peorAyuda, c);
                        }
                        assertTrue(tema.id + ": la cifra y su ayuda se pintan", n[0] > 50 && n[1] > 10);
                        mediaCifra = Math.min(mediaCifra, JuegoMedidasArnes.razon(blanco, suma[0] / n[0]));
                        mediaAyuda = Math.min(mediaAyuda, JuegoMedidasArnes.razon(blanco, suma[1] / n[1]));
                        if (usa != null || k.contraste) continue;
                        // Su color, sin nada encima, contra la pagina: en cada punto del fundido, por dentro del borde
                        Bitmap color = doble(k, base, r, null, "", "", false);
                        double lp = JuegoMedidasArnes.lum(base);
                        float m = k.radioCarta(r) * 0.4f + 2;
                        int[] c = new int[w * h];
                        color.getPixels(c, 0, w, 0, 0, w, h);
                        for (int y = Math.round(r.top + m); y < r.bottom - m; y++) for (int x = Math.round(r.left + m); x < r.right - m; x++) {
                            pagina = Math.min(pagina, JuegoMedidasArnes.razon(JuegoMedidasArnes.lum(c[y * w + x]), lp));
                        }
                    }
                }
            }
            informe.append(String.format(Locale.ROOT, "MEDIDA doble %-10s cifra: peor punto %.2f:1, media %.2f:1 | ayuda: peor punto %.2f:1, media %.2f:1 | su color contra la pagina %s%n",
                    tema.id, peorCifra, mediaCifra, peorAyuda, mediaAyuda, k.contraste ? "(partida en dos: no hay fundido)" : String.format(Locale.ROOT, "%.2f:1", pagina)));
            if (mediaCifra < 4.5 || mediaAyuda < 4.5) fallos.add(String.format(Locale.ROOT, "%s: cifra %.2f:1, ayuda %.2f:1", tema.id, mediaCifra, mediaAyuda));
            // En alto contraste la carta va partida en dos con su diagonal marcada en blanco, que cruza bajo la cifra: alli no se mide punto a punto
            if (!k.contraste && (peorCifra < 4.5 || peorAyuda < 4.5)) fallos.add(String.format(Locale.ROOT, "%s: en algun punto del fundido, cifra %.2f:1, ayuda %.2f:1", tema.id, peorCifra, peorAyuda));
            if (!k.contraste && pagina < 3.0) fallos.add(String.format(Locale.ROOT, "%s: algun punto del fundido no se recorta de la pagina: %.2f:1", tema.id, pagina));
        }
        System.out.print(informe);
        assertTrue("la carta doble (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    // ================================================================== el brillo de la pista

    /**
     * La pista es un brillo en el borde de la carta. En los ocho temas, en la mesa: en reposo y en lo mas alto de su
     * destello, todo lo que cambia en la pantalla cae en la franja del borde de esa carta. Nada escrito cambia: ni
     * su cifra ni su cifra de ayuda, ni las cartas vecinas, ni los botones, ni lo que hay bajo la carta en la hoja
     * de signo de una doble.
     */
    @Test
    public void elBrilloDeLaPistaNoCambiaNadaEscritoEnNingunTema() throws Exception {
        Field destello = JuegoCartaView.class.getDeclaredField("destello");
        destello.setAccessible(true);
        for (Themes.Theme tema : Themes.ALL) {
            for (int caso = 0; caso < 2; caso++) {
                limpiar();
                // Con 17, la pista marca el +3; con 16, la doble de 4 (y, en su hoja de signo, la que suma)
                JuegoMedidasArnes.Lado h = lado("p3,n2,d4,p5", "0000", caso == 0 ? "7,4,6" : "9,7", false, 0), r = lado("p2,n1,p1,p4", "0000", "9", false, 0);
                assertNotNull(JuegoMedidasArnes.estado(app, 25, JuegoPartida.FASE_DECIDIR, H, false, 1, JuegoPartida.NADIE, h, r));
                JuegoMesa m = mesa(tema.id);
                JuegoCartaView carta = m.cartas[caso == 0 ? 0 : 2];
                assertTrue(carta.senalada());
                if (caso == 1) {
                    carta.performClick();
                    JuegoVistaArnes.idle();
                    assertEquals(View.VISIBLE, m.signo.getVisibility());
                    carta = m.signoMasCarta;
                    assertTrue(carta.senalada());
                }
                m.parar();                               // el liquido quieto: lo unico que cambia es el brillo
                JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
                assertFalse(carta.destellando());
                float dp = abierta.get().getResources().getDisplayMetrics().density;
                Bitmap reposo = JuegoVistaArnes.foto(abierta.get());
                destello.setFloat(carta, 1f);
                carta.invalidate();
                Bitmap enDestello = JuegoVistaArnes.foto(abierta.get());
                destello.setFloat(carta, 0f);
                carta.senalar(false);
                Bitmap sin = JuegoVistaArnes.foto(abierta.get());

                Rect vista = JuegoMedidasArnes.enPantalla(carta);
                RectF rc = new RectF(carta.rectCarta());
                float mete = m.k().anchoBrillo(rc.width()) + 3f + 0.3f * m.k().radioCarta(rc);
                RectF dentro = new RectF(rc);
                dentro.inset(mete, mete);
                Rect interior = JuegoMedidasArnes.enPantalla(carta, dentro);
                Rect cifra = JuegoMedidasArnes.enPantalla(carta, JuegoMedidasArnes.zonaCifra(rc, true, dp)), ayuda = JuegoMedidasArnes.enPantalla(carta, JuegoMedidasArnes.zonaAyuda(rc, dp));
                int cambian = 0, fuera = 0, adentro = 0, escrito = 0;
                int ancho = sin.getWidth(), altura = sin.getHeight();
                int[] pSin = new int[ancho * altura], pReposo = new int[ancho * altura], pDestello = new int[ancho * altura];
                sin.getPixels(pSin, 0, ancho, 0, 0, ancho, altura);
                reposo.getPixels(pReposo, 0, ancho, 0, 0, ancho, altura);
                enDestello.getPixels(pDestello, 0, ancho, 0, 0, ancho, altura);
                for (int y = 0; y < altura; y++) for (int x = 0; x < ancho; x++) {
                    int p = pSin[y * ancho + x];
                    if (p == pReposo[y * ancho + x] && p == pDestello[y * ancho + x]) continue;
                    cambian++;
                    if (!vista.contains(x, y)) fuera++;
                    else if (interior.contains(x, y)) adentro++;
                    if (cifra.contains(x, y) || ayuda.contains(x, y)) escrito++;
                }
                String donde = tema.id + (caso == 0 ? ", carta de mano" : ", hoja de signo");
                assertTrue(donde + ": el brillo se ve (" + cambian + " px)", cambian > 2 * (rc.width() + rc.height()));
                assertEquals(donde + ": fuera de la vista de la carta no cambia ni un punto (las vecinas, los botones, lo escrito debajo)", 0, fuera);
                assertEquals(donde + ": por dentro de la franja del borde, tampoco", 0, adentro);
                assertEquals(donde + ": ni bajo su cifra ni bajo su cifra de ayuda", 0, escrito);
            }
        }
    }
}
