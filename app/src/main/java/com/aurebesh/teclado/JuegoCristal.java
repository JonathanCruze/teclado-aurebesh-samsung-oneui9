package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * El cristal esmerilado del juego, en un solo sitio: los colores, los radios y los pinceles de todas sus
 * superficies, y el dibujo de las cartas.
 *
 * <p><b>La idea.</b> El fondo de la pagina es el fondo del tema del teclado con tres manchas de color muy suaves
 * (su acento y sus colores de tecla). Encima, paneles, cartas, fichas y botones son laminas de cristal: un relleno
 * blanco translucido (poco opaco en los temas oscuros, mas denso en los claros), un canto de 1 dp mas claro arriba
 * que abajo, un brillo diagonal muy leve y una sombra blanda debajo. No hay desenfoque en tiempo real: el fondo ya
 * es suave y se pinta una sola vez en un mapa de bits pequeno, asi que el efecto sale de degradados y
 * transparencias. En el tema de alto contraste las superficies son opacas y los cantos, marcados.
 *
 * <p><b>El contraste.</b> Como lo que hay debajo de un cristal cambia (fondo liso o mancha), cada color de texto se
 * corrige contra todas las superficies posibles ({@link #superficies}): 4,5:1 para el texto y 3:1 para trazos.
 *
 * <p><b>Las cartas.</b> Una sola rutina, {@link #carta}, pinta todas: las del mazo principal en cristal neutro, las
 * que suman en cristal azul, las que restan en rojo y las dobles partidas en diagonal, mitad y mitad. El azul y el
 * rojo se tinen un poco con la tinta de cada tema y se oscurecen lo justo para que el blanco se lea encima. El valor
 * va en las cifras Aurebesh de la app, grande, con el signo siempre escrito delante; debajo, si el teclado tiene las
 * letras de ayuda encendidas, la cifra normal en pequeno.
 */
final class JuegoCristal {

    /** Tipo de dibujo de una carta del mazo principal (las de mano usan {@link JuegoCarta#tipo}). */
    static final int NEUTRA = -1;
    /** Proporcion de una carta: ancho / alto. */
    static final float PROPORCION = 5f / 7f;
    /** Alto visible de una cifra Aurebesh y hueco sobre ella, en unidades de glifo (la caja de letra mide 10). */
    private static final float CIFRA_ALTO = 7.7f, CIFRA_ARRIBA = 2.3f;

    private static final int BLANCO = 0xFFFFFFFF, NEGRO = 0xFF000000;

    final AppPalette pal;
    final float dp;
    final boolean oscuro;        // fondo oscuro: cristal poco opaco
    final boolean contraste;     // tema de alto contraste: superficies opacas y cantos marcados

    final int fondo;
    /** Las tres manchas del fondo, con su opacidad en el centro (0 = sin mancha). */
    final int[] manchas = new int[3];
    /** Todo lo que puede haber debajo de un texto: el fondo, las manchas y cada cristal sobre ellos (opacos). */
    final int[] superficies;

    // Capas (ARGB: llevan su transparencia)
    final int panel;             // paneles
    final int panelVivo;         // el panel con el turno o que gana la ronda: un punto de acento
    final int hoja;              // hojas y carteles que tapan lo de debajo: casi opaca
    final int cartaNeutra;       // cartas del mazo principal, fichas y botones secundarios
    final int azul, rojo;        // cartas que suman y que restan
    final int relleno;           // boton principal y ficha elegida: cristal tenido con el acento
    final int rellenoAnillo;     // anillo que acompana al relleno cuando el solo no da 3:1 con lo de alrededor (0 = no hace falta)
    final int huecoRelleno, huecoCanto;
    final int cantoArriba, cantoAbajo;
    final int brilloArriba, brilloAbajo;
    final int brilloTinte;       // el brillo sobre los cristales de color (cartas azules y rojas, boton principal): mas leve
    final int sombra;
    final float cantoPx;
    /** La escarcha del cristal: la bruma lechosa de arriba, el resplandor por dentro del canto y el grano fino. */
    final int brumaTinte, brumaNeutra, sombraAbajo;
    final int[] resplandor = new int[3];
    /** Hasta donde baja la bruma, en fraccion del alto de la carta: se acaba antes de donde empieza la cifra. */
    static final float BRUMA_FIN = 0.27f;
    /** El oscurecimiento de lo que ahora no se puede usar (una carta) o de quien no tiene el turno (un panel). */
    final int velo, veloPanel;

    // Tintas (opacas, ya corregidas)
    final int tinta;             // texto principal
    final int tenue;             // texto secundario
    final int acento;            // el acento como texto (>= 4,5:1)
    final int acentoTrazo;       // el acento como trazo: anillos, marcas, bordes (>= 3:1)
    final int mal;               // aviso (pasarse, falta saldo) como texto
    final int sobreTinte;        // texto sobre las cartas azules y rojas
    final int sobreRelleno;      // texto sobre el boton principal

    final Typeface medio, negrita;

    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brillo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint canto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glifo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint brilloDeTinte = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bruma = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint grano = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient brilloUnidad, brilloTinteUnidad, cantoUnidad;
    private final LinearGradient brumaTinteUnidad, brumaNeutraUnidad;
    private final Matrix encaje = new Matrix();
    private final Path forma = new Path(), mitad = new Path(), corte = new Path();
    private final RectF caja = new RectF();

    JuegoCristal(AppPalette pal, float dp) {
        this.pal = pal;
        this.dp = dp;
        oscuro = pal.dark;
        contraste = Themes.CONTRASTE.id.equals(pal.themeId);
        fondo = pal.bg;
        medio = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        negrita = Typeface.create("sans-serif", Typeface.BOLD);

        // Manchas: el acento arriba a la derecha y dos tonos de tecla a media altura y abajo
        Themes.Theme t = pal.theme;
        if (contraste) {
            manchas[0] = manchas[1] = manchas[2] = 0;
        } else if (oscuro) {
            // Sobre fondo oscuro la mancha no puede aclarar demasiado: una carta azul o roja (tan oscura como pide
            // el blanco de encima) tiene que seguir recortandose 3:1 de la pagina aun en lo mas vivo de la mancha
            manchas[0] = tope(t.accent, 0x42);
            manchas[1] = tope(t.pressed, 0x8C);
            manchas[2] = tope(AppPalette.blend(t.accent, t.glyph, 0.5f), 0x1F);
        } else {
            manchas[0] = AppPalette.alpha(t.accent, 0x2B);
            manchas[1] = AppPalette.alpha(AppPalette.blend(t.keyBg, BLANCO, 0.5f), 0xB8);
            manchas[2] = AppPalette.alpha(t.specialBg, 0x99);
        }

        if (contraste) {
            panel = 0xFF161616;
            hoja = 0xFF161616;
            cartaNeutra = 0xFFFFFFFF;
            cantoArriba = cantoAbajo = 0xFFFFFFFF;
            brilloArriba = brilloAbajo = 0;
            brilloTinte = 0;
            sombra = 0;
            cantoPx = Math.max(2f, 2f * dp);
            huecoRelleno = 0xFF000000;
            huecoCanto = 0xFF8C8C8C;
            brumaTinte = brumaNeutra = sombraAbajo = 0;
            velo = 0xB3000000;
            veloPanel = 0x99000000;
        } else if (oscuro) {
            panel = 0x14FFFFFF;
            hoja = sobre(0x1FFFFFFF, fondo);
            cartaNeutra = 0x29FFFFFF;
            cantoArriba = 0x52FFFFFF;
            cantoAbajo = 0x17FFFFFF;
            brilloArriba = 0x1CFFFFFF;
            brilloAbajo = 0x08FFFFFF;
            brilloTinte = 0x2EFFFFFF;
            sombra = 0x52000000;
            cantoPx = Math.max(1f, dp);
            huecoRelleno = 0x0AFFFFFF;
            huecoCanto = 0x26FFFFFF;
            brumaTinte = 0x4DFFFFFF;
            brumaNeutra = 0x1FFFFFFF;
            sombraAbajo = 0x29000000;
            resplandor[0] = 0x4DFFFFFF; resplandor[1] = 0x24FFFFFF; resplandor[2] = 0x0FFFFFFF;
            velo = 0x9E000000;
            veloPanel = 0x61000000;
        } else {
            panel = 0x94FFFFFF;
            hoja = sobre(0xE0FFFFFF, fondo);
            cartaNeutra = 0xD1FFFFFF;
            cantoArriba = 0xF5FFFFFF;
            cantoAbajo = AppPalette.alpha(pal.onBg, 0x2E);
            brilloArriba = 0x8CFFFFFF;
            brilloAbajo = 0x1FFFFFFF;
            brilloTinte = 0x38FFFFFF;
            sombra = AppPalette.alpha(AppPalette.blend(pal.onBg, NEGRO, 0.5f), 0x2B);
            cantoPx = Math.max(1f, dp);
            huecoRelleno = AppPalette.alpha(pal.onBg, 0x0A);
            huecoCanto = AppPalette.alpha(pal.onBg, 0x26);
            brumaTinte = 0x4DFFFFFF;
            brumaNeutra = 0x52FFFFFF;
            sombraAbajo = 0x1F000000;
            resplandor[0] = 0x73FFFFFF; resplandor[1] = 0x38FFFFFF; resplandor[2] = 0x14FFFFFF;
            velo = AppPalette.alpha(AppPalette.blend(pal.onBg, NEGRO, 0.6f), 0x7A);
            veloPanel = AppPalette.alpha(AppPalette.blend(pal.onBg, NEGRO, 0.6f), 0x38);
        }

        panelVivo = contraste ? panel : oscuro
                ? AppPalette.alpha(AppPalette.blend(BLANCO, t.accent, 0.55f), 0x24)
                : AppPalette.alpha(AppPalette.blend(BLANCO, t.accent, 0.10f), 0xA8);

        // Todo lo que puede quedar debajo de un texto
        int[] bases = new int[4];
        bases[0] = fondo;
        for (int i = 0; i < 3; i++) bases[i + 1] = sobre(manchas[i], fondo);
        superficies = new int[bases.length * 6];
        for (int i = 0; i < bases.length; i++) {
            int conPanel = sobre(panel, bases[i]);
            superficies[i * 6] = bases[i];
            superficies[i * 6 + 1] = conPanel;
            superficies[i * 6 + 2] = sobre(cartaNeutra, conPanel);
            superficies[i * 6 + 3] = sobre(cartaNeutra, bases[i]);
            superficies[i * 6 + 4] = sobre(hoja, bases[i]);
            superficies[i * 6 + 5] = sobre(panelVivo, bases[i]);
        }

        int extremo = contraste ? (AppPalette.isLight(sobre(cartaNeutra, fondo)) ? NEGRO : BLANCO) : oscuro ? BLANCO : NEGRO;
        if (contraste) {
            // Paneles negros con texto blanco y cartas blancas con cifra negra: cada tinta, contra lo suyo
            tinta = BLANCO;
            tenue = 0xFFD6D6D6;
            acento = pal.accent;
            acentoTrazo = pal.accent;
            mal = 0xFFFF8A80;
        } else {
            // El texto principal y el secundario pueden ir sobre cualquier cosa (tambien sobre una carta neutra); el
            // acento y el aviso, nunca sobre una carta: se corrigen solo contra la pagina, los paneles y las hojas
            int[] sinCartas = new int[bases.length * 4];
            for (int i = 0, n = 0; i < superficies.length; i++) if (i % 6 != 2 && i % 6 != 3) sinCartas[n++] = superficies[i];
            tinta = AppPalette.toward(pal.onBg, extremo, 4.5, superficies);
            tenue = AppPalette.toward(pal.onBgSecondary, tinta, 4.5, superficies);
            acento = AppPalette.toward(pal.accent, tinta, 4.5, sinCartas);
            acentoTrazo = AppPalette.toward(pal.accent, tinta, 3.0, sinCartas);
            mal = AppPalette.toward(oscuro ? 0xFFFF8A80 : 0xFFC62828, tinta, 4.5, sinCartas);
        }

        // Azul y rojo: un punto de la tinta del tema para que combinen y, despues, tan oscuros como haga falta para
        // que el blanco se lea encima sobre cualquier fondo
        int az, ro, alfa;
        if (contraste) {
            az = 0xFF0B57D0;
            ro = 0xFFC5221F;
            alfa = 0xFF;
        } else {
            az = AppPalette.blend(oscuro ? 0xFF2F74E8 : 0xFF2866D8, pal.onBg, 0.10f);
            ro = AppPalette.blend(oscuro ? 0xFFDB3B43 : 0xFFD2333B, pal.onBg, 0.10f);
            // Casi opacas: la carta tiene que recortarse 3:1 de la pagina y a la vez dejar leer el blanco de encima,
            // y entre las dos cosas no queda margen para que ademas su color dependa de lo que tenga debajo. El
            // esmerilado (bruma, grano y resplandor) va encima del color
            alfa = 0xF0;
        }
        azul = legible(az, alfa);
        rojo = legible(ro, alfa);
        sobreTinte = BLANCO;

        // Boton principal y ficha elegida: el acento del tema como cristal casi opaco, con lo de encima a 4,5:1.
        // Si el acento no se recorta 3:1 de lo que lo rodea (Imperial: rojo oscuro sobre grafito), en vez de
        // cambiarle el color al tema se le anade un anillo fino del acento aclarado, que si da 3:1
        int capa = AppPalette.alpha(pal.accent, contraste ? 0xFF : 0xEB);
        int encima = mejor(pal.onAccent, capa);
        if (peor(encima, capa) < 4.5) {
            capa = AppPalette.alpha(pal.accent, 0xFF);
            encima = mejor(pal.onAccent, capa);
        }
        relleno = capa;
        sobreRelleno = encima;
        double borde = 21;
        for (int i = 0; i < superficies.length; i++) {
            if (i % 6 == 2 || i % 6 == 3) continue;
            borde = Math.min(borde, AppPalette.contrast(sobre(capa, superficies[i]), superficies[i]));
        }
        rellenoAnillo = borde >= 3.0 ? 0 : acentoTrazo;

        // La bruma: lechosa en la franja de arriba, nada donde va la cifra (se acaba justo antes: el blanco de
        // encima se mide contra el color limpio) y una sombra leve abajo
        brumaTinteUnidad = new LinearGradient(0f, 0f, 0f, 1f,
                new int[]{brumaTinte, AppPalette.alpha(BLANCO, (brumaTinte >>> 24) / 2), 0x00FFFFFF, 0x00000000, sombraAbajo},
                new float[]{0f, 0.13f, BRUMA_FIN, 0.68f, 1f}, Shader.TileMode.CLAMP);
        brumaNeutraUnidad = new LinearGradient(0f, 0f, 0f, 1f,
                new int[]{brumaNeutra, AppPalette.alpha(BLANCO, (brumaNeutra >>> 24) / 2), 0x00FFFFFF, 0x00000000, AppPalette.alpha(NEGRO, (sombraAbajo >>> 24) / 2)},
                new float[]{0f, 0.13f, BRUMA_FIN, 0.68f, 1f}, Shader.TileMode.CLAMP);
        grano.setShader(contraste ? null : granoFino(oscuro));
        brilloUnidad = new LinearGradient(0f, 0f, 1f, 1f, new int[]{brilloArriba, 0x00FFFFFF, brilloAbajo},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        brilloTinteUnidad = new LinearGradient(0f, 0f, 1f, 1f, new int[]{brilloTinte, 0x00FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP);
        cantoUnidad = new LinearGradient(0f, 0f, 0f, 1f, cantoArriba, cantoAbajo, Shader.TileMode.CLAMP);
        brillo.setShader(brilloUnidad);
        brilloDeTinte.setShader(brilloTinteUnidad);
        canto.setShader(cantoUnidad);
        canto.setStyle(Paint.Style.STROKE);
        canto.setStrokeWidth(cantoPx);
        trazo.setStyle(Paint.Style.STROKE);
        letra.setTypeface(medio);
        letra.setTextAlign(Paint.Align.CENTER);
    }

    // ------------------------------------------------------------------ colores

    /** Luminancia maxima de la pagina en un tema oscuro: con mas, una carta de color dejaria de dar 3:1 con ella. */
    private static final double PAGINA_OSCURA_MAX = 0.022;

    /** Esa mancha con esa opacidad en su centro, rebajada si hace falta para no pasar de {@link #PAGINA_OSCURA_MAX}. */
    private int tope(int color, int alfa) {
        for (int a = alfa; a > 0; a -= 3) {
            int capa = AppPalette.alpha(color, a);
            if (AppPalette.luminance(sobre(capa, fondo)) <= PAGINA_OSCURA_MAX) return capa;
        }
        return 0;
    }

    /** La capa (con su transparencia) vista sobre esa base opaca: el color opaco que resulta. */
    static int sobre(int capa, int base) {
        int a = capa >>> 24;
        if (a == 0xFF) return capa;
        if (a == 0) return base | 0xFF000000;
        return AppPalette.blend(base | 0xFF000000, capa | 0xFF000000, a / 255f);
    }

    /**
     * El menor contraste de ese texto sobre esa capa de color, puesta encima de cada superficie donde puede ir: la
     * pagina, un panel o una hoja (nunca encima de una carta neutra).
     */
    private double peor(int texto, int capa) {
        double min = 21;
        for (int i = 0; i < superficies.length; i++) {
            if (i % 6 == 2 || i % 6 == 3) continue;
            min = Math.min(min, AppPalette.contrast(texto, sobre(capa, superficies[i])));
        }
        return min;
    }

    /** El grano del cristal esmerilado: motas claras y oscuras muy leves, de un pixel, repetidas. Siempre las mismas. */
    private static Shader granoFino(boolean oscuro) {
        int n = 96;
        int[] px = new int[n * n];
        java.util.Random azar = new java.util.Random(20);
        int claro = oscuro ? 0x1A : 0x2E, sombra = oscuro ? 0x12 : 0x0A;
        for (int i = 0; i < px.length; i++) {
            int v = azar.nextInt(256);
            if (v < 96) px[i] = (azar.nextInt(claro + 1) << 24) | 0xFFFFFF;
            else if (v > 190) px[i] = azar.nextInt(sombra + 1) << 24;
        }
        Bitmap b = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        return new android.graphics.BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    /** {@code preferido} si se lee sobre la capa; si no, blanco o negro, lo que mas contraste de. */
    private int mejor(int preferido, int capa) {
        if (peor(preferido, capa) >= 4.5) return preferido;
        return peor(BLANCO, capa) >= peor(NEGRO, capa) ? BLANCO : NEGRO;
    }

    /** Ese tinte con esa opacidad, oscurecido lo justo para que el blanco de 4,5:1 encima sobre cualquier fondo. */
    private int legible(int color, int alfa) {
        for (int paso = 0; paso <= 25; paso++) {
            int capa = AppPalette.alpha(AppPalette.blend(color, NEGRO, paso * 0.02f), alfa);
            if (peor(BLANCO, capa) >= 4.5) return capa;
        }
        return AppPalette.alpha(AppPalette.blend(color, NEGRO, 0.5f), 0xFF);
    }

    /** La capa de una carta de ese tipo que suma ({@code positivo}) o resta; neutra si es del mazo principal. */
    int capaCarta(int tipo, boolean positivo) {
        if (tipo == NEUTRA) return cartaNeutra;
        if (tipo == JuegoCarta.POSITIVA) return azul;
        if (tipo == JuegoCarta.NEGATIVA) return rojo;
        return positivo ? azul : rojo;
    }

    /** La tinta de lo que va escrito en una carta de ese tipo. */
    int tintaCarta(int tipo) {
        if (tipo != NEUTRA) return sobreTinte;
        return contraste ? NEGRO : tinta;
    }

    /** True si la capa es un cristal de color (azul, rojo o el del acento): su brillo es mas leve que el del neutro. */
    boolean tenida(int capa) {
        return capa == azul || capa == rojo || capa == relleno;
    }

    // ------------------------------------------------------------------ formas

    /** Esquina de una carta dibujada en ese rectangulo, en px. */
    float radioCarta(RectF r) {
        return Math.min(Math.min(r.width(), r.height()) * 0.16f, 14f * dp);
    }

    private void encajar(Shader s, RectF r) {
        encaje.setScale(Math.max(1f, r.width()), Math.max(1f, r.height()));
        encaje.postTranslate(r.left, r.top);
        s.setLocalMatrix(encaje);
    }

    /**
     * Una lamina de cristal en {@code r}: sombra blanda debajo (si {@code conSombra}), relleno, brillo diagonal y
     * canto degradado. Es la base de cartas, fichas y paneles dibujados en Canvas.
     */
    void lamina(Canvas cv, RectF r, float radio, int capa, boolean conSombra) {
        if (conSombra && sombra != 0 && (capa == azul || capa == rojo)) {
            halo(cv, r, radio, capa);
        } else if (conSombra && sombra != 0 && (capa >>> 24) >= 0xA0) {
            float baja = Math.max(1f, 1.5f * dp);
            lleno.setColor(AppPalette.alpha(sombra, (sombra >>> 24) / 2));
            for (int i = 1; i <= 2; i++) {
                caja.set(r.left + i * 0.5f, r.top + i * baja, r.right - i * 0.5f, r.bottom + i * baja);
                cv.drawRoundRect(caja, radio, radio, lleno);
            }
        }
        lleno.setColor(capa);
        cv.drawRoundRect(r, radio, radio, lleno);
        acabado(cv, r, radio, tenida(capa));
        if (capa == relleno && rellenoAnillo != 0) anillo(cv, r, radio, rellenoAnillo, Math.max(1.5f, 1.5f * dp));
    }

    /** La luz que deja pasar un cristal de color: un halo de su tono que asoma por debajo, mas tenue cuanto mas lejos. */
    private void halo(Canvas cv, RectF r, float radio, int capa) {
        int guardado = cv.save();
        forma.rewind();
        forma.addRoundRect(r, radio, radio, Path.Direction.CW);
        cv.clipOutPath(forma);                           // solo asoma: el cristal es translucido y no debe ensuciarse
        int[] alfas = {0x5C, 0x33, 0x17};
        for (int i = 0; i < 3; i++) {
            float baja = (0.9f + 0.9f * i) * dp, abre = 0.3f * i * dp;   // cabe en el margen que la vista deja a la carta
            lleno.setColor(AppPalette.alpha(capa, alfas[i]));
            caja.set(r.left - abre, r.top + baja, r.right + abre, r.bottom + baja);
            cv.drawRoundRect(caja, radio + abre, radio + abre, lleno);
        }
        cv.restoreToCount(guardado);
    }

    /**
     * Oscurece lo dibujado en {@code r}: una carta que ahora no se puede jugar o el panel de quien no tiene el
     * turno. Es un velo oscuro, no transparencia: se nota igual en un tema claro que en uno oscuro.
     */
    void velar(Canvas cv, RectF r, float radio, int capaVelo) {
        lleno.setColor(capaVelo);
        cv.drawRoundRect(r, radio, radio, lleno);
    }

    /**
     * El acabado de una lamina ya rellena: la escarcha (bruma lechosa arriba, grano fino y resplandor por dentro del
     * canto), el brillo diagonal y el canto. En las laminas pequenas (las cartas boca abajo del rival) solo el
     * brillo y el canto: ahi la escarcha seria ruido.
     */
    private void acabado(Canvas cv, RectF r, float radio, boolean deColor) {
        boolean escarcha = !contraste && Math.min(r.width(), r.height()) >= 22f * dp;
        if (escarcha) {
            Shader b = deColor ? brumaTinteUnidad : brumaNeutraUnidad;
            encajar(b, r);
            bruma.setShader(b);
            cv.drawRoundRect(r, radio, radio, bruma);
            cv.drawRoundRect(r, radio, radio, grano);
            trazo.setStrokeWidth(cantoPx);
            for (int i = 0; i < 3; i++) {
                float m = cantoPx * (i + 1.5f);
                trazo.setColor(deColor ? resplandor[i] : AppPalette.alpha(BLANCO, (resplandor[i] >>> 24) / 2));
                caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
                cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), trazo);
            }
        }
        if (deColor && brilloTinte != 0) {
            encajar(brilloTinteUnidad, r);
            cv.drawRoundRect(r, radio, radio, brilloDeTinte);
        } else if (!deColor && brilloArriba != 0) {
            encajar(brilloUnidad, r);
            cv.drawRoundRect(r, radio, radio, brillo);
        }
        encajar(cantoUnidad, r);
        float m = cantoPx / 2f;
        caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), canto);
    }

    // ------------------------------------------------------------------ cartas

    /**
     * Dibuja una carta boca arriba en {@code r}. {@code tipo}: {@link #NEUTRA} o un tipo de {@link JuegoCarta} (la
     * doble sale partida en diagonal, mitad azul y mitad roja). {@code signo}: "", "+", "−" o "±", siempre escrito
     * delante de {@code cifras}, que van en Aurebesh. Con {@code ayuda}, debajo y pequena, la cifra normal.
     */
    void carta(Canvas cv, RectF r, int tipo, String signo, String cifras, boolean ayuda) {
        carta(cv, r, tipo, signo, cifras, ayuda, false);
    }

    /** Como {@link #carta(Canvas, RectF, int, String, String, boolean)}; {@code apagada}: oscurecida y sin halo. */
    void carta(Canvas cv, RectF r, int tipo, String signo, String cifras, boolean ayuda, boolean apagada) {
        float w = r.width(), h = r.height();
        float radio = radioCarta(r);
        if (tipo == JuegoCarta.DOBLE) {
            // El halo (mezcla de sus dos colores) y la mitad azul con la forma entera; encima, la mitad roja
            if (sombra != 0 && !apagada) halo(cv, r, radio, AppPalette.blend(azul, rojo, 0.5f));
            forma.rewind();
            forma.addRoundRect(r, radio, radio, Path.Direction.CW);
            corte.rewind();
            corte.moveTo(r.right, r.top);
            corte.lineTo(r.right, r.bottom);
            corte.lineTo(r.left, r.bottom);
            corte.close();
            mitad.rewind();
            mitad.op(forma, corte, Path.Op.INTERSECT);
            corte.rewind();
            corte.moveTo(r.left, r.top);
            corte.lineTo(r.right, r.top);
            corte.lineTo(r.left, r.bottom);
            corte.close();
            lleno.setColor(rojo);
            cv.drawPath(mitad, lleno);
            mitad.rewind();
            mitad.op(forma, corte, Path.Op.INTERSECT);
            lleno.setColor(azul);
            cv.drawPath(mitad, lleno);
            // La diagonal, marcada con una linea fina clara: se ve la particion aunque no se distingan los colores
            trazo.setColor(AppPalette.alpha(BLANCO, contraste ? 0xFF : 0x8C));
            trazo.setStrokeWidth(Math.max(1f, contraste ? 2f * dp : dp));
            float m = radio * 0.45f;
            cv.drawLine(r.right - m, r.top + m * (h / w), r.left + m, r.bottom - m * (h / w), trazo);
            acabado(cv, r, radio, true);
        } else {
            lamina(cv, r, radio, capaCarta(tipo, true), !apagada);
        }

        int color = tintaCarta(tipo);
        boolean conAyuda = ayuda && h >= 30f * dp;
        float alto = h * (conAyuda ? 0.27f : 0.31f);
        float cy = r.top + h * (conAyuda ? 0.42f : 0.5f);
        String rotulo = signo + cifras;
        numeroCentrado(cv, rotulo, r.centerX(), cy, alto, w * 0.80f, color);
        if (conAyuda) {
            letra.setTypeface(medio);
            letra.setTextAlign(Paint.Align.CENTER);
            letra.setTextSize(Math.max(8f * dp, Math.min(h * 0.15f, 15f * dp)));
            letra.setColor(tipo == NEUTRA && !contraste ? tenue : color);
            Paint.FontMetrics fm = letra.getFontMetrics();
            cv.drawText(cifras, r.centerX(), r.top + h * 0.775f - (fm.ascent + fm.descent) / 2f, letra);
        }
        if (apagada) velar(cv, r, radio, velo);
    }

    /** Dibuja una carta boca abajo (las de la mano del rival): cristal neutro con un rombo del acento. */
    void dorso(Canvas cv, RectF r) {
        float radio = radioCarta(r);
        lamina(cv, r, radio, contraste ? 0xFF161616 : cartaNeutra, false);
        float d = Math.min(r.width(), r.height()) * 0.22f;
        forma.rewind();
        forma.moveTo(r.centerX(), r.centerY() - d);
        forma.lineTo(r.centerX() + d, r.centerY());
        forma.lineTo(r.centerX(), r.centerY() + d);
        forma.lineTo(r.centerX() - d, r.centerY());
        forma.close();
        lleno.setColor(acentoTrazo);
        cv.drawPath(forma, lleno);
    }

    /** Dibuja un hueco tenue: donde ira una carta de la mesa, o una carta de mano ya gastada. */
    void hueco(Canvas cv, RectF r) {
        float radio = radioCarta(r);
        lleno.setColor(huecoRelleno);
        cv.drawRoundRect(r, radio, radio, lleno);
        trazo.setColor(huecoCanto);
        trazo.setStrokeWidth(Math.max(1f, dp));
        float m = Math.max(0.5f, dp / 2f);
        caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), trazo);
    }

    /** Anillo alrededor de una carta o de un panel, por dentro del borde de {@code r}. */
    void anillo(Canvas cv, RectF r, float radio, int color, float grosor) {
        trazo.setColor(color);
        trazo.setStrokeWidth(grosor);
        float m = grosor / 2f;
        caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), trazo);
    }

    // ------------------------------------------------------------------ numeros en Aurebesh

    private static boolean esCifra(char ch) { return ch >= '0' && ch <= '9'; }

    /** Ancho, en multiplos del alto visible, de un signo dibujado a mano; 0 si no es uno de ellos. */
    private static float anchoSigno(char ch) {
        switch (ch) {
            case '+': case '\u2212': case '-': case '\u00b1': return 0.66f;
            case '\u00d7': case 'x': return 0.56f;
            case '/': return 0.50f;
            case ' ': return 0.36f;
            default: return 0f;
        }
    }

    /**
     * Ancho en px de un numero suelto escrito con las cifras Aurebesh de {@code alto} px de alto visible. Admite
     * cifras y los signos + − ± × / (y espacio); lo demas se ignora.
     */
    float anchoNumero(CharSequence s, float alto) {
        float u = alto / CIFRA_ALTO, x = 0f, fin = 0f;
        float aire = alto * 0.16f;
        boolean primera = true;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (esCifra(ch)) {
                String k = String.valueOf(ch);
                float izq = primera ? 0f : Glyphs.lsb(k) * u;
                fin = x + izq + Glyphs.width(k) * u;
                x += (primera ? Glyphs.advance(k) - Glyphs.lsb(k) : Glyphs.advance(k)) * u;
                primera = false;
            } else {
                float a = anchoSigno(ch) * alto;
                if (a <= 0f) continue;
                if (!primera) x = fin + aire;
                fin = x + a;
                x = fin + aire;
                primera = true;       // la cifra siguiente arranca pegada al aire, sin su margen izquierdo
            }
        }
        return fin;
    }

    /** Escribe el numero con su borde izquierdo en {@code x} y centrado en vertical en {@code cy}. */
    void numero(Canvas cv, CharSequence s, float x0, float cy, float alto, int color) {
        float u = alto / CIFRA_ALTO, x = x0, fin = x0;
        float aire = alto * 0.16f;
        float arriba = cy - alto / 2f;
        glifo.setColor(color);
        glifo.setStyle(Paint.Style.FILL);
        boolean primera = true;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (esCifra(ch)) {
                String k = String.valueOf(ch);
                float izq = primera ? 0f : Glyphs.lsb(k) * u;
                Glyphs.draw(cv, k, x + izq, arriba - CIFRA_ARRIBA * u, 10f * u, glifo);
                fin = x + izq + Glyphs.width(k) * u;
                x += (primera ? Glyphs.advance(k) - Glyphs.lsb(k) : Glyphs.advance(k)) * u;
                primera = false;
            } else {
                float a = anchoSigno(ch) * alto;
                if (a <= 0f) continue;
                if (!primera) x = fin + aire;
                signo(cv, ch, x, cy, a, alto, color);
                fin = x + a;
                x = fin + aire;
                primera = true;
            }
        }
    }

    /** Escribe el numero centrado en (cx, cy), encogido si no cabe en {@code maxW}. Devuelve el alto usado. */
    float numeroCentrado(Canvas cv, CharSequence s, float cx, float cy, float alto, float maxW, int color) {
        float ancho = anchoNumero(s, alto);
        if (ancho <= 0f) return alto;
        if (ancho > maxW && maxW > 0f) {
            alto *= maxW / ancho;
            ancho = maxW;
        }
        numero(cv, s, cx - ancho / 2f, cy, alto, color);
        return alto;
    }

    /** Los signos, dibujados con barras del grosor de las cifras: siempre nitidos y claros. */
    private void signo(Canvas cv, char ch, float x, float cy, float a, float alto, int color) {
        float g = Math.max(1f, alto * 0.135f);
        lleno.setColor(color);
        float cx = x + a / 2f;
        switch (ch) {
            case '+':
                cv.drawRect(x, cy - g / 2f, x + a, cy + g / 2f, lleno);
                cv.drawRect(cx - g / 2f, cy - a / 2f, cx + g / 2f, cy + a / 2f, lleno);
                break;
            case '\u2212': case '-':
                cv.drawRect(x, cy - g / 2f, x + a, cy + g / 2f, lleno);
                break;
            case '\u00b1': {
                float lado = a * 0.86f, medioY = cy - alto * 0.14f;
                cv.drawRect(cx - lado / 2f, medioY - g / 2f, cx + lado / 2f, medioY + g / 2f, lleno);
                cv.drawRect(cx - g / 2f, medioY - lado / 2f, cx + g / 2f, medioY + lado / 2f, lleno);
                cv.drawRect(cx - lado / 2f, cy + alto / 2f - g, cx + lado / 2f, cy + alto / 2f, lleno);
                break;
            }
            case '\u00d7': case 'x': {
                trazo.setColor(color);
                trazo.setStrokeWidth(g);
                float d = a * 0.42f, yy = cy + alto * 0.12f;
                cv.drawLine(cx - d, yy - d, cx + d, yy + d, trazo);
                cv.drawLine(cx - d, yy + d, cx + d, yy - d, trazo);
                break;
            }
            case '/':
                trazo.setColor(color);
                trazo.setStrokeWidth(g);
                cv.drawLine(x + a * 0.12f, cy + alto / 2f, x + a * 0.88f, cy - alto / 2f, trazo);
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ fondos de vistas

    /** El fondo de la pagina del juego: el del tema con sus tres manchas, pintado una vez y guardado. */
    Drawable fondoPagina() {
        return new Fondo(this);
    }

    /** Superficie de cristal para el fondo de una vista, con esa esquina en px. */
    Vidrio vidrio(float radioPx, int capa, boolean conSombra) {
        return new Vidrio(this, radioPx, capa, conSombra);
    }

    /** Fondo de la pagina: color del tema y manchas difuminadas, en un mapa de bits a un sexto de tamano. */
    private static final class Fondo extends Drawable {
        private static final int REDUCCION = 6;
        private final JuegoCristal k;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private Bitmap guardado;

        Fondo(JuegoCristal k) { this.k = k; }

        private void pintar(int w, int h) {
            int bw = Math.max(1, w / REDUCCION), bh = Math.max(1, h / REDUCCION);
            guardado = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(guardado);
            cv.drawColor(k.fondo);
            float d = (float) Math.hypot(bw, bh);
            float[][] donde = {{0.98f, 0.04f, 0.56f}, {-0.05f, 0.50f, 0.50f}, {0.92f, 1.00f, 0.46f}};
            Paint m = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            for (int i = 0; i < 3; i++) {
                int color = k.manchas[i];
                if ((color >>> 24) == 0) continue;
                int a = color >>> 24;
                float cx = donde[i][0] * bw, cy = donde[i][1] * bh, r = donde[i][2] * d;
                m.setShader(new RadialGradient(cx, cy, r,
                        new int[]{color, AppPalette.alpha(color, Math.round(a * 0.62f)), AppPalette.alpha(color, Math.round(a * 0.22f)), AppPalette.alpha(color, 0)},
                        new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
                cv.drawCircle(cx, cy, r, m);
            }
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            if (guardado == null || guardado.getWidth() != Math.max(1, b.width() / REDUCCION)
                    || guardado.getHeight() != Math.max(1, b.height() / REDUCCION)) pintar(b.width(), b.height());
            cv.drawBitmap(guardado, null, b, p);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /**
     * Una superficie de cristal como fondo de una vista: relleno translucido, brillo diagonal, canto degradado y,
     * si se pide, sombra blanda debajo (la lamina deja para ella {@link #sombraPx} px libres abajo). Puede llevar
     * un anillo de color (panel con el turno, ficha elegida) y se oscurece con un velo con la vista apagada.
     */
    static final class Vidrio extends Drawable {
        private final JuegoCristal k;
        private final float radio;
        private final boolean conSombra;
        private int capa;
        private int anillo;
        private float anilloPx;
        private boolean apagado;
        private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint brillo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint canto = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path forma = new Path();
        private final RectF r = new RectF(), caja = new RectF();

        Vidrio(JuegoCristal k, float radio, int capa, boolean conSombra) {
            this.k = k;
            this.radio = radio;
            this.capa = capa;
            this.conSombra = conSombra && k.sombra != 0;
            canto.setStyle(Paint.Style.STROKE);
        }

        /** Px que la lamina deja libres abajo para su sombra (0 si no la lleva). */
        int sombraPx() { return conSombra ? Math.round(3f * k.dp) : 0; }

        Vidrio capa(int nueva) {
            if (capa != nueva) {
                capa = nueva;
                pinceles();
                invalidateSelf();
            }
            return this;
        }

        private void pinceles() {
            if (r.isEmpty()) return;
            boolean deColor = k.tenida(capa);
            brillo.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{deColor ? k.brilloTinte : k.brilloArriba, 0x00FFFFFF, deColor ? 0x00FFFFFF : k.brilloAbajo},
                    new float[]{0f, deColor ? 0.6f : 0.55f, 1f}, Shader.TileMode.CLAMP));
            canto.setShader(new LinearGradient(0f, r.top, 0f, r.bottom, k.cantoArriba, k.cantoAbajo, Shader.TileMode.CLAMP));
        }

        int capa() { return capa; }

        /** Anillo por dentro del canto (0 = sin anillo). */
        Vidrio anillo(int color, float grosorPx) {
            if (anillo != color || anilloPx != grosorPx) {
                anillo = color;
                anilloPx = grosorPx;
                invalidateSelf();
            }
            return this;
        }

        int anillo() { return anillo; }

        @Override protected void onBoundsChange(Rect b) {
            r.set(b.left, b.top, b.right, b.bottom - sombraPx());
            pinceles();
            forma.rewind();
            forma.addRoundRect(r, radio, radio, Path.Direction.CW);
        }

        @Override public boolean isStateful() { return true; }

        @Override protected boolean onStateChange(int[] estado) {
            boolean encendido = false;
            for (int i = 0; i < estado.length; i++) if (estado[i] == android.R.attr.state_enabled) encendido = true;
            if (apagado == !encendido) return false;
            apagado = !encendido;
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas cv) {
            if (r.isEmpty()) return;
            if (conSombra && !apagado) {
                // La sombra solo asoma por debajo: no oscurece el cristal, que es translucido
                int guardado = cv.save();
                cv.clipOutPath(forma);
                int a = k.sombra >>> 24;
                for (int i = 1; i <= 3; i++) {
                    lleno.setColor(AppPalette.alpha(k.sombra, Math.round(a * (0.55f - 0.13f * i))));
                    caja.set(r.left + i * 0.5f * k.dp, r.top + i * k.dp, r.right - i * 0.5f * k.dp, r.bottom + i * k.dp);
                    cv.drawRoundRect(caja, radio, radio, lleno);
                }
                cv.restoreToCount(guardado);
            }
            lleno.setColor(capa);
            cv.drawRoundRect(r, radio, radio, lleno);
            if (k.brilloArriba != 0) cv.drawRoundRect(r, radio, radio, brillo);
            if (!k.contraste) cv.drawRoundRect(r, radio, radio, k.grano);   // el grano del esmerilado, tambien en paneles y botones
            float m = k.cantoPx / 2f;
            canto.setStrokeWidth(k.cantoPx);
            caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
            cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), canto);
            // El anillo pedido o, si no hay, el que acompana al relleno de acento cuando el solo no se recorta bastante
            int aro = anillo != 0 && anilloPx > 0f ? anillo : capa == k.relleno ? k.rellenoAnillo : 0;
            float aroPx = anillo != 0 && anilloPx > 0f ? anilloPx : Math.max(1.5f, 1.5f * k.dp);
            if (aro != 0) {
                lleno.setStyle(Paint.Style.STROKE);
                lleno.setStrokeWidth(aroPx);
                lleno.setColor(aro);
                float n = aroPx / 2f;
                caja.set(r.left + n, r.top + n, r.right - n, r.bottom - n);
                cv.drawRoundRect(caja, Math.max(0f, radio - n), Math.max(0f, radio - n), lleno);
                lleno.setStyle(Paint.Style.FILL);
            }
            // Apagada (un boton que ahora no se puede usar, una ficha que no alcanza): oscurecida con el velo
            if (apagado) {
                lleno.setColor(k.velo);
                cv.drawRoundRect(r, radio, radio, lleno);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
