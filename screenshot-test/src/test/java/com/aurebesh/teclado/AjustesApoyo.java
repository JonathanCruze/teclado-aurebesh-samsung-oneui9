package com.aurebesh.teclado;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Ayudas comunes de las pruebas de la app de ajustes (Ajustes*Test, BuscadorFrasesTest). No es una prueba. Con
 * {@code -Dfotos.dir=<carpeta>} las pruebas que dibujan dejan ahi su captura.
 */
final class AjustesApoyo {
    private AjustesApoyo() {}

    /** Las diez paginas, en el orden de la lista. */
    static final String[] PAGINAS = {MainActivity.PAGE_STYLE, MainActivity.PAGE_SIZE, MainActivity.PAGE_KEYS, MainActivity.PAGE_SMART,
            MainActivity.PAGE_TOUCH, MainActivity.PAGE_LEARN, MainActivity.PAGE_CLIPBOARD, MainActivity.PAGE_AI, MainActivity.PAGE_PRIVACY,
            MainActivity.PAGE_HELP};

    static Application app() { return (Application) RuntimeEnvironment.getApplication(); }

    /** Preferencias limpias y, si se pide, el teclado ya elegido (lo normal para quien entra a cambiar algo). */
    static void limpio(boolean elegido) {
        Application app = app();
        Prefs.get(app).edit().clear().commit();
        Prefs.ui(app).edit().clear().commit();
        Prefs.migrate(app);
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD,
                elegido ? app.getPackageName() + "/.AurebeshIME" : null);
    }

    static void idle() {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(60));
        ShadowLooper.shadowMainLooper().idle();
    }

    /** Deja acabar animaciones y resaltados. */
    static void reposo() {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(3000));
        ShadowLooper.shadowMainLooper().idle();
    }

    static ActivityController<MainActivity> controlador(String section) {
        Intent i = new Intent(app(), MainActivity.class);
        if (section != null) i.putExtra("section", section);
        return Robolectric.buildActivity(MainActivity.class, i);
    }

    static MainActivity crear(String section, int w, int h) {
        MainActivity a = controlador(section).setup().get();
        layout(a, w, h);
        return a;
    }

    static void layout(MainActivity a, int w, int h) {
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 3; i++) {
            // Como ViewRootImpl con las peticiones hechas durante una pasada (el relleno que deja sitio al panel se pone
            // en un oyente de layout): se repite la pasada para todo el arbol
            for (View v : todas(root)) v.forceLayout();
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
    }

    static Object campo(Object o, String name) {
        try {
            Field f = MainActivity.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static EditText buscador(MainActivity a) { return (EditText) campo(a, "searchField"); }
    static ScrollView pagina(MainActivity a) { return (ScrollView) campo(a, "pageScroll"); }
    static ScrollView principal(MainActivity a) { return (ScrollView) campo(a, "scroll"); }

    static List<View> todas(View root) {
        List<View> out = new ArrayList<>();
        recoger(root, out);
        return out;
    }

    private static void recoger(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recoger(g.getChildAt(i), out);
        }
    }

    /** Primer TextView visible con ese texto exacto. */
    static TextView texto(MainActivity a, String s) {
        for (View v : todas(a.getWindow().getDecorView())) {
            if (v instanceof TextView && v.isShown() && s.contentEquals(((TextView) v).getText())) return (TextView) v;
        }
        return null;
    }

    /** Primera vista visible con esa descripcion accesible exacta. */
    static View descrita(MainActivity a, String s) {
        for (View v : todas(a.getWindow().getDecorView())) {
            if (v.isShown() && v.getContentDescription() != null && s.contentEquals(v.getContentDescription())) return v;
        }
        return null;
    }

    /** Posicion en pantalla (px desde lo alto de la ventana). */
    static int arriba(View v) {
        int[] xy = new int[2];
        v.getLocationInWindow(xy);
        return xy[1];
    }

    static int izquierda(View v) {
        int[] xy = new int[2];
        v.getLocationInWindow(xy);
        return xy[0];
    }

    static Bitmap dibujar(MainActivity a, int w, int h) {
        layout(a, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(b));
        return b;
    }

    static void guardar(Bitmap b, String name) {
        String dir = System.getProperty("fotos.dir");
        if (dir == null || dir.isEmpty()) return;
        File f = new File(dir, name);
        f.getParentFile().mkdirs();
        try (FileOutputStream fos = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("SHOT " + f.getPath() + " " + b.getWidth() + "x" + b.getHeight());
    }

    /** Titulos de los resultados que el buscador enseña en pantalla, en orden. */
    static List<String> resultadosVisibles(MainActivity a) {
        List<String> out = new ArrayList<>();
        ViewGroup res = (ViewGroup) campo(a, "searchResults");
        if (res.getVisibility() != View.VISIBLE) return out;
        for (View v : todas(res)) {
            if (v.getTag() instanceof SettingsSearch.Entry && v.getContentDescription() != null) out.add(v.getContentDescription().toString());
        }
        return out;
    }

    static List<View> filasDeResultado(MainActivity a) {
        List<View> out = new ArrayList<>();
        ViewGroup res = (ViewGroup) campo(a, "searchResults");
        for (View v : todas(res)) if (v.getTag() instanceof SettingsSearch.Entry) out.add(v);
        return out;
    }
}
