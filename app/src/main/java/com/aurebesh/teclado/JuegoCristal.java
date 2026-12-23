package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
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
 *
 * <p><b>El liquido.</b> Dentro de los paneles de la mesa y de las cartas de mano se mueven despacio unas manchas de
 * color ({@link Liquido}), entre el relleno del cristal y su esmerilado. En los paneles son del acento del tema; en
 * las cartas, de un tono mas hondo de su propio color, nunca mas claro que la carta: bajo la cifra blanca solo
 * pueden oscurecer. Para eso una carta se pinta en tres pasos: {@link #cartaFondo}, {@link #cartaLiquido} y
 * {@link #cartaEncima}. El tema de alto contraste no lleva liquido.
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
    /** El liquido del cristal: dos tonos del tema que se mueven despacio dentro de los paneles (0 = sin liquido). */
    final int liquido1, liquido2;
    /**
     * Todo lo que puede quedar debajo de un texto DENTRO de un panel: el cristal del panel (con el turno o sin el)
     * sobre la pagina, con el liquido o sin el y con el velo de quien no tiene el turno o sin el. Y lo mismo con
     * una carta neutra encima. Las tintas se corrigen tambien contra todo esto.
     */
    final int[] interiores, interioresCarta;
    /** El velo de una carta de la rejilla de quien ya se planto o se paso: va bajo la cifra. */
    final int veloCarta;
    /**
     * El liquido de las cartas de mano: dos tonos mas hondos del azul de las que suman y dos del rojo de las que
     * restan (0 = sin liquido). Ninguno es mas claro que su carta: al mezclarse solo puede oscurecer lo que el
     * blanco de la cifra tiene debajo.
     */
    final int azulHondo1, azulHondo2, rojoHondo1, rojoHondo2;
    /**
     * El liquido de los dos botones de la mesa: dos tonos para el principal (mas hondos que su acento, como en una
     * carta) y dos para el secundario (los del liquido de los paneles). Con la fuerza que deja leer el rotulo: lo
     * escrito encima sigue a 5:1 o, si ya iba mas justo, el liquido no le quita nada (0 = sin liquido).
     */
    final int botonLiquido1, botonLiquido2, neutroLiquido1, neutroLiquido2;

    // Tintas (opacas, ya corregidas)
    final int tinta;             // texto principal
    final int tenue;             // texto secundario
    final int acento;            // el acento como texto (>= 4,5:1)
    final int acentoTrazo;       // el acento como trazo: anillos, marcas, bordes (>= 3:1)
    final int mal;               // aviso (pasarse, falta saldo) como texto
    final int sobreTinte;        // texto sobre las cartas azules y rojas
    final int sobreRelleno;      // texto sobre el boton principal
    final int insignia;          // el disco de la pista (esta carta te deja en 20): el acento, opaco
    final int sobreInsignia;     // lo escrito dentro del disco (>= 4,5:1)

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
    /** El grano de las cartas de color: no aclara en media (bajo la cifra blanca no puede restarle contraste). */
    private final Paint granoTinte = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient brilloUnidad, brilloTinteUnidad, cantoUnidad;
    private final LinearGradient brumaTinteUnidad, brumaNeutraUnidad;
    private final Matrix encaje = new Matrix();
    private final Path forma = new Path(), mitad = new Path(), mitadRoja = new Path(), corte = new Path();
    private final RectF caja = new RectF(), dentro = new RectF(), cajaInsignia = new RectF();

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
            veloCarta = 0x40000000;      // alto contraste: una carta blanca no puede perder mas, o su cifra negra deja de leerse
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
            veloCarta = veloPanel;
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
            veloCarta = veloPanel;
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

        // El liquido: el acento y un segundo tono suyo, con poca opacidad (se ve a traves del esmerilado). Tan vivo
        // como deje la lectura: si con el debajo la tinta mas fuerte no llegara a leerse en algun rincon de un panel
        // (una carta neutra sobre las dos manchas a la vez, por ejemplo), se rebaja hasta que si
        if (contraste) {
            liquido1 = liquido2 = 0;
            interiores = new int[0];
            interioresCarta = new int[0];
        } else {
            // Su color es el del acento del tema, pero con cuerpo: bien saturado y, sobre fondo oscuro, hondo en vez
            // de luminoso (asi se ve como color y no como claridad, que es lo que le quitaria sitio a la lectura)
            float[] hsv = new float[3];
            android.graphics.Color.colorToHSV(t.accent, hsv);
            float tinte = hsv[0], viveza = hsv[1];
            int tono1 = android.graphics.Color.HSVToColor(new float[]{tinte, Math.max(oscuro ? 0.80f : 0.45f, Math.min(viveza, 0.90f)), oscuro ? 0.66f : 0.82f});
            int tono2 = android.graphics.Color.HSVToColor(new float[]{(tinte + (oscuro ? 22f : 340f)) % 360f,
                    Math.max(oscuro ? 0.75f : 0.40f, Math.min(viveza, 0.85f)), oscuro ? 0.44f : 0.66f});
            int alfa1 = oscuro ? 0x8C : 0x40, alfa2 = oscuro ? 0x80 : 0x33;
            if (oscuro) {
                // Sobre fondo oscuro lo escrito es claro y ya va justo: el liquido no puede ACLARAR lo que tiene
                // debajo. Se le baja la luz hasta que no pase de la del cristal del panel con el turno sobre la
                // pagina (el mas claro de los dos paneles sin velo): al mezclarse solo puede dejar igual u
                // oscurecer, y se ve como color mas hondo, no como claridad
                double tope = AppPalette.luminance(sobre(panelVivo, fondo));
                tono1 = hondo(tono1, tope);
                tono2 = hondo(tono2, tope * 0.8);
            }
            int[] rellenos = {panel, panelVivo};
            int[] dentro = new int[bases.length * rellenos.length * 4 * 2];
            int[] dentroCarta = new int[dentro.length];
            int l1 = 0, l2 = 0;
            for (int fuerza = 10; fuerza >= 0; fuerza--) {
                l1 = AppPalette.alpha(tono1, alfa1 * fuerza / 10);
                l2 = AppPalette.alpha(tono2, alfa2 * fuerza / 10);
                int n = 0;
                double peor = 21;
                for (int i = 0; i < bases.length; i++) {
                    for (int f = 0; f < rellenos.length; f++) {
                        for (int mezcla = 0; mezcla < 4; mezcla++) {
                            int s = sobre(rellenos[f], bases[i]);
                            if ((mezcla & 1) != 0) s = sobre(l1, s);
                            if ((mezcla & 2) != 0) s = sobre(l2, s);
                            for (int conVelo = 0; conVelo < 2; conVelo++) {
                                int v = conVelo == 1 ? sobre(veloPanel, s) : s;
                                dentro[n] = v;
                                dentroCarta[n] = sobre(cartaNeutra, v);
                                peor = Math.min(peor, Math.min(AppPalette.contrast(oscuro ? BLANCO : NEGRO, v),
                                        AppPalette.contrast(oscuro ? BLANCO : NEGRO, dentroCarta[n])));
                                n++;
                            }
                        }
                    }
                }
                if (peor >= 5.0) break;                  // con margen: el texto secundario y el acento tambien van ahi
            }
            liquido1 = l1;
            liquido2 = l2;
            interiores = dentro;
            interioresCarta = dentroCarta;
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
            // ... y contra lo de dentro de los paneles: con el liquido debajo y con el velo de quien no tiene el turno
            int[] todo = junta(superficies, junta(interiores, interioresCarta));
            int[] sinCartasTodo = junta(sinCartas, interiores);
            tinta = AppPalette.toward(pal.onBg, extremo, 4.5, todo);
            tenue = AppPalette.toward(pal.onBgSecondary, tinta, 4.5, todo);
            acento = AppPalette.toward(pal.accent, tinta, 4.5, sinCartasTodo);
            acentoTrazo = AppPalette.toward(pal.accent, tinta, 3.0, sinCartasTodo);
            mal = AppPalette.toward(oscuro ? 0xFFFF8A80 : 0xFFC62828, tinta, 4.5, sinCartasTodo);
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
        if (contraste) {
            azulHondo1 = azulHondo2 = rojoHondo1 = rojoHondo2 = 0;
        } else {
            // El liquido de una carta: su mismo color, mas hondo (hacia el negro) y con un segundo tono algo girado
            // (el azul hacia el violeta, el rojo hacia el vino). Con la luz por debajo de la de la carta sobre lo
            // mas oscuro que pueda tener debajo: se mezcle como se mezcle, bajo la cifra blanca nunca aclara
            azulHondo1 = AppPalette.alpha(masHondo(azul, 0.44f, 0f), 0xA6);
            azulHondo2 = AppPalette.alpha(masHondo(azul, 0.28f, 20f), 0x99);
            rojoHondo1 = AppPalette.alpha(masHondo(rojo, 0.44f, 0f), 0xA6);
            rojoHondo2 = AppPalette.alpha(masHondo(rojo, 0.28f, -14f), 0x99);
        }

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
        insignia = AppPalette.alpha(pal.accent, 0xFF);
        sobreInsignia = AppPalette.contrast(encima, insignia) >= 4.5 ? encima
                : AppPalette.contrast(BLANCO, insignia) >= AppPalette.contrast(NEGRO, insignia) ? BLANCO : NEGRO;
        double borde = 21;
        for (int i = 0; i < superficies.length; i++) {
            if (i % 6 == 2 || i % 6 == 3) continue;
            borde = Math.min(borde, AppPalette.contrast(sobre(capa, superficies[i]), superficies[i]));
        }
        rellenoAnillo = borde >= 3.0 ? 0 : acentoTrazo;

        // El liquido de los dos botones de la mesa, que van sobre la pagina. La regla es la de las cartas: bajo un
        // rotulo claro el liquido nunca aclara (tonos mas hondos que el cristal), y bajo uno oscuro puede oscurecer
        // solo mientras el rotulo siga a 5:1; si ni asi cabe, va hacia la luz, que al rotulo oscuro no le quita nada
        if (contraste) {
            botonLiquido1 = botonLiquido2 = neutroLiquido1 = neutroLiquido2 = 0;
        } else {
            // El principal: el acento mas hondo y un segundo tono algo girado, como en las cartas de color
            int[] b = fuerzaLiquido(relleno, sobreRelleno,
                    AppPalette.alpha(masHondo(relleno, 0.44f, 0f), 0xA6), AppPalette.alpha(masHondo(relleno, 0.28f, 20f), 0x99));
            if ((b[0] >>> 24) < 0x40 && AppPalette.luminance(sobreRelleno) < luzMinima(relleno)) {
                b = fuerzaLiquido(relleno, sobreRelleno,
                        AppPalette.alpha(masClaro(relleno, 0.42f, 0f), 0x99), AppPalette.alpha(masClaro(relleno, 0.26f, 16f), 0x8C));
            }
            botonLiquido1 = b[0];
            botonLiquido2 = b[1];
            // El secundario: el color del acento del tema. Sobre fondo oscuro (rotulo claro), hondo: con la luz por
            // debajo de la del propio cristal sobre lo mas oscuro de la pagina; sobre fondo claro, el tinte suave
            // de los paneles
            int n1 = liquido1, n2 = liquido2, alfa1 = 0x4D, alfa2 = 0x40;
            if (oscuro) {
                float[] hsv = new float[3];
                android.graphics.Color.colorToHSV(t.accent, hsv);
                double tope = luzMinima(cartaNeutra);
                n1 = hondo(android.graphics.Color.HSVToColor(new float[]{hsv[0], Math.max(0.80f, Math.min(hsv[1], 0.92f)), 0.70f}), tope);
                n2 = hondo(android.graphics.Color.HSVToColor(new float[]{(hsv[0] + 24f) % 360f, Math.max(0.78f, Math.min(hsv[1], 0.90f)), 0.55f}), tope * 0.8);
                alfa1 = 0xB8;
                alfa2 = 0xA6;
            }
            int[] n = fuerzaLiquido(cartaNeutra, tinta, AppPalette.alpha(n1, alfa1), AppPalette.alpha(n2, alfa2));
            neutroLiquido1 = n[0];
            neutroLiquido2 = n[1];
        }

        // La bruma: lechosa en la franja de arriba, nada donde va la cifra (se acaba justo antes: el blanco de
        // encima se mide contra el color limpio) y una sombra leve abajo
        brumaTinteUnidad = new LinearGradient(0f, 0f, 0f, 1f,
                new int[]{brumaTinte, AppPalette.alpha(BLANCO, (brumaTinte >>> 24) / 2), 0x00FFFFFF, 0x00000000, sombraAbajo},
                new float[]{0f, 0.13f, BRUMA_FIN, 0.68f, 1f}, Shader.TileMode.CLAMP);
        brumaNeutraUnidad = new LinearGradient(0f, 0f, 0f, 1f,
                new int[]{brumaNeutra, AppPalette.alpha(BLANCO, (brumaNeutra >>> 24) / 2), 0x00FFFFFF, 0x00000000, AppPalette.alpha(NEGRO, (sombraAbajo >>> 24) / 2)},
                new float[]{0f, 0.13f, BRUMA_FIN, 0.68f, 1f}, Shader.TileMode.CLAMP);
        grano.setShader(contraste ? null : granoFino(oscuro ? 0x1A : 0x2E, oscuro ? 0x12 : 0x0A));
        granoTinte.setShader(contraste ? null : granoFino(oscuro ? 0x0C : 0x14, oscuro ? 0x26 : 0x2A));
        brilloUnidad = new LinearGradient(0f, 0f, 1f, 1f, new int[]{brilloArriba, 0x00FFFFFF, brilloAbajo},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        // El brillo de las cartas de color muere antes de la cifra (0,34 de la diagonal): bajo el blanco, color limpio
        brilloTinteUnidad = new LinearGradient(0f, 0f, 1f, 1f, new int[]{brilloTinte, 0x00FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.34f, 1f}, Shader.TileMode.CLAMP);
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

    /** Ese color con la misma tinta y viveza pero la luz rebajada hasta no pasar de esa luminancia. */
    private static int hondo(int color, double tope) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        int c = color;
        while (AppPalette.luminance(c) > tope && hsv[2] > 0.06f) {
            hsv[2] -= 0.01f;
            c = android.graphics.Color.HSVToColor(hsv);
        }
        return c;
    }

    /** La luminancia mas baja con la que puede verse esa capa de carta: sobre la mas oscura de las superficies. */
    double luzMinima(int capa) {
        double min = 1;
        for (int i = 0; i < superficies.length; i++) min = Math.min(min, AppPalette.luminance(sobre(capa, superficies[i])));
        return min;
    }

    /**
     * Un tono mas hondo del color de esa carta para su liquido: oscurecido esa fraccion hacia el negro, con el
     * tinte girado esos grados y, por si el giro le diera luz, rebajado hasta quedar por debajo de la carta.
     */
    private int masHondo(int capa, float haciaNegro, float giro) {
        int base = AppPalette.blend(capa | 0xFF000000, NEGRO, haciaNegro);
        if (giro != 0f) {
            float[] hsv = new float[3];
            android.graphics.Color.colorToHSV(base, hsv);
            hsv[0] = (hsv[0] + giro + 360f) % 360f;
            base = android.graphics.Color.HSVToColor(hsv);
        }
        return hondo(base, luzMinima(capa) * 0.9);
    }

    /**
     * Un tono mas claro del color de esa capa para un liquido que no puede oscurecer: aclarado esa fraccion hacia el
     * blanco, con el tinte girado esos grados y, por si el giro le quitara luz, subido hasta quedar por encima de
     * la capa sobre lo mas claro que pueda tener debajo.
     */
    private int masClaro(int capa, float haciaBlanco, float giro) {
        int base = AppPalette.blend(capa | 0xFF000000, BLANCO, haciaBlanco);
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(base, hsv);
        hsv[0] = (hsv[0] + giro + 360f) % 360f;
        double suelo = 0;
        for (int i = 0; i < superficies.length; i++) suelo = Math.max(suelo, AppPalette.luminance(sobre(capa, superficies[i])));
        int c = android.graphics.Color.HSVToColor(hsv);
        while (AppPalette.luminance(c) < suelo * 1.1 && (hsv[2] < 1f || hsv[1] > 0.02f)) {
            if (hsv[2] < 1f) hsv[2] = Math.min(1f, hsv[2] + 0.01f);
            else hsv[1] = Math.max(0f, hsv[1] - 0.02f);
            c = android.graphics.Color.HSVToColor(hsv);
        }
        return c;
    }

    private static int[] junta(int[] a, int[] b) {
        int[] out = new int[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /**
     * El grano del cristal esmerilado: motas claras (hasta esa opacidad; 0 = ninguna) y oscuras muy leves, de un
     * pixel, repetidas. Siempre las mismas.
     */
    private static Shader granoFino(int claro, int sombra) {
        int n = 96;
        int[] px = new int[n * n];
        java.util.Random azar = new java.util.Random(20);
        for (int i = 0; i < px.length; i++) {
            int v = azar.nextInt(256);
            if (v < 96) px[i] = claro == 0 ? 0 : (azar.nextInt(claro + 1) << 24) | 0xFFFFFF;
            else if (v > 190) px[i] = azar.nextInt(sombra + 1) << 24;
        }
        Bitmap b = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        return new android.graphics.BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    /**
     * Los dos tonos del liquido de un boton de la mesa: va dentro de esa capa, con ese texto encima y sobre la
     * pagina (con cualquiera de sus manchas o sin ellas). Con la opacidad rebajada lo que haga falta: el texto debe
     * leerse a 5:1 sobre cualquiera de los dos tonos y sobre los dos a la vez; si sin liquido ya iba por debajo de
     * eso, el liquido no puede quitarle nada. De no poder, sin liquido (opacidad 0).
     */
    private int[] fuerzaLiquido(int capa, int texto, int tono1, int tono2) {
        double sinLiquido = 21;
        for (int i = 0; i < superficies.length; i += 6) sinLiquido = Math.min(sinLiquido, AppPalette.contrast(texto, sobre(capa, superficies[i])));
        double pide = Math.min(5.0, sinLiquido);
        int a1 = tono1 >>> 24, a2 = tono2 >>> 24;
        for (int fuerza = 10; fuerza > 0; fuerza--) {
            int l1 = AppPalette.alpha(tono1, a1 * fuerza / 10), l2 = AppPalette.alpha(tono2, a2 * fuerza / 10);
            double min = 21;
            for (int i = 0; i < superficies.length; i += 6) {            // solo la pagina: ahi van estos botones
                int s = sobre(capa, superficies[i]);
                min = Math.min(min, Math.min(AppPalette.contrast(texto, sobre(l1, s)),
                        Math.min(AppPalette.contrast(texto, sobre(l2, s)), AppPalette.contrast(texto, sobre(l2, sobre(l1, s))))));
            }
            if (min >= pide) return new int[]{l1, l2};
        }
        return new int[]{0, 0};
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
        bajoLamina(cv, r, radio, capa, conSombra);
        lleno.setColor(capa);
        cv.drawRoundRect(r, radio, radio, lleno);
        acabado(cv, r, radio, tenida(capa));
        if (capa == relleno && rellenoAnillo != 0) anillo(cv, r, radio, rellenoAnillo, Math.max(1.5f, 1.5f * dp));
    }

    /** Lo que asoma por debajo de una lamina: el halo de su color si es azul o roja; si no, una sombra blanda. */
    private void bajoLamina(Canvas cv, RectF r, float radio, int capa, boolean conSombra) {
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
    }

    private static final int[] HALO_ALFAS = {0x5C, 0x33, 0x17};

    /** Lo escrito en un control apagado: la tinta rebajada, pero a 3:1 como poco de su cristal con el velo encima. */
    int tintaApagada(int capa, int encima) {
        int[] fondos = new int[superficies.length / 6 * 2];
        for (int i = 0, n = 0; i < superficies.length; i += 6) {
            fondos[n++] = sobre(velo, sobre(capa, superficies[i]));          // un boton sobre la pagina
            fondos[n++] = sobre(velo, sobre(capa, superficies[i + 1]));      // una ficha sobre un panel
        }
        int hacia = AppPalette.isLight(fondos[0]) ? NEGRO : BLANCO;
        return AppPalette.toward(AppPalette.blend(fondos[0], encima, 0.45f), hacia, 3.0, fondos);
    }

    /** La luz que deja pasar un cristal de color: un halo de su tono que asoma por debajo, mas tenue cuanto mas lejos. */
    private void halo(Canvas cv, RectF r, float radio, int capa) {
        int guardado = cv.save();
        forma.rewind();
        forma.addRoundRect(r, radio, radio, Path.Direction.CW);
        cv.clipOutPath(forma);                           // solo asoma: el cristal es translucido y no debe ensuciarse
        for (int i = 0; i < 3; i++) {
            float baja = (0.9f + 0.9f * i) * dp, abre = 0.3f * i * dp;   // cabe en el margen que la vista deja a la carta
            lleno.setColor(AppPalette.alpha(capa, HALO_ALFAS[i]));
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
            cv.drawRoundRect(r, radio, radio, deColor ? granoTinte : grano);
            trazo.setStrokeWidth(cantoPx);
            int vueltas = Math.min(r.width(), r.height()) >= 44f * dp ? 3 : 1;   // en una carta pequena, un solo trazo
            for (int i = 0; i < vueltas; i++) {
                float m = cantoPx * (i + 1.5f);
                trazo.setColor(deColor ? resplandor[i] : AppPalette.alpha(BLANCO, (resplandor[i] >>> 24) / 2));
                caja.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
                cv.drawRoundRect(caja, Math.max(0f, radio - m), Math.max(0f, radio - m), trazo);
            }
        }
        // El brillo diagonal de un cristal de color solo donde no hay escarcha (las laminas pequenas): con ella, la luz
        // la pone la bruma de arriba y debajo de la cifra el color queda limpio
        if (deColor && brilloTinte != 0 && !escarcha) {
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
        carta(cv, r, tipo, signo, cifras, ayuda, apagada, 0);
    }

    /** Ademas, {@code capaVelo} (0 = ninguno): el velo de una carta cerrada, que oscurece el cristal BAJO lo escrito. */
    void carta(Canvas cv, RectF r, int tipo, String signo, String cifras, boolean ayuda, boolean apagada, int capaVelo) {
        cartaFondo(cv, r, tipo, !apagada && capaVelo == 0);
        cartaEncima(cv, r, tipo, signo, cifras, ayuda, apagada, capaVelo);
    }

    /** Las dos mitades de una carta doble en {@code r}: la de arriba a la izquierda (azul) y la de abajo a la derecha (roja). */
    private void mitades(RectF r, float radio) {
        forma.rewind();
        forma.addRoundRect(r, radio, radio, Path.Direction.CW);
        corte.rewind();
        corte.moveTo(r.right, r.top);
        corte.lineTo(r.right, r.bottom);
        corte.lineTo(r.left, r.bottom);
        corte.close();
        mitadRoja.rewind();
        mitadRoja.op(forma, corte, Path.Op.INTERSECT);
        corte.rewind();
        corte.moveTo(r.left, r.top);
        corte.lineTo(r.right, r.top);
        corte.lineTo(r.left, r.bottom);
        corte.close();
        mitad.rewind();
        mitad.op(forma, corte, Path.Op.INTERSECT);
    }

    /**
     * Lo de debajo de una carta: su halo (si {@code conHalo}) y su color. Es lo unico que hay bajo el liquido de
     * una carta de mano; lo demas ({@link #cartaEncima}) va encima.
     */
    void cartaFondo(Canvas cv, RectF r, int tipo, boolean conHalo) {
        float radio = radioCarta(r);
        if (tipo == JuegoCarta.DOBLE) {
            // El halo (mezcla de sus dos colores) y sus dos mitades en diagonal: azul arriba a la izquierda, roja abajo a la derecha
            if (sombra != 0 && conHalo) halo(cv, r, radio, AppPalette.blend(azul, rojo, 0.5f));
            mitades(r, radio);
            lleno.setColor(rojo);
            cv.drawPath(mitadRoja, lleno);
            lleno.setColor(azul);
            cv.drawPath(mitad, lleno);
        } else {
            int capa = capaCarta(tipo, true);
            bajoLamina(cv, r, radio, capa, conHalo);
            lleno.setColor(capa);
            cv.drawRoundRect(r, radio, radio, lleno);
        }
    }

    /**
     * El liquido de una carta de mano, entre su color y su esmerilado: recortado a la carta y, en la doble, cada
     * tono en su mitad (el azul hondo en la azul y el rojo hondo en la roja).
     */
    void cartaLiquido(Canvas cv, RectF r, int tipo, Liquido l) {
        if (l == null) return;
        // Un pelo por dentro del borde de la carta: en el px del borde, suavizado, la carta solo cubre a medias y
        // el liquido (que sobre una pagina oscura es mas claro que la pagina) no debe asomar por el. Encima va el canto
        float m = Math.max(1f, 0.6f * dp);
        float radio = Math.max(0f, radioCarta(r) - m);
        dentro.set(r.left + m, r.top + m, r.right - m, r.bottom - m);
        if (tipo == JuegoCarta.DOBLE) {
            mitades(dentro, radio);
            l.pintar(cv, r, mitad, mitadRoja);
        } else {
            forma.rewind();
            forma.addRoundRect(dentro, radio, radio, Path.Direction.CW);
            l.pintar(cv, r, forma, forma);
        }
    }

    /**
     * Lo de encima de una carta ya rellena: la diagonal de la doble, el esmerilado y el canto, el velo de una carta
     * cerrada, la cifra con su signo, la cifra de ayuda y el velo de la que ahora no se puede usar.
     */
    void cartaEncima(Canvas cv, RectF r, int tipo, String signo, String cifras, boolean ayuda, boolean apagada, int capaVelo) {
        float w = r.width(), h = r.height();
        float radio = radioCarta(r);
        if (tipo == JuegoCarta.DOBLE) {
            // La diagonal, marcada con una linea fina clara: se ve la particion aunque no se distingan los colores
            trazo.setColor(AppPalette.alpha(BLANCO, contraste ? 0xFF : 0x8C));
            trazo.setStrokeWidth(Math.max(1f, contraste ? 2f * dp : dp));
            float m = radio * 0.45f;
            cv.drawLine(r.right - m, r.top + m * (h / w), r.left + m, r.bottom - m * (h / w), trazo);
            acabado(cv, r, radio, true);
        } else {
            int capa = capaCarta(tipo, true);
            acabado(cv, r, radio, tenida(capa));
            if (capa == relleno && rellenoAnillo != 0) anillo(cv, r, radio, rellenoAnillo, Math.max(1.5f, 1.5f * dp));
        }

        int color = tintaCarta(tipo);
        if (capaVelo != 0) {
            velar(cv, r, radio, capaVelo);
            // Una tinta oscura sobre carta clara se oscurece con el velo (gana contraste); una clara se pinta limpia encima
            if (tipo == NEUTRA && AppPalette.luminance(color) < 0.18) color = sobre(capaVelo, color);
        }
        boolean conAyuda = ayuda && h >= 30f * dp;
        float alto = h * (conAyuda ? 0.27f : 0.31f);
        float cy = r.top + h * (conAyuda ? 0.42f : 0.5f);
        String rotulo = signo + cifras;
        numeroCentrado(cv, rotulo, r.centerX(), cy, alto, w * 0.80f, color);
        if (conAyuda) {
            letra.setTypeface(medio);
            letra.setTextAlign(Paint.Align.CENTER);
            letra.setTextSize(Math.max(8f * dp, Math.min(h * 0.15f, 15f * dp)));
            letra.setColor(tipo == NEUTRA && !contraste && capaVelo == 0 ? tenue : color);
            Paint.FontMetrics fm = letra.getFontMetrics();
            cv.drawText(cifras, r.centerX(), r.top + h * 0.775f - (fm.ascent + fm.descent) / 2f, letra);
        }
        if (apagada) velar(cv, r, radio, velo);
    }

    /**
     * El destello: una estrella de cuatro puntas con centro en (cx, cy). Marca, junto a su contador, a quien va por
     * delante en la ronda (es una forma, no solo un color).
     */
    void destello(Canvas cv, float cx, float cy, float radio, int color) {
        float c = radio * 0.22f;                          // cuanto se mete hacia el centro entre punta y punta
        forma.rewind();
        forma.moveTo(cx, cy - radio);
        forma.quadTo(cx + c, cy - c, cx + radio, cy);
        forma.quadTo(cx + c, cy + c, cx, cy + radio);
        forma.quadTo(cx - c, cy + c, cx - radio, cy);
        forma.quadTo(cx - c, cy - c, cx, cy - radio);
        forma.close();
        lleno.setColor(color);
        cv.drawPath(forma, lleno);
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

    /**
     * Donde va la insignia de la pista en una carta pintada en {@code r}: un disco en su esquina de arriba a la
     * derecha, siempre por encima de donde empieza la cifra de la carta. Devuelve el mismo rectangulo cada vez.
     */
    RectF rectInsignia(RectF r) {
        float w = r.width();
        float radio = Math.min(Math.max(w * 0.14f, 9f * dp), w * 0.18f), m = w * 0.045f;
        float cx = r.right - m - radio, cy = r.top + m + radio;
        cajaInsignia.set(cx - radio, cy - radio, cx + radio, cy + radio);
        return cajaInsignia;
    }

    /**
     * La pista: esta carta, jugada ahora, deja en 20 justos. Un disco del acento del tema con un aro del color de
     * la pagina (que lo separa del color de la carta) y el 20 dentro: en cifras Aurebesh o, con la ayuda encendida,
     * en cifras normales.
     */
    void insignia(Canvas cv, RectF r, boolean ayuda) {
        RectF z = rectInsignia(r);
        float cx = z.centerX(), cy = z.centerY(), radio = z.width() / 2f;
        lleno.setStyle(Paint.Style.FILL);
        lleno.setColor(fondo | 0xFF000000);
        cv.drawCircle(cx, cy, radio + Math.max(1.5f, 1.5f * dp), lleno);
        lleno.setColor(insignia);
        cv.drawCircle(cx, cy, radio, lleno);
        String veinte = String.valueOf(JuegoPartida.OBJETIVO);
        if (ayuda) {
            letra.setTypeface(negrita);
            letra.setTextAlign(Paint.Align.CENTER);
            letra.setTextSize(radio * 1.05f);
            letra.setColor(sobreInsignia);
            Paint.FontMetrics fm = letra.getFontMetrics();
            cv.drawText(veinte, cx, cy - (fm.ascent + fm.descent) / 2f, letra);
        } else {
            numeroCentrado(cv, veinte, cx, cy, radio * 0.78f, radio * 1.45f, sobreInsignia);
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

    /** El liquido de un panel (cada panel el suyo: {@code semilla} decide por donde se mueven sus manchas); null sin liquido. */
    Liquido liquido(int semilla) {
        return (liquido1 >>> 24) == 0 && (liquido2 >>> 24) == 0 ? null : new Liquido(this, semilla);
    }

    /**
     * El liquido de una carta de mano de ese tipo: dos tonos mas hondos de su color (en la doble, el azul hondo y
     * el rojo hondo, cada uno para su mitad), en manchas mas pequenas que las de un panel. null si la carta no lo
     * lleva: el tema de alto contraste y las del mazo principal.
     */
    Liquido liquidoCarta(int tipo, int semilla) {
        if (contraste || tipo == NEUTRA || (azulHondo1 >>> 24) == 0) return null;
        int uno = tipo == JuegoCarta.NEGATIVA ? rojoHondo1 : azulHondo1;
        int otro = tipo == JuegoCarta.POSITIVA ? azulHondo2 : tipo == JuegoCarta.NEGATIVA ? rojoHondo2 : rojoHondo1;
        return new Liquido(uno, otro, 101 + semilla, 0.7f, 26);
    }

    /**
     * El liquido de un boton de la mesa, el principal o el secundario; null si no lo lleva (tema de alto contraste, o
     * un tema donde el rotulo no dejaria sitio para el). Manchas algo mayores que las de un panel: el boton es bajo.
     */
    Liquido liquidoBoton(boolean principal, int semilla) {
        int uno = principal ? botonLiquido1 : neutroLiquido1, otro = principal ? botonLiquido2 : neutroLiquido2;
        if ((uno >>> 24) == 0 && (otro >>> 24) == 0) return null;
        return new Liquido(uno, otro, 211 + semilla, 1.25f, 48);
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
        private Liquido liquido;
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

        /** El liquido de este cristal, o null. */
        Liquido liquido() { return liquido; }

        /** True si ahora mismo esta apagado (la vista que lo lleva de fondo no se puede usar). */
        boolean apagado() { return apagado; }

        /** El liquido que se mueve dentro de este cristal (null = ninguno): se pinta bajo el brillo, el grano y el canto. */
        Vidrio liquido(Liquido l) {
            liquido = l;
            invalidateSelf();
            return this;
        }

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
            // Apagado (un boton que ahora no se puede usar) no ensena su liquido: bajo el velo, el rotulo apagado
            // se mide contra el cristal liso
            if (liquido != null && !apagado) liquido.pintar(cv, r, forma);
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

    /**
     * El liquido del cristal: dentro de un panel, unas manchas del color del tema que se mueven muy despacio y se
     * funden unas con otras como algo viscoso. Se pinta entre el relleno del cristal y su esmerilado, asi que se ve a
     * traves del grano y del brillo.
     *
     * <p>Es barato a proposito. Las manchas se dibujan sumadas en un mapa de bits minusculo y se amplian con un
     * filtro que convierte esa suma en una sola forma de borde blando (desenfocar y contrastar: donde dos manchas
     * se acercan, se unen). El movimiento es un bucle cerrado de {@link #BUCLE_MS}: cada mancha va y viene un numero
     * entero de veces por bucle, asi que al acabar empalma sin salto. No se crea ningun objeto al pintar.
     */
    static final class Liquido {
        /** Lo que dura el bucle del movimiento a velocidad 1. */
        static final long BUCLE_MS = 96000;
        private static final int ANCHO = 64;             // px de ancho del mapa de bits pequeno de un panel
        private static final int GOTAS = 4;              // manchas por tono
        private static final int DATOS = 11;

        private final int[] tonos = new int[2];
        private final float[] gotas = new float[2 * GOTAS * DATOS];
        private final Paint gota = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint umbral = new Paint();
        private final Paint salida = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final ColorMatrixColorFilter[] filtros = new ColorMatrixColorFilter[2];
        private final RadialGradient bola;
        // La suma de las manchas y, contrastada, la forma de cada tono. Una forma por tono: lo que se dibuja en el
        // lienzo de una vista no se copia en el acto (el lienzo solo apunta al mapa de bits), asi que reutilizar
        // uno para los dos tonos pintaria dos veces el ultimo
        private Bitmap campo;
        private Canvas lienzo;
        private final Bitmap[] formas = new Bitmap[2];
        private final Canvas[] lienzosForma = new Canvas[2];
        private final int ancho;                         // px de ancho del mapa de bits pequeno de este liquido
        private double fase;                             // ms recorridos dentro del bucle
        private long ultimo;                             // cuando se avanzo por ultima vez (0 = parado)

        Liquido(JuegoCristal k, int semilla) {
            this(k.liquido1, k.liquido2, semilla, 1f, ANCHO);
        }

        /**
         * Un liquido con esos dos tonos (con su opacidad; 0 = sin ese tono) y las manchas de ese tamano (1 = las de
         * un panel; menos para una carta, que es mas pequena y mas alta que ancha). {@code ancho}: los px del mapa
         * de bits pequeno donde se suman las manchas; cuanto menos, mas blando sale el borde al ampliarlo.
         */
        Liquido(int tono1, int tono2, int semilla, float tamano, int ancho) {
            this.ancho = ancho;
            tonos[0] = tono1;
            tonos[1] = tono2;
            java.util.Random azar = new java.util.Random(7919L * (semilla + 1));
            int[] idas = {2, 3, 4, 5}, vueltas = {3, 4, 5, 7};
            for (int i = 0; i < 2 * GOTAS; i++) {
                int o = i * DATOS;
                gotas[o] = 0.18f + 0.64f * azar.nextFloat();              // centro x
                gotas[o + 1] = 0.14f + 0.18f * azar.nextFloat();          // vaiven x
                gotas[o + 2] = idas[azar.nextInt(idas.length)];           // veces por bucle
                gotas[o + 3] = (float) (azar.nextFloat() * 2 * Math.PI);  // desfase
                gotas[o + 4] = 0.30f + 0.45f * azar.nextFloat();          // centro y
                gotas[o + 5] = 0.12f + 0.20f * azar.nextFloat();          // vaiven y
                gotas[o + 6] = vueltas[azar.nextInt(vueltas.length)];
                gotas[o + 7] = (float) (azar.nextFloat() * 2 * Math.PI);
                gotas[o + 8] = (0.30f + 0.20f * azar.nextFloat()) * tamano;   // radio, en altos del panel (se ve la mitad de dentro)
                gotas[o + 9] = 2 + azar.nextInt(2);                       // respiracion del radio
                gotas[o + 10] = (float) (azar.nextFloat() * 2 * Math.PI);
            }
            fase = azar.nextInt((int) BUCLE_MS);
            bola = new RadialGradient(0f, 0f, 1f, new int[]{0xD9FFFFFF, 0x80FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            gota.setShader(bola);
            gota.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
            for (int c = 0; c < 2; c++) {
                int t = tonos[c];
                float gana = 3.2f;                       // cuanto se contrasta la suma: mas = borde mas duro
                filtros[c] = new ColorMatrixColorFilter(new float[]{
                        0, 0, 0, 0, (t >> 16) & 0xFF,
                        0, 0, 0, 0, (t >> 8) & 0xFF,
                        0, 0, 0, 0, t & 0xFF,
                        0, 0, 0, gana, 128f - 128f * gana});
            }
        }

        /** Lo recorrido dentro del bucle, en ms (para las pruebas). */
        double fase() { return fase; }

        /** Avanza el movimiento hasta {@code ahora} (reloj de {@code uptimeMillis}) a esa velocidad (1 = la normal). */
        void avanzar(long ahora, float velocidad) {
            if (ultimo != 0) {
                long dt = Math.max(0L, Math.min(200L, ahora - ultimo));
                fase = (fase + dt * velocidad) % BUCLE_MS;
            }
            ultimo = ahora;
        }

        /** Deja de contar el tiempo: al volver a avanzar sigue desde donde estaba, sin salto. */
        void parar() { ultimo = 0; }

        /** El tono (con su opacidad) de las manchas de ese grupo: 0 o 1. */
        int tono(int cual) { return tonos[cual]; }

        /** Pinta el liquido en {@code r}, recortado a {@code recorte} (el cristal que lo contiene). */
        void pintar(Canvas cv, RectF r, Path recorte) {
            pintar(cv, r, recorte, recorte);
        }

        /** Como {@link #pintar(Canvas, RectF, Path)}, con un recorte para cada tono (las dos mitades de una carta doble). */
        void pintar(Canvas cv, RectF r, Path recorte1, Path recorte2) {
            if (r.width() < 1f || r.height() < 1f) return;
            int alto = Math.max(8, Math.min(ancho, Math.round(ancho * r.height() / r.width())));
            if (campo == null || campo.getHeight() != alto) {
                campo = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888);
                lienzo = new Canvas(campo);
                for (int c = 0; c < 2; c++) {
                    formas[c] = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888);
                    lienzosForma[c] = new Canvas(formas[c]);
                }
            }
            double giro = fase / BUCLE_MS * 2 * Math.PI;
            for (int c = 0; c < 2; c++) {
                int alfa = tonos[c] >>> 24;
                if (alfa == 0) continue;
                campo.eraseColor(0);
                for (int i = 0; i < GOTAS; i++) {
                    int o = (c * GOTAS + i) * DATOS;
                    float x = (gotas[o] + gotas[o + 1] * (float) Math.sin(gotas[o + 2] * giro + gotas[o + 3])) * ancho;
                    float y = (gotas[o + 4] + gotas[o + 5] * (float) Math.sin(gotas[o + 6] * giro + gotas[o + 7])) * alto;
                    float radio = gotas[o + 8] * alto * (1f + 0.14f * (float) Math.sin(gotas[o + 9] * giro + gotas[o + 10]));
                    // Se mueve el lienzo, no el degradado: cambiarle la matriz a un degradado lo rehace por dentro cada vez
                    int marca = lienzo.save();
                    lienzo.translate(x, y);
                    lienzo.scale(radio, radio);
                    lienzo.drawCircle(0f, 0f, 1f, gota);
                    lienzo.restoreToCount(marca);
                }
                // En pequeno, la suma contrastada da la forma (con su tono); ampliada con su opacidad, el borde blando.
                // En dos pasos: la opacidad del pincel se aplica ANTES que el filtro y se comeria el contraste
                formas[c].eraseColor(0);
                umbral.setColorFilter(filtros[c]);
                lienzosForma[c].drawBitmap(campo, 0f, 0f, umbral);
                salida.setAlpha(alfa);
                int guardado = cv.save();
                cv.clipPath(c == 0 ? recorte1 : recorte2);
                cv.drawBitmap(formas[c], null, r, salida);
                cv.restoreToCount(guardado);
            }
        }
    }
}
