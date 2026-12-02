package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Defectos que encontro la revision independiente de la 2.9 en el corrector, uno por prueba: el contexto y el tope de dos
 * ediciones, lo nuevo para quien viene de la 2.8 (tambien al importar sus ajustes), las marcas de la lista de Mexico y
 * las formas verbales que no son la errata de su participio.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class Revision29DiccionarioTest extends ArnesServicio {

    @After
    public void comoEstaba() {
        Dictionary d = Dictionary.cached("es");
        if (d != null) { d.setStarWars(false); d.setPersonal(null); }
    }

    private Dictionary es() throws Exception {
        Dictionary d = Dictionary.get(app, "es");
        d.setPersonal(null);
        d.setStarWars(true);
        return d;
    }

    private String tras(String antes, String tecleado) throws Exception {
        newField(NORMAL, 0, antes);
        return more(tecleado);
    }

    /** H1: el tope de dos ediciones deja la candidata lejana en la cinta, pero el contexto la vuelve a aplicar. */
    @Test
    public void h1_elContextoNoAplicaLaCandidataQueElTopeDejoEnLaCinta() throws Exception {
        Dictionary d = es();
        // el diccionario, solo, ya elige la cercana (el relevo del tope): eso funciona
        assertEquals("legal", d.suggest("legla").correction);
        assertEquals("pared", d.suggest("ppared").correction);
        assertEquals("miembro", d.suggest("mieembro").correction);
        assertEquals("pista", d.suggest("pistta").correction);
        // tecleado en el servicio detras de una palabra corriente, tiene que quedar igual
        StringBuilder mal = new StringBuilder();
        String[][] casos = {{"es muy ", "legla ", "es muy legal "}, {"en su ", "ppared ", "en su pared "},
                {"de aquel ", "mieembro ", "de aquel miembro "}, {"una pequeña ", "pistta ", "una pequeña pista "}};
        for (String[] c : casos) {
            String got = tras(c[0], c[1]);
            if (!c[2].equals(got)) mal.append("\n  [").append(c[0]).append(c[1]).append("] -> [").append(got).append("], esperado [").append(c[2]).append("]");
        }
        assertEquals("el contexto aplico la candidata a mas de dos ediciones:" + mal, 0, mal.length());
    }

    /** H2: quien actualiza desde la 2.8 con estas palabras aprendidas no recibe ni las parejas nuevas de FIXED ni los apodos. */
    @Test
    public void h2_loNuevoActuaTambienParaQuienActualizaDesdeLa28() throws Exception {
        // usuario de la 2.8: su ultima migracion hecha es la 3
        Prefs.ui(app).edit().putInt("migrated", 3).apply();
        Prefs.get(app).edit().putString(Prefs.LEARNED, "nimodo\ndeveras\nafuerzas\npame\nsebas\nxime\nplaticamos").apply();
        Prefs.migrate(app);                                // lo que hace el servicio (y la app) al arrancar tras actualizar
        settle();
        assertTrue("las demas aprendidas se conservan", Prefs.learnedWords(app).contains("platicamos"));
        newField(CHAT, 0, "");
        assertEquals("Ni modo pues ", keys("nimodo pues "));
        newField(CHAT, 0, "");
        assertEquals("Ya de veras ", keys("ya deveras "));
        newField(CHAT, 0, "");
        assertEquals("Fui con Pame, Sebas y Xime ", keys("fui con pame, sebas y xime "));
    }

    /** Lo mismo al importar en la 2.9 un archivo de ajustes exportado con la 2.8 (formato 1). */
    @Test
    public void importarAjustesDeLa28TambienLimpiaLoNuevo() throws Exception {
        MainActivity a = org.robolectric.Robolectric.buildActivity(MainActivity.class).setup().get();
        String viejo = "{\"app\":\"aurebesh\",\"format\":1,\"settings\":{},\"learned\":[\"pame\",\"nimodo\",\"platicamos\"]}";
        assertEquals(0, a.importJson(viejo));
        java.util.Set<String> l = Prefs.learnedWords(app);
        assertTrue(l.toString(), l.contains("platicamos") && !l.contains("pame") && !l.contains("nimodo"));
        // un archivo de la 2.9 se respeta tal cual: alli "pame" guardada significa "la quiero en minusculas"
        Prefs.get(app).edit().remove(Prefs.LEARNED).apply();
        assertEquals(0, a.importJson(viejo.replace("\"format\":1", "\"format\":2")));
        assertTrue(Prefs.learnedWords(app).contains("pame"));
        assertTrue("lo que exporta esta version lleva el formato nuevo", a.exportJson(false).contains("\"format\": 2"));
    }

    /** H3: "=follow", "=follows", "=follower" y "=followers" son de la lista ("conocida y se completa") y la raiz "follo" las veta. */
    @Test
    public void h3_lasDeLaListaMarcadasConIgualSeCompletan() throws Exception {
        Dictionary d = es();
        for (String w : new String[]{"follow", "follows", "follower", "followers"}) {
            assertTrue(w + " conocida", d.suggest(w).known);
            assertFalse(w + " no deberia estar vetada", d.vetoed(w));
        }
        assertTrue("followe: " + d.suggest("followe").suggestions, d.suggest("followe").suggestions.contains("follower"));
        assertTrue("follo: " + d.suggest("follo").suggestions, d.suggest("follo").suggestions.contains("follow"));
        // lo que si esta vetado sigue vetado
        assertTrue(d.vetoed("pendejo"));
    }

    /** H4: "+depa" (de uso diario) se descarta al cargar porque "Depa" es una entrada del lexico Star Wars. */
    @Test
    public void h4_depaEsDeUsoDiarioComoDiceLaLista() throws Exception {
        Dictionary d = es();
        assertTrue("regionalDaily(depa)", d.regionalDaily("depa"));
        assertEquals("sigue sin mayuscula", null, d.canonical("depa"));
        AurebeshKeyboardView kb = new AurebeshKeyboardView(app);
        kb.applyPrefs(false, false, false, true, Themes.ESTELAR.id);
        kb.setLanguage("es");
        kb.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        kb.layout(0, 0, 1080, kb.getMeasuredHeight());
        SwipeDecoder.Geometry g = kb.glideGeometry();
        SwipeDecoder dec = new SwipeDecoder(d, g);
        float dp = app.getResources().getDisplayMetrics().density;
        for (String w : new String[]{"chamba", "depas", "depa"}) {             // trazo exacto por el centro de las teclas
            List<float[]> v = new ArrayList<>();
            for (int i = 0; i < w.length(); i++) { int k = g.indexOf(w.charAt(i)); v.add(new float[]{g.cx[k], g.cy[k]}); }
            List<float[]> pts = new ArrayList<>();
            pts.add(v.get(0));
            for (int i = 1; i < v.size(); i++) {
                float[] a = v.get(i - 1), b = v.get(i);
                int steps = Math.max(1, Math.round((float) Math.hypot(b[0] - a[0], b[1] - a[1]) / (4 * dp)));
                for (int s = 1; s <= steps; s++) pts.add(new float[]{a[0] + s * (b[0] - a[0]) / steps, a[1] + s * (b[1] - a[1]) / steps});
            }
            float[] x = new float[pts.size()], y = new float[pts.size()];
            long[] t = new long[pts.size()];
            for (int i = 0; i < x.length; i++) { x[i] = pts.get(i)[0]; y[i] = pts.get(i)[1]; t[i] = 1000 + 8L * i; }
            List<String> got = dec.decode(x, y, t, x.length);
            assertEquals("deslizado exacto de " + w + ": " + got, w, got.isEmpty() ? null : got.get(0));
        }
    }

    /** H5: una palabra nueva de la lista que es la errata corriente de una frecuente no ofrece la frecuente en la cinta. */
    @Test
    public void h5_laPalabraNuevaOfreceLaFrecuenteDeLaQueSeriaUnDesliz() throws Exception {
        Dictionary d = es();
        // asi lo hacen ya las formas raras de words_es.txt
        assertTrue(d.suggest("lisos").suggestions.contains("listos"));
        StringBuilder mal = new StringBuilder();
        String[] pares = {"prefecta", "perfecta", "queca", "queda", "ruco", "rico", "clabe", "clave", "moles", "miles", "bio", "vio"};
        for (int i = 0; i < pares.length; i += 2) {
            Dictionary.Result r = d.suggest(pares[i]);
            assertTrue(pares[i], r.known);
            assertEquals(pares[i], null, r.correction);
            if (!r.suggestions.contains(pares[i + 1])) mal.append("\n  ").append(pares[i]).append(" no ofrece ").append(pares[i + 1]).append(": ").append(r.suggestions);
        }
        assertEquals("sin la frecuente en la cinta:" + mal, 0, mal.length());
    }

    /** H6 (decision de producto): la palabra que el usuario guardo y que la lista marca "!" deja de completarse y de ser destino. */
    @Test
    public void h6_laAprendidaQueAhoraEsMudaSigueSiendoDelUsuario() throws Exception {
        Dictionary d = es();
        d.setPersonal(Arrays.asList("alv", "nmms"));
        assertTrue(d.suggest("alv").known);
        assertEquals("en la 2.8, con 'nmms' aprendida", "nmms", d.suggest("nmmd").correction);
        assertTrue("en la 2.8, con 'alv' aprendida: " + d.suggest("al").suggestions, d.suggest("al").suggestions.contains("alv"));
        // sin aprenderla, la muda sigue sin proponerse
        d.setPersonal(null);
        assertFalse(d.suggest("al").suggestions.toString().toLowerCase(Locale.ROOT).contains("alv"));
    }

    /** H7: el imperfecto de subjuntivo (o el futuro) de un verbo de la lista de Mexico se cambia solo por su participio. */
    @Test
    public void h7_laFormaEnAraNoEsLaErrataDelParticipio() throws Exception {
        Dictionary d = es();
        StringBuilder mal = new StringBuilder();
        for (String w : new String[]{"enchilara", "atorara", "atorará", "chiflara", "chiflará", "ponchara", "stalkeara", "rebasara", "enchilaras"}) {
            Dictionary.Result r = d.suggest(w);
            if (r.correction != null) mal.append("\n  ").append(w).append(" -> ").append(r.correction);
        }
        assertEquals("formas validas del verbo que se cambian solas (la 2.8 no las tocaba):" + mal, 0, mal.length());
        // las erratas de verdad del participio siguen volviendo
        assertEquals("enchilada", d.suggest("enchilqda").correction);
        assertEquals("atorada", d.suggest("atoarda").correction);
        newField(CHAT, 0, "");
        assertEquals("Si se me ponchara la llanta ", keys("si se me ponchara la llanta "));
    }
}
