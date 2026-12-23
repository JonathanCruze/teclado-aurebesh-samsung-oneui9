package com.aurebesh.teclado;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Una partida del juego de cartas entre el jugador ({@link #HUMANO}) y el rival ({@link #RIVAL}): la maquina de estados
 * completa, sin interfaz. Gana la partida quien gana {@link #RONDAS_PARA_GANAR} rondas; un empate no cuenta.
 *
 * <p><b>Reglas.</b> Cada jugador tiene un mazo principal de 40 cartas (1 a 10, cuatro veces) que se baraja en cada
 * ronda y una mano de {@link #MANO} cartas sacadas al azar de su mazo lateral al empezar la partida; la mano vale
 * para toda la partida y cada carta se usa una sola vez. En su turno el jugador roba solo una carta del mazo
 * principal a su mesa; despues puede jugar UNA carta de la mano y elige terminar el turno o plantarse. Si al
 * terminar el turno o plantarse su total pasa de {@link #OBJETIVO}, pierde la ronda; con {@link #OBJETIVO} justos se
 * planta solo; quien llena su mesa ({@link #MESA_MAX} cartas, contando las de mano) sin pasarse gana la ronda al
 * momento. Cuando uno se planta, el otro sigue jugando turnos hasta superarlo, plantarse o pasarse; con los dos
 * plantados gana el total mas alto. La ronda 1 la empieza el humano; despues, quien perdio la anterior (tras un
 * empate, el que no empezo la ronda empatada).
 *
 * <p><b>Contra un plantado, la ronda se decide en cuanto esta decidida.</b> Plantarse con menos de lo que el otro ya
 * tiene en la mesa es darle la ronda: el otro la gana en el acto, sin robar otra carta (antes tenia que robar, y
 * podia pasarse yendo por delante). Y quien sigue jugando contra un plantado gana en cuanto lo supera sin pasarse de
 * {@link #OBJETIVO}: se planta solo, porque otra carta solo podia quitarle la ronda. Vale igual para los dos.
 *
 * <p>Dos atajos que no cambian ningun resultado y ahorran toques inutiles: si el jugador de turno esta pasado y ya
 * no puede arreglarlo (ya jugo su carta de este turno, o ninguna de las que le quedan lo deja en {@link #OBJETIVO} o
 * menos), la ronda se resuelve sola; y la mesa llena se resuelve en el acto (ganada si no se paso, perdida si si:
 * no queda hueco para otra carta).
 *
 * <p><b>Como se usa.</b> La partida avanza a pasos y cada paso devuelve la lista de {@link Evento} de lo que paso,
 * en orden, para animarlos uno a uno. Cuando {@link #esperaHumano} es cierto decide el jugador
 * ({@link #jugarCarta}, {@link #terminarTurno}, {@link #plantarse}); en cualquier otro momento el siguiente paso es
 * automatico y se pide con {@link #avanzar}: repartir la ronda, robar la carta del turno (tambien la del humano) o
 * UNA accion del rival (decidida por {@link JuegoRival}). Un bucle tipico:
 * <pre>
 *   while (!p.terminada() &amp;&amp; !p.esperaHumano()) animar(p.avanzar());   // con su pausa entre pasos
 * </pre>
 * Entre rondas ({@link #FASE_RONDA}) las mesas siguen como acabaron hasta el siguiente {@link #avanzar}, para poder
 * ensenar el resultado.
 *
 * <p><b>Azar y guardado.</b> El {@link Random} que se inyecta al crear la partida reparte las manos y da una semilla;
 * a partir de ahi la partida lleva su propio azar, que forma parte del estado. Asi {@link #guardar} y
 * {@link #recuperar} devuelven una partida que sigue exactamente igual que la original (mismas cartas, mismas
 * decisiones del rival), y con el mismo Random inyectado dos partidas son identicas.
 */
final class JuegoPartida {

    static final int HUMANO = 0;
    static final int RIVAL = 1;
    /** Ni uno ni otro: ronda empatada, o partida sin ganador todavia. */
    static final int NADIE = -1;

    static final int OBJETIVO = 20;
    static final int MESA_MAX = 9;
    static final int RONDAS_PARA_GANAR = 3;
    static final int MANO = 4;
    static final int MAZO_LATERAL = 10;
    static final int MAZO_PRINCIPAL = 40;

    /** Entre rondas (y antes de la primera): {@link #avanzar} reparte la siguiente. */
    static final int FASE_RONDA = 0;
    /** Al jugador de turno le toca robar: {@link #avanzar}. */
    static final int FASE_ROBAR = 1;
    /** El jugador de turno ya robo y decide: el humano con sus acciones, el rival con {@link #avanzar}. */
    static final int FASE_DECIDIR = 2;
    /** Partida terminada. */
    static final int FASE_FIN = 3;

    /** Motivos de {@link Evento#FIN_RONDA} y {@link Evento#FIN_PARTIDA} (campo {@code valor}). */
    static final int MOTIVO_TOTAL = 0;      // gano el total mas alto: los dos plantados, o uno plantado por debajo del otro
    static final int MOTIVO_EMPATE = 1;     // los dos plantados con el mismo total
    static final int MOTIVO_PASARSE = 2;    // el perdedor se paso de 20
    static final int MOTIVO_MESA = 3;       // el ganador lleno su mesa sin pasarse
    static final int MOTIVO_RONDAS = 4;     // fin de partida: el ganador llego a tres rondas
    static final int MOTIVO_ABANDONO = 5;   // fin de partida: el humano la dejo

    private static final int VERSION = 1;

    /**
     * Algo que paso en la partida. Que campos cuentan depende del tipo:
     * <ul>
     * <li>{@link #RONDA}: empieza una ronda. {@code valor} = numero de ronda (desde 1), {@code jugador} = quien empieza.
     * <li>{@link #ROBO}: {@code jugador} robo del mazo principal. {@code valor} = la carta (1 a 10), {@code total} = su total despues.
     * <li>{@link #CARTA}: {@code jugador} jugo una carta de mano. {@code carta}, {@code indice} = hueco de la mano (0 a 3),
     *     {@code valor} = lo que sumo (con signo), {@code total} = su total despues.
     * <li>{@link #TURNO_FIN}: {@code jugador} termino su turno sin plantarse. {@code total}.
     * <li>{@link #PLANTADO}: {@code jugador} se planto con {@code total}. {@code valor} = 1 si fue solo, al llegar a 20.
     * <li>{@link #PASADO}: {@code jugador} se paso con {@code total}.
     * <li>{@link #MESA_LLENA}: {@code jugador} lleno su mesa sin pasarse, con {@code total}.
     * <li>{@link #FIN_RONDA}: {@code jugador} = ganador o {@link #NADIE}, {@code valor} = motivo,
     *     {@code total} = rondas que lleva ganadas el ganador (0 en un empate).
     * <li>{@link #FIN_PARTIDA}: {@code jugador} = ganador, {@code valor} = {@link #MOTIVO_RONDAS} o {@link #MOTIVO_ABANDONO}.
     * </ul>
     */
    static final class Evento {
        static final int RONDA = 0;
        static final int ROBO = 1;
        static final int CARTA = 2;
        static final int TURNO_FIN = 3;
        static final int PLANTADO = 4;
        static final int PASADO = 5;
        static final int MESA_LLENA = 6;
        static final int FIN_RONDA = 7;
        static final int FIN_PARTIDA = 8;

        final int tipo;
        final int jugador;
        final int valor;
        final int total;
        final int indice;         // solo en CARTA; -1 en los demas
        final JuegoCarta carta;   // solo en CARTA; null en los demas

        Evento(int tipo, int jugador, int valor, int total, int indice, JuegoCarta carta) {
            this.tipo = tipo;
            this.jugador = jugador;
            this.valor = valor;
            this.total = total;
            this.indice = indice;
            this.carta = carta;
        }

        @Override public String toString() {
            String[] nombres = {"RONDA", "ROBO", "CARTA", "TURNO_FIN", "PLANTADO", "PASADO", "MESA_LLENA", "FIN_RONDA", "FIN_PARTIDA"};
            return nombres[tipo] + "(j" + jugador + " v" + valor + " t" + total + (carta != null ? " " + carta : "") + ")";
        }
    }

    /** Una accion del jugador de turno: jugar una carta de la mano, terminar el turno o plantarse. */
    static final class Jugada {
        static final int CARTA = 0;
        static final int TERMINAR = 1;
        static final int PLANTARSE = 2;

        static final Jugada TERMINAR_TURNO = new Jugada(TERMINAR, -1, true);
        static final Jugada PLANTARSE_YA = new Jugada(PLANTARSE, -1, true);

        final int tipo;
        final int indice;         // hueco de la mano (0 a 3); solo en CARTA
        final boolean positivo;   // signo elegido; solo cuenta si la carta es doble

        private Jugada(int tipo, int indice, boolean positivo) {
            this.tipo = tipo;
            this.indice = indice;
            this.positivo = positivo;
        }

        static Jugada carta(int indice, boolean positivo) { return new Jugada(CARTA, indice, positivo); }

        @Override public String toString() {
            return tipo == CARTA ? "CARTA(" + indice + (positivo ? " +" : " -") + ")" : tipo == TERMINAR ? "TERMINAR" : "PLANTARSE";
        }
    }

    // ------------------------------------------------------------------ estado

    private int nivel;                       // nivel del rival (JuegoRival.APRENDIZ...)
    private long semilla;                    // azar propio: cada uso saca un Random de aqui y la avanza
    private int fase = FASE_RONDA;
    private int ronda;                       // numero de la ronda en curso o recien acabada; 0 antes de la primera
    private int turno = HUMANO;
    private int empieza = HUMANO;            // quien empieza la ronda en curso; entre rondas, quien empezara la siguiente
    private boolean cartaJugada;             // el jugador de turno ya jugo su carta de mano en este turno
    private int ganadorRonda = NADIE;        // ganador de la ultima ronda acabada
    private int ganador = NADIE;             // ganador de la partida
    private boolean abandonada;
    private int ilegales;                    // jugadas ilegales que devolvio JuegoRival (se sustituyen por terminar turno); siempre 0 si no hay fallos

    private final int[] ganadas = new int[2];
    private final boolean[] plantado = new boolean[2];
    private final JuegoCarta[][] mano = new JuegoCarta[2][MANO];     // la mano repartida, en huecos fijos
    private final boolean[][] usada = new boolean[2][MANO];          // que huecos se han gastado ya
    private final int[][] mazo = new int[2][MAZO_PRINCIPAL];         // mazo principal de la ronda, en el orden en que saldra
    private final int[] robadas = new int[2];                        // cuantas se han robado de cada mazo en esta ronda
    private final int[][] mesaValor = new int[2][MESA_MAX];          // lo que suma cada carta de la mesa
    private final JuegoCarta[][] mesaCarta = new JuegoCarta[2][MESA_MAX];   // la carta de mano que es, o null si vino del mazo principal
    private final int[] enMesa = new int[2];
    private final int[] total = new int[2];

    private JuegoPartida() {}

    /** Partida nueva contra el rival de ese nivel, con su mazo lateral de fabrica ({@link JuegoRival#mazoLateral}). */
    static JuegoPartida nueva(int nivel, List<JuegoCarta> mazoHumano, Random azar) {
        return nueva(nivel, mazoHumano, JuegoRival.mazoLateral(nivel), azar);
    }

    /**
     * Partida nueva: reparte a cada uno {@link #MANO} cartas al azar de su mazo lateral (que deben ser exactamente
     * {@link #MAZO_LATERAL}) y queda a la espera del primer {@link #avanzar}, que empieza la ronda 1.
     */
    static JuegoPartida nueva(int nivel, List<JuegoCarta> mazoHumano, List<JuegoCarta> mazoRival, Random azar) {
        if (nivel < JuegoRival.APRENDIZ || nivel > JuegoRival.MAESTRO) throw new IllegalArgumentException("nivel " + nivel);
        if (mazoHumano == null || mazoHumano.size() != MAZO_LATERAL || mazoHumano.contains(null)
                || mazoRival == null || mazoRival.size() != MAZO_LATERAL || mazoRival.contains(null)) {
            throw new IllegalArgumentException("el mazo lateral son exactamente " + MAZO_LATERAL + " cartas");
        }
        JuegoPartida p = new JuegoPartida();
        p.nivel = nivel;
        p.repartirMano(HUMANO, mazoHumano, azar);
        p.repartirMano(RIVAL, mazoRival, azar);
        p.semilla = azar.nextLong();
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < MAZO_PRINCIPAL; i++) p.mazo[j][i] = i % 10 + 1;
        }
        return p;
    }

    private void repartirMano(int j, List<JuegoCarta> lateral, Random azar) {
        List<JuegoCarta> copia = new ArrayList<>(lateral);
        Collections.shuffle(copia, azar);
        for (int i = 0; i < MANO; i++) mano[j][i] = copia.get(i);
    }

    /** Un generador nuevo sacado del azar propio de la partida, que avanza con cada uso. */
    private Random azar() {
        Random r = new Random(semilla);
        semilla = semilla * 6364136223846793005L + 1442695040888963407L;
        return r;
    }

    // ------------------------------------------------------------------ lectura

    int nivel() { return nivel; }
    int fase() { return fase; }
    /** Numero de la ronda en curso o recien acabada (desde 1); 0 antes de empezar la primera. */
    int ronda() { return ronda; }
    /** De quien es el turno (solo tiene sentido en {@link #FASE_ROBAR} y {@link #FASE_DECIDIR}). */
    int turno() { return turno; }
    /** Quien empieza la ronda en curso; entre rondas, quien empezara la siguiente. */
    int empieza() { return empieza; }
    int rondasGanadas(int jugador) { return ganadas[jugador]; }
    int total(int jugador) { return total[jugador]; }
    boolean plantado(int jugador) { return plantado[jugador]; }
    /** Cartas que hay en la mesa de ese jugador (0 a {@link #MESA_MAX}). */
    int enMesa(int jugador) { return enMesa[jugador]; }
    /** Lo que suma la carta i de su mesa: 1 a 10 si vino del mazo principal, con signo si es de mano. */
    int valorMesa(int jugador, int i) { return mesaValor[jugador][i]; }
    /** La carta de mano que ocupa el hueco i de su mesa, o null si esa carta vino del mazo principal. */
    JuegoCarta cartaMesa(int jugador, int i) { return mesaCarta[jugador][i]; }
    /** La carta repartida en el hueco i de su mano (0 a 3), se haya gastado o no. */
    JuegoCarta mano(int jugador, int i) { return mano[jugador][i]; }
    /** Si la carta del hueco i de su mano ya se jugo en esta partida. */
    boolean usada(int jugador, int i) { return usada[jugador][i]; }
    /** Cartas de mano que le quedan sin gastar. */
    int enMano(int jugador) {
        int n = 0;
        for (int i = 0; i < MANO; i++) if (!usada[jugador][i]) n++;
        return n;
    }
    /** Si el jugador de turno ya jugo su carta de mano en este turno. */
    boolean cartaJugada() { return cartaJugada; }
    /** Ganador de la ultima ronda acabada ({@link #NADIE} si fue empate o aun no acabo ninguna). */
    int ganadorRonda() { return ganadorRonda; }
    /** Ganador de la partida, o {@link #NADIE} si sigue en juego. */
    int ganador() { return ganador; }
    boolean terminada() { return fase == FASE_FIN; }
    boolean abandonada() { return abandonada; }
    /** Si ahora le toca decidir al jugador; si no (y no ha terminado), el siguiente paso es {@link #avanzar}. */
    boolean esperaHumano() { return fase == FASE_DECIDIR && turno == HUMANO; }
    /** Jugadas ilegales que ha devuelto el rival en esta partida (cada una se cambio por terminar turno). Debe ser 0. */
    int jugadasIlegales() { return ilegales; }

    /** Si el jugador puede jugar ahora la carta del hueco i de su mano. */
    boolean puedeJugarCarta(int indice) {
        return esperaHumano() && cartaLibre(HUMANO, indice);
    }

    /** Si el jugador puede ahora terminar su turno o plantarse (las dos acciones van siempre juntas). */
    boolean puedeTerminar() { return esperaHumano(); }

    /**
     * Si al jugador le toca decidir y plantarse ahora seria darle la ronda al otro: va por debajo de lo que el otro
     * ya tiene en la mesa (siga jugando o este plantado). La mesa apaga "Plantarse" mientras tanto.
     */
    boolean plantarsePierde() {
        return esperaHumano() && total[HUMANO] <= OBJETIVO && total[HUMANO] < total[RIVAL];
    }

    /** El total que le quedaria al jugador de turno si jugara esa carta con ese signo. */
    int totalCon(int indice, boolean positivo) {
        return total[turno] + mano[turno][indice].efecto(positivo);
    }

    /** Las jugadas validas ahora para el jugador de turno (vacia si no esta en {@link #FASE_DECIDIR}). */
    List<Jugada> jugadasValidas() {
        List<Jugada> out = new ArrayList<>();
        if (fase != FASE_DECIDIR) return out;
        for (int i = 0; i < MANO; i++) {
            if (!cartaLibre(turno, i)) continue;
            out.add(Jugada.carta(i, true));
            if (mano[turno][i].eligeSigno()) out.add(Jugada.carta(i, false));
        }
        out.add(Jugada.TERMINAR_TURNO);
        out.add(Jugada.PLANTARSE_YA);
        return out;
    }

    /** Si esa jugada es valida ahora para el jugador de turno. */
    boolean valida(Jugada j) {
        if (j == null || fase != FASE_DECIDIR) return false;
        if (j.tipo == Jugada.CARTA) return cartaLibre(turno, j.indice);
        return j.tipo == Jugada.TERMINAR || j.tipo == Jugada.PLANTARSE;
    }

    private boolean cartaLibre(int j, int indice) {
        return fase == FASE_DECIDIR && turno == j && !cartaJugada && indice >= 0 && indice < MANO && !usada[j][indice];
    }

    /** Lo que ve el jugador {@code jugador} de la partida, para decidir (no incluye los mazos ni la mano del otro). */
    JuegoRival.Situacion situacion(int jugador) {
        int otro = 1 - jugador;
        JuegoRival.Situacion s = new JuegoRival.Situacion();
        s.total = total[jugador];
        s.enMesa = enMesa[jugador];
        s.totalOtro = total[otro];
        s.enMesaOtro = enMesa[otro];
        s.otroPlantado = plantado[otro];
        s.cartaJugada = cartaJugada;
        s.mano = mano[jugador].clone();
        s.usada = usada[jugador].clone();
        s.rondasMias = ganadas[jugador];
        s.rondasOtro = ganadas[otro];
        s.manoOtro = enMano(otro);
        return s;
    }

    // ------------------------------------------------------------------ acciones del jugador

    /** El jugador juega la carta del hueco {@code indice} de su mano; {@code positivo} elige el signo de una doble. */
    List<Evento> jugarCarta(int indice, boolean positivo) {
        return ejecutar(Jugada.carta(indice, positivo));
    }

    /** El jugador termina su turno sin plantarse (si esta pasado, pierde la ronda). */
    List<Evento> terminarTurno() {
        return ejecutar(Jugada.TERMINAR_TURNO);
    }

    /** El jugador se planta con su total (si esta pasado, pierde la ronda). */
    List<Evento> plantarse() {
        return ejecutar(Jugada.PLANTARSE_YA);
    }

    /**
     * Ejecuta una jugada del jugador humano. Si ahora no le toca decidir o la jugada no es valida (un toque doble,
     * una carta ya gastada) no pasa nada y devuelve la lista vacia.
     */
    List<Evento> ejecutar(Jugada j) {
        List<Evento> ev = new ArrayList<>();
        if (esperaHumano() && valida(j)) aplicar(j, ev);
        return ev;
    }

    /** El jugador deja la partida: la pierde. Sin efecto si ya habia terminado. */
    List<Evento> abandonar() {
        List<Evento> ev = new ArrayList<>();
        if (fase == FASE_FIN) return ev;
        fase = FASE_FIN;
        ganador = RIVAL;
        abandonada = true;
        ev.add(new Evento(Evento.FIN_PARTIDA, RIVAL, MOTIVO_ABANDONO, 0, -1, null));
        return ev;
    }

    // ------------------------------------------------------------------ pasos automaticos

    /**
     * Da el siguiente paso automatico y devuelve lo que paso: reparte la ronda ({@link #FASE_RONDA}), roba la carta
     * del jugador de turno ({@link #FASE_ROBAR}) o ejecuta UNA accion del rival ({@link #FASE_DECIDIR} en su turno).
     * Si le toca decidir al humano o la partida termino, no hace nada y devuelve la lista vacia.
     */
    List<Evento> avanzar() {
        List<Evento> ev = new ArrayList<>();
        if (fase == FASE_RONDA) {
            empezarRonda(ev);
        } else if (fase == FASE_ROBAR) {
            robar(ev);
        } else if (fase == FASE_DECIDIR && turno == RIVAL) {
            Jugada j = JuegoRival.decidir(nivel, situacion(RIVAL), azar());
            if (!valida(j)) {   // no debe pasar nunca; si pasa, la partida sigue con una jugada legal y queda apuntado
                ilegales++;
                j = Jugada.TERMINAR_TURNO;
            }
            aplicar(j, ev);
        }
        return ev;
    }

    private void empezarRonda(List<Evento> ev) {
        ronda++;
        Random r = azar();
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < MAZO_PRINCIPAL; i++) mazo[j][i] = i % 10 + 1;
            for (int i = MAZO_PRINCIPAL - 1; i > 0; i--) {   // barajado de Fisher-Yates
                int k = r.nextInt(i + 1);
                int t = mazo[j][i];
                mazo[j][i] = mazo[j][k];
                mazo[j][k] = t;
            }
            robadas[j] = 0;
            enMesa[j] = 0;
            total[j] = 0;
            plantado[j] = false;
            for (int i = 0; i < MESA_MAX; i++) {
                mesaValor[j][i] = 0;
                mesaCarta[j][i] = null;
            }
        }
        turno = empieza;
        cartaJugada = false;
        fase = FASE_ROBAR;
        ev.add(new Evento(Evento.RONDA, empieza, ronda, 0, -1, null));
    }

    private void robar(List<Evento> ev) {
        int j = turno;
        if (ganaAlPlantado(j)) {   // solo en una partida guardada con las reglas de antes: ya va por delante, no roba
            plantar(j, false, ev);
            return;
        }
        int v = mazo[j][robadas[j]++];
        cartaJugada = false;
        ponerEnMesa(j, v, null);
        ev.add(new Evento(Evento.ROBO, j, v, total[j], -1, null));
        fase = FASE_DECIDIR;
        trasCarta(j, ev);
    }

    private void ponerEnMesa(int j, int valor, JuegoCarta carta) {
        mesaValor[j][enMesa[j]] = valor;
        mesaCarta[j][enMesa[j]] = carta;
        enMesa[j]++;
        total[j] += valor;
    }

    /** Aplica una jugada ya validada del jugador de turno. */
    private void aplicar(Jugada jug, List<Evento> ev) {
        int j = turno;
        if (jug.tipo == Jugada.CARTA) {
            JuegoCarta c = mano[j][jug.indice];
            int efecto = c.efecto(jug.positivo);
            usada[j][jug.indice] = true;
            cartaJugada = true;
            ponerEnMesa(j, efecto, c);
            ev.add(new Evento(Evento.CARTA, j, efecto, total[j], jug.indice, c));
            trasCarta(j, ev);
        } else if (total[j] > OBJETIVO) {
            pasarse(j, ev);
        } else if (jug.tipo == Jugada.TERMINAR) {
            ev.add(new Evento(Evento.TURNO_FIN, j, 0, total[j], -1, null));
            if (!plantado[1 - j]) turno = 1 - j;   // con el otro plantado, repite turno
            cartaJugada = false;
            fase = FASE_ROBAR;
        } else {
            plantar(j, false, ev);
        }
    }

    /** Lo que se resuelve solo cuando llega una carta a la mesa del jugador j (robada o de mano). */
    private void trasCarta(int j, List<Evento> ev) {
        if (enMesa[j] >= MESA_MAX) {
            if (total[j] <= OBJETIVO) {
                ev.add(new Evento(Evento.MESA_LLENA, j, 0, total[j], -1, null));
                finRonda(j, MOTIVO_MESA, ev);
            } else {
                pasarse(j, ev);
            }
        } else if (total[j] == OBJETIVO) {
            plantar(j, true, ev);
        } else if (total[j] > OBJETIVO && !puedeSalvarse(j)) {
            pasarse(j, ev);
        } else if (ganaAlPlantado(j)) {
            plantar(j, false, ev);   // ya supera al plantado: otra carta solo podia quitarle la ronda
        }
        // en otro caso sigue en FASE_DECIDIR: le toca elegir
    }

    /** Si el jugador j, que sigue jugando, ya supera sin pasarse al otro, que esta plantado: la ronda es suya. */
    private boolean ganaAlPlantado(int j) {
        return plantado[1 - j] && !plantado[j] && total[j] <= OBJETIVO && total[j] > total[1 - j];
    }

    /** Si el jugador j, pasado de 20, aun tiene una carta que jugar en este turno que lo deje en 20 o menos. */
    private boolean puedeSalvarse(int j) {
        if (cartaJugada) return false;
        for (int i = 0; i < MANO; i++) {
            if (usada[j][i]) continue;
            JuegoCarta c = mano[j][i];
            if (total[j] + c.efecto(false) <= OBJETIVO) return true;   // el signo negativo es lo mejor que da una doble
        }
        return false;
    }

    private void pasarse(int j, List<Evento> ev) {
        ev.add(new Evento(Evento.PASADO, j, 0, total[j], -1, null));
        finRonda(1 - j, MOTIVO_PASARSE, ev);
    }

    private void plantar(int j, boolean solo, List<Evento> ev) {
        plantado[j] = true;
        ev.add(new Evento(Evento.PLANTADO, j, solo ? 1 : 0, total[j], -1, null));
        if (plantado[1 - j]) {
            if (total[j] == total[1 - j]) finRonda(NADIE, MOTIVO_EMPATE, ev);
            else finRonda(total[j] > total[1 - j] ? j : 1 - j, MOTIVO_TOTAL, ev);
        } else if (total[1 - j] > total[j] && total[1 - j] <= OBJETIVO) {
            finRonda(1 - j, MOTIVO_TOTAL, ev);   // se planto por debajo de lo que el otro ya tiene: el otro gana sin robar
        } else {
            turno = 1 - j;
            cartaJugada = false;
            fase = FASE_ROBAR;
        }
    }

    private void finRonda(int g, int motivo, List<Evento> ev) {
        cartaJugada = false;
        ganadorRonda = g;
        if (g != NADIE) ganadas[g]++;
        ev.add(new Evento(Evento.FIN_RONDA, g, motivo, g == NADIE ? 0 : ganadas[g], -1, null));
        empieza = g == NADIE ? 1 - empieza : 1 - g;   // empieza quien perdio; tras un empate, el que no empezo esta
        if (g != NADIE && ganadas[g] >= RONDAS_PARA_GANAR) {
            fase = FASE_FIN;
            ganador = g;
            ev.add(new Evento(Evento.FIN_PARTIDA, g, MOTIVO_RONDAS, 0, -1, null));
        } else {
            fase = FASE_RONDA;
        }
    }

    // ------------------------------------------------------------------ guardar y recuperar

    /** El estado completo en texto (JSON), para que la partida sobreviva a que el sistema cierre la app. */
    String guardar() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", VERSION);
            o.put("nivel", nivel);
            o.put("semilla", Long.toString(semilla));   // en texto: un long no cabe entero en un numero de JSON
            o.put("fase", fase);
            o.put("ronda", ronda);
            o.put("turno", turno);
            o.put("empieza", empieza);
            o.put("jugada", cartaJugada);
            o.put("ultima", ganadorRonda);
            o.put("ganador", ganador);
            o.put("abandono", abandonada);
            o.put("ilegales", ilegales);
            JSONArray js = new JSONArray();
            for (int j = 0; j < 2; j++) {
                JSONObject p = new JSONObject();
                p.put("ganadas", ganadas[j]);
                p.put("plantado", plantado[j]);
                List<JuegoCarta> m = new ArrayList<>();
                StringBuilder u = new StringBuilder();
                for (int i = 0; i < MANO; i++) {
                    m.add(mano[j][i]);
                    u.append(usada[j][i] ? '1' : '0');
                }
                p.put("mano", JuegoCarta.codigoLista(m));
                p.put("usada", u.toString());
                StringBuilder mz = new StringBuilder();
                for (int i = 0; i < MAZO_PRINCIPAL; i++) mz.append((char) ('0' + mazo[j][i] % 10));   // el 10 se guarda como 0
                p.put("mazo", mz.toString());
                JSONArray valores = new JSONArray();
                JSONArray cartas = new JSONArray();
                for (int i = 0; i < enMesa[j]; i++) {
                    valores.put(mesaValor[j][i]);
                    cartas.put(mesaCarta[j][i] == null ? "" : mesaCarta[j][i].codigo());
                }
                p.put("mesa", valores);
                p.put("origen", cartas);
                js.put(p);
            }
            o.put("jugadores", js);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);   // no puede pasar: todas las claves y valores son validos
        }
    }

    /**
     * La partida que guardo {@link #guardar}, o null si el texto no es una partida valida y coherente (vacio,
     * estropeado, de otra version, con cartas o totales imposibles): quien llama decide que hacer sin ella.
     */
    static JuegoPartida recuperar(String texto) {
        if (texto == null || texto.length() == 0) return null;
        try {
            JSONObject o = new JSONObject(texto);
            if (o.getInt("v") != VERSION) return null;
            JuegoPartida p = new JuegoPartida();
            p.nivel = o.getInt("nivel");
            p.semilla = Long.parseLong(o.getString("semilla"));
            p.fase = o.getInt("fase");
            p.ronda = o.getInt("ronda");
            p.turno = o.getInt("turno");
            p.empieza = o.getInt("empieza");
            p.cartaJugada = o.getBoolean("jugada");
            p.ganadorRonda = o.getInt("ultima");
            p.ganador = o.getInt("ganador");
            p.abandonada = o.getBoolean("abandono");
            p.ilegales = o.optInt("ilegales", 0);
            JSONArray js = o.getJSONArray("jugadores");
            if (js.length() != 2) return null;
            for (int j = 0; j < 2; j++) {
                if (!p.leerJugador(j, js.getJSONObject(j))) return null;
            }
            return p.coherente() ? p : null;
        } catch (JSONException e) {
            return null;
        } catch (RuntimeException e) {   // numeros mal escritos, indices fuera de rango...
            return null;
        }
    }

    private boolean leerJugador(int j, JSONObject o) throws JSONException {
        ganadas[j] = o.getInt("ganadas");
        plantado[j] = o.getBoolean("plantado");
        List<JuegoCarta> m = JuegoCarta.leerLista(o.getString("mano"));
        String u = o.getString("usada");
        if (m == null || m.size() != MANO || u.length() != MANO) return false;
        for (int i = 0; i < MANO; i++) {
            char c = u.charAt(i);
            if (c != '0' && c != '1') return false;
            mano[j][i] = m.get(i);
            usada[j][i] = c == '1';
        }
        String mz = o.getString("mazo");
        if (mz.length() != MAZO_PRINCIPAL) return false;
        int[] veces = new int[11];
        for (int i = 0; i < MAZO_PRINCIPAL; i++) {
            int d = mz.charAt(i) - '0';
            if (d < 0 || d > 9) return false;
            mazo[j][i] = d == 0 ? 10 : d;
            veces[mazo[j][i]]++;
        }
        for (int v = 1; v <= 10; v++) if (veces[v] != 4) return false;
        JSONArray valores = o.getJSONArray("mesa");
        JSONArray cartas = o.getJSONArray("origen");
        if (valores.length() > MESA_MAX || cartas.length() != valores.length()) return false;
        int deMano = 0;
        for (int i = 0; i < valores.length(); i++) {
            int v = valores.getInt(i);
            String cod = cartas.getString(i);
            if (cod.length() == 0) {
                // carta del mazo principal: tiene que ser justo la que tocaba robar
                if (robadas[j] >= MAZO_PRINCIPAL || mazo[j][robadas[j]] != v) return false;
                robadas[j]++;
            } else {
                JuegoCarta c = JuegoCarta.leer(cod);
                if (c == null || (v != c.efecto(true) && v != c.efecto(false))) return false;
                mesaCarta[j][i] = c;
                deMano++;
            }
            mesaValor[j][i] = v;
            total[j] += v;
        }
        enMesa[j] = valores.length();
        int gastadas = MANO - enMano(j);
        return deMano <= gastadas;
    }

    /** Comprobaciones de conjunto de un estado recien leido: nada que no pueda darse jugando. */
    private boolean coherente() {
        if (nivel < JuegoRival.APRENDIZ || nivel > JuegoRival.MAESTRO) return false;
        if (fase < FASE_RONDA || fase > FASE_FIN) return false;
        if (turno != HUMANO && turno != RIVAL) return false;
        if (empieza != HUMANO && empieza != RIVAL) return false;
        if (ronda < 0 || ilegales < 0) return false;
        if (ganadorRonda < NADIE || ganadorRonda > RIVAL || ganador < NADIE || ganador > RIVAL) return false;
        for (int j = 0; j < 2; j++) {
            if (ganadas[j] < 0 || ganadas[j] > RONDAS_PARA_GANAR) return false;
        }
        if (ganadas[HUMANO] == RONDAS_PARA_GANAR && ganadas[RIVAL] == RONDAS_PARA_GANAR) return false;
        if (fase == FASE_FIN) {
            if (ganador == NADIE) return false;
            if (abandonada ? ganador != RIVAL : ganadas[ganador] != RONDAS_PARA_GANAR) return false;
        } else {
            if (ganador != NADIE || abandonada) return false;
            if (ganadas[HUMANO] >= RONDAS_PARA_GANAR || ganadas[RIVAL] >= RONDAS_PARA_GANAR) return false;
        }
        if (fase == FASE_ROBAR || fase == FASE_DECIDIR) {
            if (ronda < 1 || plantado[turno] || enMesa[turno] >= MESA_MAX) return false;
            if (fase == FASE_DECIDIR && enMesa[turno] == 0) return false;
        }
        if (fase != FASE_DECIDIR && cartaJugada) return false;
        return true;
    }
}
