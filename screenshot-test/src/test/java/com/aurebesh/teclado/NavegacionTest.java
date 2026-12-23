package com.aurebesh.teclado;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Navegacion de la app: llegar en un paso a UNA cosa concreta y no perderse. El buscador resuelve las 16 tareas de la
 * auditoria con las palabras de la gente y lleva al control exacto (a la vista y resaltado); los accesos rapidos abren su
 * pagina en su control; todos los ajustes siguen existiendo y se alcanzan; sin resultados hay sugerencias; Atras vuelve
 * por donde se vino y al mismo sitio; nada de la principal se desplaza de lado; y lo nuevo que se pulsa mide 48 dp.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NavegacionTest {

    private static final int W = 1233, H = 2742;         // 411 x 914 dp a densidad 3

    private Application app;
    private float dp;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        Prefs.migrate(app);
        dp = app.getResources().getDisplayMetrics().density;
        // Lo normal para quien entra a cambiar algo: el teclado ya esta elegido
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, app.getPackageName() + "/.AurebeshIME");
        animations(1f);                                  // las animaciones duran lo suyo: el resaltado se puede ver y ver irse
    }

    @org.junit.After
    public void tearDown() {
        animations(0f);
    }

    /** Escala de duracion de las animaciones (Robolectric las deja en 0: acabarian nada mas empezar). */
    private static void animations(float scale) {
        try {
            android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, scale);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ------------------------------------------------------------------ ayudas

    private MainActivity create() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class, new Intent(app, MainActivity.class)).setup().get();
        layout(a);
        return a;
    }

    private static void idle() {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(60));
        ShadowLooper.shadowMainLooper().idle();
    }

    private void layout(MainActivity a) {
        layout(a, W, H);
    }

    /**
     * Deja acabar el resaltado en curso. En Robolectric una animacion en marcha adelanta el reloj de golpe, asi que un
     * resaltado a medias haria que el siguiente pareciera terminado antes de poder mirarlo.
     */
    private static void rest() {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(3000));
        ShadowLooper.shadowMainLooper().idle();
    }

    private static void layout(MainActivity a, int w, int h) {
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 3; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
    }

    private static Object field(MainActivity a, String name) {
        try {
            Field f = MainActivity.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(a);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean shown(View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
            if (p.getVisibility() != View.VISIBLE) return false;
        }
        return true;
    }

    /** Opacidad con que se ve una vista dentro de su fila: la suya por la de cada contenedor hasta la fila. */
    private static float effectiveAlpha(View v, View row) {
        float alpha = 1f;
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
            alpha *= p.getAlpha();
            if (p == row) break;
        }
        return alpha;
    }

    private static TextView visibleText(MainActivity a, String s) {
        for (View v : all(a.getWindow().getDecorView())) {
            if (v instanceof TextView && s.equals(((TextView) v).getText().toString()) && shown(v)) return (TextView) v;
        }
        return null;
    }

    private static int topIn(View v, View ancestor) {
        int y = 0;
        for (View p = v; p != null && p != ancestor; p = p.getParent() instanceof View ? (View) p.getParent() : null) y += p.getTop();
        return y;
    }

    private static EditText searchField(MainActivity a) {
        return (EditText) field(a, "searchField");
    }

    /** Filas de resultado a la vista, en orden: cada una lleva en su etiqueta la entrada del buscador que abre. */
    private static List<View> resultRows(MainActivity a) {
        List<View> out = new ArrayList<>();
        for (View v : all((View) field(a, "searchResults"))) {
            if (v.getTag() instanceof SettingsSearch.Entry && shown(v)) out.add(v);
        }
        return out;
    }

    private static List<String> ids(List<View> rows) {
        List<String> out = new ArrayList<>();
        for (View v : rows) out.add(((SettingsSearch.Entry) v.getTag()).id);
        return out;
    }

    /** Teclea en el buscador y devuelve las filas de resultado. */
    private List<View> type(MainActivity a, String query) {
        searchField(a).setText(query);
        idle();
        layout(a);
        return resultRows(a);
    }

    /** True si la vista queda dentro de lo que se ve de la pagina abierta (bajo su barra y por encima del panel de prueba). */
    private static boolean inViewport(MainActivity a, View v) {
        ScrollView page = (ScrollView) field(a, "pageScroll");
        View panel = (View) field(a, "previewPanel");
        int top = topIn(v, page) - page.getScrollY();
        int visibleHeight = page.getHeight() - panel.getHeight();
        return shown(v) && top >= 0 && top < visibleHeight - 40;
    }

    private static boolean highlighted(MainActivity a, View v) {
        AppPalette pal = AppPalette.of(a);
        return v.getBackground() instanceof ColorDrawable && ((ColorDrawable) v.getBackground()).getColor() == pal.pressed;
    }

    /**
     * Comprueba que se llego al control: su pagina abierta, la fila a la vista sin desplazar a mano y resaltada; y que
     * el resaltado se va solo.
     */
    private void assertLanded(MainActivity a, String what, String pageKey, View target) {
        idle();
        layout(a);
        assertEquals(what + ": pagina abierta", pageKey, a.openPageKey());
        assertSame(what + ": la fila resaltada es la del control", target, a.lastHighlighted());
        assertTrue(what + ": el control queda a la vista", inViewport(a, target));
        assertTrue(what + ": el control queda resaltado (fondo " + target.getBackground() + ")", highlighted(a, target));
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(2500));
        assertFalse(what + ": el resaltado se desvanece", highlighted(a, target));
    }

    // ------------------------------------------------------------------ las 16 tareas, desde el buscador

    /** Tarea, pagina y fila (nombre del recurso de su titulo) a la que debe llevar, y lo que la gente teclea para llegar. */
    private static final String[][] TAREAS = {
            {"1 tema o color", MainActivity.PAGE_STYLE, "opt_theme", "tema", "temas", "color", "colores", "modo oscuro", "apariencia", "theme"},
            {"2 mas alto o mas bajo", MainActivity.PAGE_SIZE, "aj_height", "altura", "más grande", "tamaño", "agrandar", "size", "height"},
            {"3 quitar el corrector", MainActivity.PAGE_SMART, "aj_auto_replace", "corrector", "autocorrector", "autocorrección", "autocorrect", "corregir", "ortografia"},
            {"4a sonido", MainActivity.PAGE_TOUCH, "opt_sound", "sonido", "sonidos", "silencio", "sound"},
            {"4b vibracion", MainActivity.PAGE_TOUCH, "opt_vibrate", "vibración", "vibracion", "vibrar", "haptic"},
            {"5 ingles como segundo idioma", MainActivity.PAGE_KEYS, "nav_add_lang_title", "segundo idioma", "agregar idioma", "añadir idioma", "varios idiomas", "bilingue"},
            {"6 fila de numeros", MainActivity.PAGE_KEYS, "top_row_title", "fila de numeros", "fila de números", "números", "number row"},
            {"7a deslizar", MainActivity.PAGE_TOUCH, "opt_glide", "deslizar", "swipe", "glide", "gestos"},
            {"7b color de la estela", MainActivity.PAGE_STYLE, "aj_saber", "estela", "sable", "sable de luz", "rastro", "lightsaber"},
            {"8 palabras aprendidas", MainActivity.PAGE_SMART, "aj_learned_title", "palabras aprendidas", "diccionario personal", "olvidar", "vocabulario", "learned words"},
            {"9 atajo de texto", MainActivity.PAGE_SMART, "aj_shortcuts_title", "atajo", "atajos", "abreviatura", "shortcut", "texto rapido"},
            {"10 partir el teclado", MainActivity.PAGE_SIZE, "opt_split", "dividir", "dividido", "partir", "split", "fold"},
            {"11 una mano", MainActivity.PAGE_SIZE, "nav_hand_title", "una mano", "zurdo", "one hand", "pulgar"},
            {"12 servidor propio de IA", MainActivity.PAGE_AI, "ai_server_title", "servidor", "servidor propio", "api key", "url", "token"},
            {"13 exportar ajustes", MainActivity.PAGE_PRIVACY, "aj_export_settings", "exportar", "respaldo", "copia de seguridad", "backup", "cambiar de telefono"},
            {"14 palabras de Star Wars", MainActivity.PAGE_SMART, "aj_starwars", "star wars", "jedi", "diccionario star wars"},
            {"15 tabla del alfabeto", MainActivity.PAGE_LEARN, "alphabet_title", "alfabeto", "abecedario", "tabla", "alphabet"},
    };

    @Test
    public void lasTareasSeResuelvenDesdeElBuscadorYLlevanAlControlExacto() {
        MainActivity a = create();
        StringBuilder fallos = new StringBuilder();
        for (String[] t : TAREAS) {
            String page = t[1], rowId = t[2];
            MainActivity.Row row = a.findRow(page, rowId);
            assertNotNull(t[0] + ": existe la fila " + rowId, row);
            int primeras = 0;
            for (int q = 3; q < t.length; q++) {
                List<String> found = ids(type(a, t[q]));
                int at = found.indexOf(rowId);
                // A la vista sin desplazar: entre los tres primeros resultados
                if (at < 0 || at > 2) fallos.append('\n').append(t[0]).append(": «").append(t[q]).append("» -> ").append(found);
                if (at == 0) primeras++;
            }
            if (primeras < 2) fallos.append('\n').append(t[0]).append(": solo ").append(primeras).append(" busquedas la ponen la primera");
        }
        assertEquals("busquedas que no llevan a su ajuste", "", fallos.toString());

        // Tocar el resultado lleva al control exacto: dos busquedas distintas por tarea
        for (String[] t : TAREAS) {
            for (int q = 3; q < 5; q++) {
                List<View> rows = type(a, t[q]);
                View hit = null;
                for (View v : rows) if (t[2].equals(((SettingsSearch.Entry) v.getTag()).id)) hit = v;
                assertNotNull(t[0] + " «" + t[q] + "»", hit);
                assertTrue("el resultado dice donde esta", hit.getContentDescription().toString().contains(pageTitle(a, t[1])));
                hit.performClick();
                MainActivity.Row row = a.findRow(t[1], t[2]);
                // El bloque del servidor esta oculto mientras la IA va en el telefono: se llega al boton que lo enseña
                View target = row.view.isShown() || row.alt == null ? row.view : row.alt;
                assertLanded(a, t[0] + " «" + t[q] + "»", t[1], target);
                assertFalse("el buscador suelta el foco: su teclado no se queda en medio", searchField(a).hasFocus());
                a.onBackPressed();
                idle();
                assertNull("Atras vuelve a los resultados", a.openPageKey());
                assertEquals("la busqueda sigue puesta", t[q], searchField(a).getText().toString());
            }
        }
    }

    private static String pageTitle(MainActivity a, String key) {
        switch (key) {
            case MainActivity.PAGE_STYLE: return a.getString(R.string.nav_cat_style);
            case MainActivity.PAGE_SIZE: return a.getString(R.string.cat_size);
            case MainActivity.PAGE_KEYS: return a.getString(R.string.cat_keys);
            case MainActivity.PAGE_SMART: return a.getString(R.string.aj_sec_smart);
            case MainActivity.PAGE_TOUCH: return a.getString(R.string.nav_cat_touch);
            case MainActivity.PAGE_LEARN: return a.getString(R.string.cat_learn);
            case MainActivity.PAGE_CLIPBOARD: return a.getString(R.string.aj_sec_clipboard);
            case MainActivity.PAGE_AI: return a.getString(R.string.ai_section);
            case MainActivity.PAGE_PRIVACY: return a.getString(R.string.nav_cat_privacy);
            default: return a.getString(R.string.aj_sec_help);
        }
    }

    /** Tarea 16, volver al teclado de Samsung: el resultado no abre una pagina, abre el selector de teclados. */
    @Test
    public void cambiarDeTecladoSeEncuentraYAbreElSelector() {
        MainActivity a = create();
        for (String q : new String[]{"cambiar de teclado", "volver a samsung", "teclado de antes", "switch keyboard"}) {
            List<View> rows = type(a, q);
            assertFalse("«" + q + "» da resultados", rows.isEmpty());
            SettingsSearch.Entry first = (SettingsSearch.Entry) rows.get(0).getTag();
            assertEquals("«" + q + "»: lo primero es Cambiar de teclado", "setup_done_change", first.id);
            assertNotNull("es una accion, no una pagina", ((MainActivity.Row) first.target).action);
        }
        type(a, "cambiar de teclado").get(0).performClick();
        idle();
        assertNull("no abre ninguna pagina", a.openPageKey());
        // Y sigue a un toque en la principal, en la linea de estado
        searchField(a).setText("");
        idle();
        TextView change = visibleText(a, a.getString(R.string.setup_done_change));
        assertNotNull(change);
        assertTrue(((View) change.getParent()).hasOnClickListeners());
    }

    @Test
    public void elBuscadorEntiendeErratasPluralesIdiomasYNoRellena() {
        MainActivity a = create();
        // Una errata por palabra
        assertEquals("opt_vibrate", ids(type(a, "vibracon")).get(0));
        assertEquals("aj_auto_replace", ids(type(a, "corector")).get(0));
        assertNotNull("con erratas se avisa de que es parecido", visibleText(a, a.getString(R.string.nav_results_similar)));
        assertEquals("opt_sound", ids(type(a, "sonydo")).get(0));
        assertNull("sin errata no hay aviso", type(a, "sonido").isEmpty() ? "" : (Object) visibleText(a, a.getString(R.string.nav_results_similar)));
        // Sin tildes, con mayusculas y con guion
        assertEquals("opt_vibrate", ids(type(a, "VIBRACIÓN")).get(0));
        assertEquals("aj_auto_replace", ids(type(a, "auto-correct")).get(0));
        // Ingles y aleman con la app en espanol
        assertEquals("aj_export_settings", ids(type(a, "backup")).get(0));
        assertEquals("opt_theme", ids(type(a, "dunkelmodus")).get(0));
        assertEquals("aj_height", ids(type(a, "größer")).get(0));
        // Palabra por palabra desde el principio: nada de trozos sueltos
        List<String> ia = ids(type(a, "ia"));
        assertTrue("«ia» lleva al asistente", ia.contains("ai_intro_title") || ia.contains("page_ai"));
        assertTrue("«ia» ya no devuelve 32 filas: " + ia.size(), ia.size() <= 6);
        for (String id : ids(type(a, "api"))) assertFalse("«api» no encuentra «rápido»", id.equals("aj_gesture_delete_hold"));
        List<String> tema = ids(type(a, "tema"));
        assertFalse("«tema» no encuentra «sistema»", tema.contains("aj_vibration") || tema.contains("opt_custom_sound"));
        // Cada tema por su nombre lleva a su muestra
        List<View> datapad = type(a, "datapad");
        assertFalse(datapad.isEmpty());
        datapad.get(0).performClick();
        idle();
        layout(a);
        assertEquals(MainActivity.PAGE_STYLE, a.openPageKey());
        assertEquals("la muestra de Datapad", a.getString(R.string.theme_datapad), a.lastHighlighted().getContentDescription().toString());
        a.onBackPressed();
        // Las paginas, por su nombre de ahora y por el de antes
        assertEquals("page_" + MainActivity.PAGE_KEYS, ids(type(a, "idiomas y teclas")).get(0));
        assertEquals("page_" + MainActivity.PAGE_SMART, ids(type(a, "escritura inteligente")).get(0));
        assertTrue(ids(type(a, "estilo")).contains("page_" + MainActivity.PAGE_STYLE));
        assertTrue(ids(type(a, "privacidad")).contains("page_" + MainActivity.PAGE_PRIVACY));
        // Lo de Ayuda, siempre detras de los ajustes y bajo su rotulo
        List<View> rows = type(a, "borrar");
        boolean help = false;
        for (View v : rows) {
            boolean isHelp = ((SettingsSearch.Entry) v.getTag()).kind == SettingsSearch.KIND_HELP;
            assertFalse("un ajuste despues de una fila de Ayuda", help && !isHelp);
            help |= isHelp;
        }
        assertTrue(help);
        assertNotNull(visibleText(a, a.getString(R.string.nav_results_help)));
        // El resultado enseña el valor actual
        View sound = type(a, "sonido").get(0);
        assertTrue(sound.getContentDescription().toString(), sound.getContentDescription().toString().endsWith(a.getString(R.string.nav_value_on)));
        Prefs.get(app).edit().putBoolean(Prefs.SOUND, false).apply();
        idle();
        sound = type(a, "sonidos").get(0);
        assertTrue(sound.getContentDescription().toString().endsWith(a.getString(R.string.nav_value_off)));
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h914dp-xxhdpi")
    public void conLaAppEnInglesTambienSeEncuentra() {
        Prefs.setLanguage(app, "en");
        MainActivity a = create();
        String[][] q = {{"autocorrect", "aj_auto_replace"}, {"number row", "top_row_title"}, {"one hand", "nav_hand_title"},
                {"backup", "aj_export_settings"}, {"haptic", "opt_vibrate"}, {"gesture", "opt_glide"}, {"bigger", "aj_height"},
                {"api key", "ai_server_title"}, {"url", "ai_server_title"}, {"learned words", "aj_learned_title"},
                {"text replacement", "aj_shortcuts_title"}, {"dark mode", "opt_theme"}, {"second language", "nav_add_lang_title"}};
        for (String[] p : q) {
            List<String> found = ids(type(a, p[0]));
            assertTrue("«" + p[0] + "» -> " + found, !found.isEmpty() && found.indexOf(p[1]) >= 0 && found.indexOf(p[1]) <= 1);
        }
        assertEquals("switch keyboard", "setup_done_change", ids(type(a, "switch keyboard")).get(0));
    }

    // ------------------------------------------------------------------ sin resultados

    @Test
    public void sinResultadosHaySugerenciasYNoUnaPantallaVacia() {
        MainActivity a = create();
        assertTrue(type(a, "xqzw").isEmpty());
        assertNotNull("dice que se busco", visibleText(a, a.getString(R.string.nav_none_title, "xqzw")));
        // Palabras para probar: al tocar una, se busca y hay resultados
        TextView word = visibleText(a, a.getString(R.string.nav_sug_3));
        assertNotNull("palabra sugerida", word);
        word.performClick();
        idle();
        layout(a);
        assertEquals(a.getString(R.string.nav_sug_3), searchField(a).getText().toString());
        assertFalse("la palabra sugerida da resultados", resultRows(a).isEmpty());
        for (int res : new int[]{R.string.nav_sug_1, R.string.nav_sug_2, R.string.nav_sug_3, R.string.nav_sug_4, R.string.nav_sug_5, R.string.nav_sug_6}) {
            assertFalse("«" + a.getString(res) + "» lleva a algun sitio", type(a, a.getString(res)).isEmpty());
        }
        // Y las diez paginas como botones
        type(a, "xqzw");
        int pages = 0;
        View privacy = null;
        for (View v : all((View) field(a, "searchEmpty"))) {
            if (!v.hasOnClickListeners() || v.getContentDescription() == null || !shown(v)) continue;
            String cd = v.getContentDescription().toString();
            for (String key : new String[]{MainActivity.PAGE_STYLE, MainActivity.PAGE_SIZE, MainActivity.PAGE_KEYS, MainActivity.PAGE_SMART,
                    MainActivity.PAGE_TOUCH, MainActivity.PAGE_LEARN, MainActivity.PAGE_CLIPBOARD, MainActivity.PAGE_AI, MainActivity.PAGE_PRIVACY,
                    MainActivity.PAGE_HELP}) {
                if (cd.equals(a.getString(R.string.aj_open_page, pageTitle(a, key)))) {
                    pages++;
                    if (key.equals(MainActivity.PAGE_PRIVACY)) privacy = v;
                }
            }
        }
        assertEquals("las diez paginas, a un toque", 10, pages);
        privacy.performClick();
        idle();
        assertEquals(MainActivity.PAGE_PRIVACY, a.openPageKey());
    }

    // ------------------------------------------------------------------ accesos rapidos

    @Test
    public void cadaAccesoRapidoAbreSuPaginaEnSuControl() {
        MainActivity a = create();
        @SuppressWarnings("unchecked") List<View> tiles = (List<View>) field(a, "quickTiles");
        assertEquals(MainActivity.QUICK.length, tiles.size());
        assertEquals(8, tiles.size());
        // Rejilla de cuatro por fila (dos filas), dentro del ancho de la pantalla: nunca una tira que se deslice de lado
        ScrollView home = (ScrollView) field(a, "scroll");
        int rowTop = topIn(tiles.get(0), home);
        for (int i = 0; i < tiles.size(); i++) {
            View t = tiles.get(i);
            assertTrue("acceso a la vista", shown(t));
            assertEquals("cuatro por fila", i < 4 ? rowTop : topIn(tiles.get(4), home), topIn(t, home));
            int[] at = new int[2];
            t.getLocationInWindow(at);
            assertTrue("dentro de la pantalla", at[0] >= 0 && at[0] + t.getWidth() <= W);
            assertTrue("48 dp de alto", t.getHeight() >= Math.round(48 * dp));
            assertTrue("48 dp de ancho", t.getWidth() >= Math.round(48 * dp));
            assertTrue("sin cortar el rotulo", ((TextView) ((ViewGroup) t).getChildAt(1)).getLineCount() <= 2);
        }
        assertTrue("segunda fila debajo de la primera", topIn(tiles.get(4), home) > rowTop);
        // Estan a la vista nada mas abrir la app (el teclado de prueba viene recogido)
        View panel = (View) field(a, "previewPanel");
        assertTrue("accesos en la primera pantalla", topIn(tiles.get(7), home) + tiles.get(7).getHeight() < H - panel.getHeight());

        for (int i = 0; i < tiles.size(); i++) {
            String page = (String) MainActivity.QUICK[i][2], rowId = (String) MainActivity.QUICK[i][3];
            MainActivity.Row row = a.findRow(page, rowId);
            assertNotNull("fila " + rowId + " en " + page, row);
            tiles.get(i).performClick();
            assertLanded(a, "acceso " + rowId, page, row.view);
            a.onBackPressed();
            idle();
            assertNull("un Atras vuelve a la principal", a.openPageKey());
        }
    }

    // ------------------------------------------------------------------ inventario: no se pierde ningun ajuste

    /** Cada ajuste: pagina, fila y, si es un interruptor o un grupo de opciones, la clave de preferencia que escribe. */
    private static final String[][] INVENTARIO = {
            {MainActivity.PAGE_LEARN, "opt_hints", Prefs.HINT_MODE, "chips"},
            {MainActivity.PAGE_LEARN, "immersive_title", Prefs.STRIP, "switch"},
            {MainActivity.PAGE_LEARN, "alphabet_title", null, null},
            {MainActivity.PAGE_KEYS, "top_lang_title", Prefs.APP_LANG, null},
            {MainActivity.PAGE_KEYS, "nav_add_lang_title", null, null},
            {MainActivity.PAGE_KEYS, "top_row_title", Prefs.TOP_ROW, "chips"},
            {MainActivity.PAGE_KEYS, "alt_chars_title", Prefs.ALT_CHARS, "switch"},
            {MainActivity.PAGE_KEYS, "opt_digraphs", Prefs.DIGRAPHS, "switch"},
            {MainActivity.PAGE_KEYS, "es_digraphs_title", Prefs.DIGRAPHS_ES, "switch"},
            {MainActivity.PAGE_KEYS, "opt_toolbar", Prefs.TOOLBAR, "switch"},
            {MainActivity.PAGE_KEYS, "aj_toolbar_icons_note", null, null},
            {MainActivity.PAGE_STYLE, "opt_theme", Prefs.THEME, null},
            {MainActivity.PAGE_STYLE, "aj_saber", Prefs.SABER, null},
            {MainActivity.PAGE_SIZE, "aj_height", Prefs.HEIGHT_PCT, null},
            {MainActivity.PAGE_SIZE, "aj_bottom", Prefs.BOTTOM_DP, "chips"},
            {MainActivity.PAGE_SIZE, "nav_hand_title", Prefs.HAND, "chips"},
            {MainActivity.PAGE_SIZE, "opt_split", Prefs.SPLIT, "chips"},
            {MainActivity.PAGE_SIZE, "aj_split_width", Prefs.SPLIT_WIDTH, null},
            {MainActivity.PAGE_SIZE, "aj_size_from_keyboard", null, null},
            {MainActivity.PAGE_SMART, "opt_autocorrect", Prefs.AUTOCORRECT, "switch"},
            {MainActivity.PAGE_SMART, "aj_auto_replace", Prefs.AUTO_REPLACE, "switch"},
            {MainActivity.PAGE_SMART, "aj_auto_caps", Prefs.AUTO_CAPS, "switch"},
            {MainActivity.PAGE_SMART, "opt_double_space", Prefs.DOUBLE_SPACE, "switch"},
            {MainActivity.PAGE_SMART, "opt_learn", Prefs.LEARN, "switch"},
            {MainActivity.PAGE_SMART, "learn_uses_title", Prefs.LEARN_USES, "chips"},
            {MainActivity.PAGE_SMART, "aj_starwars", Prefs.STARWARS, "switch"},
            {MainActivity.PAGE_SMART, "aj_learned_title", null, null},
            {MainActivity.PAGE_SMART, "aj_shortcuts_title", null, null},
            {MainActivity.PAGE_TOUCH, "opt_glide", Prefs.GLIDE, "switch"},
            {MainActivity.PAGE_TOUCH, "aj_space_slide", Prefs.SPACE_SLIDE, "chips"},
            {MainActivity.PAGE_TOUCH, "aj_preview", Prefs.PREVIEW, "switch"},
            {MainActivity.PAGE_TOUCH, "aj_longpress", Prefs.LONGPRESS, "chips"},
            {MainActivity.PAGE_TOUCH, "opt_sound", Prefs.SOUND, "switch"},
            {MainActivity.PAGE_TOUCH, "opt_custom_sound", Prefs.CUSTOM_SOUND, null},
            {MainActivity.PAGE_TOUCH, "aj_volume", Prefs.SOUND_VOLUME, null},
            {MainActivity.PAGE_TOUCH, "opt_vibrate", Prefs.VIBRATE, "switch"},
            {MainActivity.PAGE_TOUCH, "aj_vibration", Prefs.VIBRATION, "chips"},
            {MainActivity.PAGE_CLIPBOARD, "shots_title", Prefs.SCREENSHOTS, null},
            {MainActivity.PAGE_CLIPBOARD, "nav_clip_clear", null, null},
            {MainActivity.PAGE_AI, "ai_engine", AiModels.MODE, null},
            {MainActivity.PAGE_AI, "ai_models_title", AiModels.MODEL, null},
            {MainActivity.PAGE_AI, "ai_server_title", AiModels.REMOTE_URL, null},
            {MainActivity.PAGE_PRIVACY, "aj_export_settings", null, null},
            {MainActivity.PAGE_PRIVACY, "aj_import_settings", null, null},
            {MainActivity.PAGE_PRIVACY, "aj_data_title", null, null},
            {MainActivity.PAGE_PRIVACY, "aj_wipe", null, null},
            {MainActivity.PAGE_PRIVACY, "aj_reset", null, null},
            {MainActivity.PAGE_HELP, "faq_back_q", null, null},
            {MainActivity.PAGE_HELP, "gesture_accent", null, null},
    };

    @Test
    public void todosLosAjustesSiguenExistiendoYSeAlcanzan() {
        // Las claves de preferencia son las de siempre
        assertEquals("hint_mode", Prefs.HINT_MODE);
        assertEquals("theme", Prefs.THEME);
        assertEquals("sound", Prefs.SOUND);
        assertEquals("vibrate", Prefs.VIBRATE);
        assertEquals("auto_replace", Prefs.AUTO_REPLACE);
        assertEquals("glide", Prefs.GLIDE);
        assertEquals("split_keyboard", Prefs.SPLIT);
        assertEquals("key_preview", Prefs.PREVIEW);
        assertEquals("alt_chars", Prefs.ALT_CHARS);
        // Las paginas siguen con sus claves (el engrane del teclado abre "ai")
        for (String key : new String[]{"learn", "keys", "style", "size", "smart", "touch", "clipboard", "ai", "privacy", "help"}) {
            assertEquals(key, MainActivity.pageKeyFor(key));
        }
        Prefs.get(app).edit().putString(Prefs.SPLIT, "on").apply();   // en un telefono, "Ancho de las mitades" solo sale con el dividido en Siempre
        MainActivity a = create();
        for (String[] it : INVENTARIO) {
            String what = it[0] + "/" + it[1];
            MainActivity.Row row = a.findRow(it[0], it[1]);
            assertNotNull("falta el ajuste " + what, row);
            // Se alcanza: desde el buscador, tecleando su propio titulo, sale entre los primeros
            List<String> found = new ArrayList<>();
            for (SettingsSearch.Hit h : a.find(SettingsSearch.plain(row.label))) found.add(h.entry.id);
            assertTrue(what + " se encuentra por su titulo «" + row.label + "»: " + found, found.indexOf(it[1]) >= 0 && found.indexOf(it[1]) <= 2);
            // Y al ir a el queda su pagina abierta con la fila a la vista
            a.goTo(it[0], it[1]);
            View target = row.view.isShown() || row.alt == null ? row.view : row.alt;
            assertLanded(a, what, it[0], target);
            // El control sigue ligado a su preferencia de siempre
            if ("switch".equals(it[3])) {
                Switch sw = null;
                for (View v : all(row.view)) if (v instanceof Switch) sw = (Switch) v;
                assertNotNull(what + ": interruptor", sw);
                boolean before = sw.isChecked();
                row.view.performClick();
                assertEquals(what + " escribe " + it[2], !before, Prefs.get(app).getBoolean(it[2], before));
                row.view.performClick();
                assertEquals(before, Prefs.get(app).getBoolean(it[2], !before));
            } else if ("chips".equals(it[3])) {
                Map<String, ?> was = new HashMap<>(Prefs.get(app).getAll());
                TextView other = null, selected = null;
                for (View v : all(row.view)) {
                    if (!(v instanceof TextView) || !v.hasOnClickListeners() || ((TextView) v).getMaxLines() != 1) continue;
                    if (v.isSelected()) selected = (TextView) v; else other = (TextView) v;
                }
                assertNotNull(what + ": opciones", other);
                other.performClick();
                idle();
                assertTrue(what + ": la opcion tocada queda marcada", other.isSelected());
                Map<String, ?> now = Prefs.get(app).getAll();
                assertFalse(what + " guarda la opcion elegida", was.equals(now));
                boolean keyChanged = false;
                for (String k : now.keySet()) if (k.startsWith(it[2]) && !String.valueOf(now.get(k)).equals(String.valueOf(was.get(k)))) keyChanged = true;
                assertTrue(what + " escribe " + it[2], keyChanged);
                if (selected != null) selected.performClick();   // como estaba, para los ajustes que vienen detras
                idle();
            }
            a.closePage(false);
            idle();
        }
        // Lo de dentro de la tarjeta de datos y de la de IA sigue ahi
        a.goTo(MainActivity.PAGE_AI, "ai_engine");
        idle();
        layout(a);
        rest();
        assertNotNull(visibleText(a, a.getString(R.string.ai_engine_local)));
        assertNotNull(visibleText(a, a.getString(R.string.ai_engine_remote)));
        assertNotNull(visibleText(a, a.getString(R.string.ai_import)));
    }

    // ------------------------------------------------------------------ volver conserva la posicion

    @Test
    public void volverConservaLaPosicion() {
        MainActivity a = create();
        ScrollView home = (ScrollView) field(a, "scroll");
        ScrollView page = (ScrollView) field(a, "pageScroll");
        // 1) La principal: se baja, se entra en una pagina y al volver sigue donde estaba
        int max = home.getChildAt(0).getHeight() - home.getHeight();
        assertTrue("la principal se puede desplazar", max > 0);
        int y = Math.min(max, Math.round(200 * dp));
        home.scrollTo(0, y);
        SettingsTest.openCategory(a, R.string.aj_sec_help, MainActivity.PAGE_HELP);
        layout(a);
        assertEquals("una pagina abierta desde la lista empieza arriba", 0, page.getScrollY());
        a.onBackPressed();
        idle();
        layout(a);
        assertEquals("la principal vuelve a su sitio", y, home.getScrollY());

        // 2) Un enlace entre paginas: Ayuda > Alfabeto Aurebesh > Atras vuelve a Ayuda y al mismo punto, no a la principal
        SettingsTest.openCategory(a, R.string.aj_sec_help, MainActivity.PAGE_HELP);
        layout(a);
        int helpMax = page.getChildAt(0).getHeight() - page.getHeight();
        assertTrue(helpMax > 0);
        int helpY = Math.min(helpMax, Math.round(120 * dp));
        page.scrollTo(0, helpY);
        TextView link = visibleText(a, a.getString(R.string.alphabet_title));
        assertNotNull("enlace al alfabeto en Ayuda", link);
        ((View) link.getParent().getParent()).performClick();
        MainActivity.Row alphabet = a.findRow(MainActivity.PAGE_LEARN, "alphabet_title");
        assertLanded(a, "enlace al alfabeto", MainActivity.PAGE_LEARN, alphabet.view);
        assertTrue("llega a la tabla, no al principio de la pagina", page.getScrollY() > 0);
        a.onBackPressed();
        idle();
        layout(a);
        assertEquals("Atras vuelve a Ayuda", MainActivity.PAGE_HELP, a.openPageKey());
        assertEquals("y al mismo punto", helpY, page.getScrollY());
        a.onBackPressed();
        idle();
        assertNull("y otro Atras, a la principal", a.openPageKey());
        assertEquals(y, home.getScrollY());

        // 3) El enlace "Color de la estela" (en Sonido, vibracion y gestos) lleva al control de otra pagina y vuelve
        a.goTo(MainActivity.PAGE_TOUCH, "opt_glide");
        idle();
        layout(a);
        rest();
        TextView trail = visibleText(a, a.getString(R.string.nav_trail_link));
        assertNotNull(trail);
        ((View) trail.getParent().getParent()).performClick();
        assertLanded(a, "color de la estela", MainActivity.PAGE_STYLE, a.findRow(MainActivity.PAGE_STYLE, "aj_saber").view);
        a.onBackPressed();
        assertEquals(MainActivity.PAGE_TOUCH, a.openPageKey());
        a.onBackPressed();
        assertNull(a.openPageKey());

        // 4) Con una busqueda a la vista, Atras la borra antes de salir de la app
        type(a, "tema");
        a.onBackPressed();
        idle();
        assertEquals("", searchField(a).getText().toString());
        assertFalse(a.isFinishing());
        assertNotNull("vuelve la lista", visibleText(a, a.getString(R.string.cat_list_title)));
        a.onBackPressed();
        assertTrue("y el siguiente sale", a.isFinishing());
    }

    @Test
    public void alRehacerLaPantallaSeVuelveALaFilaQueEstabaArriba() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class, new Intent(app, MainActivity.class)).setup().get();
        layout(a);
        a.goTo(MainActivity.PAGE_TOUCH, "aj_space_slide");
        idle();
        layout(a);
        rest();
        idle();
        MainActivity.Row top = a.findRow(MainActivity.PAGE_TOUCH, "aj_space_slide");
        assertTrue(inViewport(a, top.view));
        android.os.Bundle state = new android.os.Bundle();
        a.onSaveInstanceState(state);
        String anchor = state.getString("page_row");
        assertNotNull("se guarda la fila que queda arriba, no solo los pixeles", anchor);
        assertNotNull(a.findRow(MainActivity.PAGE_TOUCH, anchor));
        // Otra pantalla (mas ancha): las filas miden distinto, pero se vuelve a la misma
        RuntimeEnvironment.setQualifiers("es-rES-w600dp-h914dp-xxhdpi");
        MainActivity b = Robolectric.buildActivity(MainActivity.class, new Intent(app, MainActivity.class)).create(state).start().resume().visible().get();
        layout(b, 1800, H);
        idle();
        layout(b, 1800, H);
        assertEquals(MainActivity.PAGE_TOUCH, b.openPageKey());
        MainActivity.Row again = b.findRow(MainActivity.PAGE_TOUCH, "aj_space_slide");
        assertTrue("la misma fila sigue a la vista", inViewport(b, again.view));
        // La fila de referencia vuelve a quedar arriba, a la misma distancia del borde
        ScrollView pageB = (ScrollView) field(b, "pageScroll");
        int max = pageB.getChildAt(0).getHeight() - pageB.getHeight();
        int want = topIn(b.findRow(MainActivity.PAGE_TOUCH, anchor).view, pageB) + state.getInt("page_row_offset");
        assertEquals(Math.max(0, Math.min(max, want)), pageB.getScrollY());
    }

    // ------------------------------------------------------------------ nada de la principal se desplaza de lado

    @Test
    public void nadaDeLaPrincipalSeDesplazaEnHorizontal() {
        MainActivity a = create();
        ScrollView home = (ScrollView) field(a, "scroll");
        String[] states = {"", "tema", "xqzw"};          // la lista, unos resultados y las sugerencias
        for (String q : states) {
            searchField(a).setText(q);
            idle();
            layout(a);
            for (View v : all(home)) {
                if (!shown(v)) continue;
                assertFalse("tira horizontal en la principal (" + q + ")", v instanceof HorizontalScrollView);
                assertFalse("lista en la principal (" + q + ")", v instanceof android.widget.AbsListView);
                assertFalse(v.getClass().getSimpleName() + " se desplaza a la derecha (" + q + ")", v.canScrollHorizontally(1));
                assertFalse(v.getClass().getSimpleName() + " se desplaza a la izquierda (" + q + ")", v.canScrollHorizontally(-1));
                if (v instanceof ViewGroup || v.getWidth() == 0) continue;
                int[] at = new int[2];
                v.getLocationInWindow(at);
                assertTrue("nada se sale por los lados (" + q + "): " + v, at[0] >= 0 && at[0] + v.getWidth() <= W);
            }
        }
        // Tampoco la pantalla sin el teclado elegido
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, "com.otro/.Teclado");
        MainActivity b = create();
        for (View v : all((View) field(b, "scroll"))) {
            assertFalse(v instanceof HorizontalScrollView);
            assertFalse(v.canScrollHorizontally(1) || v.canScrollHorizontally(-1));
        }
    }

    // ------------------------------------------------------------------ 48 dp en lo nuevo que se pulsa

    @Test
    public void loNuevoQueSePulsaMide48dp() {
        int min = Math.round(48 * dp) - 1;
        MainActivity a = create();
        // Principal: linea de estado y accesos rapidos
        View status = (View) visibleText(a, a.getString(R.string.setup_done_change)).getParent();
        assertTrue("linea de estado", status.getHeight() >= min);
        for (View t : all((View) field(a, "quickCard"))) {
            if (t.hasOnClickListeners()) assertTrue("acceso rapido", t.getHeight() >= min && t.getWidth() >= min);
        }
        // Resultados del buscador
        for (View v : type(a, "teclado")) assertTrue("resultado", v.getHeight() >= min);
        View clear = null;
        for (View v : all((View) field(a, "searchBox"))) {
            if (v.hasOnClickListeners() && a.getString(R.string.aj_search_clear).contentEquals(String.valueOf(v.getContentDescription()))) clear = v;
        }
        assertNotNull(clear);
        assertTrue("aspa del buscador", clear.getHeight() >= min && clear.getWidth() >= min);
        // Sugerencias sin resultados: palabras y paginas
        type(a, "xqzw");
        int n = 0;
        for (View v : all((View) field(a, "searchEmpty"))) {
            if (!v.hasOnClickListeners() || !shown(v)) continue;
            assertTrue("sugerencia", v.getHeight() >= min && v.getWidth() >= min);
            n++;
        }
        assertEquals("seis palabras y diez paginas", 16, n);
        searchField(a).setText("");
        idle();
        // Paginas: flecha, lupa e indice de secciones; preguntas, trucos y enlaces
        for (String key : new String[]{MainActivity.PAGE_TOUCH, MainActivity.PAGE_HELP, MainActivity.PAGE_KEYS, MainActivity.PAGE_PRIVACY}) {
            a.goTo(key, "nada");
            idle();
            layout(a);
            rest();
            View lens = (View) field(a, "pageSearch");
            assertTrue("lupa de la pagina", shown(lens) && lens.getHeight() >= min && lens.getWidth() >= min);
            LinearLayout index = (LinearLayout) field(a, "pageIndex");
            assertTrue("la pagina " + key + " tiene indice", shown(index) && index.getChildCount() >= 3);
            int right = 0;
            for (int i = 0; i < index.getChildCount(); i++) {
                View chip = index.getChildAt(i);
                assertTrue("boton del indice", chip.getHeight() >= min && chip.getWidth() >= min);
                assertFalse("el rotulo del indice no se corta", ((TextView) chip).getLayout().getEllipsisCount(0) > 0);
                assertTrue("uno al lado del otro", chip.getLeft() >= right);
                right = chip.getRight();
            }
            assertTrue("el indice cabe en la pantalla, sin desplazarse", right <= W);
            a.closePage(false);
        }
        a.goTo(MainActivity.PAGE_HELP, "nada");
        idle();
        layout(a);
        rest();
        for (int res : new int[]{R.string.faq_what_q, R.string.faq_back_q, R.string.faq_flip_q}) {
            View head = (View) visibleText(a, a.getString(res)).getParent();
            assertTrue("pregunta", head.hasOnClickListeners() && head.getHeight() >= min);
        }
        View tricks = (View) visibleText(a, a.getString(R.string.nav_tricks_row, 18)).getParent().getParent();
        assertTrue("fila de trucos", tricks.hasOnClickListeners() && tricks.getHeight() >= min);
        a.closePage(false);
        a.goTo(MainActivity.PAGE_KEYS, "nav_add_lang_title");
        idle();
        layout(a);
        rest();
        View langs = a.findRow(MainActivity.PAGE_KEYS, "nav_add_lang_title").view;
        assertTrue("escribir en varios idiomas", langs.hasOnClickListeners() && langs.getHeight() >= min);
    }

    // ------------------------------------------------------------------ orientacion dentro de las paginas

    @Test
    public void lasPaginasOrientanConTituloIndiceYSeccionActual() {
        MainActivity a = create();
        SettingsTest.openCategory(a, R.string.nav_cat_touch, MainActivity.PAGE_TOUCH);
        layout(a);
        ScrollView page = (ScrollView) field(a, "pageScroll");
        LinearLayout index = (LinearLayout) field(a, "pageIndex");
        TextView title = (TextView) field(a, "pageTitle");
        assertEquals(a.getString(R.string.nav_cat_touch), title.getText().toString());
        assertTrue("titulo y volver fuera de la zona que se desplaza", !isDescendant(title, page) && !isDescendant(index, page));
        // El indice nombra los cuatro grupos en orden: lo mas pedido (sonido y vibracion) primero
        List<String> names = new ArrayList<>();
        for (int i = 0; i < index.getChildCount(); i++) names.add(((TextView) index.getChildAt(i)).getText().toString());
        assertEquals(Arrays.asList(a.getString(R.string.nav_group_sound), a.getString(R.string.nav_group_vibration),
                a.getString(R.string.nav_group_glide), a.getString(R.string.nav_ix_press)), names);
        assertTrue("arriba, la primera seccion es la marcada", (Boolean) index.getChildAt(0).getTag());
        // Sonido y vibracion caben en la primera pantalla, sin desplazar
        View panel = (View) field(a, "previewPanel");
        View vibrate = a.findRow(MainActivity.PAGE_TOUCH, "opt_vibrate").view;
        assertTrue("la vibracion se ve sin desplazar", topIn(vibrate, page) + vibrate.getHeight() <= page.getHeight() - panel.getHeight());
        // Tocar una seccion baja hasta ella y la marca
        index.getChildAt(2).performClick();
        page.scrollTo(0, topIn(visibleText(a, a.getString(R.string.nav_group_glide)), page));   // lo que hace el desplazamiento animado
        idle();
        assertTrue("Deslizar queda marcada", (Boolean) index.getChildAt(2).getTag());
        assertFalse((Boolean) index.getChildAt(0).getTag());
        assertEquals("con la pagina desplazada, una linea separa la barra", View.VISIBLE, ((View) field(a, "pageBarLine")).getVisibility());
        // La lupa de la pagina lleva al buscador sin pasos intermedios
        ((View) field(a, "pageSearch")).performClick();
        idle();
        assertNull(a.openPageKey());
        assertTrue("el buscador queda listo para escribir", searchField(a).hasFocus());
        // Una pagina corta (Portapapeles) no necesita indice
        searchField(a).clearFocus();
        SettingsTest.openCategory(a, R.string.aj_sec_clipboard, MainActivity.PAGE_CLIPBOARD);
        layout(a);
        assertFalse(shown(index));
        assertNotNull("vaciar el portapapeles tambien esta aqui", visibleText(a, a.getString(R.string.nav_clip_clear)));
    }

    private static boolean isDescendant(View v, View ancestor) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) if (p == ancestor) return true;
        return false;
    }

    @Test
    public void laListaDiceComoEstaCadaCosaYElTecladoDePruebaVieneRecogido() {
        MainActivity a = create();
        assertFalse("el teclado de prueba viene recogido", a.isPanelOpen());
        ScrollView home = (ScrollView) field(a, "scroll");
        View panel = (View) field(a, "previewPanel");
        // En la primera pantalla: buscador, los ocho accesos y al menos seis paginas enteras
        int visible = H - panel.getHeight();
        View search = (View) field(a, "searchBox");
        assertTrue("el buscador, arriba del todo", topIn(search, home) < Math.round(130 * dp));
        int rowsVisible = 0;
        for (int title : new int[]{R.string.nav_cat_style, R.string.cat_size, R.string.cat_keys, R.string.aj_sec_smart, R.string.nav_cat_touch,
                R.string.cat_learn, R.string.aj_sec_clipboard}) {
            View row = SettingsTest.categoryRow(a, title);
            assertNotNull(row);
            if (topIn(row, home) + row.getHeight() <= visible) rowsVisible++;
        }
        assertTrue("paginas enteras en la primera pantalla: " + rowsVisible, rowsVisible >= 6);
        // Resumenes con el estado real
        String yes = a.getString(R.string.nav_yes), no = a.getString(R.string.nav_no);
        assertNotNull(visibleText(a, a.getString(R.string.nav_sum_touch, yes, yes)));
        assertNotNull(visibleText(a, a.getString(R.string.nav_sum_smart, yes, yes)));
        Prefs.get(app).edit().putBoolean(Prefs.SOUND, false).putBoolean(Prefs.AUTO_REPLACE, false).apply();
        idle();
        assertNotNull("el resumen sigue al ajuste", visibleText(a, a.getString(R.string.nav_sum_touch, no, yes)));
        assertNotNull(visibleText(a, a.getString(R.string.nav_sum_smart, no, yes)));
    }

    @Test
    public void lasFilasQueDependenDeUnInterruptorLoDicen() {
        MainActivity a = create();
        a.goTo(MainActivity.PAGE_TOUCH, "opt_sound");
        idle();
        layout(a);
        rest();
        View volume = a.findRow(MainActivity.PAGE_TOUCH, "aj_volume").view;
        View intensity = a.findRow(MainActivity.PAGE_TOUCH, "aj_vibration").view;
        String needsSound = a.getString(R.string.nav_needs, a.getString(R.string.opt_sound));
        assertTrue(volume.isEnabled());
        assertNull(visibleText(a, needsSound));
        Prefs.get(app).edit().putBoolean(Prefs.SOUND, false).apply();
        idle();
        assertFalse("sin sonido, el volumen no responde", volume.isEnabled());
        // Se atenuan sus controles y su explicacion; el titulo, que dice QUE ajuste no responde, se queda legible
        // (antes se atenuaba la fila entera y el titulo quedaba por debajo de 3:1 en cinco temas)
        View volumeBar = null, volumeTitle = null;
        for (View v : all(volume)) {
            if (v instanceof android.widget.SeekBar) volumeBar = v;
            if (v instanceof TextView && a.getString(R.string.aj_volume).contentEquals(((TextView) v).getText())) volumeTitle = v;
        }
        assertTrue("y se atenua", effectiveAlpha(volumeBar, volume) < 0.6f);
        assertEquals("su titulo no", 1f, effectiveAlpha(volumeTitle, volume), 0.001f);
        assertNotNull("y dice que hay que activar antes", visibleText(a, needsSound));
        assertTrue("la vibracion no depende del sonido", intensity.isEnabled());
        Prefs.get(app).edit().putBoolean(Prefs.SOUND, true).putBoolean(Prefs.VIBRATE, false).apply();
        idle();
        assertTrue(volume.isEnabled());
        assertEquals(1f, effectiveAlpha(volumeBar, volume), 0.001f);
        assertFalse(intensity.isEnabled());
        a.closePage(false);
        // La correccion automatica no hace nada sin las sugerencias: la fila lo dice
        Prefs.get(app).edit().putBoolean(Prefs.AUTOCORRECT, false).apply();
        a.goTo(MainActivity.PAGE_SMART, "aj_auto_replace");
        idle();
        layout(a);
        rest();
        assertFalse(a.findRow(MainActivity.PAGE_SMART, "aj_auto_replace").view.isEnabled());
        assertNotNull(visibleText(a, a.getString(R.string.nav_needs, a.getString(R.string.opt_autocorrect))));
    }

    @Test
    public void elAsistenteSoloEnsenaElBloqueDeLaOpcionElegida() {
        MainActivity a = create();
        a.goTo(MainActivity.PAGE_AI, "ai_engine");
        idle();
        layout(a);
        rest();
        View models = a.findRow(MainActivity.PAGE_AI, "ai_models_title").view;
        View server = a.findRow(MainActivity.PAGE_AI, "ai_server_title").view;
        assertTrue("en el telefono: los modelos", shown(models));
        assertFalse("y el servidor, fuera de la vista (antes solo se atenuaba)", shown(server));
        AiModels.setMode(app, AiModels.MODE_REMOTE);
        MainActivity b = create();
        b.goTo(MainActivity.PAGE_AI, "ai_server_title");
        View serverB = b.findRow(MainActivity.PAGE_AI, "ai_server_title").view;
        assertLanded(b, "servidor propio", MainActivity.PAGE_AI, serverB);
        assertFalse(shown(b.findRow(MainActivity.PAGE_AI, "ai_models_title").view));
        // Los campos, justo bajo las dos opciones (no dos pantallas mas abajo) y cada uno con su etiqueta fija
        ScrollView page = (ScrollView) field(b, "pageScroll");
        View mode = b.findRow(MainActivity.PAGE_AI, "ai_engine").view;
        assertTrue("el bloque del servidor va pegado a las opciones", topIn(serverB, page) - (topIn(mode, page) + mode.getHeight()) < Math.round(8 * dp));
        for (int label : new int[]{R.string.nav_ai_url_label, R.string.nav_ai_key_label, R.string.nav_ai_model_label}) {
            assertNotNull(b.getString(label), visibleText(b, b.getString(label)));
        }
        int fields = 0;
        for (View v : all(serverB)) {
            if (!(v instanceof EditText)) continue;
            fields++;
            assertTrue("campo de 48 dp", v.getHeight() >= Math.round(48 * dp) - 1);
            // El nombre llega por su etiqueta fija (labelFor), no por contentDescription: en un campo editable el
            // lector de pantalla diria la descripcion EN LUGAR de lo escrito
            boolean named = false;
            for (View label : all(serverB)) if (v.getId() != View.NO_ID && label.getLabelFor() == v.getId()) named = true;
            assertTrue("el campo lleva nombre para el lector de pantalla", named);
            assertTrue("y su nombre no tapa lo escrito", v.getContentDescription() == null);
        }
        assertEquals(3, fields);
    }

    // ------------------------------------------------------------------ entrada desde el teclado, panel al buscar, interruptores

    @Test
    public void elEngraneDelTecladoAbreSuSeccionSobreLaPantallaYaAbierta() throws Exception {
        android.content.pm.ActivityInfo info = app.getPackageManager().getActivityInfo(
                new android.content.ComponentName(app, MainActivity.class), 0);
        assertEquals("singleTop: no se apila una segunda pantalla igual", android.content.pm.ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode);
        MainActivity a = create();
        type(a, "tema");
        a.onNewIntent(new Intent(app, MainActivity.class).putExtra("section", "ai"));
        idle();
        assertEquals("se abre la pagina pedida", MainActivity.PAGE_AI, a.openPageKey());
        assertEquals("y la busqueda que hubiera se quita", "", searchField(a).getText().toString());
        a.onBackPressed();
        assertNull(a.openPageKey());
        a.onNewIntent(new Intent(app, MainActivity.class));
        assertNull("sin seccion, la pantalla se queda como estaba", a.openPageKey());
    }

    @Test
    public void mientrasSeBuscaElPanelDePruebaNoEstorba() {
        MainActivity a = create();
        View panel = (View) field(a, "previewPanel");
        assertEquals(View.VISIBLE, panel.getVisibility());
        searchField(a).requestFocus();
        idle();
        assertEquals("con el buscador vacio la barra sigue", View.VISIBLE, panel.getVisibility());
        type(a, "tema");
        assertEquals("al teclear una busqueda se quita", View.GONE, panel.getVisibility());
        assertTrue("y deja su sitio a los resultados", ((View) field(a, "homeColumn")).getPaddingBottom() < Math.round(48 * dp));
        // Al tocar un resultado el buscador suelta el foco, el panel vuelve (recogido) y no se abre solo
        resultRows(a).get(0).performClick();
        idle();
        layout(a);
        assertFalse(searchField(a).hasFocus());
        assertEquals(View.VISIBLE, panel.getVisibility());
        assertFalse("el teclado de prueba no se abre solo", a.isPanelOpen());
        rest();
        a.onBackPressed();
        searchField(a).requestFocus();
        searchField(a).setText("");
        idle();
        assertEquals("sin busqueda, la barra vuelve", View.VISIBLE, panel.getVisibility());
    }

    @Test
    public void elInterruptorApagadoSeVeEnTodosLosTemas() {
        for (Themes.Theme t : Themes.ALL) {
            AppPalette pal = new AppPalette(t);
            assertTrue(t.id + ": boton apagado contra la tarjeta " + AppPalette.contrast(pal.thumbOff, pal.card),
                    AppPalette.contrast(pal.thumbOff, pal.card) >= 3.0);
        }
    }

    // ------------------------------------------------------------------ plegable desplegado: dos columnas

    @Test
    @Config(qualifiers = "es-rES-sw750dp-w832dp-h750dp-xhdpi")
    public void enElPlegableElContenidoVaEnDosColumnas() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class, new Intent(app, MainActivity.class)).setup().get();
        int w = 1664, h = 1500;
        layout(a, w, h);
        float d = a.getResources().getDisplayMetrics().density;
        // Principal: los ocho accesos en una fila y la lista en dos columnas; todo cabe sin desplazar
        @SuppressWarnings("unchecked") List<View> tiles = (List<View>) field(a, "quickTiles");
        ScrollView home = (ScrollView) field(a, "scroll");
        for (View t : tiles) assertEquals("una sola fila de accesos", topIn(tiles.get(0), home), topIn(t, home));
        View style = SettingsTest.categoryRow(a, R.string.nav_cat_style), learn = SettingsTest.categoryRow(a, R.string.cat_learn);
        assertEquals("dos columnas de paginas a la misma altura", topIn(style, home), topIn(learn, home));
        int[] sx = new int[2], lx = new int[2];
        style.getLocationInWindow(sx);
        learn.getLocationInWindow(lx);
        assertTrue(lx[0] > sx[0] + style.getWidth() / 2);
        View panel = (View) field(a, "previewPanel");
        View help = SettingsTest.categoryRow(a, R.string.aj_sec_help);
        assertTrue("las diez paginas en la primera pantalla", topIn(help, home) + help.getHeight() <= h - panel.getHeight());
        assertTrue("el contenido usa el ancho (antes, una columna de 640 dp)", ((View) field(a, "homeColumn")).getWidth() >= Math.round(760 * d));
        // Una pagina: sus grupos, repartidos en dos columnas
        a.goTo(MainActivity.PAGE_TOUCH, "opt_vibrate");
        idle();
        layout(a, w, h);
        rest();
        View sound = a.findRow(MainActivity.PAGE_TOUCH, "opt_sound").view, glide = a.findRow(MainActivity.PAGE_TOUCH, "opt_glide").view;
        int[] p1 = new int[2], p2 = new int[2];
        sound.getLocationInWindow(p1);
        glide.getLocationInWindow(p2);
        assertTrue("Sonido a la izquierda y Deslizar a la derecha", p2[0] > p1[0] + sound.getWidth() / 2);
        assertTrue(shown(a.findRow(MainActivity.PAGE_TOUCH, "opt_vibrate").view));
        // Nada se sale por los lados
        for (View v : all(a.getWindow().getDecorView())) {
            if (!shown(v) || v instanceof ViewGroup || v.getWidth() == 0) continue;
            int[] at = new int[2];
            v.getLocationInWindow(at);
            assertTrue("dentro del ancho: " + v, at[0] >= 0 && at[0] + v.getWidth() <= w);
        }
    }

    /** Guarda una captura para mirarla (solo con -Dnav.dir). */
    @SuppressWarnings("unused")
    private static void shot(MainActivity a, String name) throws Exception {
        String dir = System.getProperty("nav.dir");
        if (dir == null) return;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(b));
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
