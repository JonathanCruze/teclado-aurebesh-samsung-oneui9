package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Lo que se ve en la app de ajustes cuando el sitio aprieta: letra del sistema grande, telefono estrecho, aleman,
 * filas atenuadas en los ocho temas y las dos columnas del plegable. Con {@code -Dfotos.dir=<carpeta>} deja ademas la
 * captura de cada caso.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-sw411dp-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AjustesEncajeTest {

    @Before
    public void setUp() { AjustesApoyo.limpio(true); }

    @After
    public void tearDown() {
        RuntimeEnvironment.setFontScale(1f);
        RuntimeEnvironment.setQualifiers("es-rMX-sw411dp-w411dp-h914dp-xhdpi");
    }

    private MainActivity abrir(String lang, int wDp, int hDp, float font, String page) {
        RuntimeEnvironment.setQualifiers(lang + "-sw" + Math.min(wDp, hDp) + "dp-w" + wDp + "dp-h" + hDp + "dp-xhdpi");
        RuntimeEnvironment.setFontScale(font);
        AjustesApoyo.limpio(true);
        if (!lang.startsWith("es")) Prefs.setLanguage(AjustesApoyo.app(), lang.substring(0, 2));
        return AjustesApoyo.crear(page, wDp * 2, hDp * 2);
    }

    /** True si el texto se ve entero: ni puntos suspensivos ni lineas que no caben en su caja. */
    private static boolean entero(TextView t) {
        Layout l = t.getLayout();
        if (l == null) return true;
        for (int i = 0; i < l.getLineCount(); i++) if (l.getEllipsisCount(i) > 0) return false;
        int max = t.getMaxLines() > 0 ? t.getMaxLines() : Integer.MAX_VALUE;
        if (l.getLineCount() > max) return false;
        return l.getHeight() + t.getPaddingTop() + t.getPaddingBottom() <= t.getHeight() + 2;
    }

    private static TextView chip(MainActivity a, String label) {
        for (View v : AjustesApoyo.todas(a.getWindow().getDecorView())) {
            if (v instanceof TextView && v.isShown() && v.hasOnClickListeners() && label.contentEquals(((TextView) v).getText())) return (TextView) v;
        }
        return null;
    }

    /**
     * "Modo a una mano": Desactivado / Izquierda / Derecha. Con la letra del sistema al 130 % "Desactivado" no cabe a
     * su tamaño en el boton (un tercio de la tarjeta): la fila encoge la letra en vez de dejarlo en "Desactivad".
     */
    @Test
    public void desactivadoCabeEnSuBotonConLetraGrande() {
        MainActivity a = abrir("es-rMX", 411, 914, 1.3f, MainActivity.PAGE_SIZE);
        AjustesApoyo.guardar(AjustesApoyo.dibujar(a, 822, 1828), "opciones_letra130.png");
        TextView off = chip(a, a.getString(R.string.nav_hand_off));
        assertNotNull(off);
        assertTrue("«" + off.getText() + "» sale cortado en su boton con la letra al 130 % (" + off.getLayout().getLineCount()
                + " lineas en un boton de una)", entero(off));
    }

    /**
     * Accesos rapidos: en un telefono de 360 dp "Portapapeles" no cabe a su tamaño en la casilla (se partia
     * "Portapape-les") y en aleman con letra grande "Zwischenablage" necesitaba tres lineas en una casilla de dos y
     * perdia el final. Una palabra sola va en una linea, salvo que traiga su guion opcional.
     */
    @Test
    public void losAccesosRapidosNoPartenNiCortanSuRotulo() {
        List<String> fallos = new ArrayList<>();
        Object[][] casos = {{"es-rMX", 360, 780, 1f}, {"es-rMX", 411, 914, 1.3f}, {"de-rDE", 360, 780, 1.3f}};
        for (Object[] c : casos) {
            MainActivity a = abrir((String) c[0], (Integer) c[1], (Integer) c[2], (Float) c[3], null);
            AjustesApoyo.guardar(AjustesApoyo.dibujar(a, (Integer) c[1] * 2, (Integer) c[2] * 2), "accesos_" + ((String) c[0]).substring(0, 2) + "_" + c[1] + "dp_letra" + Math.round((Float) c[3] * 100) + ".png");
            for (Object tile : (List<?>) AjustesApoyo.campo(a, "quickTiles")) {
                for (View v : AjustesApoyo.todas((View) tile)) {
                    if (!(v instanceof TextView)) continue;
                    TextView t = (TextView) v;
                    String s = SettingsSearch.plain(t.getText().toString());
                    Layout l = t.getLayout();
                    boolean unaPalabra = s.indexOf(' ') < 0 && s.indexOf('-') < 0;
                    if (!entero(t)) fallos.add(c[0] + " " + c[1] + " dp letra " + c[3] + ": «" + s + "» cortado (" + l.getLineCount() + " lineas, caben " + t.getMaxLines() + ")");
                    else if (unaPalabra && l.getLineCount() > 1 && t.getText().toString().indexOf('\u00AD') < 0) fallos.add(c[0] + " " + c[1] + " dp letra " + c[3] + ": «" + s + "» partido en " + l.getLineCount() + " lineas");
                }
            }
            a.finish();
        }
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * El indice de secciones y el titulo de la pagina caben enteros con cuatro secciones y letra grande, tambien en
     * aleman y en ingles (el indice repartia el ancho a partes iguales y cortaba: "Vibrati…", "Wisch…", "Tasten…").
     */
    @Test
    public void elIndiceDeSeccionesCabe() {
        List<String> fallos = new ArrayList<>();
        Object[][] casos = {{"es-rMX", 360, 780, 1.3f}, {"de-rDE", 360, 780, 1.3f}, {"de-rDE", 411, 914, 1.3f}, {"en-rUS", 360, 780, 1.3f}};
        for (Object[] c : casos) {
            for (String page : new String[]{MainActivity.PAGE_TOUCH, MainActivity.PAGE_KEYS, MainActivity.PAGE_PRIVACY, MainActivity.PAGE_HELP}) {
                MainActivity a = abrir((String) c[0], (Integer) c[1], (Integer) c[2], (Float) c[3], page);
                LinearLayout index = (LinearLayout) AjustesApoyo.campo(a, "pageIndex");
                boolean mal = false;
                for (int i = 0; i < index.getChildCount(); i++) {
                    TextView t = (TextView) index.getChildAt(i);
                    if (index.isShown() && !entero(t)) {
                        mal = true;
                        fallos.add(c[0] + " " + c[1] + " dp letra " + c[3] + ", " + page + ": «" + t.getText() + "» no cabe en el indice");
                    }
                }
                TextView title = (TextView) AjustesApoyo.campo(a, "pageTitle");
                if (!entero(title)) fallos.add(c[0] + " " + c[1] + " dp letra " + c[3] + ", " + page + ": el titulo «" + title.getText() + "» sale con puntos suspensivos");
                if (page.equals(MainActivity.PAGE_TOUCH)) AjustesApoyo.guardar(AjustesApoyo.dibujar(a, (Integer) c[1] * 2, (Integer) c[2] * 2),
                        "indice_" + ((String) c[0]).substring(0, 2) + "_" + c[1] + "dp_letra" + Math.round((Float) c[3] * 100) + ".png");
                a.finish();
            }
        }
        assertTrue(fallos.size() + " rotulos cortados:\n" + String.join("\n", fallos), fallos.isEmpty());
    }

    private static int moda(Bitmap b, int l, int t, int r, int bt) {
        java.util.HashMap<Integer, int[]> n = new java.util.HashMap<>();
        int best = 0, bestN = 0;
        for (int y = Math.max(0, t); y < Math.min(b.getHeight(), bt); y += 2) {
            for (int x = Math.max(0, l); x < Math.min(b.getWidth(), r); x += 2) {
                int c = b.getPixel(x, y);
                int[] k = n.get(c);
                if (k == null) { k = new int[1]; n.put(c, k); }
                if (++k[0] > bestN) { bestN = k[0]; best = c; }
            }
        }
        return best;
    }

    /**
     * Filas atenuadas (volumen sin sonido, intensidad sin vibracion, correccion sin sugerencias, estela sin deslizar):
     * el titulo, que dice QUE ajuste es el que no responde, se lee al menos a 3:1 en los ocho temas (con toda la fila
     * al 42 % de opacidad quedaba entre 1,8:1 y 2,9:1 en cinco de ellos).
     */
    @Test
    public void elTituloDeUnaFilaAtenuadaSeLee() {
        List<String> fallos = new ArrayList<>();
        for (Themes.Theme th : Themes.ALL) {
            AjustesApoyo.limpio(true);
            Prefs.get(AjustesApoyo.app()).edit().putString(Prefs.THEME, th.id).putBoolean(Prefs.SOUND, false).putBoolean(Prefs.VIBRATE, false).commit();
            MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_TOUCH, 822, 1828);
            Bitmap shot = AjustesApoyo.dibujar(a, 822, 1828);
            if (th == Themes.SANTUARIO || th == Themes.ESTELAR) AjustesApoyo.guardar(shot, "atenuadas_" + th.id + ".png");
            MainActivity.Row volumen = a.findRow(MainActivity.PAGE_TOUCH, "aj_volume");
            TextView titulo = null;
            for (View v : AjustesApoyo.todas(volumen.view)) {
                if (v instanceof TextView && a.getString(R.string.aj_volume).contentEquals(((TextView) v).getText())) titulo = (TextView) v;
            }
            assertNotNull(titulo);
            float alpha = 1f;
            for (View p = titulo; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) alpha *= p.getAlpha();
            int x = AjustesApoyo.izquierda(titulo), y = AjustesApoyo.arriba(titulo);
            int bg = moda(shot, x, y, x + titulo.getWidth(), y + titulo.getHeight());
            int fg = titulo.getCurrentTextColor();
            int mix = Color.rgb(Math.round(Color.red(fg) * alpha + Color.red(bg) * (1 - alpha)), Math.round(Color.green(fg) * alpha + Color.green(bg) * (1 - alpha)),
                    Math.round(Color.blue(fg) * alpha + Color.blue(bg) * (1 - alpha)));
            double c = AppPalette.contrast(mix, bg | 0xFF000000);
            if (c < 3.0) fallos.add(String.format(java.util.Locale.ROOT, "%s: «Volumen» atenuado a %.2f:1", th.id, c));
            a.finish();
        }
        assertTrue("el titulo de la fila atenuada no llega a 3:1 en " + fallos.size() + " de 8 temas:\n" + String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * Plegable desplegado: los grupos se reparten en dos columnas de alto parecido, y solo si salen parejas. En
     * Asistente de IA y Aprender Aurebesh hay un bloque corto y otro muy largo (una columna media una decima parte de
     * la otra y media pantalla quedaba vacia): esas paginas van en una sola columna centrada.
     */
    @Test
    public void enElPlegableLasDosColumnasVanParejas() {
        RuntimeEnvironment.setQualifiers("es-rMX-sw750dp-w832dp-h750dp-xhdpi");
        AjustesApoyo.limpio(true);
        List<String> fallos = new ArrayList<>();
        for (String page : AjustesApoyo.PAGINAS) {
            MainActivity a = AjustesApoyo.crear(page, 1664, 1500);
            ViewGroup body = (ViewGroup) ((ViewGroup) AjustesApoyo.campo(a, "pageContent")).getChildAt(0);
            if (body.getChildCount() == 2 && body instanceof LinearLayout && ((LinearLayout) body).getOrientation() == LinearLayout.HORIZONTAL) {
                int l = body.getChildAt(0).getHeight(), r = body.getChildAt(1).getHeight();
                float d = a.getResources().getDisplayMetrics().density;
                if (Math.min(l, r) * 3 < Math.max(l, r)) fallos.add(page + ": izquierda " + Math.round(l / d) + " dp, derecha " + Math.round(r / d) + " dp");
            } else {
                // Una sola columna: centrada y sin estirarse a todo el ancho del plegable
                float d = a.getResources().getDisplayMetrics().density;
                View card = body.getChildAt(body.getChildCount() - 1);
                int w = Math.round(card.getWidth() / d), left = Math.round(AjustesApoyo.izquierda(card) / d);
                if (w > 660) fallos.add(page + ": en una columna, la tarjeta mide " + w + " dp de ancho");
                if (Math.abs(left - (832 - left - w)) > 2) fallos.add(page + ": en una columna, la tarjeta no va centrada (" + left + " dp a la izquierda)");
            }
            if (page.equals(MainActivity.PAGE_AI) || page.equals(MainActivity.PAGE_LEARN)) AjustesApoyo.guardar(AjustesApoyo.dibujar(a, 1664, 1500), "plegable_" + page + ".png");
            a.finish();
        }
        assertTrue("columnas descompensadas (una mide menos de un tercio de la otra):\n" + String.join("\n", fallos), fallos.isEmpty());
    }
}
