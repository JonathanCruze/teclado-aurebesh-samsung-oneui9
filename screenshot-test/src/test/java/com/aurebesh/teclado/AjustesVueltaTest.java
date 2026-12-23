package com.aurebesh.teclado;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Navegacion y vuelta: la lupa (de una pagina y de la barra fina), Atras despues de ella, y lo que tiene que
 * sobrevivir cuando la pantalla se rehace (girar, plegar el Fold, cambiar de tema): la pila de vuelta, lo desplegado
 * en Ayuda y ningun desplazamiento viejo.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AjustesVueltaTest {
    private static final int W = 1233, H = 2742;

    @Before
    public void setUp() { AjustesApoyo.limpio(true); }

    /** Rehace la actividad como lo hace Android al girar, plegar o cambiar de tema: guarda el estado y crea otra con el. */
    private MainActivity rehacer(MainActivity a) {
        Bundle state = new Bundle();
        a.onSaveInstanceState(state);
        MainActivity b = Robolectric.buildActivity(MainActivity.class, new Intent(AjustesApoyo.app(), MainActivity.class))
                .create(state).start().resume().visible().get();
        AjustesApoyo.layout(b, W, H);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(b, W, H);
        return b;
    }

    /**
     * Ayuda › "Alfabeto Aurebesh" abre Aprender Aurebesh y Atras vuelve a Ayuda. Si en medio se gira el telefono, se
     * pliega el Fold o cambia el tema (la actividad se rehace), Atras debe seguir volviendo a Ayuda. (onCreate reponia
     * la pila y, acto seguido, openPage() la vaciaba.)
     */
    @Test
    public void laPilaDeVueltaSobreviveAlGiro() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_HELP, W, H);
        a.goTo(MainActivity.PAGE_LEARN, "alphabet_title");            // lo que hace la fila "Alfabeto Aurebesh" de Ayuda
        AjustesApoyo.reposo();
        assertEquals(MainActivity.PAGE_LEARN, a.openPageKey());
        MainActivity b = rehacer(a);
        assertEquals("la pagina abierta se conserva", MainActivity.PAGE_LEARN, b.openPageKey());
        if (b.isPanelOpen()) b.onBackPressed();
        b.onBackPressed();
        assertEquals("tras girar, Atras debe volver a Ayuda (de donde se vino por el enlace), no a la principal",
                MainActivity.PAGE_HELP, b.openPageKey());
    }

    /**
     * La lupa de una pagina lleva a la principal con el buscador listo. Si no era eso lo que se queria, Atras debe
     * devolver a la pagina donde se estaba y al mismo punto (antes la pagina se perdia y Atras cerraba la app).
     */
    @Test
    public void atrasTrasLaLupaDeUnaPaginaVuelveALaPagina() {
        MainActivity a = AjustesApoyo.crear(null, W, H);
        a.goTo(MainActivity.PAGE_TOUCH, "opt_sound");                // como el acceso rapido "Sonido y vibracion"
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertEquals(MainActivity.PAGE_TOUCH, a.openPageKey());
        ScrollView page = AjustesApoyo.pagina(a);
        page.scrollTo(0, 600);
        AjustesApoyo.idle();
        View lupa = (View) AjustesApoyo.campo(a, "pageSearch");
        assertTrue(lupa.isShown());
        lupa.performClick();
        AjustesApoyo.idle();
        assertNull("la lupa lleva a la principal", a.openPageKey());
        a.onBackPressed();                                           // (el teclado del sistema lo cierra Android antes de llegar aqui)
        assertFalse("Atras tras tocar la lupa de una pagina no debe cerrar la app", a.isFinishing());
        assertEquals("Atras devuelve a la pagina desde la que se toco la lupa", MainActivity.PAGE_TOUCH, a.openPageKey());
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertEquals("y al punto donde se estaba", 600, AjustesApoyo.pagina(a).getScrollY());
        assertFalse("el buscador suelta el foco", AjustesApoyo.buscador(a).hasFocus());
        a.onBackPressed();
        assertNull("el siguiente Atras ya va a la principal", a.openPageKey());
        assertFalse(a.isFinishing());
    }

    /**
     * Tras la lupa de una pagina: con algo escrito, el primer Atras borra la busqueda y el segundo vuelve a la pagina;
     * la marca sobrevive al giro; y elegir otra pagina la descarta (Atras desde ella va a la principal y, desde la
     * principal, sale).
     */
    @Test
    public void laPaginaDeLaLupaSeRecuerdaHastaQueSeEligeOtra() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_HELP, W, H);
        a.goTo(MainActivity.PAGE_LEARN, "alphabet_title");            // Ayuda › Alfabeto: Aprender, con Ayuda en la pila
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        ((View) AjustesApoyo.campo(a, "pageSearch")).performClick();
        AjustesApoyo.idle();
        assertNull(a.openPageKey());
        AjustesApoyo.buscador(a).setText("vibra");
        AjustesApoyo.idle();
        MainActivity b = rehacer(a);                                   // se gira con la busqueda puesta
        assertNull(b.openPageKey());
        b.onBackPressed();
        assertEquals("el primer Atras borra la busqueda", "", AjustesApoyo.buscador(b).getText().toString());
        assertNull(b.openPageKey());
        b.onBackPressed();
        assertEquals("el segundo vuelve a la pagina de la lupa", MainActivity.PAGE_LEARN, b.openPageKey());
        b.onBackPressed();
        assertEquals("que conserva su propia pila", MainActivity.PAGE_HELP, b.openPageKey());
        // Lupa y, en vez de volver, se abre otra pagina desde la principal: la marca se descarta
        ((View) AjustesApoyo.campo(b, "pageSearch")).performClick();
        AjustesApoyo.idle();
        b.goTo(MainActivity.PAGE_TOUCH, "opt_sound");
        AjustesApoyo.reposo();
        assertEquals(MainActivity.PAGE_TOUCH, b.openPageKey());
        b.onBackPressed();
        assertNull(b.openPageKey());
        b.onBackPressed();
        assertTrue("sin marca, Atras en la principal sale de la app", b.isFinishing());
    }

    /** Null si la caja del buscador se ve sin la barra fina de la principal encima; si no, que la tapa. */
    private static String tapado(MainActivity a) {
        View box = (View) AjustesApoyo.campo(a, "searchBox");
        View bar = (View) AjustesApoyo.campo(a, "homeBar");
        int top = AjustesApoyo.arriba(box), bottom = top + box.getHeight();
        if (bar.getVisibility() == View.VISIBLE && bar.getAlpha() > 0.5f) {
            int barBottom = AjustesApoyo.arriba(bar) + bar.getHeight();
            if (top < barBottom) return "el buscador queda de " + top + " a " + bottom + " px y la barra fina, opaca, tapa hasta " + barBottom + " px";
        }
        return null;
    }

    /**
     * La lupa (la de cada pagina y la de la barra fina de la principal) lleva al buscador y le da el foco: tiene que
     * quedar a la vista. (Se dejaba a 12 px del borde de arriba, justo bajo la barra fina, que con ese desplazamiento
     * ya esta a la vista y es opaca: el campo con el cursor quedaba tapado.) Tambien sin el teclado elegido, cuando
     * el buscador va debajo de la puesta en marcha.
     */
    @Test
    public void laLupaDejaElBuscadorALaVista() {
        java.util.List<String> fallos = new java.util.ArrayList<>();
        // 1) la lupa de una pagina, entrando como se entra: principal -> acceso rapido -> lupa
        MainActivity a = AjustesApoyo.crear(null, W, H);
        a.goTo(MainActivity.PAGE_TOUCH, "opt_sound");
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        ((View) AjustesApoyo.campo(a, "pageSearch")).performClick();
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertTrue("la lupa da el foco al buscador", AjustesApoyo.buscador(a).hasFocus());
        AjustesApoyo.guardar(AjustesApoyo.dibujar(a, W, H), "lupa_de_pagina.png");
        String t = tapado(a);
        if (t != null) fallos.add("lupa de una pagina: " + t);
        a.finish();
        // 2) la lupa de la barra fina, con la principal desplazada
        AjustesApoyo.limpio(true);
        a = AjustesApoyo.crear(null, W, H);
        AjustesApoyo.principal(a).scrollTo(0, 900);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        View bar = (View) AjustesApoyo.campo(a, "homeBar");
        assertEquals("con la principal desplazada sale la barra fina", View.VISIBLE, bar.getVisibility());
        for (View v : AjustesApoyo.todas(bar)) if (v.hasOnClickListeners()) v.performClick();
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertTrue(AjustesApoyo.buscador(a).hasFocus());
        AjustesApoyo.guardar(AjustesApoyo.dibujar(a, W, H), "lupa_de_barra.png");
        t = tapado(a);
        if (t != null) fallos.add("lupa de la barra fina: " + t);
        a.finish();
        // 3) sin el teclado elegido el buscador va bajo los pasos: la lupa lo deja debajo de la barra fina, no detras
        AjustesApoyo.limpio(false);
        a = AjustesApoyo.crear(null, W, H);
        AjustesApoyo.principal(a).scrollTo(0, 4000);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        a.focusSearch();
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        AjustesApoyo.guardar(AjustesApoyo.dibujar(a, W, H), "lupa_sin_teclado_elegido.png");
        t = tapado(a);
        if (t != null) fallos.add("sin el teclado elegido: " + t);
        View caja = (View) AjustesApoyo.campo(a, "searchBox");
        int arriba = AjustesApoyo.arriba(caja);
        if (arriba < 0 || arriba + caja.getHeight() > H / 2) fallos.add("sin el teclado elegido: el buscador queda en " + arriba + " px, fuera de la mitad de arriba");
        assertTrue(String.join("\n", fallos), fallos.isEmpty());
    }

    /**
     * Una pregunta de Ayuda desplegada (o los trucos desplegados) y leida a medias: al girar o plegar el telefono la
     * respuesta debe seguir a la vista (se plegaba sola y, con los trucos, se perdia ademas el sitio).
     */
    @Test
    public void laPreguntaDesplegadaYLosTrucosSobrevivenAlGiro() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_HELP, W, H);
        String pregunta = a.getString(R.string.faq_remove_q), respuesta = a.getString(R.string.faq_remove_a);
        View head = AjustesApoyo.descrita(a, pregunta + ". " + a.getString(R.string.nav_faq_open));
        assertNotNull("la pregunta esta plegada", head);
        head.performClick();
        AjustesApoyo.layout(a, W, H);
        assertNotNull("al tocarla se ve la respuesta", AjustesApoyo.texto(a, respuesta));
        // y los trucos, desplegados y con el ultimo arriba
        MainActivity.Row truco = a.findRow(MainActivity.PAGE_HELP, "aj_gesture_hide");
        a.showRow(truco);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(a, W, H);
        assertTrue("el buscador despliega los trucos", truco.view.isShown());

        MainActivity b = rehacer(a);
        assertEquals(MainActivity.PAGE_HELP, b.openPageKey());
        assertNotNull("tras girar, la respuesta que se estaba leyendo sigue desplegada", AjustesApoyo.texto(b, respuesta));
        assertTrue("tras girar, los trucos siguen desplegados", b.findRow(MainActivity.PAGE_HELP, "aj_gesture_hide").view.isShown());
    }

    /**
     * El engrane del teclado ("ai") con la app ya abierta abre Asistente de IA por arriba. Si antes se visito otra
     * pagina desplazada, se volvio a la principal y la pantalla se rehizo (giro, tema), el desplazamiento viejo no
     * debe aplicarse a la pagina que abre el engrane.
     */
    @Test
    public void elEngraneAbreLaPaginaPorArribaAunqueQuedeUnDesplazamientoViejo() {
        MainActivity a = AjustesApoyo.crear(MainActivity.PAGE_HELP, W, H);
        a.setPanelOpen(false);
        AjustesApoyo.layout(a, W, H);
        ScrollView page = AjustesApoyo.pagina(a);
        page.scrollTo(0, 500);
        AjustesApoyo.idle();
        assertEquals(500, page.getScrollY());
        a.onBackPressed();
        assertNull(a.openPageKey());
        MainActivity b = rehacer(a);                                   // en la principal
        assertNull(b.openPageKey());
        Intent i = new Intent(AjustesApoyo.app(), MainActivity.class);
        i.putExtra("section", "ai");
        b.onNewIntent(i);
        AjustesApoyo.layout(b, W, H);
        AjustesApoyo.reposo();
        AjustesApoyo.layout(b, W, H);
        assertEquals(MainActivity.PAGE_AI, b.openPageKey());
        assertEquals("la pagina que abre el engrane empieza arriba", 0, AjustesApoyo.pagina(b).getScrollY());
    }
}
