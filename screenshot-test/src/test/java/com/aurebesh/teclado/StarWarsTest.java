package com.aurebesh.teclado;

import android.app.Application;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Lexico Star Wars del diccionario ({@link Dictionary#setStarWars}): con el lexico activo sus entradas se aceptan
 * como conocidas, se completan y se corrige hacia ellas a una y dos ediciones (curuscant -> coruscant, palatino ->
 * palpatine) en cualquier idioma; {@link Dictionary#canonical} devuelve la caja propia ("Coruscant", y tambien
 * "Anakin" o "Jedi" aunque las listas de frecuencia los traigan) salvo para las entradas que son ademas palabras
 * normales del idioma ("fuerza", "orden", "ghost", "hunter") o nombres comunes de la saga escritos en minuscula
 * ("bantha", "lightsaber"); las entradas cortas, y las que en minusculas serian un error evidente de una palabra
 * frecuente ("hoth" en ingles, "rael", "kamino" en espanol), solo cuentan escritas con su mayuscula; desactivado,
 * nada de esto ocurre; y el archivo de palabras no tiene lineas vacias ni repetidas. Todo local, sin red.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class StarWarsTest {

    private static final String[] LANGS = {"es", "en", "de"};

    private Application app;

    @Before
    public void setUp() throws IOException {
        app = (Application) RuntimeEnvironment.getApplication();
        for (String l : LANGS) {
            Dictionary d = Dictionary.get(app, l);
            d.setPersonal(null);
            d.setStarWars(true);
        }
    }

    @After
    public void tearDown() {
        for (String l : LANGS) {                           // los diccionarios se comparten entre pruebas: se dejan como estaban
            Dictionary d = Dictionary.cached(l);
            if (d != null) { d.setStarWars(false); d.setPersonal(null); }
        }
    }

    // ------------------------------------------------------------------ correccion

    @Test
    public void correctsCoruscantInSpanishAndEnglish() throws IOException {
        for (String l : new String[]{"es", "en"}) {
            Dictionary d = Dictionary.get(app, l);
            assertTrue(l, d.starWars());
            Dictionary.Result r = d.suggest("curuscant");       // una letra cambiada (u por o, no vecinas)
            assertFalse(l, r.known);
            assertEquals(l, "coruscant", r.correction);
            assertEquals(l, "coruscant", r.suggestions.get(0));
            assertEquals(l, "coruscant", d.suggest("Curuscant").correction);   // la caja de lo escrito no cambia nada
            assertEquals(l, "Coruscant", d.canonical("coruscant"));
            assertTrue(l, d.contains("coruscant"));
            Dictionary.Result known = d.suggest("coruscant");    // escrita bien: conocida y sin tocar
            assertTrue(l, known.known);
            assertNull(l, known.correction);
        }
    }

    /**
     * A dos ediciones el lexico ya no se aplica solo: "palatino" (una letra de menos y otra cambiada) es ademas una
     * palabra que la lista no trae. "Palpatine" sigue a un toque en la cinta, y a una edicion se sigue corrigiendo.
     */
    @Test
    public void palpatineAtTwoEditsStaysInTheStrip() throws IOException {
        for (String l : new String[]{"en", "es"}) {
            Dictionary d = Dictionary.get(app, l);
            Dictionary.Result r = d.suggest("palatino");
            assertFalse(l, r.known);
            assertNotEquals(l + " " + r.suggestions, "palpatine", r.correction);
            assertTrue(l + " " + r.suggestions, r.suggestions.contains("palpatine"));
            assertEquals(l, "palpatine", d.suggest("palpatin").correction);
            assertEquals(l, "Palpatine", d.canonical("palpatine"));
        }
    }

    @Test
    public void restoresAccentOfSagaWord() throws IOException {
        Dictionary en = Dictionary.get(app, "en");
        Dictionary.Result r = en.suggest("padme");
        assertFalse(r.known);
        assertEquals("padmé", r.correction);
        assertEquals("Padmé", en.canonical("padmé"));
        assertTrue(en.suggest("padmé").known);
    }

    @Test
    public void frequentWordsStillWin() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        assertEquals("hola", es.suggest("holq").correction);     // como siempre
        assertEquals("hola", es.suggest("holla").correction);
        assertEquals("canción", es.suggest("cancion").correction);
        assertNull(es.suggest("hola").correction);
        assertTrue(es.suggest("hol").suggestions.contains("hola"));
        // con prefijos cortos, las palabras corrientes van por delante de las del lexico
        assertFalse(es.suggest("man").suggestions.toString(), es.suggest("man").suggestions.toString().contains("mandalor"));
        assertFalse(es.suggest("mand").suggestions.toString(), es.suggest("mand").suggestions.toString().contains("mandalor"));
        assertTrue(es.suggest("mandal").suggestions.toString(), es.suggest("mandal").suggestions.contains("mandalorian"));
    }

    // ------------------------------------------------------------------ conocidas y completados

    @Test
    public void sagaWordsAreKnownAndCompleted() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        assertTrue(es.suggest("ahsoka").known);
        Dictionary.Result tantive = es.suggest("tantive");
        assertTrue(tantive.known);
        assertNull(tantive.correction);
        assertEquals("Tantive", es.canonical("tantive"));
        assertTrue(es.contains("tantive"));
        assertTrue(es.suggest("kyber").known);
        assertTrue(es.suggest("twilek").known);                  // Twi'lek sin apostrofo
        assertTrue("plural regular de una entrada", es.suggest("jedis").known);
        assertTrue(es.suggest("wookiees").known);
        assertTrue("escrita con tildes de mas se respeta", es.suggest("ahsóka").known);
        // completado por prefijo y con un error en el prefijo
        assertTrue(es.suggest("corus").suggestions.toString(), es.suggest("corus").suggestions.contains("coruscant"));
        assertTrue(es.suggest("kyb").suggestions.toString(), es.suggest("kyb").suggestions.contains("kyber"));
        assertTrue(es.suggest("coruz").suggestions.toString(), es.suggest("coruz").suggestions.contains("coruscant"));
        // correccion de nombres largos a una edicion
        assertEquals("tatooine", es.suggest("tatuine").correction);
        // en aleman tambien
        Dictionary de = Dictionary.get(app, "de");
        assertTrue(de.suggest("sturmtruppler").known);
        assertEquals("Sturmtruppler", de.canonical("sturmtruppler"));
        assertEquals("Coruscant", de.canonical("coruscant"));
    }

    @Test
    public void ordinaryWordsKeepTheirForm() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        assertNull(es.canonical("fuerza"));                      // "Fuerza" esta en el lexico pero es palabra normal
        assertNull(es.canonical("orden"));
        assertNull(es.canonical("rey"));
        assertTrue(es.suggest("fuerza").known);
        assertNull(es.suggest("fuerza").correction);
        Dictionary en = Dictionary.get(app, "en");
        assertNull(en.canonical("ghost"));
        assertNull(en.canonical("wing"));
        assertNull(en.canonical("force"));
        assertNull("nombre de la saga que es ademas palabra corriente", en.canonical("hunter"));
        assertNull(en.canonical("hola"));                        // ni siquiera es del lexico
        assertNull(en.canonical(null));
        Dictionary de = Dictionary.get(app, "de");
        assertNull(de.canonical("macht"));
        assertNull(de.canonical("imperium"));
        assertNull(de.canonical("fett"));
        // el plural regular tampoco vale para una palabra corriente: "echos" no es "Echo" en plural
        assertFalse(es.suggest("echos").known);
        assertNotNull(es.suggest("echos").correction);
        assertFalse(en.suggest("echos").known);
    }

    @Test
    public void namesInFrequencyListsKeepTheirCase() throws IOException {
        // las listas de frecuencia salen de subtitulos y traen "anakin", "jedi" o "yoda": siguen siendo nombres
        for (String l : LANGS) {
            Dictionary d = Dictionary.get(app, l);
            assertEquals(l, "Anakin", d.canonical("anakin"));
            assertEquals(l, "Skywalker", d.canonical("skywalker"));
            assertEquals(l, "Jedi", d.canonical("jedi"));
            assertEquals(l, "Yoda", d.canonical("yoda"));
            assertTrue(l, d.suggest("anakin").known);
            assertEquals(l, "anakin", d.suggest("anakyn").correction);
        }
        Dictionary en = Dictionary.get(app, "en");
        Dictionary es = Dictionary.get(app, "es");
        Dictionary de = Dictionary.get(app, "de");
        assertEquals("Leia", en.canonical("leia"));
        assertEquals("Leia", de.canonical("leia"));
        assertNull("en espanol \"leia\" es \"leía\" sin tilde", es.canonical("leia"));
        assertEquals("Lichtschwert", de.canonical("lichtschwert"));   // sustantivo aleman de la saga
        assertTrue(de.suggest("lichtschwert").known);
    }

    @Test
    public void commonNounsKeepTypedCase() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        assertTrue(es.suggest("lightsaber").known);              // conocida y completable...
        assertTrue(es.suggest("lightsabers").known);
        assertTrue(es.contains("bantha"));
        assertNull(es.canonical("lightsaber"));                  // ...pero sin caja propia: se respeta la del usuario
        assertNull(es.canonical("bantha"));
        assertTrue(es.suggest("milenario").known);               // "Halcón Milenario": adjetivo normal en espanol
        assertNull(es.canonical("milenario"));
    }

    // ------------------------------------------------------------------ solo con su caja

    /**
     * El lexico no trae nada de la trilogia de secuelas (episodios VII a IX): ni personajes, ni planetas, ni naves, ni
     * facciones. Escritos con su mayuscula no se reconocen como del lexico, no se completan y no se corrige hacia ellos;
     * las palabras normales que coincidian ("rey", "orden", "primera", "resistencia", "canto") siguen siendo solo eso.
     */
    @Test
    public void sequelTrilogyIsNotInTheLexicon() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        Dictionary en = Dictionary.get(app, "en");
        String[] gone = {"Jannah", "Dameron", "Kylo", "Snoke", "Phasma", "Holdo", "Kanata", "Zorii", "Babu", "Plutt",
                "Jakku", "Exegol", "Crait", "Pasaana", "Kijimi", "Takodana", "Cantonica", "Starkiller", "Hosnian", "Batuu",
                "Fulminatrix", "Fathier", "Porg", "Porgs", "Hux", "Maz", "Poe", "Finn", "Rey", "BB"};
        for (String w : gone) {
            String lower = w.toLowerCase(java.util.Locale.ROOT);
            assertNull(w + " ya no tiene forma canonica", es.canonical(lower));
            assertNull(w + " ya no tiene forma canonica en ingles", en.canonical(lower));
        }
        for (String w : new String[]{"Jannah", "Dameron", "Kylo", "Snoke", "Phasma", "Jakku", "Exegol", "Kijimi", "Fulminatrix"}) {
            assertFalse(w + " no se reconoce", es.suggest(w).known);
        }
        assertFalse("ni se completa", es.suggest("damer").suggestions.contains("dameron"));
        assertFalse(es.suggest("exeg").suggestions.contains("exegol"));
        for (String w : new String[]{"rey", "orden", "primera", "resistencia", "canto"}) {
            assertTrue(w + " sigue siendo palabra normal", es.suggest(w).known);
            assertNull(es.canonical(w));
        }
        // El resto de la saga sigue: peliculas I a VI, series y juegos
        for (String w : new String[]{"skywalker", "ahsoka", "grogu", "andor", "coruscant", "mustafar", "kestis", "thrawn"}) {
            assertNotNull(w + " sigue en el lexico", es.canonical(w));
        }
    }

    @Test
    public void shortNamesOnlyCountWithTheirCase() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        assertTrue(es.suggest("Plo").known);                     // nombre de tres letras con su caja
        Dictionary.Result lower = es.suggest("plo");             // en minusculas sigue siendo un error de otra palabra
        assertFalse(lower.known);
        assertNotNull(lower.correction);
        assertNotEquals("plo", lower.correction);
        assertTrue(es.suggest("Nal").known);
        Dictionary.Result nal = es.suggest("nal");
        assertFalse(nal.known);
        assertNotNull(nal.correction);
        assertFalse(es.contains("nal"));                         // para el diccionario no cuenta como palabra
        assertTrue(es.suggest("Tup").known);
        assertFalse(es.suggest("tup").known);
        Dictionary en = Dictionary.get(app, "en");
        assertTrue(en.suggest("Kix").known);
        assertFalse(en.suggest("kix").known);
    }

    @Test
    public void lowercaseNameDoesNotBlockObviousCorrection() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        Dictionary en = Dictionary.get(app, "en");
        // "hoth" en ingles es "both" con una tecla vecina; en espanol no se parece a nada y se reconoce
        Dictionary.Result hoth = en.suggest("hoth");
        assertFalse(hoth.known);
        assertEquals("both", hoth.correction);
        assertTrue(en.suggest("Hoth").known);
        assertNull(en.suggest("Hoth").correction);
        assertEquals("Hoth", en.canonical("hoth"));
        assertTrue(en.contains("hoth"));                         // aun asi no se aprende como palabra nueva
        assertTrue(es.suggest("hoth").known);
        // "rael" son las letras de "real" cambiadas, en los dos idiomas
        assertEquals("real", es.suggest("rael").correction);
        assertEquals("real", en.suggest("rael").correction);
        assertFalse(es.suggest("rael").known);
        assertTrue(es.suggest("Rael").known);
        // "kamino" en espanol es "camino"; en ingles es el planeta
        assertEquals("camino", es.suggest("kamino").correction);
        assertTrue(es.suggest("Kamino").known);
        assertTrue(en.suggest("kamino").known);
        assertEquals("Kamino", en.canonical("kamino"));
        assertEquals("days", en.suggest("dyas").correction);
        // el plural sigue la misma regla
        assertFalse(en.suggest("hutts").known);
        assertTrue(en.suggest("Hutts").known);
        assertTrue(es.suggest("hutts").known);
    }

    // ------------------------------------------------------------------ desactivado

    @Test
    public void disabledLexiconChangesNothing() throws IOException {
        Dictionary es = Dictionary.get(app, "es");
        es.setStarWars(false);
        assertFalse(es.starWars());
        Dictionary.Result r = es.suggest("curuscant");
        assertFalse(r.known);
        assertNotEquals("coruscant", r.correction);
        assertFalse(r.suggestions.contains("coruscant"));
        assertNull(es.canonical("coruscant"));
        assertNull(es.canonical("anakin"));
        assertFalse(es.contains("coruscant"));
        assertFalse(es.suggest("tantive").known);
        assertFalse(es.suggest("corus").suggestions.contains("coruscant"));
        es.setStarWars(true);                                    // y al volver a activarlo, todo vuelve
        assertEquals("coruscant", es.suggest("curuscant").correction);
        assertEquals("Coruscant", es.canonical("coruscant"));
    }

    // ------------------------------------------------------------------ archivo de palabras

    @Test
    public void wordFileHasNoBlankOrRepeatedLines() throws IOException {
        Set<String> seen = new HashSet<>();
        Set<String> lower = new HashSet<>();
        int count = 0;
        BufferedReader r = new BufferedReader(new InputStreamReader(
                app.getResources().openRawResource(R.raw.starwars_words), "UTF-8"));
        try {
            String line;
            while ((line = r.readLine()) != null) {
                count++;
                assertFalse("linea vacia en la " + count, line.trim().isEmpty());
                assertEquals("espacios sobrantes en la linea " + count, line.trim(), line);
                for (int i = 0; i < line.length(); i++) {
                    assertTrue("caracter que no es letra en '" + line + "'", Character.isLetter(line.charAt(i)));
                }
                assertTrue("repetida: " + line, seen.add(line));
                assertTrue("repetida salvo mayusculas: " + line, lower.add(line.toLowerCase(Locale.ROOT)));
            }
        } finally {
            r.close();
        }
        assertTrue("solo " + count + " entradas", count >= 450);
    }
}
