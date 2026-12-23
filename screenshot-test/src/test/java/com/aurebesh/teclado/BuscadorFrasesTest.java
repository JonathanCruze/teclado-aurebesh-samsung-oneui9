package com.aurebesh.teclado;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * El buscador con lo que la gente teclea de verdad: frases con verbo ("desactivar corrector"), singular y plural,
 * palabras a medio escribir, erratas, palabras cortas y preguntas de Ayuda. Se mira lo que el buscador enseña en
 * pantalla (las filas de resultado, en su orden), no solo el motor.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BuscadorFrasesTest {
    private static final int W = 1233, H = 2742;

    @Before
    public void setUp() {
        RuntimeEnvironment.setQualifiers("es-rMX-w411dp-h914dp-xxhdpi");
        AjustesApoyo.limpio(true);
    }

    /** Titulos (primera linea) de los resultados a la vista para esa busqueda. */
    private static List<String> buscar(MainActivity a, String q) {
        AjustesApoyo.buscador(a).setText(q);
        AjustesApoyo.idle();
        List<String> out = new ArrayList<>();
        for (String cd : AjustesApoyo.resultadosVisibles(a)) {
            int cut = cd.indexOf(". ");
            out.add(cut > 0 ? cd.substring(0, cut) : cd);
        }
        return out;
    }

    private static boolean alguno(List<String> titulos, String... esperados) {
        for (String t : titulos) for (String e : esperados) if (t.equals(e)) return true;
        return false;
    }

    /**
     * Lo que la gente teclea de verdad lleva un verbo: "desactivar corrector", "apagar vibracion", "cambiar color".
     * El verbo no se le exige al ajuste (antes TODAS las palabras tenian que estar en el, y cualquier verbo que no
     * estuviera en sus palabras clave dejaba la busqueda en cero).
     */
    @Test
    public void lasFrasesCorrientesConVerboEncuentranSuAjuste() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String corr = a.getString(R.string.aj_auto_replace), vib = a.getString(R.string.opt_vibrate), son = a.getString(R.string.opt_sound),
                tema = a.getString(R.string.opt_theme), idioma = a.getString(R.string.top_lang_title), alto = a.getString(R.string.aj_height),
                ia = a.getString(R.string.ai_engine), iaPag = a.getString(R.string.ai_section), iaQue = a.getString(R.string.ai_intro_title),
                dic = a.getString(R.string.aj_learned_title), temaPag = a.getString(R.string.nav_cat_style);
        Object[][] casos = {
                {"desactivar corrector", corr}, {"apagar corrector", corr}, {"activar corrector", corr}, {"desactivar autocorrector", corr},
                {"apagar vibracion", vib}, {"desactivar vibracion", vib}, {"sin vibracion", vib}, {"encender vibracion", vib},
                {"apagar sonido", son}, {"desactivar sonido", son}, {"silenciar teclado", son},
                {"cambiar color", tema, temaPag}, {"cambiar tema", tema, temaPag}, {"color del teclado", tema, temaPag}, {"teclado oscuro", tema, temaPag},
                {"poner en ingles", idioma}, {"hacer mas grande", alto},
                {"configurar ia", ia, iaPag, iaQue}, {"activar ia", ia, iaPag, iaQue}, {"eliminar palabra", dic}};
        List<String> fallos = new ArrayList<>();
        for (Object[] c : casos) {
            List<String> r = buscar(a, (String) c[0]);
            String[] esperados = new String[c.length - 1];
            for (int i = 1; i < c.length; i++) esperados[i - 1] = (String) c[i];
            if (!alguno(r, esperados)) fallos.add("«" + c[0] + "» -> " + (r.isEmpty() ? "ningun resultado" : r.toString()));
        }
        assertTrue(fallos.size() + " de " + casos.length + " busquedas corrientes no llevan a su ajuste:\n  " + String.join("\n  ", fallos), fallos.isEmpty());
    }

    /**
     * El verbo no añade ruido: "desactivar X", "apagar X", "quitar X", "cambiar X", "poner X" y "configurar X" dan
     * las mismas filas que X a secas, con el ajuste X el primero; una frase hecha solo de esas palabras ("cambiar
     * teclado") sigue exigiendolas todas; y un verbo con algo que no existe no devuelve nada.
     */
    @Test
    public void elVerboNoLlenaLosResultadosDeRuido() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String corr = a.getString(R.string.aj_auto_replace), vib = a.getString(R.string.opt_vibrate), son = a.getString(R.string.opt_sound),
                tema = a.getString(R.string.opt_theme);
        Object[][] casos = {{"corrector", corr}, {"vibracion", vib}, {"sonido", son}, {"tema", tema}};
        List<String> fallos = new ArrayList<>();
        for (Object[] c : casos) {
            List<String> solo = buscar(a, (String) c[0]);
            assertEquals("«" + c[0] + "» pone primero su ajuste: " + solo, c[1], solo.get(0));
            for (String verbo : new String[]{"desactivar", "apagar", "quitar", "cambiar", "poner", "configurar", "activa", "desactivo"}) {
                List<String> r = buscar(a, verbo + " " + c[0]);
                if (r.isEmpty() || !r.get(0).equals(c[1])) fallos.add("«" + verbo + " " + c[0] + "» no pone primero «" + c[1] + "»: " + r);
                if (!new java.util.HashSet<>(r).equals(new java.util.HashSet<>(solo))) fallos.add("«" + verbo + " " + c[0] + "» da otras filas que «" + c[0] + "»: " + r + " / " + solo);
            }
        }
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
        String cambiar = a.getString(R.string.setup_done_change);
        assertEquals(cambiar, buscar(a, "cambiar teclado").get(0));
        assertEquals(cambiar, buscar(a, "desactivar teclado").get(0));
        assertTrue("«cambiar teclado» no devuelve todo lo que dice teclado: " + buscar(a, "cambiar teclado"), buscar(a, "cambiar teclado").size() <= 3);
        for (String q : new String[]{"apagar wifi", "desactivar bluetooth", "poner cosa rara"}) {
            assertTrue("«" + q + "» no existe y devuelve " + buscar(a, q), buscar(a, q).isEmpty());
        }
        // Una palabra que no esta en ningun ajuste no deja en blanco una busqueda que si dice cual: se avisa de que es parecido
        List<String> r = buscar(a, "vibracion xyzzy");
        assertEquals(vib, r.get(0));
        assertNotNull("y se avisa", AjustesApoyo.texto(a, a.getString(R.string.nav_results_similar)));
    }

    /** Palabras corrientes que no daban ningun resultado aunque habia algo que ofrecer: un truco, una pregunta, un ajuste. */
    @Test
    public void palabrasCorrientesQueNoEncontrabanNada() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String[][] casos = {{"tilde", a.getString(R.string.gesture_accent)}, {"acentos", a.getString(R.string.gesture_accent)},
                {"eñe", a.getString(R.string.gesture_enye)}, {"tapa", a.getString(R.string.faq_flip_q)},
                {"mudo", a.getString(R.string.opt_sound)}, {"modo dia", a.getString(R.string.opt_theme)}};
        List<String> fallos = new ArrayList<>();
        for (String[] c : casos) {
            List<String> r = buscar(a, c[0]);
            if (!alguno(r, c[1])) fallos.add("«" + c[0] + "» -> " + r);
        }
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /** Lo mismo en ingles y en aleman, con la app en ese idioma. */
    @Test
    public void lasFrasesConVerboEnInglesYAleman() {
        Object[][] idiomas = {
                {"en", "en-rUS", new String[][]{{"disable vibration", "opt_vibrate"}, {"turn off vibration", "opt_vibrate"}, {"change theme", "opt_theme"},
                        {"keyboard color", "opt_theme"}, {"turn off autocorrect", "aj_auto_replace"}, {"disable autocorrect", "aj_auto_replace"},
                        {"set language", "top_lang_title"}, {"make keyboard bigger", "aj_height"}, {"remove sound", "opt_sound"}, {"configure ai", "ai_intro_title"}}},
                {"de", "de-rDE", new String[][]{{"design ändern", "opt_theme"}, {"vibration ausschalten", "opt_vibrate"}, {"vibration deaktivieren", "opt_vibrate"},
                        {"ton ausschalten", "opt_sound"}, {"autokorrektur aus", "aj_auto_replace"}, {"sprache ändern", "top_lang_title"},
                        {"tastatur größer machen", "aj_height"}, {"ki einstellen", "ai_intro_title"}}}};
        List<String> fallos = new ArrayList<>();
        for (Object[] idioma : idiomas) {
            RuntimeEnvironment.setQualifiers(idioma[1] + "-w411dp-h914dp-xxhdpi");
            AjustesApoyo.limpio(true);
            Prefs.setLanguage(AjustesApoyo.app(), (String) idioma[0]);
            MainActivity a = AjustesApoyo.crear(null, W, H);
            for (String[] c : (String[][]) idioma[2]) {
                AjustesApoyo.buscador(a).setText(c[0]);
                AjustesApoyo.idle();
                List<String> ids = new ArrayList<>();
                for (android.view.View v : AjustesApoyo.filasDeResultado(a)) ids.add(((SettingsSearch.Entry) v.getTag()).id);
                int at = ids.indexOf(c[1]);
                if (at < 0 || at > 2) fallos.add(idioma[0] + " «" + c[0] + "» -> " + ids);
            }
            a.finish();
        }
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * Singular y plural valen lo mismo tambien con las palabras en -es: el indice guarda "dobles" como "dobl" y
     * "ajustes" como "ajust" (se les quita "es"), y "doble" y "ajuste" tienen que encontrarlas igual.
     */
    @Test
    public void singularYPluralDanLoMismo() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String dobles = a.getString(R.string.opt_digraphs), exportar = a.getString(R.string.aj_export_settings);
        List<String> plural = buscar(a, "dobles"), singular = buscar(a, "doble");
        assertTrue("«dobles» encuentra " + dobles, alguno(plural, dobles));
        List<String> ajustes = buscar(a, "ajustes"), ajuste = buscar(a, "ajuste");
        assertTrue("«ajustes» encuentra " + exportar, alguno(ajustes, exportar));
        List<String> fallos = new ArrayList<>();
        if (!alguno(singular, dobles)) fallos.add("«doble» no encuentra «" + dobles + "»: " + singular);
        if (!alguno(ajuste, exportar)) fallos.add("«ajuste» no encuentra «" + exportar + "»: " + ajuste);
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * Mientras se teclea "ingles" el primer resultado es siempre el idioma: al llegar a "ingle" no pasa a ser "Modo a
     * una mano" (la errata tolerada lo acercaba a "single", palabra clave en ingles de esa fila). Y "gemma", que no
     * existe en la app, no enseña el idioma por parecerse a "german".
     */
    @Test
    public void laToleranciaDeErratasNoPoneOtraCosaArriba() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String idioma = a.getString(R.string.top_lang_title), varios = a.getString(R.string.nav_add_lang_title);
        List<String> fallos = new ArrayList<>();
        for (String q : new String[]{"ingl", "ingle", "ingles"}) {
            List<String> r = buscar(a, q);
            if (r.isEmpty() || !(r.get(0).equals(idioma) || r.get(0).equals(varios))) fallos.add("«" + q + "» -> " + r);
        }
        List<String> gemma = buscar(a, "gemma");
        if (alguno(gemma, idioma, varios)) fallos.add("«gemma» (no hay nada con ese nombre) -> " + gemma);
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * Tres letras no bastan para casar con el principio de cualquier palabra de una explicacion: "sol" no devuelve las
     * ocho filas que solo dicen "solo" en su texto.
     */
    @Test
    public void unaPalabraCortaNoDevuelveFilasQueSoloLaRozan() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        List<String> sol = buscar(a, "sol");
        assertTrue("«sol» no es nada en esta app y devuelve " + sol.size() + " filas: " + sol, sol.size() <= 1);
    }

    /**
     * Lo de Ayuda va detras de los ajustes salvo cuando es justo lo que se tecleo: "como vuelvo" es el principio de la
     * pregunta "¿Como vuelvo a mi teclado de antes?" y sale la primera, bajo "En Ayuda"; "Atajos de texto" (su ejemplo
     * dice "ahora vuelvo") va despues, bajo su propio rotulo.
     */
    @Test
    public void laPreguntaTecleadaTalCualSaleLaPrimera() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        List<String> r = buscar(a, "como vuelvo");
        assertFalse(r.isEmpty());
        assertEquals("primer resultado de «como vuelvo»: " + r, a.getString(R.string.faq_back_q), r.get(0));
        android.widget.TextView ayuda = AjustesApoyo.texto(a, a.getString(R.string.nav_results_help)),
                ajustes = AjustesApoyo.texto(a, a.getString(R.string.nav_results_settings));
        assertNotNull("lo de Ayuda, bajo su rotulo", ayuda);
        assertNotNull("los ajustes que solo lo mencionan, bajo el suyo", ajustes);
        assertTrue(AjustesApoyo.arriba(ayuda) < AjustesApoyo.arriba(ajustes));
        // Con un ajuste que coincide por titulo, lo de Ayuda sigue detras y no hace falta el segundo rotulo
        buscar(a, "borrar");
        assertNotNull(AjustesApoyo.texto(a, a.getString(R.string.nav_results_help)));
        assertTrue(AjustesApoyo.texto(a, a.getString(R.string.nav_results_settings)) == null);
    }

    /**
     * Con la app en ingles, las palabras clave en aleman y español cuentan menos que las suyas: "tips" (asi se llama
     * el grupo "Keyboard tips") no pone arriba Auto-correct (por "Tippfehler") ni "about" pone arriba "Custom key
     * sound", que solo lo menciona.
     */
    @Test
    public void enInglesTipsYAboutLlevanALaAyuda() {
        RuntimeEnvironment.setQualifiers("en-rUS-w411dp-h914dp-xxhdpi");
        AjustesApoyo.limpio(true);
        Prefs.setLanguage(AjustesApoyo.app(), "en");
        MainActivity a = AjustesApoyo.crear(null, W, H);
        String help = a.getString(R.string.aj_sec_help), tips = a.getString(R.string.help_tricks_group), about = a.getString(R.string.about_group);
        List<String> fallos = new ArrayList<>();
        List<String> r = buscar(a, "tips");
        if (r.isEmpty() || !(r.get(0).equals(help) || r.get(0).equals(tips))) fallos.add("«tips» -> " + r);
        r = buscar(a, "about");
        if (r.isEmpty() || !(r.get(0).equals(help) || r.get(0).equals(about))) fallos.add("«about» -> " + r);
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }
}
