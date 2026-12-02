package com.aurebesh.teclado;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Espanol de Mexico: la lista res/raw/mexico_es.txt (palabras corrientes alli que words_es.txt no trae o trae en su
 * cola) se carga sin tocar los rangos de words_es.txt; sus palabras nuevas son conocidas, se completan y no se cambian
 * por otra ni por una entrada del lexico Star Wars; sus erratas de una edicion barata se corrigen; y el corrector ya no
 * aplica sola una palabra corriente a mas de dos ediciones de lo escrito ("tecito" no es "tesoro" ni "angre", "antes").
 * Los anglicismos y abreviaturas de la lista (marcados con "=") se conocen y se completan, pero no corrigen a otra.
 * Los datos (candidatas_mx.txt, frases_mx.txt, erratas_mx.tsv) estan escritos a mano: no hay corpus.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class MexicoEsTest extends ArnesServicio {

    private Dictionary es(boolean starWars) throws Exception {
        Dictionary d = Dictionary.get(app, "es");
        d.setStarWars(starWars);
        return d;
    }

    private List<String> recurso(String name) throws Exception {
        List<String> out = new ArrayList<>();
        BufferedReader r = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream(name), "UTF-8"));
        try {
            String l;
            while ((l = r.readLine()) != null) if (!l.trim().isEmpty() && l.charAt(0) != '#') out.add(l);
        } finally {
            r.close();
        }
        return out;
    }

    /** Conocida y sin correccion, con el lexico Star Wars encendido (de fabrica) y apagado. */
    private void respetada(String w) throws Exception {
        for (int i = 0; i < 2; i++) {
            Dictionary.Result r = es(i == 0).suggest(w);
            assertTrue(w + " deberia ser conocida (lexico " + (i == 0) + ")", r.known);
            assertNull(w + " no deberia cambiarse (lexico " + (i == 0) + ")", r.correction);
        }
        es(true);
    }

    private void corrige(String typed, String expected) throws Exception {
        for (int i = 0; i < 2; i++) assertEquals(typed + " (lexico " + (i == 0) + ")", expected, es(i == 0).suggest(typed).correction);
        es(true);
    }

    @Test
    public void laListaNoTocaLosRangosDeLaListaGeneral() throws Exception {
        Dictionary d = es(true);
        assertEquals(0, d.rankOf("de"));
        assertEquals(22, d.rankOf("pero"));
        assertEquals(49102, d.rankOf("neta"));
        assertEquals(60189, d.rankOf("chido"));
        assertEquals(65875, d.rankOf("chamba"));
        assertTrue("palabras nuevas de la lista de Mexico: " + d.regionalNewCount(), d.regionalNewCount() >= 1500);
        assertTrue(d.regionalCount() > d.regionalNewCount());      // las de la cola de words_es.txt tambien cuentan
        // las nuevas no tienen rango (no desplazan a nadie) y aun asi son palabras del teclado
        for (String w : new String[]{"godín", "michi", "tecito", "calorón", "tarja", "wasap", "chidote"}) {
            assertTrue(w, d.rankOf(w) < 0);
            assertTrue(w, d.contains(w));
        }
        // solo en espanol
        assertEquals(0, Dictionary.get(app, "en").regionalCount());
        assertEquals(0, Dictionary.get(app, "de").regionalCount());
    }

    @Test
    public void lasPalabrasDeMexicoSeRespetan() throws Exception {
        // en la 2.8: "tecito" -> "tesoro", "calorón" -> "campeón", "michi" -> "mucho", "tarja" -> "tarjeta"
        for (String w : new String[]{"tecito", "calorón", "michi", "tarja", "godín", "godinato", "chidote", "chidísimo",
                "wasap", "tóper", "apapachador", "clamato", "jícara"}) respetada(w);
        // en la 2.8 se iban al lexico Star Wars: "gachos" -> "Gardulla", "hocicón" -> "holocrón", "admin" -> "Anakin",
        // "stalker" -> "Skywalker", "server" -> "speeder", "reel" -> "reek", "chairos" -> "Chandrila"
        for (String w : new String[]{"gachos", "hocicón", "admin", "stalker", "server", "reel", "chairos"}) respetada(w);
        // tecnologia y redes tal como se escriben en un chat
        for (String w : new String[]{"follow", "crush", "excel", "gamer", "inbox", "screen"}) respetada(w);
    }

    @Test
    public void casiTodasLasCandidatasSonConocidas() throws Exception {
        Dictionary d = es(true);
        List<String> ws = recurso("/candidatas_mx.txt");
        int known = 0, changed = 0;
        for (String w : ws) {
            Dictionary.Result r = d.suggest(w);
            if (r.known) known++;
            if (r.correction != null) changed++;
        }
        // 2.8: 2960 conocidas de 4808 y 403 que se cambiaban solas; ahora 4676 y 82 (deformaciones de chat sobre todo)
        assertEquals(4808, ws.size());
        assertTrue("conocidas: " + known, known >= 4650);
        assertTrue("se cambian solas: " + changed, changed <= 90);
    }

    @Test
    public void gemelaConTildeSoloEnLaCinta() throws Exception {
        // "ya merito llego" no es "mérito", ni el "coctel" de camarones un "cóctel": se respetan y la otra queda a un toque
        Dictionary.Result r = es(true).suggest("merito");
        assertTrue(r.known);
        assertNull(r.correction);
        assertTrue(String.valueOf(r.suggestions), r.suggestions.contains("mérito"));
        r = es(true).suggest("coctel");
        assertTrue(r.known);
        assertNull(r.correction);
        assertTrue(String.valueOf(r.suggestions), r.suggestions.contains("cóctel"));
    }

    @Test
    public void laTildeDeUnaPalabraDeLaListaSePone() throws Exception {
        corrige("godin", "godín");
        corrige("godinez", "godínez");
        corrige("caloron", "calorón");
        corrige("chidisimo", "chidísimo");
    }

    @Test
    public void lasErratasDeUnaEdicionVanALaPalabraDeMexico() throws Exception {
        // palabras nuevas de la lista
        corrige("chidoet", "chidote");
        corrige("sasap", "wasap");
        corrige("amoolar", "amolar");
        corrige("cchairos", "chairos");
        // palabras que words_es.txt trae en su cola (rango 45 000 o peor): antes no llegaban al limite
        corrige("chanbea", "chambea");
        corrige("quinxena", "quincena");
        corrige("chilawuiles", "chilaquiles");
        corrige("íhjole", "híjole");
        corrige("cihlanga", "chilanga");
        corrige("foodngo", "fodongo");
        // y el grueso: tecla vecina y letras bailadas casi siempre; una letra de menos rara vez (se queda en la cinta)
        List<String> rows = recurso("/erratas_mx.tsv");
        Dictionary d = es(true);
        int ok = 0, vecinaBailada = 0, vecinaBailadaOk = 0;
        for (String l : rows) {
            String[] f = l.split("\t");
            boolean good = f[1].equals(d.suggest(f[0]).correction);
            if (good) ok++;
            if (f[2].equals("vecina") || f[2].equals("bailadas")) { vecinaBailada++; if (good) vecinaBailadaOk++; }
        }
        assertEquals(300, rows.size());
        assertTrue("erratas de palabras de Mexico bien corregidas: " + ok + " de 300 (en la 2.8, 4)", ok >= 150);
        assertTrue("de tecla vecina o bailadas: " + vecinaBailadaOk + " de " + vecinaBailada, vecinaBailadaOk * 100 >= vecinaBailada * 80);
    }

    @Test
    public void losAnglicismosSeConocenPeroNoCorrigenAOtra() throws Exception {
        // marcados con "=" en la lista: "short", "server", "reels", "nerds" o "broder" se respetan y se completan, pero una
        // palabra inglesa que no este en la lista no se convierte en ellos ("T-shirt" no es "T-short")
        for (String w : new String[]{"shirt", "served", "feels", "needs", "border"}) {
            for (int i = 0; i < 2; i++) assertNull(w + " (lexico " + (i == 0) + ")", es(i == 0).suggest(w).correction);
        }
        for (String w : new String[]{"server", "reels", "broder", "screenshot", "tqm", "ntp"}) respetada(w);
        Dictionary.Result r = es(true).suggest("screensho");
        assertTrue(String.valueOf(r.suggestions), r.suggestions.contains("screenshot"));
        newField(CHAT, 0, "");
        assertEquals("T-shirt talla M. ", more("T-shirt talla M. "));
    }

    @Test
    public void dosPalabrasQueEnMexicoSeEscribenJuntas() throws Exception {
        corrige("deveras", "de veras");
        corrige("nimodo", "ni modo");
        corrige("afuerzas", "a fuerzas");
        // "apoco" no: es una forma de "apocar" que la lista trae, y se respeta
        Dictionary.Result r = es(true).suggest("apoco");
        assertTrue(r.known);
        assertNull(r.correction);
    }

    @Test
    public void aMasDeDosEdicionesNoSeAplicaSola() throws Exception {
        // en la 2.8 la mejor candidata podia estar a tres o mas letras si eran teclas vecinas ("which" -> "whisky",
        // "course" -> "ciudad", "sleep" -> "sólo", "asked" -> "adónde", "makes" -> "manera"): ahora no se toca
        for (String w : new String[]{"which", "course", "sleep", "asked", "makes"}) {
            for (int i = 0; i < 2; i++) assertNull(w + " (lexico " + (i == 0) + ")", es(i == 0).suggest(w).correction);
        }
        es(true);
        // y si la mejor queda lejos, se elige entre las que estan cerca: en la 2.8 "angre" -> "antes", "ssilla" -> "sola",
        // "ablar" -> "ahora", "ccinco" -> "cuando", "pediir" -> "puede", "eloos" -> "ella"
        corrige("angre", "sangre");
        corrige("ssilla", "silla");
        corrige("ablar", "hablar");
        corrige("ccinco", "cinco");
        corrige("pediir", "pedir");
        corrige("eloos", "ellos");
        // las de siempre, a una y dos ediciones, siguen igual
        corrige("qiero", "quiero");
        corrige("tambein", "también");
        corrige("grasias", "gracias");
    }

    @Test
    public void seCompletanDesdeElPrefijo() throws Exception {
        String[] pairs = {"chidot", "chidote", "tecit", "tecito", "michelad", "michelada", "tlayud", "tlayuda", "godí", "godín"};
        for (int i = 0; i < pairs.length; i += 2) {
            Dictionary.Result r = es(true).suggest(pairs[i]);
            assertTrue(pairs[i] + ": " + r.suggestions, r.suggestions.contains(pairs[i + 1]));
        }
    }

    @Test
    public void frasesDeChatTecleadasNoCambian() throws Exception {
        // las seis que la 2.8 cambiaba, de una en una
        String[] antes = {"Tómate un tecito de manzanilla. ", "Qué calorón está haciendo hoy. ",
                "Le compré sus croquetas al michi. ", "Necesito un plomero, se tapó la tarja. ",
                "Ya merito llego, no se vayan. "};
        for (String s : antes) {
            newField(CHAT, 0, "");
            assertEquals(s, more(s));
        }
        // y las 460 de frases_mx.txt: solo cambia la marca ("un tiktok" -> "un TikTok", lista de nombres propios)
        StringBuilder changed = new StringBuilder();
        int n = 0;
        for (String s : recurso("/frases_mx.txt")) {
            newField(CHAT, 0, "");
            String o = more(s);
            if (o.equals(s) || o.equals(s.replace("tiktok", "TikTok"))) continue;
            n++;
            changed.append('\n').append(s).append("-> ").append(o);
        }
        assertFalse("frases que el teclado cambia: " + n + changed, n > 0);
    }
}
