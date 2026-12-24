package com.aurebesh.teclado;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * El aspecto del juego: el cristal da contraste en los ocho temas (4,5:1 el texto, 3:1 los controles); el azul es de
 * las cartas que suman y el rojo de las que restan, en todos los temas, y el signo va siempre escrito; los numeros
 * sueltos se pintan con las cifras Aurebesh y la cifra normal de ayuda sigue al ajuste del teclado; la mesa no tiene
 * linea de estado y si un contador por jugador con una rejilla de 3 x 3 huecos; todo lo pulsable mide 48 dp y
 * tiene nombre; y con las animaciones del sistema apagadas nada se mueve.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoAspectoTest {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private Application app;
    private org.robolectric.android.controller.ActivityController<MainActivity> abierta;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(5);
    }

    @After
    public void tearDown() throws Exception {
        cerrar();
        JuegoPantalla.azarFijo = null;
        escalaDeAnimacion(1f);
    }

    private MainActivity abrir(String tema, String ayuda) {
        cerrar();
        Prefs.get(app).edit().putString(Prefs.THEME, tema).putString(Prefs.HINT_MODE, ayuda).apply();
        abierta = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.disponer(abierta.get());
        return abierta.get();
    }

    private void cerrar() {
        if (abierta != null) abierta.pause().stop().destroy();
        abierta = null;
    }

    private static void escalaDeAnimacion(float escala) throws Exception {
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, escala);
    }

    /** Mano +3, -2, ±4, +5; el jugador roba 7, 4, 6 y el rival 9, 8. */
    private JuegoMesa mesa(MainActivity a) {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        juego.mostrar(JuegoPantalla.MESA);
        JuegoVistaArnes.disponer(a);
        JuegoVistaArnes.hastaJugador(juego.mesa);
        return juego.mesa;
    }

    // ------------------------------------------------------------------ contraste

    private static double minimo(int texto, int capa, int[] superficies) {
        double min = 21;
        for (int s : superficies) min = Math.min(min, AppPalette.contrast(texto, JuegoCristal.sobre(capa, s)));
        return min;
    }

    @Test
    public void elCristalDaContrasteEnLosOchoTemas() {
        assertEquals(8, Themes.ALL.length);
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), 2.625f);
            String t = tema.id + ": ";
            int n = k.superficies.length / 6;
            // Lo que hay debajo de los textos: el fondo y sus manchas, con y sin panel (y la hoja y el panel con el turno)
            List<Integer> fondos = new ArrayList<>(), paneles = new ArrayList<>(), cartas = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                fondos.add(k.superficies[i * 6]);
                paneles.add(k.superficies[i * 6 + 1]);
                paneles.add(k.superficies[i * 6 + 4]);
                paneles.add(k.superficies[i * 6 + 5]);
                cartas.add(k.superficies[i * 6 + 2]);
                cartas.add(k.superficies[i * 6 + 3]);
            }
            List<Integer> bajoTexto = new ArrayList<>(fondos);
            bajoTexto.addAll(paneles);
            for (int s : bajoTexto) {
                assertTrue(t + "texto principal " + AppPalette.contrast(k.tinta, s), AppPalette.contrast(k.tinta, s) >= 4.5);
                assertTrue(t + "texto secundario " + AppPalette.contrast(k.tenue, s), AppPalette.contrast(k.tenue, s) >= 4.5);
                assertTrue(t + "acento como texto " + AppPalette.contrast(k.acento, s), AppPalette.contrast(k.acento, s) >= 4.5);
                assertTrue(t + "aviso como texto " + AppPalette.contrast(k.mal, s), AppPalette.contrast(k.mal, s) >= 4.5);
                assertTrue(t + "anillo y marcas " + AppPalette.contrast(k.acentoTrazo, s), AppPalette.contrast(k.acentoTrazo, s) >= 3.0);
            }
            // La cifra de las cartas neutras (y su letra de ayuda) sobre el cristal de la carta
            for (int s : cartas) {
                assertTrue(t + "cifra de carta neutra " + AppPalette.contrast(k.tintaCarta(JuegoCristal.NEUTRA), s),
                        AppPalette.contrast(k.tintaCarta(JuegoCristal.NEUTRA), s) >= 4.5);
                if (!k.contraste) assertTrue(t + "letra de ayuda", AppPalette.contrast(k.tenue, s) >= 4.5);
            }
            // El blanco sobre las cartas azules y rojas y lo escrito en el boton principal, pongan donde se pongan
            int[] bajoColor = new int[bajoTexto.size()];
            for (int i = 0; i < bajoColor.length; i++) bajoColor[i] = bajoTexto.get(i);
            assertTrue(t + "sobre azul " + minimo(k.sobreTinte, k.azul, bajoColor), minimo(k.sobreTinte, k.azul, bajoColor) >= 4.5);
            assertTrue(t + "sobre rojo " + minimo(k.sobreTinte, k.rojo, bajoColor), minimo(k.sobreTinte, k.rojo, bajoColor) >= 4.5);
            assertTrue(t + "sobre el boton principal " + minimo(k.sobreRelleno, k.relleno, bajoColor), minimo(k.sobreRelleno, k.relleno, bajoColor) >= 4.5);
            // Controles: las cartas de mano (azules y rojas) y el boton principal se recortan 3:1 de la pagina
            for (int s : fondos) {
                assertTrue(t + "carta azul sobre la pagina " + AppPalette.contrast(JuegoCristal.sobre(k.azul, s), s), AppPalette.contrast(JuegoCristal.sobre(k.azul, s), s) >= 3.0);
                assertTrue(t + "carta roja sobre la pagina " + AppPalette.contrast(JuegoCristal.sobre(k.rojo, s), s), AppPalette.contrast(JuegoCristal.sobre(k.rojo, s), s) >= 3.0);
            }
            // El boton principal y la ficha elegida: o su relleno se recorta 3:1 de la pagina y de los paneles, o lo
            // acompana un anillo que si (y el anillo sale del acento, no es otro color)
            for (int s : bajoTexto) {
                double relleno = AppPalette.contrast(JuegoCristal.sobre(k.relleno, s), s);
                assertTrue(t + "relleno de acento " + relleno, relleno >= 3.0 || (k.rellenoAnillo != 0 && AppPalette.contrast(k.rellenoAnillo, s) >= 3.0));
            }
            assertEquals(t + "el boton principal lleva el acento del tema, sin cambiarle el color", tema.accent & 0xFFFFFF, k.relleno & 0xFFFFFF);
            // Alto contraste: superficies opacas y canto marcado
            if (k.contraste) {
                assertEquals(0xFF, k.panel >>> 24);
                assertEquals(0xFF, k.cartaNeutra >>> 24);
                assertEquals(0xFF, k.azul >>> 24);
                assertTrue(k.cantoPx >= 2 * 2.625f - 0.01f);
                assertTrue(AppPalette.contrast(k.cantoArriba, JuegoCristal.sobre(k.panel, k.fondo)) >= 7);
                assertEquals("sin manchas", 0, k.manchas[0] >>> 24);
            } else {
                assertTrue(t + "el cristal es translucido", (k.panel >>> 24) < 0xFF && (k.cartaNeutra >>> 24) < 0xFF);
                assertTrue(t + "mas denso en claro que en oscuro", k.oscuro ? (k.panel >>> 24) < 0x40 : (k.panel >>> 24) > 0x70);
                assertTrue(t + "el fondo lleva manchas del tema", (k.manchas[0] >>> 24) > 0 && (k.manchas[0] & 0xFFFFFF) == (tema.accent & 0xFFFFFF));
                assertTrue(t + "canto mas claro arriba que abajo",
                        AppPalette.luminance(JuegoCristal.sobre(k.cantoArriba, k.fondo)) > AppPalette.luminance(JuegoCristal.sobre(k.cantoAbajo, k.fondo)));
            }
        }
    }

    // ------------------------------------------------------------------ azul suma, rojo resta, signo escrito

    private static boolean esAzul(int c) {
        return Color.blue(c) > Color.red(c) + 60 && Color.blue(c) > Color.green(c) + 30;
    }

    private static boolean esRojo(int c) {
        return Color.red(c) > Color.blue(c) + 60 && Color.red(c) > Color.green(c) + 60;
    }

    /** Pinta la carta en un mapa de bits de 200 x 280 sobre el fondo del tema. */
    private static Bitmap pintada(JuegoCristal k, int tipo, String signo, String cifras, boolean ayuda) {
        Bitmap b = Bitmap.createBitmap(200, 280, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(k.fondo);
        k.carta(cv, new RectF(10, 10, 190, 270), tipo, signo, cifras, ayuda);
        return b;
    }

    private static int distintos(Bitmap a, Bitmap b, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n;
    }

    @Test
    public void azulLasQueSumanYRojoLasQueRestanEnTodosLosTemas() {
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), 2.625f);
            String t = tema.id + ": ";
            assertTrue(t + "azul " + Integer.toHexString(k.azul), esAzul(k.azul));
            assertTrue(t + "rojo " + Integer.toHexString(k.rojo), esRojo(k.rojo));
            assertEquals(k.azul, k.capaCarta(JuegoCarta.POSITIVA, true));
            assertEquals(k.rojo, k.capaCarta(JuegoCarta.NEGATIVA, false));
            assertEquals(k.cartaNeutra, k.capaCarta(JuegoCristal.NEUTRA, true));
            // Pintadas: la que suma, azul; la que resta, roja; la doble, mitad y mitad en diagonal; la del mazo principal, ni lo uno ni lo otro
            Bitmap mas = pintada(k, JuegoCarta.POSITIVA, "+", "3", false);
            Bitmap menos = pintada(k, JuegoCarta.NEGATIVA, "\u2212", "2", false);
            Bitmap doble = pintada(k, JuegoCarta.DOBLE, "\u00b1", "4", false);
            Bitmap neutra = pintada(k, JuegoCristal.NEUTRA, "", "7", false);
            int[][] puntos = {{40, 60}, {160, 60}, {40, 230}, {160, 230}};      // las cuatro esquinas, lejos del rotulo
            for (int[] p : puntos) {
                assertTrue(t + "la carta que suma es azul", esAzul(mas.getPixel(p[0], p[1])));
                assertTrue(t + "la carta que resta es roja", esRojo(menos.getPixel(p[0], p[1])));
                assertFalse(t + "la del mazo principal no lleva color", esAzul(neutra.getPixel(p[0], p[1])) || esRojo(neutra.getPixel(p[0], p[1])));
            }
            assertTrue(t + "doble: arriba a la izquierda, azul", esAzul(doble.getPixel(40, 60)));
            assertTrue(t + "doble: abajo a la derecha, roja", esRojo(doble.getPixel(160, 230)));
        }
        // Y en dos temas bien distintos (uno claro y uno oscuro y rojo de por si) el azul y el rojo no son los mismos: cada tema tine los suyos
        JuegoCristal claro = new JuegoCristal(new AppPalette(Themes.ESTELAR), 2.625f), sith = new JuegoCristal(new AppPalette(Themes.SITH), 2.625f);
        assertTrue(claro.azul != sith.azul && claro.rojo != sith.rojo);
        assertTrue(esAzul(claro.azul) && esAzul(sith.azul) && esRojo(claro.rojo) && esRojo(sith.rojo));
    }

    @Test
    public void elSignoVaSiempreEscritoYElColorNoEsLaUnicaPista() {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), 2.625f);
        // Con el mismo color, el signo cambia el dibujo: + y − se distinguen sin mirar el color
        Bitmap sinSigno = pintada(k, JuegoCarta.POSITIVA, "", "3", false);
        Bitmap conMas = pintada(k, JuegoCarta.POSITIVA, "+", "3", false);
        Bitmap conMenos = pintada(k, JuegoCarta.POSITIVA, "\u2212", "3", false);
        Bitmap conDoble = pintada(k, JuegoCarta.POSITIVA, "\u00b1", "3", false);
        assertTrue("el + se pinta", distintos(sinSigno, conMas, 0, 0, 200, 280) > 200);
        assertTrue("el − se pinta", distintos(sinSigno, conMenos, 0, 0, 200, 280) > 100);
        assertTrue("+ y − no son el mismo dibujo", distintos(conMas, conMenos, 0, 0, 200, 280) > 100);
        assertTrue("± tampoco", distintos(conMas, conDoble, 0, 0, 200, 280) > 100 && distintos(conMenos, conDoble, 0, 0, 200, 280) > 100);
        // Las vistas de carta llevan siempre su signo, y las de la mesa que salieron de una mano, tambien
        MainActivity a = abrir(Themes.NOCHE.id, "on");
        JuegoMesa mesa = mesa(a);
        assertEquals("+3", mesa.cartas[0].rotulo());
        assertEquals("\u22122", mesa.cartas[1].rotulo());
        assertEquals("\u00b14", mesa.cartas[2].rotulo());
        assertEquals(JuegoCarta.POSITIVA, mesa.cartas[0].tipoPintado());
        assertEquals(JuegoCarta.NEGATIVA, mesa.cartas[1].tipoPintado());
        assertEquals(JuegoCarta.DOBLE, mesa.cartas[2].tipoPintado());
        assertEquals("", JuegoUi.signoMesa(7, null));
        assertEquals("+", JuegoUi.signoMesa(4, JuegoCarta.doble(4)));
        assertEquals("\u2212", JuegoUi.signoMesa(-4, JuegoCarta.doble(4)));
        assertEquals("una doble jugada restando se ve roja", JuegoCarta.NEGATIVA, JuegoUi.tipoMesa(-4, JuegoCarta.doble(4)));
        assertEquals("y sumando, azul", JuegoCarta.POSITIVA, JuegoUi.tipoMesa(4, JuegoCarta.doble(4)));
        assertEquals(JuegoUi.PRINCIPAL, JuegoUi.tipoMesa(7, null));
        // Descripciones para lectores de pantalla, con numeros normales
        assertEquals("Suma 3", mesa.cartas[0].getContentDescription().toString());
        assertEquals("Resta 2", mesa.cartas[1].getContentDescription().toString());
        assertEquals("Doble 4: suma o resta", mesa.cartas[2].getContentDescription().toString());
        assertEquals("Carta 7", app.getString(R.string.juego_a11y_carta_n, 7));
    }

    // ------------------------------------------------------------------ cifras Aurebesh y letra de ayuda

    /** Lienzo que apunta lo que se le pide pintar: los textos (letra normal) y cuantas formas (los glifos Aurebesh lo son). */
    private static final class Espia extends Canvas {
        final List<String> textos = new ArrayList<>();
        int formas;

        Espia(Bitmap b) { super(b); }

        @Override public void drawText(String text, float x, float y, Paint paint) {
            textos.add(text);
            super.drawText(text, x, y, paint);
        }

        @Override public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) {
            textos.add(text.subSequence(start, end).toString());
            super.drawText(text, start, end, x, y, paint);
        }

        @Override public void drawText(String text, int start, int end, float x, float y, Paint paint) {
            textos.add(text.substring(start, end));
            super.drawText(text, start, end, x, y, paint);
        }

        @Override public void drawText(char[] text, int index, int count, float x, float y, Paint paint) {
            textos.add(new String(text, index, count));
            super.drawText(text, index, count, x, y, paint);
        }

        @Override public void drawPath(Path path, Paint paint) {
            formas++;
            super.drawPath(path, paint);
        }

        /** Los textos pintados que son solo un numero (cifras normales). */
        List<String> numeros() {
            List<String> out = new ArrayList<>();
            for (String s : textos) if (s.matches("[0-9]+")) out.add(s);
            return out;
        }
    }

    private static Espia espiar(View v) {
        Espia e = new Espia(Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()), Bitmap.Config.ARGB_8888));
        // Un panel (o una carta de mano) con el liquido en marcha pinta su contenido desde una copia guardada (un
        // mapa de bits): para ver con que se pinta de verdad, se mira con el liquido parado, que es cuando pinta directamente
        boolean iba = v instanceof JuegoTablero && ((JuegoTablero) v).moviendo();
        boolean ibaCarta = v instanceof JuegoCartaView && ((JuegoCartaView) v).moviendo();
        if (iba) ((JuegoTablero) v).mover(false);
        if (ibaCarta) ((JuegoCartaView) v).mover(false);
        v.draw(e);
        if (iba) ((JuegoTablero) v).mover(true);
        if (ibaCarta) ((JuegoCartaView) v).mover(true);
        return e;
    }

    /** Ningun texto normal a la vista es un numero suelto: esos van siempre en una {@link JuegoCifra}. */
    private static void sinNumerosSueltosEnLetraNormal(View raiz) {
        for (View v : JuegoVistaArnes.todas(raiz)) {
            if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v)) continue;
            String s = ((TextView) v).getText().toString().trim();
            assertFalse("numero suelto en letra normal: \"" + s + "\"", s.matches("[0-9+\\-\u2212\u00b1\u00d7x/ ]+") && s.matches(".*[0-9].*"));
        }
    }

    @Test
    public void unaCifraSePintaConLosGlifosAurebeshDeLaApp() {
        MainActivity a = abrir(Themes.ESTELAR.id, "off");
        JuegoUi ui = JuegoVistaArnes.alJuego(a).ui;
        // El numero se mide con las medidas del glifo y se pinta como forma (el glifo), no como texto
        float alto = 77f;
        assertEquals(Glyphs.width("7") * 10f, ui.k.anchoNumero("7", alto), 0.01f);
        assertEquals((Glyphs.advance("1") - Glyphs.lsb("1") + Glyphs.lsb("0") + Glyphs.width("0")) * 10f, ui.k.anchoNumero("10", alto), 0.01f);
        Bitmap b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Espia e = new Espia(b);
        ui.k.numero(e, "7", 10f, 60f, alto, 0xFF000000);
        assertTrue(e.textos.isEmpty());
        assertEquals(1, e.formas);
        // Y es exactamente el glifo de la fila de numeros del teclado
        Bitmap ref = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        Glyphs.draw(new Canvas(ref), "7", 10f, 60f - alto / 2f - 23f, 100f, p);
        assertEquals(0, distintos(b, ref, 0, 0, 120, 120));
        int tinta = 0;
        for (int y = 0; y < 120; y++) for (int x = 0; x < 120; x++) if (Color.alpha(b.getPixel(x, y)) > 128) tinta++;
        assertTrue("hay glifo", tinta > 300);
        // Los signos se pintan a mano, claros, sin letra
        Espia s = new Espia(Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888));
        ui.k.numero(s, "+3 \u22122 \u00b14 \u00d72 9/10", 4f, 60f, 30f, 0xFF000000);
        assertTrue(s.textos.isEmpty());
        assertEquals("siete cifras, siete glifos", 7, s.formas);
        // Una JuegoCifra pinta lo mismo y dice su numero normal a los lectores de pantalla
        JuegoCifra c = ui.cifra(20, 0xFF000000);
        c.poner(120);
        c.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        c.layout(0, 0, c.getMeasuredWidth(), c.getMeasuredHeight());
        Espia ec = espiar(c);
        assertTrue(ec.textos.isEmpty());
        assertEquals(3, ec.formas);
        assertEquals("120", c.getText().toString());
        assertEquals("120", c.getContentDescription().toString());
    }

    @Test
    public void losNumerosSueltosDeTodasLasPantallasVanEnAurebesh() {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 400).apply();
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(2)));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(2)));
        MainActivity a = abrir(Themes.DATAPAD.id, "off");
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);

        // Vestibulo: saldo, ganadas, perdidas y las cinco fichas de apuesta
        assertEquals("160", juego.saldo.getText().toString());
        assertEquals("sus tres cifras y, delante, el signo de los creditos (el glifo de la tecla $ del teclado)", 4, espiar(juego.saldo).formas);
        assertEquals("0", juego.cifraGanadas.getText().toString());
        assertEquals(5, juego.fichas.size());
        int[] apuestas = JuegoBanco.apuestas();
        for (int i = 0; i < 5; i++) {
            JuegoCifra ficha = juego.fichas.get(i);
            assertEquals(String.valueOf(apuestas[i]), ficha.getText().toString());
            Espia e = espiar(ficha);
            assertTrue("la ficha no lleva letra normal", e.numeros().isEmpty());
            assertTrue(e.formas >= String.valueOf(apuestas[i]).length());
        }
        sinNumerosSueltosEnLetraNormal(juego);

        // Tienda: saldo, precios e insignias; y la hoja: precio, lo que queda y cuantas se tienen
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        assertEquals("160", t.saldo.getText().toString());
        assertEquals("120", t.precios.get(0).getText().toString());
        assertEquals("\u00d72", t.insignias.get(1).getText().toString());
        assertEquals(View.VISIBLE, t.insignias.get(1).getVisibility());
        assertTrue(espiar(t.precios.get(0)).textos.isEmpty() && espiar(t.precios.get(0)).formas >= 3);
        assertTrue(espiar(t.insignias.get(1)).textos.isEmpty());
        sinNumerosSueltosEnLetraNormal(juego);
        t.cartas.get(0).performClick();
        JuegoVistaArnes.pasar(400);
        assertTrue(t.hojaAbierta());
        assertEquals("120", t.hojaPrecio.getText().toString());
        assertEquals("40", t.hojaQueda.getText().toString());
        assertEquals("\u00d70", t.hojaTienes.getText().toString());
        sinNumerosSueltosEnLetraNormal(juego);
        assertTrue("los numeros dentro de una frase siguen en letra normal", JuegoVistaArnes.hayTexto(juego, app.getString(R.string.juego_tienda_precio_linea, 120, 175)));
        juego.atras();

        // Mazo: el contador "10/10"
        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.disponer(a);
        assertEquals("10/10", juego.mazo.contador.getText().toString());
        Espia em = espiar(juego.mazo.contador);
        assertTrue(em.textos.isEmpty());
        assertEquals("cuatro cifras; la barra va a mano", 4, em.formas);
        assertEquals(app.getString(R.string.juego_mazo_contador_a11y, 10, 10), juego.mazo.contador.getContentDescription().toString());
        sinNumerosSueltosEnLetraNormal(juego);

        // Mesa: ronda, apuesta, cartas y contadores
        JuegoMesa mesa = mesa(a);
        assertEquals("1", mesa.cifraRonda.getText().toString());
        assertEquals("25", mesa.cifraApuesta.getText().toString());
        sinNumerosSueltosEnLetraNormal(mesa);
        for (int j = 0; j < 2; j++) {
            Espia e = espiar(mesa.panel[j]);
            assertTrue("el panel no pinta ningun numero en letra normal (ayuda apagada): " + e.numeros(), e.numeros().isEmpty());
            assertTrue("contador y cartas van en glifos", e.formas >= 2);
        }
        Espia carta = espiar(mesa.cartas[0]);
        assertTrue(carta.numeros().isEmpty());
        assertTrue(carta.formas >= 1);
    }

    @Test
    public void laCifraDeAyudaSigueAlAjusteDeLetrasDelTeclado() {
        // Apagadas: ni las cartas ni los contadores llevan cifra normal
        MainActivity a = abrir(Themes.ESTELAR.id, "off");
        assertEquals(0, Prefs.hintModeInt(a));
        JuegoMesa mesa = mesa(a);
        JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
        assertFalse(juego.ui.ayuda());
        assertFalse(mesa.cartas[0].conAyuda());
        assertTrue(espiar(mesa.cartas[0]).numeros().isEmpty());
        assertTrue(espiar(mesa.panel[H]).numeros().isEmpty());
        Bitmap sin = JuegoVistaArnes.foto(a);

        // Se encienden en los ajustes del teclado y se vuelve al juego: aparece la cifra normal, pequena, bajo la Aurebesh
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        Prefs.get(app).edit().putString(Prefs.HINT_MODE, "on").apply();
        pg.irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.idle();
        assertTrue(juego.ui.ayuda());
        assertTrue(mesa.cartas[0].conAyuda());
        assertEquals("[3]", espiar(mesa.cartas[0]).numeros().toString());
        assertEquals("[2]", espiar(mesa.cartas[1]).numeros().toString());
        assertEquals("la del mazo principal y el contador, tambien", "[7, 7]", espiar(mesa.panel[H]).numeros().toString());
        assertTrue("y la Aurebesh sigue siendo la grande", espiar(mesa.cartas[0]).formas >= 1);
        Bitmap con = JuegoVistaArnes.foto(a);
        int[] pos = new int[2];
        mesa.cartas[0].getLocationInWindow(pos);
        assertTrue(distintos(sin, con, pos[0], pos[1], pos[0] + mesa.cartas[0].getWidth(), pos[1] + mesa.cartas[0].getHeight()) > 50);
        // Una carta gastada no lleva nada
        mesa.cartas[0].performClick();
        JuegoVistaArnes.pasar(600);
        assertTrue(mesa.cartas[0].gastada());
        assertFalse(mesa.cartas[0].conAyuda());
        assertEquals(-2, mesa.cartas[0].tipoPintado());
        assertTrue(espiar(mesa.cartas[0]).textos.isEmpty());

        // El modo "aprendiendo" tambien las ensena; apagarlas las quita
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        Prefs.get(app).edit().putString(Prefs.HINT_MODE, "learning").apply();
        pg.irA(JuegoPaginador.JUEGO, false);
        assertTrue(mesa.cartas[1].conAyuda());
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        Prefs.get(app).edit().putString(Prefs.HINT_MODE, "off").apply();
        pg.irA(JuegoPaginador.JUEGO, false);
        assertFalse(mesa.cartas[1].conAyuda());
        assertTrue(espiar(mesa.cartas[1]).numeros().isEmpty());
    }

    // ------------------------------------------------------------------ la mesa: contadores y filas

    private void comprobarMesa(MainActivity a, JuegoMesa mesa, boolean cartasGrandes) {
        float dp = a.getResources().getDisplayMetrics().density;
        int paneles = 0;
        for (View v : JuegoVistaArnes.todas(mesa)) if (v instanceof JuegoTablero) paneles++;
        assertEquals("un panel (y un contador) por jugador", 2, paneles);
        for (int j = 0; j < 2; j++) {
            JuegoTablero panel = mesa.panel[j];
            assertEquals(mesa.partida().total(j), panel.total());
            // La rejilla de nueve o, en una franja del tablero clasico, su fila de seis (que pasa a nueve con la septima carta)
            int huecos = panel.franja() ? JuegoTablero.FILA : JuegoPartida.MESA_MAX, porFila = panel.franja() ? huecos : JuegoTablero.LADO;
            assertEquals(huecos, panel.huecos());
            RectF contador = panel.rectContador();
            assertTrue("el contador es grande", contador.height() >= 20 * dp);
            assertTrue(contador.left >= 0 && contador.right <= panel.getWidth() && contador.top >= 0 && contador.bottom <= panel.getHeight());
            // Se llenan de izquierda a derecha y, en la rejilla de 3 x 3, de arriba abajo
            RectF[] hueco = new RectF[huecos];
            for (int i = 0; i < huecos; i++) {
                RectF r = hueco[i] = panel.rectHueco(i);
                assertTrue("hueco dentro del panel", r.left >= 0 && r.right <= panel.getWidth() + 0.5f && r.top >= 0 && r.bottom <= panel.getHeight());
                assertTrue("huecos finos pero legibles", r.width() >= 26 * dp && r.height() >= r.width());
                assertFalse("el contador no pisa la rejilla", RectF.intersects(contador, r));
                int fila = i / porFila, columna = i % porFila;
                if (columna > 0) {
                    assertEquals("los de una fila, a la misma altura", hueco[i - 1].top, r.top, 0.01f);
                    assertEquals(hueco[i - 1].bottom, r.bottom, 0.01f);
                    assertTrue("uno al lado del otro, sin pisarse", r.left >= hueco[i - 1].right);
                }
                if (fila > 0) {
                    assertEquals("tres filas, en columna", hueco[i - 3].left, r.left, 0.01f);
                    assertEquals(hueco[i - 3].right, r.right, 0.01f);
                    assertTrue("una fila debajo de la otra, sin pisarse", r.top >= hueco[i - 3].bottom);
                }
            }
            assertEquals("todos los huecos, iguales", hueco[0].width(), hueco[huecos - 1].width(), 0.01f);
            assertEquals(hueco[0].height(), hueco[huecos - 1].height(), 0.01f);
            // Lo demas de su mitad (nombre, marcas de rondas) tampoco pisa la rejilla ni se sale del panel
            RectF info = panel.rectInfo();
            assertTrue("la mitad de informacion, dentro del panel", info.left >= 0 && info.right <= panel.getWidth() && info.top >= 0 && info.bottom <= panel.getHeight());
            for (int i = 0; i < huecos; i++) assertFalse("la informacion y la rejilla, cada una en su mitad", RectF.intersects(info, hueco[i]));
            assertTrue("el contador, en su mitad", info.contains(contador));
            for (int i = 0; i < 3; i++) assertTrue("las marcas de rondas, en su mitad", info.contains(panel.rectRonda(i)));
            assertNotNull(panel.getContentDescription());
        }
        // Sin linea de estado: en la mesa no hay mas texto que los rotulos de la barra y los dos botones
        List<String> textos = new ArrayList<>();
        for (View v : JuegoVistaArnes.todas(mesa)) {
            if (v instanceof TextView && JuegoVistaArnes.visible(v) && ((TextView) v).getText().length() > 0) textos.add(((TextView) v).getText().toString());
        }
        java.util.Collections.sort(textos);
        List<String> esperados = new ArrayList<>(java.util.Arrays.asList(app.getString(R.string.juego_ronda), app.getString(R.string.juego_apuesta),
                app.getString(R.string.juego_abandonar), app.getString(R.string.juego_plantarse), app.getString(R.string.juego_terminar)));
        java.util.Collections.sort(esperados);
        assertEquals(esperados, textos);
        // La mano: cuatro cartas tocables de 48 dp o mas (y de 64 dp de ancho dibujado donde hay sitio), y los botones
        for (JuegoCartaView v : mesa.cartas) {
            assertTrue(v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp));
            if (cartasGrandes) assertTrue("carta de " + v.rectCarta().width() / dp + " dp", v.rectCarta().width() >= 64 * dp);
            assertTrue(v.isClickable());
        }
        assertTrue(mesa.terminar.getHeight() >= Math.round(48 * dp) && mesa.plantar.getHeight() >= Math.round(48 * dp));
        assertTrue(mesa.abandonar.getHeight() >= Math.round(48 * dp) && mesa.abandonar.getWidth() >= Math.round(48 * dp));
        // La barra deja libre a la derecha el sitio del marcador de pagina
        int[] pos = new int[2];
        mesa.abandonar.getLocationInWindow(pos);
        JuegoMarcador marcador = JuegoVistaArnes.paginador(a).marcador();
        int[] pm = new int[2];
        marcador.getLocationInWindow(pm);
        assertTrue("Abandonar no queda bajo el marcador", pos[0] + mesa.abandonar.getWidth() <= pm[0] + Math.round(4 * dp));
        // Nada se sale de la pantalla ni se pisa
        assertTrue(mesa.terminar.getBottom() <= mesa.getHeight() && mesa.plantar.getBottom() <= mesa.getHeight());
        assertTrue(mesa.barra.getBottom() <= mesa.panel[EL].getTop() + 1);
    }

    /** Las partidas de la prueba se juegan con el tablero vintage (el de fabrica es el clasico). */
    private void conElVintage() {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("tableros", 6).putInt("tablero", JuegoBanco.TABLERO_VINTAGE).commit();
    }

    @Test
    public void laMesaTieneUnContadorPorJugadorUnaRejillaDeNueveHuecosYNingunaLineaDeEstado() {
        conElVintage();
        laMesaTieneUnContadorPorJugadorYNingunaLineaDeEstado(false);
    }

    @Test
    public void laMesaDeFrenteTieneUnContadorPorJugadorUnaFilaDeCartasYNingunaLineaDeEstado() {
        laMesaTieneUnContadorPorJugadorYNingunaLineaDeEstado(true);
    }

    private void laMesaTieneUnContadorPorJugadorYNingunaLineaDeEstado(boolean franjas) {
        MainActivity a = abrir(Themes.ESTELAR.id, "on");
        JuegoMesa mesa = mesa(a);
        comprobarMesa(a, mesa, true);
        assertFalse(mesa.lateral());
        assertFalse(mesa.pareados());
        assertTrue("el rival arriba y el jugador abajo", mesa.panel[EL].getBottom() <= mesa.panel[H].getTop());
        assertEquals(franjas, mesa.deFrente());
        if (franjas) assertEquals("las dos franjas, en la misma vertical", mesa.panel[H].getLeft(), mesa.panel[EL].getLeft());
        else assertTrue("cada panel hacia su lado: el del jugador a la izquierda y el del oponente a la derecha",
                mesa.panel[H].getLeft() < mesa.panel[EL].getLeft() && mesa.panel[H].getRight() < mesa.panel[EL].getRight());
        assertEquals("y del mismo ancho", mesa.panel[EL].getWidth(), mesa.panel[H].getWidth());
        assertTrue("el tanteo, entre los dos", mesa.panel[EL].getBottom() <= mesa.tanteo.getTop() && mesa.tanteo.getBottom() <= mesa.panel[H].getTop());
        assertTrue("la mano, debajo", mesa.panel[H].getBottom() <= mesa.cartas[0].getTop());
        assertTrue("y los botones, debajo de la mano", mesa.cartas[0].getBottom() <= mesa.terminar.getTop());
        assertFalse("en vertical, la informacion a un lado y la rejilla al otro", mesa.panel[H].compacto());
        if (franjas) for (JuegoTablero t : mesa.panel) assertTrue("en una franja, las cartas debajo de la cabecera", t.rectInfo().bottom <= t.rectHueco(0).top);
        else assertTrue("en el del oponente, la rejilla a la derecha de la informacion", mesa.panel[EL].rectInfo().right <= mesa.panel[EL].rectHueco(0).left);
        if (!franjas) assertTrue("y en el del jugador, en espejo: la rejilla a la izquierda", mesa.panel[H].rectHueco(2).right <= mesa.panel[H].rectInfo().left);
        float dp = a.getResources().getDisplayMetrics().density;
        assertTrue("el espacio que sobra no se queda al fondo", mesa.getHeight() - mesa.terminar.getBottom() <= Math.round(24 * dp));
        // De quien es el turno se ve en su panel, y el rival que se planta lleva su marca
        assertTrue(mesa.panel[H].activo() && !mesa.panel[EL].activo());
        mesa.terminar.performClick();
        assertTrue(mesa.panel[EL].activo() && !mesa.panel[H].activo());
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertEquals(app.getString(R.string.juego_marca_plantado), mesa.panel[EL].marca());
        comprobarMesa(a, mesa, true);
        // Pasarse se nota con su rotulo, no solo con color: 17 + 5 = 22
        mesa.cartas[3].performClick();
        JuegoVistaArnes.pasar(700);
        assertEquals(22, mesa.partida().total(H));
        assertEquals(JuegoTablero.PASADO, mesa.panel[H].marcaTipo());
        assertTrue(mesa.panel[H].marca().length() > 0);
        assertTrue("y se sigue anunciando a los lectores de pantalla", mesa.anunciado.contains("22") || mesa.cartelVisible());
    }

    @Test
    @Config(qualifiers = "es-rES-w914dp-h411dp-land-420dpi")
    public void enApaisadoLaManoYLosBotonesVanEnUnaColumnaALaDerecha() {
        MainActivity a = abrir(Themes.DATAPAD.id, "on");
        JuegoMesa mesa = mesa(a);
        comprobarMesa(a, mesa, true);
        assertTrue(mesa.lateral());
        assertTrue("los dos paneles, uno junto al otro: el del jugador a la izquierda", mesa.pareados() && mesa.panel[H].getRight() <= mesa.panel[EL].getLeft());
        assertEquals(mesa.panel[EL].getTop(), mesa.panel[H].getTop());
        assertTrue("el tanteo, en la barra", mesa.tanteo.getVisibility() == View.VISIBLE && mesa.tanteo.getBottom() <= mesa.barra.getBottom()
                && mesa.tanteo.getRight() <= mesa.abandonar.getLeft());
        assertTrue("la mano, a la derecha de los paneles", mesa.cartas[0].getLeft() >= mesa.panel[H].getRight());
        assertTrue(mesa.terminar.getLeft() >= mesa.panel[H].getRight());
    }

    @Test
    @Config(qualifiers = "es-rES-w832dp-h750dp-420dpi")
    public void enUnPlegableDesplegadoLasCartasSonMasGrandes() {
        conElVintage();
        MainActivity a = abrir(Themes.NOCHE.id, "on");
        JuegoMesa mesa = mesa(a);
        comprobarMesa(a, mesa, true);
        float dp = a.getResources().getDisplayMetrics().density;
        assertTrue("los paneles, uno junto al otro: el del jugador a la izquierda", mesa.pareados() && mesa.panel[H].getRight() <= mesa.panel[EL].getLeft());
        assertFalse("y la mano con los botones, debajo", mesa.lateral());
        assertTrue(mesa.panel[H].getBottom() <= mesa.cartas[0].getTop());
        assertTrue("los botones, a la derecha de la mano, uno sobre otro", mesa.terminar.getLeft() >= mesa.cartas[3].getRight() && mesa.terminar.getBottom() <= mesa.plantar.getTop());
        assertTrue(mesa.cartas[0].rectCarta().width() >= 96 * dp);
        assertTrue(mesa.panel[H].rectHueco(0).width() >= 60 * dp);
    }

    @Test
    @Config(qualifiers = "de-rDE-w360dp-h640dp-xhdpi")
    public void enUnaPantallaPequenaYEnAlemanNadaSePisa() {
        enUnaPantallaPequenaNadaSePisa();
        cerrar();
        JuegoBanco.borrarTodo(app);
        conElVintage();
        enUnaPantallaPequenaNadaSePisa();
    }

    private void enUnaPantallaPequenaNadaSePisa() {
        MainActivity a = abrir(Themes.ARENA.id, "on");
        JuegoMesa mesa = mesa(a);
        comprobarMesa(a, mesa, true);
        assertTrue(mesa.panel[EL].getBottom() <= mesa.panel[H].getTop());
        assertTrue(mesa.panel[H].getBottom() <= mesa.cartas[0].getTop());
        assertTrue(mesa.cartas[0].getBottom() <= mesa.terminar.getTop());
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h400dp-420dpi")
    public void enLaTapaDeUnPlegableLaMesaNoSeRompe() {
        MainActivity a = abrir(Themes.IMPERIAL.id, "on");
        JuegoMesa mesa = mesa(a);
        comprobarMesa(a, mesa, false);
        assertTrue("sin alto para dos paneles uno encima del otro, van uno junto al otro", mesa.pareados() && !mesa.lateral());
        assertTrue("el del jugador a la izquierda y el del oponente a la derecha", mesa.panel[H].getRight() <= mesa.panel[EL].getLeft());
        assertTrue("y en cada uno la informacion va arriba, con el contador en la linea de las marcas", mesa.panel[H].compacto());
        assertTrue(mesa.panel[H].rectInfo().bottom <= mesa.panel[H].rectHueco(0).top);
        assertEquals("el tanteo no cabe: las rondas siguen en las marcas de cada panel", View.INVISIBLE, mesa.tanteo.getVisibility());
        assertTrue(mesa.panel[H].getBottom() <= mesa.cartas[0].getTop());
        assertTrue(mesa.cartas[0].getBottom() <= mesa.terminar.getTop());
    }

    // ------------------------------------------------------------------ 48 dp y nombre en todo lo pulsable

    private static int pulsables(View raiz, float dp) {
        int n = 0;
        for (View v : JuegoVistaArnes.todas(raiz)) {
            if (!v.isClickable() || v == raiz || !JuegoVistaArnes.visible(v)) continue;
            if (v instanceof JuegoPantalla || v.getWidth() >= raiz.getWidth() - 2 && v.getHeight() >= raiz.getHeight() * 0.9f) continue;   // fondos que solo paran toques
            if (v.getContentDescription() == null && !(v instanceof TextView) && v instanceof android.view.ViewGroup) continue;          // hojas y carteles
            n++;
            String quien = v.getClass().getSimpleName() + " " + v.getContentDescription();
            assertTrue(quien + ": alto " + v.getHeight() / dp, v.getHeight() >= Math.round(48 * dp) - 1);
            assertTrue(quien + ": ancho " + v.getWidth() / dp, v.getWidth() >= Math.round(48 * dp) - 1);
            boolean nombre = v.getContentDescription() != null || (v instanceof TextView && ((TextView) v).getText().length() > 0);
            assertTrue(quien + ": sin nombre para lectores de pantalla", nombre);
        }
        return n;
    }

    @Test
    public void todoLoPulsableMide48dpYTieneNombreEnCadaPantalla() {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 400).apply();
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(4)));
        MainActivity a = abrir(Themes.SANTUARIO.id, "on");
        float dp = a.getResources().getDisplayMetrics().density;
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        JuegoVistaArnes.disponer(a);
        assertTrue("fichas, jugar y tres enlaces", pulsables(juego, dp) >= 9);
        for (JuegoCifra ficha : juego.fichas) assertNotNull(ficha.getContentDescription());
        assertEquals(app.getString(R.string.juego_apuesta_a11y, 25), juego.fichas.get(2).getContentDescription().toString());

        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        assertTrue("doce cartas y la flecha", pulsables(juego, dp) >= 13);
        assertEquals(app.getString(R.string.juego_tienda_carta_a11y, "Doble 4: suma o resta", 175, 1), juego.tienda.cartas.get(9).getContentDescription().toString());
        juego.tienda.cartas.get(9).performClick();
        JuegoVistaArnes.pasar(400);
        JuegoVistaArnes.disponer(a);
        assertTrue(juego.tienda.hojaAbierta());
        assertTrue(pulsables(juego.tienda.hoja, dp) >= 2);
        assertNotNull(juego.tienda.hojaComprar.getContentDescription());
        juego.atras();

        juego.mostrar(JuegoPantalla.MAZO);
        JuegoVistaArnes.disponer(a);
        assertTrue("diez cartas dentro, una fuera y la flecha", pulsables(juego, dp) >= 12);
        assertEquals(app.getString(R.string.juego_mazo_anadir_a11y, "Doble 4: suma o resta"), juego.mazo.vistasFuera.get(0).getContentDescription().toString());
        assertEquals(app.getString(R.string.juego_mazo_quitar_a11y, "Suma 1"), juego.mazo.vistasDentro.get(0).getContentDescription().toString());

        juego.mostrar(JuegoPantalla.REGLAS);
        JuegoVistaArnes.disponer(a);
        pulsables(juego, dp);
        boolean carta7 = false;
        for (View v : JuegoVistaArnes.todas(juego)) if (v instanceof JuegoCartaView && "Carta 7".contentEquals(v.getContentDescription())) carta7 = true;
        assertTrue("la muestra del mazo principal se lee \"Carta 7\"", carta7);

        JuegoMesa mesa = mesa(a);
        assertTrue("barra, cuatro cartas y dos botones", pulsables(mesa, dp) >= 8);
        mesa.cartas[2].performClick();
        JuegoVistaArnes.disponer(a);
        assertTrue(mesa.eligiendoSigno());
        assertTrue("las dos opciones de signo y cancelar", pulsables(mesa.signo, dp) >= 3);
        mesa.signoCancelar.performClick();
        mesa.cartas[0].performClick();                   // 7 + 3: sigue la ronda
        JuegoVistaArnes.hastaJugador(mesa);
    }

    // ------------------------------------------------------------------ movimiento

    @Test
    public void laCartaQueLlegaYElContadorSeAnimanBrevemente() {
        MainActivity a = abrir(Themes.ESTELAR.id, "on");
        JuegoMesa mesa = mesa(a);
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);     // los fotogramas, uno a uno
        try {
            mesa.cartas[0].performClick();               // +3: la carta sale de la mano y el contador cuenta de 7 a 10
            assertEquals(10, mesa.partida().total(H));
            assertTrue("la llegada se anima", mesa.panel[H].animando());
            assertEquals("pero el contador ya vale lo que vale", 10, mesa.panel[H].total());
            org.robolectric.shadows.ShadowLooper.shadowMainLooper().idleFor(java.time.Duration.ofMillis(900));
            assertFalse("y es breve", mesa.panel[H].animando());
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(false);
        }
    }

    @Test
    public void conLasAnimacionesDelSistemaApagadasNoHayMovimiento() throws Exception {
        escalaDeAnimacion(0f);
        assertFalse(JuegoUi.animaciones());
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 300).apply();
        MainActivity a = abrir(Themes.ESTELAR.id, "on");
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        // Tienda: la hoja aparece en su sitio y el saldo cambia de golpe
        juego.mostrar(JuegoPantalla.TIENDA);
        JuegoVistaArnes.disponer(a);
        JuegoTienda t = juego.tienda;
        t.cartas.get(0).performClick();
        assertTrue(t.hojaAbierta());
        assertEquals(0f, t.hoja.getTranslationY(), 0f);
        assertEquals(1f, t.velo.getAlpha(), 0f);
        t.hojaComprar.performClick();
        assertEquals("sin contar: el saldo nuevo, ya", "180", t.saldo.getText().toString());
        assertEquals(1f, t.insignias.get(0).getScaleX(), 0f);
        // Mesa: la carta esta en su hueco y el contador en su valor, sin animacion en marcha
        JuegoMesa mesa = mesa(a);
        mesa.cartas[0].performClick();
        assertEquals(10, mesa.partida().total(H));
        assertFalse(mesa.panel[H].animando());
        mesa.terminar.performClick();
        JuegoVistaArnes.pasar(JuegoMesa.PAUSA_ROBO + 50);
        assertEquals(1, mesa.partida().enMesa(EL));
        assertFalse("el rival roba sin animacion, pero con su pausa", mesa.panel[EL].animando());
        // Tocar una carta fuera de turno no la hace temblar; se anuncia igual
        mesa.cartas[1].performClick();
        assertEquals(app.getString(R.string.juego_espera_turno), mesa.anunciado);
    }
}
