package com.aurebesh.teclado;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * La mesa de juego: la barra de arriba (volver al vestibulo, ronda y apuesta, abandonar), el {@link JuegoTablero}
 * con las dos zonas, una linea que cuenta lo que va pasando, la mano del jugador (cuatro cartas grandes, tocables) y
 * los botones "Plantarse" y "Terminar turno". En vertical todo va apilado; en apaisado el tablero queda a la
 * izquierda y la mano y los botones en una columna a la derecha.
 *
 * <p><b>El ritmo.</b> La mesa lleva la partida paso a paso: cada paso automatico ({@link JuegoPartida#avanzar}: el
 * reparto, el robo de quien tiene el turno, una accion del rival) llega tras una pausa corta, de modo que el turno
 * del rival se ve entero, ni de golpe ni lento. Tras cada paso la partida se guarda ({@link JuegoBanco}), asi que
 * salir de la mesa, girar el telefono o cerrar la app nunca pierde nada; al volver sigue exactamente donde estaba.
 * Los pasos solo corren con la mesa a la vista ({@link #arrancar} y {@link #parar}).
 *
 * <p><b>Las cartas de mano.</b> Tocar una carta que suma o resta la juega; tocar una doble abre encima de la mano la
 * eleccion de signo, con dos botones grandes que dicen en cuanto queda el total con cada uno.
 *
 * <p><b>El cartel.</b> Al acabar una ronda o la partida, el cartel ocupa el sitio de la mano y los botones (el
 * tablero sigue a la vista, con la zona ganadora marcada): quien gana y por que, las rondas que lleva cada uno y, al
 * final, los creditos ganados o perdidos. Todo lo que pasa se anuncia tambien a los lectores de pantalla.
 */
final class JuegoMesa extends ViewGroup {

    /** Pausas antes de cada paso automatico, en ms: repartir la ronda, robar y cada accion del rival. */
    static final long PAUSA_RONDA = 450, PAUSA_ROBO = 520, PAUSA_RIVAL = 800;

    private static final int YO = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final Context c;
    private final JuegoPartida p;
    private final int apuesta;
    private final String rival;

    final LinearLayout barra;
    private final TextView titulo, subtitulo;
    final TextView abandonar;
    final JuegoTablero tablero;
    final TextView aviso;
    final JuegoCartaView[] cartas = new JuegoCartaView[JuegoPartida.MANO];
    final Button terminar, plantar;

    final LinearLayout signo;
    private final TextView signoTitulo;
    final Button signoMas, signoMenos;
    final TextView signoCancelar;

    final LinearLayout cartel;
    final TextView cartelTitulo, cartelDetalle, cartelRondas, cartelCreditos;
    final Button cartelBoton;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private int signoDe = -1;        // hueco de la mano cuya carta doble espera signo; -1 = eleccion cerrada
    private boolean seguirRonda;     // el jugador ya pidio la ronda siguiente
    private boolean activa;          // la mesa esta a la vista: los pasos automaticos corren
    private boolean liquidada;       // la partida terminada ya paso por el banco
    private boolean apaisada;        // disposicion de la ultima medida: tablero a la izquierda y controles a la derecha
    private int cambio;              // creditos ganados (+) o perdidos (-) al liquidar

    private final Rect rBarra = new Rect(), rTablero = new Rect(), rAviso = new Rect(), rTerminar = new Rect(),
            rPlantar = new Rect(), rSigno = new Rect(), rCartel = new Rect();
    private final Rect[] rCartas = {new Rect(), new Rect(), new Rect(), new Rect()};

    JuegoMesa(JuegoPantalla casa, JuegoPartida partida, int apuesta) {
        super(casa.getContext());
        this.casa = casa;
        this.ui = casa.ui;
        this.c = casa.getContext();
        this.p = partida;
        this.apuesta = apuesta;
        this.rival = JuegoRival.nombre(partida.nivel());

        // Barra: volver, titulo y abandonar (a la derecha queda libre el sitio del marcador de pagina)
        barra = ui.fila();
        barra.setPadding(ui.px(4), 0, ui.px(JuegoMarcador.RESERVA_DP), 0);
        barra.addView(casa.flechaAtras(), new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
        LinearLayout titulos = ui.columna();
        titulo = ui.texto("", 17, ui.tinta, true);
        titulo.setMaxLines(1);
        titulo.setEllipsize(TextUtils.TruncateAt.END);
        titulo.setLineSpacing(0, 1f);
        titulos.addView(titulo, ui.bloque(0));
        subtitulo = ui.texto("", 13, ui.tenue, false);
        subtitulo.setMaxLines(1);
        subtitulo.setEllipsize(TextUtils.TruncateAt.END);
        subtitulo.setLineSpacing(0, 1f);
        titulos.addView(subtitulo, ui.bloque(0));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        tp.leftMargin = ui.px(4);
        barra.addView(titulos, tp);
        abandonar = ui.texto(c.getString(R.string.juego_abandonar), 14, ui.acentoTextoFondo, true);
        abandonar.setGravity(Gravity.CENTER);
        abandonar.setMinHeight(ui.px(48));
        abandonar.setMinWidth(ui.px(48));
        abandonar.setPadding(ui.px(10), 0, ui.px(10), 0);
        abandonar.setMaxLines(1);
        abandonar.setBackground(ui.onda(0x00000000, ui.px(12)));
        abandonar.setContentDescription(c.getString(R.string.juego_abandonar_titulo));
        JuegoUi.comoBoton(abandonar);
        abandonar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { JuegoMesa.this.casa.confirmarAbandono(p); }
        });
        barra.addView(abandonar, new LinearLayout.LayoutParams(JuegoUi.WRAP, ui.px(48)));
        addView(barra);

        tablero = new JuegoTablero(ui);
        tablero.partida(p, c.getString(R.string.juego_tu), rival);
        addView(tablero);

        aviso = ui.texto("", 15, ui.tinta, false);
        aviso.setGravity(Gravity.CENTER);
        aviso.setMaxLines(3);
        aviso.setMinHeight(ui.px(52));
        aviso.setPadding(ui.px(14), ui.px(8), ui.px(14), ui.px(8));
        GradientDrawable franja = new GradientDrawable();
        franja.setColor(ui.zona);
        franja.setCornerRadius(ui.px(14));
        franja.setStroke(Math.max(1, ui.px(1)), ui.zonaCanto);
        aviso.setBackground(franja);
        addView(aviso);

        for (int i = 0; i < cartas.length; i++) {
            final int hueco = i;
            cartas[i] = new JuegoCartaView(ui);
            cartas[i].setClickable(true);
            cartas[i].setFocusable(true);
            JuegoUi.comoBoton(cartas[i]);
            cartas[i].setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { tocarCarta(hueco); }
            });
            addView(cartas[i]);
        }

        plantar = ui.boton(c.getString(R.string.juego_plantarse), false);
        plantar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { accion(JuegoPartida.Jugada.PLANTARSE_YA); }
        });
        addView(plantar);
        terminar = ui.boton(c.getString(R.string.juego_terminar), true);
        terminar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { accion(JuegoPartida.Jugada.TERMINAR_TURNO); }
        });
        addView(terminar);

        // Eleccion de signo de una carta doble
        signo = ui.columna();
        signo.setBackground(panel());
        signo.setElevation(ui.px(10));
        signo.setPadding(ui.px(14), ui.px(12), ui.px(14), ui.px(4));
        signo.setClickable(true);
        signoTitulo = ui.texto("", 16, ui.pal.text, true);
        signoTitulo.setGravity(Gravity.CENTER);
        signo.addView(signoTitulo, ui.bloque(0));
        LinearLayout dos = ui.fila();
        signoMas = botonSigno(ui.mas);
        signoMenos = botonSigno(ui.menos);
        LinearLayout.LayoutParams sm = new LinearLayout.LayoutParams(0, ui.px(68), 1f);
        dos.addView(signoMas, sm);
        LinearLayout.LayoutParams sn = new LinearLayout.LayoutParams(0, ui.px(68), 1f);
        sn.leftMargin = ui.px(10);
        dos.addView(signoMenos, sn);
        signo.addView(dos, ui.bloque(10));
        signoMas.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0) jugar(signoDe, true); }
        });
        signoMenos.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0) jugar(signoDe, false); }
        });
        signoCancelar = ui.texto(c.getString(R.string.juego_cancelar), 15, ui.pal.accentText, true);
        signoCancelar.setGravity(Gravity.CENTER);
        signoCancelar.setMinHeight(ui.px(48));
        signoCancelar.setBackground(ui.onda(0x00000000, ui.px(12)));
        JuegoUi.comoBoton(signoCancelar);
        signoCancelar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cerrarSigno(); }
        });
        signo.addView(signoCancelar, ui.bloque(2));
        signo.setVisibility(GONE);
        addView(signo);

        // Cartel de fin de ronda y de partida
        cartel = ui.columna();
        cartel.setBackground(panel());
        cartel.setPadding(ui.px(18), ui.px(14), ui.px(18), ui.px(14));
        cartel.setGravity(Gravity.CENTER);
        cartel.setClickable(true);
        cartelTitulo = ui.texto("", 22, ui.pal.text, true);
        cartelTitulo.setGravity(Gravity.CENTER);
        cartel.addView(cartelTitulo, ui.bloque(0));
        cartelDetalle = ui.texto("", 15, ui.pal.secondary, false);
        cartelDetalle.setGravity(Gravity.CENTER);
        cartel.addView(cartelDetalle, ui.bloque(4));
        cartelCreditos = ui.texto("", 20, ui.pal.accentText, true);
        cartelCreditos.setGravity(Gravity.CENTER);
        cartel.addView(cartelCreditos, ui.bloque(8));
        cartelRondas = ui.texto("", 14, ui.pal.secondary, true);
        cartelRondas.setGravity(Gravity.CENTER);
        cartel.addView(cartelRondas, ui.bloque(6));
        cartelBoton = ui.boton("", true);
        cartelBoton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { continuar(); }
        });
        cartel.addView(cartelBoton, ui.bloque(12));
        cartel.setVisibility(GONE);
        addView(cartel);

        if (p.terminada()) liquidar();   // una partida que se guardo ya acabada: solo queda cobrarla o perderla
        refrescar();
    }

    /** Fondo de los paneles que flotan sobre la mesa: tarjeta del tema, siempre con un canto que la recorte del fondo. */
    private GradientDrawable panel() {
        GradientDrawable bg = ui.pal.cardDrawable(ui.px(18), ui.dp);
        if (ui.pal.cardStroke == 0) bg.setStroke(Math.max(1, ui.px(1)), ui.zonaCanto);
        return bg;
    }

    private Button botonSigno(int color) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(ui.medio);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(ui.px(6), 0, ui.px(6), 0);
        GradientDrawable bg = new GradientDrawable();
        color = AppPalette.blend(color, 0xFF000000, 0.24f);   // un punto mas oscuro que la banda de la carta: el texto va en blanco
        bg.setColor(color);
        bg.setCornerRadius(ui.px(14));
        int encima = AppPalette.contrast(0xFFFFFFFF, color) >= 4.5 || AppPalette.contrast(0xFFFFFFFF, color) >= AppPalette.contrast(0xFF000000, color)
                ? 0xFFFFFFFF : 0xFF000000;
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(AppPalette.alpha(encima, 0x40)), bg, null));
        b.setTextColor(encima);
        return b;
    }

    // ------------------------------------------------------------------ lo que usa JuegoPantalla

    JuegoPartida partida() { return p; }

    /** La mesa pasa a estar a la vista: los pasos automaticos (re)empiezan donde iban. */
    void arrancar() {
        activa = true;
        seguir();
    }

    /** La mesa deja de verse (otra pagina, otra pantalla, la app en segundo plano): los pasos se detienen. */
    void parar() {
        activa = false;
        reloj.removeCallbacks(paso);
    }

    /** Atras dentro de la mesa: cierra la eleccion de signo si esta abierta. Devuelve si habia algo que cerrar. */
    boolean atras() {
        if (signoDe < 0) return false;
        cerrarSigno();
        return true;
    }

    /** True si el cartel de fin de ronda o de partida esta en pantalla. */
    boolean cartelVisible() { return cartel.getVisibility() == VISIBLE; }

    /** True si la eleccion de signo de una carta doble esta abierta. */
    boolean eligiendoSigno() { return signoDe >= 0; }

    @Override
    protected void onDetachedFromWindow() {
        reloj.removeCallbacks(paso);
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ la partida, paso a paso

    private final Runnable paso = new Runnable() {
        @Override public void run() {
            if (!activa || p.terminada() || p.esperaHumano()) return;
            if (p.fase() == JuegoPartida.FASE_RONDA) seguirRonda = false;
            hecho(p.avanzar());
        }
    };

    /** Programa el siguiente paso automatico, si lo hay y la mesa esta a la vista. */
    private void seguir() {
        reloj.removeCallbacks(paso);
        refrescar();
        if (!activa || p.terminada() || p.esperaHumano()) return;
        if (entreRondas()) return;                       // el cartel espera a que el jugador pida la siguiente
        int fase = p.fase();
        reloj.postDelayed(paso, fase == JuegoPartida.FASE_RONDA ? PAUSA_RONDA : fase == JuegoPartida.FASE_ROBAR ? PAUSA_ROBO : PAUSA_RIVAL);
    }

    /** Una ronda acabo y el jugador aun no ha pedido la siguiente. */
    private boolean entreRondas() {
        return !p.terminada() && p.fase() == JuegoPartida.FASE_RONDA && p.ronda() > 0 && !seguirRonda;
    }

    /** Tras cualquier paso, del jugador o automatico: guardar, liquidar si acabo, contarlo y seguir. */
    private void hecho(List<JuegoPartida.Evento> ev) {
        if (ev.isEmpty()) return;
        JuegoBanco.guardarPartida(c, p);
        if (p.terminada()) liquidar();
        presentar(ev);
        seguir();
    }

    private void liquidar() {
        if (liquidada) return;
        liquidada = true;
        cambio = JuegoBanco.liquidar(c, p);
    }

    private void accion(JuegoPartida.Jugada j) {
        if (cartelVisible()) return;
        cerrarSigno();
        hecho(p.ejecutar(j));
    }

    private void tocarCarta(int i) {
        if (cartelVisible() || p.usada(YO, i)) return;
        if (!p.esperaHumano()) {
            decir(c.getString(R.string.juego_espera_turno));
            return;
        }
        if (p.cartaJugada()) {
            decir(c.getString(R.string.juego_una_por_turno));
            return;
        }
        if (p.mano(YO, i).eligeSigno()) {
            if (signoDe == i) cerrarSigno();
            else abrirSigno(i);
            return;
        }
        jugar(i, true);
    }

    private void jugar(int i, boolean positivo) {
        cerrarSigno();
        hecho(p.jugarCarta(i, positivo));
    }

    private void abrirSigno(int i) {
        JuegoCarta carta = p.mano(YO, i);
        signoDe = i;
        signoTitulo.setText(c.getString(R.string.juego_signo_titulo, JuegoUi.rotulo(carta)));
        int mas = p.totalCon(i, true), menos = p.totalCon(i, false);
        signoMas.setText(dosLineas("+" + carta.valor, c.getString(R.string.juego_signo_queda, mas)));
        signoMas.setContentDescription(c.getString(R.string.juego_signo_mas_a11y, carta.valor, mas));
        signoMenos.setText(dosLineas("\u2212" + carta.valor, c.getString(R.string.juego_signo_queda, menos)));
        signoMenos.setContentDescription(c.getString(R.string.juego_signo_menos_a11y, carta.valor, menos));
        signo.setVisibility(VISIBLE);
        refrescar();
        signo.announceForAccessibility(signoTitulo.getText());
    }

    private void cerrarSigno() {
        if (signoDe < 0) return;
        signoDe = -1;
        signo.setVisibility(GONE);
        refrescar();
    }

    private static CharSequence dosLineas(String grande, String pequena) {
        SpannableString s = new SpannableString(grande + "\n" + pequena);
        s.setSpan(new RelativeSizeSpan(1.55f), 0, grande.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** El boton del cartel: la ronda siguiente o, acabada la partida, de vuelta al vestibulo. */
    private void continuar() {
        if (p.terminada()) {
            casa.mostrar(JuegoPantalla.VESTIBULO);
            return;
        }
        if (!entreRondas()) return;
        seguirRonda = true;
        seguir();
    }

    // ------------------------------------------------------------------ contar lo que pasa

    private void presentar(List<JuegoPartida.Evento> ev) {
        StringBuilder dicho = new StringBuilder();
        for (int n = 0; n < ev.size(); n++) {
            JuegoPartida.Evento e = ev.get(n);
            boolean yo = e.jugador == YO;
            String s = null;
            switch (e.tipo) {
                case JuegoPartida.Evento.RONDA:
                    s = yo ? c.getString(R.string.juego_ev_ronda_tu, e.valor) : c.getString(R.string.juego_ev_ronda_rival, e.valor, rival);
                    break;
                case JuegoPartida.Evento.ROBO:
                    tablero.llegada(e.jugador, false);
                    s = yo ? c.getString(R.string.juego_ev_robas, e.valor, e.total) : c.getString(R.string.juego_ev_roba, rival, e.valor, e.total);
                    break;
                case JuegoPartida.Evento.CARTA:
                    tablero.llegada(e.jugador, true);
                    s = yo ? c.getString(R.string.juego_ev_juegas, JuegoUi.rotuloMesa(e.valor, e.carta), e.total)
                            : c.getString(R.string.juego_ev_juega, rival, JuegoUi.rotuloMesa(e.valor, e.carta), e.total);
                    break;
                case JuegoPartida.Evento.TURNO_FIN:
                    if (yo && !p.plantado(EL)) s = c.getString(R.string.juego_ev_turno_rival, rival);
                    break;
                case JuegoPartida.Evento.PLANTADO:
                    if (e.valor == 1) s = yo ? c.getString(R.string.juego_ev_veinte_tu) : c.getString(R.string.juego_ev_veinte_rival, rival);
                    else s = yo ? c.getString(R.string.juego_ev_plantas, e.total) : c.getString(R.string.juego_ev_planta, rival, e.total);
                    break;
                case JuegoPartida.Evento.PASADO:
                    s = yo ? c.getString(R.string.juego_ev_pasas, e.total) : c.getString(R.string.juego_ev_pasa, rival, e.total);
                    break;
                case JuegoPartida.Evento.MESA_LLENA:
                    s = yo ? c.getString(R.string.juego_ev_mesa_tu) : c.getString(R.string.juego_ev_mesa_rival, rival);
                    break;
                default:
                    break;                               // el fin de ronda y de partida los cuenta el cartel
            }
            if (s != null) {
                if (dicho.length() > 0) dicho.append(' ');
                dicho.append(s);
            }
        }
        if (p.esperaHumano() && p.total(YO) > JuegoPartida.OBJETIVO) {
            if (dicho.length() > 0) dicho.append(' ');
            dicho.append(c.getString(R.string.juego_salvate));
        }
        if (dicho.length() > 0) decir(dicho.toString());
    }

    /** Pone el texto en la linea de avisos y lo anuncia a los lectores de pantalla. */
    private void decir(String s) {
        aviso.setText(s);
        announceForAccessibility(s);
    }

    // ------------------------------------------------------------------ poner la pantalla al dia

    private void refrescar() {
        boolean fin = p.terminada();
        boolean entre = entreRondas();
        boolean humano = p.esperaHumano();
        titulo.setText(p.ronda() > 0 ? c.getString(R.string.juego_titulo_ronda, p.ronda()) : c.getString(R.string.juego_nombre));
        subtitulo.setText(c.getString(R.string.juego_titulo_apuesta, apuesta));

        for (int i = 0; i < cartas.length; i++) {
            JuegoCarta carta = p.mano(YO, i);
            boolean usada = p.usada(YO, i);
            cartas[i].poner(carta, usada);
            cartas[i].apagar(!usada && !p.puedeJugarCarta(i));
            cartas[i].elegir(signoDe == i);
            cartas[i].setContentDescription(usada
                    ? c.getString(R.string.juego_a11y_carta_usada, JuegoPantalla.dicho(c, carta))
                    : c.getString(R.string.juego_a11y_carta, JuegoPantalla.dicho(c, carta)));
        }
        terminar.setEnabled(humano);
        plantar.setEnabled(humano);
        plantar.setContentDescription(c.getString(R.string.juego_plantarse_a11y, p.total(YO)));

        boolean cerrada = fin || entre;
        int activo = cerrada || p.fase() == JuegoPartida.FASE_RONDA ? JuegoPartida.NADIE : p.turno();
        int ganador = cerrada && !p.abandonada() ? p.ganadorRonda() : JuegoPartida.NADIE;
        tablero.estado(activo, ganador, pie(YO, activo, cerrada, ganador), colorPie(YO, activo, cerrada),
                pie(EL, activo, cerrada, ganador), colorPie(EL, activo, cerrada));
        tablero.setContentDescription(describir());

        if (cerrada) ponerCartel(fin);
        cartel.setVisibility(cerrada ? VISIBLE : GONE);
        // El cartel ocupa el sitio de los controles; en apaisado, tambien la eleccion de signo
        int controles = cerrada || (apaisada && signoDe >= 0) ? INVISIBLE : VISIBLE;
        aviso.setVisibility(controles);
        terminar.setVisibility(controles);
        plantar.setVisibility(controles);
        for (int i = 0; i < cartas.length; i++) cartas[i].setVisibility(controles);
        abandonar.setVisibility(fin ? INVISIBLE : VISIBLE);
    }

    private String pie(int j, int activo, boolean cerrada, int ganador) {
        if (p.total(j) > JuegoPartida.OBJETIVO && cerrada) return c.getString(j == YO ? R.string.juego_pie_pasas : R.string.juego_pie_pasa);
        if (cerrada && ganador == j) return c.getString(R.string.juego_pie_gana);
        if (p.plantado(j)) return c.getString(j == YO ? R.string.juego_pie_plantas : R.string.juego_pie_planta);
        if (activo == j) return c.getString(j == YO ? R.string.juego_pie_tu_turno : R.string.juego_pie_pensando);
        return "";
    }

    private int colorPie(int j, int activo, boolean cerrada) {
        if (p.total(j) > JuegoPartida.OBJETIVO && cerrada) return ui.malFondo;
        if (activo == j || cerrada) return ui.acentoTextoFondo;
        return ui.tinta;
    }

    private void ponerCartel(boolean fin) {
        int g = fin ? p.ganador() : p.ganadorRonda();
        int tituloRes = fin ? (g == YO ? R.string.juego_fin_ganada : R.string.juego_fin_perdida)
                : g == YO ? R.string.juego_ronda_ganada : g == EL ? R.string.juego_ronda_perdida : R.string.juego_ronda_empate;
        cartelTitulo.setText(tituloRes);
        cartelDetalle.setText(motivo());
        cartelRondas.setText(c.getString(R.string.juego_rondas_marcador, p.rondasGanadas(YO), rival, p.rondasGanadas(EL)));
        if (fin) {
            boolean gana = cambio > 0;
            String saldo = c.getString(R.string.juego_saldo, JuegoBanco.creditos(c));
            String delta = cambio == 0 ? "" : c.getString(gana ? R.string.juego_cambio_mas : R.string.juego_cambio_menos, Math.abs(cambio));
            cartelCreditos.setText(delta.isEmpty() ? saldo : delta + " \u00b7 " + saldo);
            cartelCreditos.setTextColor(gana ? ui.pal.accentText : ui.menosTexto);
            cartelCreditos.setVisibility(VISIBLE);
        } else {
            cartelCreditos.setVisibility(GONE);
        }
        cartelBoton.setText(fin ? R.string.juego_continuar : R.string.juego_siguiente_ronda);
        String todo = cartelTitulo.getText() + ". " + cartelDetalle.getText()
                + (fin ? " " + cartelCreditos.getText() : "") + " " + cartelRondas.getText();
        if (!todo.contentEquals(cartel.getContentDescription() == null ? "" : cartel.getContentDescription())) {
            cartel.setContentDescription(todo);
            announceForAccessibility(todo);
        }
    }

    /** Por que acabo la ultima ronda, leido del estado (vale tambien para una partida recuperada). */
    private String motivo() {
        if (p.abandonada()) return c.getString(R.string.juego_motivo_abandono);
        int g = p.ganadorRonda();
        int th = p.total(YO), tr = p.total(EL);
        if (g == JuegoPartida.NADIE) return c.getString(R.string.juego_motivo_empate, th);
        int perdedor = 1 - g;
        if (p.total(perdedor) > JuegoPartida.OBJETIVO) {
            return perdedor == YO ? c.getString(R.string.juego_motivo_pasas, th) : c.getString(R.string.juego_motivo_pasa, rival, tr);
        }
        if (p.enMesa(g) >= JuegoPartida.MESA_MAX) {
            return g == YO ? c.getString(R.string.juego_motivo_mesa_tu) : c.getString(R.string.juego_motivo_mesa_rival, rival);
        }
        return g == YO ? c.getString(R.string.juego_motivo_total_tu, th, tr) : c.getString(R.string.juego_motivo_total_rival, rival, tr, th);
    }

    /** El tablero entero en una frase, para lectores de pantalla. */
    private String describir() {
        StringBuilder b = new StringBuilder();
        for (int j = 0; j < 2; j++) {
            if (j > 0) b.append(' ');
            b.append(c.getString(R.string.juego_a11y_zona, j == YO ? c.getString(R.string.juego_tu) : rival, p.total(j), p.enMesa(j), p.rondasGanadas(j)));
            if (p.enMesa(j) > 0) {
                StringBuilder lista = new StringBuilder();
                for (int i = 0; i < p.enMesa(j); i++) {
                    if (i > 0) lista.append(", ");
                    int v = p.valorMesa(j, i);
                    lista.append(p.cartaMesa(j, i) == null ? String.valueOf(v)
                            : c.getString(v < 0 ? R.string.juego_dicho_menos : R.string.juego_dicho_mas, Math.abs(v)));
                }
                b.append(' ').append(c.getString(R.string.juego_a11y_cartas, lista));
            }
            if (p.plantado(j)) b.append(' ').append(c.getString(j == YO ? R.string.juego_pie_plantas : R.string.juego_pie_planta)).append('.');
            if (j == EL) b.append(' ').append(c.getString(R.string.juego_a11y_mano_rival, p.enMano(EL)));
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ medida y disposicion

    private static void medir(View v, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, h), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        if (w == 0 || h == 0) return;
        int lado = ui.px(12), gap = ui.px(8);
        int barraH = ui.px(56);
        medir(barra, w, barraH);
        rBarra.set(0, 0, w, barraH);

        int manoX, manoY, manoW, cartaW, cartaH, botonY, botonH, cuerpoX, cuerpoW;
        apaisada = w >= h * 1.25f;
        if (apaisada) {
            // Apaisado: tablero a la izquierda; aviso, mano y botones en una columna a la derecha
            int colW = Math.max(ui.px(272), Math.min(ui.px(400), Math.round(w * 0.38f)));
            int izqW = w - colW - 3 * lado;
            int util = h - barraH - ui.px(8);
            tablero.measure(MeasureSpec.makeMeasureSpec(izqW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(util, MeasureSpec.AT_MOST));
            int tabH = tablero.getMeasuredHeight();
            int ty = barraH + (util - tabH) / 2;
            rTablero.set(lado, ty, lado + izqW, ty + tabH);

            int cx = w - lado - colW;
            cuerpoX = cx;
            cuerpoW = colW;
            botonH = ui.px(52);
            aviso.measure(MeasureSpec.makeMeasureSpec(colW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(util, MeasureSpec.AT_MOST));
            int avisoH = aviso.getMeasuredHeight();
            int entreV = ui.px(10);
            cartaW = Math.min((colW - 3 * gap) / 4, ui.px(96));
            cartaH = Math.round(cartaW / JuegoUi.PROPORCION);
            if (avisoH + cartaH + 2 * entreV + botonH > util) {
                cartaH = Math.max(ui.px(68), util - avisoH - 2 * entreV - botonH);
                cartaW = Math.round(cartaH * JuegoUi.PROPORCION);
            }
            int bloque = avisoH + cartaH + 2 * entreV + botonH;
            int y = barraH + Math.max(0, (util - bloque) / 2);
            rAviso.set(cx, y, cx + colW, y + avisoH);
            manoX = cx;
            manoW = colW;
            manoY = y + avisoH + entreV;
            botonY = manoY + cartaH + entreV;
            rCartel.set(cx, barraH + ui.px(4), cx + colW, h - ui.px(8));
            signo.measure(MeasureSpec.makeMeasureSpec(colW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(util, MeasureSpec.AT_MOST));
            int sh = signo.getMeasuredHeight();
            int sy = barraH + Math.max(0, (util - sh) / 2);
            rSigno.set(cx, sy, cx + colW, sy + sh);
        } else {
            // Vertical (y plegable desplegado): todo apilado, con el tablero tan grande como quepa
            int ancho = Math.min(w - 2 * lado, ui.px(640));
            int x = (w - ancho) / 2;
            botonH = ui.px(56);
            int avisoMin = ui.px(52), abajo = ui.px(12), entreV = ui.px(10);
            cartaW = Math.min((ancho - 3 * gap) / 4, ui.px(104));
            cartaH = Math.round(cartaW / JuegoUi.PROPORCION);
            int libre = h - barraH - avisoMin - botonH - 3 * entreV - abajo;   // para el tablero y la mano
            int tableroMin = ui.px(236);
            if (libre - cartaH < tableroMin) {
                cartaH = Math.max(ui.px(68), libre - tableroMin);
                cartaW = Math.round(cartaH * JuegoUi.PROPORCION);
            }
            int tabMax = Math.max(ui.px(120), libre - cartaH);
            tablero.measure(MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tabMax, MeasureSpec.AT_MOST));
            int tabH = tablero.getMeasuredHeight();
            int sobra = Math.max(0, tabMax - tabH);
            // Lo que sobra de alto se reparte: aire arriba y abajo, y el resto alrededor de la linea de avisos
            int aire = Math.min(sobra / 4, ui.px(36));
            int ty = barraH + aire;
            rTablero.set(x, ty, x + ancho, ty + tabH);
            botonY = h - abajo - aire - botonH;
            manoY = botonY - entreV - cartaH;
            // Mano, botones, avisos y cartel comparten ancho: el de la mano o el de las dos zonas, el mayor
            cuerpoW = Math.min(ancho, Math.max(Math.max(4 * cartaW + 3 * gap, tablero.anchoZonas()), ui.px(300)));
            cuerpoX = x + (ancho - cuerpoW) / 2;
            manoX = cuerpoX;
            manoW = cuerpoW;
            int hueco = manoY - (ty + tabH);
            aviso.measure(MeasureSpec.makeMeasureSpec(cuerpoW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(avisoMin, hueco - 2 * entreV), MeasureSpec.AT_MOST));
            int avisoH = aviso.getMeasuredHeight();
            int ay = ty + tabH + Math.max(entreV, (hueco - avisoH) / 2);
            rAviso.set(cuerpoX, ay, cuerpoX + cuerpoW, ay + avisoH);
            rCartel.set(cuerpoX, ty + tabH + entreV, cuerpoX + cuerpoW, h - abajo - aire);
            int sw = cuerpoW;                            // tapa entera la linea de avisos que queda debajo
            signo.measure(MeasureSpec.makeMeasureSpec(sw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h - barraH, MeasureSpec.AT_MOST));
            int sh = signo.getMeasuredHeight();
            int sy = Math.max(barraH, manoY - ui.px(6) - sh);
            rSigno.set(cuerpoX + (cuerpoW - sw) / 2, sy, cuerpoX + (cuerpoW + sw) / 2, sy + sh);
        }

        medir(aviso, rAviso.width(), rAviso.height());
        int manoAncho = 4 * cartaW + 3 * gap;
        int mx = manoX + (manoW - manoAncho) / 2;
        for (int i = 0; i < cartas.length; i++) {
            rCartas[i].set(mx + i * (cartaW + gap), manoY, mx + i * (cartaW + gap) + cartaW, manoY + cartaH);
            medir(cartas[i], cartaW, cartaH);
        }
        int bw = (manoW - gap) / 2;
        rPlantar.set(manoX, botonY, manoX + bw, botonY + botonH);
        rTerminar.set(manoX + manoW - bw, botonY, manoX + manoW, botonY + botonH);
        medir(plantar, bw, botonH);
        medir(terminar, bw, botonH);
        // El cartel ocupa el sitio de los controles con el alto que pida su contenido: en vertical, pegado abajo
        // (su boton queda donde estaban los de jugar); en apaisado, centrado en la columna
        cartel.measure(MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.width()), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.height()), MeasureSpec.AT_MOST));
        int ch = cartel.getMeasuredHeight();
        int cy = apaisada ? rCartel.top + Math.max(0, (rCartel.height() - ch) / 2) : Math.max(rCartel.top, rCartel.bottom - ch);
        rCartel.set(rCartel.left, cy, rCartel.right, cy + ch);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        poner(barra, rBarra);
        poner(tablero, rTablero);
        poner(aviso, rAviso);
        for (int i = 0; i < cartas.length; i++) poner(cartas[i], rCartas[i]);
        poner(plantar, rPlantar);
        poner(terminar, rTerminar);
        poner(signo, rSigno);
        poner(cartel, rCartel);
    }

    private static void poner(View v, Rect r) {
        v.layout(r.left, r.top, r.right, r.bottom);
    }
}
