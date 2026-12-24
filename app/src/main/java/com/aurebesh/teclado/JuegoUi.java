package com.aurebesh.teclado;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Las piezas comunes de las pantallas del juego: las medidas, las fabricas de textos, paneles, botones y numeros, y
 * el acceso al cristal ({@link JuegoCristal}, en {@link #k}), que es quien decide colores, radios y pinceles y quien
 * pinta las cartas. Todo sale de la {@link AppPalette} del tema del teclado.
 *
 * <p>Los numeros que se ensenan solos (saldo, precios, apuestas, ronda, contadores) van en las cifras Aurebesh de
 * la app, con {@link JuegoCifra}; los que van dentro de una frase, en letra normal. La cifra normal de ayuda bajo
 * el valor de las cartas sigue al ajuste "letras de ayuda" del teclado ({@link #ayuda}).
 */
final class JuegoUi {

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** Tipo de dibujo de una carta del mazo principal (las de mano usan {@link JuegoCarta#tipo}). */
    static final int PRINCIPAL = JuegoCristal.NEUTRA;
    /** Proporcion de una carta: ancho / alto. */
    static final float PROPORCION = JuegoCristal.PROPORCION;

    final Context c;
    final AppPalette pal;
    final float dp;
    final Typeface medio;
    final Typeface negrita;
    /** El cristal: colores, radios, pinceles y el dibujo de las cartas. */
    final JuegoCristal k;
    /** Px que las laminas con sombra dejan libres abajo (0 si el tema no lleva sombra). */
    final int sombraPx;

    // Para el marcador de pagina, que flota tambien sobre la pagina de ajustes: colores lisos del tema
    final int fondo;
    final int tinta;
    final int acentoFondo;       // el acento como tinta sobre el fondo (>= 3:1)

    private boolean ayuda;

    JuegoUi(Context c, AppPalette pal) {
        this(c, pal, JuegoCristal.ACABADO_CRISTAL);
    }

    /**
     * Las mismas piezas con ese acabado: estas, si ya lo llevan; si no, unas nuevas. Es lo que usa la mesa
     * para pintar con el acabado de su tablero sin que cambie el resto del juego.
     */
    JuegoUi conAcabado(int acabado) {
        // (el retro trae ademas sus propios colores)
        if (k.calma || k.acabado == acabado) return this;
        // Las de la ultima mesa se guardan: entrar otra vez no recalcula ni sus colores ni el fondo de su pagina
        if (deMesa == null || deMesa.k.acabado != acabado) deMesa = new JuegoUi(c, acabado == JuegoCristal.ACABADO_RETRO ? JuegoRetro.paleta(pal) : pal, acabado);
        deMesa.leerAyuda();
        return deMesa;
    }

    private JuegoUi deMesa;

    private JuegoUi(Context c, AppPalette pal, int acabado) {
        this.c = c;
        this.pal = pal;
        dp = c.getResources().getDisplayMetrics().density;
        k = new JuegoCristal(pal, dp, acabado);
        medio = k.medio;
        negrita = k.negrita;
        sombraPx = k.sombra != 0 ? Math.round(3f * dp) : 0;
        fondo = pal.bg;
        tinta = pal.onBg;
        acentoFondo = AppPalette.toward(pal.accent, pal.onBg, 3.0, pal.bg);
        leerAyuda();
    }

    int px(float dps) { return Math.round(dps * dp); }

    /** True si el sistema tiene las animaciones encendidas ("quitar animaciones" las apaga). */
    static boolean animaciones() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    /** True si las cartas ensenan, bajo la cifra Aurebesh, la cifra normal: el ajuste "letras de ayuda" del teclado. */
    boolean ayuda() { return ayuda; }

    /** Vuelve a leer el ajuste del teclado. Devuelve si ha cambiado. */
    boolean leerAyuda() {
        boolean ahora = Prefs.hintModeInt(c) != 0;
        boolean cambia = ahora != ayuda;
        ayuda = ahora;
        return cambia;
    }

    // ------------------------------------------------------------------ rotulos de carta

    /** El signo de una carta de mano: "+", "−" (el menos tipografico) o "±". */
    static String signo(JuegoCarta carta) {
        return carta.tipo == JuegoCarta.POSITIVA ? "+" : carta.tipo == JuegoCarta.NEGATIVA ? "\u2212" : "\u00b1";
    }

    /** El rotulo de una carta de mano en cifras normales, para frases y avisos: "+3", "−2" o "±4". */
    static String rotulo(JuegoCarta carta) {
        return signo(carta) + carta.valor;
    }

    /** El signo de una carta ya en la mesa: ninguno si vino del mazo principal; "+" o "−" si salio de una mano. */
    static String signoMesa(int valor, JuegoCarta carta) {
        if (carta == null) return "";
        return valor < 0 ? "\u2212" : "+";
    }

    /** El color de una carta ya en la mesa: neutra si vino del mazo principal; si no, azul si suma y roja si resta. */
    static int tipoMesa(int valor, JuegoCarta carta) {
        if (carta == null) return PRINCIPAL;
        return valor < 0 ? JuegoCarta.NEGATIVA : JuegoCarta.POSITIVA;
    }

    // ------------------------------------------------------------------ fabricas de vistas

    /** Texto: tamano en sp, color e interlineado de la app. */
    TextView texto(CharSequence s, float sp, int color, boolean fuerte) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (fuerte) t.setTypeface(medio);
        t.setLineSpacing(0, 1.2f);
        return t;
    }

    /** Rotulo pequeno en mayusculas espaciadas: el nombre de un dato o de una seccion. */
    TextView etiqueta(CharSequence s) {
        TextView t = texto(s, 11.5f, k.tenue, true);
        t.setAllCaps(true);
        t.setLetterSpacing(0.08f);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setLineSpacing(0, 1f);
        return t;
    }

    /** Un numero suelto en cifras Aurebesh de ese alto visible. */
    JuegoCifra cifra(float altoDp, int color) {
        return new JuegoCifra(this, altoDp, color);
    }

    LinearLayout columna() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout fila() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Un dato: su nombre en pequeno y, debajo, el numero en Aurebesh. Se lee entero: "nombre: numero". */
    LinearLayout dato(CharSequence nombre, JuegoCifra numero, int gravedad) {
        LinearLayout l = columna();
        l.setGravity(gravedad);
        TextView n = etiqueta(nombre);
        n.setGravity(gravedad);
        l.addView(n, new LinearLayout.LayoutParams(WRAP, WRAP));
        numero.alinear(gravedad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.topMargin = px(5);
        l.addView(numero, lp);
        numero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        n.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.setFocusable(true);
        return l;
    }

    /** Panel de cristal: columna con esquina de 20 dp, canto, brillo y sombra blanda. Con lo minimo, solo la columna: sin caja. */
    LinearLayout panel() {
        LinearLayout l = columna();
        if (k.minimo) return l;
        l.setBackground(k.vidrio(px(20), k.panel, true));
        return l;
    }

    /** Relleno interior de una vista con fondo de cristal con sombra, en dp: abajo se anade el sitio de la sombra. */
    void dentro(View v, int izq, int arriba, int der, int abajo) {
        v.setPadding(px(izq), px(arriba), px(der), px(abajo) + sombraPx);
    }

    LinearLayout.LayoutParams bloque(int arribaDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = px(arribaDp);
        return p;
    }

    /** Boton de cristal de 52 dp de alto: principal (tenido con el acento) o secundario (cristal neutro). */
    Button boton(CharSequence rotulo, boolean principal) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setText(rotulo);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(medio);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(px(52) + sombraPx);
        b.setPadding(px(14), 0, px(14), sombraPx);
        b.setMaxLines(2);
        vestir(b, principal);
        return b;
    }

    /** Colores de un boton segun sea principal o secundario; apagado se ve rebajado. */
    void vestir(Button b, boolean principal) {
        int encima = principal ? k.sobreRelleno : k.sobreBoton;
        b.setBackground(conOnda(k.vidrio(px(16), principal ? k.relleno : k.botonNeutro, true), px(16)));
        int[][] estados = {{-android.R.attr.state_enabled}, {}};
        b.setTextColor(new ColorStateList(estados, new int[]{k.tintaApagada(principal ? k.relleno : k.botonNeutro, encima), encima}));
    }

    /** El cristal con la onda de pulsacion del tema encima, recortada a su forma. */
    Drawable conOnda(JuegoCristal.Vidrio v, float radioPx) {
        GradientDrawable forma = new GradientDrawable();
        forma.setColor(0xFFFFFFFF);
        forma.setCornerRadius(k.retro != null ? k.retro.esquina(radioPx) : radioPx);
        Drawable mascara = v.sombraPx() > 0 ? new InsetDrawable(forma, 0, 0, 0, v.sombraPx()) : forma;
        // Sobre el cristal del acento, la onda que deja leer el rotulo mientras se pulsa
        return new RippleDrawable(ColorStateList.valueOf(v.capa() == k.relleno ? k.ondaRelleno : pal.ripple), v, mascara);
    }

    /** Onda de pulsacion del tema sobre un fondo de ese color con esa esquina. */
    RippleDrawable onda(int base, float radioPx) {
        GradientDrawable contenido = new GradientDrawable();
        contenido.setColor(base);
        contenido.setCornerRadius(radioPx);
        GradientDrawable mascara = new GradientDrawable();
        mascara.setColor(0xFFFFFFFF);
        mascara.setCornerRadius(radioPx);
        return new RippleDrawable(ColorStateList.valueOf(pal.ripple), contenido, mascara);
    }

    /** Enlace de texto con el acento, de 48 dp de alto como poco: una accion secundaria. */
    TextView enlace(CharSequence s) {
        TextView t = texto(s, 15, k.acento, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(px(48));
        t.setMinWidth(px(48));
        t.setPadding(px(12), 0, px(12), 0);
        t.setBackground(onda(0x00000000, px(14)));
        comoBoton(t);
        return t;
    }

    /** Alto, en dp, de la pastilla de un {@link #botonPastilla}: la vista mide 48 para el dedo y la pastilla va centrada. */
    static final int PASTILLA_DP = 28;

    /**
     * Un boton pequeno con forma de pastilla de cristal, para una accion apartada (abandonar la partida): se ve que
     * es un boton (su cristal, su canto y la onda al pulsar) sin competir con los de jugar. La vista mide 48 dp de
     * alto para el dedo; la pastilla, {@link #PASTILLA_DP}, centrada o {@code bajaDp} dp mas abajo (hasta 7: para
     * quedar a la altura de lo que tenga al lado).
     */
    TextView botonPastilla(CharSequence s, int bajaDp) {
        boolean callada = k.minimo && !k.calma;          // en una mesa minima, solo un velo de cristal y el rotulo tenue
        TextView t = texto(s, 13, callada ? k.tenue : k.sobreBoton, true);
        t.setTypeface(medio);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(px(48));
        t.setMinWidth(px(48));
        int borde = (px(48) - px(PASTILLA_DP)) / 2, baja = px(Math.max(0, Math.min(bajaDp, 7)));
        t.setPadding(px(12), 2 * baja, px(12), 0);       // el rotulo, en el centro de la pastilla y no de la vista
        t.setBackground(new InsetDrawable(conOnda(k.vidrio(px(PASTILLA_DP) / 2f, callada ? k.panel : k.botonNeutro, false), px(PASTILLA_DP) / 2f),
                0, borde + baja, 0, borde - baja));
        comoBoton(t);
        return t;
    }

    /** Pastilla pequena de cristal (precio, insignia): fondo redondeado sin sombra. */
    Drawable pastilla(int capa) {
        return k.vidrio(px(999), capa, false);
    }

    /**
     * Los toques que caen en esa vista se quedan en ella (no llegan a lo de debajo) sin convertirla en "pulsable":
     * un fondo, una hoja o un cartel no son botones, y un lector de pantalla no debe ofrecerlos como tales.
     */
    static void pararToques(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View x, android.view.MotionEvent e) { return true; }
        });
    }

    /** Las piezas de un grupo que se lee entero (lo dice la descripcion del grupo): un lector de pantalla no se para en ellas. */
    static void nadaDentro(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    /** Hace que los lectores de pantalla lean la vista como un boton. */
    static void comoBoton(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
    }
}
