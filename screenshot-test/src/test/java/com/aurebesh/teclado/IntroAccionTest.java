package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Looper;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * La tecla intro frente a lo que pide cada campo: accion del editor (tambien en campos de varias lineas, que es como
 * declaran "intro envia" las barras de respuesta de las apps de chat), accion a medida, salto de linea cuando la app
 * lo pide, el modo de pantalla completa solo en apaisado de verdad y la ficha de diagnostico del campo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class IntroAccionTest extends ArnesServicio {

    /** Lo que deja un campo de chat con autocompletado: texto, varias lineas, mayuscula de frase. */
    private static final int MULTI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            | InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE;

    @Test
    public void variasLineasConEnviarEjecutaLaAccion() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        assertEquals("la tecla se dibuja como enviar", 2, AurebeshIME.enterAction(ime.info));
        more("hola");
        assertFalse("no mete un salto de linea", enter().contains("\n"));
        assertEquals(Arrays.asList(EditorInfo.IME_ACTION_SEND), actions);
    }

    @Test
    public void siLaAppPideSaltoDeLineaEsSaltoDeLinea() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_ENTER_ACTION, "");
        assertEquals("la tecla se dibuja como intro", 0, AurebeshIME.enterAction(ime.info));
        more("hola");
        assertTrue(enter().endsWith("\n"));
        assertTrue("sin accion", actions.isEmpty());
    }

    @Test
    public void laAccionAMedidaEjecutaSuIdentificador() throws Exception {
        newField(NORMAL, EditorInfo.IME_ACTION_DONE, "");
        ime.info.actionLabel = "Enviar";
        ime.info.actionId = 77;
        assertEquals("accion propia de la app: se dibuja como enviar", 2, AurebeshIME.enterAction(ime.info));
        more("hola");
        enter();
        assertEquals("se ejecuta el identificador de la app, no el de imeOptions", Arrays.asList(77), actions);
        assertEquals("hola", text.toString());
    }

    @Test
    public void laAccionAMedidaConCodigoEstandarConservaSuIcono() {
        EditorInfo i = new EditorInfo();
        i.inputType = NORMAL;
        i.imeOptions = EditorInfo.IME_ACTION_UNSPECIFIED;
        i.actionLabel = "Buscar";
        i.actionId = EditorInfo.IME_ACTION_SEARCH;
        assertEquals(1, AurebeshIME.enterAction(i));
        i.actionId = EditorInfo.IME_ACTION_NEXT;
        assertEquals(3, AurebeshIME.enterAction(i));
        i.actionId = EditorInfo.IME_ACTION_DONE;
        assertEquals(4, AurebeshIME.enterAction(i));
        i.imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION;
        assertEquals("la bandera de la app manda", 0, AurebeshIME.enterAction(i));
    }

    @Test
    public void laAccionAMedidaConSaltoDeLineaPedidoEsIntro() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_ENTER_ACTION, "");
        ime.info.actionLabel = "Enviar";
        ime.info.actionId = 77;
        more("hola");
        assertTrue(enter().endsWith("\n"));
        assertTrue(actions.isEmpty());
    }

    @Test
    public void sinAccionYUnaLineaMandaLaTeclaIntro() throws Exception {
        newField(NORMAL, EditorInfo.IME_ACTION_NONE, "");
        more("hola");
        ops.clear();
        enter();
        assertTrue("tecla intro de teclado fisico: " + ops, ops.contains("ENTER"));
        assertTrue(actions.isEmpty());
    }

    @Test
    public void laAccionSaleDespuesDeCerrarLaPalabra() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        more("tambien");
        ops.clear();
        enter();
        assertEquals("la tilde se pone antes de enviar", "también", text.toString());
        assertEquals(Arrays.asList(EditorInfo.IME_ACTION_SEND), actions);
    }

    @Test
    public void pantallaCompletaSoloEnApaisadoDeVerdad() {
        assertTrue("telefono apaisado", AurebeshIME.wideLandscape(pantalla(891, 387, true)));
        assertTrue("telefono apaisado 3:2", AurebeshIME.wideLandscape(pantalla(600, 400, true)));
        assertFalse("pantalla casi cuadrada declarada apaisada", AurebeshIME.wideLandscape(pantalla(399, 337, true)));
        assertFalse("plegable desplegado", AurebeshIME.wideLandscape(pantalla(832, 726, true)));
        assertFalse("tableta apaisada", AurebeshIME.wideLandscape(pantalla(1280, 776, true)));
        assertFalse("vertical", AurebeshIME.wideLandscape(pantalla(411, 867, false)));
    }

    private static Configuration pantalla(int w, int h, boolean landscape) {
        Configuration c = new Configuration();
        c.screenWidthDp = w;
        c.screenHeightDp = h;
        c.orientation = landscape ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
        return c;
    }

    @Test
    public void laFichaDeDiagnosticoSustituyeALaPalabraClave() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        ime.info.packageName = "com.ejemplo.chat";
        more("hola");
        enter();
        more(" " + AurebeshIME.DIAG_WORD);
        String t = text.toString();
        assertFalse("la palabra clave desaparece: " + t, t.contains(AurebeshIME.DIAG_WORD));
        assertTrue(t, t.contains("[Aurebesh "));
        assertTrue(t, t.contains("app=com.ejemplo.chat"));
        assertTrue(t, t.contains("tipo=0x" + Integer.toHexString(MULTI)));
        assertTrue(t, t.contains("opciones=0x" + Integer.toHexString(EditorInfo.IME_ACTION_SEND)));
        assertTrue("lo que hizo la ultima pulsacion de intro: " + t, t.contains("intro=accion " + EditorInfo.IME_ACTION_SEND));
        ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        assertTrue("queda tambien en el portapapeles",
                cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemAt(0).getText().toString().contains("app=com.ejemplo.chat"));
        assertFalse("no lleva lo escrito", t.substring(t.indexOf("[Aurebesh ")).contains("hola"));
    }

    @Test
    public void laFichaDiceSiLaAppVacioElCampoTrasLaAccion() throws Exception {
        newField(MULTI, EditorInfo.IME_ACTION_SEND, "");
        more("hola");
        enter();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS);
        assertTrue(ime.fieldDiag(), ime.fieldDiag().contains("despues: campo con texto"));    // la app no lo envio
        more(" otra");
        enter();
        text.setLength(0);                                                                    // la app envia y vacia el campo
        cursor = 0;
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS);
        assertTrue(ime.fieldDiag(), ime.fieldDiag().contains("despues: campo vacio"));
    }

    /** El asistente de IA en un campo que pide "sin sugerencias" (mensajes y comentarios de Instagram). */
    @Test
    public void elAsistenteValeEnCamposSinSugerencias() throws Exception {
        Object tray = imeField("ai");
        java.lang.reflect.Field allowed = tray.getClass().getDeclaredField("fieldAllowed");
        allowed.setAccessible(true);
        newField(MULTI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, EditorInfo.IME_ACTION_SEND, "");
        assertTrue("campo de chat sin sugerencias: el asistente se puede usar", allowed.getBoolean(tray));
        newField(NORMAL, 0, "");
        assertTrue(allowed.getBoolean(tray));
        newField(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 0, "");
        assertFalse("en contrasenas, no", allowed.getBoolean(tray));
        newField(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, 0, "");
        assertFalse("ni en direcciones web", allowed.getBoolean(tray));
        newField(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 0, "");
        assertFalse("ni en correos", allowed.getBoolean(tray));
        newField(InputType.TYPE_CLASS_NUMBER, 0, "");
        assertFalse("ni en campos numericos", allowed.getBoolean(tray));
    }

    @Test
    public void enContrasenasLaPalabraClaveNoHaceNada() throws Exception {
        newField(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 0, "");
        more(AurebeshIME.DIAG_WORD);
        assertEquals(AurebeshIME.DIAG_WORD, text.toString());
    }

    @Test
    public void laPalabraClaveTambienValeConMayusculaInicial() throws Exception {
        newField();
        keys("Qqdiag");
        assertTrue(text.toString(), text.toString().startsWith("[Aurebesh "));
    }
}
