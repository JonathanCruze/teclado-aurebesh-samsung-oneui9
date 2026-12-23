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
 * La pista de la mesa: a la carta de mano que, jugada ahora, deja al jugador en 20 justos le brilla el borde, muy
 * suave, y al aparecer da un solo destello.
 *
 * <ul>
 * <li>Se marca justo la carta que clava 20 (la doble, con cualquiera de sus dos signos; la que resta, tambien
 * cuando salva de haberse pasado) y ninguna otra.</li>
 * <li>Solo cuando se puede jugar: no en el turno del oponente, ni tras jugar ya una carta en el turno, ni gastada.</li>
 * <li>Se dice tambien a quien no la ve, y en la hoja de la carta doble se marca el signo que da 20.</li>
 * <li>El brillo va solo en el borde: bajo la cifra de la carta y su cifra de ayuda no cambia ni un punto, en
 * ningun tema ni tamano. Y no se mueve: un destello al aparecer y queda en reposo; sin animaciones, ni eso.</li>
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
    public void setUp() throws Exception {
        app = (Application) RuntimeEnvironment.getApplication();
        escalaDeAnimaciones(1f);                         // otra clase de pruebas pudo dejarlas apagadas
        limpiar();
    }

    @After
    public void tearDown() throws Exception {
        cerrar();
        JuegoPantalla.azarFijo = null;
        escalaDeAnimaciones(1f);
    }

    private static void escalaDeAnimaciones(float escala) throws Exception {
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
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

    /** La luz media de esa zona de la captura. */
    private static double luz(Bitmap b, RectF z) {
        double s = 0;
        int n = 0;
        for (int y = Math.max(0, (int) Math.floor(z.top)); y < Math.min(b.getHeight(), (int) Math.ceil(z.bottom)); y++) {
            for (int x = Math.max(0, (int) Math.floor(z.left)); x < Math.min(b.getWidth(), (int) Math.ceil(z.right)); x++) {
                s += JuegoMedidasArnes.lum(b.getPixel(x, y));
                n++;
            }
        }
        return n == 0 ? 0 : s / n;
    }

    @Test
    public void elBrilloVaSoloEnElBordeYNoTocaLaCifra() {
        for (String ayuda : new String[]{"on", "off"}) {
            JuegoMesa m = mesa(Themes.NOCHE.id, ayuda, "p3,n2,d4,p5", "0000", "7,4,6", H, false);
            JuegoCartaView carta = m.cartas[0];
            assertTrue(carta.senalada());
            float dp = abierta.get().getResources().getDisplayMetrics().density;
            JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
            assertFalse("pasado el destello, en reposo", carta.destellando());
            carta.mover(false);                          // el liquido quieto: lo unico que cambia es el brillo
            RectF r = new RectF(carta.rectCarta());
            float g = m.k().anchoBrillo(r.width());
            assertTrue("el brillo entra poco: " + g / dp + " dp", g > 2 * dp && g <= 5 * dp + 0.01f);
            Bitmap con = foto(carta);
            carta.senalar(false);
            Bitmap sin = foto(carta);
            RectF todo = new RectF(0, 0, carta.getWidth(), carta.getHeight());
            RectF dentro = new RectF(r);
            // Por dentro de la franja (que dobla las esquinas en redondo: un rectangulo recto ha de quedar mas adentro)
            float mete = g + 3f + 0.3f * m.k().radioCarta(r);
            dentro.inset(mete, mete);
            assertTrue(ayuda + ": el brillo se pinta: " + distintos(con, sin, todo), distintos(con, sin, todo) > 2 * (r.width() + r.height()));
            assertEquals(ayuda + ": por dentro de su franja la carta queda igual, punto a punto", 0, distintos(con, sin, dentro));
            assertEquals(ayuda + ": bajo la cifra, nada", 0, distintos(con, sin, JuegoMedidasArnes.zonaCifra(r, "on".equals(ayuda), dp)));
            assertEquals(ayuda + ": bajo la cifra de ayuda, nada", 0, distintos(con, sin, JuegoMedidasArnes.zonaAyuda(r, dp)));
            // Y es luz: la franja del borde queda mas clara, no mas oscura
            RectF arriba = new RectF(r.left + r.width() * 0.3f, r.top, r.right - r.width() * 0.3f, r.top + g);
            assertTrue(ayuda + ": el borde brilla", luz(con, arriba) > luz(sin, arriba) * 1.03);
            // La carta oscurecida no brilla aunque siga marcada
            carta.senalar(true);
            JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
            carta.apagar(true);
            Bitmap apagadaCon = foto(carta);
            carta.senalar(false);
            assertEquals(0, distintos(apagadaCon, foto(carta), todo));
        }
    }

    @Test
    public void alAparecerDaUnSoloDestelloYSeQuedaQuieto() throws Exception {
        JuegoMesa m = mesa("p3,n2,d4,p5", "7");
        JuegoCartaView carta = m.cartas[3];
        assertFalse(carta.senalada());
        carta.mover(false);
        RectF r = new RectF(carta.rectCarta());
        float g = m.k().anchoBrillo(r.width());
        RectF arriba = new RectF(r.left + r.width() * 0.3f, r.top, r.right - r.width() * 0.3f, r.top + g);

        carta.senalar(true);
        assertTrue("al aparecer, destella", carta.destellando());
        // En lo mas alto del destello (puesto a mano: aqui el reloj de las animaciones no se puede parar a medias)
        java.lang.reflect.Field f = JuegoCartaView.class.getDeclaredField("destello");
        f.setAccessible(true);
        f.setFloat(carta, 1f);
        carta.invalidate();
        double enDestello = luz(foto(carta), arriba);
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
        assertFalse("y vuelve al reposo", carta.destellando());
        Bitmap reposo = foto(carta);
        assertTrue("en el destello brilla mas que en reposo: " + enDestello + " frente a " + luz(reposo, arriba), enDestello > luz(reposo, arriba) * 1.05);
        // En reposo no se mueve: pasa el tiempo y se pinta igual
        JuegoVistaArnes.pasar(5000);
        assertFalse(carta.destellando());
        RectF todo = new RectF(0, 0, carta.getWidth(), carta.getHeight());
        assertEquals("quieto", 0, distintos(reposo, foto(carta), todo));
        // Repetir que sigue marcada (la mesa lo hace cada vez que se pinta) no vuelve a destellar
        carta.senalar(true);
        assertFalse(carta.destellando());
        // Quitarla y volver a ponerla, si
        carta.senalar(false);
        carta.senalar(true);
        assertTrue(carta.destellando());
        // Si deja de estar marcada a medio destello, se corta
        carta.senalar(false);
        assertFalse(carta.destellando());
        JuegoVistaArnes.pasar(JuegoCartaView.DESTELLO_MS + 300);
        assertFalse(carta.destellando());

        // Con las animaciones del sistema apagadas, aparece ya en reposo
        escalaDeAnimaciones(0f);
        carta.senalar(true);
        assertFalse("sin animaciones no hay destello", carta.destellando());
        JuegoVistaArnes.pasar(200);
        assertFalse(carta.destellando());
        assertEquals("y se pinta como en reposo", 0, distintos(reposo, foto(carta), todo));
    }

    /** Suelto, en los ocho temas, los tres tipos de carta y tres tamanos: bajo la cifra y su ayuda el brillo no cambia ni un punto. */
    @Test
    public void elBrilloNoTocaLaCifraEnNingunTemaNiTamano() {
        float dp = 2.625f;
        int[] tipos = {JuegoCarta.POSITIVA, JuegoCarta.NEGATIVA, JuegoCarta.DOBLE};
        String[] signos = {"+", "\u2212", "\u00b1"};
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), dp);
            for (float ancho : new float[]{87f, 64f, 44f}) {
                for (int n = 0; n < tipos.length; n++) {
                    for (float fuerza : new float[]{1f, 2.5f}) {
                        RectF r = new RectF(8, 8, 8 + ancho * dp, 8 + ancho * dp / JuegoUi.PROPORCION);
                        Bitmap[] foto = new Bitmap[2];
                        for (int i = 0; i < 2; i++) {
                            foto[i] = Bitmap.createBitmap(Math.round(r.right + 8), Math.round(r.bottom + 8), Bitmap.Config.ARGB_8888);
                            Canvas cv = new Canvas(foto[i]);
                            cv.drawColor(k.fondo | 0xFF000000);
                            k.carta(cv, r, tipos[n], signos[n], "3", true);
                            if (i == 1) k.brilloPista(cv, r, tipos[n], fuerza);
                        }
                        String d = tema.id + ", " + ancho + " dp, tipo " + tipos[n] + ", fuerza " + fuerza;
                        assertEquals(d + ": bajo la cifra", 0, distintos(foto[0], foto[1], JuegoMedidasArnes.zonaCifra(r, true, dp)));
                        assertEquals(d + ": bajo la cifra de ayuda", 0, distintos(foto[0], foto[1], JuegoMedidasArnes.zonaAyuda(r, dp)));
                        RectF todo = new RectF(0, 0, foto[0].getWidth(), foto[0].getHeight());
                        assertTrue(d + ": el brillo se ve", distintos(foto[0], foto[1], todo) > r.width());
                    }
                }
            }
        }
    }
}
