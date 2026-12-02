package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * El lexico Star Wars no se lleva por delante las palabras que no son suyas. Hacia una entrada del lexico solo se corrige
 * sola una errata casi segura ({@code Dictionary.swAuto}): cinco letras o mas tecleadas, una sola edicion (las letras
 * dobles no cuentan), con cinco o seis letras solo erratas baratas (tecla vecina, letras bailadas, letra que falta), y
 * nunca si lo escrito lleva una tilde que la entrada no tiene. Lo demas se queda en la cinta, sin aplicarse ni resaltarse.
 * En la cinta, el lexico va detras de las palabras frecuentes del idioma que empiezan por lo escrito, y el contexto no
 * promueve una entrada del lexico a correccion. Se conserva lo que se quiere: "anakin" -> "Anakin", "padme" -> "Padmé",
 * "coruscnt" -> "Coruscant", "tatoine" -> "Tatooine" y los completados ("corus" ofrece Coruscant).
 * lexico_desconocidas.tsv: las 342 palabras legitimas (de 3884 medidas) que en la 2.8 traian alguna entrada del lexico
 * entre sus sugerencias; 226 se cambiaban solas.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class LexicoEstrictoTest extends ArnesServicio {

    private Dictionary es;

    @Before
    public void lexicoEncendido() throws Exception {
        es = Dictionary.get(app, "es");
        es.setPersonal(null);
        es.setStarWars(true);
    }

    @After
    public void comoEstaba() {
        Dictionary d = Dictionary.cached("es");        // los diccionarios se comparten entre pruebas
        if (d != null) { d.setStarWars(false); d.setPersonal(null); }
    }

    private void vuelve(String tecleado, String entrada) {
        Dictionary.Result r = es.suggest(tecleado);
        assertFalse(tecleado, r.known);
        assertEquals(tecleado + " " + r.suggestions, entrada, r.correction);
    }

    /** No se aplica sola, pero la entrada sigue a un toque en la cinta. */
    private void soloEnLaCinta(String tecleado, String entrada) {
        Dictionary.Result r = es.suggest(tecleado);
        assertNotEquals(tecleado, entrada, r.correction);
        assertTrue(tecleado + " " + r.suggestions, r.suggestions.contains(entrada));
    }

    private void noEs(String tecleado, String entrada) {
        assertNotEquals(tecleado, entrada, es.suggest(tecleado).correction);
    }

    // ------------------------------------------------------------------ lo que se conserva

    @Test
    public void lasErratasClarasSiguenVolviendo() {
        assertTrue(es.suggest("anakin").known);
        assertEquals("Anakin", es.canonical("anakin"));
        vuelve("padme", "padmé");                    // solo le falta la tilde
        vuelve("coruscnt", "coruscant");             // una letra que falta
        vuelve("skywlker", "skywalker");
        vuelve("palpatin", "palpatine");
        vuelve("sidius", "sidious");
        vuelve("dagoba", "dagobah");
        vuelve("anakn", "anakin");
        vuelve("tatoine", "tatooine");               // las dobles no cuentan como errata...
        vuelve("tattoine", "tatooine");              // ...ni de mas ni de menos
        vuelve("wokie", "wookiee");
        vuelve("chewbaca", "chewbacca");
        vuelve("vadwr", "vader");                    // tecla vecina
        vuelve("kenobu", "kenobi");
        vuelve("ahsoca", "ahsoka");                  // letra que suena igual
        vuelve("anakyn", "anakin");
        vuelve("lightsaver", "lightsaber");
        vuelve("curuscant", "coruscant");            // con siete letras o mas, cualquier edicion unica
        vuelve("tatuine", "tatooine");
    }

    // ------------------------------------------------------------------ lo que deja de aplicarse solo

    @Test
    public void aDosEdicionesSeQuedaEnLaCinta() {
        soloEnLaCinta("palatino", "palpatine");      // "palatino" es palabra del idioma que la lista no trae
        soloEnLaCinta("skywslkwr", "skywalker");
        noEs("tamayo", "tamson");
        noEs("quijano", "quinlan");
        noEs("godoy", "gideon");
        noEs("vizcarra", "vizsla");
    }

    @Test
    public void conMenosDeCincoLetrasNoSeAplica() {
        noEs("simi", "shmi");
        noEs("pame", "padmé");
        noEs("oppo", "appo");
        noEs("klar", "kolar");
        noEs("codi", "cody");
        noEs("reel", "reek");
        noEs("saas", "kaas");
        soloEnLaCinta("jeid", "jedi");               // lo que se pierde: las erratas de las entradas cortas
        soloEnLaCinta("yodq", "yoda");
        soloEnLaCinta("lukr", "luke");
        soloEnLaCinta("vadr", "vader");
    }

    @Test
    public void conCincoOSeisLetrasSoloErratasBaratas() {
        noEs("nabor", "naboo");                      // letra lejana
        noEs("nayla", "aayla");
        noEs("tallin", "talzin");
        noEs("hoodie", "hobbie");
        noEs("mattel", "mantell");                   // letra de mas
        noEs("traila", "trilla");
        noEs("kanban", "kanan");
        soloEnLaCinta("grugu", "grogu");             // lo que se pierde: u por o no son vecinas
    }

    @Test
    public void laTildeTecleadaSeRespeta() {
        vuelve("tatoine", "tatooine");
        noEs("tatoiné", "tatooine");                 // quien teclea la tilde sabe lo que escribe
        assertTrue("con tildes de mas la entrada se sigue respetando", es.suggest("ahsóka").known);
    }

    // ------------------------------------------------------------------ la cinta

    @Test
    public void enLaCintaElLexicoCedeAnteElIdioma() {
        assertEquals("coruscant", es.suggest("corus").suggestions.get(0));
        assertTrue(es.suggest("coruz").suggestions.toString(), es.suggest("coruz").suggestions.contains("coruscant"));
        assertTrue(es.suggest("kyb").suggestions.contains("kyber"));
        assertTrue(es.suggest("luk").suggestions.contains("luke"));
        assertTrue(es.suggest("mandal").suggestions.toString(), es.suggest("mandal").suggestions.contains("mandalorian"));
        assertTrue(es.suggest("anak").suggestions.contains("anakin"));
        // "mandar", "mandado" y "mandan" empiezan asi y son frecuentes: van ellas
        String manda = es.suggest("manda").suggestions.toString();
        assertFalse(manda, manda.contains("mandalor"));
        // con tres letras y un error en el prefijo ya no se completa hacia el lexico; "luke", que la lista de
        // frecuencias trae, puede salir, pero detras de "luis"
        List<String> lui = es.suggest("lui").suggestions;
        assertFalse(lui.toString(), lui.contains("luminara"));
        assertEquals(lui.toString(), "luis", lui.get(0));
        // una palabra valida no se ofrece como desliz de un nombre del lexico
        assertTrue(es.suggest("herma").known);
        assertFalse(es.suggest("herma").suggestions.toString(), es.suggest("herma").suggestions.contains("hera"));
        // a medio escribir "nosotros" o "recuerdo" ya no hay una correccion hacia el lexico
        noEs("nosot", "nikto");
        noEs("recue", "raddus");
        noEs("herm", "hera");
    }

    // ------------------------------------------------------------------ las listas medidas

    private static List<String> desconocidas() throws Exception {
        List<String> out = new ArrayList<>();
        InputStream is = LexicoEstrictoTest.class.getResourceAsStream("/lexico_desconocidas.tsv");
        BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        try {
            String l;
            while ((l = r.readLine()) != null) {
                if (l.startsWith("#")) continue;
                String[] p = l.split("\t");
                if (p.length >= 2) out.add(p[1].toLowerCase(Locale.ROOT));
            }
        } finally {
            r.close();
        }
        return out;
    }

    /** En la 2.8, 226 de estas 342 palabras se cambiaban solas por una entrada del lexico; quedan dos (una tecla vecina). */
    @Test
    public void lasDesconocidasLegitimasNoAcabanEnElLexico() throws Exception {
        List<String> words = desconocidas();
        assertTrue("solo " + words.size(), words.size() >= 300);
        List<String> falsos = new ArrayList<>();
        for (String w : words) {
            Dictionary.Result r = es.suggest(w);
            if (!r.known && r.correction != null && es.sagaWord(r.correction)) falsos.add(w + "->" + r.correction);
        }
        assertTrue(falsos.size() + " falsos: " + falsos, falsos.size() <= 2);      // medido: richi->rishi, nango->jango
        es.setStarWars(false);
        for (String w : words) {
            Dictionary.Result r = es.suggest(w);
            assertFalse(w, r.correction != null && es.inLexicon(r.correction) && !es.inList(r.correction));
        }
    }

    /** Las erratas corrientes de las entradas largas (una letra que falta, dos bailadas) siguen volviendo solas. */
    @Test
    public void lasErratasDeLasEntradasLargasVuelven() throws Exception {
        int total = 0, ok = 0;
        List<String> fallos = new ArrayList<>();
        BufferedReader r = new BufferedReader(new InputStreamReader(
                app.getResources().openRawResource(R.raw.starwars_words), "UTF-8"));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                String e = line.trim().toLowerCase(Locale.ROOT);
                if (e.length() < 7 || !es.sagaWord(e)) continue;
                int i = e.length() / 2;
                String[] erratas = {
                        e.substring(0, i) + e.substring(i + 1),
                        e.charAt(i - 1) == e.charAt(i) ? null
                                : e.substring(0, i - 1) + e.charAt(i) + e.charAt(i - 1) + e.substring(i + 1)};
                for (String t : erratas) {
                    if (t == null) continue;
                    Dictionary.Result res = es.suggest(t);
                    if (res.known) continue;
                    total++;
                    if (e.equals(res.correction)) ok++;
                    else if (fallos.size() < 12) fallos.add(t + "->" + res.correction + " (" + e + ")");
                }
            }
        } finally {
            r.close();
        }
        System.out.println("LexicoEstrictoTest: erratas de entradas largas que vuelven " + ok + "/" + total + " " + fallos);
        assertTrue("solo " + total, total >= 300);
        assertTrue(ok + "/" + total + " " + fallos, ok * 100 >= total * 90);
    }

    // ------------------------------------------------------------------ en el servicio

    private String tras(String antes, String tecleado) throws Exception {
        newField(NORMAL, 0, antes);
        return more(tecleado);
    }

    @Test
    public void enElServicioLasPalabrasAjenasSeQuedanComoSeTeclearon() throws Exception {
        assertEquals("ayer vi a simi ", tras("ayer vi a ", "simi "));
        assertEquals("el monte palatino ", tras("el monte ", "palatino "));
        assertEquals("fui a tallin ", tras("fui a ", "tallin "));
        assertEquals("mi hoodie ", tras("mi ", "hoodie "));
        newField();
        assertEquals("Simi ", keys("simi "));                 // al principio de la frase, con la mayuscula automatica
        newField();
        assertEquals("Tallin ", keys("tallin "));
        // la entrada del lexico sigue a un toque, sin resaltar
        tras("el monte ", "palatino");
        assertTrue(chips().toString(), chips().contains("Palpatine"));
        assertNotEquals("Palpatine", highlighted());
    }

    @Test
    public void enElServicioElLexicoSigueSaliendo() throws Exception {
        assertEquals("ayer vi a Anakin ", tras("ayer vi a ", "anakin "));
        assertEquals("ayer vi a Padmé ", tras("ayer vi a ", "padme "));
        assertEquals("fui a Coruscant ", tras("fui a ", "coruscnt "));
        assertEquals("fui a Tatooine ", tras("fui a ", "tatoine "));
        assertEquals("fui a Tatooine ", tras("fui a ", "tattoine "));
        assertEquals("vi a Skywalker ", tras("vi a ", "skywlker "));
        tras("fui a ", "corus");
        assertTrue(chips().toString(), chips().contains("Coruscant"));
        assertTrue(chip("Coruscant"), text.toString().startsWith("fui a Coruscant"));
    }

    /** Un par aprendido ("a Aniseya") no convierte en correccion una entrada del lexico que el diccionario no eligio. */
    @Test
    public void elContextoNoPromueveElLexico() throws Exception {
        for (int i = 0; i < 3; i++) assertEquals("ayer vi a Aniseya ", tras("ayer vi a ", "aniseya "));
        String t = tras("ayer vi a ", "arriaga ");
        assertFalse(t, t.contains("Aniseya"));
        t = tras("ayer vi a ", "anaya ");
        assertFalse(t, t.contains("Aniseya"));
    }
}
