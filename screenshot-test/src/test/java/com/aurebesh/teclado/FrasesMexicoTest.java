package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Frases de chat de Mexico tecleadas letra a letra en el servicio, con el lexico Star Wars encendido (como viene de
 * fabrica): el vocabulario de alli, los apodos y las groserias se respetan, y el lexico solo arregla sus propios
 * nombres.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class FrasesMexicoTest extends ArnesServicio {

    private String chat(String frase) throws Exception {
        newField(CHAT, 0, "");
        return keys(frase);
    }

    private static String conMayuscula(String s) { return s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1); }

    @Test
    public void elVocabularioDeMexicoSeQuedaComoSeEscribe() throws Exception {
        String[] frases = {
            "no manches wey, está bien chido el tianguis ",
            "vamos por unas chelas al rato, neta que sí ",
            "ahorita te marco, ando en la chamba ",
            "qué pedo carnal, cámara nos vemos ",
            "me late ir por unos esquites y un elote ",
            "la seño dice que el link está en mi bio ",
            "mándame el pdf porfa tqm ",
        };
        for (String f : frases) assertEquals(conMayuscula(f), chat(f));
    }

    @Test
    public void lasGroseriasSeRespetanYNoSeProponen() throws Exception {
        assertEquals("Ese pinche godín no me pagó la quincena ", chat("ese pinche godín no me pagó la quincena "));
        assertEquals("Chingón estuvo cabrón la neta ", chat("chingón estuvo cabrón la neta "));
        newField(CHAT, 0, "");
        keys("ching");
        for (String chip : chips()) assertFalse("no se completa una groseria: " + chip, chip.toLowerCase(java.util.Locale.ROOT).startsWith("ching"));
    }

    @Test
    public void losApodosSalenConSuMayuscula() throws Exception {
        assertEquals("Fui con Pame, Sebas y Xime ", chat("fui con pame, sebas y xime "));
        assertEquals("Luego llegan Chema, Lety y Quique ", chat("luego llegan chema, lety y quique "));
    }

    @Test
    public void elLexicoSoloArreglaSusNombres() throws Exception {
        assertEquals("Anakin y Padmé en Coruscant ", chat("anakin y padme en coruscnt "));
        String r = chat("palatino tattoine kenobu vadwr jeid ");
        assertTrue("dos erratas a la vez ya no se aplican solas: " + r, r.startsWith("Palatino "));
        assertTrue("una errata de un nombre largo, si: " + r, r.contains("Tatooine") && r.contains("Kenobi") && r.contains("Vader"));
        assertTrue("con cuatro letras se queda como se tecleo: " + r, r.endsWith("jeid "));
        r = chat("kiero tacos de simi ");
        assertFalse(r, r.contains("Kessel"));
        assertFalse(r, r.contains("Shmi"));
        assertTrue(r, r.contains("tacos"));
    }

    @Test
    public void dosPalabrasJuntasDeAlliSeSeparan() throws Exception {
        assertEquals("Órale va, ni modo pues ", chat("órale va, nimodo pues "));
    }
}
