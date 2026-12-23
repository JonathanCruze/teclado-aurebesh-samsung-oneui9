package com.aurebesh.teclado;

import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Lo que tiene que seguir al alcance en la app de ajustes: los modelos descargados cuando el asistente va por un
 * servidor propio, y lo que oye un lector de pantalla en el buscador, los campos del servidor, el indice de
 * secciones y las filas atenuadas.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AjustesAccesoTest {
    private static final int W = 1233, H = 2742;

    @Before
    public void setUp() { AjustesApoyo.limpio(true); }

    /**
     * Con "Servidor propio" elegido, la tarjeta del asistente enseña los campos del servidor y deja los modelos del
     * telefono plegados tras una fila. Los ya descargados (cientos de MB) tienen que poder verse y borrarse sin cambiar
     * de motor: "Respaldo y privacidad › Modelos de IA · Ver" abre la pagina con la lista desplegada, y lo mismo el
     * resultado "Modelos para este telefono" del buscador. (Solo se veia el bloque de la opcion elegida: para borrar
     * un modelo habia que cambiar el motor, borrar y volver a cambiarlo.)
     */
    @Test
    public void verLosModelosConServidorPropioLosEnsena() throws Exception {
        Prefs.get(AjustesApoyo.app()).edit().putString(AiModels.MODE, AiModels.MODE_REMOTE).putBoolean(AiModels.REMOTE_WARNED, true).commit();
        java.io.File descargado = new java.io.File(AiModels.dir(AjustesApoyo.app()), AiModels.DEFAULT.file);
        descargado.getParentFile().mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(descargado)) { out.write(new byte[4096]); }
        try {
            verLosModelos();
        } finally {
            descargado.delete();
        }
    }

    private void verLosModelos() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_PRIVACY, W, H);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        TextView linea = (TextView) AjustesApoyo.campo(a, "dataModels");
        assertNotNull(linea);
        TextView ver = (TextView) ((ViewGroup) linea.getParent()).getChildAt(1);
        assertEquals(a.getString(R.string.aj_view), ver.getText().toString());
        ver.performClick();
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertEquals(MainActivity.PAGE_AI, a.openPageKey());
        View modelos = AiSettingsCard.part((View) AjustesApoyo.campo(a, "aiCard"), AiSettingsCard.PART_MODELS);
        assertTrue("«Modelos de IA · Ver» abre Asistente de IA, pero con Servidor propio elegido la lista de modelos (ver, borrar) esta oculta",
                modelos.isShown());
        assertTrue("sin cambiar de motor", AiModels.remote(AjustesApoyo.app()));
        TextView borrar = null;
        for (View v : AjustesApoyo.todas(modelos)) {
            if (v instanceof TextView && v.isShown() && a.getString(R.string.ai_delete).contentEquals(((TextView) v).getText())) borrar = (TextView) v;
        }
        assertNotNull("el modelo descargado se puede borrar desde ahi", borrar);
        assertTrue("no dice «En uso»: el asistente va por el servidor", AjustesApoyo.texto(a, a.getString(R.string.ai_in_use)) == null);
        assertTrue(borrar.hasOnClickListeners());
        AjustesApoyo.guardar(AjustesApoyo.dibujar(a, W, H), "modelos_con_servidor_propio.png");
        a.onBackPressed();
        assertEquals("Atras vuelve a Respaldo y privacidad", MainActivity.PAGE_PRIVACY, a.openPageKey());
        a.finish();

        // Recien abierta, la pagina no los despliega: los campos del servidor siguen pegados a las dos opciones
        MainActivity b = AjustesApoyo.crear(MainActivity.PAGE_AI, W, H);
        View card = (View) AjustesApoyo.campo(b, "aiCard");
        assertTrue(!AiSettingsCard.part(card, AiSettingsCard.PART_MODELS).isShown());
        View fila = AiSettingsCard.part(card, AiSettingsCard.PART_MODELS_TOGGLE);
        assertTrue("con servidor propio hay una fila que cuenta lo descargado", fila.isShown());
        b.goTo(MainActivity.PAGE_AI, "ai_server_title");
        AjustesApoyo.reposo();
        AjustesApoyo.guardar(AjustesApoyo.dibujar(b, W, H), "servidor_propio_fila_de_modelos.png");
        assertNotNull("y dice cuanto ocupa", AjustesApoyo.texto(b, b.getString(R.string.nav_ai_local_models_some, 1, AiModels.sizeLabel(4096))
                + " " + b.getString(R.string.nav_ai_local_models_hint)));
        // Desde el buscador, "modelos" lleva a la lista desplegada, no al boton de la otra opcion
        b.showRow(b.findRow(MainActivity.PAGE_AI, "ai_models_title"));
        AjustesApoyo.reposo();
        AjustesApoyo.layout(b, W, H);
        assertTrue(AiSettingsCard.part(card, AiSettingsCard.PART_MODELS).isShown());
        assertTrue(b.lastHighlighted() == AiSettingsCard.part(card, AiSettingsCard.PART_MODELS));
    }

    // ------------------------------------------------------------------ accesibilidad de lo nuevo

    /**
     * Los cuatro campos de texto (el buscador y direccion, clave y modelo del servidor) no llevan contentDescription:
     * en un campo editable TalkBack la lee EN LUGAR de lo escrito, y quien no ve no podria oir que busqueda lleva
     * puesta ni que direccion tiene guardada. La etiqueta de un campo se da con la pista o con labelFor.
     */
    @Test
    public void losCamposDeTextoDejanOirLoEscrito() {
        Prefs.get(AjustesApoyo.app()).edit().putString(AiModels.MODE, AiModels.MODE_REMOTE).putBoolean(AiModels.REMOTE_WARNED, true)
                .putString(AiModels.REMOTE_URL, "http://192.168.1.20:11434").commit();
        MainActivity a = AjustesApoyo.crear(null, W, H);
        List<String> fallos = new ArrayList<>();
        EditText buscador = AjustesApoyo.buscador(a);
        buscador.setText("vibracion");
        AccessibilityNodeInfo n = buscador.createAccessibilityNodeInfo();
        if (n.getContentDescription() != null) fallos.add("buscador: con «vibracion» escrito se anuncia «" + n.getContentDescription() + "»");
        buscador.setText("");
        a.goTo(MainActivity.PAGE_AI, "ai_server_title");
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        View servidor = AiSettingsCard.part((View) AjustesApoyo.campo(a, "aiCard"), AiSettingsCard.PART_SERVER);
        for (View v : AjustesApoyo.todas(servidor)) {
            if (!(v instanceof EditText)) continue;
            AccessibilityNodeInfo i = v.createAccessibilityNodeInfo();
            if (i.getContentDescription() != null) {
                fallos.add("campo del servidor: con «" + ((EditText) v).getText() + "» escrito se anuncia «" + i.getContentDescription() + "»");
            }
        }
        assertTrue(fallos.size() + " campos tapan su contenido con la descripcion:\n" + String.join("\n", fallos), fallos.isEmpty());
        // Y siguen teniendo nombre: el buscador, su pista; los del servidor, su etiqueta fija
        assertNotNull(buscador.getHint());
        int etiquetados = 0;
        for (View v : AjustesApoyo.todas(servidor)) {
            if (!(v instanceof EditText)) continue;
            for (View l : AjustesApoyo.todas(servidor)) if (v.getId() != View.NO_ID && l.getLabelFor() == v.getId()) etiquetados++;
        }
        assertEquals("cada campo del servidor tiene su etiqueta (labelFor)", 3, etiquetados);
    }

    /** El indice no marca la seccion actual solo con color: para el lector de pantalla esta seleccionada (y solo ella). */
    @Test
    public void elIndiceAnunciaLaSeccionEnLaQueSeEsta() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_TOUCH, W, H);
        LinearLayout index = (LinearLayout) AjustesApoyo.campo(a, "pageIndex");
        assertTrue(index.isShown() && index.getChildCount() >= 2);
        View actual = null;
        for (int i = 0; i < index.getChildCount(); i++) if (Boolean.TRUE.equals(index.getChildAt(i).getTag())) actual = index.getChildAt(i);
        assertNotNull("hay una seccion marcada a la vista", actual);
        AccessibilityNodeInfo n = actual.createAccessibilityNodeInfo();
        assertTrue("la seccion marcada («" + n.getContentDescription() + "») se anuncia igual que las demas: ni seleccionada ni marcada",
                n.isSelected() || n.isChecked() || (n.getStateDescription() != null && n.getStateDescription().length() > 0));
        for (int i = 0; i < index.getChildCount(); i++) {
            View otra = index.getChildAt(i);
            if (otra != actual) assertTrue("las demas no", !otra.createAccessibilityNodeInfo().isSelected());
        }
    }

    /**
     * Una fila atenuada no responde; el porque ("Primero activa «…»") va en un texto aparte, despues de la fila. En las
     * filas con interruptor el interruptor es el unico elemento accesible y su descripcion lleva los textos de la
     * fila: el motivo tambien va ahi (si no, el lector solo dice "Correccion automatica… desactivado, atenuado"), y se
     * quita en cuanto la fila vuelve a responder.
     */
    @Test
    public void elInterruptorAtenuadoDicePorQueNoResponde() {
        Prefs.get(AjustesApoyo.app()).edit().putBoolean(Prefs.AUTOCORRECT, false).commit();
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_SMART, W, H);
        MainActivity.Row fila = a.findRow(MainActivity.PAGE_SMART, "aj_auto_replace");
        Switch sw = null;
        for (View v : AjustesApoyo.todas(fila.view)) if (v instanceof Switch) sw = (Switch) v;
        assertNotNull(sw);
        assertTrue(!sw.isEnabled());
        String motivo = a.getString(R.string.nav_needs, a.getString(R.string.opt_autocorrect));
        AccessibilityNodeInfo n = sw.createAccessibilityNodeInfo();
        String dicho = String.valueOf(n.getContentDescription()) + " " + n.getStateDescription() + " " + n.getHintText();
        assertTrue("el interruptor atenuado anuncia «" + n.getContentDescription() + "» sin el motivo («" + motivo + "»)",
                dicho.contains(a.getString(R.string.opt_autocorrect)));
        Prefs.get(AjustesApoyo.app()).edit().putBoolean(Prefs.AUTOCORRECT, true).commit();
        AjustesApoyo.idle();
        assertTrue(sw.isEnabled());
        assertTrue("al reactivarse deja de decir el motivo", !String.valueOf(sw.getContentDescription()).contains(a.getString(R.string.opt_autocorrect)));
    }
}
