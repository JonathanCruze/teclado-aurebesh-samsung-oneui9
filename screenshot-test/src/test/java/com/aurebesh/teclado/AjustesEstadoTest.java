package com.aurebesh.teclado;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.Switch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Estado de la app de ajustes en los casos raros: filas que dependen de un interruptor, el engrane del teclado en
 * cada estado de la pantalla, rehacer la actividad (giro, plegado, tema, idioma) sin perder el sitio, el panel de
 * prueba y la pila de vuelta.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AjustesEstadoTest {
    private static final int W = 1233, H = 2742;

    @Before
    public void setUp() { AjustesApoyo.limpio(true); }

    private static Intent seccion(String s) {
        Intent i = new Intent(AjustesApoyo.app(), MainActivity.class);
        if (s != null) i.putExtra("section", s);
        return i;
    }

    private MainActivity rehacer(MainActivity a) {
        Bundle state = new Bundle();
        a.onSaveInstanceState(state);
        MainActivity b = Robolectric.buildActivity(MainActivity.class, seccion(null)).create(state).start().resume().visible().get();
        AjustesApoyo.layout(b, W, H);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(b, W, H);
        return b;
    }

    /** Las filas atenuadas se reactivan al encender su interruptor sin salir de la pagina, y vuelven a atenuarse al apagarlo. */
    @Test
    public void lasDependientesSeReactivanEnLaMismaPagina() {
        String[][] casos = {
                {MainActivity.PAGE_SMART, "opt_autocorrect", "aj_auto_replace"},
                {MainActivity.PAGE_SMART, "opt_learn", "learn_uses_title"},
                {MainActivity.PAGE_TOUCH, "opt_sound", "aj_volume"},
                {MainActivity.PAGE_TOUCH, "opt_sound", "opt_custom_sound"},
                {MainActivity.PAGE_TOUCH, "opt_vibrate", "aj_vibration"}};
        for (String[] c : casos) {
            AjustesApoyo.limpio(true);
            MainActivity a = AjustesApoyo.crear(c[0], W, H);
            MainActivity.Row madre = a.findRow(c[0], c[1]), hija = a.findRow(c[0], c[2]);
            Switch sw = null;
            for (View v : AjustesApoyo.todas(madre.view)) if (v instanceof Switch) sw = (Switch) v;
            assertNotNull(sw);
            if (!sw.isChecked()) sw.performClick();
            assertTrue(c[2] + " activa con " + c[1] + " encendido", hija.view.isEnabled());
            assertEquals(1f, hija.view.getAlpha(), 0.001f);
            sw.performClick();
            assertFalse(c[2] + " inactiva con " + c[1] + " apagado", hija.view.isEnabled());
            for (View v : AjustesApoyo.todas(hija.view)) assertFalse(v.isEnabled());
            sw.performClick();
            assertTrue(c[2] + " se reactiva sin salir de la pagina", hija.view.isEnabled());
            for (View v : AjustesApoyo.todas(hija.view)) assertTrue(v.isEnabled());
            a.finish();
        }
    }

    /** onNewIntent con cada destino que puede mandar el teclado, con la app en cada estado: abre lo pedido y no revienta. */
    @Test
    public void elEngraneEnCadaEstado() {
        String[] destinos = {"ai", "design", "fold", "more", "learn", "keys", "style", "size", "smart", "touch", "clipboard", "privacy", "help", "otra", null};
        String[] esperado = {"ai", "style", "size", "privacy", "learn", "keys", "style", "size", "smart", "touch", "clipboard", "privacy", "help", null, null};
        for (int estado = 0; estado < 6; estado++) {
            for (int d = 0; d < destinos.length; d++) {
                AjustesApoyo.limpio(true);
                MainActivity a = AjustesApoyo.crear(null, W, H);
                String antes = null;
                switch (estado) {
                    case 1: a.goTo(MainActivity.PAGE_HELP, "faq_what_q"); antes = "help"; break;
                    case 2: a.goTo(MainActivity.PAGE_HELP, "faq_what_q"); AjustesApoyo.reposo(); a.goTo(MainActivity.PAGE_LEARN, "alphabet_title"); antes = "learn"; break;
                    case 3: AjustesApoyo.buscador(a).requestFocus(); AjustesApoyo.buscador(a).setText("vibra"); break;
                    case 4: a.setPanelOpen(true); break;
                    case 5: a.goTo(MainActivity.PAGE_PRIVACY, "aj_reset"); AjustesApoyo.reposo(); a.findRow(MainActivity.PAGE_PRIVACY, "aj_reset").view.performClick(); antes = "privacy"; break;
                    default: break;
                }
                AjustesApoyo.reposo();
                AjustesApoyo.layout(a, W, H);
                a.onNewIntent(seccion(destinos[d]));
                AjustesApoyo.reposo();
                AjustesApoyo.layout(a, W, H);
                String quiero = esperado[d] != null ? esperado[d] : antes;
                assertEquals("estado " + estado + " destino " + destinos[d], quiero, a.openPageKey());
                if (esperado[d] != null) {
                    assertEquals("la busqueda se borra al abrir lo que pide el teclado", "", AjustesApoyo.buscador(a).getText().toString());
                    // Atras: (panel) -> principal, sin pasar por la pagina anterior
                    if (a.isPanelOpen()) a.onBackPressed();
                    a.onBackPressed();
                    assertNull("estado " + estado + " destino " + destinos[d] + ": Atras vuelve a la principal", a.openPageKey());
                }
                a.finish();
            }
        }
    }

    /** Rehacer la actividad (giro, plegar, tema) en cada estado: sin excepciones y en el mismo sitio. */
    @Test
    public void rehacerEnCadaEstadoNoPierdeElSitio() {
        // 1) principal con busqueda escrita
        MainActivity a = AjustesApoyo.crear(null, W, H);
        AjustesApoyo.buscador(a).setText("vibra");
        AjustesApoyo.idle();
        MainActivity b = rehacer(a);
        assertEquals("vibra", AjustesApoyo.buscador(b).getText().toString());
        assertFalse(AjustesApoyo.resultadosVisibles(b).isEmpty());
        assertNull(b.openPageKey());
        // 2) pagina abierta desde un resultado, con la busqueda debajo
        b.openResult((SettingsSearch.Entry) AjustesApoyo.filasDeResultado(b).get(0).getTag());
        AjustesApoyo.reposo();
        AjustesApoyo.layout(b, W, H);
        String pagina = b.openPageKey();
        assertNotNull(pagina);
        MainActivity c = rehacer(b);
        assertEquals(pagina, c.openPageKey());
        assertEquals("vibra", AjustesApoyo.buscador(c).getText().toString());
        if (c.isPanelOpen()) c.onBackPressed();
        c.onBackPressed();
        assertNull(c.openPageKey());
        assertFalse("al volver siguen los resultados", AjustesApoyo.resultadosVisibles(c).isEmpty());
        c.onBackPressed();
        assertEquals("", AjustesApoyo.buscador(c).getText().toString());
        assertFalse(c.isFinishing());
        // 3) cada pagina, desplazada a la mitad, en telefono y pasando al plegable desplegado
        for (String key : AjustesApoyo.PAGINAS) {
            AjustesApoyo.limpio(true);
            RuntimeEnvironment.setQualifiers("es-rES-w411dp-h914dp-xxhdpi");
            MainActivity p = AjustesApoyo.crear(key, W, H);
            ScrollView sv = AjustesApoyo.pagina(p);
            int max = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
            sv.scrollTo(0, max / 2);
            AjustesApoyo.idle();
            Bundle st = new Bundle();
            p.onSaveInstanceState(st);
            String fila = st.getString("page_row");
            MainActivity q = rehacer(p);
            assertEquals(key, q.openPageKey());
            if (fila != null && max > 0) {
                MainActivity.Row r = q.findRow(key, fila);
                assertNotNull(key + ": la fila de arriba existe tras rehacer", r);
                int top = AjustesApoyo.arriba(r.view) - AjustesApoyo.arriba(AjustesApoyo.pagina(q));
                assertTrue(key + ": la fila que estaba arriba sigue a la vista (" + fila + " a " + top + " px)",
                        top > -r.view.getHeight() && top < AjustesApoyo.pagina(q).getHeight());
            }
            RuntimeEnvironment.setQualifiers("es-rES-sw750dp-w832dp-h750dp-xhdpi");
            Bundle st2 = new Bundle();
            q.onSaveInstanceState(st2);
            MainActivity f = Robolectric.buildActivity(MainActivity.class, seccion(null)).create(st2).start().resume().visible().get();
            AjustesApoyo.layout(f, 1664, 1500);
            AjustesApoyo.reposo();
            assertEquals(key + " en el plegable", key, f.openPageKey());
            f.finish();
            RuntimeEnvironment.setQualifiers("es-rES-w411dp-h914dp-xxhdpi");
        }
    }

    /** Cambiar de tema y de idioma desde una pagina profunda rehace la pantalla y deja en la misma pagina. */
    @Test
    public void temaEIdiomaDesdeDentro() {
        ActivityController<MainActivity> c = AjustesApoyo.controlador(MainActivity.PAGE_KEYS).setup();
        MainActivity a = c.get();
        AjustesApoyo.layout(a, W, H);
        View english = AjustesApoyo.texto(a, "English");
        assertNotNull(english);
        english.performClick();
        AjustesApoyo.reposo();
        MainActivity b = c.get();
        assertNotSame("el idioma rehace la pantalla", a, b);
        assertEquals(MainActivity.PAGE_KEYS, b.openPageKey());
        assertEquals("en", AppLocale.current(b));
        AjustesApoyo.layout(b, W, H);
        assertNotNull("la pagina sale en ingles", AjustesApoyo.texto(b, "Languages and keys"));
        // tema desde fuera (el teclado) con Ayuda abierta por un enlace
        Prefs.get(AjustesApoyo.app()).edit().putString(Prefs.THEME, Themes.SITH.id).apply();
        AjustesApoyo.reposo();
        MainActivity d = c.get();
        assertNotSame(b, d);
        assertEquals(MainActivity.PAGE_KEYS, d.openPageKey());
        assertEquals(Themes.SITH.id, ((AppPalette) AjustesApoyo.campo(d, "pal")).themeId);
    }

    /** El teclado de prueba: recogido de fabrica, quien lo tenia guardado (abierto o recogido) conserva lo suyo, y se abre en Tema y Tamaño. */
    @Test
    public void elPanelDePruebaConservaLoGuardado() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        assertFalse("de fabrica, recogido", a.isPanelOpen());
        a.finish();
        Prefs.ui(AjustesApoyo.app()).edit().putBoolean("preview_open", true).commit();
        a = AjustesApoyo.crear(null, W, H);
        assertTrue("quien lo dejo abierto lo conserva", a.isPanelOpen());
        a.finish();
        Prefs.ui(AjustesApoyo.app()).edit().putBoolean("preview_open", false).commit();
        for (String key : new String[]{MainActivity.PAGE_STYLE, MainActivity.PAGE_SIZE}) {
            a = AjustesApoyo.crear(key, W, H);
            assertFalse(a.isPanelOpen());
            View asa = (View) AjustesApoyo.campo(a, "panelHandle");
            assertTrue(asa.isShown());
            asa.performClick();
            AjustesApoyo.layout(a, W, H);
            assertTrue(key + ": el asa abre el teclado de prueba", a.isPanelOpen());
            View preview = (View) AjustesApoyo.campo(a, "preview");
            assertTrue(preview.isShown() && preview.getHeight() > 0);
            // con el teclado abierto, el contenido se puede desplazar entero por encima de el
            ScrollView sv = AjustesApoyo.pagina(a);
            View panel = (View) AjustesApoyo.campo(a, "previewPanel");
            sv.scrollTo(0, sv.getChildAt(0).getHeight());
            AjustesApoyo.idle();
            View body = ((android.view.ViewGroup) AjustesApoyo.campo(a, "pageContent")).getChildAt(0);
            assertTrue(key + ": lo ultimo de la pagina queda sobre el panel", AjustesApoyo.arriba(body) + body.getHeight() <= AjustesApoyo.arriba(panel) + 2);
            a.setPanelOpen(false);
            a.finish();
        }
    }

    /** Tocar dos veces seguidas el mismo resultado: una sola pagina, sin apilar nada, y Atras vuelve a los resultados. */
    @Test
    public void tocarUnResultadoDosVeces() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        EditText f = AjustesApoyo.buscador(a);
        f.setText("volumen");
        AjustesApoyo.idle();
        View fila = AjustesApoyo.filasDeResultado(a).get(0);
        fila.performClick();
        fila.performClick();
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertEquals(MainActivity.PAGE_TOUCH, a.openPageKey());
        assertEquals(0, ((java.util.List<?>) AjustesApoyo.campo(a, "backStack")).size());
        MainActivity.Row r = a.findRow(MainActivity.PAGE_TOUCH, "aj_volume");
        assertTrue(r.view.isShown());
        a.onBackPressed();
        assertNull(a.openPageKey());
        assertFalse(AjustesApoyo.resultadosVisibles(a).isEmpty());
    }

    /** La pila de vuelta no crece dando vueltas por los enlaces, y Atras la recorre entera hasta la principal. */
    @Test
    public void laPilaNoCreceSinFin() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        java.util.List<?> pila = (java.util.List<?>) AjustesApoyo.campo(a, "backStack");
        a.goTo(MainActivity.PAGE_HELP, "faq_what_q");
        for (int i = 0; i < 20; i++) {
            a.goTo(MainActivity.PAGE_LEARN, "alphabet_title");
            a.goTo(MainActivity.PAGE_LEARN, "opt_hints");
            AjustesApoyo.idle();
            a.onBackPressed();
            assertEquals(MainActivity.PAGE_HELP, a.openPageKey());
        }
        assertEquals(0, pila.size());
        a.goTo(MainActivity.PAGE_TOUCH, "opt_sound");
        a.goTo(MainActivity.PAGE_STYLE, "aj_saber");
        a.goTo(MainActivity.PAGE_PRIVACY, "aj_reset");
        assertEquals(3, pila.size());
        a.onBackPressed();
        a.onBackPressed();
        a.onBackPressed();
        assertEquals(MainActivity.PAGE_HELP, a.openPageKey());
        a.onBackPressed();
        assertNull(a.openPageKey());
        assertFalse(a.isFinishing());
    }
}
