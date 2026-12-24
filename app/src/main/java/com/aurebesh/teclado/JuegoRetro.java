package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * El acabado del Vintage Board: la mesa de juego de la sala comun de una nave de carga vieja. Toda la pagina es una sola
 * superficie de acero gastado y mate, con su burlete de goma alrededor; todo lo demas esta metido en ella. Nada es cristal.
 *
 * <ul>
 * <li>La zona de cada jugador no es una caja: la marca un canal de luz embutido en el metal, con las esquinas cortadas a
 * 45 grados. En reposo es una linea de pintura vieja que apenas se ve; se enciende en el acento del tema con el turno, en
 * verde para quien gana y en el color del aviso para quien pierde.</li>
 * <li>Las casillas son rebajes poco hondos; las cartas, placas delgadas con el canto de metal y la cara esmaltada: en hueso
 * las del mazo principal y en azul o en rojo las de mano.</li>
 * <li>El total va en un lector embutido: una ventana negra bajo una visera de metal, con los numerales en fosforo del color
 * del acento y unas lineas de barrido quietas. Dentro no hay nada mas que el total, su numero normal y el destello de quien va por delante.</li>
 * <li>El estado es una tesela anunciadora, iluminada por detras; el tanteo, tres teselas pequenas por jugador.</li>
 * <li>Los botones son teclas metidas en su marco (la principal, iluminada) y los accesos, dos pulsadores con bisel.</li>
 * </ul>
 *
 * <p>No se mueve nada. Sus colores siguen al tema del teclado, de una de estas dos maneras ({@link #variante}): con {@link #TEMA}
 * la mesa es del color del fondo del teclado y de el salen el metal, los rebajes y el burlete, mientras que el acento pone la
 * luz y, apagado, la pintura; con {@link #LUCES} los materiales son los de la casa (acero, hueso y oxido) y del tema es solo lo
 * que da luz. En las dos, ganar y perder llevan los colores de los otros tableros. En alto contraste las formas se quedan y
 * los materiales se van: negro, blanco y el acento del tema.
 */
final class JuegoRetro {

    /** Lo que el canal de luz de una zona se aparta de su borde, en dp: menos en una pequena, que tiene sus cartas mas cerca. */
    private static final float MARGEN_MIN_DP = 5f, MARGEN_MAX_DP = 7f, MARGEN_PARTE = 0.028f;
    /** El corte a 45 grados de las esquinas de una zona y de una hoja, en dp, y lo ancho que es el canal. */
    static final float CORTE_DP = 14f;
    private static final float CANAL_DP = 5f;
    /** El burlete que rodea la mesa: lo que se aparta del borde de la pagina, su grueso y el corte de sus esquinas, en dp. */
    private static final float BURLETE_APARTE_DP = 2f, BURLETE_DP = 3.5f, BURLETE_CORTE_DP = 11f;

    /** De donde salen sus colores: la mesa entera, del tema; o solo sus luces, con los materiales de siempre. */
    static final int TEMA = 0, LUCES = 1;
    /** La que se usa. Se lee al hacer la paleta y al construir: quien la cambie tiene que volver a abrir la mesa. */
    static int variante = TEMA;

    private final float dp;
    private final boolean contraste, oscuro;

    // Los materiales, opacos
    final int mesa, mesaLuz;                     // el acero de la mesa, y donde le da la luz
    final int marco, marcoLuz, marcoSombra;      // el metal de lo que sobresale, y sus dos biseles
    final int chapa, chapaViva;                  // la zona de un jugador y la de quien tiene el turno
    final int hoja;                              // la placa de una hoja o de un cartel
    final int hueco, huecoSombra, huecoLuz;      // un rebaje: su fondo, su borde de arriba y el de abajo
    final int ficha, fichaCanto, fichaTinta;     // el esmalte hueso de una carta, su canto y lo escrito en el
    final int tecla, teclaTinta;                 // la tecla secundaria y los pulsadores
    final int metal, metalSombra;                // el canto de cartas, biseles y remaches
    final int oxido;                             // la pintura vieja: solo adorno
    private final int oxidoLinea;                // la linea fina que acompana a la franja
    private final int goma, canalFondo, canalReposo, canalVivo;     // el burlete y el canal: su ranura, en reposo y con la luz dentro
    private final int ranura;                    // el hueco en el que van metidas las teclas
    private final int dorso, apagada;            // la cara de una carta boca abajo y el vidrio de una tesela sin luz
    private final int brillo, sombra;            // la luz que pega en el metal y la sombra que hace, sin su transparencia
    private final float fuerza;                  // cuanto se nota esa luz: mas, cuando la mesa es casi negra
    // Lo que da luz
    final int visor, visorTinta, visorTenue;     // el lector y sus dos fuerzas: encendido y a media luz
    final int visorTurno;                        // la tesela de quien tiene el turno
    private final int tintaLuz;                  // lo escrito sobre una tesela encendida
    final int visorMal, visorBien, visorNeutro;  // el aviso, lo que sale bien y lo que no es ni una cosa ni otra
    // El canal de una zona, encendido: turno, bien y mal
    final int filoTurno, filoBien, filoMal;
    final int filete;                            // la linea que parte una carta doble
    final int rombo;                             // el del dorso de una carta

    private final boolean luzJusta;              // la luz de una lampara no llega a 3:1 con la mesa

    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG), trazo = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF caja = new RectF(), cara = new RectF(), interior = new RectF();
    private final Path forma = new Path(), recorte = new Path();
    private final Matrix encaje = new Matrix();
    private final Paint borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient hundido, saliente, metalUnidad, sombraVisera, luzTecla, esmalteLuz;
    private final RadialGradient lumbre;

    JuegoRetro(AppPalette pal, float dp) {
        this.dp = dp;
        contraste = Themes.CONTRASTE.id.equals(pal.themeId);
        oscuro = pal.dark;
        if (contraste) {
            mesa = mesaLuz = pal.bg | 0xFF000000;
            marco = marcoLuz = marcoSombra = 0xFF000000;
            chapa = chapaViva = hoja = 0xFF161616;
            hueco = 0xFF000000;
            huecoSombra = huecoLuz = 0xFF8C8C8C;
            ficha = 0xFFFFFFFF;
            fichaCanto = 0xFFB0B0B0;
            fichaTinta = 0xFF000000;
            tecla = 0xFFFFFFFF;
            teclaTinta = 0xFF000000;
            metal = metalSombra = 0xFFFFFFFF;
            oxido = goma = canalFondo = 0xFF000000;
            canalReposo = 0xFF8C8C8C;
            visor = 0xFF000000;
            visorTinta = 0xFFFFFFFF;
            visorTenue = 0xFFD6D6D6;
            visorMal = 0xFFFF8A80;
            visorBien = 0xFF7BE0A0;
            visorNeutro = 0xFFFFFFFF;
            filete = 0xFFFFFFFF;
            filoTurno = visorTurno = pal.accent;
            filoBien = visorBien;
            filoMal = visorMal;
            rombo = pal.accent;
            oxidoLinea = canalVivo = ranura = 0xFF000000;
            dorso = 0xFF161616;
            apagada = visor;
            brillo = 0xFFFFFFFF;
            sombra = 0xFF000000;
            fuerza = 1f;
            tintaLuz = 0xFF000000;
        } else {
            Themes.Theme t = Themes.byId(pal.themeId);   // el tema de verdad: la paleta que llega ya es la de la mesa
            boolean suya = variante == TEMA, negra = suya && casiNegro(t.bg);
            int metalico = suya ? metalDe(t, oscuro) : 0;
            mesa = pal.bg;
            marco = pal.theme.specialBg;
            chapa = pal.theme.keyBg;
            metal = pal.theme.keyStroke;
            ficha = pal.theme.preview;
            fichaTinta = pal.theme.previewText;
            visor = pal.theme.pressed;
            visorTinta = pal.theme.glow;
            brillo = suya && oscuro ? AppPalette.blend(0xFFFFFFFF, t.accent, 0.22f) : 0xFFFFFFFF;
            sombra = !oscuro ? suya ? AppPalette.blend(t.glyph, 0xFF000000, 0.35f) : 0xFF1F2427 : 0xFF000000;
            fuerza = negra ? 1.9f : 1f;
            mesaLuz = AppPalette.blend(mesa, brillo, oscuro ? negra ? 0.045f : 0.03f : suya ? 0.30f : 0.12f);
            marcoLuz = AppPalette.blend(marco, 0xFFF1F4F4, oscuro ? 0.42f : 0.38f);
            marcoSombra = AppPalette.blend(marco, 0xFF000000, oscuro ? 0.70f : 0.52f);
            chapaViva = AppPalette.blend(chapa, brillo, oscuro ? negra ? 0.025f : 0.008f : suya ? 0.40f : 0.18f);
            hoja = AppPalette.blend(chapa, brillo, oscuro ? negra ? 0.025f : 0.008f : suya ? 0.50f : 0.30f);
            if (negra) {
                // Sobre un negro no hay sombra que valga: el rebaje se hunde del todo y lo que se ve es su canto, del color del
                // trazo de las teclas de ese tema
                hueco = AppPalette.blend(mesa, 0xFF000000, 0.55f);
                huecoSombra = t.keyStroke;
                huecoLuz = AppPalette.blend(t.keyStroke, t.accent, 0.22f);
            } else if (suya) {
                hueco = oscuro ? AppPalette.blend(mesa, 0xFF000000, 0.40f) : AppPalette.blend(chapa, t.glyph, 0.20f);
                huecoSombra = AppPalette.blend(chapa, sombra, oscuro ? 0.85f : 0.48f);
                huecoLuz = AppPalette.blend(chapa, brillo, oscuro ? 0.26f : 0.80f);
            } else {
                hueco = AppPalette.blend(chapa, 0xFF000000, oscuro ? 0.33f : 0.12f);
                huecoSombra = AppPalette.blend(chapa, 0xFF000000, oscuro ? 0.80f : 0.45f);
                huecoLuz = AppPalette.blend(chapa, 0xFFFFFFFF, oscuro ? 0.26f : 0.75f);
            }
            metalSombra = AppPalette.blend(metal, 0xFF000000, 0.55f);
            if (suya) {
                fichaCanto = oscuro ? AppPalette.blend(metal, 0xFF000000, 0.06f) : metal;
                // Las teclas que no son la principal, como las de ese teclado: en los claros, su color de tecla; en los oscuros, un metal
                // con mas cuerpo que ella, que casi no se separa del fondo
                tecla = oscuro ? AppPalette.blend(mesa, metalico, 0.20f) : t.keyBg;
                teclaTinta = AppPalette.toward(t.glyph, oscuro ? 0xFFFFFFFF : 0xFF000000, 5.5, tecla);
                // La pintura vieja: el acento, comido por los anos
                oxido = pintura(t.accent, oscuro);
                oxidoLinea = oscuro ? AppPalette.blend(ficha, mesa, 0.28f) : AppPalette.blend(metal, mesa, 0.35f);
                goma = negra ? AppPalette.blend(mesa, metalico, 0.15f) : oscuro ? AppPalette.blend(mesa, 0xFF000000, 0.60f) : AppPalette.blend(t.glyph, mesa, 0.22f);
                ranura = oscuro ? AppPalette.blend(mesa, 0xFF000000, 0.65f) : AppPalette.blend(t.glyph, 0xFF000000, 0.25f);
                canalFondo = oscuro ? ranura : AppPalette.blend(mesa, sombra, 0.62f);
                canalReposo = AppPalette.blend(oxido, canalFondo, oscuro ? 0.18f : 0f);
                dorso = oscuro ? AppPalette.blend(mesa, metalico, 0.17f) : AppPalette.blend(t.glyph, 0xFF000000, 0.10f);
                apagada = AppPalette.blend(visor, metalico, 0.05f);
                filete = AppPalette.blend(0xFFFFFFFF, ficha, 0.5f);
                tintaLuz = AppPalette.blend(0xFF000000, t.accent, 0.07f);
            } else {
                fichaCanto = oscuro ? 0xFF848D92 : 0xFF7A8388;
                tecla = oscuro ? 0xFF3C4348 : 0xFFF1EADA;
                teclaTinta = oscuro ? 0xFFF1EADA : fichaTinta;
                oxido = oscuro ? 0xFFA04E30 : 0xFFAE5836;
                oxidoLinea = oscuro ? 0xFFB9B3A4 : 0xFFF4EEDF;
                goma = oscuro ? 0xFF0E1011 : 0xFF41484C;
                ranura = oscuro ? 0xFF0C0E0F : 0xFF33393D;
                canalFondo = oscuro ? 0xFF0F1112 : 0xFF3A4145;
                canalReposo = oscuro ? 0xFF6E3C2A : 0xFF9C5A40;
                dorso = oscuro ? 0xFF2F3539 : 0xFF3D454A;
                apagada = oscuro ? 0xFF131516 : 0xFF1C2022;
                filete = 0xFFEDE6D6;
                tintaLuz = 0xFF17110A;
            }
            // Con la mesa clara la luz es color sobre claro, no brillo sobre negro: su ranura tambien se aclara
            canalVivo = oscuro ? canalFondo : AppPalette.blend(mesa, sombra, 0.22f);
            visorTenue = AppPalette.toward(AppPalette.blend(visor, visorTinta, 0.60f), visorTinta, 5.6, AppPalette.blend(visor, visorTinta, 0.10f));
            // En el vidrio, que siempre es negro, el bien y el aviso que los otros tableros llevan sobre fondo oscuro
            visorMal = MAL_OSCURO;
            visorBien = BIEN_OSCURO;
            visorNeutro = suya ? AppPalette.blend(0xFFE9E3D5, ficha, 0.75f) : 0xFFE9E3D5;
            // Alrededor de una zona, los mismos que alli: el acento lo justo de claro para verse, y el bien y el aviso
            visorTurno = fosforo(t.accent, tintaLuz, 5.1);
            filoTurno = oscuro ? fosforo(t.accent, chapa, 3.3) : AppPalette.toward(t.accent, 0xFF000000, 3.1, chapa, mesa);
            filoBien = oscuro ? BIEN_OSCURO : BIEN_CLARO;
            filoMal = oscuro ? MAL_OSCURO : MAL_CLARO;
            rombo = suya ? fosforo(oxido, dorso, 3.5) : AppPalette.toward(oscuro ? 0xFFC8663D : 0xFFD98A62, 0xFFFFFFFF, 3.5, dorso);
        }
        luzJusta = !contraste && AppPalette.contrast(visorTinta, mesa) < 3.0;
        trazo.setStyle(Paint.Style.STROKE);
        borde.setStyle(Paint.Style.STROKE);
        float[] alto = {0f, 0.08f, 0.5f, 0.92f, 1f};
        hundido = new LinearGradient(0f, 0f, 0f, 1f, new int[]{huecoSombra, AppPalette.alpha(huecoSombra, 0x8C), AppPalette.alpha(huecoSombra, 0x73),
                AppPalette.alpha(huecoLuz, 0x66), huecoLuz}, new float[]{0f, 0.06f, 0.92f, 0.96f, 1f}, Shader.TileMode.CLAMP);
        saliente = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x80FFFFFF, 0x33FFFFFF, 0x0AFFFFFF, 0x00000000, 0x59000000}, alto, Shader.TileMode.CLAMP);
        metalUnidad = new LinearGradient(0f, 0f, 0f, 1f, new int[]{marcoLuz, marco, AppPalette.blend(marco, marcoSombra, 0.45f)}, new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP);
        sombraVisera = new LinearGradient(0f, 0f, 0f, 1f, 0xE6000000, 0x00000000, Shader.TileMode.CLAMP);
        luzTecla = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x59FFFFFF, 0x1AFFFFFF, 0x00FFFFFF, 0x00000000, 0x1F000000}, new float[]{0f, 0.12f, 0.3f, 0.75f, 1f}, Shader.TileMode.CLAMP);
        esmalteLuz = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x26FFFFFF, 0x0DFFFFFF, 0x00FFFFFF}, new float[]{0f, 0.14f, 0.26f}, Shader.TileMode.CLAMP);
        lumbre = new RadialGradient(0f, 0f, 1f, new int[]{AppPalette.alpha(visorTinta, 0x30), AppPalette.alpha(visorTinta, 0x17), visorTinta & 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
    }

    // ------------------------------------------------------------------ la paleta

    /** El color de ganar y el de aviso de los tres tableros, sobre fondo oscuro y sobre fondo claro. */
    static final int BIEN_OSCURO = 0xFF7BE0A0, BIEN_CLARO = 0xFF1B7A43, MAL_OSCURO = 0xFFFF8A80, MAL_CLARO = 0xFFC62828;

    /**
     * Los colores de la mesa, con la forma de un tema (y el nombre del que lo pide). Con {@link #TEMA}, el fondo del teclado, su
     * tinta y su acento, y un metal tenido de ellos. Con {@link #LUCES}, los materiales de la casa: acero carbon con lo escrito en
     * hueso para los temas oscuros, hueso y gris claro con lo escrito en acero para los claros; del tema, el acento. El de alto
     * contraste se queda con los suyos.
     */
    static AppPalette paleta(AppPalette de) {
        if (Themes.CONTRASTE.id.equals(de.themeId)) return de;
        Themes.Theme t = de.theme;
        if (variante == TEMA) return paletaDelTema(t, de.dark);
        return new AppPalette(de.dark
                ? new Themes.Theme(t.id, t.name, 0xFF22262A, 0xFF25292C, 0xFF8B949A, 0xFFEDE6D6, fosforo(t.accent, 0xFF0A0B0B, FOSFORO), 0xFFEDE6D6,
                        t.accent, t.onAccent, 0xFF535C62, 0xFF25292C, 0xFF0A0B0B, 0xFFE9E0CC, 0xFF1D2123, 0xFF1D2123, 0xFFB5B4AC, t.radiusDp, false)
                : new Themes.Theme(t.id, t.name, 0xFFCBC8BE, 0xFFD3D0C6, 0xFF7D868B, 0xFF1F2427, fosforo(t.accent, 0xFF0B0C0C, FOSFORO), 0xFF1F2427,
                        t.accent, t.onAccent, 0xFF626C72, 0xFFD3D0C6, 0xFF0B0C0C, 0xFFF9F4E7, 0xFF1D2123, 0xFF1D2123, 0xFF4A5256, t.radiusDp, false));
    }

    private static AppPalette paletaDelTema(Themes.Theme t, boolean oscuro) {
        boolean negra = casiNegro(t.bg);
        int metalico = metalDe(t, oscuro);
        int chapa = AppPalette.blend(t.bg, oscuro ? metalico : 0xFFFFFFFF, !oscuro ? 0.10f : negra || AppPalette.luminance(t.bg) > 0.01 ? 0.05f : 0.09f);
        int metal = oscuro ? AppPalette.blend(metalico, 0xFF000000, 0.22f) : AppPalette.blend(metalico, t.bg, 0.22f);
        int marco = oscuro ? AppPalette.blend(t.bg, metalico, 0.42f) : metalico;
        int vidrio = AppPalette.blend(0xFF000000, t.accent, 0.045f);
        // La cara de una carta: en los claros, la de una tecla de ese teclado; en los oscuros, donde una tecla es casi tan oscura como
        // un rebaje, el hueso tirando a la tinta del tema (una tinta roja tine mucho antes que una azul: de esa, un punto nada mas)
        int ficha = oscuro ? AppPalette.blend(0xFFF4F1EA, t.glyph, AppPalette.luminance(t.glyph) > 0.4 ? 0.45f : 0.11f) : t.keyBg;
        int tinta = oscuro ? AppPalette.blend(t.bg, 0xFF000000, 0.10f) : AppPalette.toward(t.glyph, 0xFF000000, 6.8, ficha);     // (con margen: la carta de quien se planto se oscurece)
        return new AppPalette(new Themes.Theme(t.id, t.name, t.bg, chapa, metal, t.glyph, fosforo(t.accent, vidrio, FOSFORO), t.glyph,
                t.accent, t.onAccent, marco, chapa, vidrio, ficha, tinta, tinta, t.hint, t.radiusDp, false));
    }

    /** El contraste de los numerales del lector, encendidos, con su vidrio. */
    private static final double FOSFORO = 6.6;

    /** True si sobre ese fondo ya no cabe una sombra que se note: es casi negro. */
    private static boolean casiNegro(int bg) { return AppPalette.luminance(bg) < 0.005; }

    /** El metal de la mesa de ese tema: un gris con algo de su acento o, en los claros, su tinta aclarada. */
    private static int metalDe(Themes.Theme t, boolean oscuro) {
        return oscuro ? AppPalette.blend(0xFFB4BCC2, t.accent, 0.20f) : AppPalette.blend(t.glyph, t.bg, 0.34f);
    }

    /** Ese color con mas luz y el mismo tono hasta dar ese contraste sobre {@code fondo}, que es oscuro: primero mas vivo y, si no basta, mas palido. */
    static int fosforo(int color, int fondo, double minimo) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        if (AppPalette.luminance(color) < 0.04) {        // un acento que es casi tinta: subido tal cual saldria mucho mas vivo de lo que es
            hsv[1] *= 0.62f;
            minimo *= 1.35;
        }
        int c = color | 0xFF000000;
        while (AppPalette.contrast(c, fondo) < minimo && (hsv[2] < 1f || hsv[1] > 0f)) {
            if (hsv[2] < 1f) hsv[2] = Math.min(1f, hsv[2] + 0.01f);
            else hsv[1] = Math.max(0f, hsv[1] - 0.01f);
            c = android.graphics.Color.HSVToColor(hsv);
        }
        return c;
    }

    /** Ese color como pintura vieja: el mismo tono, mas apagado y mas hondo. */
    private static int pintura(int color, boolean oscuro) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        hsv[1] *= 0.86f;
        hsv[2] = oscuro ? hsv[2] * 0.66f : Math.min(0.80f, Math.max(0.42f, hsv[2]));
        return android.graphics.Color.HSVToColor(hsv);
    }

    /** El esmalte de las cartas que suman (azul) y de las que restan (rojo: carmin, lejos del oxido), en una mesa oscura o en una clara. */
    static int esmalte(boolean oscuro, boolean suma) { return suma ? oscuro ? 0xFF3D72C6 : 0xFF28589C : oscuro ? 0xFFD43B42 : 0xFFAE2430; }

    /** La luz que pega en el metal, con esa transparencia (de 0 a 255). */
    private int luz(int a) { return AppPalette.alpha(brillo, Math.min(255, Math.round(a * fuerza))); }

    /** Su sombra, con esa transparencia. */
    private int sombra(int a) { return AppPalette.alpha(sombra, a); }

    // ------------------------------------------------------------------ formas y pinceles

    private void encajar(Shader s, RectF r) {
        encaje.setScale(Math.max(1f, r.width()), Math.max(1f, r.height()));
        encaje.postTranslate(r.left, r.top);
        s.setLocalMatrix(encaje);
    }

    private RectF inset(RectF r, float m) {
        interior.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        return interior;
    }

    /** Deja en {@code p} el rectangulo {@code r}, metido {@code m} px hacia dentro, con las cuatro esquinas cortadas a 45 grados ({@code c}: el corte de {@code r}). */
    private static Path placa(Path p, RectF r, float m, float c) {
        float l = r.left + m, t = r.top + m, d = r.right - m, b = r.bottom - m;
        // Al meterse hacia dentro, el corte mengua lo justo para que la linea sea paralela a la de fuera
        c = Math.max(0f, Math.min(c - m * 0.586f, Math.min(d - l, b - t) / 2f));
        p.rewind();
        p.moveTo(l + c, t);
        p.lineTo(d - c, t);
        p.lineTo(d, t + c);
        p.lineTo(d, b - c);
        p.lineTo(d - c, b);
        p.lineTo(l + c, b);
        p.lineTo(l, b - c);
        p.lineTo(l, t + c);
        p.close();
        return p;
    }

    private void relleno(Canvas cv, RectF r, float m, float c, int color) {
        lleno.setColor(color);
        cv.drawPath(placa(forma, r, m, c), lleno);
    }

    /** Una linea de ese grosor por dentro del borde de {@code r} metido {@code m} px. */
    private void linea(Canvas cv, RectF r, float m, float c, int color, float grosor) {
        trazo.setColor(color);
        trazo.setStrokeWidth(grosor);
        cv.drawPath(placa(forma, r, m + grosor / 2f, c), trazo);
    }

    /** El borde de {@code r} con la luz (o la sombra) de un bisel: de un color arriba a otro abajo, sin cortes. */
    private void canto(Canvas cv, RectF r, float m, float c, LinearGradient de, float grosor) {
        encajar(de, r);
        borde.setShader(de);
        borde.setStrokeWidth(grosor);
        cv.drawPath(placa(forma, r, m + grosor / 2f, c), borde);
    }

    private void degradado(Canvas cv, Path p, Shader s) {
        luz.setShader(s);
        luz.setAlpha(255);
        cv.drawPath(p, luz);
    }

    /** Un remache: una cabeza lisa y baja. */
    private void remache(Canvas cv, float x, float y, float radio) {
        lleno.setColor(AppPalette.alpha(marcoSombra, oscuro ? 0xE6 : 0x99));
        cv.drawCircle(x, y + 0.5f * dp, radio + 0.5f * dp, lleno);
        caja.set(x - radio, y - radio, x + radio, y + radio);
        encajar(metalUnidad, caja);
        luz.setShader(metalUnidad);
        luz.setAlpha(255);
        cv.drawCircle(x, y, radio, luz);
    }

    // ------------------------------------------------------------------ la mesa

    private Paint grano;                                 // el cepillado del acero: un mapa de bits pequeno que se repite
    private final Path costuras = new Path(), rocesHondos = new Path(), rocesLuz = new Path(), pintura = new Path(), hueso = new Path(), saltada = new Path();
    private float mesaW, mesaH;
    private final RectF mesaLibre = new RectF();
    private boolean mesaJuntos;

    /** El grano del acero, rayado de lado a lado: tan leve que no le quita nada a lo escrito. */
    private void cepillar(Canvas cv, Path donde) {
        if (contraste) return;
        if (grano == null) {
            int n = 128;
            int[] px = new int[n * n];
            Random azar = new Random(7);
            for (int y = 0; y < n; y++) {
                int v = 0;
                for (int x = 0; x < n; x++) {
                    if (x == 0 || azar.nextInt(14) == 0) v = azar.nextInt(100);
                    int a = v < 22 ? oscuro ? 9 : 5 : v > 74 ? oscuro ? 5 : 14 : 0;
                    px[y * n + x] = v < 22 ? a << 24 : luz(a);
                }
            }
            Bitmap b = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
            BitmapShader s = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            Matrix m = new Matrix();
            m.setScale(Math.max(1f, dp * 1.6f), Math.max(1f, dp * 0.4f));
            s.setLocalMatrix(m);
            grano = new Paint(Paint.FILTER_BITMAP_FLAG);
            grano.setShader(s);
        }
        if (donde == null) cv.drawPaint(grano);
        else cv.drawPath(donde, grano);
    }

    /**
     * La mesa entera, de borde a borde: su grano, el burlete que la rodea, las costuras de sus planchas, la franja pintada y
     * los roces de los anos. {@code libre}: el sitio del tanteo entre las dos zonas, donde la franja se corta; o, con las zonas
     * una junto a otra ({@code juntos}), la rendija entre las dos, que la franja recorre de arriba abajo. Vacio: sin franja.
     */
    void mesa(Canvas cv, float w, float h, RectF libre, boolean juntos) {
        if (contraste || w <= 0f || h <= 0f) return;
        if (w != mesaW || h != mesaH || juntos != mesaJuntos || !mesaLibre.equals(libre)) trazarMesa(w, h, libre, juntos);
        cepillar(cv, null);
        // Las costuras: una ranura con su luz debajo
        trazo.setStrokeWidth(Math.max(1f, 0.9f * dp));
        cv.save();
        cv.translate(0.9f * dp, 0.9f * dp);
        trazo.setColor(luz(oscuro ? 0x14 : 0x80));
        cv.drawPath(costuras, trazo);
        cv.restore();
        trazo.setColor(sombra(oscuro ? 0x99 : 0x4D));
        cv.drawPath(costuras, trazo);
        // La pintura vieja, con sus desconchones
        lleno.setColor(oxido);
        cv.drawPath(pintura, lleno);
        lleno.setColor(oxidoLinea);
        cv.drawPath(hueso, lleno);
        // Los roces
        trazo.setStrokeWidth(Math.max(1f, 0.5f * dp));
        trazo.setColor(sombra(oscuro ? 0x40 : 0x1F));
        cv.drawPath(rocesHondos, trazo);
        trazo.setColor(luz(oscuro ? 0x2E : 0x80));
        cv.drawPath(rocesLuz, trazo);
        // El burlete, y el canto de la mesa por fuera
        float a = BURLETE_APARTE_DP * dp, g = BURLETE_DP * dp, c = BURLETE_CORTE_DP * dp;
        caja.set(0f, 0f, w, h);
        cara.set(caja);
        trazo.setColor(luz(oscuro ? 0x33 : 0x99));
        trazo.setStrokeWidth(Math.max(1f, 0.8f * dp));
        cv.drawPath(placa(forma, cara, a + g + 0.4f * dp, c), trazo);
        trazo.setColor(goma);
        trazo.setStrokeWidth(g);
        cv.drawPath(placa(forma, cara, a + g / 2f, c), trazo);
        trazo.setColor(luz(oscuro ? 0x26 : 0x33));
        trazo.setStrokeWidth(Math.max(1f, 0.7f * dp));
        cv.drawPath(placa(forma, cara, a + g * 0.36f, c), trazo);
    }

    /** Prepara los trazados de la mesa para ese tamano: una sola vez, y siempre los mismos (el azar lleva semilla). */
    private void trazarMesa(float w, float h, RectF libre, boolean juntos) {
        mesaW = w;
        mesaH = h;
        mesaLibre.set(libre);
        mesaJuntos = juntos;
        costuras.rewind();
        rocesHondos.rewind();
        rocesLuz.rewind();
        pintura.rewind();
        hueso.rewind();
        saltada.rewind();
        Random azar = new Random(20);
        float borde = (BURLETE_APARTE_DP + BURLETE_DP) * dp + 1f, g = 7f * dp;
        if (!libre.isEmpty() && !juntos) {
            float cy = libre.centerY(), aire = 14f * dp;
            tramo(borde, libre.left - aire, cy, g, false, azar);
            tramo(libre.right + aire, w - borde, cy, g, true, azar);
        } else if (!libre.isEmpty()) {
            float cx = libre.centerX(), q = Math.min(3f * dp, libre.width() * 0.2f);
            costuras.moveTo(cx, borde);
            costuras.lineTo(cx, h - borde);
            pintura.moveTo(cx - q, libre.top + q);
            pintura.lineTo(cx + q, libre.top - q);
            pintura.lineTo(cx + q, libre.bottom - q);
            pintura.lineTo(cx - q, libre.bottom + q);
            pintura.close();
            for (int i = 0; i < 9; i++) desconchon(cx + (azar.nextBoolean() ? -q : q), libre.top + azar.nextFloat() * libre.height(), 2.2f * dp, azar);
        }
        // Donde salto la pintura se ve el metal: se quita de la franja aqui, de una vez
        pintura.op(saltada, Path.Op.DIFFERENCE);
        hueso.op(saltada, Path.Op.DIFFERENCE);
        // Donde se apoyan las manos: abajo y a los lados
        for (int i = 0; i < 26; i++) {
            float x, y;
            if (i < 16) {
                x = azar.nextFloat() * w;
                y = h - (0.02f + 0.30f * azar.nextFloat() * azar.nextFloat()) * h;
            } else {
                x = azar.nextBoolean() ? azar.nextFloat() * 0.18f * w : w - azar.nextFloat() * 0.18f * w;
                y = azar.nextFloat() * h;
            }
            float largo = (8f + 26f * azar.nextFloat()) * dp, giro = (azar.nextFloat() - 0.5f) * 1.1f;
            Path en = i % 3 == 0 ? rocesHondos : rocesLuz;
            en.moveTo(x, y);
            en.quadTo(x + largo * 0.5f, y + largo * giro * 0.35f, x + largo, y + largo * giro);
        }
    }

    /** Un tramo de la franja pintada, de un lado de la mesa al tanteo: oxido y, debajo, una linea fina de hueso; el lado del tanteo, a 45 grados. */
    private void tramo(float x0, float x1, float cy, float g, boolean derecha, Random azar) {
        if (x1 - x0 < 24f * dp) return;
        float a = cy - g * 0.9f, b = a + g, fino = 1.6f * dp, c = b + 2.6f * dp, ab = c + fino - a;
        // El corte sigue de la franja a la linea: las dos acaban en la misma diagonal
        if (derecha) {
            cuadro(pintura, x0 + ab, x1, x0 + ab - g, a, b, false);
            cuadro(hueso, x0 + ab - (c - a), x1, x0, c, c + fino, false);
        } else {
            cuadro(pintura, x0, x1 - ab, x1 - ab + g, a, b, true);
            cuadro(hueso, x0, x1 - ab + (c - a), x1, c, c + fino, true);
        }
        int n = Math.round((x1 - x0) / (19f * dp));
        for (int i = 0; i < n; i++) desconchon(x0 + azar.nextFloat() * (x1 - x0 - ab), azar.nextInt(3) == 0 ? b : a, 2.6f * dp, azar);
        for (int i = 0; i < n / 3; i++) desconchon(x0 + azar.nextFloat() * (x1 - x0 - ab), c + fino, 1.6f * dp, azar);
    }

    /** Un cuadrilatero con un lado recto y el otro a 45 grados. */
    private static void cuadro(Path p, float x0, float x1, float x2, float a, float b, boolean corteDerecho) {
        if (corteDerecho) {
            p.moveTo(x0, a);
            p.lineTo(x1, a);
            p.lineTo(x2, b);
            p.lineTo(x0, b);
        } else {
            p.moveTo(x1, a);
            p.lineTo(x0, a);
            p.lineTo(x2, b);
            p.lineTo(x1, b);
        }
        p.close();
    }

    /** Un sitio donde salto la pintura: un poligono pequeno y sin forma. */
    private void desconchon(float x, float y, float radio, Random azar) {
        int n = 6;
        float rx = radio * (0.6f + 1.3f * azar.nextFloat()), ry = radio * (0.35f + 0.5f * azar.nextFloat());
        for (int i = 0; i < n; i++) {
            double g = 2 * Math.PI * i / n;
            float f = 0.6f + 0.4f * azar.nextFloat(), px = x + (float) Math.cos(g) * rx * f, py = y + (float) Math.sin(g) * ry * f;
            if (i == 0) saltada.moveTo(px, py);
            else saltada.lineTo(px, py);
        }
        saltada.close();
    }

    // ------------------------------------------------------------------ zonas y hojas

    /** Lo que el canal de luz se aparta del borde de esa zona, en px. */
    private float margen(RectF r) { return Math.max(MARGEN_MIN_DP * dp, Math.min(MARGEN_MAX_DP * dp, Math.min(r.width(), r.height()) * MARGEN_PARTE)); }

    /**
     * La zona de un jugador: el mismo metal de la mesa, limpio, dentro de su canal de luz. {@code filo}: el color del canal
     * (0 = apagado) y su grosor.
     */
    private void zona(Canvas cv, RectF r, int color, int filo, float filoPx) {
        float c = CORTE_DP * dp, m = margen(r);
        if (contraste) {
            relleno(cv, r, 0f, c, color);
            if (filo != 0) linea(cv, r, m - 0.75f * dp, c, filo, filoPx);
            else linea(cv, r, m - 0.75f * dp, c, canalReposo, Math.max(1f, 1.25f * dp));
            return;
        }
        relleno(cv, r, m, c, color);
        cepillar(cv, forma);
        if (r.height() >= 200f * dp) {                   // un remache en cada esquina que deja libre el corte
            float q = 3f * dp, t = 1.9f * dp;
            remache(cv, r.left + q, r.top + q, t);
            remache(cv, r.right - q, r.top + q, t);
            remache(cv, r.left + q, r.bottom - q, t);
            remache(cv, r.right - q, r.bottom - q, t);
        }
        canal(cv, r, m + 0.25f * dp, c, filo, filoPx);
    }

    /** El canal de luz: la ranura en el metal, con su labio iluminado por abajo, y la luz dentro. Encendido, algo se derrama por el metal. */
    private void canal(Canvas cv, RectF r, float m, float c, int color, float grosor) {
        float ancho = CANAL_DP * dp;
        placa(forma, r, m, c);
        if (color != 0) {
            trazo.setColor(AppPalette.alpha(color, oscuro ? 0x0A : 0x0F));
            // Muchas pasadas muy tenues: se apaga sin escalones, y justo en el borde de la vista
            for (float mas = 2f * m - ancho; mas > 0f; mas -= 1.1f * dp) {
                trazo.setStrokeWidth(ancho + mas);
                cv.drawPath(forma, trazo);
            }
        }
        cv.save();
        cv.translate(0f, 0.9f * dp);
        trazo.setColor(luz(oscuro ? 0x2B : 0xB3));
        trazo.setStrokeWidth(ancho);
        cv.drawPath(forma, trazo);
        cv.restore();
        trazo.setColor(color != 0 ? canalVivo : oscuro ? canalFondo : AppPalette.blend(mesa, canalFondo, 0.42f));
        trazo.setStrokeWidth(ancho);
        cv.drawPath(forma, trazo);
        if (color == 0) {
            trazo.setColor(canalReposo);
            trazo.setStrokeWidth(Math.max(1f, 1.3f * dp));
            cv.drawPath(forma, trazo);
            return;
        }
        trazo.setColor(AppPalette.alpha(color, oscuro ? 0x59 : 0x80));
        cv.drawPath(forma, trazo);
        trazo.setColor(color);
        trazo.setStrokeWidth(oscuro ? grosor : Math.min(ancho, grosor * 1.35f));      // (sobre claro la luz es el color: llena casi toda la ranura)
        cv.drawPath(forma, trazo);
        trazo.setColor(AppPalette.alpha(0xFFFFFFFF, oscuro ? 0x8C : 0x40));      // el alma de la luz
        trazo.setStrokeWidth(Math.max(1f, grosor * 0.28f));
        cv.drawPath(forma, trazo);
    }

    /** Una hoja o un cartel: una placa de la misma mesa que se levanta, con su canto y su canal de luz. */
    private void hoja(Canvas cv, RectF r, int color, boolean conSombra, int filo, float filoPx) {
        float c = CORTE_DP * dp, m = 3.6f * dp;
        if (contraste) {
            relleno(cv, r, 0f, c, color);
            linea(cv, r, 0f, c, filo != 0 ? filo : 0xFFFFFFFF, 2f * dp);
            return;
        }
        if (conSombra) {
            lleno.setColor(sombra(oscuro ? 0x8C : 0x59));
            caja.set(r.left + dp, r.top + 2f * dp, r.right - dp, r.bottom + 3f * dp);
            cv.drawPath(placa(forma, caja, 0f, c), lleno);
        }
        relleno(cv, r, 0f, c, color);
        cepillar(cv, forma);
        linea(cv, r, 0f, c, marcoSombra, Math.max(1f, 0.8f * dp));
        canto(cv, r, 0.8f * dp, c, saliente, Math.max(1f, 1.2f * dp));
        placa(forma, r, m + 0.5f * dp, c);
        trazo.setColor(canalFondo);
        trazo.setStrokeWidth(3f * dp);
        cv.drawPath(forma, trazo);
        trazo.setColor(filo != 0 ? filo : canalReposo);
        trazo.setStrokeWidth(1.5f * dp);
        cv.drawPath(forma, trazo);
    }

    /** La zona de quien no tiene el turno, a menos luz (su canal se queda como esta). */
    void penumbra(Canvas cv, RectF r, int velo) {
        relleno(cv, r, margen(r) + (0.25f + CANAL_DP / 2f) * dp, CORTE_DP * dp, velo);
    }

    // ------------------------------------------------------------------ teclas y pulsadores

    /** Una tecla dentro de su marco: el hueco negro en la mesa y, en el, la tecla con su faldon. {@code grueso}: lo que baja por debajo de {@code r}. */
    private void tecla(Canvas cv, RectF r, float corte, int color, float grueso, boolean encendida) {
        if (contraste) {
            relleno(cv, r, 0f, corte, color);
            linea(cv, r, 0f, corte, 0xFFFFFFFF, 2f * dp);
            return;
        }
        boolean fina = grueso <= 0f;                     // la de abandonar: poco marco y poco faldon
        float m = (fina ? 1.6f : 2.6f) * dp, faldon = (fina ? 1.5f : 3f) * dp;
        cara.set(r.left, r.top, r.right, r.bottom + grueso);
        relleno(cv, cara, 0f, corte, ranura);
        canto(cv, cara, 0f, corte, hundido, Math.max(1f, 1.2f * dp));
        if (encendida) {                                 // la luz se escapa por la rendija
            // (y si el acento es hondo para esa mesa, la luz aclarada es la que recorta la tecla)
            trazo.setColor(AppPalette.contrast(color, mesa) < 3.0 ? filoTurno : AppPalette.alpha(color, 0x52));
            trazo.setStrokeWidth(1.6f * dp);
            cv.drawPath(placa(forma, cara, m - 0.8f * dp, corte), trazo);
        }
        relleno(cv, cara, m, corte, AppPalette.blend(color, 0xFF000000, 0.48f));
        cara.bottom -= faldon;
        relleno(cv, cara, m, corte, color);
        encajar(luzTecla, cara);
        degradado(cv, forma, luzTecla);
    }

    /** Un pulsador redondo: su bisel de metal, el hueco y la cara, con un aro de luz fino alrededor. */
    private void pulsador(Canvas cv, RectF r, int color) {
        float radio = Math.min(r.width(), r.height()) / 2f, cx = r.centerX(), cy = r.centerY();
        if (contraste) {
            lleno.setColor(color);
            cv.drawCircle(cx, cy, radio, lleno);
            return;
        }
        // (todo cabe dentro de su sitio: fuera, la onda lo recorta)
        encajar(metalUnidad, r);
        luz.setShader(metalUnidad);
        luz.setAlpha(255);
        cv.drawCircle(cx, cy, radio, luz);
        trazo.setColor(marcoSombra);
        trazo.setStrokeWidth(Math.max(1f, 0.8f * dp));
        cv.drawCircle(cx, cy, radio - 0.4f * dp, trazo);
        lleno.setColor(ranura);
        cv.drawCircle(cx, cy, radio - 3f * dp, lleno);
        lleno.setColor(color);
        cv.drawCircle(cx, cy, radio - 5.2f * dp, lleno);
        trazo.setColor(AppPalette.alpha(visorTinta, 0xD9));
        trazo.setStrokeWidth(1.1f * dp);
        cv.drawCircle(cx, cy, radio - 4.4f * dp, trazo);
    }

    // ------------------------------------------------------------------ casillas y cartas

    /** Un rebaje en el metal, donde ira una carta: hundido, con la sombra arriba y la luz abajo. {@code presencia}, de 0 a 1: cuanto se nota. */
    void hueco(Canvas cv, RectF r, float corte, float presencia) {
        int a = Math.round(255 * presencia);
        relleno(cv, r, 0f, corte, AppPalette.alpha(hueco, a));
        if (contraste) {
            linea(cv, r, 0f, corte, huecoSombra, Math.max(1f, dp));
            return;
        }
        // Su sombra es lo que mas llama: se retira antes que el fondo. (En una mesa casi negra es al reves: solo se ve por su canto)
        borde.setAlpha(fuerza > 1f ? Math.round(255 * Math.min(1f, presencia * 1.7f)) : Math.round(a * presencia));
        canto(cv, r, 0f, corte, hundido, Math.max(1f, 1.3f * dp));
        borde.setAlpha(255);
    }

    /** Lo ancho del canto de metal de una carta, en px. */
    private float cantoCarta(RectF r) { return contraste ? 0f : Math.max(1.2f * dp, Math.min(2.4f * dp, r.width() * 0.026f)); }

    /** Una carta sin nada escrito aun: una placa delgada, con su canto de metal y su cara esmaltada. */
    void carta(Canvas cv, RectF r, float corte, int color, boolean levantada) {
        if (contraste) {
            relleno(cv, r, 0f, corte, color);
            return;
        }
        lleno.setColor(sombra(oscuro ? 0x80 : 0x4D));
        caja.set(r.left + 0.4f * dp, r.top + dp, r.right + 0.4f * dp, r.bottom + (levantada ? 2.4f : 1.2f) * dp);
        cv.drawPath(placa(forma, caja, 0f, corte), lleno);
        relleno(cv, r, 0f, corte, fichaCanto);
        canto(cv, r, 0f, corte, saliente, Math.max(1f, dp));
        float g = cantoCarta(r);
        relleno(cv, r, g, corte, color);
    }

    /** Lo de encima del esmalte: la luz en su borde de arriba y la raya oscura que lo separa del canto. */
    void barniz(Canvas cv, RectF r, float corte) {
        if (contraste) {
            linea(cv, r, 0f, corte, 0xFFFFFFFF, 2f * dp);
            return;
        }
        float g = cantoCarta(r);
        encajar(esmalteLuz, r);
        degradado(cv, placa(forma, r, g, corte), esmalteLuz);
        linea(cv, r, g, corte, 0x40000000, Math.max(1f, 0.6f * dp));
    }

    /** Oscurece una carta entera, con su forma. */
    void velar(Canvas cv, RectF r, float corte, int color) { relleno(cv, r, 0f, corte, color); }

    /** La mitad de una carta doble, de esquina a esquina: la de arriba a la izquierda, de ese color, sin fundido (es esmalte). */
    void partida(Canvas cv, RectF r, float corte, int color) {
        float g = cantoCarta(r);
        int guardado = cv.save();
        recorte.rewind();
        recorte.moveTo(r.left, r.top);
        recorte.lineTo(r.right, r.top);
        recorte.lineTo(r.left, r.bottom);
        recorte.close();
        cv.clipPath(recorte);
        relleno(cv, r, g, corte, color);
        cv.restoreToCount(guardado);
        trazo.setColor(contraste ? 0xFFFFFFFF : AppPalette.alpha(filete, 0xB3));
        trazo.setStrokeWidth(Math.max(1f, dp));
        float m = corte / 2f + g * 0.7f;
        cv.drawLine(r.right - m, r.top + m, r.left + m, r.bottom - m, trazo);
    }

    /** El dorso de una carta: una placa oscura y ciega (su rombo lo pinta quien llama). */
    void dorso(Canvas cv, RectF r, float corte) {
        carta(cv, r, corte, dorso, false);
        barniz(cv, r, corte);
        if (contraste || r.width() < 16f * dp) return;
        linea(cv, r, cantoCarta(r) + Math.min(3f * dp, r.width() * 0.08f), corte, AppPalette.alpha(rombo, 0x66), Math.max(1f, 0.8f * dp));
    }

    // ------------------------------------------------------------------ lo que da luz

    /** El lector del total: una ventana negra embutida en la mesa. {@code encendido}: el fosforo alumbra el fondo. */
    void visor(Canvas cv, RectF r, boolean encendido) {
        float c = Math.min(5f * dp, r.height() * 0.14f), m = 2.4f * dp;
        if (contraste) {
            relleno(cv, r, 0f, c, visor);
            linea(cv, r, 0f, c, 0xFFFFFFFF, Math.max(1f, 1.5f * dp));
            return;
        }
        encajar(metalUnidad, r);
        degradado(cv, placa(forma, r, 0f, c), metalUnidad);
        linea(cv, r, 0f, c, marcoSombra, Math.max(1f, 0.8f * dp));
        relleno(cv, r, m, c, visor);
        if (!encendido) return;
        encaje.setScale(r.width() * 0.60f, r.height() * 0.90f);
        encaje.postTranslate(r.centerX(), r.centerY());
        lumbre.setLocalMatrix(encaje);
        degradado(cv, forma, lumbre);
    }

    /**
     * Lo que el lector lleva por encima de los numerales: las lineas de barrido, quietas y tan tenues que no les quitan
     * contraste, y la visera, que sobresale arriba y le hace sombra.
     */
    void visera(Canvas cv, RectF r) {
        if (contraste) return;
        float m = 2.4f * dp, alto = Math.max(2f * dp, Math.min(4f * dp, r.height() * 0.06f));
        lleno.setColor(0x33000000);
        float paso = Math.max(3f, 2.3f * dp), fino = Math.max(1f, 0.8f * dp);
        for (float y = r.top + m + alto; y < r.bottom - m - fino; y += paso) cv.drawRect(r.left + m, y, r.right - m, y + fino, lleno);
        caja.set(r.left + m, r.top + alto * 0.8f, r.right - m, r.top + alto * 0.8f + Math.min(9f * dp, r.height() * 0.13f));
        encajar(sombraVisera, caja);
        luz.setShader(sombraVisera);
        luz.setAlpha(255);
        cv.drawRect(caja, luz);
        float v = 1.5f * dp;                             // lo que vuela a cada lado
        forma.rewind();
        forma.moveTo(r.left + 3f * dp, r.top - 0.8f * dp);
        forma.lineTo(r.right - 3f * dp, r.top - 0.8f * dp);
        forma.lineTo(r.right + v, r.top + alto);
        forma.lineTo(r.left - v, r.top + alto);
        forma.close();
        caja.set(r.left - v, r.top - 0.8f * dp, r.right + v, r.top + alto);
        encajar(metalUnidad, caja);
        degradado(cv, forma, metalUnidad);
        trazo.setStrokeWidth(Math.max(1f, 0.7f * dp));
        trazo.setColor(marcoSombra);
        cv.drawPath(forma, trazo);
        trazo.setColor(oscuro ? 0x99FFFFFF : 0xB3FFFFFF);
        cv.drawLine(r.left + 3.4f * dp, r.top - 0.2f * dp, r.right - 3.4f * dp, r.top - 0.2f * dp, trazo);
    }

    /** Una ventana pequena, sin visera: la de la apuesta. */
    private void ventana(Canvas cv, RectF r) {
        visor(cv, r, false);
        if (!contraste) canto(cv, r, 2.4f * dp, Math.min(5f * dp, r.height() * 0.14f), hundido, Math.max(1f, dp));
    }

    /** La tesela del estado, embutida en su marco: iluminada por detras de ese color o, sin luz, oscura y con lo escrito encendido. */
    void tesela(Canvas cv, RectF r, int color, boolean encendida) {
        float c = Math.min(4f * dp, r.height() * 0.16f), m = Math.max(1f, 1.8f * dp);
        if (contraste) {
            relleno(cv, r, 0f, c, encendida ? color : visor);
            if (!encendida) linea(cv, r, 0f, c, color, Math.max(1f, 1.5f * dp));
            return;
        }
        if (encendida) {
            trazo.setColor(AppPalette.alpha(color, 0x2E));
            trazo.setStrokeWidth(3f * dp);
            cv.drawPath(placa(forma, r, -dp, c), trazo);
        }
        encajar(metalUnidad, r);
        degradado(cv, placa(forma, r, 0f, c), metalUnidad);
        linea(cv, r, 0f, c, marcoSombra, Math.max(1f, 0.8f * dp));
        relleno(cv, r, m, c, encendida ? color : apagada);
        if (encendida) linea(cv, r, m, c, 0x59FFFFFF, Math.max(1f, 0.9f * dp));
        else canto(cv, r, m, c, hundido, Math.max(1f, dp));
    }

    /** Lo escrito en una tesela: encendida, en oscuro sobre su luz; apagada, en su color. */
    int tintaTesela(int color, boolean encendida) { return encendida ? tintaLuz : color; }

    /** La raya que separa, en una tesela, el dibujo de su rotulo. */
    void raya(Canvas cv, RectF r, float x, int color) {
        float m = 1.8f * dp + 0.22f * r.height();
        trazo.setColor(AppPalette.alpha(color, 0x73));
        trazo.setStrokeWidth(Math.max(1f, 0.9f * dp));
        cv.drawLine(x, r.top + m, x, r.bottom - m, trazo);
    }

    /** Una tesela del tanteo: iluminada (una ronda ganada) o apagada, con su contorno. {@code tam}: el bote de la recien ganada. */
    void lampara(Canvas cv, float cx, float cy, float radio, boolean encendida, int tenue, float tam) {
        float q = radio * 0.94f, c = radio * 0.42f;
        cara.set(cx - q, cy - q, cx + q, cy + q);
        if (contraste) {
            if (encendida) {
                cara.set(cx - q * tam, cy - q * tam, cx + q * tam, cy + q * tam);
                relleno(cv, cara, 0f, c, visorTinta);
            } else linea(cv, cara, 0f, c, tenue, Math.max(1.5f, radio * 0.22f));
            return;
        }
        if (encendida) relleno(cv, cara, -2.2f * dp * tam, c, AppPalette.alpha(visorTinta, oscuro ? 0x2B : 0x59));
        relleno(cv, cara, 0f, c, encendida || oscuro ? apagada : AppPalette.blend(mesa, 0xFF000000, 0.13f));
        // Apagada, un contorno que se ve y nada dentro; encendida, la luz lo llena
        linea(cv, cara, 0f, c, encendida ? metalSombra : oscuro ? AppPalette.blend(tenue, mesa, 0.18f) : marcoSombra, Math.max(1f, radio * 0.16f));
        if (!encendida) return;
        // (una luz que apenas se separa de la mesa va mas metida en su hueco, que es quien la recorta)
        float m = q * (1f - (luzJusta ? 0.68f : 0.80f) * Math.min(1.2f, tam));
        relleno(cv, cara, m, c, visorTinta);
        lleno.setColor(0x73FFFFFF);
        cv.drawRect(cx - q * 0.42f, cy - q * 0.52f, cx + q * 0.42f, cy - q * 0.52f + Math.max(1f, radio * 0.16f), lleno);
    }

    // ------------------------------------------------------------------ el fondo de cada vista

    /** La esquina de la onda de una tecla, en px, para quien pide esa: aqui son mas vivas (una pastilla o un pulsador conservan la suya). */
    float esquina(float radio) { return Math.abs(radio - Math.round(16 * dp)) < 1f ? 5f * dp : radio; }

    /**
     * El fondo de una vista, segun su capa: la zona de un jugador (con el canal encendido si {@code filo} lo pide), una hoja,
     * un pulsador (los accesos), una ventana (la ficha de la apuesta) o una tecla (los botones).
     */
    void superficie(Canvas cv, RectF r, float radio, int capa, JuegoCristal k, boolean conSombra, int filo, float filoPx, boolean apagada) {
        if (radio >= HOJA_DP * dp - 1f && capa == k.hoja && conSombra) {
            hoja(cv, r, capa, true, filo, filoPx);
            return;
        }
        if (capa == k.panel || capa == k.panelVivo) {
            zona(cv, r, capa, filo, filoPx);
            return;
        }
        if (capa == visor) {
            ventana(cv, r);
            return;
        }
        boolean redondo = Math.abs(r.width() - r.height()) < 2f;
        if ((capa >>> 24) == 0) {                        // las opciones de la hoja de signo: un rebaje donde esta su carta
            if (redondo) pulsador(cv, r, tecla);
            else hueco(cv, r, 6f * dp, 1f);
            return;
        }
        if (redondo) {
            pulsador(cv, r, capa);
            return;
        }
        boolean pastilla = radio >= r.height() / 2f - 1f;
        float corte = pastilla ? 7f * dp : Math.min(radio, 6f * dp), grueso = conSombra && !contraste ? 3f * dp : 0f;
        tecla(cv, r, corte, capa, grueso, capa == k.relleno && !apagada);
        if (!apagada) return;
        cara.set(r.left, r.top, r.right, r.bottom + grueso);
        relleno(cv, cara, 0f, corte, k.velo);
    }

    /** La esquina con la que se piden las hojas y los carteles, en dp (en alto contraste, su color es el mismo que el de un panel). */
    private static final float HOJA_DP = 22f;
}
