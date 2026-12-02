package com.aurebesh.teclado;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Revision de los datos de la 2.9 (res/raw/mexico_es.txt y los nombres anadidos a propios_es.txt): cada caso es un
 * hallazgo de la revision, con lo que hacia el teclado antes de corregir la lista.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class Revision29DatosTest extends ArnesServicio {

    private Dictionary es() throws Exception { return Dictionary.get(app, "es"); }

    private String chat(String s) throws Exception {
        newField(CHAT, 0, "");
        return keys(s);
    }

    @Test
    public void laFormaBienEscritaEsLaQueSeRespeta() throws Exception {
        // antes: "friito" (bien escrita: hiato de vocales iguales, llana, sin tilde) pasaba sola a "friíto"
        assertEquals("Un cafecito friito ", chat("un cafecito friito "));
        // antes: la lista traia "verguenzota" (sin dieresis, y con "!") y la forma correcta no era conocida
        assertTrue(es().suggest("vergüenzota").known);
        assertEquals("Qué vergüenzota ", chat("qué verguenzota "));
        // antes: "luegito" y "chismesito" eran palabras conocidas; las buenas son "lueguito" y "chismecito"
        assertFalse(es().suggest("luegito").known);
        assertTrue(es().suggest("luegito").suggestions.contains("lueguito"));
        assertEquals("chismecito", es().suggest("chismesito").correction);
    }

    @Test
    public void conPermisoSonDosPalabras() throws Exception {
        // antes: "conpermiso" se corregia a "compermiso", que la lista traia como palabra
        assertEquals("Con permiso ", chat("conpermiso "));
        assertEquals("Con permiso ", chat("compermiso "));
    }

    @Test
    public void laTildeSePoneSola() throws Exception {
        // antes: la lista traia tambien "toper" y "boiler" sin tilde, y se quedaban asi (como "godin" -> "godín")
        assertEquals("tóper", es().suggest("toper").correction);
        assertEquals("bóiler", es().suggest("boiler").correction);
    }

    @Test
    public void lasMarcasDeGroseria() throws Exception {
        // "mamila" es el biberon: llevaba "!" y ni se completaba ni se ofrecia
        assertFalse(es().vetoed("mamila"));
        assertTrue(es().suggest("mamil").suggestions.contains("mamila"));
        assertFalse(es().vetoed("chintrolas"));
        // "mayate" y "huach" son despectivas y no llevaban "!": se ofrecian en la cinta ("mayat", "huac")
        for (String w : new String[]{"mayate", "huach", "huaches"}) {
            assertTrue(w, es().suggest(w).known);
            assertTrue(w, es().vetoed(w));
        }
        assertFalse(es().suggest("mayat").suggestions.contains("mayate"));
        assertFalse(es().suggest("huac").suggestions.contains("huach"));
    }

    @Test
    public void lasErratasDeUnaPalabraFrecuenteSeSiguenCorrigiendo() throws Exception {
        // antes eran palabras de la lista y la errata se quedaba: "tk" (ti), "fyi" (fui), "jijos" (hijos), "cuico" (chico)
        assertEquals("ti", es().suggest("tk").correction);
        assertEquals("fui", es().suggest("fyi").correction);
        assertEquals("hijos", es().suggest("jijos").correction);
        assertEquals("chico", es().suggest("cuico").correction);
        assertEquals("Vino con sus hijos ", chat("vino con sus jijos "));
        // nombres raros que eran la errata de una palabra corriente: "pepo" (pelo, pero), "yare" (haré), "seba" (sea)
        for (String w : new String[]{"pepo", "yare", "seba"}) assertNull(w, es().properForm(w));
        assertEquals("haré", es().suggest("yare").correction);
        // los apodos corrientes siguen
        assertEquals("Fui con Vero y Sebas ", chat("fui con vero y sebas "));
    }

    @Test
    public void soloLasDeUsoDiarioPesanAlDeslizar() throws Exception {
        // con "+", "nacos" ganaba a "nachos" y "mande" a "mandé" con un trazo limpio (misma ruta de teclas)
        assertFalse(es().regionalDaily("naco"));
        assertFalse(es().regionalDaily("nacos"));
        assertFalse(es().regionalDaily("mande"));
        assertTrue(es().regionalDaily("chido"));
        assertTrue(es().suggest("naco").known);
        assertTrue(es().suggest("mande").known);
    }
}
