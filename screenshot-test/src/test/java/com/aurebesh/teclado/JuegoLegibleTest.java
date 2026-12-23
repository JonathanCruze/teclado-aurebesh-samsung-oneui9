package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.provider.Settings;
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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Lo que tiene que seguir leyendose con el esmerilado, el halo y el velo de oscurecimiento, y que el estado no
 * mienta. Las medidas de contraste se hacen sobre los pixeles pintados (la tinta contra lo que tiene debajo), en
 * los ocho temas. Las demas medidas viven en {@link JuegoMedidasTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoLegibleTest {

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

    /** Abre la mesa con la partida que se haya dejado guardada, en ese tema y con la cifra de ayuda encendida. */
    private JuegoMesa mesa(String tema) {
        MainActivity a = abrir(tema);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        return juego.mesa;
    }

    private static JuegoMedidasArnes.Lado lado(String mano, String usada, String mesa, boolean plantado) {
        return new JuegoMedidasArnes.Lado(mano, usada, mesa, plantado);
    }

    private void estado(int fase, int turno, int ultima, JuegoMedidasArnes.Lado h, JuegoMedidasArnes.Lado r) {
        limpiar();
        assertTrue("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25, fase, turno, false, 1, ultima, h, r) != null);
    }

    /** El rival plantado con 18 (9, 8, +2 y −1 en su fila) y el turno del jugador, que lleva 7 y 6. */
    private JuegoMesa rivalPlantado(String tema) {
        estado(JuegoPartida.FASE_DECIDIR, H, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "7,6", false), lado("p2,n1,p1,p4", "1100", "9,8,p2,n1", true));
        return mesa(tema);
    }

    private static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    private static void sinFallos(String que, List<String> fallos) {
        assertTrue(que + " (" + fallos.size() + "):\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    // ================================================================== ALTA

    /**
     * ALTA. Con mas de 20 pero con una carta de mano que aun salva (la marca dice "Mas de 20" y el turno es del
     * jugador), el panel se da por "cerrado" y SUS cartas de la fila se pintan con el velo: justo cuando tiene que
     * mirarlas para decidir que carta juega. cerrado() se guia por el tipo de la marca (PASADO vale tambien para
     * "mas de 20, aun puedes salvarte"), no por lo que el jugador puede hacer.
     */
    @Test
    public void pasadoDeVeinteConCartaParaSalvarseSusCartasNoSeOscurecen() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            // De referencia, la misma primera carta (un 7) con 13 en la mesa: sin velo
            estado(JuegoPartida.FASE_DECIDIR, H, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "7,6", false), lado("p2,n1,p1,p4", "0000", "9,8", false));
            JuegoMesa m = mesa(tema.id);
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            assertFalse(m.panel[H].cerrado());
            double sinVelo = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(abierta.get()), JuegoMedidasArnes.enPantalla(m.panel[H], JuegoMedidasArnes.zonaCifra(m.panel[H].rectHueco(0), true, dp))).contraste;
            // Y con 22 y una −2 en la mano: sigue siendo su turno y puede salvarse
            estado(JuegoPartida.FASE_DECIDIR, H, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "7,6,9", false), lado("p2,n1,p1,p4", "0000", "9,8", false));
            m = mesa(tema.id);
            assertTrue("es el turno del jugador, con 22 y una −2 en la mano", m.partida().esperaHumano() && m.partida().total(H) == 22 && m.panel[H].activo() && m.partida().puedeJugarCarta(1));
            double carta = JuegoMedidasArnes.medir(JuegoVistaArnes.foto(abierta.get()), JuegoMedidasArnes.enPantalla(m.panel[H], JuegoMedidasArnes.zonaCifra(m.panel[H].rectHueco(0), true, dp))).contraste;
            if (m.panel[H].cerrado() || carta < 0.9 * sinVelo) {
                fallos.add(tema.id + ": cerrado()=" + m.panel[H].cerrado() + " con el turno y una carta que salva; su 7 de la fila baja de " + f(sinVelo) + ":1 a " + f(carta) + ":1");
            }
        }
        sinFallos("con mas de 20 pero aun salvable, el jugador con el turno no esta cerrado ni sus cartas llevan velo", fallos);
    }

    /**
     * ALTA. Las cartas de la fila de quien se planto llevan el velo ENCIMA de la cifra (se oscurecen el fondo y la
     * tinta a la vez), y el contraste de lo que el jugador tiene que leer para decidir baja de 4,5:1 en los ocho
     * temas; en el de alto contraste, a 2,6:1.
     */
    @Test
    public void lasCartasDeQuienSePlantoSeLeenBajoElVelo() {
        List<String> fallos = new ArrayList<>();
        String[] cual = {"9 (neutra)", "8 (neutra)", "+2 (azul)", "−1 (roja)"};
        for (Themes.Theme tema : Themes.ALL) {
            JuegoMesa m = rivalPlantado(tema.id);
            assertTrue(m.panel[EL].oscurecido() && m.panel[EL].cerrado() && m.partida().esperaHumano());
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            for (int i = 0; i < 4; i++) {
                RectF r = m.panel[EL].rectHueco(i);
                JuegoMedidasArnes.Medida cifra = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[EL], JuegoMedidasArnes.zonaCifra(r, true, dp)));
                JuegoMedidasArnes.Medida ayuda = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[EL], JuegoMedidasArnes.zonaAyuda(r, dp)));
                if (cifra.contraste < 4.5 || ayuda.contraste < 4.5) {
                    fallos.add(tema.id + ", carta " + cual[i] + ": cifra " + f(cifra.contraste) + ":1, cifra normal de ayuda " + f(ayuda.contraste) + ":1");
                }
            }
        }
        sinFallos("las cartas del rival plantado se leen a 4,5:1 bajo el velo", fallos);
    }

    /**
     * ALTA. El total de quien se planto va en el color de acento, que solo se corrigio contra el panel SIN velo:
     * sobre el panel oscurecido de un tema claro baja de 4,5:1 (Santuario 3,8; Arena 4,47). Es el numero que el
     * jugador mira para decidir si se planta.
     */
    @Test
    public void elTotalDeQuienSePlantoSeLeeEnElPanelOscurecido() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoMesa m = rivalPlantado(tema.id);
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            JuegoMedidasArnes.Medida total = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[EL], m.panel[EL].rectContador()));
            if (total.contraste < 4.5) fallos.add(tema.id + ": el total del rival plantado, " + total);
        }
        sinFallos("el total del rival plantado se lee a 4,5:1 en su panel oscurecido", fallos);
    }

    // ================================================================== MEDIA

    /**
     * MEDIA. En el panel oscurecido de los temas claros tampoco llegan a 4,5:1 el total y el aviso de quien se
     * paso (tinta de aviso: "Te pasaste") ni el nombre del jugador (tinta secundaria): las tres tintas estan
     * corregidas contra el panel sin velo.
     */
    @Test
    public void elAvisoDePasadoYElNombreSeLeenEnElPanelOscurecido() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            // Fin de ronda: el jugador se paso con 24 y el rival gana
            JuegoMedidasArnes.Lado rival = lado("p2,n1,p1,p4", "0000", "9,8", false);
            rival.ganadas = 1;
            estado(JuegoPartida.FASE_RONDA, H, EL, lado("p3,n2,d4,p5", "0000", "10,9,5", false), rival);
            JuegoMesa m = mesa(tema.id);
            assertTrue(m.cartelVisible() && m.panel[H].oscurecido() && m.panel[H].marcaTipo() == JuegoTablero.PASADO);
            float dp = abierta.get().getResources().getDisplayMetrics().density, sp = abierta.get().getResources().getDisplayMetrics().scaledDensity;
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            JuegoMedidasArnes.Medida total = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.enPantalla(m.panel[H], m.panel[H].rectContador()));
            JuegoMedidasArnes.Medida aviso = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.zonaPastilla(m.panel[H], dp, sp));
            JuegoMedidasArnes.Medida nombre = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.zonaNombre(m.panel[H], dp));
            if (total.contraste < 4.5) fallos.add(tema.id + ": total de quien se paso " + f(total.contraste) + ":1");
            if (aviso.contraste < 4.5) fallos.add(tema.id + ": «" + m.panel[H].marca() + "» " + f(aviso.contraste) + ":1");
            if (nombre.contraste < 4.5) fallos.add(tema.id + ": nombre " + f(nombre.contraste) + ":1");
        }
        sinFallos("el aviso de pasado y el nombre se leen a 4,5:1 en el panel oscurecido", fallos);
    }

    /**
     * MEDIA. Lo apagado (botones en el turno del rival, fichas de apuesta que no alcanzan, precios de la tienda sin
     * saldo) lleva ahora el velo BAJO lo escrito y lo escrito al 45 %: en los temas claros y en el de alto contraste
     * la letra queda a 1,5-1,9:1 (antes del cambio, 2,1-2,7:1) y casi no se lee; en Noche y Datapad el boton
     * principal, a 1,35:1. Se pide lo minimo para distinguir lo que dice: 2:1.
     */
    @Test
    public void loEscritoEnLoApagadoSeSigueLeyendo() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme tema : Themes.ALL) {
            // Le toca robar al rival: la mano y los botones del jugador, apagados
            estado(JuegoPartida.FASE_ROBAR, EL, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "7,6", false), lado("p2,n1,p1,p4", "0000", "9", false));
            JuegoMesa m = mesa(tema.id);
            assertTrue(!m.plantar.isEnabled() && !m.terminar.isEnabled());
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            Bitmap b = JuegoVistaArnes.foto(abierta.get());
            double plantarse = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.dentro(m.plantar, 14 * dp, 14 * dp)).contraste;
            double terminar = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.dentro(m.terminar, 14 * dp, 14 * dp)).contraste;
            // Con 30 creditos no alcanzan las fichas de 50 y 100, ni ninguna carta de la tienda
            limpiar();
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 30).apply();
            MainActivity a = abrir(tema.id);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            JuegoVistaArnes.disponer(a);
            b = JuegoVistaArnes.foto(a);
            double ficha = 99;
            for (JuegoCifra v : juego.fichas) if (!v.isEnabled()) ficha = Math.min(ficha, JuegoMedidasArnes.medir(b, JuegoMedidasArnes.dentro(v, 8 * dp, 10 * dp)).contraste);
            juego.mostrar(JuegoPantalla.TIENDA);
            JuegoVistaArnes.disponer(a);
            b = JuegoVistaArnes.foto(a);
            assertTrue(!juego.tienda.precios.get(0).isEnabled());
            double precio = JuegoMedidasArnes.medir(b, JuegoMedidasArnes.dentro(juego.tienda.precios.get(0), 6 * dp, 4 * dp)).contraste;
            if (Math.min(Math.min(plantarse, terminar), Math.min(ficha, precio)) < 2.0) {
                fallos.add(tema.id + ": «Plantarse» " + f(plantarse) + ":1, «Terminar turno» " + f(terminar) + ":1, ficha que no alcanza " + f(ficha) + ":1, precio sin saldo " + f(precio) + ":1");
            }
        }
        sinFallos("lo escrito en un control apagado se distingue (2:1)", fallos);
    }

    /**
     * MEDIA. "El numero blanco mantiene 4,5:1 donde de verdad se pinta": no. El azul y el rojo se oscurecen para dar
     * 4,5:1 con el color limpio, pero bajo la cifra tambien estan el grano (motas claras de hasta el 18 %) y el
     * brillo diagonal. Medido contra lo que hay debajo de la tinta: Santuario 4,3 (antes del cambio 4,7-4,8), Noche,
     * Datapad e Imperial 4,2-4,3 (antes 4,3-4,5).
     */
    @Test
    public void elBlancoSobreAzulYRojoMantieneCuatroYMedioSobreLosPixeles() {
        List<String> fallos = new ArrayList<>();
        float dp = 2.625f;
        float[][] tam = {{26, 37}, {30, 43}, {34, 48}, {40, 57}, {64, 90}, {72, 101}, {80, 112}, {90, 126}};
        Object[][] cartas = {{JuegoCarta.POSITIVA, "+", "3"}, {JuegoCarta.NEGATIVA, "\u2212", "2"}};
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            double peor = 99;
            String donde = "";
            for (float[] t : tam) for (Object[] c : cartas) for (int ay = 0; ay < 2; ay++) {
                // Debajo de la carta: la pagina y sus manchas, con el panel y con el panel de quien tiene el turno
                for (int i = 0; i < k.superficies.length; i++) {
                    if (i % 6 != 0 && i % 6 != 1 && i % 6 != 5) continue;
                    double m = JuegoMedidasArnes.cifraDeCarta(k, k.superficies[i], t[0] * dp, t[1] * dp, (Integer) c[0], (String) c[1], (String) c[2], ay == 1, false)[0];
                    if (m < peor) {
                        peor = m;
                        donde = c[1] + (String) c[2] + " de " + Math.round(t[0]) + " dp" + (ay == 1 ? " con cifra de ayuda" : "");
                    }
                }
            }
            if (peor < 4.5) fallos.add(tema.id + ": " + f(peor) + ":1 (" + donde + ")");
        }
        sinFallos("el blanco de las cartas azules y rojas da 4,5:1 contra lo que tiene debajo", fallos);
    }

    // ================================================================== BAJA

    /**
     * BAJA. Quien clava 20 queda plantado (el motor lo planta solo), pero su panel no se da por "cerrado": la
     * marca es "20" y cerrado() solo mira PLANTADO y PASADO. Sus cartas se quedan sin el velo que si llevan las de
     * quien se planta con 19.
     */
    @Test
    public void conVeinteJustosElPlantadoQuedaCerrado() {
        estado(JuegoPartida.FASE_ROBAR, EL, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "10,10", true), lado("p2,n1,p1,p4", "0000", "9", false));
        JuegoMesa m = mesa(Themes.DEFAULT.id);
        assertTrue(m.partida().plantado(H) && m.partida().total(H) == 20 && m.panel[H].oscurecido());
        assertTrue("plantado con 20 justos: el panel esta cerrado, como el de cualquier plantado", m.panel[H].cerrado());
    }

    /** La luz media (0-255) de la franja que queda justo debajo de la carta i de la fila: donde asoma su halo. */
    private double halo(JuegoMesa m, int i) {
        float dp = abierta.get().getResources().getDisplayMetrics().density;
        Bitmap b = JuegoVistaArnes.foto(abierta.get());
        RectF r = m.panel[EL].rectHueco(i);
        Rect z = JuegoMedidasArnes.enPantalla(m.panel[EL], new RectF(r.left + r.width() * 0.25f, r.bottom + 0.6f * dp, r.right - r.width() * 0.25f, r.bottom + 1.6f * dp));
        double s = 0;
        int n = 0;
        for (int y = z.top; y < z.bottom; y++) for (int x = z.left; x < z.right; x++) {
            int c = b.getPixel(x, y);
            s += 0.2126 * ((c >> 16) & 0xFF) + 0.7152 * ((c >> 8) & 0xFF) + 0.0722 * (c & 0xFF);
            n++;
        }
        return s / n;
    }

    /**
     * BAJA. La carta apagada de la mano pierde su halo; la carta "cerrada" de la fila no: el velo solo cubre el
     * rectangulo de la carta y el halo de color sigue encendido debajo de una carta oscurecida.
     */
    @Test
    public void laCartaCerradaDeLaFilaNoConservaElHaloEncendido() {
        // La misma fila (9, 8, +2, −1) con el rival sin plantar y plantado: el panel lleva velo en los dos casos
        estado(JuegoPartida.FASE_DECIDIR, H, JuegoPartida.NADIE, lado("p3,n2,d4,p5", "0000", "7,6", false), lado("p2,n1,p1,p4", "1100", "9,8,p2,n1", false));
        JuegoMesa abierta = mesa(Themes.NOCHE.id);
        assertTrue(abierta.panel[EL].oscurecido() && !abierta.panel[EL].cerrado());
        double antes = halo(abierta, 2);
        JuegoMesa cerrada = rivalPlantado(Themes.NOCHE.id);
        assertTrue(cerrada.panel[EL].cerrado());
        double despues = halo(cerrada, 2);
        assertTrue("el halo de la +2 se apaga con la carta: luz " + f(antes) + " abierta, " + f(despues) + " cerrada", despues < antes - 2);
    }

    /**
     * BAJA. En ingles, a 320 dp y con la letra al 130 %, el nombre de la app sale cortado ("Aurebesh Keyb…")
     * aunque cabe entero sin tocar el marcador: la cabecera reserva 64 dp a la derecha y el marcador, con sus 4 dp
     * de respiro, solo necesita 54.
     */
    @Test
    public void elNombreNoSeCortaSiCabeJuntoAlMarcador() {
        limpiar();
        RuntimeEnvironment.setQualifiers("en-rUS-w320dp-h640dp-port-xhdpi");
        RuntimeEnvironment.setFontScale(1.3f);
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, app.getPackageName() + "/.AurebeshIME");
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = abierta.get();
        JuegoVistaArnes.disponer(a);
        float dp = a.getResources().getDisplayMetrics().density;
        ViewGroup compacta;
        try {
            java.lang.reflect.Field campo = MainActivity.class.getDeclaredField("compactHeader");
            campo.setAccessible(true);
            compacta = (ViewGroup) campo.get(a);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        assertTrue("la cabecera compacta esta puesta", compacta.getParent() != null && compacta.getWidth() > 0);
        TextView nombre = (TextView) compacta.getChildAt(0);
        JuegoMarcador marcador = JuegoVistaArnes.paginador(a).marcador();
        int[] suya = new int[2];
        marcador.getLocationInWindow(suya);
        float pastilla = suya[0] + marcador.rectPastilla().left;
        float pide = nombre.getPaint().measureText(nombre.getText().toString());
        float sitio = pastilla - 4 * dp - JuegoMedidasArnes.enPantalla(nombre).left;
        assertTrue("el caso es el que se dice: el nombre cabe entero antes del marcador (pide " + f(pide / dp) + " dp, hay " + f(sitio / dp) + ")", pide <= sitio);
        assertTrue("«" + nombre.getText() + "» sale cortado en " + f(nombre.getWidth() / dp) + " dp aunque pide " + f(pide / dp) + " y hasta el marcador hay " + f(sitio / dp),
                nombre.getLayout().getEllipsisCount(0) == 0);
    }

    /**
     * BAJA. En lo nuevo no se crea ningun Paint, Shader, Path ni RectF al dibujar, pero halo() si crea un objeto en
     * cada llamada (una por carta azul, roja o doble y fotograma): la tabla de opacidades {@code int[] alfas}.
     */
    @Test
    public void elHaloNoCreaObjetosEnCadaDibujo() throws Exception {
        String fuente = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../app/src/main/java/com/aurebesh/teclado/JuegoCristal.java")), "UTF-8");
        int desde = fuente.indexOf("private void halo(Canvas cv, RectF r, float radio, int capa) {");
        assertTrue("halo() existe", desde > 0);
        String cuerpo = fuente.substring(desde, fuente.indexOf("\n    }\n", desde));
        assertTrue("halo() no crea objetos al dibujar: " + (cuerpo.contains("int[] alfas = {") ? "crea «int[] alfas = {…}» en cada llamada" : ""),
                !cuerpo.contains("new ") && !cuerpo.contains("[] alfas = {"));
    }
}
