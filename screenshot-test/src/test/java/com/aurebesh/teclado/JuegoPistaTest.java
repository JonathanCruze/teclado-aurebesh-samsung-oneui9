package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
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

import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * La pista de la mesa: la carta de mano que, jugada ahora, deja al jugador en 20 justos lleva una insignia con un 20.
 *
 * <ul>
 * <li>Se marca justo la carta que clava 20 (la doble, con cualquiera de sus dos signos; la que resta, tambien
 * cuando salva de haberse pasado) y ninguna otra.</li>
 * <li>Solo cuando se puede jugar: no en el turno del oponente, ni tras jugar ya una carta en el turno, ni gastada.</li>
 * <li>Se dice tambien a quien no la ve, y en la hoja de la carta doble se marca el signo que da 20.</li>
 * <li>La insignia se lee (4,5:1 en los ocho temas) y no pisa la cifra de la carta.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoPistaTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;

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

    /**
     * La mesa con una partida puesta a mano: la mano del jugador y cuales ha gastado, lo que tiene en la mesa, de
     * quien es el turno y si ya jugo una carta en el.
     */
    private JuegoMesa mesa(String tema, String ayuda, String mano, String usada, String enMesa, int turno, boolean jugada) {
        limpiar();
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado(mano, usada, enMesa, false);
        JuegoMedidasArnes.Lado r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0000", "9", false);
        assertNotNull("el estado preparado es una partida posible", JuegoMedidasArnes.estado(app, 25,
                turno == H ? JuegoPartida.FASE_DECIDIR : JuegoPartida.FASE_ROBAR, turno, jugada, 1, JuegoPartida.NADIE, h, r));
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, ayuda).apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertNotNull(juego.mesa);
        return juego.mesa;
    }

    private JuegoMesa mesa(String mano, String enMesa) {
        return mesa(Themes.NOCHE.id, "on", mano, "0000", enMesa, H, false);
    }

    private static String marcadas(JuegoMesa m) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < m.cartas.length; i++) sb.append(m.cartas[i].senalada() ? '1' : '0');
        return sb.toString();
    }

    // ================================================================== cual se marca

    @Test
    public void seMarcaJustoLaCartaQueDejaEn20() {
        // Con 17: solo el +3
        JuegoMesa m = mesa("p3,n2,d4,p5", "7,4,6");
        assertEquals(17, m.partida().total(H));
        assertEquals("1000", marcadas(m));
        for (int i = 0; i < 4; i++) assertEquals(i == 0, m.clava(i));
        // Con 16: la doble (16 + 4)
        m = mesa("p3,n2,d4,p5", "9,7");
        assertEquals("0010", marcadas(m));
        // Con 15: el +5
        m = mesa("p3,n2,d4,p5", "8,7");
        assertEquals("0001", marcadas(m));
        // Con 7: ninguna
        m = mesa("p3,n2,d4,p5", "7");
        assertEquals("0000", marcadas(m));
        // Con 19: ninguna de estas (haria falta un +1)
        m = mesa("p3,n2,d4,p5", "10,9");
        assertEquals("0000", marcadas(m));
        // Dos cartas que valen: las dos
        m = mesa("p3,p3,d3,n2", "10,7");
        assertEquals("1110", marcadas(m));
    }

    @Test
    public void pasadoDe20SeMarcaLaQueRestaHastaEl20Justo() {
        // Con 22 (y aun decidiendo): el -2 salva con 20; la doble de 4 no (18 o 26)
        JuegoMesa m = mesa("p3,n2,d4,p5", "10,7,5");
        assertEquals(22, m.partida().total(H));
        assertEquals("0100", marcadas(m));
        // Con 24: la doble, restando
        m = mesa("p3,n2,d4,p5", "10,7,7");
        assertEquals(24, m.partida().total(H));
        assertEquals("0010", marcadas(m));
    }

    @Test
    public void soloCuandoSePuedeJugar() {
        // En el turno del oponente no hay pista, aunque el total cuadre
        JuegoMesa m = mesa(Themes.NOCHE.id, "on", "p3,n2,d4,p5", "0000", "7,4,6", RIVAL, false);
        assertFalse(m.partida().esperaHumano());
        assertEquals("0000", marcadas(m));
        // Ya jugo una carta en este turno: tampoco
        m = mesa(Themes.NOCHE.id, "on", "p3,n2,d4,p5", "0100", "10,9,n2", H, true);
        assertEquals(17, m.partida().total(H));
        assertFalse(m.partida().puedeJugarCarta(0));
        assertEquals("0000", marcadas(m));
        // La carta gastada no se marca; otra igual que quede, si
        m = mesa(Themes.NOCHE.id, "on", "p3,p3,d4,p5", "1000", "7,4,3,p3", H, false);
        assertEquals(17, m.partida().total(H));
        assertEquals("0100", marcadas(m));
    }

    @Test
    public void alJugarlaSeClavaEl20YLaPistaDesaparece() {
        JuegoMesa m = mesa("p3,n2,d4,p5", "7,4,6");
        assertTrue(m.cartas[0].senalada());
        m.cartas[0].performClick();
        JuegoVistaArnes.idle();
        assertEquals(20, m.partida().total(H));
        assertEquals("0000", marcadas(m));
    }

    // ================================================================== se dice y se ve

    @Test
    public void seDiceAQuienNoLaVeYEnLaHojaDeLaDobleSeMarcaElSigno() {
        JuegoMesa m = mesa("p3,n2,d4,p5", "9,7");
        String doble = JuegoPantalla.nombre(app, m.partida().mano(H, 2));
        assertEquals(app.getString(R.string.juego_a11y_clava, doble), m.cartas[2].getContentDescription().toString());
        assertTrue(m.cartas[2].getContentDescription().toString().contains("20"));
        assertEquals("la que no esta marcada se llama como siempre", JuegoPantalla.nombre(app, m.partida().mano(H, 0)), m.cartas[0].getContentDescription().toString());
        // Al tocar la doble se abre la hoja: el signo que da 20 lleva la pista; el otro, no
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertEquals(android.view.View.VISIBLE, m.signo.getVisibility());
        assertTrue("sumar 4 a 16 da 20", m.signoMasCarta.senalada());
        assertFalse(m.signoMenosCarta.senalada());

        // Con 24 es el otro signo
        m = mesa("p3,n2,d4,p5", "10,7,7");
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertFalse(m.signoMasCarta.senalada());
        assertTrue("restar 4 a 24 da 20", m.signoMenosCarta.senalada());
        // Las reglas lo cuentan
        assertTrue(app.getString(R.string.juego_reglas_5).contains("20 justos"));
    }

    private static Bitmap foto(android.view.View v) {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, RectF z) {
        int n = 0;
        for (int y = Math.max(0, (int) Math.floor(z.top)); y < Math.min(a.getHeight(), (int) Math.ceil(z.bottom)); y++) {
            for (int x = Math.max(0, (int) Math.floor(z.left)); x < Math.min(a.getWidth(), (int) Math.ceil(z.right)); x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        }
        return n;
    }

    @Test
    public void laInsigniaSeVeEnSuEsquinaYNoPisaLaCifra() {
        for (String ayuda : new String[]{"on", "off"}) {
            JuegoMesa m = mesa(Themes.NOCHE.id, ayuda, "p3,n2,d4,p5", "0000", "7,4,6", H, false);
            JuegoCartaView carta = m.cartas[0];
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            RectF r = new RectF(carta.rectCarta());
            RectF z = new RectF(m.k().rectInsignia(r));
            // Dentro de la carta, arriba a la derecha, y por encima de la cifra y de la cifra de ayuda
            assertTrue(ayuda + ": dentro de la carta", r.contains(z));
            assertTrue(z.centerX() > r.centerX() && z.centerY() < r.top + r.height() * 0.25f);
            RectF cifra = JuegoMedidasArnes.zonaCifra(r, "on".equals(ayuda), dp);
            assertTrue(ayuda + ": la insignia acaba (" + z.bottom + ") antes de la cifra (" + cifra.top + ")", z.bottom + 1.5f * dp < cifra.top);
            assertTrue("un disco que se toca con la vista: " + z.width() / dp + " dp", z.width() >= 18 * dp);

            carta.mover(false);                          // el liquido quieto: lo unico que cambia es la insignia
            Bitmap con = foto(carta);
            carta.senalar(false);
            Bitmap sin = foto(carta);
            RectF aro = new RectF(z);
            aro.inset(-2.5f * dp, -2.5f * dp);
            assertTrue(ayuda + ": la insignia se pinta", distintos(con, sin, z) > z.width() * z.height() * 0.5f);
            RectF todo = new RectF(0, 0, carta.getWidth(), carta.getHeight());
            assertEquals(ayuda + ": y fuera de su disco y su aro la carta queda igual", distintos(con, sin, aro), distintos(con, sin, todo));
            // La carta oscurecida no la ensena aunque siga marcada
            carta.senalar(true);
            carta.apagar(true);
            Bitmap apagadaCon = foto(carta);
            carta.senalar(false);
            assertEquals(0, distintos(apagadaCon, foto(carta), todo));
        }
    }

    @Test
    public void elVeinteDeLaInsigniaSeLeeEnLosOchoTemas() {
        StringBuilder informe = new StringBuilder();
        float dp = 2.625f;
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            assertEquals("el disco es opaco", 0xFF, k.insignia >>> 24);
            double tinta = AppPalette.contrast(k.sobreInsignia, k.insignia);
            // Y el disco, con su aro del color de la pagina, se separa de la carta en la que va
            double aroAzul = AppPalette.contrast(k.fondo | 0xFF000000, JuegoCristal.sobre(k.azul, k.fondo));
            double aroRojo = AppPalette.contrast(k.fondo | 0xFF000000, JuegoCristal.sobre(k.rojo, k.fondo));
            informe.append(String.format(Locale.ROOT, "MEDIDA insignia %-10s 20 sobre el disco %.2f:1; aro contra la carta azul %.2f:1 y la roja %.2f:1%n", tema.id, tinta, aroAzul, aroRojo));
            assertTrue(tema.id + ": el 20 de la insignia a " + tinta + ":1", tinta >= 4.5);
            assertTrue(tema.id + ": el aro contra la carta azul, " + aroAzul + ":1", aroAzul >= 3.0);
            assertTrue(tema.id + ": el aro contra la carta roja, " + aroRojo + ":1", aroRojo >= 3.0);
            // Pintada de verdad, en los dos modos: el nucleo de los trazos tiene el color de la tinta
            for (int modo = 0; modo < 2; modo++) {
                RectF r = new RectF(10, 10, 10 + 87 * dp, 10 + 87 * dp / JuegoUi.PROPORCION);
                Bitmap b = Bitmap.createBitmap(Math.round(r.right + 10), Math.round(r.bottom + 10), Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                cv.drawColor(k.fondo | 0xFF000000);
                k.carta(cv, r, JuegoCarta.POSITIVA, "+", "3", true);
                k.insignia(cv, r, modo == 0);
                RectF z = new RectF(k.rectInsignia(r));
                // El cuadrado inscrito en el disco: fuera de el, en las esquinas, se verian el aro y la carta
                float mete = z.width() / 2f * 0.30f + 1f;
                android.graphics.Rect zona = new android.graphics.Rect(Math.round(z.left + mete), Math.round(z.top + mete), Math.round(z.right - mete), Math.round(z.bottom - mete));
                double medido = JuegoMedidasArnes.medir(b, zona).contraste;
                informe.append(String.format(Locale.ROOT, "MEDIDA insignia %-10s pintada (%s) %.2f:1%n", tema.id, modo == 0 ? "cifras normales" : "cifras Aurebesh", medido));
                assertTrue(tema.id + ", pintada: " + medido + ":1", medido >= 4.5);
            }
        }
        System.out.print(informe);
    }
}
