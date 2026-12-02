package com.aurebesh.teclado;

import android.app.Activity;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Method;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Revision r3: en pantallas de 600 dp o mas, el alto que la vista se mide al crearse (cuando aun no tiene ancho) sale
 * con los pasos de fila de telefono (64/56 dp) y las teclas se colocan con los de pantalla ancha (63,2/52,4 dp).
 * Aqui la vista pasa por el recorrido real de ViewRootImpl dentro de una actividad, como en el dispositivo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-sw750dp-w832dp-h750dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Revision29AltoTest {

    private static float callF(Object o, String name) throws Exception {
        Method m = AurebeshKeyboardView.class.getDeclaredMethod(name);
        m.setAccessible(true);
        return (Float) m.invoke(o);
    }

    private static float rowsBottom(AurebeshKeyboardView kb) {
        float b = 0;
        for (List<AurebeshKeyboardView.Key> row : kb.currentRows()) for (AurebeshKeyboardView.Key k : row) b = Math.max(b, k.rect.bottom);
        return b;
    }

    @Test
    public void elAltoMedidoAlCrearLaVistaCoincideConSusFilas() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        float dp = a.getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(a);
        AurebeshKeyboardView kb = new AurebeshKeyboardView(a);
        kb.applyPrefs(true, false, false, true, Themes.NOCHE.id, true, false, 1f);
        kb.setToolbar(true);
        root.addView(kb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        a.setContentView(root);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        StringBuilder log = new StringBuilder();
        float band = callF(kb, "bottomBand");
        float first = kb.getHeight(), rows1 = rowsBottom(kb) + band;
        log.append("ancho vista=").append(kb.getWidth() / dp).append(" dp, dividido=").append(kb.isSplit()).append('\n');
        log.append("primera pasada: alto vista=").append(first / dp).append(" dp; cinta+filas+banda=").append(rows1 / dp).append(" dp\n");
        // Lo que hace el servicio en cada campo nuevo (onStartInputView -> resetToLetters -> requestLayout)
        kb.resetToLetters();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        float second = kb.getHeight(), rows2 = rowsBottom(kb) + band;
        log.append("tras resetToLetters: alto vista=").append(second / dp).append(" dp; cinta+filas+banda=").append(rows2 / dp).append(" dp\n");
        if (new File("../ENTREGA").isDirectory()) {            // solo en la copia de la revision
            try (FileWriter fw = new FileWriter(new File("../ENTREGA/alto-r3.txt"))) { fw.write(log.toString()); }
        }
        assertEquals("el alto de la vista al crearla debe ser cinta + filas + banda\n" + log, rows1, first, 1.5f);
        assertEquals("y no debe cambiar al volver a medir\n" + log, first, second, 1.5f);
    }
}
