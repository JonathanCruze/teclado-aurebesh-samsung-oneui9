package com.aurebesh.teclado;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Las piezas comunes de las pantallas del juego: los colores (todos salen de la {@link AppPalette} del tema del
 * teclado), las medidas, las fabricas de textos y botones y el dibujo de las cartas.
 *
 * <p><b>Las cartas son teclas.</b> Una carta se dibuja como una tecla grande del tema en uso: la cara es el color de
 * la tecla, con el canto del tema si lo tiene (Datapad, Templo Sith, Contraste) y su sombra si la lleva. Lo unico
 * que no sale del tema son los dos tonos que distinguen las cartas de mano, azul para las que suman y rojo para las
 * que restan, y aun esos se corrigen contra la cara de la carta para dar siempre 3:1. La carta doble lleva los dos.
 * Las cartas del mazo principal van sin color, solo con una banda de la tinta del tema.
 *
 * <p>Cada carta ensena su valor grande en cifras normales y, debajo y pequeno, el mismo valor en Aurebesh.
 */
final class JuegoUi {

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** Tipo de dibujo de una carta del mazo principal (las de mano usan {@link JuegoCarta#tipo}). */
    static final int PRINCIPAL = -1;
    /** Proporcion de una carta: ancho / alto. */
    static final float PROPORCION = 5f / 7f;

    private static final int AZUL = 0xFF2F7FE6;
    private static final int ROJO = 0xFFE0454B;

    final Context c;
    final AppPalette pal;
    final float dp;
    final Typeface medio;
    final Typeface negrita;

    // Sobre el fondo de la ventana
    final int fondo;
    final int tinta;             // texto principal sobre el fondo
    final int tenue;             // texto secundario sobre el fondo
    final int acentoFondo;       // el acento como tinta sobre el fondo (>= 3:1)
    final int acentoTextoFondo;  // el acento como texto sobre el fondo (>= 4,5:1)
    final int malFondo;          // rojo de aviso como texto sobre el fondo (>= 4,5:1)
    final int zona;              // relleno del tablero de cada jugador
    final int zonaCanto;
    final int hueco;             // hueco vacio de la mesa
    final int huecoCanto;

    // La carta
    final int cara;
    final int caraTinta;
    final int caraTenue;
    final int caraCanto;
    final float caraCantoPx;
    final int banda;             // banda de las cartas del mazo principal
    final int mas, menos;        // bandas de las cartas que suman y que restan
    final int masTexto, menosTexto;   // los mismos tonos como texto sobre la tarjeta (>= 4,5:1)
    final int dorso;
    final int dorsoMarca;
    final int sombra;            // 0 = el tema no lleva sombra bajo la tecla

    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cifra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glifo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path recorte = new Path();
    private final RectF caja = new RectF();

    JuegoUi(Context c, AppPalette pal) {
        this.c = c;
        this.pal = pal;
        dp = c.getResources().getDisplayMetrics().density;
        medio = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        negrita = Typeface.create("sans-serif", Typeface.BOLD);

        fondo = pal.bg;
        tinta = pal.onBg;
        tenue = pal.onBgSecondary;
        acentoFondo = AppPalette.toward(pal.accent, pal.onBg, 3.0, pal.bg);
        acentoTextoFondo = AppPalette.toward(pal.accent, pal.onBg, 4.5, pal.bg);
        malFondo = AppPalette.toward(ROJO, pal.onBg, 4.5, pal.bg);
        zona = AppPalette.blend(pal.bg, pal.onBg, 0.045f);
        zonaCanto = AppPalette.blend(pal.bg, pal.onBg, 0.16f);
        hueco = AppPalette.blend(pal.bg, pal.onBg, 0.09f);
        huecoCanto = AppPalette.blend(pal.bg, pal.onBg, 0.22f);

        cara = pal.card;
        caraTinta = pal.text;
        caraTenue = pal.secondary;
        // Sin canto en el tema, una linea fina de tinta rebajada recorta la carta sobre el fondo
        caraCanto = pal.cardStroke != 0 ? pal.cardStroke : AppPalette.blend(pal.card, pal.text, 0.24f);
        caraCantoPx = Math.max(1f, (pal.cardStroke != 0 ? Math.max(1f, pal.cardStrokeDp) : 1f) * dp);
        banda = AppPalette.blend(pal.card, pal.text, 0.20f);
        mas = AppPalette.toward(AZUL, pal.text, 3.0, pal.card);
        menos = AppPalette.toward(ROJO, pal.text, 3.0, pal.card);
        masTexto = AppPalette.toward(AZUL, pal.text, 4.5, pal.card);
        menosTexto = AppPalette.toward(ROJO, pal.text, 4.5, pal.card);
        dorso = pal.surface2;
        dorsoMarca = pal.accentInk;
        sombra = pal.theme.shadow ? AppPalette.blend(pal.bg, 0xFF000000, 0.22f) : 0;

        trazo.setStyle(Paint.Style.STROKE);
        cifra.setTypeface(negrita);
        cifra.setTextAlign(Paint.Align.CENTER);
    }

    int px(float dps) { return Math.round(dps * dp); }

    /** True si el sistema tiene las animaciones encendidas ("quitar animaciones" las apaga). */
    static boolean animaciones() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    // ------------------------------------------------------------------ rotulos de carta

    /** El rotulo de una carta de mano: "+3", "−2" o "±4" (con el signo menos tipografico). */
    static String rotulo(JuegoCarta carta) {
        String signo = carta.tipo == JuegoCarta.POSITIVA ? "+" : carta.tipo == JuegoCarta.NEGATIVA ? "\u2212" : "\u00b1";
        return signo + carta.valor;
    }

    /** El rotulo de una carta ya en la mesa: la cifra sola si vino del mazo principal, con su signo si es de mano. */
    static String rotuloMesa(int valor, JuegoCarta carta) {
        if (carta == null) return String.valueOf(valor);
        return (valor < 0 ? "\u2212" : "+") + Math.abs(valor);
    }

    // ------------------------------------------------------------------ dibujo de cartas

    /**
     * Dibuja una carta boca arriba en {@code r}: cara de tecla, banda arriba y abajo segun {@code tipo}
     * ({@link #PRINCIPAL} o un tipo de {@link JuegoCarta}), el rotulo grande y, debajo, el mismo rotulo en Aurebesh.
     */
    void carta(Canvas cv, RectF r, int tipo, String rotulo) {
        float w = r.width(), h = r.height();
        float radio = Math.min(w, h) * 0.11f;
        if (sombra != 0) {
            relleno.setColor(sombra);
            caja.set(r.left, r.top + Math.max(1f, dp), r.right, r.bottom + Math.max(1.5f, 1.5f * dp));
            cv.drawRoundRect(caja, radio, radio, relleno);
        }
        relleno.setColor(cara);
        cv.drawRoundRect(r, radio, radio, relleno);

        // Bandas, recortadas a la forma de la carta
        float alto = h * 0.12f;
        int arriba = tipo == PRINCIPAL ? banda : tipo == JuegoCarta.NEGATIVA ? menos : mas;
        int abajo = tipo == PRINCIPAL ? banda : tipo == JuegoCarta.POSITIVA ? mas : menos;
        int guardado = cv.save();
        recorte.reset();
        recorte.addRoundRect(r, radio, radio, Path.Direction.CW);
        cv.clipPath(recorte);
        relleno.setColor(arriba);
        cv.drawRect(r.left, r.top, r.right, r.top + alto, relleno);
        relleno.setColor(abajo);
        cv.drawRect(r.left, r.bottom - alto, r.right, r.bottom, relleno);
        cv.restoreToCount(guardado);

        trazo.setColor(caraCanto);
        trazo.setStrokeWidth(caraCantoPx);
        float medioCanto = caraCantoPx / 2f;
        caja.set(r.left + medioCanto, r.top + medioCanto, r.right - medioCanto, r.bottom - medioCanto);
        cv.drawRoundRect(caja, radio, radio, trazo);

        // Rotulo grande en cifras normales
        float tam = h * 0.33f;
        cifra.setTextSize(tam);
        float ancho = cifra.measureText(rotulo);
        float max = w * 0.84f;
        if (ancho > max) {
            tam *= max / ancho;
            cifra.setTextSize(tam);
        }
        cifra.setColor(caraTinta);
        Paint.FontMetrics fm = cifra.getFontMetrics();
        float cy = r.top + h * 0.455f;
        cv.drawText(rotulo, r.centerX(), cy - (fm.ascent + fm.descent) / 2f, cifra);

        // El mismo rotulo en Aurebesh, pequeno
        aurebesh(cv, rotulo, r.centerX(), r.top + h * 0.735f, Math.max(4f, h * 0.085f), w * 0.7f, caraTenue);
    }

    /** Dibuja un texto corto en Aurebesh centrado en (cx, cy) con ese alto de letra, encogido si no cabe en maxW. */
    void aurebesh(Canvas cv, String texto, float cx, float cy, float alto, float maxW, int color) {
        float unidades = 0;
        int n = texto.length();
        String[] claves = new String[n];
        for (int i = 0; i < n; i++) {
            char ch = texto.charAt(i);
            String k = ch == '\u2212' ? "-" : String.valueOf(ch);
            claves[i] = Glyphs.has(k) ? k : null;
            if (claves[i] != null) unidades += Glyphs.advance(k);
        }
        if (unidades <= 0) return;
        float anchoPx = unidades * alto / 10f;
        if (anchoPx > maxW) {
            alto *= maxW / anchoPx;
            anchoPx = maxW;
        }
        glifo.setColor(color);
        float x = cx - anchoPx / 2f;
        for (int i = 0; i < n; i++) {
            if (claves[i] == null) continue;
            Glyphs.draw(cv, claves[i], x + Glyphs.lsb(claves[i]) * alto / 10f, cy - alto / 2f, alto, glifo);
            x += Glyphs.advance(claves[i]) * alto / 10f;
        }
    }

    /** Dibuja una carta boca abajo (las de la mano del rival). */
    void dorso(Canvas cv, RectF r) {
        float w = r.width(), h = r.height();
        float radio = Math.min(w, h) * 0.11f;
        relleno.setColor(dorso);
        cv.drawRoundRect(r, radio, radio, relleno);
        trazo.setColor(caraCanto);
        trazo.setStrokeWidth(Math.min(caraCantoPx, Math.max(1f, w * 0.06f)));
        cv.drawRoundRect(r, radio, radio, trazo);
        float m = w * 0.2f;
        if (w >= 10 * dp) {
            trazo.setColor(dorsoMarca);
            trazo.setStrokeWidth(Math.max(1f, w * 0.045f));
            caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
            cv.drawRoundRect(caja, radio * 0.5f, radio * 0.5f, trazo);
        }
        float d = w * 0.16f;
        recorte.reset();
        recorte.moveTo(r.centerX(), r.centerY() - d);
        recorte.lineTo(r.centerX() + d, r.centerY());
        recorte.lineTo(r.centerX(), r.centerY() + d);
        recorte.lineTo(r.centerX() - d, r.centerY());
        recorte.close();
        relleno.setColor(dorsoMarca);
        cv.drawPath(recorte, relleno);
    }

    /** Dibuja un hueco vacio: donde ira una carta de la mesa, o una carta de mano ya gastada. */
    void hueco(Canvas cv, RectF r) {
        float radio = Math.min(r.width(), r.height()) * 0.11f;
        relleno.setColor(hueco);
        cv.drawRoundRect(r, radio, radio, relleno);
        trazo.setColor(huecoCanto);
        trazo.setStrokeWidth(Math.max(1f, dp));
        float m = Math.max(0.5f, dp / 2f);
        caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        cv.drawRoundRect(caja, radio, radio, trazo);
    }

    /** Anillo de seleccion alrededor de una carta, por fuera de {@code r}. */
    void anillo(Canvas cv, RectF r, int color, float grosor) {
        float radio = Math.min(r.width(), r.height()) * 0.11f + grosor;
        trazo.setColor(color);
        trazo.setStrokeWidth(grosor);
        caja.set(r.left - grosor / 2f, r.top - grosor / 2f, r.right + grosor / 2f, r.bottom + grosor / 2f);
        cv.drawRoundRect(caja, radio, radio, trazo);
    }

    // ------------------------------------------------------------------ fabricas de vistas

    /** Texto sobre el fondo o sobre una tarjeta: tamano en sp, color e interlineado de la app. */
    TextView texto(CharSequence s, float sp, int color, boolean fuerte) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (fuerte) t.setTypeface(medio);
        t.setLineSpacing(0, 1.2f);
        return t;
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

    /** Columna con fondo de tarjeta del tema (esquina de 16 dp y su canto si lo tiene). */
    LinearLayout tarjeta() {
        LinearLayout l = columna();
        l.setBackground(pal.cardDrawable(px(16), dp));
        return l;
    }

    LinearLayout.LayoutParams bloque(int arribaDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = px(arribaDp);
        return p;
    }

    /** Boton de 52 dp de alto: principal (relleno de acento) o secundario (superficie del tema). */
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
        b.setMinimumHeight(px(52));
        b.setPadding(px(14), 0, px(14), 0);
        b.setMaxLines(2);
        vestir(b, principal);
        return b;
    }

    /** Colores de un boton segun sea principal o secundario; apagado se ve rebajado. */
    void vestir(Button b, boolean principal) {
        int base = principal ? pal.accent : pal.surface2;
        int encima = principal ? pal.onAccent : pal.text;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(14));
        int[][] estados = {{-android.R.attr.state_enabled}, {}};
        bg.setColor(new ColorStateList(estados, new int[]{AppPalette.blend(pal.bg, base, 0.35f), base}));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(principal ? AppPalette.alpha(pal.onAccent, 0x33) : pal.ripple), bg, null));
        b.setTextColor(new ColorStateList(estados, new int[]{AppPalette.blend(AppPalette.blend(pal.bg, base, 0.35f), encima, 0.55f), encima}));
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
