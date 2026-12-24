package com.aurebesh.teclado;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * El acabado del Vintage Board: la mesa como un aparato de sobremesa de otra epoca, de los de valvulas. Todo es opaco y
 * tiene peso; nada es cristal.
 *
 * <ul>
 * <li>Cada panel es un aparato: un marco grueso de baquelita con los cantos biselados y cuatro tornillos, y dentro una
 * chapa esmaltada.</li>
 * <li>Las casillas son huecos fresados en la chapa; las cartas, fichas con grueso: de marfil las del mazo principal y
 * esmaltadas en azul o en rojo las de mano, con su filete claro.</li>
 * <li>El total va en un visor negro que se enciende por dentro cuando su jugador tiene el turno. Donde hay sitio, bajo el
 * numero hay una escala de 0 a 20 con su aguja, y despues la zona roja de quien se pasa.</li>
 * <li>El estado es un piloto (una lente de color con su dibujo) y su rotulo; el tanteo, tres lamparas por jugador.</li>
 * <li>Los botones son teclas con faldon y los accesos, dos mandos redondos.</li>
 * </ul>
 *
 * <p>No se mueve nada: un aparato asi no lleva liquido. Los colores son los suyos, no los del tema: uno para los temas
 * oscuros y otro para los claros ({@link #paleta}). En alto contraste las formas se quedan y los materiales se van:
 * negro, blanco y el acento del tema.
 */
final class JuegoRetro {

    /** Lo que ocupa el marco de un panel y el de una hoja, en dp: menos en uno pequeno, que tiene sus cartas mas cerca del borde. */
    private static final float MARCO_MIN_DP = 5f, MARCO_MAX_DP = 7f, MARCO_PARTE = 0.028f;
    /** Las esquinas de un panel por fuera, en dp. */
    static final float ESQUINA_DP = 13f;
    /** Hasta donde llega la escala del visor, y donde empieza su zona roja. */
    private static final int ESCALA_FIN = 24, ESCALA_TOPE = JuegoPartida.OBJETIVO;

    private final float dp;
    private final boolean contraste, oscuro;

    // Los materiales, opacos
    final int mesa, mesaLuz;                     // la mesa donde se apoya todo, y donde le da la luz
    final int marco, marcoLuz, marcoSombra;      // la baquelita y sus dos biseles
    final int chapa, chapaViva;                  // el esmalte de un panel y el de quien tiene el turno
    final int hoja;                              // el de una hoja o un cartel
    final int hueco, huecoSombra, huecoLuz;      // una casilla fresada: su fondo, su borde de arriba y el de abajo
    final int ficha, fichaCanto, fichaTinta;     // el marfil, su grueso y lo escrito en el
    final int tecla, teclaTinta;                 // la tecla secundaria y los mandos
    final int metal, metalSombra;                // el laton de aros, tornillos y filetes
    // Lo que da luz
    final int visor, visorTinta, visorTenue;     // el visor y sus dos fuerzas: encendido y a media luz
    final int visorTurno;                        // el piloto de quien tiene el turno
    final int visorMal, visorBien, visorNeutro;  // el aviso, lo que sale bien y lo que no es ni una cosa ni otra
    private final int vidrioApagado;             // el vidrio de una lampara sin luz sobre la mesa clara
    // El filo de un panel, encendido: turno, bien y mal
    final int filoTurno, filoBien, filoMal;
    final int filete;                            // el de una carta esmaltada
    final int rombo;                             // el del dorso de una carta

    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG), trazo = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF caja = new RectF();
    private final Path forma = new Path();
    private final Matrix encaje = new Matrix();
    private final Paint borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient brilloAlto, bisel, metalUnidad, hundido, saliente, canal;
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
            vidrioApagado = visor;
        } else {
            mesa = pal.bg;
            marco = pal.theme.specialBg;
            chapa = pal.theme.keyBg;
            metal = pal.theme.keyStroke;
            ficha = pal.theme.preview;
            fichaTinta = pal.theme.previewText;
            visor = pal.theme.pressed;
            visorTinta = pal.theme.glow;
            mesaLuz = AppPalette.blend(mesa, metal, oscuro ? 0.07f : 0.02f);
            marcoLuz = AppPalette.blend(marco, 0xFFFFE9C8, oscuro ? 0.26f : 0.30f);
            marcoSombra = AppPalette.blend(marco, 0xFF000000, 0.45f);
            chapaViva = AppPalette.blend(chapa, 0xFFFFF2D8, oscuro ? 0.02f : 0.45f);
            hoja = AppPalette.blend(chapa, 0xFFFFF2D8, oscuro ? 0.02f : 0.30f);
            hueco = AppPalette.blend(chapa, 0xFF000000, oscuro ? 0.46f : 0.13f);
            huecoSombra = AppPalette.blend(chapa, 0xFF000000, oscuro ? 0.72f : 0.42f);
            huecoLuz = AppPalette.blend(chapa, 0xFFFFFFFF, oscuro ? 0.16f : 0.75f);
            fichaCanto = AppPalette.blend(ficha, 0xFF3A2614, 0.42f);
            tecla = oscuro ? AppPalette.blend(marco, 0xFF000000, 0.18f) : ficha;
            teclaTinta = oscuro ? AppPalette.toward(ficha, 0xFFFFFFFF, 7, tecla) : fichaTinta;
            metalSombra = AppPalette.blend(metal, 0xFF000000, 0.5f);
            visorTenue = AppPalette.toward(AppPalette.blend(visor, visorTinta, 0.62f), visorTinta, 5.2, AppPalette.blend(visor, visorTinta, 0.18f));
            visorMal = 0xFFFF8468;
            visorBien = 0xFFA9D67C;
            visorNeutro = 0xFFE6DAC0;
            filete = 0xFFF3E6C8;
            visorTurno = visorTinta;
            filoTurno = oscuro ? 0xFFF0A938 : 0xFFF09A1E;
            filoBien = oscuro ? 0xFF9ACB68 : 0xFF6FAF3C;
            filoMal = oscuro ? 0xFFF27458 : 0xFFE2553A;
            vidrioApagado = AppPalette.blend(mesa, 0xFF000000, 0.10f);
        }
        rombo = contraste ? pal.accent : AppPalette.toward(AppPalette.blend(metal, 0xFFFFFFFF, 0.15f), 0xFFFFFFFF, 3.4, marco);
        trazo.setStyle(Paint.Style.STROKE);
        borde.setStyle(Paint.Style.STROKE);
        float[] alto = {0f, 0.08f, 0.5f, 0.92f, 1f};
        hundido = new LinearGradient(0f, 0f, 0f, 1f, new int[]{huecoSombra, AppPalette.alpha(huecoSombra, 0xB3), AppPalette.alpha(huecoSombra, 0x40),
                AppPalette.alpha(huecoLuz, 0x80), huecoLuz}, alto, Shader.TileMode.CLAMP);
        saliente = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x73FFF2DC, 0x33FFF2DC, 0x00FFF2DC, 0x00000000, 0x4D000000}, alto, Shader.TileMode.CLAMP);
        canal = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x66000000, 0x26000000, 0x00000000, 0x33FFF2DC, 0x80FFF2DC}, alto, Shader.TileMode.CLAMP);
        brilloAlto = new LinearGradient(0f, 0f, 0f, 1f, new int[]{0x2EFFFFFF, 0x0DFFFFFF, 0x00FFFFFF}, new float[]{0f, 0.16f, 0.27f}, Shader.TileMode.CLAMP);
        bisel = new LinearGradient(0f, 0f, 0f, 1f, new int[]{marcoLuz, marco, marco, marcoSombra}, new float[]{0f, 0.10f, 0.86f, 1f}, Shader.TileMode.CLAMP);
        metalUnidad = new LinearGradient(0f, 0f, 1f, 1f, new int[]{AppPalette.blend(metal, 0xFFFFFFFF, 0.45f), metal, metalSombra}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        lumbre = new RadialGradient(0f, 0f, 1f, new int[]{AppPalette.alpha(visorTinta, 0x42), AppPalette.alpha(visorTinta, 0x1F), visorTinta & 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
    }

    // ------------------------------------------------------------------ la paleta

    /**
     * Los colores del aparato, con la forma de un tema (y el nombre del que lo pide): baquelita y chapa oscura para los
     * temas oscuros; esmalte crema para los claros. El de alto contraste se queda con los suyos.
     */
    static AppPalette paleta(AppPalette de) {
        if (Themes.CONTRASTE.id.equals(de.themeId)) return de;
        Themes.Theme t = de.theme;
        return new AppPalette(de.dark
                ? new Themes.Theme(t.id, t.name, 0xFF17110C, 0xFF30251C, 0xFFB8935A, 0xFFEFE3CC, 0xFFFFB84A, 0xFFD9CBA6,
                        0xFFE0A23C, 0xFF20140A, 0xFF6E3B24, 0xFF30251C, 0xFF0C0906, 0xFFD9CBA6, 0xFF2A1A10, 0xFF2A1A10, 0xFFB8A68A, t.radiusDp, false)
                : new Themes.Theme(t.id, t.name, 0xFFDCCFB4, 0xFFEFE5CE, 0xFFA07C46, 0xFF2B1B12, 0xFFFFB84A, 0xFF2B1B12,
                        0xFF4A2C1C, 0xFFFFF4DC, 0xFF6A4030, 0xFFEFE5CE, 0xFF1B130D, 0xFFFFFAEC, 0xFF2B1B12, 0xFF2B1B12, 0xFF6A543E, t.radiusDp, false));
    }

    /** El esmalte de las cartas que suman (azul) y de las que restan (rojo), en un aparato oscuro o en uno claro. */
    static int esmalte(boolean oscuro, boolean suma) { return suma ? oscuro ? 0xFF3D74C6 : 0xFF2C5C9E : oscuro ? 0xFFC94A33 : 0xFFB2341F; }

    // ------------------------------------------------------------------ piezas

    private void encajar(Shader s, RectF r) {
        encaje.setScale(Math.max(1f, r.width()), Math.max(1f, r.height()));
        encaje.postTranslate(r.left, r.top);
        s.setLocalMatrix(encaje);
    }

    private void relleno(Canvas cv, RectF r, float m, float radio, int color) {
        caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        lleno.setColor(color);
        cv.drawRoundRect(caja, radio, radio, lleno);
    }

    private void linea(Canvas cv, RectF r, float m, float radio, int color, float grosor) {
        trazo.setColor(color);
        trazo.setStrokeWidth(grosor);
        float n = m + grosor / 2f;
        caja.set(r.left + n, r.top + n, r.right - n, r.bottom - n);
        cv.drawRoundRect(caja, Math.max(0f, radio - grosor / 2f), Math.max(0f, radio - grosor / 2f), trazo);
    }

    /** El borde de {@code r} con la luz (o la sombra) de un bisel: de un color arriba a otro abajo, sin cortes. */
    private void canto(Canvas cv, RectF r, float radio, LinearGradient de, float grosor) {
        encajar(de, r);
        borde.setShader(de);
        borde.setStrokeWidth(grosor);
        float n = grosor / 2f;
        caja.set(r.left + n, r.top + n, r.right - n, r.bottom - n);
        cv.drawRoundRect(caja, Math.max(0f, radio - n), Math.max(0f, radio - n), borde);
    }

    /** El grueso del marco de ese panel, en px. */
    private float marco(RectF r) { return Math.max(MARCO_MIN_DP * dp, Math.min(MARCO_MAX_DP * dp, Math.min(r.width(), r.height()) * MARCO_PARTE)); }

    /** Un tornillo de cabeza ranurada, con la ranura girada esos grados. */
    private void tornillo(Canvas cv, float x, float y, float radio, float giro) {
        lleno.setColor(marcoSombra);
        cv.drawCircle(x, y + 0.5f * dp, radio + 0.6f * dp, lleno);
        caja.set(x - radio, y - radio, x + radio, y + radio);
        encajar(metalUnidad, caja);
        luz.setShader(metalUnidad);
        luz.setAlpha(255);
        cv.drawCircle(x, y, radio, luz);
        double a = Math.toRadians(giro);
        float cx = (float) Math.cos(a) * radio * 0.72f, cy = (float) Math.sin(a) * radio * 0.72f;
        trazo.setColor(marcoSombra);
        trazo.setStrokeWidth(Math.max(1f, 0.9f * dp));
        cv.drawLine(x - cx, y - cy, x + cx, y + cy, trazo);
    }

    /**
     * Un aparato en {@code r}: el marco con su bisel y sus tornillos, y dentro la chapa de ese color. Con {@code filo}
     * (0 = apagado), el filo entre el marco y la chapa se enciende de ese color y con ese grosor.
     */
    void aparato(Canvas cv, RectF r, int color, boolean conSombra, int filo, float filoPx) {
        // (una hoja lleva el marco fino: lo escrito empieza cerca de su borde)
        float radio = ESQUINA_DP * dp, m = color == hoja ? MARCO_MIN_DP * dp : marco(r), dentro = radio - m + dp;
        if (conSombra && !contraste) {
            lleno.setColor(oscuro ? 0x99000000 : 0x40301A0C);
            caja.set(r.left + dp, r.top + 2f * dp, r.right - dp, r.bottom + 3f * dp);
            cv.drawRoundRect(caja, radio, radio, lleno);
        }
        if (contraste) {
            relleno(cv, r, 0f, radio, marco);
            linea(cv, r, 0f, radio, 0xFFFFFFFF, 2f * dp);
        } else {
            encajar(bisel, r);
            luz.setShader(bisel);
            luz.setAlpha(255);
            cv.drawRoundRect(r, radio, radio, luz);
            linea(cv, r, 0f, radio, marcoSombra, Math.max(1f, 0.75f * dp));
            canto(cv, inset(r, 0.9f * dp), radio - 0.9f * dp, saliente, Math.max(1f, 1.2f * dp));
        }
        RectF d = inset(r, m);
        relleno(cv, d, 0f, dentro, color);
        if (!contraste) {
            linea(cv, d, -dp, dentro + dp, marcoSombra, Math.max(1f, 1.4f * dp));
            canto(cv, inset(r, m - 1.6f * dp), dentro + 1.6f * dp, canal, Math.max(1f, 0.9f * dp));
        }
        if (filo != 0) filo(cv, r, filo, filoPx);
        if (!contraste) {
            float q = m + 0.4f * dp, t = m * 0.43f;
            tornillo(cv, r.left + q, r.top + q, t, 35f);
            tornillo(cv, r.right - q, r.top + q, t, 110f);
            tornillo(cv, r.left + q, r.bottom - q, t, 80f);
            tornillo(cv, r.right - q, r.bottom - q, t, 20f);
        }
    }

    private final RectF interior = new RectF(), cara = new RectF();

    private RectF inset(RectF r, float m) {
        interior.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        return interior;
    }

    /** El filo encendido entre el marco y la chapa: dice como esta el jugador de ese panel. */
    void filo(Canvas cv, RectF r, int color, float grosor) {
        float m = marco(r), dentro = (ESQUINA_DP + 1f) * dp - m;
        if (!contraste) linea(cv, inset(r, m - 1.5f * dp), 0f, dentro + 1.5f * dp, AppPalette.alpha(color, 0x4D), grosor + 2.5f * dp);
        linea(cv, inset(r, m - 0.5f * dp), 0f, dentro + 0.5f * dp, color, grosor);
    }

    /** La chapa de quien no tiene el turno, a menos luz (el marco se queda como esta). */
    void penumbra(Canvas cv, RectF r, int velo) {
        relleno(cv, r, marco(r), (ESQUINA_DP + 1f) * dp - marco(r), velo);
    }

    /** Una tecla: su faldon, que baja {@code grueso} px, y su cara, con la luz en el canto de arriba. */
    void tecla(Canvas cv, RectF r, float radio, int color, float grueso, boolean apagada) {
        if (contraste) {
            relleno(cv, r, 0f, radio, color);
            linea(cv, r, 0f, radio, 0xFFFFFFFF, 2f * dp);
            return;
        }
        if (grueso > 0f) {
            lleno.setColor(AppPalette.blend(color, 0xFF000000, 0.55f));
            caja.set(r.left, r.top + grueso, r.right, r.bottom + grueso);
            cv.drawRoundRect(caja, radio, radio, lleno);
        }
        relleno(cv, r, 0f, radio, color);
        linea(cv, r, 0f, radio, AppPalette.blend(color, 0xFF000000, 0.45f), Math.max(1f, 0.8f * dp));
        if (!apagada) canto(cv, inset(r, 0.8f * dp), radio - 0.8f * dp, saliente, Math.max(1f, 1.2f * dp));
    }

    /** Un mando redondo: un aro de metal y su cara. */
    void mando(Canvas cv, RectF r, int color) {
        float radio = Math.min(r.width(), r.height()) / 2f, cx = r.centerX(), cy = r.centerY();
        if (contraste) {
            relleno(cv, r, 0f, radio, color);
            return;
        }
        radio -= 0.8f * dp;                              // su sombra cabe dentro del sitio del mando: fuera, la onda la recorta
        lleno.setColor(oscuro ? 0x8C000000 : 0x40301A0C);
        cv.drawCircle(cx, cy + 0.8f * dp, radio, lleno);
        cy -= 0.8f * dp;
        encajar(metalUnidad, r);
        luz.setShader(metalUnidad);
        luz.setAlpha(255);
        cv.drawCircle(cx, cy, radio, luz);
        lleno.setColor(AppPalette.blend(color, 0xFF000000, 0.5f));
        cv.drawCircle(cx, cy, radio - 2f * dp, lleno);
        lleno.setColor(color);
        cv.drawCircle(cx, cy, radio - 3f * dp, lleno);
    }

    /** Un hueco fresado, donde ira una carta: hundido, con la sombra arriba y la luz abajo. {@code presencia}, de 0 a 1: cuanto se nota. */
    void hueco(Canvas cv, RectF r, float radio, float presencia) {
        int a = Math.round(255 * presencia);
        relleno(cv, r, 0f, radio, AppPalette.alpha(hueco, a));
        if (contraste) {
            linea(cv, r, 0f, radio, huecoSombra, Math.max(1f, dp));
            return;
        }
        borde.setAlpha(Math.round(a * presencia));       // su sombra es lo que mas llama: se retira antes que el fondo
        canto(cv, r, radio, hundido, Math.max(1f, 1.4f * dp));
        borde.setAlpha(255);
    }

    /** Una carta sin nada escrito aun: su grueso y su cara. {@code escala} pequena (un dorso en miniatura): sin filete. */
    void carta(Canvas cv, RectF r, float radio, int color, int filoColor, boolean levantada) {
        float g = grueso(r);
        if (levantada && !contraste) {
            lleno.setColor(oscuro ? 0x80000000 : 0x38301A0C);
            caja.set(r.left + 0.5f * dp, r.top + 2f * dp, r.right - 0.5f * dp, r.bottom + 2f * dp);
            cv.drawRoundRect(caja, radio, radio, lleno);
        }
        relleno(cv, r, 0f, radio, contraste ? color : AppPalette.blend(color, 0xFF1A0E06, 0.45f));
        caja.set(r.left, r.top, r.right, r.bottom - g);
        lleno.setColor(color);
        cv.drawRoundRect(caja, radio, radio, lleno);
        filete(cv, r, radio, filoColor);
    }

    /** Lo que baja el canto de una carta por debajo de su cara, en px: es una ficha gruesa, no una lamina. */
    private float grueso(RectF r) { return contraste ? 0f : Math.max(dp, Math.min(3f * dp, r.height() * 0.028f)); }

    /** El filete de una carta, metido hacia dentro, y la luz del esmalte en su borde de arriba. */
    void filete(Canvas cv, RectF r, float radio, int color) {
        float g = grueso(r), w = r.width();
        if (contraste) {
            linea(cv, r, 0f, radio, 0xFFFFFFFF, 2f * dp);
            return;
        }
        interior.set(r.left, r.top, r.right, r.bottom - g);
        encajar(brilloAlto, interior);
        luz.setShader(brilloAlto);
        luz.setAlpha(255);
        cv.drawRoundRect(interior, radio, radio, luz);
        if (w >= 30f * dp && color != 0) {
            float m = Math.min(4f * dp, w * 0.06f);
            linea(cv, interior, m, Math.max(1f, radio - m), color, Math.max(1f, w >= 64f * dp ? 1.4f * dp : dp));
        }
    }

    /** El visor del total: una ventana negra con su aro de metal. {@code encendido}: iluminada por dentro. */
    void visor(Canvas cv, RectF r, boolean encendido) {
        float radio = 6f * dp;
        if (contraste) {
            relleno(cv, r, 0f, radio, visor);
            linea(cv, r, 0f, radio, 0xFFFFFFFF, Math.max(1f, 1.5f * dp));
            return;
        }
        encajar(metalUnidad, r);
        luz.setShader(metalUnidad);
        luz.setAlpha(255);
        cv.drawRoundRect(r, radio, radio, luz);
        linea(cv, r, 0f, radio, metalSombra, Math.max(1f, 0.7f * dp));
        RectF d = inset(r, 2f * dp);
        relleno(cv, d, 0f, radio - 2f * dp, visor);
        if (encendido) {
            int guardado = cv.save();
            d = inset(r, 2f * dp);
            forma.rewind();
            forma.addRoundRect(d, radio - 2f * dp, radio - 2f * dp, Path.Direction.CW);
            cv.clipPath(forma);
            encaje.setScale(r.width() * 0.62f, r.height() * 0.85f);
            encaje.postTranslate(r.centerX(), r.centerY());
            lumbre.setLocalMatrix(encaje);
            luz.setShader(lumbre);
            cv.drawRect(r, luz);
            cv.restoreToCount(guardado);
        }
        canto(cv, inset(r, 2f * dp), radio - 2f * dp, canal, 1.5f * dp);
    }

    /**
     * La escala del visor, de 0 a 20 y un poco mas (lo de despues, en el color del aviso), entre esos dos bordes y con las
     * rayas apoyadas en {@code abajo}; y la aguja, en {@code total}.
     */
    void escala(Canvas cv, float izq, float der, float arriba, float abajo, float total, boolean encendido) {
        float paso = (der - izq) / ESCALA_FIN, alto = abajo - arriba;
        int tinta = encendido ? visorTenue : AppPalette.alpha(visorTenue, 0xB8);
        for (int i = 0; i <= ESCALA_FIN; i++) {
            boolean larga = i % 5 == 0 && i <= ESCALA_TOPE;
            float x = izq + i * paso;
            trazo.setColor(i > ESCALA_TOPE ? visorMal : tinta);
            trazo.setStrokeWidth(Math.max(1f, (larga ? 1.4f : 0.9f) * dp));
            cv.drawLine(x, abajo - alto * (larga ? 0.62f : 0.34f), x, abajo, trazo);
        }
        float x = izq + Math.max(0f, Math.min(ESCALA_FIN, total)) * paso;
        lleno.setColor(total > ESCALA_TOPE ? visorMal : encendido ? visorNeutro : visorTenue);
        cv.drawRect(x - 0.9f * dp, arriba, x + 0.9f * dp, abajo, lleno);
        forma.rewind();
        forma.moveTo(x - 3f * dp, arriba);
        forma.lineTo(x + 3f * dp, arriba);
        forma.lineTo(x, arriba + 4f * dp);
        forma.close();
        cv.drawPath(forma, lleno);
    }

    /** La plaquita de un rotulo: negra, con un filo de metal. */
    void placa(Canvas cv, RectF r) {
        float radio = Math.min(5f * dp, r.height() * 0.2f);
        relleno(cv, r, 0f, radio, contraste ? 0xFFFFFFFF : metalSombra);
        relleno(cv, r, Math.max(1f, contraste ? 1.5f * dp : dp), Math.max(1f, radio - dp), visor);
    }

    /** Una lente de piloto: su aro de metal y, si esta encendida, su color con el brillo del vidrio; apagada, hueca. */
    void lente(Canvas cv, float cx, float cy, float radio, int color, boolean encendida) {
        if (!contraste) {
            caja.set(cx - radio, cy - radio, cx + radio, cy + radio);
            encajar(metalUnidad, caja);
            luz.setShader(metalUnidad);
            luz.setAlpha(255);
            cv.drawCircle(cx, cy, radio, luz);
            lleno.setColor(visor);
            cv.drawCircle(cx, cy, radio - Math.max(1f, 1.2f * dp), lleno);
        }
        float q = radio - (contraste ? 0f : Math.max(1.5f, 1.8f * dp));
        if (!encendida) {
            trazo.setColor(color);
            float g = Math.max(1.5f, radio * 0.16f);
            trazo.setStrokeWidth(g);
            cv.drawCircle(cx, cy, q - g / 2f, trazo);
            return;
        }
        lleno.setColor(color);
        cv.drawCircle(cx, cy, q, lleno);
        if (contraste) return;
        trazo.setColor(0x66FFFFFF);                      // el reflejo del vidrio, arriba a la izquierda y pegado al aro
        trazo.setStrokeWidth(Math.max(1f, radio * 0.10f));
        caja.set(cx - q * 0.80f, cy - q * 0.80f, cx + q * 0.80f, cy + q * 0.80f);
        cv.drawArc(caja, 195f, 70f, false, trazo);
    }

    /** Una lampara del tanteo: encendida (rellena y con su resplandor) o apagada (hueca). {@code tam}: el bote de la recien ganada. */
    void lampara(Canvas cv, float cx, float cy, float radio, boolean encendida, int tenue, float tam) {
        if (encendida && !contraste) {
            lleno.setColor(AppPalette.alpha(visorTinta, oscuro ? 0x33 : 0x59));
            cv.drawCircle(cx, cy, radio * 1.32f * tam, lleno);
        }
        if (contraste) {
            if (encendida) {
                lleno.setColor(visorTinta);
                cv.drawCircle(cx, cy, radio * tam, lleno);
            } else {
                trazo.setColor(tenue);
                trazo.setStrokeWidth(Math.max(1.5f, radio * 0.22f));
                cv.drawCircle(cx, cy, radio * 0.89f, trazo);
            }
            return;
        }
        lleno.setColor(oscuro ? metal : marcoSombra);
        cv.drawCircle(cx, cy, radio, lleno);
        // Apagada se ve hueca: sobre la mesa clara, con el vidrio claro; sobre la oscura, con el vidrio oscuro
        lleno.setColor(encendida || oscuro ? visor : vidrioApagado);
        cv.drawCircle(cx, cy, radio * 0.78f, lleno);
        if (!encendida) return;
        lleno.setColor(visorTinta);
        cv.drawCircle(cx, cy, radio * 0.74f * Math.min(1.2f, tam), lleno);
        lleno.setColor(0xFFFFF3D6);
        cv.drawCircle(cx - radio * 0.18f, cy - radio * 0.20f, radio * 0.26f * tam, lleno);
    }

    /** La mitad de una carta doble, de esquina a esquina: la de arriba a la izquierda, de ese color, sin fundido (es esmalte). */
    void partida(Canvas cv, RectF r, float radio, int color) {
        float g = grueso(r);
        int guardado = cv.save();
        forma.rewind();
        forma.moveTo(r.left, r.top);
        forma.lineTo(r.right, r.top);
        forma.lineTo(r.left, r.bottom - g);
        forma.close();
        cv.clipPath(forma);
        caja.set(r.left, r.top, r.right, r.bottom - g);
        lleno.setColor(color);
        cv.drawRoundRect(caja, radio, radio, lleno);
        cv.restoreToCount(guardado);
        trazo.setColor(contraste ? 0xFFFFFFFF : AppPalette.alpha(filete, 0xB3));
        trazo.setStrokeWidth(Math.max(1f, dp));
        float m = radio * 0.5f;
        cv.drawLine(r.right - m, r.top + m, r.left + m, r.bottom - g - m, trazo);
    }

    /** La esquina de una tecla, en px, para quien pide esa: aqui son mas vivas (una pastilla o un mando conservan la suya). */
    float esquina(float radio) { return Math.abs(radio - Math.round(16 * dp)) < 1f ? 7f * dp : radio; }

    /**
     * El fondo de una vista, segun su capa: un aparato (los paneles, con el filo encendido si {@code filo} lo pide, y las
     * hojas), un mando (los accesos), un visor (la ficha de la apuesta) o una tecla (los botones).
     */
    void superficie(Canvas cv, RectF r, float radio, int capa, JuegoCristal k, boolean conSombra, int filo, float filoPx, boolean apagada) {
        if (capa == k.panel || capa == k.panelVivo || capa == k.hoja) {
            aparato(cv, r, capa, conSombra, filo, filoPx);
            return;
        }
        if (capa == visor) {
            visor(cv, r, false);
            return;
        }
        if ((capa >>> 24) == 0) {                        // las opciones de la hoja de signo: un hueco donde esta su carta
            if (Math.abs(r.width() - r.height()) < 2f) mando(cv, r, tecla);
            else hueco(cv, r, 6f * dp, 1f);
            return;
        }
        if (Math.abs(r.width() - r.height()) < 2f) {
            mando(cv, r, capa);
            return;
        }
        boolean pastilla = radio >= r.height() / 2f - 1f;
        float esquina = pastilla ? r.height() / 2f : Math.min(radio, 7f * dp);
        if (pastilla) {                                  // con el faldon dentro de su sitio
            cara.set(r.left, r.top, r.right, r.bottom - (contraste ? 0f : 1.5f * dp));
            tecla(cv, cara, cara.height() / 2f, capa, 1.5f * dp, apagada);
        } else tecla(cv, r, esquina, capa, conSombra ? 3f * dp : 0f, apagada);
        if (apagada) {
            caja.set(r.left, r.top, r.right, r.bottom + (conSombra && !contraste ? 3f * dp : 0f));
            lleno.setColor(k.velo);
            cv.drawRoundRect(caja, esquina, esquina, lleno);
        }
    }

    /** El dorso de una carta: baquelita con su filete y su rombo de laton. */
    void dorso(Canvas cv, RectF r, float radio, boolean conRombo) {
        int cuerpo = contraste ? 0xFF161616 : marco;
        carta(cv, r, radio, cuerpo, 0, false);
        if (contraste || !conRombo) return;
        float g = grueso(r), m = Math.min(3f * dp, r.width() * 0.09f);
        interior.set(r.left, r.top, r.right, r.bottom - g);
        if (r.width() >= 16f * dp) linea(cv, interior, m, Math.max(1f, radio - m), AppPalette.alpha(rombo, 0xB3), Math.max(1f, 0.9f * dp));
    }
}
