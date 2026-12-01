package com.aurebesh.teclado;

import android.app.Application;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * El teclado dividido en el Galaxy Z Fold desplegado (832 x 750 dp) con las medidas de Samsung Keyboard, tomadas de una
 * captura del dueño: mitades de 5,5 teclas de 58,2 dp pegadas a 18 dp del borde, caras de 47 x 54 dp (42,8 la fila de
 * numeros) separadas 11,2 dp en horizontal y 9,3 en vertical, la fila central corrida media tecla hacia el hueco y, en
 * la fila inferior, la tecla de signos de una tecla con un espacio de 3,5.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-sw750dp-w832dp-h750dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FoldSamsungTest {

    private float dp;

    private AurebeshKeyboardView keyboard() {
        Application app = (Application) RuntimeEnvironment.getApplication();
        dp = app.getResources().getDisplayMetrics().density;
        int w = Math.round(832 * dp);
        AurebeshKeyboardView kb = new AurebeshKeyboardView(app);
        kb.applyPrefs(true, false, false, true, Themes.NOCHE.id, true, false, 1f);
        kb.setEnterAction(0);
        kb.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        kb.layout(0, 0, w, kb.getMeasuredHeight());
        return kb;
    }

    private void cell(String what, AurebeshKeyboardView.Key k, float left, float right) {
        assertEquals(what + " izquierda", left, k.rect.left / dp, 0.6f);
        assertEquals(what + " derecha", right, k.rect.right / dp, 0.6f);
    }

    @Test
    public void lasTeclasOcupanElSitioDeLasDeSamsung() {
        AurebeshKeyboardView kb = keyboard();
        assertTrue("en el Fold desplegado el teclado sale dividido", kb.isSplit());
        // Fila de numeros y fila superior: cinco teclas al borde de cada lado
        cell("1", kb.keyFor("1"), 18.1f, 76.4f);
        cell("5", kb.keyFor("5"), 251.1f, 309.3f);
        cell("6", kb.keyFor("6"), 522.7f, 580.9f);
        cell("0", kb.keyFor("0"), 755.6f, 813.9f);
        cell("q", kb.keyFor("q"), 18.1f, 76.4f);
        cell("p", kb.keyFor("p"), 755.6f, 813.9f);
        // Fila central: corrida media tecla hacia el hueco
        cell("a", kb.keyFor("a"), 47.3f, 105.5f);
        cell("g", kb.keyFor("g"), 280.2f, 338.5f);
        cell("h", kb.keyFor("h"), 493.5f, 551.8f);
        cell("\u00f1", kb.keyFor("\u00f1"), 726.5f, 784.7f);
        // Fila de la z: mayusculas y borrar de tecla y media en los bordes
        cell("mayusculas", kb.keyFor(AurebeshKeyboardView.CODE_SHIFT), 18.1f, 105.5f);
        cell("v", kb.keyFor("v"), 280.2f, 338.5f);
        cell("b", kb.keyFor("b"), 551.8f, 610.0f);
        cell("borrar", kb.keyFor(AurebeshKeyboardView.CODE_DELETE), 726.5f, 813.9f);
        // Fila inferior: signos (1), coma (1) y espacio (3,5); espacio (3), punto (1) e intro (1,5)
        cell("signos", kb.keyFor(AurebeshKeyboardView.CODE_MODE), 18.1f, 76.4f);
        cell("coma", kb.keyFor(","), 76.4f, 134.6f);
        cell("punto", kb.keyFor("."), 668.3f, 726.5f);
        cell("intro", kb.keyFor(AurebeshKeyboardView.CODE_ENTER), 726.5f, 813.9f);
        float[] spaces = new float[4];
        int n = 0;
        for (java.util.List<AurebeshKeyboardView.Key> row : kb.currentRows()) {
            for (AurebeshKeyboardView.Key k : row) {
                if (k.code == AurebeshKeyboardView.CODE_SPACE && !k.rect.isEmpty()) { spaces[n++] = k.rect.left / dp; spaces[n++] = k.rect.right / dp; }
            }
        }
        assertEquals("dos mitades de espacio", 4, n);
        assertEquals(134.6f, spaces[0], 0.6f);
        assertEquals(338.5f, spaces[1], 0.6f);
        assertEquals(493.5f, spaces[2], 0.6f);
        assertEquals(668.3f, spaces[3], 0.6f);
    }

    @Test
    public void elPasoDeLasFilasYElAireEntreTeclas() {
        AurebeshKeyboardView kb = keyboard();
        float top1 = kb.keyFor("1").rect.top / dp, topQ = kb.keyFor("q").rect.top / dp, topA = kb.keyFor("a").rect.top / dp;
        float topZ = kb.keyFor("z").rect.top / dp, topBottom = kb.keyFor(",").rect.top / dp;
        assertEquals("paso de la fila de numeros", 52.4f, topQ - top1, 0.3f);
        assertEquals("paso de las filas de letras", 63.2f, topA - topQ, 0.3f);
        assertEquals(63.2f, topZ - topA, 0.3f);
        assertEquals(63.2f, topBottom - topZ, 0.3f);
        float[] inset = kb.faceInsets();
        float unit = kb.keyFor("q").rect.width() / dp;
        assertEquals("tecla de 58,2 dp de paso", 58.2f, unit, 0.3f);
        assertEquals("cara de 47 dp de ancho", 47f, unit - 2 * inset[0] / dp, 0.6f);
        assertEquals("cara de 54 dp de alto", 54f, 63.2f - 2 * inset[1] / dp, 0.6f);
        assertEquals("cara de 42,8 dp en la fila de numeros", 42.8f, 52.4f - 2 * inset[1] / dp, 0.8f);
    }

    /** Todas las teclas tienen la misma esquina, la de Imperial (y la de Samsung Keyboard): 4 dp. */
    @Test
    public void todosLosTemasCompartenLaEsquinaDeImperial() {
        for (Themes.Theme t : Themes.ALL) assertEquals(t.id, Themes.IMPERIAL.radiusDp, t.radiusDp, 0f);
        assertEquals(4f, Themes.IMPERIAL.radiusDp, 0f);
    }
}
