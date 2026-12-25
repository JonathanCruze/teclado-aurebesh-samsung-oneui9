package com.aurebesh.teclado;

import android.app.Application;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.Layout;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * La ultima revision de la 3.2: el aire alrededor de lo que el Vintage Board lleva junto a sus marcos, las ventanas bajisimas, la
 * cifra de las cartas del Classic sobre el panel encendido, la tienda y las reglas con la letra muy grande, y lo que se perdia
 * al cambiar de ancho en el sitio (un dialogo de los ajustes, el aviso de la compra).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFinal32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE, ZEN = JuegoBanco.TABLERO_ZEN;
    private static final String FLIP = "w411dp-h960dp-port", TAPA = "w360dp-h400dp-port", GIRO = "w914dp-h411dp-land", FOLD = "w750dp-h832dp-port",
            CHICO = "w360dp-h640dp-port", VUELTO = "w832dp-h750dp-land";
    /** Donde acaba el burlete del Vintage con su linea clara, en dp. */
    private static final float ORILLA = 6.3f;
    private final List<String> mal = new ArrayList<>();
    private Application app;
    private ActivityController<MainActivity> ctl;
    private float d;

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

    private SharedPreferences banco() { return app.getSharedPreferences(JuegoBanco.ARCHIVO, 0); }
    private MainActivity act() { return ctl.get(); }
    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(act()).juego(); }
    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }
    private void pide(boolean bien, String que, Object... datos) { if (!bien) mal.add(String.format(Locale.ROOT, que, datos)); }

    private void pantalla(String idioma, float letra, String q) {
        limpiar();
        RuntimeEnvironment.setFontScale(letra);
        RuntimeEnvironment.setQualifiers(idioma + "-" + q + "-420dpi");
        d = app.getResources().getDisplayMetrics().density;
    }

    private JuegoMesa mesa(int tablero, String tema, String idioma, float letra, String q, int turno) {
        pantalla(idioma, letra, q);
        JuegoMedidasArnes.Lado yo = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", "7,6", false), suyo = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0100", "9,3", false);
        yo.ganadas = 1;
        assertNotNull(JuegoMedidasArnes.estado(app, 25, turno == H ? JuegoPartida.FASE_DECIDIR : JuegoPartida.FASE_ROBAR, turno, false, 2, H, yo, suyo));
        banco().edit().putInt("tableros", 6).putInt("tablero", tablero).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, "on").commit();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(act()).mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(act());
        JuegoVistaArnes.pasar(60);
        return juego().mesa;
    }

    private JuegoPantalla juegoEn(int cual, String idioma, float letra, String q, int creditos) {
        pantalla(idioma, letra, q);
        banco().edit().putInt("creditos", creditos).commit();
        Prefs.get(app).edit().putString(Prefs.THEME, "noche").commit();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(act()).mostrar(cual);
        JuegoVistaArnes.disponer(act());
        return juego();
    }

    /** La ventana cambia de tamano sin que Android rehaga la actividad. */
    private void enElSitio(String q) {
        RuntimeEnvironment.setQualifiers("es-rMX-" + q + "-420dpi");
        Configuration cfg = new Configuration(app.getResources().getConfiguration());
        MainActivity m = act();
        m.getResources().updateConfiguration(cfg, app.getResources().getDisplayMetrics());
        m.onConfigurationChanged(cfg);
        m.getWindow().getDecorView().dispatchConfigurationChanged(cfg);
        JuegoVistaArnes.idle();
    }

    private static int linea(TextView t) { return JuegoMedidasArnes.enPantalla(t).top + t.getBaseline(); }

    private static float letraAlta(TextView t) { return 0.711f * t.getTextSize(); }

    // ------------------------------------------------------------------ la barra del Vintage

    @Test
    public void losRotulosDeLaBarraNoTocanElBurleteNiSusNumeros() {
        for (String q : new String[]{TAPA, GIRO, FLIP, CHICO, FOLD, VUELTO}) for (float letra : new float[]{1f, 1.3f}) for (String idioma : new String[]{"es-rMX", "en", "de"}) {
            JuegoMesa m = mesa(VINTAGE, "estelar", idioma, letra, q, H);
            String cual = q + " " + idioma + " " + letra;
            TextView ronda = (TextView) ((LinearLayout) m.cifraRonda.getParent()).getChildAt(0), apuesta = (TextView) m.datoApuesta.getChildAt(0);
            int arriba = JuegoMedidasArnes.enPantalla(m).top;
            for (TextView t : new TextView[]{ronda, apuesta}) {
                float aire = (linea(t) - arriba - letraAlta(t)) / d - ORILLA;
                pide(aire >= 4f, "%s «%s»: %.1f dp hasta el burlete", cual, t.getText(), aire);
                View numero = t == ronda ? m.cifraRonda : m.cifraApuesta;
                float bajo = (JuegoMedidasArnes.enPantalla(numero).top - linea(t)) / d;
                pide(bajo >= 2f, "%s «%s»: %.1f dp hasta su numero", cual, t.getText(), bajo);
            }
            pide(linea(ronda) == linea(apuesta), "%s: los dos rotulos, a %d y %d", cual, linea(ronda), linea(apuesta));
        }
        nadaMal();
    }

    @Test
    public void laCosturaDelCentroNoCruzaLaBarra() {
        for (String tema : new String[]{"estelar", "noche"}) {
            JuegoMesa m = mesa(VINTAGE, tema, "es-rMX", 1f, TAPA, H);
            Bitmap b = JuegoVistaArnes.foto(act());
            Rect en = JuegoMedidasArnes.enPantalla(m);
            int cx = en.centerX();
            double peor = 1;
            for (int y = en.top + Math.round(9 * d); y < en.top + Math.round(22 * d); y++) for (int x = cx - 2; x <= cx + 5; x++) {
                peor = Math.max(peor, JuegoMedidasArnes.razon(JuegoMedidasArnes.lum(b.getPixel(x, y)), JuegoMedidasArnes.lum(b.getPixel(x - 1, y))));
            }
            pide(peor < 1.12, "%s: en la barra, un canto de %.2f:1 en el centro", tema, peor);
        }
        nadaMal();
    }

    @Test
    public void abandonarVaEnElCentroDeSuPastillaEnLosTresTableros() {
        for (int tablero : new int[]{CLASICO, VINTAGE, ZEN}) for (String idioma : new String[]{"es-rMX", "de"}) for (float letra : new float[]{1f, 1.3f}) for (String q : new String[]{FLIP, TAPA}) {
            JuegoMesa m = mesa(tablero, "estelar", idioma, letra, q, H);
            TextView t = m.abandonar;
            // La cara de la pastilla: 28 dp, 6 mas abajo que el centro de la vista; la de la tecla del Vintage, sin su marco ni su faldon
            float arriba = JuegoMedidasArnes.enPantalla(t).top + 16 * d, abajo = arriba + 28 * d;
            if (tablero == VINTAGE) { arriba += 1.6f * d; abajo -= 3.1f * d; }
            float centro = linea(t) - letraAlta(t) / 2f, fuera = (centro - (arriba + abajo) / 2f) / d;
            pide(Math.abs(fuera) <= 1f, "tablero %d %s %s %.1f: el rotulo, %.1f dp por debajo del centro", tablero, idioma, q, letra, fuera);
            Rect tinta = new Rect();
            t.getPaint().getTextBounds(t.getText().toString(), 0, t.length(), tinta);
            pide(linea(t) + tinta.bottom <= abajo, "tablero %d %s %s %.1f: la letra se sale por abajo %.1f dp", tablero, idioma, q, letra, (linea(t) + tinta.bottom - abajo) / d);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ las zonas del Vintage

    @Test
    public void losAccesosNoSeMontanEnElCanalDeLuz() {
        for (String q : new String[]{GIRO, "w800dp-h411dp-land", "w1000dp-h500dp-land"}) {
            JuegoMesa m = mesa(VINTAGE, "arena", "es-rMX", 1f, q, H);
            JuegoTablero p = m.panel[H];
            Rect zona = JuegoMedidasArnes.enPantalla(p);
            for (JuegoAcceso a : m.acceso) {
                if (!a.enPanel()) continue;
                Rect v = JuegoMedidasArnes.enPantalla(a, a.rectCristal()), toca = JuegoMedidasArnes.enPantalla(a);
                pide(v.top - zona.top >= 15 * d && zona.right - v.right >= 15 * d, "%s: a %.1f dp de arriba y %.1f del lado", q, (v.top - zona.top) / d, (zona.right - v.right) / d);
                pide(!Rect.intersects(v, JuegoMedidasArnes.enPantalla(p, p.rectVisor())), "%s: pisa el lector", q);
                pide(p.rectEstado() == null || !Rect.intersects(v, JuegoMedidasArnes.enPantalla(p, p.rectEstado())), "%s: pisa el estado", q);
                pide(!Rect.intersects(toca, JuegoMedidasArnes.enPantalla(p, p.rectNombre())), "%s: pisa el nombre", q);
                pide(toca.width() >= 48 * d - 1 && toca.height() >= 48 * d - 1, "%s: mide menos de 48 dp", q);
            }
            if (q.equals(GIRO)) assertTrue(q, m.acceso[0].enPanel() && m.acceso[0].getVisibility() == View.VISIBLE);
        }
        nadaMal();
    }

    @Test
    public void lasOpcionesDeLaHojaDeSignoNoTocanSuMarcoEnElPlegable() {
        for (String q : new String[]{FOLD, VUELTO}) for (float letra : new float[]{1f, 1.3f}) {
            JuegoMesa m = mesa(VINTAGE, "estelar", "es-rMX", letra, q, H);
            m.cartas[2].performClick();
            JuegoVistaArnes.pasar(600);
            JuegoVistaArnes.disponer(act());
            Rect hoja = JuegoMedidasArnes.enPantalla(m.signo);
            hoja.bottom -= m.ui().sombraPx;
            for (View v : new View[]{m.signoMas, m.signoMenos}) {
                Rect r = JuegoMedidasArnes.enPantalla(v);
                float arriba = (r.top - hoja.top) / d - 5.6f, abajo = (hoja.bottom - r.bottom) / d - 5.6f;
                pide(arriba >= 4f && abajo >= 4f, "%s %.1f: a %.1f y %.1f dp del marco", q, letra, arriba, abajo);
            }
            pide(m.signoMasCarta.getWidth() >= 48 * d - 1, "%s %.1f: la carta mide %.1f dp", q, letra, m.signoMasCarta.getWidth() / d);
            pide(hoja.top >= JuegoMedidasArnes.enPantalla(m.panel[H]).bottom - m.ui().sombraPx, "%s %.1f: la hoja sube sobre la zona", q, letra);
        }
        nadaMal();
    }

    /** Los roces de la mesa se notan lo mismo en un tema casi negro que en uno oscuro, y no salen de su burlete. */
    @Test
    public void losRocesNoSonPelosNiCruzanElBurlete() {
        d = 2.625f;
        int w = 1079, h = 2520;
        for (Themes.Theme t : Themes.ALL) {
            if (t.id.equals(Themes.CONTRASTE.id)) continue;
            AppPalette pal = JuegoRetro.paleta(new AppPalette(t));
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            cv.drawColor(pal.bg);
            new JuegoRetro(pal, d).mesa(cv, w, h, new RectF(), false);
            double base = JuegoMedidasArnes.lum(pal.bg), dentro = 1, fuera = 1;
            int m = Math.round(20 * d);
            for (int y = m; y < h - m; y++) for (int x = m; x < w - m; x++) dentro = Math.max(dentro, JuegoMedidasArnes.razon(base, JuegoMedidasArnes.lum(b.getPixel(x, y))));
            for (int y = 0; y < h; y++) for (int x : new int[]{0, 1, 2, w - 3, w - 2, w - 1}) fuera = Math.max(fuera, JuegoMedidasArnes.razon(base, JuegoMedidasArnes.lum(b.getPixel(x, y))));
            pide(dentro <= 2.0, "%s: un roce a %.2f:1", t.id, dentro);
            pide(fuera <= 1.35, "%s: por fuera del burlete, %.2f:1", t.id, fuera);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ el lector del Vintage en ventanas raras

    private static float campo(JuegoTablero t, String n) throws Exception {
        Field f = JuegoTablero.class.getDeclaredField(n);
        f.setAccessible(true);
        return f.getFloat(t);
    }

    private static void medir(JuegoMesa m, int w, int h) {
        m.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        m.layout(0, 0, w, h);
    }

    @Test
    public void enUnaVentanaBajisimaNadaSePisaAlrededorDelLector() throws Exception {
        for (String cartas : new String[]{"7,6,4", "10,9,8"}) {
            JuegoMesa m = mesa(VINTAGE, "noche", "es-rMX", 1f, FLIP, H);
            for (int alto = 240; alto <= 960; alto += 10) for (int ancho = 320; ancho <= 1000; ancho += 10) {
                medir(m, Math.round(ancho * d), Math.round(alto * d));
                for (int j = 0; j < 2; j++) {
                    JuegoTablero p = m.panel[j];
                    String cual = ancho + "x" + alto + (j == H ? " yo" : " el");
                    RectF lector = p.rectVisor(), total = p.rectContador(), brillo = p.rectDestello(), estado = p.rectEstado();
                    float tam = campo(p, "tamAyuda"), x = campo(p, "xAyuda"), y = campo(p, "yAyuda");
                    Paint letra = new Paint();
                    letra.setTextSize(tam);
                    RectF ayuda = new RectF(x, y - 0.71f * tam, x + letra.measureText("12"), y);
                    pide(total.top >= lector.top + 2 * d && total.bottom <= lector.bottom - 2 * d, "%s: el total %s se sale del lector %s", cual, total, lector);
                    pide(brillo == null || (lector.left <= brillo.left && brillo.right <= lector.right + 1), "%s: el destello se sale", cual);
                    if (brillo != null) {
                        pide(!RectF.intersects(brillo, ayuda), "%s: el destello pisa la cifra normal", cual);
                        pide(!RectF.intersects(brillo, total), "%s: el destello pisa el total", cual);
                    }
                    pide(ayuda.left >= total.right, "%s: la cifra normal pisa el total", cual);
                    if (estado != null) pide(!RectF.intersects(estado, lector), "%s: el estado pisa el lector", cual);
                    if (p.conRondas()) for (int i = 0; i < 3; i++) {
                        RectF r = p.rectRonda(i);
                        if (r.width() < 1) continue;
                        pide(!RectF.intersects(r, lector), "%s: el lector tapa las rondas", cual);
                        pide(r.width() >= 3 * d, "%s: una ronda de %.1f dp", cual, r.width() / d);
                    }
                    for (int i = 0; i < 4; i++) if (p.rectDorso(i) != null) pide(!RectF.intersects(p.rectDorso(i), lector), "%s: el lector tapa la mano", cual);
                }
            }
            if (mal.size() > 40) mal.subList(40, mal.size()).clear();
        }
        nadaMal();
    }

    @Test
    public void enUnaTabletaEnVerticalElNumeroNormalSigueJuntoAlTotal() throws Exception {
        for (String q : new String[]{"w800dp-h1280dp-port", "w700dp-h1100dp-port", "w600dp-h960dp-port"}) {
            JuegoTablero p = mesa(VINTAGE, "noche", "es-rMX", 1f, q, H).panel[H];
            float fin = p.rectContador().right, hueco = (campo(p, "xAyuda") - fin) / d;
            pide(hueco <= 60, "%s: a %.0f dp del total", q, hueco);
            pide(p.rectVisor().width() <= p.rectEstado().width() + 1, "%s: la tesela de estado, mas estrecha que el lector", q);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ el Classic

    /** El contraste de una tinta con lo que rodea sus trazos: el anillo de 2 a 5 px. */
    private static double anillo(Bitmap b, Rect z) {
        int tinta = JuegoMedidasArnes.medir(b, z).tinta, w = z.width() + 12, h = z.height() + 12;
        boolean[][] es = new boolean[h][w];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = b.getPixel(z.left - 6 + x, z.top - 6 + y);
            int dr = ((c >> 16) & 255) - ((tinta >> 16) & 255), dg = ((c >> 8) & 255) - ((tinta >> 8) & 255), db = (c & 255) - (tinta & 255);
            es[y][x] = dr * dr + dg * dg + db * db < 22 * 22;
        }
        double suma = 0;
        int n = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int cerca = 99;
            for (int v = -5; v <= 5; v++) for (int u = -5; u <= 5; u++) {
                if (y + v >= 0 && y + v < h && x + u >= 0 && x + u < w && es[y + v][x + u]) cerca = Math.min(cerca, Math.abs(u) + Math.abs(v));
            }
            if (cerca < 3 || cerca > 5) continue;
            suma += JuegoMedidasArnes.lum(b.getPixel(z.left - 6 + x, z.top - 6 + y));
            n++;
        }
        return n == 0 ? 0 : JuegoMedidasArnes.razon(JuegoMedidasArnes.lum(tinta), suma / n);
    }

    @Test
    public void lasCifrasDelClassicSeLeenSobreElPanelEncendido() {
        for (String tema : new String[]{"sith", "noche", "imperial", "datapad"}) for (String q : new String[]{FLIP, FOLD, TAPA, GIRO}) for (int turno : new int[]{H, EL}) {
            JuegoMesa m = mesa(CLASICO, tema, "es-rMX", 1f, q, turno);
            m.parar();
            Bitmap b = JuegoVistaArnes.foto(act());
            for (int i = 0; i < 2; i++) {
                RectF r = m.panel[turno].rectHuecoAhora(i);
                double c = anillo(b, JuegoMedidasArnes.enPantalla(m.panel[turno], JuegoMedidasArnes.zonaCifra(r, true, d)));
                pide(c >= 4.5, "%s %s turno %d carta %d: la cifra, a %.2f:1", tema, q, turno, i, c);
                if (r.height() < 60 * d) continue;       // en una carta pequena el numero normal es de un pixel de grueso: no hay nucleo que medir
                c = anillo(b, JuegoMedidasArnes.enPantalla(m.panel[turno], JuegoMedidasArnes.zonaAyuda(r, d)));
                pide(c >= 4.5, "%s %s turno %d carta %d: el numero normal, a %.2f:1", tema, q, turno, i, c);
            }
            if (!q.equals(FOLD) || turno != H) continue;
            m.cartas[2].performClick();
            JuegoVistaArnes.pasar(600);
            b = JuegoVistaArnes.foto(act());
            Rect z = JuegoMedidasArnes.enPantalla(m.signoCancelar);
            z.top = linea(m.signoCancelar) - Math.round(letraAlta(m.signoCancelar));
            z.bottom = linea(m.signoCancelar);
            z.right -= m.signoCancelar.getPaddingRight();
            double c = anillo(b, z);
            pide(c >= 4.5, "%s: «Cancelar», a %.2f:1", tema, c);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ la tienda, el vestibulo y las reglas

    private static List<TextView> textos(View v) {
        List<TextView> out = new ArrayList<>();
        for (View x : JuegoVistaArnes.todas(v)) if (x instanceof TextView) out.add((TextView) x);
        return out;
    }

    @Test
    public void lasDescripcionesDeLosTablerosCabenEnDosLineas() {
        for (String q : new String[]{FLIP, FOLD}) {
            JuegoTienda t = juegoEn(JuegoPantalla.TIENDA, "es-rMX", 1f, q, 900).tienda;
            for (int i = 0; i < JuegoBanco.TABLEROS; i++) for (TextView x : textos(t.filaTablero[i])) {
                if (x.getText().toString().equals(app.getString(JuegoTienda.QUE_TABLERO[i]))) pide(x.getLineCount() <= 2, "%s: «%s» en %d lineas", q, x.getText(), x.getLineCount());
            }
            t.filaTablero[VINTAGE].performClick();
            JuegoVistaArnes.pasar(500);
            JuegoVistaArnes.disponer(act());
            pide(!q.equals(FOLD) || t.hojaHace.getLineCount() <= 2, "%s, en la hoja: %d lineas", q, t.hojaHace.getLineCount());
        }
        nadaMal();
    }

    @Test
    public void conLaLetraAlDobleLaHojaDeCompraEnsenaElPrecioYNoParteNingunaPalabra() {
        for (String idioma : new String[]{"es-rMX", "en", "de"}) for (String q : new String[]{TAPA, CHICO, FLIP}) for (float letra : new float[]{1f, 1.3f, 2f}) for (int que = 0; que < 2; que++) {
            JuegoTienda t = juegoEn(JuegoPantalla.TIENDA, idioma, letra, q, 900).tienda;
            if (que == 0) t.filaTablero[q.equals(TAPA) ? ZEN : VINTAGE].performClick();
            else t.cartas.get(8).performClick();
            JuegoVistaArnes.pasar(500);
            JuegoVistaArnes.disponer(act());
            String cual = idioma + " " + q + " " + letra + (que == 0 ? " tablero" : " carta");
            Rect hoja = JuegoMedidasArnes.enPantalla(t.hoja);
            for (View v : new View[]{t.hojaPrecio, t.hojaQueda, t.hojaComprar, t.hojaCancelar}) {
                Rect r = JuegoMedidasArnes.enPantalla(v);
                boolean seVe = hoja.contains(r);
                for (View p = v; p != t.hoja; p = (View) p.getParent()) if (p instanceof ScrollView) seVe &= JuegoMedidasArnes.enPantalla(p).contains(r);
                pide(seVe && r.height() > 0, "%s: %s no esta a la vista", cual, v == t.hojaPrecio ? "el precio" : v == t.hojaQueda ? "lo que queda" : "un boton");
            }
            Rect titulo = JuegoMedidasArnes.enPantalla(t.hojaTitulo);
            pide(titulo.top >= 51 * d, "%s: el nombre se mete bajo el marcador (%.0f dp)", cual, titulo.top / d);
            for (View p = t.hojaTitulo; p != t.hoja; p = (View) p.getParent()) if (p instanceof ScrollView) {
                pide(titulo.bottom <= JuegoMedidasArnes.enPantalla(p).bottom, "%s: el nombre de lo que se compra no se ve entero", cual);
            }
            View dentro = t.hoja.getChildAt(0);          // hasta con la letra al 130 % la explicacion se ve entera, sin deslizar
            if (letra < 1.5f && dentro instanceof ScrollView) pide(!dentro.canScrollVertically(1), "%s: hay que deslizar para leerlo todo", cual);
            for (TextView x : new TextView[]{t.hojaTitulo, t.hojaHace}) {
                Layout l = x.getLayout();
                for (int i = 0; i < l.getLineCount() - 1; i++) {
                    char fin = x.getText().charAt(l.getLineEnd(i) - 1);
                    pide(fin == ' ' || fin == '-' || fin == '\n', "%s: «%s» se parte tras «%s»", cual, x.getText(), x.getText().subSequence(0, l.getLineEnd(i)));
                }
            }
        }
        nadaMal();
    }

    @Test
    public void conLaLetraAlDobleNiLosRotulosDelVestibuloNiElTituloDeLasReglasSeCortan() {
        for (String idioma : new String[]{"es-rMX", "en", "de"}) for (String q : new String[]{FLIP, CHICO, TAPA}) for (int cual : new int[]{JuegoPantalla.VESTIBULO, JuegoPantalla.REGLAS, JuegoPantalla.TIENDA, JuegoPantalla.MAZO}) {
            JuegoPantalla j = juegoEn(cual, idioma, 2f, q, 900);
            for (TextView t : textos(j)) {
                Layout l = t.getLayout();
                if (l == null || !t.isShown()) continue;
                for (int i = 0; i < l.getLineCount(); i++) pide(l.getEllipsisCount(i) == 0, "%s %s pantalla %d: «%s» sale cortado", idioma, q, cual, t.getText());
            }
        }
        nadaMal();
    }

    @Test
    public void lasReglasNoSeContradicenSobreLoQueCuentaElModoZen() {
        String[][] dice = {{"es-rMX", "racha", "no cuentan"}, {"en", "streak", "do not count"}, {"de", "Serie", "zählen nicht als"}};
        for (String[] i : dice) {
            pantalla(i[0], 1f, FLIP);
            String s = app.createConfigurationContext(app.getResources().getConfiguration()).getString(R.string.juego_reglas_9);
            pide(s.contains(i[1]) && !s.contains(i[2]), "%s: %s", i[0], s);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ lo que se perdia al cambiar de ancho en el sitio

    @Test
    public void unDialogoDeLosAjustesConLoEscritoSigueAlDesplegarYLaPantallaSeRehaceAlCerrarlo() throws Exception {
        pantalla("es-rMX", 1f, "w360dp-h780dp-port");
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(act());
        MainActivity antes = act();
        antes.onWindowFocusChanged(true);
        Method f = MainActivity.class.getDeclaredMethod("showShortcutsDialog");
        f.setAccessible(true);
        f.invoke(antes);
        JuegoVistaArnes.idle();
        Dialog dialogo = ShadowDialog.getLatestDialog();
        EditText campo = null;
        for (View v : JuegoVistaArnes.todas(dialogo.getWindow().getDecorView())) if (v instanceof EditText) campo = (EditText) v;
        campo.setText("nos vemos a las ocho");
        antes.onWindowFocusChanged(false);               // el foco es del dialogo: es lo que hace el sistema al abrirlo
        enElSitio(FOLD);
        assertSame("la actividad no se rehace", antes, act());
        assertFalse(antes.isDestroyed());
        assertTrue(dialogo.isShowing());
        assertEquals("nos vemos a las ocho", campo.getText().toString());
        dialogo.dismiss();
        antes.onWindowFocusChanged(true);
        JuegoVistaArnes.idle();
        assertTrue("al cerrarlo si: los ajustes se reparten para el ancho nuevo", antes.isDestroyed());
        assertNotSame(antes, act());
        MainActivity nueva = act();
        nueva.onWindowFocusChanged(true);
        JuegoVistaArnes.idle();
        assertFalse("y una sola vez", nueva.isDestroyed());
    }

    private String cabecera(JuegoTienda t) {
        return t.nota.getVisibility() + " " + t.nota.getText() + " " + t.nota.getCurrentTextColor() + " " + t.irMazo.getVisibility() + " " + t.aJugar.getVisibility();
    }

    @Test
    public void loQueDiceLaCabeceraDeLaTiendaSigueAlCambiarDeAncho() {
        String[] casos = {"carta", "tablero", "puesto", "falta doble", "falta tablero", "nada"};
        for (String caso : casos) for (int rehacer = 0; rehacer < 2; rehacer++) {
            int tengo = caso.equals("falta doble") ? 130 : caso.equals("falta tablero") ? 200 : 900;
            JuegoTienda t = juegoEn(JuegoPantalla.TIENDA, "es-rMX", 1f, "w360dp-h780dp-port", tengo).tienda;
            if (caso.equals("carta") || caso.equals("falta doble")) t.cartas.get(caso.equals("carta") ? 1 : 7).performClick();
            if (caso.equals("tablero") || caso.equals("puesto") || caso.equals("falta tablero")) t.filaTablero[VINTAGE].performClick();
            if (t.hojaAbierta()) t.hojaComprar.performClick();
            JuegoVistaArnes.pasar(900);
            if (caso.equals("puesto")) t.filaTablero[CLASICO].performClick();
            JuegoVistaArnes.pasar(900);
            int queda = JuegoBanco.creditos(app);
            String antes = cabecera(t);
            assertEquals(caso, !caso.equals("nada"), t.nota.getVisibility() == View.VISIBLE);
            if (rehacer == 0) enElSitio(FOLD);
            else {
                Bundle b = new Bundle();
                ctl.pause().saveInstanceState(b).stop().destroy();
                RuntimeEnvironment.setQualifiers("es-rMX-" + FOLD + "-420dpi");
                ctl = Robolectric.buildActivity(MainActivity.class).setup(b);
            }
            JuegoVistaArnes.disponer(act());
            JuegoTienda otra = juego().tienda;
            assertNotSame(t, otra);
            pide(antes.equals(cabecera(otra)), "%s, %s: antes «%s», despues «%s»", caso, rehacer == 0 ? "en el sitio" : "rehecha", antes, cabecera(otra));
            pide(otra.pagina() != null && JuegoBanco.creditos(app) == queda, "%s: los creditos cambian", caso);
        }
        nadaMal();
    }

    @Test
    public void unAvisoGuardadoQueYaNoEsVerdadOVieneRotoNoSeDice() {
        JuegoPantalla j = juegoEn(JuegoPantalla.TIENDA, "es-rMX", 1f, FLIP, 900);
        for (String que : new String[]{"", ":", "compra:", "compra:n1", "compra:zz", "tablero:1", "puesto:7", "faltan:0", "faltan:-1", "falta:n1", "falta:p1", "otra:1", "tablero:x"}) {
            Bundle b = new Bundle();
            b.putInt("juego_pantalla", JuegoPantalla.TIENDA);
            b.putString("juego_aviso", que);
            JuegoPantalla p = new JuegoPantalla(act(), AppPalette.of(act()), b);
            pide(p.tienda != null && p.tienda.nota.getVisibility() != View.VISIBLE && p.tienda.irMazo.getVisibility() != View.VISIBLE, "con «%s» dice «%s»", que, p.tienda == null ? "-" : p.tienda.nota.getText());
        }
        assertNull(j.tienda.hojaDe());
        nadaMal();
    }
}
