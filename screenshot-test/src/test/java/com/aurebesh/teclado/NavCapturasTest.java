package com.aurebesh.teclado;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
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
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.time.Duration;

/**
 * Capturas de la navegacion de la app (principal, paginas y buscador) en telefono (411 x 914 dp) y plegable
 * desplegado (832 x 750 dp). No comprueba nada: dibuja la actividad real a PNG para mirarla. Solo corre si se pide,
 * con {@code -Dnav.dir=<carpeta de salida>} (asi no alarga la pasada normal de pruebas).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-sw411dp-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NavCapturasTest {

    private static final String PHONE = "sw411dp-w411dp-h914dp-xhdpi";
    private static final String FOLD = "sw750dp-w832dp-h750dp-xhdpi";
    private static final String[] KEYS = {MainActivity.PAGE_LEARN, MainActivity.PAGE_KEYS, MainActivity.PAGE_STYLE,
            MainActivity.PAGE_SIZE, MainActivity.PAGE_SMART, MainActivity.PAGE_TOUCH, MainActivity.PAGE_CLIPBOARD,
            MainActivity.PAGE_AI, MainActivity.PAGE_PRIVACY, MainActivity.PAGE_HELP};

    private Application app;
    private String oldMaker, oldModel;
    private File out;

    @Before
    public void setUp() {
        String dir = System.getProperty("nav.dir");
        Assume.assumeTrue("sin -Dnav.dir no se dibuja nada", dir != null && !dir.isEmpty());
        out = new File(dir);
        out.mkdirs();
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        oldMaker = Build.MANUFACTURER;
        oldModel = Build.MODEL;
        ReflectionHelpers.setStaticField(Build.class, "MANUFACTURER", "samsung");
        DeviceInfo.semOverride = 180000;                 // One UI 9.0: el telefono del dueno
    }

    @After
    public void tearDown() {
        if (oldMaker == null) return;
        ReflectionHelpers.setStaticField(Build.class, "MANUFACTURER", oldMaker);
        ReflectionHelpers.setStaticField(Build.class, "MODEL", oldModel);
        DeviceInfo.semOverride = null;
        RuntimeEnvironment.setQualifiers("es-rMX-" + PHONE);
    }

    private static void idle() {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(1500));
        ShadowLooper.shadowMainLooper().idle();
    }

    private MainActivity create(String section) {
        Intent i = new Intent(app, MainActivity.class);
        if (section != null) i.putExtra("section", section);
        MainActivity a = Robolectric.buildActivity(MainActivity.class, i).setup().get();
        idle();
        return a;
    }

    private void selectKeyboard(boolean on) {
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD,
                on ? app.getPackageName() + "/.AurebeshIME" : null);
    }

    private static Object field(Object o, String name) {
        try {
            Field f = MainActivity.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void layout(MainActivity a, int w, int h) {
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 3; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
    }

    private static Bitmap draw(MainActivity a, int w, int h) {
        layout(a, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(b));
        return b;
    }

    private void save(Bitmap b, String name) throws Exception {
        File f = new File(out, name);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        System.out.println("SHOT " + f.getPath() + " " + b.getWidth() + "x" + b.getHeight());
    }

    /** Corta una tira alta en trozos del alto de la pantalla y los pone lado a lado, {@code cols} por hoja. */
    private void sheets(Bitmap tall, int chunk, int cols, String base) throws Exception {
        int n = (int) Math.ceil(tall.getHeight() / (double) chunk);
        int gap = 16, w = tall.getWidth();
        for (int s = 0; s * cols < n; s++) {
            int count = Math.min(cols, n - s * cols);
            Bitmap sheet = Bitmap.createBitmap(count * w + (count - 1) * gap, chunk, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(sheet);
            c.drawColor(0xFFFF00FF);
            for (int k = 0; k < count; k++) {
                int top = (s * cols + k) * chunk;
                int hh = Math.min(chunk, tall.getHeight() - top);
                c.drawBitmap(tall, new Rect(0, top, w, top + hh), new Rect(k * (w + gap), 0, k * (w + gap) + w, hh), null);
            }
            save(sheet, base + "_hoja" + (s + 1) + ".png");
        }
    }

    /** La pantalla entera (sin limite de alto) de la principal o de la pagina abierta, en hojas. */
    private void whole(MainActivity a, int w, int h, int cols, String base) throws Exception {
        layout(a, w, h);
        boolean page = a.openPageKey() != null;
        ScrollView sv = (ScrollView) field(a, page ? "pageScroll" : "scroll");
        int top = 0;
        for (View v = sv; v != null && v != a.getWindow().getDecorView(); v = v.getParent() instanceof View ? (View) v.getParent() : null) top += v.getTop();
        int full = sv.getChildAt(0).getHeight() + top;
        sheets(draw(a, w, Math.max(h, full)), h, cols, base);
    }

    private void device(String dev, String qual, String lang, int wDp, int hDp, String theme, boolean all) throws Exception {
        RuntimeEnvironment.setQualifiers(lang + "-" + qual);
        ReflectionHelpers.setStaticField(Build.class, "MODEL", wDp > 600 ? "SM-F966B" : "SM-F766B");
        float d = app.getResources().getDisplayMetrics().density;
        int w = Math.round(wDp * d), h = Math.round(hDp * d);
        int cols = wDp > 600 ? 2 : 3;
        String pre = dev + "_" + theme + "_";
        Prefs.get(app).edit().clear().putString(Prefs.THEME, theme).apply();
        Prefs.ui(app).edit().clear().apply();

        if (all) {
            selectKeyboard(false);
            MainActivity a = create(null);
            save(draw(a, w, h), pre + "00_principal_nueva.png");
            a.setPanelOpen(false);
            idle();
            whole(a, w, h, cols, pre + "00_principal_nueva_entera");
            a.finish();
            Prefs.ui(app).edit().clear().apply();
        }

        selectKeyboard(true);
        MainActivity a = create(null);
        save(draw(a, w, h), pre + "01_principal.png");
        a.setPanelOpen(true);
        idle();
        save(draw(a, w, h), pre + "01_principal_teclado_abierto.png");
        a.setPanelOpen(false);
        idle();
        whole(a, w, h, cols, pre + "01_principal_entera");
        if (all) {
            for (String q : new String[]{"corrector", "vibrar", "color", "respaldo", "xqzw"}) {
                ((EditText) field(a, "searchField")).setText(q);
                idle();
                save(draw(a, w, h), pre + "20_busca_" + q + ".png");
            }
        }
        a.finish();

        for (int i = 0; i < KEYS.length; i++) {
            String n = pre + String.format(java.util.Locale.ROOT, "%02d_%s", i + 2, KEYS[i]);
            Prefs.ui(app).edit().clear().apply();
            a = create(KEYS[i]);
            save(draw(a, w, h), n + ".png");
            if (all) {
                a.setPanelOpen(false);
                idle();
                whole(a, w, h, cols, n + "_entera");
            }
            a.finish();
        }
        if (all) {
            // El asistente con "Servidor propio" elegido: solo se ve su bloque, con las etiquetas de los campos
            Prefs.ui(app).edit().clear().apply();
            Prefs.get(app).edit().putString(AiModels.MODE, AiModels.MODE_REMOTE).apply();
            a = create(MainActivity.PAGE_AI);
            save(draw(a, w, h), pre + "09_ai_servidor.png");
            a.finish();
            Prefs.get(app).edit().remove(AiModels.MODE).apply();
        }
    }

    @Test
    public void telefono() throws Exception { device("tel", PHONE, "es-rMX", 411, 914, "estelar", true); }

    @Test
    public void telefonoOscuro() throws Exception { device("tel", PHONE, "es-rMX", 411, 914, "noche", false); }

    @Test
    public void telefonoAleman() throws Exception { device("tel_de", PHONE, "de-rDE", 411, 914, "datapad", false); }

    @Test
    public void plegable() throws Exception { device("fold", FOLD, "es-rMX", 832, 750, "estelar", true); }
}
