package com.aurebesh.teclado;

import android.app.Application;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Layout;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * El remate de la 3.2, casi todo con la letra del sistema muy grande: los botones de jugar y la barra de la mesa ensenan sus
 * rotulos enteros hasta el 200 %, la frase del Vintage Board no deja una palabra sola al final y el marcador de pagina no se
 * pinta encima de la hoja de compra.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h960dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoRemate32Test {

    private static final int H = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;
    private static final int VINTAGE = JuegoBanco.TABLERO_VINTAGE, MODO_ZEN = JuegoBanco.TABLEROS;
    private static final String FLIP = "w411dp-h960dp-port", TAPA = "w360dp-h400dp-port", CHICO = "w360dp-h640dp-port", GIRO = "w914dp-h411dp-land",
            FOLD = "w750dp-h832dp-port", VUELTO = "w832dp-h750dp-land";
    private static final String[] PANTALLAS = {FLIP, TAPA, CHICO, GIRO, FOLD, VUELTO}, IDIOMAS = {"es-rMX", "en", "de"};
    private static final float[] LETRAS = {0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.7f, 1.85f, 2f};

    private final List<String> mal = new ArrayList<>();
    private Application app;
    private ActivityController<MainActivity> ctl;
    private float d;

    @Before
    public void preparar() {
        app = (Application) RuntimeEnvironment.getApplication();
        limpiar();
    }

    @After
    public void recoger() {
        cerrar();
        JuegoPantalla.azarFijo = null;
        JuegoBanco.borrarTodo(app);
        RuntimeEnvironment.setFontScale(1f);
    }

    private void limpiar() {
        cerrar();
        Prefs.get(app).edit().clear().commit();
        Prefs.ui(app).edit().clear().commit();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(11);
    }

    private void cerrar() {
        if (ctl != null) ctl.pause().stop().destroy();
        ctl = null;
    }

    private SharedPreferences banco() { return app.getSharedPreferences(JuegoBanco.ARCHIVO, 0); }
    private MainActivity act() { return ctl.get(); }
    private JuegoPantalla juego() { return JuegoVistaArnes.paginador(act()).juego(); }
    private JuegoMarcador marcador() { return JuegoVistaArnes.paginador(act()).marcador(); }
    private void nadaMal() { assertTrue(mal.size() + " mal:\n" + String.join("\n", mal), mal.isEmpty()); }
    private void pide(boolean bien, String que, Object... datos) { if (!bien) mal.add(String.format(Locale.ROOT, que, datos)); }

    private void pantalla(String idioma, float letra, String q) {
        limpiar();
        RuntimeEnvironment.setFontScale(letra);
        RuntimeEnvironment.setQualifiers(idioma + "-" + q + "-420dpi");
        d = app.getResources().getDisplayMetrics().density;
    }

    /** La mesa, en el turno del jugador (o con mas de 20, si {@code pasado}) y con la apuesta mas larga; con {@link #MODO_ZEN}, sin apuesta. */
    private JuegoMesa mesa(int tablero, String idioma, float letra, String q, boolean pasado) {
        pantalla(idioma, letra, q);
        boolean zen = tablero == MODO_ZEN;
        banco().edit().putInt("creditos", 300).commit();
        JuegoMedidasArnes.Lado yo = new JuegoMedidasArnes.Lado("p3,n2,d4,p5", "0000", pasado ? "9,8,5" : "7,6", false), suyo = new JuegoMedidasArnes.Lado("p2,n1,p1,p4", "0100", "9,3", false);
        assertNotNull(JuegoMedidasArnes.estado(app, zen ? 5 : 100, JuegoPartida.FASE_DECIDIR, H, false, 1, H, yo, suyo));
        banco().edit().putInt("tableros", 6).putInt("tablero", zen ? JuegoBanco.TABLERO_CLASICO : tablero).commit();
        if (zen) {
            banco().edit().remove("apuesta").putBoolean("libre", true).commit();
            JuegoBanco.ponerChill(app, true);
        }
        abrir(JuegoPantalla.MESA);
        JuegoVistaArnes.pasar(60);
        JuegoVistaArnes.disponer(act());
        return juego().mesa;
    }

    private void abrir(int cual) {
        Prefs.get(app).edit().putString(Prefs.THEME, "noche").putString(Prefs.HINT_MODE, "on").commit();
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        JuegoVistaArnes.alJuego(act()).mostrar(cual);
        JuegoVistaArnes.disponer(act());
    }

    private JuegoTienda tienda(String idioma, float letra, String q) {
        pantalla(idioma, letra, q);
        banco().edit().putInt("creditos", 700).commit();
        abrir(JuegoPantalla.TIENDA);
        return juego().tienda;
    }

    /** El texto se ve entero en una linea: ni partido, ni con puntos suspensivos, ni mas ancho o mas alto que su sitio. */
    private void entero(String cual, TextView t) {
        Layout l = t.getLayout();
        String s = t.getText().toString();
        if (l == null) {
            pide(false, "%s «%s»: sin medir", cual, s);
            return;
        }
        pide(l.getLineCount() == 1, "%s «%s»: se ve «%s»", cual, s, s.substring(0, l.getLineEnd(0)));
        pide(l.getEllipsisCount(0) == 0, "%s «%s»: con puntos suspensivos", cual, s);
        int sitio = t.getWidth() - t.getPaddingLeft() - t.getPaddingRight();
        pide(l.getLineWidth(0) <= sitio, "%s «%s»: mide %.1f px y hay %d", cual, s, l.getLineWidth(0), sitio);
    }

    // ------------------------------------------------------------------ los botones de jugar

    @Test
    public void losBotonesDeJugarEnsenanSuRotuloEntero() {
        for (String q : PANTALLAS) for (String idioma : IDIOMAS) for (float letra : LETRAS) for (int tablero = 0; tablero <= MODO_ZEN; tablero++) {
            JuegoMesa m = mesa(tablero, idioma, letra, q, false);
            String cual = q + " " + idioma + " " + letra + " tablero " + tablero;
            assertEquals(act().getString(R.string.juego_terminar), m.terminar.getText().toString());
            boton(cual, m.plantar);
            boton(cual, m.terminar);
            m.terminar.setText(R.string.juego_rendir);   // lo que dice con mas de 20 (la prueba de abajo llega a el jugando)
            JuegoVistaArnes.disponer(act());
            boton(cual, m.terminar);
        }
        nadaMal();
    }

    @Test
    public void conMasDeVeinteElBotonDicePerderLaRondaEntero() {
        for (String q : PANTALLAS) for (String idioma : IDIOMAS) for (int tablero : new int[]{VINTAGE, MODO_ZEN}) {
            JuegoMesa m = mesa(tablero, idioma, 2f, q, true);
            assertEquals(act().getString(R.string.juego_rendir), m.terminar.getText().toString());
            boton(q + " " + idioma + " tablero " + tablero, m.terminar);
        }
        nadaMal();
    }

    private void boton(String cual, Button b) {
        entero(cual, b);
        String s = b.getText().toString();
        float lado = (b.getWidth() - b.getLayout().getLineWidth(0)) / 2f / d, letra = b.getTextSize() / d;
        pide(lado >= 5.5f, "%s «%s»: a %.1f dp del canto de su boton", cual, s, lado);
        // El trazo mas alto y el mas bajo de una linea, dentro del boton (sin contar la sombra)
        Paint.FontMetrics fm = b.getPaint().getFontMetrics();
        float alto = (b.getHeight() - b.getPaddingBottom()) / d, tinta = (fm.descent - fm.ascent) / d;
        pide(alto - tinta >= 6f, "%s «%s»: %.1f dp de linea en %.1f", cual, s, tinta, alto);
        pide(letra >= 13.5f, "%s «%s»: la letra baja a %.1f dp", cual, s, letra);
    }

    // ------------------------------------------------------------------ la barra

    @Test
    public void abandonarLaRondaYLaApuestaSeLeenEnterosEnLaBarra() {
        for (String q : PANTALLAS) for (String idioma : IDIOMAS) for (float letra : LETRAS) for (int tablero = 0; tablero < JuegoBanco.TABLEROS; tablero++) {
            JuegoMesa m = mesa(tablero, idioma, letra, q, false);
            String cual = q + " " + idioma + " " + letra + " tablero " + tablero;
            View barra = (View) m.abandonar.getParent();
            TextView ronda = (TextView) ((LinearLayout) m.cifraRonda.getParent()).getChildAt(0), apuesta = (TextView) m.datoApuesta.getChildAt(0);

            // "Abandonar", entero dentro de su pastilla, y la pastilla dentro de la barra, sin pisar ni la ficha ni el marcador
            entero(cual, m.abandonar);
            Rect ab = JuegoMedidasArnes.enPantalla(m.abandonar), dato = JuegoMedidasArnes.enPantalla(m.datoApuesta), b = JuegoMedidasArnes.enPantalla(barra);
            RectF punto = marcador().rectPastilla();
            Rect zona = JuegoMedidasArnes.enPantalla(marcador());
            pide(ab.height() >= Math.round(48 * d) && ab.width() >= Math.round(48 * d), "%s: la zona de abandonar mide %d x %d", cual, ab.width(), ab.height());
            pide(ab.left >= dato.right + Math.round(8 * d) - 1, "%s: abandonar empieza en %d y la apuesta acaba en %d", cual, ab.left, dato.right);
            pide(ab.right <= b.right - barra.getPaddingRight(), "%s: abandonar se sale %d px de la barra", cual, ab.right - (b.right - barra.getPaddingRight()));
            pide(ab.right <= zona.left + punto.left, "%s: abandonar pisa el marcador", cual);
            pide(ab.top >= b.top && ab.bottom <= b.bottom, "%s: abandonar, de %d a %d en una barra de %d a %d", cual, ab.top, ab.bottom, b.top, b.bottom);
            Paint.FontMetrics fm = m.abandonar.getPaint().getFontMetrics();
            float linea = m.abandonar.getBaseline(), centro = m.abandonar.getHeight() / 2f + JuegoMesa.ABANDONAR_BAJA_DP * d;
            float medio = JuegoUi.PASTILLA_DP * d / 2f;
            pide(linea - 0.74f * m.abandonar.getTextSize() >= centro - medio + 2 * d, "%s: abandonar toca el canto de arriba de su pastilla", cual);
            pide(linea + 0.21f * m.abandonar.getTextSize() <= centro + medio - 1.5f * d, "%s: abandonar toca el canto de abajo de su pastilla", cual);

            // La ficha, con su numero a su tamano y sin aplastar
            JuegoCifra f = m.cifraApuesta;
            pide(!f.encogida(), "%s: el numero de la apuesta va encogido", cual);
            f.measure(0, 0);
            pide(f.getMeasuredHeight() <= f.getHeight() + 1 && f.getMeasuredWidth() <= f.getWidth(), "%s: la ficha mide %d x %d y pide %d x %d", cual, f.getWidth(), f.getHeight(), f.getMeasuredWidth(), f.getMeasuredHeight());

            // Y los rotulos de los dos datos, enteros, a la vista y sin caer sobre su numero
            for (TextView t : new TextView[]{ronda, apuesta}) {
                if (!JuegoVistaArnes.visible(t)) continue;
                entero(cual, t);
                float base = JuegoMedidasArnes.enPantalla(t).top + t.getBaseline(), alta = 0.711f * t.getTextSize();
                View numero = t == ronda ? m.cifraRonda : f;
                pide(base - alta >= b.top + 2 * d, "%s «%s»: empieza a %.1f dp del borde", cual, t.getText(), (base - alta - b.top) / d);
                pide(JuegoMedidasArnes.enPantalla(numero).top - base >= 2 * d, "%s «%s»: a %.1f dp de su numero", cual, t.getText(), (JuegoMedidasArnes.enPantalla(numero).top - base) / d);
            }
            // Quien pide la letra mas grande que el 130 % no la ve mas pequena que a ese tamano (salvo medio dp de ajuste)
            if (letra > 1.3f) pide(apuesta.getTextSize() / d >= 14.4f && m.abandonar.getTextSize() / d >= 14.2f, "%s: la apuesta a %.1f dp y abandonar a %.1f", cual, apuesta.getTextSize() / d, m.abandonar.getTextSize() / d);
        }
        nadaMal();
    }

    @Test
    public void medirLaBarraOtraVezNoPideOtraMedida() {
        for (float letra : new float[]{1f, 1.3f, 1.7f, 2f}) {
            JuegoMesa m = mesa(VINTAGE, "es-rMX", letra, TAPA, false);
            assertFalse(m.isLayoutRequested());
            m.forceLayout();
            m.measure(View.MeasureSpec.makeMeasureSpec(m.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(m.getHeight(), View.MeasureSpec.EXACTLY));
            m.layout(m.getLeft(), m.getTop(), m.getRight(), m.getBottom());
            assertFalse("letra " + letra, m.isLayoutRequested());
            assertFalse("letra " + letra, ((View) m.abandonar.getParent()).isLayoutRequested());
        }
    }

    // ------------------------------------------------------------------ la frase del Vintage Board

    private static String[] lineas(TextView t) {
        Layout l = t.getLayout();
        String[] out = new String[l.getLineCount()];
        for (int i = 0; i + 1 < out.length; i++) assertTrue("una palabra partida: " + t.getText(), t.getText().charAt(l.getLineEnd(i) - 1) == ' ');
        for (int i = 0; i < out.length; i++) out[i] = t.getText().subSequence(l.getLineStart(i), l.getLineEnd(i)).toString().trim();
        return out;
    }

    /**
     * La ultima linea no es una palabra corta que se ha quedado sola. (La alemana es larga y llena la suya; pegada a la de antes
     * no cabria en la fila con la letra muy grande y se partiria por medio.)
     */
    private void sinViuda(String cual, String[] l) {
        String ultima = l[l.length - 1];
        pide(l.length == 1 || ultima.matches("(?s).*[ \\u00a0].*") || ultima.equals("Raumschiff."), "%s: «%s» se queda sola", cual, ultima);
    }

    @Test
    public void laFraseDelVintageNoDejaUnaPalabraSolaAlFinal() {
        for (String idioma : IDIOMAS) for (String q : new String[]{FLIP, TAPA, FOLD}) for (float letra : LETRAS) {
            JuegoTienda t = tienda(idioma, letra, q);
            String cual = q + " " + idioma + " " + letra, frase = act().getString(R.string.juego_tablero_vintage_que);
            TextView fila = null;
            for (View v : JuegoVistaArnes.todas(t.filaTablero[VINTAGE])) if (v instanceof TextView && frase.contentEquals(((TextView) v).getText())) fila = (TextView) v;
            assertNotNull(cual, fila);
            String[] enFila = lineas(fila);
            sinViuda(cual + " fila", enFila);
            t.filaTablero[VINTAGE].performClick();
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.disponer(act());
            assertEquals(frase, t.hojaHace.getText().toString());
            String[] enHoja = lineas(t.hojaHace);
            sinViuda(cual + " hoja", enHoja);
            if (!idioma.startsWith("es")) continue;
            assertEquals("Dos rejillas de 3 × 3, como en una nave vieja.", frase.replace('\u00a0', ' '));
            if (letra == 1f && !q.equals(TAPA)) pide(enFila.length == 2, "%s: la fila ocupa %d lineas", cual, enFila.length);
            if (letra == 1f && q.equals(FOLD)) pide(enHoja.length == 1, "%s: la hoja ocupa %d lineas", cual, enHoja.length);
        }
        nadaMal();
    }

    // ------------------------------------------------------------------ el marcador y las hojas

    private RectF pastilla() {
        RectF p = marcador().rectPastilla();
        Rect z = JuegoMedidasArnes.enPantalla(marcador());
        p.offset(z.left, z.top);
        return p;
    }

    /** Toca para comprar: 0, una carta que resta; 1, una doble; 2, el Vintage Board; 3, el Zensational. */
    private void ofrecer(JuegoTienda t, int que) {
        if (que < 2) t.cartas.get(que == 0 ? 0 : t.cartas.size() - 1).performClick();
        else t.filaTablero[que == 2 ? VINTAGE : JuegoBanco.TABLERO_ZEN].performClick();
        JuegoVistaArnes.pasar(400);
        JuegoVistaArnes.disponer(act());
        assertTrue(t.hojaAbierta());
    }

    @Test
    public void elMarcadorNoSePintaEncimaDeLaHojaDeCompra() {
        int llegan = 0;
        for (String q : PANTALLAS) for (String idioma : IDIOMAS) for (float letra : LETRAS) {
            JuegoTienda t = tienda(idioma, letra, q);
            for (int que = 0; que < 4; que++) {
                String cual = q + " " + idioma + " " + letra + " hoja " + que;
                assertEquals(cual, View.VISIBLE, marcador().getVisibility());
                RectF p = pastilla();
                ofrecer(t, que);
                Rect h = JuegoMedidasArnes.enPantalla(t.hoja);
                boolean llega = p.intersects(h.left, h.top, h.right, h.bottom);
                if (llega) llegan++;
                if (letra <= 1f) assertFalse(cual + ": con la letra normal la hoja no llega", llega);
                pide((marcador().getVisibility() == View.VISIBLE) == !llega, "%s: la hoja empieza a %.1f dp, el marcador acaba a %.1f y %s", cual, h.top / d, p.bottom / d,
                        marcador().getVisibility() == View.VISIBLE ? "se ve" : "no se ve");
                assertTrue(juego().atras());
                JuegoVistaArnes.disponer(act());
                assertEquals(cual + ": cerrada la hoja, el marcador vuelve", View.VISIBLE, marcador().getVisibility());
            }
        }
        assertTrue("en la tapa con la letra grande alguna llega: si no, esto no prueba nada", llegan > 0);
        nadaMal();
    }

    @Test
    public void conLaHojaAbiertaSeSigueVolviendoALosAjustesYElMarcadorVuelve() {
        JuegoTienda t = tienda("es-rMX", 1.3f, TAPA);
        ofrecer(t, 3);
        assertEquals("la hoja lo alcanza", View.GONE, marcador().getVisibility());
        // Donde estaba el marcador ahora esta la hoja: tocar ahi ni cambia de pagina ni la cierra
        RectF p = pastilla();
        JuegoVistaArnes.tocar(act(), p.centerX(), p.bottom - 2 * d);
        JuegoVistaArnes.pasar(400);
        assertEquals(JuegoPaginador.JUEGO, JuegoVistaArnes.paginador(act()).pagina());
        assertTrue(t.hojaAbierta());
        JuegoVistaArnes.paginador(act()).irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.disponer(act());
        assertEquals("en los ajustes se ve siempre", View.VISIBLE, marcador().getVisibility());
        JuegoVistaArnes.paginador(act()).irA(JuegoPaginador.JUEGO, false);
        JuegoVistaArnes.disponer(act());
        assertTrue(t.hojaAbierta());
        assertEquals("y de vuelta con la hoja abierta, no", View.GONE, marcador().getVisibility());
        // Al comprar se cierra y vuelve
        t.hojaComprar.performClick();
        JuegoVistaArnes.pasar(1000);
        JuegoVistaArnes.disponer(act());
        assertFalse(t.hojaAbierta());
        assertEquals(View.VISIBLE, marcador().getVisibility());
    }

    @Test
    public void laHojaDeSignoNiElCartelLleganAlMarcador() {
        for (String q : PANTALLAS) for (float letra : new float[]{1f, 1.3f, 1.5f, 2f}) for (int tablero = 0; tablero <= MODO_ZEN; tablero++) {
            JuegoMesa m = mesa(tablero, "es-rMX", letra, q, false);
            String cual = q + " " + letra + " tablero " + tablero;
            m.cartas[2].performClick();
            JuegoVistaArnes.pasar(400);
            JuegoVistaArnes.disponer(act());
            assertTrue(cual, m.eligiendoSigno());
            Rect s = JuegoMedidasArnes.enPantalla(m.signo);
            pide(!pastilla().intersects(s.left, s.top, s.right, s.bottom), "%s: la hoja de signo empieza a %.1f dp", cual, s.top / d);
            if (tablero == MODO_ZEN) continue;           // no lleva cartel
            m = mesa(tablero, "es-rMX", letra, q, true);
            m.terminar.performClick();
            JuegoVistaArnes.hastaJugador(m);
            JuegoVistaArnes.disponer(act());
            assertTrue(cual, m.cartelVisible());
            Rect k = JuegoMedidasArnes.enPantalla(m.cartel);
            pide(!pastilla().intersects(k.left, k.top, k.right, k.bottom), "%s: el cartel empieza a %.1f dp", cual, k.top / d);
        }
        nadaMal();
    }
}
