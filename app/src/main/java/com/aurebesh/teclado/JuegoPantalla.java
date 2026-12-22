package com.aurebesh.teclado;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * La segunda pagina de la app: el juego de cartas. Es el contenedor de sus cinco pantallas, de las que solo hay una
 * puesta cada vez:
 * <ul>
 * <li>el <b>vestibulo</b> (lo primero que se ve): nombre, creditos, partidas ganadas y perdidas, la apuesta con el
 * rival que le toca, "Jugar" (o "Continuar partida" si hay una a medias) y las entradas al mazo, la tienda y las
 * reglas. Sin creditos para la apuesta minima lo dice claro y deja caer que en los ajustes hay un boton escondido;</li>
 * <li>la <b>mesa</b> ({@link JuegoMesa});</li>
 * <li>la <b>tienda</b> ({@link JuegoTienda}) y el <b>mazo</b> ({@link JuegoMazo});</li>
 * <li><b>como se juega</b>: las reglas en una pantalla.</li>
 * </ul>
 * Todo se viste con la {@link AppPalette} del tema del teclado, a traves de {@link JuegoUi}. Cada pantalla se
 * construye al entrar, asi que siempre ensena el saldo y la coleccion del momento. Atras cierra primero lo que la
 * pantalla tenga abierto y despues vuelve al vestibulo; desde el vestibulo, el paginador vuelve a la app.
 *
 * <p>El nombre visible del juego es un solo texto, {@code juego_nombre}; ninguna clase lo lleva escrito.
 */
final class JuegoPantalla extends FrameLayout {

    static final int VESTIBULO = 0, MESA = 1, TIENDA = 2, MAZO = 3, REGLAS = 4;
    /** Claves del estado guardado: la pantalla puesta y, en el editor del mazo, las cartas elegidas hasta ahora. */
    static final String ESTADO_PANTALLA = "juego_pantalla", ESTADO_MAZO = "juego_mazo_edicion";
    /** Prefs.ui: la ultima apuesta elegida. */
    static final String UI_APUESTA = "juego_apuesta";
    /** Azar de las partidas nuevas. Las pruebas ponen aqui uno con semilla; null = azar de verdad. */
    static Random azarFijo;

    final Activity actividad;
    final JuegoUi ui;
    private final Context c;
    private int pantalla = -1;
    private boolean visible;
    private int apuesta;
    private String mazoPendiente;            // edicion del mazo a recuperar tras un giro

    JuegoMesa mesa;
    JuegoTienda tienda;
    JuegoMazo mazo;

    // Vestibulo (para refrescarlo y para las pruebas)
    TextView saldo;
    TextView lineaRival, lineaPremio;
    final List<TextView> fichas = new ArrayList<>();
    Button jugar, continuar;
    TextView abandonar;
    TextView sinCreditos, pista;
    View filaMazo, filaTienda, filaReglas;

    JuegoPantalla(Activity a, AppPalette pal, Bundle estado) {
        super(a);
        actividad = a;
        c = a;
        ui = new JuegoUi(a, pal);
        setBackgroundColor(ui.fondo);
        setClickable(true);                              // los toques no atraviesan hasta la pagina de debajo
        if (Build.VERSION.SDK_INT >= 28) setAccessibilityPaneTitle(a.getString(R.string.juego_nombre));
        setOnApplyWindowInsetsListener(new OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                // Solo si la ventana se dibujara de borde a borde: nada del juego queda bajo las barras del sistema
                int l, t, r, b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    l = i.left; t = i.top; r = i.right; b = i.bottom;
                } else {
                    l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
                    r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
                }
                if (l != v.getPaddingLeft() || t != v.getPaddingTop() || r != v.getPaddingRight() || b != v.getPaddingBottom()) v.setPadding(l, t, r, b);
                return insets;
            }
        });
        int cual = VESTIBULO;
        if (estado != null) {
            cual = estado.getInt(ESTADO_PANTALLA, VESTIBULO);
            mazoPendiente = estado.getString(ESTADO_MAZO);
        }
        mostrar(cual);
    }

    // ------------------------------------------------------------------ lo que usa el paginador

    /** La pagina del juego pasa a estar a la vista. */
    void alMostrar() {
        boolean antes = visible;
        visible = true;
        if (pantalla == VESTIBULO && !antes) mostrar(VESTIBULO);   // el saldo pudo cambiar fuera (el boton escondido)
        if (mesa != null) mesa.arrancar();
    }

    /** La pagina del juego deja de verse (otra pagina o la app en segundo plano): la mesa se detiene. */
    void alOcultar() {
        visible = false;
        if (mesa != null) mesa.parar();
    }

    void guardar(Bundle out) {
        out.putInt(ESTADO_PANTALLA, pantalla);
        if (mazo != null) out.putString(ESTADO_MAZO, JuegoCarta.codigoLista(mazo.dentro()));
    }

    /** Atras dentro del juego. Devuelve false en el vestibulo: de ahi se vuelve a la app. */
    boolean atras() {
        switch (pantalla) {
            case MESA:
                if (mesa != null && mesa.atras()) return true;
                mostrar(VESTIBULO);
                return true;
            case MAZO:
                if (mazo != null && !mazo.puedeSalir()) return true;   // mazo incompleto: ha salido el aviso
                mostrar(VESTIBULO);
                return true;
            case TIENDA:
            case REGLAS:
                mostrar(VESTIBULO);
                return true;
            default:
                return false;
        }
    }

    /** La pantalla puesta: {@link #VESTIBULO}, {@link #MESA}, {@link #TIENDA}, {@link #MAZO} o {@link #REGLAS}. */
    int pantalla() { return pantalla; }

    // ------------------------------------------------------------------ navegacion

    /** Pone esa pantalla, recien construida. La mesa sin partida en curso se queda en el vestibulo. */
    void mostrar(int cual) {
        if (mesa != null) mesa.parar();
        removeAllViews();
        mesa = null;
        tienda = null;
        mazo = null;
        View vista;
        String titulo;
        if (cual == MESA) {
            JuegoPartida p = JuegoBanco.partidaEnCurso(c);
            if (p == null) cual = VESTIBULO;
            else mesa = new JuegoMesa(this, p, JuegoBanco.apuestaEnCurso(c));
        }
        switch (cual) {
            case MESA:
                vista = mesa;
                titulo = c.getString(R.string.juego_nombre);
                break;
            case TIENDA:
                tienda = new JuegoTienda(this);
                vista = tienda.vista;
                titulo = c.getString(R.string.juego_tienda);
                break;
            case MAZO:
                mazo = new JuegoMazo(this, JuegoCarta.leerLista(mazoPendiente));
                vista = mazo.vista;
                titulo = c.getString(R.string.juego_mazo);
                break;
            case REGLAS:
                vista = reglas();
                titulo = c.getString(R.string.juego_reglas);
                break;
            default:
                cual = VESTIBULO;
                vista = vestibulo();
                titulo = c.getString(R.string.juego_nombre);
                break;
        }
        mazoPendiente = null;
        boolean cambia = pantalla != cual;
        pantalla = cual;
        addView(vista, new LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        if (Build.VERSION.SDK_INT >= 28) setAccessibilityPaneTitle(titulo);
        if (cambia && visible) announceForAccessibility(titulo);
        if (visible && mesa != null) mesa.arrancar();
    }

    /** Empieza una partida con esa apuesta y abre la mesa. Devuelve false si esa apuesta no se puede hacer ahora. */
    boolean empezar(int cantidad) {
        JuegoPartida p = JuegoBanco.empezar(c, cantidad, azarFijo != null ? azarFijo : new Random());
        if (p == null) {
            mostrar(VESTIBULO);
            return false;
        }
        Prefs.ui(c).edit().putInt(UI_APUESTA, cantidad).apply();
        mostrar(MESA);
        return true;
    }

    /** Pregunta antes de abandonar la partida en curso (se pierde la apuesta) y, si se confirma, la abandona. */
    void confirmarAbandono(final JuegoPartida p) {
        final int enJuego = JuegoBanco.apuestaEnCurso(c);
        ui.pal.dialog(c)
                .setTitle(R.string.juego_abandonar_titulo)
                .setMessage(c.getString(R.string.juego_abandonar_texto, enJuego))
                .setNegativeButton(R.string.juego_abandonar_no, null)
                .setPositiveButton(R.string.juego_abandonar_si, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (mesa != null) mesa.parar();
                        p.abandonar();
                        JuegoBanco.guardarPartida(c, p);
                        JuegoBanco.liquidar(c, p);
                        String dicho = c.getString(R.string.juego_abandonada, enJuego);
                        Toast.makeText(c, dicho, Toast.LENGTH_SHORT).show();
                        mostrar(VESTIBULO);
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------ piezas comunes de las pantallas

    /** Flecha de volver de las barras superiores: lo mismo que Atras. */
    ImageView flechaAtras() {
        ImageView v = new ImageView(c);
        v.setImageDrawable(UiIcons.drawable(UiIcons.BACK, ui.tinta, ui.px(24)));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(c.getString(R.string.aj_back));
        v.setBackground(ui.onda(0x00000000, ui.px(24)));
        JuegoUi.comoBoton(v);
        v.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View x) { atras(); }
        });
        return v;
    }

    /**
     * Pantalla con barra superior (flecha y titulo; a la derecha queda libre el sitio del marcador) y una columna
     * desplazable debajo, centrada y de 600 dp como mucho en pantallas anchas. Devuelve la columna en {@code col[0]}.
     */
    View pagina(String titulo, LinearLayout[] col) {
        LinearLayout todo = ui.columna();
        LinearLayout barra = ui.fila();
        barra.setPadding(ui.px(4), ui.px(4), ui.px(JuegoMarcador.RESERVA_DP), ui.px(4));
        barra.setMinimumHeight(ui.px(56));
        barra.addView(flechaAtras(), new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
        TextView t = ui.texto(titulo, 20, ui.tinta, true);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        tp.leftMargin = ui.px(8);
        barra.addView(t, tp);
        todo.addView(barra, ui.bloque(0));
        col[0] = ui.columna();
        col[0].setPadding(ui.px(16), ui.px(4), ui.px(16), ui.px(24));
        todo.addView(desplazable(col[0]), new LinearLayout.LayoutParams(JuegoUi.MATCH, 0, 1f));
        return todo;
    }

    /** ScrollView con la columna dentro, centrada y de 600 dp como mucho. */
    ScrollView desplazable(LinearLayout col) {
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        FrameLayout marco = new FrameLayout(c);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(Math.min(anchoPx(), ui.px(600)), JuegoUi.WRAP);
        fp.gravity = Gravity.CENTER_HORIZONTAL;
        marco.addView(col, fp);
        sv.addView(marco, new ViewGroup.LayoutParams(JuegoUi.MATCH, JuegoUi.WRAP));
        return sv;
    }

    /** Ancho de la ventana en px, segun la configuracion (vale antes de la primera medida). */
    int anchoPx() {
        return ui.px(c.getResources().getConfiguration().screenWidthDp);
    }

    /** Ancho util de la columna de las pantallas desplazables, en px. */
    int anchoColumna() {
        return Math.min(anchoPx(), ui.px(600)) - ui.px(32);
    }

    /** Rejilla de {@code columnas} celdas iguales por fila, con esa separacion; las filas incompletas se rellenan. */
    LinearLayout rejilla(List<View> celdas, int columnas, int sepDp) {
        LinearLayout todo = ui.columna();
        for (int i = 0; i < celdas.size(); i += columnas) {
            LinearLayout fila = new LinearLayout(c);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < columnas; k++) {
                View v = i + k < celdas.size() ? celdas.get(i + k) : new View(c);
                if (i + k >= celdas.size()) v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
                if (k > 0) lp.leftMargin = ui.px(sepDp);
                fila.addView(v, lp);
            }
            todo.addView(fila, ui.bloque(i == 0 ? 0 : sepDp));
        }
        return todo;
    }

    /** Rotulo de grupo sobre el fondo, como los de las paginas de ajustes. */
    TextView rotuloGrupo(String s) {
        TextView t = ui.texto(s, 13, ui.tenue, true);
        t.setPadding(ui.px(4), ui.px(14), ui.px(4), ui.px(8));
        return t;
    }

    /** Como se lee una carta en voz alta: "mas 3", "menos 2", "mas o menos 4". */
    static String dicho(Context c, JuegoCarta carta) {
        int res = carta.tipo == JuegoCarta.POSITIVA ? R.string.juego_dicho_mas
                : carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_dicho_menos : R.string.juego_dicho_doble;
        return c.getString(res, carta.valor);
    }

    /** Nombre del nivel del rival: aprendiz, veterano o maestro. */
    static String nivel(Context c, int nivel) {
        return c.getString(nivel == JuegoRival.APRENDIZ ? R.string.juego_nivel_aprendiz
                : nivel == JuegoRival.VETERANO ? R.string.juego_nivel_veterano : R.string.juego_nivel_maestro);
    }

    // ------------------------------------------------------------------ vestibulo

    private View vestibulo() {
        fichas.clear();
        jugar = null;
        continuar = null;
        abandonar = null;
        sinCreditos = null;
        pista = null;
        LinearLayout col = ui.columna();
        col.setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(24));

        // Cabecera, como la de la pantalla principal: la marca en Aurebesh, el nombre y el lema
        String nombre = c.getString(R.string.juego_nombre);
        LinearLayout cab = ui.columna();
        cab.setPadding(ui.px(4), ui.px(12), ui.px(JuegoMarcador.RESERVA_DP - 16), ui.px(8));
        AurebeshTextView marca = new AurebeshTextView(c, 13, ui.tenue);
        marca.setText(nombre.toLowerCase(java.util.Locale.ROOT));
        marca.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        cab.addView(marca, ui.bloque(0));
        cab.addView(ui.texto(nombre, 28, ui.tinta, true), ui.bloque(8));
        cab.addView(ui.texto(c.getString(R.string.juego_lema), 15, ui.tenue, false), ui.bloque(6));
        col.addView(cab, ui.bloque(0));

        // Creditos y marcador de partidas
        LinearLayout banco = ui.tarjeta();
        banco.setOrientation(LinearLayout.HORIZONTAL);
        banco.setGravity(Gravity.CENTER_VERTICAL);
        banco.setPadding(ui.px(20), ui.px(14), ui.px(20), ui.px(16));
        LinearLayout izq = ui.columna();
        izq.addView(ui.texto(c.getString(R.string.juego_creditos), 13, ui.pal.secondary, true), ui.bloque(0));
        int creditos = JuegoBanco.creditos(c);
        saldo = ui.texto(String.valueOf(creditos), 38, ui.pal.text, true);
        saldo.setTypeface(ui.negrita);
        saldo.setLineSpacing(0, 1f);
        saldo.setIncludeFontPadding(false);
        izq.addView(saldo, ui.bloque(2));
        izq.setContentDescription(c.getResources().getQuantityString(R.plurals.juego_a11y_creditos, creditos, creditos));
        izq.setFocusable(true);
        banco.addView(izq, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        LinearLayout der = ui.columna();
        der.setGravity(Gravity.END);
        TextView ganadas = ui.texto(c.getString(R.string.juego_ganadas, JuegoBanco.ganadas(c)), 14, ui.pal.text, false);
        ganadas.setGravity(Gravity.END);
        der.addView(ganadas, ui.bloque(0));
        TextView perdidas = ui.texto(c.getString(R.string.juego_perdidas, JuegoBanco.perdidas(c)), 14, ui.pal.secondary, false);
        perdidas.setGravity(Gravity.END);
        der.addView(perdidas, ui.bloque(2));
        banco.addView(der, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        col.addView(banco, ui.bloque(8));

        // Jugar: la partida a medias, la apuesta nueva o el aviso de que no quedan creditos
        final JuegoPartida enCurso = JuegoBanco.partidaEnCurso(c);
        LinearLayout juego = ui.tarjeta();
        juego.setPadding(ui.px(20), ui.px(16), ui.px(20), ui.px(18));
        if (enCurso != null) {
            int enJuego = JuegoBanco.apuestaEnCurso(c);
            juego.addView(ui.texto(c.getString(R.string.juego_en_curso_titulo), 17, ui.pal.text, true), ui.bloque(0));
            juego.addView(ui.texto(c.getString(R.string.juego_en_curso, JuegoRival.nombre(enCurso.nivel()), enJuego,
                    enCurso.rondasGanadas(JuegoPartida.HUMANO), enCurso.rondasGanadas(JuegoPartida.RIVAL)), 14, ui.pal.secondary, false), ui.bloque(4));
            continuar = ui.boton(c.getString(R.string.juego_continuar_partida), true);
            continuar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { mostrar(MESA); }
            });
            juego.addView(continuar, ui.bloque(14));
            abandonar = ui.texto(c.getString(R.string.juego_abandonar), 15, ui.pal.accentText, true);
            abandonar.setGravity(Gravity.CENTER);
            abandonar.setMinHeight(ui.px(48));
            abandonar.setBackground(ui.onda(0x00000000, ui.px(12)));
            abandonar.setContentDescription(c.getString(R.string.juego_abandonar_titulo));
            JuegoUi.comoBoton(abandonar);
            abandonar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { confirmarAbandono(enCurso); }
            });
            juego.addView(abandonar, ui.bloque(4));
        } else if (creditos < JuegoBanco.APUESTA_MINIMA) {
            sinCreditos = ui.texto(c.getString(R.string.juego_sin_creditos_titulo), 17, ui.pal.text, true);
            juego.addView(sinCreditos, ui.bloque(0));
            juego.addView(ui.texto(c.getString(R.string.juego_sin_creditos, JuegoBanco.APUESTA_MINIMA), 14, ui.pal.secondary, false), ui.bloque(4));
            pista = ui.texto(c.getString(R.string.juego_sin_creditos_pista), 13, ui.pal.secondary, false);
            pista.setTypeface(pista.getTypeface(), android.graphics.Typeface.ITALIC);
            juego.addView(pista, ui.bloque(12));
        } else {
            juego.addView(ui.texto(c.getString(R.string.juego_apuesta_titulo), 17, ui.pal.text, true), ui.bloque(0));
            int[] todas = JuegoBanco.apuestas();
            apuesta = Prefs.ui(c).getInt(UI_APUESTA, 10);
            if (!JuegoBanco.puedeApostar(c, apuesta)) {   // la ultima ya no alcanza: la mayor que si
                int[] ok = JuegoBanco.apuestasPermitidas(c);
                apuesta = ok.length > 0 ? ok[ok.length - 1] : todas[0];
            }
            LinearLayout fila = new LinearLayout(c);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < todas.length; i++) {
                final int cantidad = todas[i];
                TextView ficha = ui.texto(String.valueOf(cantidad), 17, ui.pal.text, true);
                ficha.setGravity(Gravity.CENTER);
                ficha.setMinHeight(ui.px(52));
                ficha.setTag(cantidad);
                boolean alcanza = JuegoBanco.puedeApostar(c, cantidad);
                ficha.setEnabled(alcanza);
                ficha.setContentDescription(c.getString(alcanza ? R.string.juego_apuesta_a11y : R.string.juego_apuesta_no_alcanza, cantidad));
                comoOpcion(ficha);
                ficha.setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!v.isEnabled()) return;      // no alcanza (un lector de pantalla puede activarla igual)
                        apuesta = cantidad;
                        pintarApuesta();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.px(52), 1f);
                if (i > 0) lp.leftMargin = ui.px(8);
                fila.addView(ficha, lp);
                fichas.add(ficha);
            }
            juego.addView(fila, ui.bloque(12));
            lineaRival = ui.texto("", 14, ui.pal.text, false);
            juego.addView(lineaRival, ui.bloque(12));
            lineaPremio = ui.texto("", 13, ui.pal.secondary, false);
            juego.addView(lineaPremio, ui.bloque(2));
            jugar = ui.boton(c.getString(R.string.juego_jugar), true);
            jugar.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { empezar(apuesta); }
            });
            juego.addView(jugar, ui.bloque(14));
            pintarApuesta();
        }
        col.addView(juego, ui.bloque(12));

        // Mazo, tienda y reglas
        LinearLayout lista = ui.tarjeta();
        int compradas = JuegoBanco.compradas(c).size();
        filaMazo = enlace(lista, c.getString(R.string.juego_mazo),
                c.getResources().getQuantityString(R.plurals.juego_mazo_resumen, compradas, compradas), MAZO);
        separador(lista);
        filaTienda = enlace(lista, c.getString(R.string.juego_tienda), c.getString(R.string.juego_tienda_resumen, JuegoBanco.PRECIO_CARTA), TIENDA);
        separador(lista);
        filaReglas = enlace(lista, c.getString(R.string.juego_reglas), c.getString(R.string.juego_reglas_resumen), REGLAS);
        col.addView(lista, ui.bloque(12));

        ScrollView sv = desplazable(col);
        return sv;
    }

    /** Pone las fichas de apuesta, el rival que toca y lo que se gana o se pierde segun la apuesta elegida. */
    private void pintarApuesta() {
        for (int i = 0; i < fichas.size(); i++) {
            TextView ficha = fichas.get(i);
            boolean elegida = ((Integer) ficha.getTag()) == apuesta;
            boolean alcanza = ficha.isEnabled();
            ficha.setSelected(elegida);
            ficha.setBackground(ui.onda(elegida ? ui.pal.accent : alcanza ? ui.pal.surface2 : AppPalette.blend(ui.pal.card, ui.pal.surface2, 0.45f), ui.px(14)));
            ficha.setTextColor(elegida ? ui.pal.onAccent : alcanza ? ui.pal.text : AppPalette.blend(ui.pal.card, ui.pal.secondary, 0.6f));
        }
        int nivel = JuegoRival.nivelDeApuesta(apuesta);
        lineaRival.setText(c.getString(R.string.juego_rival, JuegoRival.nombre(nivel), nivel(c, nivel)));
        lineaPremio.setText(c.getString(R.string.juego_premio, apuesta));
        jugar.setContentDescription(c.getString(R.string.juego_jugar_a11y, apuesta, JuegoRival.nombre(nivel)));
    }

    /** Fila de la lista del vestibulo: titulo, resumen y la flecha; abre esa pantalla. */
    private View enlace(LinearLayout parent, String titulo, String resumen, final int destino) {
        LinearLayout fila = ui.fila();
        fila.setMinimumHeight(ui.px(64));
        fila.setPadding(ui.px(20), ui.px(10), ui.px(12), ui.px(10));
        fila.setBackground(ui.onda(0x00000000, ui.px(16)));
        LinearLayout textos = ui.columna();
        textos.addView(ui.texto(titulo, 16, ui.pal.text, false), ui.bloque(0));
        textos.addView(ui.texto(resumen, 14, ui.pal.secondary, false), ui.bloque(1));
        fila.addView(textos, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        ImageView flecha = new ImageView(c);
        flecha.setImageDrawable(UiIcons.drawable(UiIcons.CHEVRON_RIGHT, ui.pal.secondary, ui.px(22)));
        flecha.setScaleType(ImageView.ScaleType.CENTER);
        flecha.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        fila.addView(flecha, new LinearLayout.LayoutParams(ui.px(24), ui.px(24)));
        fila.setContentDescription(titulo + ". " + resumen);
        JuegoUi.comoBoton(fila);
        fila.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { mostrar(destino); }
        });
        parent.addView(fila, ui.bloque(0));
        return fila;
    }

    private void separador(LinearLayout parent) {
        View v = new View(c);
        v.setBackgroundColor(ui.pal.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(JuegoUi.MATCH, Math.max(1, ui.px(1)));
        lp.leftMargin = ui.px(20);
        lp.rightMargin = ui.px(20);
        parent.addView(v, lp);
    }

    /** Hace que los lectores de pantalla lean la ficha como una opcion de un grupo, con su estado de elegida. */
    private static void comoOpcion(View v) {
        v.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(RadioButton.class.getName());
                info.setCheckable(true);
                info.setChecked(host.isSelected());
            }
        });
    }

    // ------------------------------------------------------------------ como se juega

    private static final int[] REGLAS_TITULOS = {R.string.juego_reglas_1_t, R.string.juego_reglas_2_t, R.string.juego_reglas_3_t,
            R.string.juego_reglas_4_t, R.string.juego_reglas_5_t, R.string.juego_reglas_6_t, R.string.juego_reglas_7_t};
    private static final int[] REGLAS_TEXTOS = {R.string.juego_reglas_1, R.string.juego_reglas_2, R.string.juego_reglas_3,
            R.string.juego_reglas_4, R.string.juego_reglas_5, R.string.juego_reglas_6, R.string.juego_reglas_7};

    private View reglas() {
        LinearLayout[] col = new LinearLayout[1];
        View vista = pagina(c.getString(R.string.juego_reglas), col);
        for (int i = 0; i < REGLAS_TITULOS.length; i++) {
            LinearLayout t = ui.tarjeta();
            t.setPadding(ui.px(20), ui.px(14), ui.px(20), ui.px(16));
            t.addView(ui.texto(c.getString(REGLAS_TITULOS[i]), 16, ui.pal.text, true), ui.bloque(0));
            String cuerpo = i == 5 ? c.getString(REGLAS_TEXTOS[i], JuegoBanco.PRECIO_CARTA)
                    : i == 6 ? c.getString(REGLAS_TEXTOS[i], JuegoBanco.CREDITOS_INICIALES) : c.getString(REGLAS_TEXTOS[i]);
            t.addView(ui.texto(cuerpo, 14, ui.pal.secondary, false), ui.bloque(4));
            if (i == 4) t.addView(muestras(), ui.bloque(12));
            col[0].addView(t, ui.bloque(i == 0 ? 4 : 12));
        }
        return vista;
    }

    /** Cuatro cartas de ejemplo para las reglas: una del mazo principal, una que suma, una que resta y una doble. */
    private View muestras() {
        LinearLayout fila = new LinearLayout(c);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_HORIZONTAL);
        fila.setPadding(0, ui.px(10), 0, ui.px(10));
        fila.setBackground(ui.onda(ui.fondo, ui.px(12)));    // las cartas son del color de la tarjeta: van sobre el fondo
        JuegoCarta[] cartas = {null, JuegoCarta.positiva(3), JuegoCarta.negativa(2), JuegoCarta.doble(4)};
        for (int i = 0; i < cartas.length; i++) {
            JuegoCartaView v = new JuegoCartaView(ui);
            if (cartas[i] == null) v.ponerPrincipal(7);
            else v.poner(cartas[i], false);
            v.setContentDescription(cartas[i] == null ? c.getString(R.string.juego_a11y_carta_principal, 7)
                    : c.getString(R.string.juego_a11y_carta, dicho(c, cartas[i])));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(64), JuegoUi.WRAP);
            if (i > 0) lp.leftMargin = ui.px(6);
            fila.addView(v, lp);
        }
        return fila;
    }
}
