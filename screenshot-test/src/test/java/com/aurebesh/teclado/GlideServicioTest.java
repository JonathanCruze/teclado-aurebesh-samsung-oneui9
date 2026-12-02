package com.aurebesh.teclado;

import android.text.InputType;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** El deslizado en el servicio: la palabra anterior que le da a la vista como contexto y la caja de los nombres propios. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class GlideServicioTest extends ArnesServicio {

    private String contexto() throws Exception {
        AurebeshKeyboardView.GlideContext c = (AurebeshKeyboardView.GlideContext) field(view(), AurebeshKeyboardView.class, "glideContext");
        return c.previousWord();
    }

    @Test
    public void elServicioDaLaPalabraAnterior() throws Exception {
        newField();
        assertEquals("campo vacio: inicio de frase", "<s>", contexto());
        more("muchas ");
        assertEquals("muchas", contexto());
        glide("gracias");
        assertTrue(text.toString(), text.toString().toLowerCase(java.util.Locale.ROOT).endsWith("muchas gracias "));
        assertEquals("gracias", contexto());
        more("por");
        assertEquals("la palabra a medio teclear tambien cuenta: se cierra al deslizar", "por", contexto());
        newField();
        more("hola. ");
        assertEquals("tras un punto empieza otra frase", "<s>", contexto());
        // en una direccion web no hay contexto
        newField(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, 0, "");
        assertNull(contexto());
    }

    @Test
    public void elegirOtraPalabraDeLaCintaSeRecuerda() throws Exception {
        newField();
        Bigrams.forget(app);
        Bigrams b = Bigrams.get(app, "es");
        assertEquals("la tabla no trae esta pareja", 0.0, b.bonus("mi", "tianguis"), 0.0);
        more("voy a mi ");
        glide("tienes", "tianguis", "tangos");
        assertTrue(text.toString(), text.toString().endsWith("mi tienes "));
        chip("tianguis");
        assertTrue(text.toString(), text.toString().endsWith("mi tianguis "));
        assertTrue("la pareja elegida a mano cuenta como aprendida", b.bonus("mi", "tianguis") >= 2.0);
        assertEquals("la que se descarto no se aprende", 0.0, b.bonus("mi", "tangos"), 0.0);
        assertEquals("y sale la primera entre las que siguen a esa palabra", "tianguis", b.next("mi", 3).get(0));
        Bigrams.forget(app);
    }

    @Test
    public void enIncognitoLaEleccionNoSeGuarda() throws Exception {
        newField(NORMAL, android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, "");
        Bigrams.forget(app);
        Bigrams b = Bigrams.get(app, "es");
        more("voy a su ");
        glide("tienes", "tianguis");
        chip("tianguis");
        assertTrue(text.toString(), text.toString().endsWith("su tianguis "));
        assertEquals(0.0, b.bonus("su", "tianguis"), 0.0);
    }

    @Test
    public void elNombrePropioDeslizadoSaleConSuCaja() throws Exception {
        newField();
        more("voy a ");
        glide("guadalajara");
        assertTrue(text.toString(), text.toString().endsWith("Guadalajara "));
        glide("querétaro");
        assertTrue(text.toString(), text.toString().endsWith("Guadalajara Querétaro "));
    }
}
