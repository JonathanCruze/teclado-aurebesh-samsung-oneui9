package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.os.Bundle;
import android.view.View;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * La tienda (compra por la hoja inferior, saldo a la vista, cada carta a su precio: las que restan a 120 y las dobles
 * a 175; sin saldo no se compra y se dice cuanto falta, y con saldo solo para las baratas se apagan las otras), el editor
 * del mazo (quitar y anadir tocando, contador, guardado solo con diez cartas, aviso al salir con el mazo incompleto,
 * la edicion sobrevive al giro) y el boton escondido de los ajustes (mantener pulsada la version en Ayuda > Acerca
 * de: actua solo con menos de 5 creditos, sin pista visible).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoTiendaMazoTest {

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(9);
        ShadowAlertDialog.reset();
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    private static MainActivity abrir() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    private static AlertDialog dialogo() {
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        return d != null && d.isShowing() ? d : null;
    }

    // ------------------------------------------------------------------ tienda

    @Test
    public void laTiendaVendeNegativasYDoblesConConfirmacion() {
        creditos(305);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        assertEquals(JuegoPantalla.TIENDA, juego.pantalla());
        JuegoTienda t = juego.tienda;
        assertEquals("seis negativas y seis dobles", 12, t.enVenta.size());
        for (int i = 0; i < 12; i++) {
            assertEquals(i < 6 ? JuegoCarta.NEGATIVA : JuegoCarta.DOBLE, t.enVenta.get(i).tipo);
            assertEquals(i % 6 + 1, t.enVenta.get(i).valor);
            assertEquals("sin ninguna, no hay insignia", View.GONE, t.insignias.get(i).getVisibility());
            assertEquals("cada carta, con su precio: las que restan a 120 y las dobles a 175", i < 6 ? "120" : "175", t.precios.get(i).getText().toString());
            assertEquals(String.valueOf(JuegoBanco.precio(t.enVenta.get(i))), t.precios.get(i).getText().toString());
            assertTrue(t.precios.get(i).isEnabled());
            assertFalse("con saldo, las cartas no estan apagadas", t.cartas.get(i).apagada());
        }
        assertEquals("el saldo, a la vista", "305", t.saldo.getText().toString());
        assertTrue("la cabecera dice los dos precios", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_tienda_precio_linea, 120, 175)));
        assertTrue(app.getString(R.string.juego_tienda_precio_linea, 120, 175).contains("120") && app.getString(R.string.juego_tienda_precio_linea, 120, 175).contains("175"));
        assertFalse("con saldo no se invita a jugar", JuegoVistaArnes.visible(t.aJugar));
        float dp = a.getResources().getDisplayMetrics().density;
        for (JuegoCartaView v : t.cartas) {
            assertTrue(v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp));
            assertNotNull(v.getContentDescription());
        }

        // Tocar la carta -3 abre la hoja inferior (no un dialogo): la carta, lo que hace, el precio y lo que queda
        assertFalse(t.hojaAbierta());
        t.cartas.get(2).performClick();
        JuegoVistaArnes.pasar(400);
        assertNull("la compra va por la hoja, no por un dialogo", dialogo());
        assertTrue(t.hojaAbierta());
        assertEquals(JuegoCarta.negativa(3), t.hojaDe());
        assertEquals(JuegoCarta.negativa(3), t.hojaCarta.carta());
        assertEquals("Resta 3", t.hojaTitulo.getText().toString());
        assertEquals(app.getString(R.string.juego_tienda_hace_resta, 3), t.hojaHace.getText().toString());
        assertEquals("120", t.hojaPrecio.getText().toString());
        assertEquals("185", t.hojaQueda.getText().toString());
        assertTrue(JuegoVistaArnes.visible(t.hojaComprar) && JuegoVistaArnes.visible(t.hojaCancelar));
        assertTrue("la hoja va abajo", t.hoja.getBottom() > t.velo.getHeight() * 0.8f && t.hoja.getTop() > t.velo.getHeight() * 0.4f);
        assertTrue(t.hojaComprar.getHeight() >= Math.round(48 * dp) && t.hojaCancelar.getHeight() >= Math.round(48 * dp));
        // Cancelar no compra
        t.hojaCancelar.performClick();
        JuegoVistaArnes.idle();
        assertFalse(t.hojaAbierta());
        assertEquals(305, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.copias(app, JuegoCarta.negativa(3)));
        // Atras cierra la hoja, no la tienda
        t.cartas.get(2).performClick();
        assertTrue(t.hojaAbierta());
        a.onBackPressed();
        assertFalse(t.hojaAbierta());
        assertEquals(JuegoPantalla.TIENDA, juego.pantalla());
        assertEquals(305, JuegoBanco.creditos(app));

        // Comprar: 120 menos, una carta mas, la insignia sube y el aviso de ponerla en el mazo
        t.cartas.get(2).performClick();
        assertTrue(t.hojaAbierta());
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);                     // el saldo baja contando
        assertFalse(t.hojaAbierta());
        assertEquals(185, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.negativa(3)));
        assertEquals("185", t.saldo.getText().toString());
        assertEquals(View.VISIBLE, t.insignias.get(2).getVisibility());
        assertEquals("\u00d71", t.insignias.get(2).getText().toString());
        assertEquals(View.GONE, t.insignias.get(3).getVisibility());
        assertEquals(View.VISIBLE, t.nota.getVisibility());
        assertEquals(app.getString(R.string.juego_tienda_comprada, "\u22123"), t.nota.getText().toString());
        assertEquals(View.VISIBLE, t.irMazo.getVisibility());
        assertEquals("la carta comprada no entra sola en el mazo", JuegoCarta.deFabrica(), JuegoBanco.mazo(app));

        // Ahora una doble, que cuesta 175: ya solo queda para una
        t.cartas.get(9).performClick();                  // ±4
        assertEquals("Doble 4", t.hojaTitulo.getText().toString());
        assertEquals(app.getString(R.string.juego_tienda_hace_doble, 4), t.hojaHace.getText().toString());
        assertEquals("la doble, a su precio", "175", t.hojaPrecio.getText().toString());
        assertEquals("10", t.hojaQueda.getText().toString());
        assertEquals(app.getString(R.string.juego_tienda_hoja_a11y, "Doble 4: suma o resta", 175, 10), t.hojaComprar.getContentDescription().toString());
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(10, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.doble(4)));
        assertEquals("10", t.saldo.getText().toString());
        assertEquals("\u00d71", t.insignias.get(9).getText().toString());
        assertTrue("sin saldo para otra, las cartas se apagan", t.cartas.get(0).apagada());
        // Otra compra igual: la insignia cuenta dos
        creditos(175);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        t = juego.tienda;
        t.cartas.get(9).performClick();
        assertEquals("\u00d71", t.hojaTienes.getText().toString());
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals("\u00d72", t.insignias.get(9).getText().toString());
        assertEquals(2, JuegoBanco.copias(app, JuegoCarta.doble(4)));
        assertEquals(View.VISIBLE, t.irMazo.getVisibility());

        // El acceso a "Mi mazo" lleva al mazo, donde esperan fuera las tres compradas
        assertEquals(app.getString(R.string.juego_tienda_mi_mazo), t.irMazo.getText().toString());
        t.irMazo.performClick();
        assertEquals(JuegoPantalla.MAZO, juego.pantalla());
        assertEquals(3, juego.mazo.vistasFuera.size());
    }

    @Test
    public void sinSaldoNoSeCompraYSeDiceCuantoFalta() {
        MainActivity a = abrir();                        // 100 creditos de fabrica: no llega a 120, y menos a 175
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoTienda t = juego.tienda;
        for (JuegoCartaView v : t.cartas) assertTrue(v.apagada());
        assertEquals("ya de entrada dice cuanto falta", app.getString(R.string.juego_tienda_faltan, 20), t.nota.getText().toString());
        assertEquals(View.VISIBLE, t.nota.getVisibility());
        assertEquals("todas con su precio, apagado", "120", t.precios.get(0).getText().toString());
        assertFalse(t.precios.get(0).isEnabled());
        assertEquals("175", t.precios.get(7).getText().toString());
        assertFalse(t.precios.get(7).isEnabled());
        assertTrue("sin saldo para ninguna, se invita a jugar", JuegoVistaArnes.visible(t.invitacion) && JuegoVistaArnes.visible(t.aJugar));
        t.cartas.get(7).performClick();
        assertNull("sin saldo no hay ni confirmacion", dialogo());
        assertFalse("ni hoja de compra", t.hojaAbierta());
        assertEquals(100, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.compradas(app).isEmpty());
        assertEquals("era una doble: lo que falta para una doble", app.getString(R.string.juego_tienda_faltan_doble, 75), t.nota.getText().toString());
        assertEquals(View.GONE, t.irMazo.getVisibility());
        t.cartas.get(1).performClick();                  // y una que resta: lo que falta para la barata
        assertFalse(t.hojaAbierta());
        assertEquals(app.getString(R.string.juego_tienda_faltan, 20), t.nota.getText().toString());
        assertEquals(100, JuegoBanco.creditos(app));
        // Atras vuelve al vestibulo
        a.onBackPressed();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals(JuegoPaginador.JUEGO, JuegoVistaArnes.paginador(a).pagina());
        // Y el boton de la invitacion tambien lleva a jugar
        juego.mostrar(JuegoPantalla.TIENDA);
        juego.tienda.aJugar.performClick();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertNotNull(juego.jugar);
    }

    /** Lo que pidio el dueno: las dobles a 175 y las que restan a 120. Con 130 creditos alcanza una que resta y no una doble. */
    @Test
    public void conCientoTreintaAlcanzaUnaQueRestaYNoUnaDoble() {
        creditos(130);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertTrue("el vestibulo dice los dos precios", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_tienda_resumen, 120, 175)));
        assertEquals("Cartas que restan a 120 y dobles a 175", app.getString(R.string.juego_tienda_resumen, 120, 175));
        juego.filaTienda.performClick();
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        for (int i = 0; i < 12; i++) {
            boolean doble = i >= 6;
            assertEquals("carta " + i + ": las dobles se apagan y las que restan no", doble, t.cartas.get(i).apagada());
            assertEquals("y su precio, igual", !doble, t.precios.get(i).isEnabled());
            assertEquals(doble ? "175" : "120", t.precios.get(i).getText().toString());
            assertEquals(app.getString(R.string.juego_tienda_carta_a11y, JuegoPantalla.nombre(app, t.enVenta.get(i)), doble ? 175 : 120, 0),
                    t.cartas.get(i).getContentDescription().toString());
        }
        assertEquals("alcanza para alguna: de entrada no hay aviso", View.GONE, t.nota.getVisibility());
        assertFalse("ni invitacion a jugar", JuegoVistaArnes.visible(t.aJugar));

        // Una doble: no se abre la hoja y se dice cuanto falta para ESA carta (175 - 130)
        t.cartas.get(8).performClick();                  // ±3
        JuegoVistaArnes.idle();
        assertFalse(t.hojaAbierta());
        assertEquals(View.VISIBLE, t.nota.getVisibility());
        assertEquals(app.getString(R.string.juego_tienda_faltan_doble, 45), t.nota.getText().toString());
        assertEquals(130, JuegoBanco.creditos(app));
        assertFalse(JuegoBanco.puedeComprar(app, JuegoCarta.doble(3)));
        assertFalse("sigue habiendo cartas que si alcanzan: no se invita a jugar", JuegoVistaArnes.visible(t.aJugar));

        // Una que resta: se compra por 120 y quedan 10
        t.cartas.get(1).performClick();                  // −2
        assertTrue(t.hojaAbierta());
        assertEquals(View.GONE, t.nota.getVisibility());
        assertEquals("120", t.hojaPrecio.getText().toString());
        assertEquals("10", t.hojaQueda.getText().toString());
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(10, JuegoBanco.creditos(app));
        assertEquals("n2", JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
        assertEquals(app.getString(R.string.juego_tienda_comprada, "\u22122"), t.nota.getText().toString());
        for (JuegoCartaView v : t.cartas) assertTrue("con 10 ya no alcanza ninguna", v.apagada());

        // Con 174 falta uno para la doble; con 175 justos, se compra y queda en cero
        creditos(174);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        t = juego.tienda;
        assertTrue(t.cartas.get(8).apagada());
        assertFalse(t.cartas.get(1).apagada());
        t.cartas.get(8).performClick();
        assertFalse(t.hojaAbierta());
        assertEquals(app.getString(R.string.juego_tienda_faltan_doble, 1), t.nota.getText().toString());
        creditos(175);
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        t = juego.tienda;
        for (JuegoCartaView v : t.cartas) assertFalse(v.apagada());
        t.cartas.get(8).performClick();
        assertTrue(t.hojaAbierta());
        assertEquals("175", t.hojaPrecio.getText().toString());
        assertEquals("0", t.hojaQueda.getText().toString());
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1200);
        assertEquals(0, JuegoBanco.creditos(app));
        assertEquals("n2,d3", JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
    }

    /** Las reglas tambien cuentan los dos precios. */
    @Test
    public void lasReglasDicenLosDosPrecios() {
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.filaReglas.performClick();
        JuegoVistaArnes.disponer(a);
        String regla = app.getString(R.string.juego_reglas_6, 120, 175);
        assertTrue(regla, regla.contains("120") && regla.contains("175"));
        assertTrue(JuegoVistaArnes.hayTexto(juego, regla));
    }

    // ------------------------------------------------------------------ mazo

    @Test
    public void elMazoSeEditaTocandoYSoloSeGuardaCompleto() {
        creditos(300);
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(2)));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(4)));
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.filaMazo.performClick();
        JuegoVistaArnes.disponer(a);
        assertEquals(JuegoPantalla.MAZO, juego.pantalla());
        JuegoMazo m = juego.mazo;
        assertEquals(10, m.vistasDentro.size());
        assertEquals(2, m.vistasFuera.size());
        assertEquals(app.getString(R.string.juego_mazo_contador, 10, 10), m.contador.getText().toString());
        float dp = a.getResources().getDisplayMetrics().density;
        for (JuegoCartaView v : m.vistasDentro) {
            assertTrue(v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp));
            assertNotNull(v.getContentDescription());
        }

        // Con el mazo lleno no entra otra: hay que quitar antes
        m.vistasFuera.get(0).performClick();
        assertEquals(10, m.dentro().size());
        assertEquals(app.getString(R.string.juego_mazo_lleno, 10), m.nota.getText().toString());

        // Quitar el +6 (la ultima del mazo): 9/10, se avisa y el mazo guardado no cambia
        assertEquals(JuegoCarta.positiva(6), m.vistasDentro.get(9).carta());
        m.vistasDentro.get(9).performClick();
        assertEquals(9, m.dentro().size());
        assertEquals(9, m.vistasDentro.size());
        assertEquals(3, m.vistasFuera.size());
        assertEquals(app.getString(R.string.juego_mazo_contador, 9, 10), m.contador.getText().toString());
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_mazo_faltan, 1, 1), m.nota.getText().toString());
        assertEquals("incompleto no se guarda", JuegoCarta.deFabrica(), JuegoBanco.mazo(app));

        // Salir con el mazo incompleto: avisa y no deja salir sin mas
        a.onBackPressed();
        AlertDialog d = dialogo();
        assertNotNull("mazo incompleto: sale el aviso", d);
        assertEquals(JuegoPantalla.MAZO, juego.pantalla());
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();   // seguir eligiendo
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.MAZO, juego.pantalla());
        assertEquals(9, juego.mazo.dentro().size());

        // Anadir la -2: 10/10, guardado al momento
        JuegoCartaView menosDos = null;
        for (JuegoCartaView v : m.vistasFuera) if (v.carta() == JuegoCarta.negativa(2)) menosDos = v;
        assertNotNull(menosDos);
        menosDos.performClick();
        assertEquals(10, m.dentro().size());
        assertEquals(app.getString(R.string.juego_mazo_contador, 10, 10), m.contador.getText().toString());
        assertEquals(app.getString(R.string.juego_mazo_guardado), m.nota.getText().toString());
        List<JuegoCarta> guardado = JuegoBanco.mazo(app);
        assertTrue(guardado.contains(JuegoCarta.negativa(2)));
        assertFalse(guardado.contains(JuegoCarta.positiva(6)));
        assertEquals(10, guardado.size());

        // Ahora Atras sale sin preguntar
        ShadowAlertDialog.reset();
        a.onBackPressed();
        assertNull(dialogo());
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());

        // Y la partida siguiente reparte la mano de ese mazo
        juego.jugar.performClick();
        JuegoPartida p = juego.mesa.partida();
        for (int i = 0; i < JuegoPartida.MANO; i++) assertTrue(guardado.contains(p.mano(JuegoPartida.HUMANO, i)));
    }

    @Test
    public void salirConElMazoIncompletoDejaElUltimoCompleto() {
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoMazo m = juego.mazo;
        assertTrue("sin cartas compradas no hay nada fuera", m.vistasFuera.isEmpty());
        assertTrue(JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_mazo_fuera_vacio)));
        m.vistasDentro.get(0).performClick();
        m.vistasDentro.get(0).performClick();
        assertEquals(8, m.dentro().size());
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_mazo_faltan, 2, 2), m.nota.getText().toString());
        // La flecha de la barra hace lo mismo que Atras
        View flecha = null;
        for (View v : JuegoVistaArnes.todas(juego)) {
            if (v.getContentDescription() != null && app.getString(R.string.aj_back).contentEquals(v.getContentDescription())) flecha = v;
        }
        assertNotNull(flecha);
        flecha.performClick();
        AlertDialog d = dialogo();
        assertNotNull(d);
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();   // salir
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals("se queda el ultimo mazo completo", JuegoCarta.deFabrica(), JuegoBanco.mazo(app));
        assertNotNull(juego.jugar);
    }

    @Test
    public void laEdicionDelMazoSobreviveAlGiro() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MAZO);
        juego.mazo.vistasDentro.get(3).performClick();
        List<JuegoCarta> edicion = juego.mazo.dentro();
        assertEquals(9, edicion.size());
        Bundle estado = new Bundle();
        c.saveInstanceState(estado);
        c.pause().stop().destroy();
        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup(estado).get();
        JuegoPantalla otro = JuegoVistaArnes.paginador(b).juego();
        assertEquals(JuegoPantalla.MAZO, otro.pantalla());
        assertEquals(edicion, otro.mazo.dentro());
        assertEquals(1, otro.mazo.vistasFuera.size());
    }

    // ------------------------------------------------------------------ el boton escondido

    /** La linea de la version de Ayuda > Acerca de (el bloque que contiene el texto "Version x.y.z"). */
    private static View lineaVersion(MainActivity a) {
        SettingsTest.openCategory(a, R.string.aj_sec_help, MainActivity.PAGE_HELP);
        String version = a.getString(R.string.about_version, a.getString(R.string.version));
        View texto = JuegoVistaArnes.conTexto(a.getWindow().getDecorView(), version);
        assertNotNull("la linea de la version en Ayuda", texto);
        return (View) texto.getParent();
    }

    @Test
    public void elBotonEscondidoSoloActuaConMenosDeCincoCreditos() {
        MainActivity a = abrir();
        View linea = lineaVersion(a);
        assertTrue(linea.isLongClickable());
        assertFalse("no es un boton a la vista: un toque normal no hace nada", linea.isClickable());

        // Con creditos de sobra: no toca nada y lo dice
        assertTrue(linea.performLongClick());
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_rescate_sobran, 100, 100), ShadowToast.getTextOfLatestToast());
        creditos(5);
        linea.performLongClick();
        assertEquals("con 5 aun se puede apostar: no actua", 5, JuegoBanco.creditos(app));
        assertEquals(app.getResources().getQuantityString(R.plurals.juego_rescate_sobran, 5, 5), ShadowToast.getTextOfLatestToast());

        // Con 4: vuelve a 100
        creditos(4);
        linea.performLongClick();
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(app.getString(R.string.juego_rescate_hecho, 100), ShadowToast.getTextOfLatestToast());
        // Y otra vez seguida ya no hace nada
        linea.performLongClick();
        assertEquals(100, JuegoBanco.creditos(app));

        // Con 0 tambien, y el vestibulo lo ve al volver al juego
        creditos(0);
        linea.performLongClick();
        assertEquals(100, JuegoBanco.creditos(app));
        a.closePage(false);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertEquals("100", juego.saldo.getText().toString());
        assertNotNull(juego.jugar);
    }

    @Test
    public void elBotonEscondidoNoActuaConUnaApuestaEnJuegoNiDejaPista() {
        // Todo apostado: saldo 0 pero con una partida en juego
        assertNotNull(JuegoBanco.empezar(app, 100, new Random(1)));
        assertEquals(0, JuegoBanco.creditos(app));
        MainActivity a = abrir();
        View linea = lineaVersion(a);
        linea.performLongClick();
        assertEquals("con la apuesta en juego no rellena (si no, se cobraria dos veces)", 0, JuegoBanco.creditos(app));
        assertEquals(app.getString(R.string.juego_rescate_partida), ShadowToast.getTextOfLatestToast());

        // Sin pista visible en la pagina de Ayuda: nada habla del juego ni de creditos
        String nombre = a.getString(R.string.juego_nombre).toLowerCase();
        for (View v : JuegoVistaArnes.todas(a.findViewById(android.R.id.content))) {
            if (!(v instanceof android.widget.TextView) || !JuegoVistaArnes.visible(v)) continue;
            String s = ((android.widget.TextView) v).getText().toString().toLowerCase();
            assertFalse(s, s.contains("crédito") || s.contains(nombre));
        }
        assertNull("ni la linea lleva descripcion propia", linea.getContentDescription());
    }

    @Test
    public void trasQuedarseSinCreditosElVestibuloVuelveAOfrecerJugarAlRescatar() {
        creditos(2);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertNull(juego.jugar);
        assertNotNull(juego.pista);
        // A los ajustes, a la Ayuda, toque largo en la version, y de vuelta al juego
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        a.onBackPressed();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPaginador.PRINCIPAL, pg.pagina());
        lineaVersion(a).performLongClick();
        a.closePage(false);
        pg.marcador().performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals("100", juego.saldo.getText().toString());
        assertNotNull(juego.jugar);
        assertNull(juego.pista);
    }
}
