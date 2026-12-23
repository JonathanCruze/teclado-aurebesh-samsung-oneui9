package com.aurebesh.teclado;

/**
 * Temas del teclado. Cada tema cambia la construccion de la tecla (relleno, borde, esquina,
 * sombra, halo), no solo la paleta, para que se distingan de un vistazo. Ademas de los siete fijos hay dos
 * automaticos (Republica e Imperio) que no son temas sino parejas dia/noche: Prefs.theme los resuelve.
 */
final class Themes {
    private Themes() {}

    static final class Theme {
        final String id;          // clave guardada en preferencias
        final int name;           // nombre visible (recurso)
        final int bg;             // fondo del teclado
        final int keyBg;          // tecla de letra
        final int keyStroke;      // borde de tecla (0 = sin borde)
        final int glyph;          // tinta de los glifos
        final int glow;           // halo alrededor del glifo (0 = ninguno)
        final int icon;           // iconos de las teclas de funcion
        final int accent;         // relleno de Enter y de mayusculas activas
        final int onAccent;       // icono sobre el acento
        final int specialBg;      // teclas de funcion
        final int spaceBg;        // barra espaciadora
        final int pressed;        // tecla pulsada
        final int preview;        // fondo de la burbuja
        final int previewText;    // glifo de la burbuja
        final int previewLatin;   // letra latina de la burbuja
        final int hint;           // letra latina pequena en la tecla
        final float radiusDp;     // esquina de tecla
        final boolean shadow;     // sombra de 1 px bajo la tecla
        final float strokeDp;     // grosor del borde de tecla en dp (1 salvo que el tema pida otro)

        Theme(String id, int name, int bg, int keyBg, int keyStroke, int glyph, int glow, int icon,
              int accent, int onAccent, int specialBg, int spaceBg, int pressed, int preview,
              int previewText, int previewLatin, int hint, float radiusDp, boolean shadow) {
            this(id, name, bg, keyBg, keyStroke, glyph, glow, icon, accent, onAccent, specialBg, spaceBg, pressed,
                    preview, previewText, previewLatin, hint, radiusDp, shadow, 1f);
        }

        Theme(String id, int name, int bg, int keyBg, int keyStroke, int glyph, int glow, int icon,
              int accent, int onAccent, int specialBg, int spaceBg, int pressed, int preview,
              int previewText, int previewLatin, int hint, float radiusDp, boolean shadow, float strokeDp) {
            this.id = id; this.name = name; this.bg = bg; this.keyBg = keyBg; this.keyStroke = keyStroke;
            this.glyph = glyph; this.glow = glow; this.icon = icon; this.accent = accent; this.onAccent = onAccent;
            this.specialBg = specialBg; this.spaceBg = spaceBg; this.pressed = pressed; this.preview = preview;
            this.previewText = previewText; this.previewLatin = previewLatin; this.hint = hint;
            this.radiusDp = radiusDp; this.shadow = shadow; this.strokeDp = strokeDp;
        }
    }

    /**
     * Esquina de tecla comun a todos los temas: los 3 dp que siempre tuvo Datapad. Los temas se siguen distinguiendo
     * por relleno, canto, sombra y halo, pero la tecla tiene la misma forma en todos.
     */
    static final float KEY_RADIUS = 3f;

    /** Acero mate, teclas blancas con sombra, tinta azul noche. El acento es la propia tinta. */
    static final Theme ESTELAR = new Theme("estelar", R.string.theme_estelar,
            0xFFE3E8EE, 0xFFFFFFFF, 0, 0xFF1B2838, 0, 0xFF3E4C5B,
            0xFF1B2838, 0xFFFFFFFF, 0xFFCBD3DC, 0xFFFFFFFF, 0xFFB9C3CE, 0xFF1B2838,
            0xFFFFFFFF, 0xFFB9C3CE, 0xFF7A8794, KEY_RADIUS, true);

    /** Oscuro neutro; cian apagado solo en Enter y mayusculas. */
    static final Theme NOCHE = new Theme("noche", R.string.theme_noche,
            0xFF0E1419, 0xFF18222B, 0, 0xFFDCE6EE, 0, 0xFFA7B4C0,
            0xFF6FB6CF, 0xFF0E1419, 0xFF131B22, 0xFF18222B, 0xFF2C3A46, 0xFF24303A,
            0xFFFFFFFF, 0xFF8FA0AE, 0xFF6B7987, KEY_RADIUS, false);

    /** Pantalla de datapad: fondo casi negro, teclas solo trazadas, glifos azul luminoso con halo. */
    static final Theme DATAPAD = new Theme("datapad", R.string.theme_datapad,
            0xFF060A0E, 0xFF0A1219, 0xFF1C4556, 0xFF7FD3F0, 0xFF7FD3F0, 0xFF5FAFC9,
            0xFF7FD3F0, 0xFF06202A, 0xFF0C1920, 0xFF0A1219, 0xFF16384A, 0xFF0E2430,
            0xFFA8E8FB, 0xFF3F8AA3, 0xFF2F6E84, KEY_RADIUS, false);

    /** Grafito, glifos blancos y un solo rojo apagado. */
    static final Theme IMPERIAL = new Theme("imperial", R.string.theme_imperial,
            0xFF1C1F23, 0xFF2B3035, 0, 0xFFF2F4F6, 0, 0xFFC7CCD2,
            0xFFB2302F, 0xFFFFFFFF, 0xFF24282C, 0xFF2B3035, 0xFF3F454C, 0xFF3A3F45,
            0xFFFFFFFF, 0xFF9AA2AA, 0xFF7E868E, KEY_RADIUS, false);

    /** Arena de Tatooine: tonos calidos, teclas hueso, acento naranja de atardecer. */
    static final Theme ARENA = new Theme("arena", R.string.theme_arena,
            0xFFE6DCC8, 0xFFF8F2E7, 0, 0xFF3A2C1E, 0, 0xFF6B5A48,
            0xFFC8541F, 0xFFFFF4EA, 0xFFD6C9AF, 0xFFF8F2E7, 0xFFC9BBA0, 0xFF3A2C1E,
            0xFFFFF4EA, 0xFFB8A78E, 0xFF9A8A72, KEY_RADIUS, true);

    /**
     * Santuario Jedi: tema claro y sereno, con la calma de un jardin zen. Fondo de marmol calido, teclas de arena,
     * glifos de madera; teclas de funcion en arena mas oscura, sin sombra ni borde y el verde
     * salvia solo en intro y mayusculas activas. Los tres materiales van del mas claro al mas oscuro (marmol, arena,
     * madera) para que la tinta se lea (5,5:1 sobre la tecla) sin un solo color saturado.
     */
    static final Theme SANTUARIO = new Theme("santuario", R.string.theme_santuario,
            0xFFF6F2EA, 0xFFE7DAC0, 0, 0xFF6F4D2E, 0, 0xFF6F4D2E,
            0xFF6B8F71, 0xFFFFFFFF, 0xFFD9C8A5, 0xFFEDE2CC, 0xFFCDBB96, 0xFF6F4D2E,
            0xFFFBF6EA, 0xFFD9C8A5, 0xFF85694A, KEY_RADIUS, false);

    /**
     * Templo Sith: negro rojizo, teclas de obsidiana con canto rojo, tinta roja con un halo rojo oscuro tenue y el rojo
     * vivo en intro y mayusculas activas, sin sombra. Rojo sobre negro, inconfundible frente al gris
     * neutro de Imperial.
     */
    static final Theme SITH = new Theme("sith", R.string.theme_sith,
            0xFF050304, 0xFF130708, 0xFF6E1118, 0xFFFF5A5A, 0xFF7A1010, 0xFFFF7A7A,
            0xFFE51C23, 0xFF1A0000, 0xFF1F0A0D, 0xFF0E0506, 0xFF4A0F15, 0xFF130708,
            0xFFFF5A5A, 0xFFB36B6B, 0xFFB36B6B, KEY_RADIUS, false);

    /**
     * Contraste (accesibilidad): fondo negro, teclas blancas con borde negro de 2 dp, glifo negro, acento amarillo
     * con icono negro. Sin halo ni sombra y esquinas de 4 dp, para que cada tecla se recorte sin matices.
     */
    static final Theme CONTRASTE = new Theme("contraste", R.string.theme_contraste,
            0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFF000000, 0, 0xFF000000,
            0xFFFFD600, 0xFF000000, 0xFFE6E6E6, 0xFFFFFFFF, 0xFFBDBDBD, 0xFFFFFFFF,
            0xFF000000, 0xFF000000, 0xFF000000, KEY_RADIUS, false, 2f);

    /**
     * El del modo chill del juego: a la luz de una vela. Casi negro, con tinta ambar y acento ambar algo mas hondo, y
     * sin azul: todos sus colores van del rojo al amarillo, con el azul muy por debajo del rojo (la luz azul es la
     * que mas despierta y la que mas retrasa el sueno; la roja y la ambar, la que menos) y con poca luz en total. No
     * es un tema del teclado (no esta en {@link #ALL} ni se puede elegir): solo lo usa la pagina del juego mientras
     * ese modo esta encendido.
     */
    static final Theme CHILL = new Theme("chill", R.string.juego_chill,
            0xFF0D0805, 0xFF1D120A, 0, 0xFFE2A862, 0, 0xFFB88A52,
            0xFFC0823E, 0xFF170D05, 0xFF170E08, 0xFF1D120A, 0xFF3A2412, 0xFF2A1A0E,
            0xFFF0C688, 0xFFA57C4A, 0xFF9A7446, KEY_RADIUS, false);

    static final Theme[] ALL = {ESTELAR, NOCHE, DATAPAD, IMPERIAL, ARENA, SANTUARIO, SITH, CONTRASTE};   // Contraste siempre el ultimo (accesibilidad)
    static final Theme DEFAULT = ESTELAR;

    static Theme byId(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return DEFAULT;
    }

    // ------------------------------------------------------------------ automaticos (siguen el modo oscuro del telefono)

    /** Los valores guardados que no son un tema fijo: Republica ("auto"), Imperio ("auto_imperio") y Templos ("auto_templos"). */
    static final String[] AUTOS = {Prefs.THEME_AUTO, Prefs.THEME_AUTO_IMPERIO, Prefs.THEME_AUTO_TEMPLOS};

    /** True si el valor guardado en Prefs.THEME es uno de los automaticos (Prefs.theme lo resuelve). */
    static boolean isAuto(String pref) {
        return Prefs.THEME_AUTO.equals(pref) || Prefs.THEME_AUTO_IMPERIO.equals(pref) || Prefs.THEME_AUTO_TEMPLOS.equals(pref);
    }

    /** Tema de dia de un automatico: Arena para Imperio, Santuario Jedi para Templos, Nucleo (Estelar) para Republica y el resto. */
    static Theme autoDay(String pref) {
        if (Prefs.THEME_AUTO_IMPERIO.equals(pref)) return ARENA;
        if (Prefs.THEME_AUTO_TEMPLOS.equals(pref)) return SANTUARIO;
        return ESTELAR;
    }

    /** Tema de noche de un automatico: Imperial para Imperio, Templo Sith para Templos, Borde Exterior (Noche) para Republica. */
    static Theme autoNight(String pref) {
        if (Prefs.THEME_AUTO_IMPERIO.equals(pref)) return IMPERIAL;
        if (Prefs.THEME_AUTO_TEMPLOS.equals(pref)) return SITH;
        return NOCHE;
    }

    /** Nombre visible (recurso) de un automatico. */
    static int autoName(String pref) {
        if (Prefs.THEME_AUTO_IMPERIO.equals(pref)) return R.string.theme_auto_imperio;
        if (Prefs.THEME_AUTO_TEMPLOS.equals(pref)) return R.string.theme_auto_templos;
        return R.string.theme_auto_republic;
    }

    /** Subtitulo (recurso) de un automatico: que tema va de dia y cual de noche. */
    static int autoSub(String pref) {
        if (Prefs.THEME_AUTO_IMPERIO.equals(pref)) return R.string.theme_auto_imperio_sub;
        if (Prefs.THEME_AUTO_TEMPLOS.equals(pref)) return R.string.theme_auto_templos_sub;
        return R.string.theme_auto_republic_sub;
    }
}
