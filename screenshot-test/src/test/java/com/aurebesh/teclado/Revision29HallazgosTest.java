package com.aurebesh.teclado;

import android.os.Looper;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Revision r3 de la 2.9 (servicio). H2: la comprobacion que editorAction() deja para 700 ms despues lee el campo que
 * haya entonces, sea otro o de contrasena, y sigue viva tras onDestroy. H3: la palabra de diagnostico tecleada en dos
 * trozos con el cursor movido entre medias borra seis caracteres que no son la palabra.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
public class Revision29HallazgosTest extends ArnesServicio {

    private static final int MULTI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private static final int PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final int URL = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
    private final List<String> calls = new ArrayList<>();

    @Override
    protected InputConnection editor() {
        final InputConnection real = super.editor();
        return (InputConnection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{InputConnection.class},
                new InvocationHandler() {
                    @Override public Object invoke(Object proxy, Method m, Object[] a) throws Throwable {
                        calls.add(m.getName());
                        return m.invoke(real, a);
                    }
                });
    }

    private List<String> reads() {
        List<String> r = new ArrayList<>();
        for (String c : calls) if (c.startsWith("getText") || c.equals("getSelectedText") || c.equals("getExtractedText")) r.add(c);
        return r;
    }

    private void later() { Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS); }

    // ------------------------------------------------------------------ H2

    /** Usuario + "Siguiente": a los 700 ms el campo es la contrasena; ni se lee ni se apunta su estado al campo anterior. */
    @Test
    public void laComprobacionDiferidaNoLeeElCampoAlQueSeSalto() throws Exception {
        newField(NORMAL, EditorInfo.IME_ACTION_NEXT, "");
        more("juan");
        enter();
        newField(PASS, EditorInfo.IME_ACTION_DONE, "secreto");     // la app pasa el foco a la contrasena, ya rellena
        calls.clear();
        later();
        assertEquals("lecturas en el campo de contrasena: " + calls, 0, reads().size());
        newField(NORMAL, 0, "");
        String d = ime.fieldDiag();
        assertFalse("el estado de la contrasena no es el resultado de la intro del usuario: " + d, d.contains("campo con texto"));
        assertTrue(d, d.contains("intro=accion " + EditorInfo.IME_ACTION_NEXT + ", despues: otro campo"));
    }

    /** Intro ("Listo") dentro de la contrasena: tampoco se lee despues. */
    @Test
    public void laComprobacionDiferidaNoLeeLaContrasenaTrasSuIntro() throws Exception {
        newField(PASS, EditorInfo.IME_ACTION_DONE, "");
        more("clave");
        enter();
        assertEquals("[" + EditorInfo.IME_ACTION_DONE + "]", actions.toString());
        calls.clear();
        later();
        assertEquals("lecturas en el campo de contrasena: " + calls, 0, reads().size());
    }

    /** El servicio se destruye con la comprobacion pendiente: no vuelve a tocar la conexion. */
    @Test
    public void laComprobacionDiferidaSeCancelaAlDestruirElServicio() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        more("hola");
        enter();
        calls.clear();
        ime.onDestroy();
        later();
        assertEquals("llamadas a la conexion tras onDestroy: " + calls, 0, calls.size());
    }

    /** Lo que ya funcionaba sigue igual: mismo campo (aunque la app lo reinicie al enviar) -> vacio o con texto. */
    @Test
    public void enElMismoCampoLaComprobacionSigueDiciendoSiSeVacio() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        more("hola");
        enter();
        later();
        assertTrue(ime.fieldDiag(), ime.fieldDiag().contains("intro=accion " + EditorInfo.IME_ACTION_SEND + ", despues: campo con texto"));
        more(" otra");
        enter();
        restart("");                                               // la app envia, vacia el campo y reinicia la entrada
        later();
        assertTrue(ime.fieldDiag(), ime.fieldDiag().contains("intro=accion " + EditorInfo.IME_ACTION_SEND + ", despues: campo vacio"));
    }

    // ------------------------------------------------------------------ H3

    /** Direccion web (sin sugerencias: typedRun no se vacia al mover el cursor): "qqd", toque detras de "https://", "iag". */
    @Test
    public void laPalabraClaveEnDosTrozosNoBorraLaDireccion() throws Exception {
        newField(URL, EditorInfo.IME_ACTION_GO, "https://ejemplo.mx/pagina");
        more("qqd");
        moveTo(8);
        more("iag");
        assertEquals("https://iagejemplo.mx/paginaqqd", text.toString());
    }

    /** Lo mismo con el texto predictivo apagado, en un campo normal. */
    @Test
    public void laPalabraClaveEnDosTrozosNoBorraElMensaje() throws Exception {
        Prefs.get(app).edit().putBoolean(Prefs.AUTOCORRECT, false).apply();
        settle();
        newField(NORMAL, 0, "Nos vemos el lunes");
        more(" qqd");
        moveTo(3);
        more("iag");
        assertEquals("Nosiag vemos el lunes qqd", text.toString());
    }

    /** Tecleada seguida sigue funcionando en esos mismos campos, en mayusculas y tras corregir una letra. */
    @Test
    public void laPalabraClaveSeguidaSigueDandoLaFicha() throws Exception {
        newField(URL, EditorInfo.IME_ACTION_GO, "https://ejemplo.mx/");
        more("qqdiag");
        assertTrue(text.toString(), text.toString().startsWith("https://ejemplo.mx/[Aurebesh ") && !text.toString().contains("qqdiag"));
        Prefs.get(app).edit().putBoolean(Prefs.AUTOCORRECT, false).apply();
        settle();
        newField(NORMAL, 0, "Nos vemos ");
        fast("QQDIAG");
        assertTrue(text.toString(), text.toString().startsWith("Nos vemos [Aurebesh "));
        newField();
        more("hola qqdiax");
        delete();
        more("g");
        assertTrue(text.toString(), text.toString().startsWith("hola [Aurebesh ") && !text.toString().contains("qqdia"));
    }
}
