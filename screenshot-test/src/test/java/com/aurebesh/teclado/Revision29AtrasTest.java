package com.aurebesh.teclado;

import android.app.Application;
import android.provider.Settings;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Revision r3 de la 2.9 (app). H4: MainActivity.onBackPressed mira el modo de ajuste de la copia del teclado aunque
 * la copia no este a la vista (panel plegado con el chevron sin pulsar "Listo"): ese Atras se gasta en apagar algo que
 * no se ve.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Revision29AtrasTest {

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD, null);
        Prefs.migrate(app);
    }

    private static AurebeshKeyboardView preview(MainActivity a) throws Exception {
        Field f = MainActivity.class.getDeclaredField("preview");
        f.setAccessible(true);
        return (AurebeshKeyboardView) f.get(a);
    }

    /** Modo de ajuste abierto, panel plegado con su chevron, Atras: debe cerrar la pagina (el teclado ya no esta). */
    @Test
    public void atrasNoSeGastaEnUnModoDeAjusteQueNoSeVe() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        a.setPanelOpen(true);
        SettingsTest.openCategory(a, R.string.nav_cat_style, MainActivity.PAGE_STYLE);
        preview(a).setResizeMode(true);              // icono de tamano de la cinta de la copia
        a.togglePanel();                             // chevron del panel: la copia se pliega sin pulsar "Listo"
        assertFalse(a.isPanelOpen());
        assertEquals(android.view.View.GONE, preview(a).getVisibility());
        a.onBackPressed();
        assertNull("con el teclado ya recogido, un Atras vuelve a la principal", a.openPageKey());
        assertFalse("y el modo de ajuste oculto queda apagado", preview(a).isResizeMode());
        assertFalse(a.isFinishing());
    }

    /** A la vista, el orden de la 2.9 no cambia: ajuste, teclado, pagina, salir. */
    @Test
    public void conElModoDeAjusteALaVistaAtrasSoloSaleDeEl() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        a.setPanelOpen(true);
        SettingsTest.openCategory(a, R.string.nav_cat_style, MainActivity.PAGE_STYLE);
        preview(a).setResizeMode(true);
        a.onBackPressed();
        assertFalse(preview(a).isResizeMode());
        assertTrue("el teclado sigue desplegado", a.isPanelOpen());
        assertEquals(MainActivity.PAGE_STYLE, a.openPageKey());
        a.onBackPressed();
        assertFalse(a.isPanelOpen());
        assertEquals(MainActivity.PAGE_STYLE, a.openPageKey());
        a.onBackPressed();
        assertNull(a.openPageKey());
        assertFalse(a.isFinishing());
        a.onBackPressed();
        assertTrue(a.isFinishing());
    }
}
