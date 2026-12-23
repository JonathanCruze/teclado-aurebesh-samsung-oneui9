package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.Locale;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Los textos del juego de cartas, leidos tal como salen en cada idioma: un solo nombre para quien juega enfrente,
 * la gramatica de las frases que llevan un numero dentro (lo que oye un lector de pantalla) y el verbo de pasarse
 * en aleman.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
public class JuegoTextosTest {

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
    }

    private static Context en(Context c, String idioma) {
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(new Locale(idioma));
        return c.createConfigurationContext(cfg);
    }

    /** Mira todos los textos del juego ({@code juego_*}) en ese idioma: ninguno puede contener ese trozo. */
    private void ninguno(String idioma, String trozo) throws Exception {
        Context c = en(app, idioma);
        int vistos = 0;
        for (Field f : R.string.class.getFields()) {
            if (!f.getName().startsWith("juego_")) continue;
            String s = c.getString(f.getInt(null));
            vistos++;
            assertFalse(idioma + ", " + f.getName() + ": \u00ab" + s + "\u00bb", s.toLowerCase(new Locale(idioma)).contains(trozo));
        }
        assertTrue("textos del juego mirados: " + vistos, vistos > 150);
    }

    /** Quien juega enfrente se llama "oponente" en todas partes: tambien en "Como se juega". */
    @Test
    public void enEspanolElJuegoSoloDiceOponente() throws Exception {
        ninguno("es", "rival");
        Context c = en(app, "es");
        assertTrue(c.getString(R.string.juego_reglas_1).contains("tu oponente"));
        assertTrue(c.getString(R.string.juego_reglas_3).contains("el oponente sigue jugando"));
    }

    /** En aleman pasarse es "sich \u00fcberkaufen": el infinitivo lleva su pronombre ("ohne dich zu...", "ohne sich zu..."). */
    @Test
    public void enAlemanPasarseLlevaSuPronombre() throws Exception {
        ninguno("de", "ohne zu \u00fcberkaufen");
        Context c = en(app, "de");
        assertTrue(c.getString(R.string.juego_lema).contains("ohne dich zu \u00fcberkaufen"));
        assertTrue(c.getString(R.string.juego_reglas_4).contains("ohne dich zu \u00fcberkaufen"));
        assertTrue(c.getString(R.string.juego_ev_mesa_tu).contains("ohne dich zu \u00fcberkaufen"));
        assertTrue(c.getString(R.string.juego_motivo_mesa_tu).contains("ohne dich zu \u00fcberkaufen"));
        assertTrue(c.getString(R.string.juego_ev_mesa_rival, "Gegner").contains("ohne sich zu \u00fcberkaufen"));
        assertTrue(c.getString(R.string.juego_motivo_mesa_rival, "Gegner").contains("ohne sich zu \u00fcberkaufen"));
    }

    /**
     * Las frases que dicen un numero no llevan pegado un articulo ni un plural que solo valen para algunos: en
     * ingles "a 8" (seria "an 8") y, en los tres idiomas, "1 cartas" (la primera carta de cada ronda, la ultima
     * carta de mano del oponente).
     */
    @Test
    public void lasFrasesConNumeroValenParaCualquierNumero() {
        String[][] mal = {{"en", " a 8", "1 cards", "1 hand cards"}, {"es", "1 cartas"}, {"de", "1 karten", "1 handkarten"}};
        for (String[] caso : mal) {
            Context c = en(app, caso[0]);
            String rival = JuegoRival.nombre(c);
            String robas = c.getString(R.string.juego_ev_robas, 8, 18), roba = c.getString(R.string.juego_ev_roba, rival, 8, 18);
            String zona = c.getString(R.string.juego_a11y_zona, rival, 8, 1, 0), mano = c.getString(R.string.juego_a11y_mano_rival, 1);
            for (String s : new String[]{robas, roba, zona, mano}) {
                String m = s.toLowerCase(new Locale(caso[0]));
                for (int i = 1; i < caso.length; i++) assertFalse(caso[0] + ": \u00ab" + s + "\u00bb", m.contains(caso[i]));
            }
            // Y siguen diciendo lo que tienen que decir
            assertTrue(robas, robas.contains("8") && robas.contains("18"));
            assertTrue(roba, roba.contains("8") && roba.contains("18"));
            assertTrue(zona, zona.contains("8") && zona.contains("1") && zona.contains("0"));
            assertTrue(mano, mano.contains("1"));
        }
    }
}
