package com.aurebesh.teclado;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Defectos que encontro la revision independiente de la 2.9 en el deslizado: los nombres y las palabras con nota de
 * frecuencia prestada no quitan el sitio a la palabra corriente mejor trazada, una sola pareja aprendida no vuelca un
 * trazo perfecto y las parejas aprendidas no dejan sin contexto a las de la tabla.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Revision29DeslizadoTest {

    private Application app;
    private float dp;
    private SwipeDecoder.Geometry g;
    private Dictionary d;
    private SwipeDecoder dec;

    @Before
    public void setUp() throws Exception {
        app = (Application) RuntimeEnvironment.getApplication();
        dp = app.getResources().getDisplayMetrics().density;
        g = GlideBancoTest.view(app, "es").glideGeometry();
        d = Dictionary.get(app, "es");
        d.setPersonal(null);
        d.setStarWars(true);
        Bigrams.forget(app);
        dec = new SwipeDecoder(d, g);
    }

    /** Trazo por el centro exacto de las teclas de la palabra. */
    private List<String> perfecto(String w, String prev) throws Exception {
        TrazoDedo.Trazo s = TrazoDedo.trazo(g, dp, w, TrazoDedo.Perfil.limpio(), new Random(1));
        return dec.decode(s.x, s.y, s.t, s.n, prev, prev == null ? null : Bigrams.get(app, "es"));
    }

    private static boolean primera(List<String> r, String w) { return !r.isEmpty() && GlideBancoTest.sameWord(r.get(0), w); }

    @Test
    public void laPalabraCorrienteNoCedeAnteUnNombreDeTrazoVecino() throws Exception {
        for (String w : new String[]{"taco", "nachos", "arranca", "pavo", "octavo", "mojo"}) {
            assertTrue(w + " con su trazo exacto: " + perfecto(w, null), primera(perfecto(w, null), w));
        }
    }

    /** Con las letras en linea el trazo es el mismo: ahi el lexico Star Wars cede ante la palabra del idioma. */
    @Test
    public void conElMismoTrazoElLexicoCedeAnteLaPalabraDelIdioma() throws Exception {
        for (String w : new String[]{"aro", "rota", "yale", "rebelión"}) {
            assertTrue(w + " con su trazo exacto: " + perfecto(w, null), primera(perfecto(w, null), w));
        }
        assertTrue("y el nombre de la saga sigue saliendo con el suyo", primera(perfecto("coruscant", null), "coruscant"));
        assertTrue(primera(perfecto("anakin", null), "anakin"));
    }

    @Test
    public void losNombresYLasPalabrasDeMexicoSiguenSaliendoConSuTrazo() throws Exception {
        for (String w : new String[]{"guadalajara", "oaxaca", "ximena", "paco", "chido", "chamba", "neta", "wey", "depa", "tianguis"}) {
            assertTrue(w + " con su trazo exacto: " + perfecto(w, null), primera(perfecto(w, null), w));
        }
    }

    /** Barrido: ninguna palabra frecuente pierde su trazo exacto contra otra con nota prestada y otras teclas. */
    @Test
    public void ningunaPalabraFrecuentePierdeSuTrazoExactoContraUnaPrestada() throws Exception {
        List<String> malas = new ArrayList<>(), mismoTrazo = new ArrayList<>();
        int n = 0;
        for (int r = 0; r < 15000; r += 2) {
            String w = d.word(r);
            if (w.length() < 3 || d.vetoed(w) || Dictionary.noSuggest(w) || !TrazoDedo.trazable(g, w)) continue;
            n++;
            List<String> c = perfecto(w, null);
            if (c.isEmpty() || GlideBancoTest.sameWord(c.get(0), w)) continue;
            String top = c.get(0).toLowerCase(java.util.Locale.ROOT);
            int tr = d.rankOf(top);
            boolean prestada = tr < 0 || (d.regionalDaily(top) && tr > Dictionary.GLIDE_DAILY) || (d.properForm(top) != null && tr > SwipeDecoder.PROPER_RANK);
            if (!prestada || Dictionary.deaccent(top).equals(Dictionary.deaccent(w))) continue;
            if (d.sagaWord(top)) malas.add(w + "->" + c.get(0));
            else mismoTrazo.add(w + "->" + c.get(0));            // un nombre con las letras en linea: decide la frecuencia
        }
        assertTrue("barrido corto: " + n, n > 5000);
        assertTrue("pierden su trazo exacto contra una entrada del lexico: " + malas, malas.isEmpty());
        assertTrue("contra un nombre solo en el empate de trazo, y pocas: " + mismoTrazo, mismoTrazo.size() <= 8);
    }

    @Test
    public void unaSolaParejaAprendidaNoVuelcaElTrazoExacto() throws Exception {
        Bigrams b = Bigrams.get(app, "es");
        assertTrue(perfecto("eso", "que").toString(), primera(perfecto("eso", "que"), "eso"));
        b.learn(app, "que", "esto");                           // elegida o tecleada una vez
        assertTrue("tras una sola vez: " + perfecto("eso", "que"), primera(perfecto("eso", "que"), "eso"));
        assertTrue("la pareja aprendida pesa poco la primera vez", b.glideBonus("que", "esto") <= 2.0);
        assertEquals("y sin aprender no pesa", 0.0, b.glideBonus("zzqaa", "zzqab"), 0.0);
        Bigrams.forget(app);
    }

    @Test
    public void lasAprendidasNoDejanSinContextoALasDeLaTabla() throws Exception {
        Bigrams b = Bigrams.get(app, "es");
        assertTrue(b.next("te", 24).contains("quiero"));
        String[] muchas = ("mesa silla perro gato casa coche libro mano pie ojo boca nariz pelo dedo brazo pierna cama puerta"
                + " ventana calle plaza ciudad pueblo campo rio mar").split(" ");
        for (String w : muchas) b.learn(app, "te", w);
        assertFalse("con veinticuatro aprendidas, next() ya no llega a la tabla", b.next("te", 24).contains("quiero"));
        assertTrue("el deslizado si la sigue viendo", b.context("te", 24, 24).contains("quiero"));
        Bigrams.forget(app);
    }
}
