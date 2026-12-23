package com.aurebesh.teclado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * La mesa de juego. De arriba abajo: la barra (volver al vestibulo, la ronda y la apuesta, abandonar), el panel del
 * rival, el panel del jugador (dos {@link JuegoTablero}: cada uno con su contador grande y su fila de nueve
 * huecos), la mano del jugador (cuatro cartas grandes, tocables) y los botones "Plantarse" y "Terminar turno". El
 * alto que sobra se reparte entre las zonas. En apaisado y en un plegable desplegado, los paneles quedan a la
 * izquierda y la mano con los botones en una columna a la derecha.
 *
 * <p><b>Sin narracion.</b> No hay linea de estado: lo que pasa se ve en los paneles (la carta que llega, el
 * contador que cambia, el anillo del turno, la marca de plantado). Lo que si se mantiene, sin texto en pantalla,
 * son los anuncios para lectores de pantalla ({@link #anunciado}); tocar una carta cuando no se puede la hace
 * temblar.
 *
 * <p><b>El ritmo.</b> La mesa lleva la partida paso a paso: cada paso automatico ({@link JuegoPartida#avanzar}: el
 * reparto, el robo de quien tiene el turno, una accion del rival) llega tras una pausa corta, de modo que el turno
 * del rival se ve entero, ni de golpe ni lento. Tras cada paso la partida se guarda ({@link JuegoBanco}), asi que
 * salir de la mesa, girar el telefono o cerrar la app nunca pierde nada; al volver sigue exactamente donde estaba.
 * Los pasos solo corren con la mesa a la vista ({@link #arrancar} y {@link #parar}).
 *
 * <p><b>Las cartas de mano.</b> Tocar una carta que suma o resta la juega; tocar una doble abre, en el sitio de la
 * mano, la eleccion de signo: las dos cartas posibles, la azul que suma y la roja que resta, con el total en que
 * deja cada una.
 *
 * <p><b>El cartel.</b> Al acabar una ronda o la partida, un cartel corto ocupa el sitio de la mano y los botones
 * (los paneles siguen a la vista, con el del ganador marcado): quien gana y por que, las rondas que lleva cada uno
 * y, al final, los creditos ganados o perdidos.
 */
final class JuegoMesa extends ViewGroup {

    /** Pausas antes de cada paso automatico, en ms: repartir la ronda, robar y cada accion del rival. */
    static final long PAUSA_RONDA = 450, PAUSA_ROBO = 520, PAUSA_RIVAL = 800;

    private static final int YO = JuegoPartida.HUMANO, EL = JuegoPartida.RIVAL;

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Context c;
    private final JuegoPartida p;
    private final int apuesta;
    private final String rival;

    final LinearLayout barra;
    /** La ronda y la apuesta de la barra, en cifras Aurebesh. */
    final JuegoCifra cifraRonda, cifraApuesta;
    private final LinearLayout datoRonda, datoApuesta;
    final TextView abandonar;
    /** Los dos paneles, por jugador: {@link JuegoPartida#HUMANO} y {@link JuegoPartida#RIVAL}. */
    final JuegoTablero[] panel = new JuegoTablero[2];
    final JuegoCartaView[] cartas = new JuegoCartaView[JuegoPartida.MANO];
    final Button terminar, plantar;

    final LinearLayout signo;
    private final TextView signoTitulo;
    /** Las dos opciones de una carta doble: cada una, su carta (azul o roja) y el total en que deja. */
    final LinearLayout signoMas, signoMenos;
    final JuegoCartaView signoMasCarta, signoMenosCarta;
    final TextView signoMasTexto, signoMenosTexto;
    final TextView signoCancelar;

    final LinearLayout cartel;
    final TextView cartelTitulo, cartelDetalle, cartelRondas, cartelCreditos;
    final Button cartelBoton;

    /** Lo ultimo anunciado a los lectores de pantalla (ya no hay texto en pantalla que lo cuente). */
    String anunciado = "";

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private int signoDe = -1;        // hueco de la mano cuya carta doble espera signo; -1 = eleccion cerrada
    private boolean seguirRonda;     // el jugador ya pidio la ronda siguiente
    private boolean activa;          // la mesa esta a la vista: los pasos automaticos corren
    private boolean liquidada;       // la partida terminada ya paso por el banco
    private boolean lateral;         // disposicion de la ultima medida: paneles a la izquierda y controles a la derecha
    private int cambio;              // creditos ganados (+) o perdidos (-) al liquidar

    private final Rect rBarra = new Rect(), rTerminar = new Rect(), rPlantar = new Rect(), rSigno = new Rect(), rCartel = new Rect();
    private final Rect[] rPanel = {new Rect(), new Rect()};
    private final Rect[] rCartas = {new Rect(), new Rect(), new Rect(), new Rect()};

    JuegoMesa(JuegoPantalla casa, JuegoPartida partida, int apuesta) {
        super(casa.getContext());
        this.casa = casa;
        this.ui = casa.ui;
        this.k = ui.k;
        this.c = casa.getContext();
        this.p = partida;
        this.apuesta = apuesta;
        this.rival = JuegoRival.nombre(partida.nivel());

        // Barra: volver, ronda y apuesta, y abandonar (a la derecha queda libre el sitio del marcador de pagina)
        barra = ui.fila();
        barra.setPadding(ui.px(4), 0, ui.px(JuegoMarcador.RESERVA_DP), 0);
        barra.addView(casa.flechaAtras(), new LinearLayout.LayoutParams(ui.px(48), ui.px(48)));
        cifraRonda = ui.cifra(13, k.tinta);
        datoRonda = ui.dato(c.getString(R.string.juego_ronda), cifraRonda, Gravity.LEFT);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        rp.leftMargin = ui.px(BARRA_RESPIROS[0][0]);
        barra.addView(datoRonda, rp);
        cifraApuesta = ui.cifra(13, k.tinta);
        datoApuesta = ui.dato(c.getString(R.string.juego_apuesta), cifraApuesta, Gravity.LEFT);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        ap.leftMargin = ui.px(BARRA_RESPIROS[0][1]);
        barra.addView(datoApuesta, ap);
        barra.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        abandonar = ui.enlace(c.getString(R.string.juego_abandonar));
        abandonar.setTextSize(ABANDONAR_SP);
        abandonar.setMaxLines(1);
        abandonar.setContentDescription(c.getString(R.string.juego_abandonar_titulo));
        abandonar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { JuegoMesa.this.casa.confirmarAbandono(p); }
        });
        barra.addView(abandonar, new LinearLayout.LayoutParams(JuegoUi.WRAP, ui.px(48)));
        addView(barra);

        panel[EL] = new JuegoTablero(ui, EL);
        panel[EL].partida(p, rival);
        addView(panel[EL]);
        panel[YO] = new JuegoTablero(ui, YO);
        panel[YO].partida(p, c.getString(R.string.juego_tu));
        addView(panel[YO]);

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

        // Eleccion de signo de una carta doble: una hoja de cristal con las dos cartas posibles
        signo = ui.columna();
        signo.setBackground(k.vidrio(ui.px(22), k.hoja, true));
        ui.dentro(signo, 14, 14, 14, 4);
        JuegoUi.pararToques(signo);
        signoTitulo = ui.texto("", 16, k.tinta, true);
        signoTitulo.setGravity(Gravity.CENTER);
        signo.addView(signoTitulo, ui.bloque(0));
        LinearLayout dos = new LinearLayout(c);
        dos.setOrientation(LinearLayout.HORIZONTAL);
        signoMasCarta = new JuegoCartaView(ui);
        signoMasTexto = ui.texto("", 14, k.tinta, true);
        signoMas = opcionSigno(signoMasCarta, signoMasTexto);
        signoMenosCarta = new JuegoCartaView(ui);
        signoMenosTexto = ui.texto("", 14, k.tinta, true);
        signoMenos = opcionSigno(signoMenosCarta, signoMenosTexto);
        dos.addView(signoMas, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        LinearLayout.LayoutParams sn = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        sn.leftMargin = ui.px(10);
        dos.addView(signoMenos, sn);
        signo.addView(dos, ui.bloque(12));
        signoMas.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0) jugar(signoDe, true); }
        });
        signoMenos.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (signoDe >= 0) jugar(signoDe, false); }
        });
        signoCancelar = ui.enlace(c.getString(R.string.juego_cancelar));
        signoCancelar.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cerrarSigno(); }
        });
        signo.addView(signoCancelar, ui.bloque(4));
        signo.setVisibility(GONE);
        addView(signo);

        // Cartel de fin de ronda y de partida
        cartel = ui.columna();
        cartel.setBackground(k.vidrio(ui.px(22), k.hoja, true));
        ui.dentro(cartel, 18, 16, 18, 14);
        cartel.setGravity(Gravity.CENTER);
        JuegoUi.pararToques(cartel);
        cartelTitulo = ui.texto("", 22, k.tinta, true);
        cartelTitulo.setGravity(Gravity.CENTER);
        cartel.addView(cartelTitulo, ui.bloque(0));
        cartelDetalle = ui.texto("", 15, k.tenue, false);
        cartelDetalle.setGravity(Gravity.CENTER);
        cartel.addView(cartelDetalle, ui.bloque(4));
        cartelCreditos = ui.texto("", 19, k.acento, true);
        cartelCreditos.setGravity(Gravity.CENTER);
        cartel.addView(cartelCreditos, ui.bloque(8));
        cartelRondas = ui.texto("", 14, k.tenue, true);
        cartelRondas.setGravity(Gravity.CENTER);
        cartel.addView(cartelRondas, ui.bloque(6));
        cartelBoton = ui.boton("", true);
        cartelBoton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                continuar();
            }
        });
        cartel.addView(cartelBoton, ui.bloque(12));
        cartel.setVisibility(GONE);
        addView(cartel);

        if (p.terminada()) liquidar();   // una partida que se guardo ya acabada: solo queda cobrarla o perderla
        refrescar();
    }

    /** Una opcion de la eleccion de signo: ficha de cristal tocable con la carta y, debajo, el total en que deja. */
    private LinearLayout opcionSigno(JuegoCartaView carta, TextView queda) {
        LinearLayout l = ui.columna();
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        // Solo el canto y el brillo, sin relleno: la carta de color va directamente sobre la hoja
        l.setBackground(ui.conOnda(k.vidrio(ui.px(16), 0x00FFFFFF, false), ui.px(16)));
        l.setPadding(ui.px(8), ui.px(10), ui.px(8), ui.px(10));
        l.setClickable(true);
        l.setFocusable(true);
        JuegoUi.comoBoton(l);
        carta.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.addView(carta, new LinearLayout.LayoutParams(ui.px(74), JuegoUi.WRAP));
        queda.setGravity(Gravity.CENTER);
        queda.setMaxLines(1);
        queda.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.addView(queda, ui.bloque(6));
        return l;
    }

    // ------------------------------------------------------------------ lo que usa JuegoPantalla

    JuegoPartida partida() { return p; }

    /** La mesa pasa a estar a la vista: los pasos automaticos (re)empiezan donde iban. */
    void arrancar() {
        activa = true;
        seguir();
        for (int j = 0; j < panel.length; j++) panel[j].mover(true);
    }

    /** La mesa deja de verse (otra pagina, otra pantalla, la app en segundo plano): los pasos se detienen. */
    void parar() {
        activa = false;
        reloj.removeCallbacks(paso);
        for (int j = 0; j < panel.length; j++) panel[j].mover(false);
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

    /** El telefono entra o sale del ahorro de bateria con la mesa puesta: el liquido se para o vuelve a moverse. */
    private final BroadcastReceiver ahorro = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            for (int j = 0; j < panel.length; j++) panel[j].mover(activa);
        }
    };
    private boolean escuchando;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!escuchando) {
            // Es un aviso del sistema; aun asi se pide "no exportado", que es lo que Android 14 quiere oir
            IntentFilter filtro = new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            try {
                if (android.os.Build.VERSION.SDK_INT >= 33) getContext().registerReceiver(ahorro, filtro, Context.RECEIVER_NOT_EXPORTED);
                else getContext().registerReceiver(ahorro, filtro);
                escuchando = true;
            } catch (RuntimeException e) {
                escuchando = false;                      // sin aviso, el liquido lo vuelve a mirar el solo cada dos segundos
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        reloj.removeCallbacks(paso);
        if (escuchando) {
            try {
                getContext().unregisterReceiver(ahorro);
            } catch (RuntimeException e) {
                // ya no estaba registrado: nada que quitar
            }
            escuchando = false;
        }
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
        JuegoSonido.eventos(c, ev);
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
            cartas[i].temblar();
            JuegoSonido.tocar(c, JuegoSonido.NO);
            anunciar(c.getString(R.string.juego_espera_turno));
            return;
        }
        if (p.cartaJugada()) {
            cartas[i].temblar();
            JuegoSonido.tocar(c, JuegoSonido.NO);
            anunciar(c.getString(R.string.juego_una_por_turno));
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
        signoMasCarta.poner(JuegoCarta.positiva(carta.valor), false);
        signoMasTexto.setText(c.getString(R.string.juego_signo_queda, mas));
        signoMas.setContentDescription(c.getString(R.string.juego_signo_mas_a11y, carta.valor, mas));
        signoMenosCarta.poner(JuegoCarta.negativa(carta.valor), false);
        signoMenosTexto.setText(c.getString(R.string.juego_signo_queda, menos));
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

    // ------------------------------------------------------------------ contar lo que pasa (sin texto en pantalla)

    /**
     * Lo que acaba de pasar: las cartas llegan a su panel con su animacion (y el contador cuenta) y los lectores de
     * pantalla lo oyen. En pantalla no se escribe nada.
     */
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
                    panel[e.jugador].llegada(false);
                    s = yo ? c.getString(R.string.juego_ev_robas, e.valor, e.total) : c.getString(R.string.juego_ev_roba, rival, e.valor, e.total);
                    break;
                case JuegoPartida.Evento.CARTA:
                    panel[e.jugador].llegada(true);
                    s = yo ? c.getString(R.string.juego_ev_juegas, rotuloMesa(e.valor), e.total)
                            : c.getString(R.string.juego_ev_juega, rival, rotuloMesa(e.valor), e.total);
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
        if (dicho.length() > 0) anunciar(dicho.toString());
    }

    /** Una carta de mano ya jugada, en cifras normales y con su signo: para los anuncios. */
    private static String rotuloMesa(int valor) {
        return (valor < 0 ? "\u2212" : "+") + Math.abs(valor);
    }

    /** Lo dice a los lectores de pantalla (y lo recuerda en {@link #anunciado}); en pantalla no se escribe. */
    private void anunciar(String s) {
        anunciado = s;
        announceForAccessibility(s);
    }

    // ------------------------------------------------------------------ poner la pantalla al dia

    private void refrescar() {
        boolean fin = p.terminada();
        boolean entre = entreRondas();
        boolean humano = p.esperaHumano();
        int ronda = Math.max(1, p.ronda());
        cifraRonda.poner(ronda);
        datoRonda.setContentDescription(c.getString(R.string.juego_titulo_ronda, ronda));
        cifraApuesta.poner(apuesta);
        datoApuesta.setContentDescription(c.getString(R.string.juego_titulo_apuesta, apuesta));

        for (int i = 0; i < cartas.length; i++) {
            JuegoCarta carta = p.mano(YO, i);
            boolean usada = p.usada(YO, i);
            cartas[i].poner(carta, usada);
            cartas[i].apagar(!usada && !p.puedeJugarCarta(i));
            cartas[i].elegir(signoDe == i);
            // Oscurecida = ahora no se puede jugar (no es tu turno o ya jugaste una): tambien se lo dice a quien no la ve
            cartas[i].setContentDescription(usada
                    ? c.getString(R.string.juego_a11y_usada, JuegoPantalla.nombre(c, carta))
                    : cartas[i].apagada() ? c.getString(R.string.juego_a11y_apagada, JuegoPantalla.nombre(c, carta))
                    : JuegoPantalla.nombre(c, carta));
        }
        terminar.setEnabled(humano);
        plantar.setEnabled(humano);
        plantar.setContentDescription(c.getString(R.string.juego_plantarse_a11y, p.total(YO)));

        boolean cerrada = fin || entre;
        int activo = cerrada || p.fase() == JuegoPartida.FASE_RONDA ? JuegoPartida.NADIE : p.turno();
        int ganador = cerrada && !p.abandonada() ? p.ganadorRonda() : JuegoPartida.NADIE;
        for (int j = 0; j < 2; j++) {
            int tipo = tipoMarca(j);
            panel[j].estado(activo == j, ganador == j, textoMarca(j, tipo, cerrada), tipo);
            panel[j].setContentDescription(describir(j));
        }

        if (cerrada) ponerCartel(fin);
        cartel.setVisibility(cerrada ? VISIBLE : GONE);
        // El cartel y la eleccion de signo ocupan el sitio de los controles: los paneles, con sus contadores, siguen a la vista
        int controles = cerrada || signoDe >= 0 ? INVISIBLE : VISIBLE;
        terminar.setVisibility(controles);
        plantar.setVisibility(controles);
        for (int i = 0; i < cartas.length; i++) cartas[i].setVisibility(controles);
        abandonar.setVisibility(fin ? INVISIBLE : VISIBLE);
    }

    /** La marca junto al contador de ese jugador: pasado de 20, 20 justos, plantado o ninguna. */
    private int tipoMarca(int j) {
        int total = p.total(j);
        if (total > JuegoPartida.OBJETIVO) return JuegoTablero.PASADO;
        if (total == JuegoPartida.OBJETIVO) return JuegoTablero.VEINTE;
        if (p.plantado(j)) return JuegoTablero.PLANTADO;
        return JuegoTablero.SIN_MARCA;
    }

    private String textoMarca(int j, int tipo, boolean cerrada) {
        switch (tipo) {
            case JuegoTablero.PASADO:
                // Con la ronda abierta aun puede salvarse con una carta que reste: "mas de 20"; cerrada, se paso
                if (!cerrada && !p.plantado(j)) return c.getString(R.string.juego_marca_sobre);
                return c.getString(j == YO ? R.string.juego_marca_pasado_tu : R.string.juego_marca_pasado);
            case JuegoTablero.VEINTE:
                return c.getString(R.string.juego_marca_veinte);
            case JuegoTablero.PLANTADO:
                return c.getString(R.string.juego_marca_plantado);
            default:
                return "";
        }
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
            cartelCreditos.setTextColor(gana ? k.acento : k.mal);
            cartelCreditos.setVisibility(VISIBLE);
        } else {
            cartelCreditos.setVisibility(GONE);
        }
        cartelBoton.setText(fin ? R.string.juego_continuar : R.string.juego_siguiente_ronda);
        String todo = cartelTitulo.getText() + ". " + cartelDetalle.getText()
                + (fin ? " " + cartelCreditos.getText() : "") + " " + cartelRondas.getText();
        if (!todo.contentEquals(cartel.getContentDescription() == null ? "" : cartel.getContentDescription())) {
            cartel.setContentDescription(todo);
            anunciar(todo);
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

    /** El panel de un jugador en una frase, para lectores de pantalla (siempre con numeros normales). */
    private String describir(int j) {
        StringBuilder b = new StringBuilder();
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
        return b.toString();
    }

    // ------------------------------------------------------------------ medida y disposicion

    /** Tamano de letra de "Abandonar", en sp, y el mas pequeno al que encoge si la barra no da para mas. */
    private static final float ABANDONAR_SP = 14f, ABANDONAR_MIN_SP = 10f;
    /**
     * Respiros de la barra, de holgados a apretados, en dp: antes de la ronda, antes de la apuesta y a cada lado
     * del rotulo de abandonar.
     */
    private static final int[][] BARRA_RESPIROS = {{6, 18, 12}, {4, 12, 8}, {2, 8, 4}};

    /**
     * En un telefono estrecho con la letra grande la barra no cabe entera (flecha, ronda, apuesta, abandonar y el
     * sitio del marcador de pagina): antes de que "Abandonar" salga cortado se aprietan los respiros y, si aun
     * falta, encoge su letra lo justo.
     */
    private void ajustarBarra(int w) {
        int libre = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        datoRonda.measure(libre, libre);
        datoApuesta.measure(libre, libre);
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float normal = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, ABANDONAR_SP, dm);
        float minimo = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, ABANDONAR_MIN_SP, dm);
        int sitio = w - barra.getPaddingLeft() - barra.getPaddingRight() - ui.px(48) - datoRonda.getMeasuredWidth() - datoApuesta.getMeasuredWidth();
        android.graphics.Paint pincel = new android.graphics.Paint(abandonar.getPaint());
        pincel.setTextSize(normal);
        float texto = pincel.measureText(abandonar.getText().toString());
        int[] respiros = BARRA_RESPIROS[BARRA_RESPIROS.length - 1];
        for (int i = 0; i < BARRA_RESPIROS.length; i++) {
            int[] r = BARRA_RESPIROS[i];
            if (ui.px(r[0]) + ui.px(r[1]) + 2 * ui.px(r[2]) + Math.ceil(texto) + 1 <= sitio) {
                respiros = r;
                break;
            }
        }
        float hueco = sitio - ui.px(respiros[0]) - ui.px(respiros[1]) - 2 * ui.px(respiros[2]) - 1;
        float px = normal;
        if (texto > hueco && texto > 0) px = Math.max(minimo, (float) Math.floor(px * hueco / texto * 2f) / 2f);
        ((LinearLayout.LayoutParams) datoRonda.getLayoutParams()).leftMargin = ui.px(respiros[0]);
        ((LinearLayout.LayoutParams) datoApuesta.getLayoutParams()).leftMargin = ui.px(respiros[1]);
        if (abandonar.getPaddingLeft() != ui.px(respiros[2])) abandonar.setPadding(ui.px(respiros[2]), 0, ui.px(respiros[2]), 0);
        if (abandonar.getTextSize() != px) abandonar.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
    }

    private static void medir(View v, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, h), MeasureSpec.EXACTLY));
    }

    /** True si la ultima medida puso la mano y los botones en una columna a la derecha. */
    boolean lateral() { return lateral; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        if (w == 0 || h == 0) return;
        int lado = ui.px(w < ui.px(340) ? 8 : 12), gap = ui.px(8);
        // Con poco alto la barra se queda en 52 dp: lo justo para que la pastilla del marcador (acaba a 51 dp) no pise el panel
        int barraH = ui.px(h < ui.px(480) ? 52 : 56);
        ajustarBarra(w);
        medir(barra, w, barraH);
        rBarra.set(0, 0, w, barraH);
        int sombra = ui.sombraPx;

        lateral = w >= ui.px(600) && w >= h * 1.05f;
        if (lateral) {
            // Apaisado y plegable desplegado: los dos paneles a la izquierda; mano y botones en una columna a la derecha
            int colW = Math.max(ui.px(288), Math.min(ui.px(340), Math.round(w * 0.34f)));
            int izqW = w - colW - 3 * lado;
            int abajo = ui.px(10);
            int util = h - barraH - abajo;
            int entre = ui.px(10);
            int panelH = Math.min((util - entre) / 2, panel[YO].altoMaximo(izqW));
            int y0 = barraH + (util - 2 * panelH - entre) / 2;
            rPanel[EL].set(lado, y0, lado + izqW, y0 + panelH);
            rPanel[YO].set(lado, y0 + panelH + entre, lado + izqW, y0 + 2 * panelH + entre);

            int cx = w - lado - colW;
            int botonH = ui.px(52) + sombra;
            int entreV = ui.px(12);
            int cartaW = Math.min((colW - gap) / 2, ui.px(128));
            int cartaH = Math.round(cartaW / JuegoUi.PROPORCION);
            if (2 * cartaH + gap + entreV + 2 * botonH + gap <= util) {
                // Cabe la mano en dos filas de dos cartas grandes, con los botones uno sobre otro
                int bloque = 2 * cartaH + gap + entreV + 2 * botonH + gap;
                int y = barraH + (util - bloque) / 2;
                int celda = (colW - gap) / 2;
                for (int i = 0; i < cartas.length; i++) {
                    int x = cx + (i % 2) * (celda + gap), yy = y + (i / 2) * (cartaH + gap);
                    rCartas[i].set(x, yy, x + celda, yy + cartaH);
                }
                int by = y + 2 * cartaH + gap + entreV;
                rTerminar.set(cx, by, cx + colW, by + botonH);
                rPlantar.set(cx, by + botonH + gap, cx + colW, by + 2 * botonH + gap);
            } else {
                int celda = (colW - 3 * gap) / 4;
                cartaH = Math.round(Math.min(celda, ui.px(96)) / JuegoUi.PROPORCION);
                if (cartaH + entreV + botonH > util) cartaH = Math.max(ui.px(56), util - entreV - botonH);
                int bloque = cartaH + entreV + botonH;
                int y = barraH + (util - bloque) / 2;
                for (int i = 0; i < cartas.length; i++) {
                    int x = cx + i * (celda + gap);
                    rCartas[i].set(x, y, x + celda, y + cartaH);
                }
                int bw = (colW - gap) / 2, by = y + cartaH + entreV;
                rPlantar.set(cx, by, cx + bw, by + botonH);
                rTerminar.set(cx + colW - bw, by, cx + colW, by + botonH);
            }
            rCartel.set(cx, barraH + ui.px(4), cx + colW, h - abajo);
            signo.measure(MeasureSpec.makeMeasureSpec(colW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(util, MeasureSpec.AT_MOST));
            int sh = signo.getMeasuredHeight();
            int sy = barraH + Math.max(0, (util - sh) / 2);
            rSigno.set(cx, sy, cx + colW, sy + sh);
        } else {
            // Vertical: todo apilado; lo que sobra de alto va a los paneles y a los respiros entre las zonas
            int ancho = Math.min(w - 2 * lado, ui.px(640));
            int x = (w - ancho) / 2;
            int abajo = ui.px(h < ui.px(480) ? 6 : 14), arriba = ui.px(2), minimo = ui.px(6);
            int botonH = ui.px(h < ui.px(480) ? 48 : 56) + sombra;
            int celda = (ancho - 3 * gap) / 4;
            int cartaH = Math.round(Math.min(celda, ui.px(100)) / JuegoUi.PROPORCION);
            int libre = h - barraH - arriba - botonH - abajo - 3 * minimo;     // para los dos paneles y la mano
            int panelH = panel[YO].altoPreferido(ancho);
            int respiro = 0;
            if (2 * panelH + cartaH > libre) {
                // No cabe a gusto: primero encoge la mano hasta cartas de 64 dp, despues los paneles y al final la mano otra vez
                int cartaMin = Math.round(ui.px(70) / JuegoUi.PROPORCION);
                cartaH = Math.max(Math.min(cartaH, cartaMin), libre - 2 * panelH);
                if (2 * panelH + cartaH > libre) panelH = Math.max(panel[YO].altoMinimo(ancho), (libre - cartaH) / 2);
                if (2 * panelH + cartaH > libre) cartaH = Math.max(ui.px(48), libre - 2 * panelH);
            } else {
                int sobra = libre - 2 * panelH - cartaH;
                int mas = Math.min(panel[YO].altoMaximo(ancho) - panelH, Math.round(sobra * 0.30f));
                if (mas > 0) {
                    panelH += mas;
                    sobra -= 2 * mas;
                }
                respiro = Math.round(sobra / 3.5f);
            }
            int y = barraH + arriba + respiro / 2;
            rPanel[EL].set(x, y, x + ancho, y + panelH);
            y += panelH + minimo + respiro;
            rPanel[YO].set(x, y, x + ancho, y + panelH);
            y += panelH + minimo + respiro;
            int manoY = y;
            for (int i = 0; i < cartas.length; i++) {
                int cxi = x + i * (celda + gap) + (ancho - 4 * celda - 3 * gap) / 2;
                rCartas[i].set(cxi, manoY, cxi + celda, manoY + cartaH);
            }
            int botonY = h - abajo - botonH;
            int bw = (ancho - gap) / 2;
            rPlantar.set(x, botonY, x + bw, botonY + botonH);
            rTerminar.set(x + ancho - bw, botonY, x + ancho, botonY + botonH);
            rCartel.set(x, barraH, x + ancho, h - abajo);    // pegado abajo; con muy poco alto, tapa parte del panel
            signo.measure(MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h - barraH, MeasureSpec.AT_MOST));
            int sh = signo.getMeasuredHeight();
            int sy = Math.max(barraH, h - abajo - sh);       // hoja inferior: sobre la mano y los botones
            rSigno.set(x, sy, x + ancho, sy + sh);
        }

        for (int j = 0; j < 2; j++) medir(panel[j], rPanel[j].width(), rPanel[j].height());
        for (int i = 0; i < cartas.length; i++) medir(cartas[i], rCartas[i].width(), rCartas[i].height());
        medir(plantar, rPlantar.width(), rPlantar.height());
        medir(terminar, rTerminar.width(), rTerminar.height());
        // El cartel ocupa el sitio de los controles con el alto que pida su contenido: en vertical, pegado abajo
        // (su boton queda donde estaban los de jugar); con la columna lateral, centrado en ella
        cartel.measure(MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.width()), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, rCartel.height()), MeasureSpec.AT_MOST));
        int ch = cartel.getMeasuredHeight();
        int cy = lateral ? rCartel.top + Math.max(0, (rCartel.height() - ch) / 2) : Math.max(rCartel.top, rCartel.bottom - ch);
        rCartel.set(rCartel.left, cy, rCartel.right, cy + ch);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        poner(barra, rBarra);
        for (int j = 0; j < 2; j++) poner(panel[j], rPanel[j]);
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
