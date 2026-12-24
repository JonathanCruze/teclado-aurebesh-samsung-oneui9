package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileWriter;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Capturas de la mesa de franjas del tablero clasico (el telefono en vertical, el plegable desplegado y las tabletas), en los estados que hay que mirar (a la
 * carpeta de la propiedad fotos.dir). Y, con la propiedad huellas.dir, las huellas (un resumen de todos los pixeles) de
 * lo que las franjas no pueden cambiar, con cada tablero y en modo zen y en todos los tamanos: dos versiones del juego
 * pintan lo mismo si sus archivos de huellas son iguales.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFranjasFotosTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int ZEN = -1;                   // el modo zen, que no es un tablero

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
    }

    @After
    public void tearDown() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        RuntimeEnvironment.setFontScale(1f);
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private JuegoMesa mesa(String tema, int tablero, int fase, int turno, String mia, String usada, boolean yoPlantado, String suya, boolean plantado, int g0, int g1) {
        cerrar();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
        JuegoMedidasArnes.Lado h = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", usada, mia, yoPlantado), r = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0100", suya, plantado);
        h.ganadas = g0;
        r.ganadas = g1;
        boolean zen = tablero == ZEN;
        assertNotNull("un estado posible", JuegoMedidasArnes.estado(app, zen ? 10 : 25, fase, turno, false, g0 + g1 + 1, JuegoPartida.NADIE, h, r));
        if (zen) {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().remove("apuesta").putBoolean("libre", true).commit();
            JuegoBanco.ponerChill(app, true);
        } else if (tablero != JuegoBanco.TABLERO_CLASICO) {
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        }
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(abierta.get());
        assertEquals(zen, juego.mesa.chill);
        assertEquals(zen ? JuegoBanco.TABLERO_ZEN : tablero, juego.mesa.tablero);
        return juego.mesa;
    }

    private JuegoMesa decide(String tema, int tablero, String mia, String suya, boolean plantado) {
        return mesa(tema, tablero, JuegoPartida.FASE_DECIDIR, H, mia, "0000", false, suya, plantado, 1, 1);
    }

    /** Nueve cartas en la mesa del jugador, que ya se planto, y siete en la del oponente, con su turno. */
    private JuegoMesa llena(String tema, int tablero) {
        return mesa(tema, tablero, JuegoPartida.FASE_ROBAR, EL, "2,1,3,p3,1,2,n2,4,1", "1100", true, "3,1,2,p2,4,1,2", false, 1, 1);
    }

    private void fin(JuegoMesa m) {
        m.cartas[0].performClick();
        for (int i = 0; i < 100 && m.partida().ganadorRonda() == JuegoPartida.NADIE; i++) JuegoVistaArnes.pasar(100);
        JuegoVistaArnes.pasar(900);
    }

    private void signo(JuegoMesa m) {
        m.cartas[2].performClick();
        JuegoVistaArnes.idle();
        assertTrue(m.eligiendoSigno());
    }

    /** A donde va cada captura: a un archivo o a la lista de huellas. */
    private FileWriter huellas;

    private void foto(String nombre) throws Exception {
        Bitmap b = JuegoVistaArnes.foto(abierta.get());
        if (huellas == null) {
            JuegoVistaArnes.guardar(b, nombre + ".png");
            return;
        }
        ByteBuffer px = ByteBuffer.allocate(b.getByteCount());
        b.copyPixelsToBuffer(px);
        StringBuilder s = new StringBuilder();
        for (byte v : MessageDigest.getInstance("SHA-256").digest(px.array())) s.append(String.format(Locale.ROOT, "%02x", v));
        huellas.write(nombre + " " + s + "\n");
        b.recycle();
        String ver = System.getProperty("huellas.ver", "");
        if (ver.length() > 0 && nombre.contains(ver)) JuegoVistaArnes.guardar(JuegoVistaArnes.foto(abierta.get()), nombre + ".png");
    }

    private void serie(String antes, int tablero, String t, String... temas) throws Exception {
        for (String tema : temas) {
            String s = "_" + t + "_" + tema;
            decide(tema, tablero, "7,4,6", "8,4", false);
            foto(antes + "a_turno" + s);
            JuegoMesa m = decide(tema, tablero, "8,4", "10,8", true);
            foto(antes + "b_rival_plantado" + s);
            m = decide(tema, tablero, "7,4,6", "8,4", false);
            signo(m);
            foto(antes + "c_signo" + s);
            m = decide(tema, tablero, "7,4,6", "10,7", true);
            fin(m);
            foto(antes + "d_fin_ronda" + s);
            llena(tema, tablero);
            foto(antes + "e_llena" + s);
            decide(tema, tablero, "7,9,6", "8,4", false);
            foto(antes + "f_mas_de_20" + s);
            m = mesa(tema, tablero, JuegoPartida.FASE_DECIDIR, H, "7,4,6", "0000", false, "10,7", true, 2, 1);
            fin(m);
            foto(antes + "g_fin_partida" + s);
            RuntimeEnvironment.setFontScale(1.3f);
            m = decide(tema, tablero, "7,4,6", "8,4", false);
            foto(antes + "h_letra130" + s);
            signo(m);
            foto(antes + "h_signo_letra130" + s);
            m = mesa(tema, tablero, JuegoPartida.FASE_DECIDIR, H, "7,4,6", "0000", false, "10,7", true, 2, 1);
            fin(m);
            foto(antes + "h_fin_partida_letra130" + s);
            RuntimeEnvironment.setFontScale(1f);
        }
    }

    // ------------------------------------------------------------------ las franjas

    @Test public void flip960() throws Exception { serie("franjas_", JuegoBanco.TABLERO_CLASICO, "411x960", Themes.ESTELAR.id, Themes.NOCHE.id); }

    @Test @Config(qualifiers = "es-rMX-w411dp-h914dp-420dpi")
    public void alto914() throws Exception { serie("franjas_", JuegoBanco.TABLERO_CLASICO, "411x914", Themes.ESTELAR.id, Themes.NOCHE.id); }

    @Test @Config(qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void pequeno() throws Exception { serie("franjas_", JuegoBanco.TABLERO_CLASICO, "360x640", Themes.ESTELAR.id, Themes.NOCHE.id); }

    /** Donde mas aprieta: en aleman, con la letra grande y con el tema claro. */
    @Test @Config(qualifiers = "de-rDE-w360dp-h640dp-420dpi")
    public void aleman360() throws Exception { prieta("360x640_de130"); }

    @Test @Config(qualifiers = "de-rDE-w411dp-h880dp-420dpi")
    public void aleman411() throws Exception { prieta("411x880_de130"); }

    private void prieta(String t) throws Exception {
        RuntimeEnvironment.setFontScale(1.3f);
        JuegoMesa m = decide(Themes.ESTELAR.id, JuegoBanco.TABLERO_CLASICO, "7,9,6", "10,8", true);
        foto("franjas_x_mas_" + t);
        signo(m);
        foto("franjas_x_signo_" + t);
        m = mesa(Themes.ESTELAR.id, JuegoBanco.TABLERO_CLASICO, JuegoPartida.FASE_DECIDIR, H, "7,4,6", "0000", false, "10,7", true, 2, 1);
        fin(m);
        foto("franjas_x_fin_partida_" + t);
    }

    // ------------------------------------------------------------------ las franjas en las pantallas grandes

    private void grande(String t) throws Exception { serie("franjas_", JuegoBanco.TABLERO_CLASICO, t, Themes.ESTELAR.id, Themes.NOCHE.id); }

    @Test @Config(qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void fold() throws Exception { grande("750x832"); }

    @Test @Config(qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void foldGirado() throws Exception { grande("832x750"); }

    /** Las demas pantallas grandes, con lo justo para juzgarlas: el turno, la hoja de signo, la mesa llena y el final de la partida. */
    private void suelta(String t) throws Exception {
        decide(Themes.ESTELAR.id, JuegoBanco.TABLERO_CLASICO, "7,4,6", "8,4", false);
        foto("franjas_a_turno_" + t);
        llena(Themes.NOCHE.id, JuegoBanco.TABLERO_CLASICO);
        foto("franjas_e_llena_" + t);
        prieta(t + "_letra130");
        RuntimeEnvironment.setFontScale(1f);
    }

    @Test @Config(qualifiers = "es-rMX-w800dp-h1280dp-320dpi")
    public void tableta() throws Exception { suelta("800x1280"); }

    @Test @Config(qualifiers = "es-rMX-w1280dp-h800dp-land-320dpi")
    public void tabletaGirada() throws Exception { suelta("1280x800"); }

    @Test @Config(qualifiers = "es-rMX-w600dp-h960dp-320dpi")
    public void tabletaPequena() throws Exception { suelta("600x960"); }

    @Test @Config(qualifiers = "es-rMX-w880dp-h600dp-land-320dpi")
    public void ventanaBaja() throws Exception { suelta("880x600"); }

    @Test @Config(qualifiers = "es-rMX-w960dp-h640dp-land-320dpi")
    public void ventanaBajaAncha() throws Exception { suelta("960x640"); }

    /** Donde mas aprieta el plegable: en aleman, con la letra grande y con las barras del sistema quitandole alto. */
    @Test @Config(qualifiers = "de-rDE-w750dp-h770dp-420dpi")
    public void aleman750() throws Exception { prieta("750x770_de130"); }

    @Test @Config(qualifiers = "de-rDE-w832dp-h690dp-420dpi")
    public void aleman832() throws Exception { prieta("832x690_de130"); }

    @Test @Config(qualifiers = "de-rDE-w600dp-h700dp-320dpi")
    public void aleman600() throws Exception { prieta("600x700_de130"); }

    @Test @Config(qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void llegaLaSeptimaEnElPlegable() throws Exception { septima("franjas_z_llega_la_septima_750x832.png"); }

    /** La septima carta: la fila de seis casillas se estrecha a la de nueve mientras la carta cae (cinco momentos, uno debajo de otro). */
    @Test
    public void llegaLaSeptima() throws Exception { septima("franjas_z_llega_la_septima.png"); }

    private void septima(String nombre) throws Exception {
        java.lang.reflect.Method escala = android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class);
        escala.invoke(null, 1f);
        JuegoMesa m = mesa(Themes.NOCHE.id, JuegoBanco.TABLERO_CLASICO, JuegoPartida.FASE_ROBAR, H, "2,1,3,1,2,4", "0000", false, "8,4", false, 1, 1);
        JuegoTablero t = m.panel[H];
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);     // los fotogramas, uno a uno
        try {
            Bitmap tira = Bitmap.createBitmap(t.getWidth(), 5 * t.getHeight(), Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(tira);
            cv.drawColor(0xFF14203A);
            t.draw(cv);
            for (int i = 0; i < 200 && m.partida().enMesa(H) < 7; i++) org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(17));
            assertEquals(7, m.partida().enMesa(H));
            for (int i = 1; i < 5; i++) {
                for (int n = 0; n < (i == 4 ? 30 : 4); n++) org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(17));
                cv.translate(0, t.getHeight());
                t.draw(cv);
            }
            JuegoVistaArnes.guardar(tira, nombre);
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        }
    }

    // ------------------------------------------------------------------ las huellas de lo que no cambia

    private void huellas(String t, boolean clasicoTambien) throws Exception {
        String dir = System.getProperty("huellas.dir", "");
        Assume.assumeTrue("solo con la propiedad huellas.dir", dir.length() > 0);
        new File(dir).mkdirs();
        huellas = new FileWriter(new File(dir, t + ".txt"));
        try {
            serie("zen_", ZEN, t, Themes.ESTELAR.id, Themes.NOCHE.id);
            serie("vintage_", JuegoBanco.TABLERO_VINTAGE, t, Themes.ESTELAR.id, Themes.NOCHE.id);
            serie("zensational_", JuegoBanco.TABLERO_ZEN, t, Themes.ESTELAR.id, Themes.NOCHE.id);
            if (clasicoTambien) serie("clasico_", JuegoBanco.TABLERO_CLASICO, t, Themes.ESTELAR.id, Themes.NOCHE.id);
            for (String tema : new String[]{Themes.ESTELAR.id, Themes.NOCHE.id}) {
                decide(tema, JuegoBanco.TABLERO_CLASICO, "7,4,6", "8,4", false);
                JuegoPantalla juego = JuegoVistaArnes.alJuego(abierta.get());
                juego.mostrar(JuegoPantalla.VESTIBULO);
                foto("vestibulo_" + t + "_" + tema);
                juego.mostrar(JuegoPantalla.REGLAS);
                foto("reglas_" + t + "_" + tema);
                juego.mostrar(JuegoPantalla.MAZO);
                foto("mazo_" + t + "_" + tema);
                juego.mostrar(JuegoPantalla.TIENDA);
                foto("tienda_" + t + "_" + tema);
            }
        } finally {
            huellas.close();
        }
    }

    @Test public void huellas411x960() throws Exception { huellas("411x960", true); }

    @Test @Config(qualifiers = "es-rMX-w411dp-h914dp-420dpi")
    public void huellas411x914() throws Exception { huellas("411x914", true); }

    @Test @Config(qualifiers = "es-rMX-w360dp-h640dp-420dpi")
    public void huellas360x640() throws Exception { huellas("360x640", true); }

    /** Los telefonos sin alto para dos paneles uno encima del otro siguen con ellos uno junto al otro, tambien con el clasico. */
    @Test @Config(qualifiers = "es-rMX-w360dp-h592dp-420dpi")
    public void huellas360x592() throws Exception { huellas("360x592", true); }

    @Test @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void huellasTapa() throws Exception { huellas("360x400", true); }

    @Test @Config(qualifiers = "es-rMX-w914dp-h411dp-land-420dpi")
    public void huellasApaisado() throws Exception { huellas("914x411", true); }

    @Test @Config(qualifiers = "es-rMX-w750dp-h832dp-420dpi")
    public void huellasFold() throws Exception { huellas("750x832", false); }

    @Test @Config(qualifiers = "es-rMX-w832dp-h750dp-420dpi")
    public void huellasFoldGirado() throws Exception { huellas("832x750", false); }

    @Test @Config(qualifiers = "es-rMX-w800dp-h1280dp-320dpi")
    public void huellasTableta() throws Exception { huellas("800x1280", false); }

    @Test @Config(qualifiers = "es-rMX-w1280dp-h800dp-land-320dpi")
    public void huellasTabletaGirada() throws Exception { huellas("1280x800", false); }

    @Test @Config(qualifiers = "es-rMX-w600dp-h960dp-320dpi")
    public void huellasTabletaPequena() throws Exception { huellas("600x960", false); }

    @Test @Config(qualifiers = "es-rMX-w880dp-h600dp-land-320dpi")
    public void huellasVentanaBaja() throws Exception { huellas("880x600", false); }

    @Test @Config(qualifiers = "es-rMX-w960dp-h640dp-land-320dpi")
    public void huellasVentanaBajaAncha() throws Exception { huellas("960x640", false); }

    @Test @Config(qualifiers = "es-rMX-w600dp-h700dp-320dpi")
    public void huellasVentanaEstrecha() throws Exception { huellas("600x700", false); }
}
