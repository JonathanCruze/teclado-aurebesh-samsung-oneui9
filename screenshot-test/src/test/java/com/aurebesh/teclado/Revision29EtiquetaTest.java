package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Revision r3 de la 2.9. H5: en el teclado dividido la tecla de signos ("?123" / "abc") mide ahora una unidad (antes
 * 1,5) y su rotulo se dibuja siempre con 10 dp de alto: donde la unidad es pequena (dividido "siempre" en un telefono)
 * el rotulo es mas ancho que la cara de la tecla y se sale de ella. Se mira en pixeles: entre la cara de la tecla de
 * signos y la de su vecina solo puede haber fondo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Revision29EtiquetaTest {

    private static final StringBuilder LOG = new StringBuilder();

    private static Object get(Object o, String name) throws Exception {
        Field f = AurebeshKeyboardView.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void set(Object o, String name, Object v) throws Exception {
        Field f = AurebeshKeyboardView.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    private static AurebeshKeyboardView.Key key(AurebeshKeyboardView kb, int code) {
        for (List<AurebeshKeyboardView.Key> row : kb.currentRows()) for (AurebeshKeyboardView.Key k : row) if (k.code == code) return k;
        return null;
    }

    private static float labelWidth(AurebeshKeyboardView kb, String word, float h) throws Exception {
        float total = 0;
        for (Glyphs.Token t : Glyphs.tokenize(word, false)) total += Glyphs.tokenWidth(t, h, (Paint) get(kb, "textPaint"));
        return total;
    }

    /** Pixeles que no son fondo a los lados de la cara de la tecla de signos, a la altura del rotulo. */
    private int inkOutside(String name, int wdp, int splitMode, float box, String page) throws Exception {
        Application app = (Application) RuntimeEnvironment.getApplication();
        float dp = app.getResources().getDisplayMetrics().density;
        int w = Math.round(wdp * dp);
        AurebeshKeyboardView kb = new AurebeshKeyboardView(app);
        kb.applyPrefs(true, false, false, true, Themes.NOCHE.id, true, false, 1f);
        kb.setToolbar(true);
        kb.setSplitMode(splitMode);
        kb.setSplitBox(box);
        kb.setEnterAction(0);
        for (int i = 0; i < 2; i++) {
            if (page != null) set(kb, "current", get(kb, page));
            kb.requestLayout();
            kb.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            kb.layout(0, 0, w, kb.getMeasuredHeight());
        }
        Bitmap b = Bitmap.createBitmap(w, kb.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        kb.draw(new Canvas(b));
        AurebeshKeyboardView.Key mode = key(kb, AurebeshKeyboardView.CODE_MODE);
        float[] in = kb.faceInsets();
        RectF face = new RectF(mode.rect.left + in[0], mode.rect.top + in[1], mode.rect.right - in[0], mode.rect.bottom - in[1]);
        int cy = Math.round(face.centerY()), half = Math.round(7 * dp);
        int bg = Themes.NOCHE.bg;
        int ink = 0;
        // a la derecha: del borde de la cara al de la vecina (2 x aire); a la izquierda: el aire de la celda y el margen
        int r0 = Math.round(face.right) + 2, r1 = Math.round(mode.rect.right + in[0]) - 2;
        int l0 = Math.max(0, Math.round(mode.rect.left - in[0])), l1 = Math.round(face.left) - 2;
        for (int y = cy - half; y <= cy + half; y++) {
            for (int x = r0; x <= r1; x++) if (b.getPixel(x, y) != bg) ink++;
            for (int x = l0; x <= l1; x++) if (b.getPixel(x, y) != bg) ink++;
        }
        float lw = labelWidth(kb, mode.label, 10 * dp);
        LOG.append(String.format(java.util.Locale.ROOT, "%s: ancho %d dp, dividido=%s caja=%.3f, rotulo '%s' de %.1f dp (a 10 dp de alto), cara de %.1f dp, celda de %.1f dp -> pixeles fuera de la cara: %d%n",
                name, wdp, kb.isSplit(), box, mode.label, lw / dp, face.width() / dp, mode.rect.width() / dp, ink));
        if (!new File("../ENTREGA").isDirectory()) return ink;  // el registro y el recorte, solo en la copia de la revision
        try (FileWriter fw = new FileWriter(new File("../ENTREGA/etiqueta-r3.txt"))) { fw.write(LOG.toString()); }
        // recorte ampliado de la esquina inferior izquierda, para verlo
        int cw = Math.min(w, Math.round(mode.rect.right + mode.rect.width() * 1.6f)), ch0 = Math.max(0, Math.round(mode.rect.top - 4 * dp));
        Bitmap crop = Bitmap.createBitmap(b, 0, ch0, cw, b.getHeight() - ch0);
        Bitmap big = Bitmap.createScaledBitmap(crop, crop.getWidth() * 2, crop.getHeight() * 2, false);
        File out = new File("../ENTREGA/fotos", "etiqueta-" + name + ".png");
        out.getParentFile().mkdirs();
        try (FileOutputStream fos = new FileOutputStream(out)) { big.compress(Bitmap.CompressFormat.PNG, 100, fos); }
        return ink;
    }

    @Test
    public void telefonoDivididoSiempre() throws Exception {
        assertEquals("'?123' se sale de su tecla\n" + LOG, 0, inkOutside("tel411-letras", 411, 1, 0.385f, null) + inkOutside("tel411-signos", 411, 1, 0.385f, "symbols"));
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h780dp-xxhdpi")
    public void telefonoPequenoDivididoSiempre() throws Exception {
        assertEquals("'?123' se sale de su tecla\n" + LOG, 0, inkOutside("tel360-letras", 360, 1, 0.385f, null));
    }

    @Test
    @Config(qualifiers = "es-rMX-sw600dp-w600dp-h960dp-mdpi")
    public void tableta600() throws Exception {
        assertEquals("'?123' se sale de su tecla\n" + LOG, 0, inkOutside("tab600-media", 600, 0, 0.385f, null) + inkOutside("tab600-estrecha", 600, 0, 0.33f, null));
    }

    @Test
    @Config(qualifiers = "es-rMX-sw750dp-w832dp-h750dp-420dpi")
    public void foldDesplegado() throws Exception {
        assertEquals("'?123' se sale de su tecla\n" + LOG, 0, inkOutside("fold832-media", 832, 0, 0.385f, null) + inkOutside("fold832-estrecha", 832, 0, 0.33f, null)
                + inkOutside("fold832-signos", 832, 0, 0.385f, "symbols"));
    }
}
