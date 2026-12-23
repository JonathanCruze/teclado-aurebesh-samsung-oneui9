package com.aurebesh.teclado;

import android.content.Context;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * El rival del juego de cartas: que hace en su turno segun su nivel, y con que mazo lateral juega cada nivel.
 *
 * <p>Hay tres niveles, que salen de la apuesta ({@link #nivelDeApuesta}): {@link #APRENDIZ} (5 y 10), con un mazo
 * solo de positivas y un juego de reglas sencillas; {@link #VETERANO} (25 y 50), con positivas y negativas y las
 * mismas reglas mas afinadas; y {@link #MAESTRO} (100), con dobles, que calcula cada decision.
 *
 * <p>{@link #decidir} devuelve UNA accion cada vez (jugar una carta, terminar el turno o plantarse) a partir de lo que
 * el rival ve de la mesa ({@link Situacion}): no conoce los mazos ni la mano del otro. La partida lo vuelve a llamar
 * tras cada carta jugada, asi que "jugar una carta y plantarse" son dos llamadas. Nunca devuelve una jugada ilegal.
 *
 * <p>Lo comun a los tres niveles: pasado de 20, se salva con la carta que mejor lo deja; no se planta nunca con un
 * total que ya pierde contra un plantado (sigue robando, y gasta carta si con ella lo supera); con el otro plantado
 * y por delante, se planta sin gastar nada (la partida ya lo hace sola); y con ocho cartas en la mesa juega una de
 * mano que no lo pase, porque la novena gana la ronda.
 *
 * <p>Plantarse con menos de lo que el otro ya tiene en la mesa, aunque el otro siga jugando, es darle la ronda (ver
 * {@link JuegoPartida}). El veterano y el maestro no lo hacen nunca: terminan el turno y dejan que el otro, que va
 * por delante, sea quien tenga que robar. El aprendiz si: se planta al llegar a su numero sin mirar la mesa de
 * enfrente, y esa es una de las maneras de ganarle.
 *
 * <p>La dificultad esta medida contra un jugador de referencia (se planta con 17 o mas, gasta carta para clavar 20,
 * para superar a un plantado o para salvarse) con el mazo de fabrica: gana alrededor del 59 % de las partidas al
 * aprendiz, del 49 % al veterano y del 39 % al maestro. Los mazos y los umbrales de abajo salen de ese ajuste; si se
 * tocan, hay que volver a medir (JuegoRivalTest lo comprueba con holgura).
 *
 * <p>Un detalle que explica jugadas del maestro que a primera vista chocan: terminar el turno obliga a robar en el
 * siguiente, y plantarse bajo contra alguien que aun tiene cartas de mano vale poco (con una carta lo superan). Por
 * eso el maestro a veces no se planta con 17 si el otro va lejos y conserva su mano, y si se planta cuando al otro
 * ya no le quedan cartas.
 */
final class JuegoRival {
    private JuegoRival() {}

    static final int APRENDIZ = 0;
    static final int VETERANO = 1;
    static final int MAESTRO = 2;

    private static final int OBJETIVO = JuegoPartida.OBJETIVO;
    private static final int MANO = JuegoPartida.MANO;

    // Mazos laterales de cada nivel. El del aprendiz es el mismo que el jugador tiene de fabrica.
    private static final String MAZO_APRENDIZ = "p1,p1,p2,p2,p3,p3,p4,p4,p5,p6";
    private static final String MAZO_VETERANO = "p1,p1,p2,p2,p3,p3,p4,p4,n2,n3";
    private static final String MAZO_MAESTRO = "d2,d3,d4,p1,p2,p3,p4,p5,p6,n3";

    /** Nivel del rival para una apuesta: 5 y 10 aprendiz, 25 y 50 veterano, 100 maestro. */
    static int nivelDeApuesta(int apuesta) {
        return apuesta >= 100 ? MAESTRO : apuesta >= 25 ? VETERANO : APRENDIZ;
    }

    /** Como se llama el rival en la mesa y en el vestibulo: "Oponente", sea cual sea su nivel. */
    static String nombre(Context c) {
        return c.getString(R.string.juego_oponente);
    }

    /** El mazo lateral (diez cartas) con el que juega el rival de ese nivel. */
    static List<JuegoCarta> mazoLateral(int nivel) {
        return JuegoCarta.leerLista(nivel == MAESTRO ? MAZO_MAESTRO : nivel == VETERANO ? MAZO_VETERANO : MAZO_APRENDIZ);
    }

    /**
     * Lo que ve de la partida el jugador que decide: su mesa y su mano, y del otro solo lo que esta a la vista.
     * {@link JuegoPartida#situacion} da la de una partida en curso; las pruebas la rellenan a mano.
     */
    static final class Situacion {
        int total;             // mi total
        int enMesa;            // cartas en mi mesa
        int totalOtro;
        int enMesaOtro;
        boolean otroPlantado;
        boolean cartaJugada;   // ya jugue mi carta de mano en este turno
        JuegoCarta[] mano = new JuegoCarta[MANO];   // mi mano, en sus huecos
        boolean[] usada = new boolean[MANO];        // que huecos estan gastados
        int rondasMias;
        int rondasOtro;
        int manoOtro;          // cartas de mano que le quedan al otro (se ven boca abajo)

        /** Si puedo jugar ahora la carta del hueco i. */
        boolean libre(int i) {
            return !cartaJugada && i >= 0 && i < MANO && mano[i] != null && !usada[i];
        }
    }

    /**
     * La accion del rival de ese nivel en esa situacion. {@code azar} solo da algo de variedad al aprendiz (a veces
     * se planta un punto antes o despues); el veterano y el maestro deciden siempre igual ante lo mismo.
     */
    static JuegoPartida.Jugada decidir(int nivel, Situacion s, Random azar) {
        int t = s.total;
        if (t == OBJETIVO) return JuegoPartida.Jugada.PLANTARSE_YA;   // (la partida lo hace sola; por si preguntan)
        if (t < OBJETIVO && s.otroPlantado && t > s.totalOtro) return JuegoPartida.Jugada.PLANTARSE_YA;   // ya gana: nada que arriesgar
        if (t < OBJETIVO && s.enMesa == JuegoPartida.MESA_MAX - 1) {
            JuegoPartida.Jugada novena = cartaBarata(s, Integer.MIN_VALUE, OBJETIVO);   // la novena carta sin pasarse gana la ronda
            if (novena != null) return novena;
        }
        if (nivel == MAESTRO) return calculada(s);
        return porReglas(s, nivel == VETERANO, azar);
    }

    // ------------------------------------------------------------------ aprendiz y veterano: reglas

    /** Total con el que el aprendiz se planta mientras el otro sigue jugando (una de cada cuatro veces, uno menos; otra, uno mas). */
    private static final int PLANTA_APRENDIZ = 16;
    /** Total con el que el veterano se planta mientras el otro sigue jugando. */
    private static final int PLANTA_VETERANO = 17;
    /** Total desde el que el veterano, sin llegar al de plantarse, gasta una carta que lo deje en 19. */
    private static final int CERCA_DESDE = 14;

    private static JuegoPartida.Jugada porReglas(Situacion s, boolean veterano, Random azar) {
        int t = s.total;
        int o = s.totalOtro;
        if (t > OBJETIVO) {
            JuegoPartida.Jugada salva = salvacion(s);
            return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        double riesgo = Math.max(0, t - 10) / 10.0;   // probabilidad de pasarse con la siguiente carta
        if (s.otroPlantado) {
            // (por delante de el ya se planto en decidir)
            boolean roboGratis = veterano && t <= 10;   // sin riesgo, el veterano roba antes de gastar carta
            if (!roboGratis) {
                JuegoPartida.Jugada gana = cartaBarata(s, o + 1, OBJETIVO);
                if (gana != null) return gana;
            }
            if (t == o) return riesgo >= 0.5 ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
            // por detras de un plantado: plantarse es perder seguro, asi que roba
            if (veterano) {
                double gana = Math.max(0, Math.min(OBJETIVO, t + 10) - Math.max(o, t)) / 10.0;   // cartas que lo ponen por delante
                if (riesgo - gana >= 0.3) {   // robar es mal negocio: si puede, se conforma con empatar
                    JuegoPartida.Jugada empata = cartaBarata(s, o, o);
                    if (empata != null) return empata;
                }
            }
            return JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        // el otro sigue jugando
        if (!veterano || t > 10) {
            JuegoPartida.Jugada veinte = cartaBarata(s, OBJETIVO, OBJETIVO);
            if (veinte != null) return veinte;
        }
        int umbral;
        if (veterano) {
            umbral = PLANTA_VETERANO;
            if (t >= CERCA_DESDE && t < umbral) {
                // zona mala: plantarse es poco y robar es jugarsela; con una carta que lo deje en 19 se queda ahi
                JuegoPartida.Jugada cerca = cartaBarata(s, OBJETIVO - 1, OBJETIVO - 1);
                if (cerca != null) return cerca;
            }
        } else {
            umbral = PLANTA_APRENDIZ;
            int duda = azar.nextInt(4);
            if (duda == 0) umbral--;
            else if (duda == 1) umbral++;
        }
        if (veterano && t < o) return JuegoPartida.Jugada.TERMINAR_TURNO;   // plantarse por debajo seria darle la ronda
        return t >= umbral ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
    }

    /**
     * La carta de mano de menos valor que deja el total entre {@code min} y {@code max}: una sencilla antes que una
     * doble y, dentro de eso, la de numero mas bajo. null si no hay ninguna o ya se jugo carta en este turno.
     */
    private static JuegoPartida.Jugada cartaBarata(Situacion s, int min, int max) {
        JuegoPartida.Jugada mejor = null;
        int mejorNota = Integer.MAX_VALUE;
        for (int i = 0; i < MANO; i++) {
            if (!s.libre(i)) continue;
            JuegoCarta c = s.mano[i];
            for (int signo = 0; signo < 2; signo++) {
                if (signo == 1 && !c.eligeSigno()) break;
                int r = s.total + c.efecto(signo == 0);
                if (r < min || r > max) continue;
                int nota = (c.eligeSigno() ? 100 : 0) + c.valor;
                if (nota < mejorNota) {
                    mejorNota = nota;
                    mejor = JuegoPartida.Jugada.carta(i, signo == 0);
                }
            }
        }
        return mejor;
    }

    /**
     * Pasado de 20: la carta que lo devuelve a 20 o menos y mejor lo deja. Contra un plantado, primero las que lo
     * superan y despues las que lo empatan; en lo demas, la que queda mas cerca de 20 (a igualdad, una sencilla
     * antes que una doble). null si ninguna lo salva.
     */
    private static JuegoPartida.Jugada salvacion(Situacion s) {
        JuegoPartida.Jugada mejor = null;
        int mejorNota = Integer.MIN_VALUE;
        for (int i = 0; i < MANO; i++) {
            if (!s.libre(i)) continue;
            JuegoCarta c = s.mano[i];
            if (c.tipo == JuegoCarta.POSITIVA) continue;
            int r = s.total + c.efecto(false);
            if (r > OBJETIVO) continue;
            int nota = r * 10 - (c.eligeSigno() ? 1 : 0);
            if (s.otroPlantado) nota += r > s.totalOtro ? 2000 : r == s.totalOtro ? 1000 : 0;
            if (nota > mejorNota) {
                mejorNota = nota;
                mejor = JuegoPartida.Jugada.carta(i, false);
            }
        }
        return mejor;
    }

    // ------------------------------------------------------------------ maestro: decision calculada

    /*
     * El maestro valora cada accion posible con el resultado esperado de la ronda (+1 ganarla, -1 perderla, 0
     * empatarla) y elige la mejor. Para eso supone que las cartas del mazo principal salen de 1 a 10 con la misma
     * probabilidad y que el otro juega bien; de la mano del otro solo sabe cuantas cartas le quedan, y le supone
     * positivas de +1 a +6 al azar (las que cualquiera tiene de fabrica). Ese juego simplificado esta resuelto
     * entero en unas tablas que se calculan una vez. Sobre ellas explora sus propios turnos contando con su mano
     * de verdad: gastar una carta cuesta COSTE_CARTA, para no tirarlas por una mejora pequena.
     */

    /** Lo que el maestro descuenta por gastar una carta de mano, en la escala de ganar (+1) o perder (-1) la ronda. */
    private static final float COSTE_CARTA = 0.4f;
    /** Cartas de mano que como mucho se le suponen al otro cuando el maestro valora plantarse. */
    private static final int SUPUESTAS = 2;
    /** Cartas de mano que se suponen a los dos al calcular cuando se plantaria el otro. */
    private static final int SUPUESTAS_AMBOS = 1;

    // Indices de total: de 0 a 20.
    private static final float[][][] SOLO = new float[MANO + 1][21][21];   // SOLO[n][y][x]: voy a robar con y y n cartas de mano; el otro, plantado con x
    private static final boolean[][] SE_PLANTA = new boolean[21][21];     // SE_PLANTA[x][y]: decido con x y el otro sigue con y: plantarse es lo mejor

    static {
        for (int n = 0; n <= MANO; n++) {
            float[][] decidoSolo = new float[21][21];   // decido con y contra un plantado con x
            for (int y = 19; y >= 0; y--) {
                for (int x = 0; x <= 20; x++) {
                    float suma = 0;
                    for (int d = 1; d <= 10; d++) {
                        int m = y + d;
                        suma += m > 20 ? -1 : m == 20 ? signo(20 - x) : decidoSolo[m][x];
                    }
                    SOLO[n][y][x] = y > x ? 1 : suma / 10;   // por delante de un plantado no se roba: la ronda ya es suya
                    if (y > x) {
                        decidoSolo[y][x] = 1;
                    } else {
                        // con una carta de mano que lo ponga por delante sin pasarse, gana ya
                        int sirven = 0;
                        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) if (y + v > x && y + v <= 20) sirven++;
                        float sinCarta = (float) Math.pow(1 - sirven / 6.0, n);
                        decidoSolo[y][x] = (1 - sinCarta) + sinCarta * Math.max(signo(y - x), SOLO[n][y][x]);
                    }
                }
            }
        }
        float[][] solo = SOLO[SUPUESTAS_AMBOS];
        float[][] trasEl = new float[21][21];       // trasEl[y][x]: voy a robar con y; el otro, con x, jugara despues
        float[][] decido = new float[21][21];       // decido con x y el otro sigue con y
        for (int suma = 38; suma >= 0; suma--) {    // de los totales altos a los bajos: cada casilla solo mira sumas mayores
            for (int x = Math.max(0, suma - 19); x <= 19 && x <= suma; x++) {
                int y = suma - x;
                float acum = 0;
                for (int d = 1; d <= 10; d++) {
                    int m = y + d;
                    acum += m > 20 ? -1 : m == 20 ? -solo[x][20] : decido[m][x];
                }
                trasEl[y][x] = acum / 10;
                float plantarse = -solo[y][x];
                float seguir = -trasEl[y][x];
                SE_PLANTA[x][y] = plantarse >= seguir;
                decido[x][y] = Math.max(plantarse, seguir);
            }
        }
    }

    private static int signo(int n) { return n > 0 ? 1 : n < 0 ? -1 : 0; }

    private static final int T_N = 31;   // mi total al decidir: 0 a 30
    private static final int O_N = 21;   // total del otro: 0 a 20

    /** Valores ya calculados para una mano, un coste de carta y unas cartas supuestas al otro; sirven mientras no cambien. */
    private static final class Plan {
        final JuegoCarta[] mano;
        final float coste;
        final int supuestas;
        final float[] decision = new float[T_N * O_N * 2 * 16 * 2];   // NaN = sin calcular
        final float[] seguir = new float[T_N * O_N * 2 * 16];

        Plan(JuegoCarta[] mano, float coste, int supuestas) {
            this.mano = mano.clone();
            this.coste = coste;
            this.supuestas = supuestas;
            Arrays.fill(decision, Float.NaN);
            Arrays.fill(seguir, Float.NaN);
        }

        boolean sirve(JuegoCarta[] m, float c, int sup) {
            return c == coste && sup == supuestas && Arrays.equals(m, mano);
        }

        /** Valor de plantarme con t. */
        float plantarse(int t, int o, boolean otroPlantado) {
            if (otroPlantado) return signo(t - o);
            return -SOLO[supuestas][o][t];
        }

        /**
         * Valor de mi mejor accion al decidir con t. {@code mascara}: huecos de la mano sin gastar;
         * {@code jugada}: ya gaste la carta de este turno.
         */
        float decision(int t, int o, boolean otroPlantado, int mascara, boolean jugada) {
            if (t == OBJETIVO) return plantarse(t, o, otroPlantado);
            if (t >= T_N) return -1;
            int k = (((t * O_N + o) * 2 + (otroPlantado ? 1 : 0)) * 16 + mascara) * 2 + (jugada ? 1 : 0);
            float v = decision[k];
            if (v == v) return v;
            v = t > OBJETIVO ? -1 : Math.max(plantarse(t, o, otroPlantado), seguir(t, o, otroPlantado, mascara));
            if (!jugada) {
                for (int i = 0; i < MANO; i++) {
                    if ((mascara & (1 << i)) == 0) continue;
                    JuegoCarta c = mano[i];
                    for (int sg = 0; sg < 2; sg++) {
                        if (sg == 1 && !c.eligeSigno()) break;
                        int e = c.efecto(sg == 0);
                        if ((t > OBJETIVO) != (e < 0)) continue;   // restar solo sirve pasado; sumar, solo sin pasarse
                        int n = t + e;
                        if (n > OBJETIVO || n < 0) continue;
                        v = Math.max(v, decision(n, o, otroPlantado, mascara & ~(1 << i), true) - coste);
                    }
                }
            }
            decision[k] = v;
            return v;
        }

        /** Valor de terminar el turno con t (menos de 20) y seguir jugando. */
        float seguir(int t, int o, boolean otroPlantado, int mascara) {
            int k = ((t * O_N + o) * 2 + (otroPlantado ? 1 : 0)) * 16 + mascara;
            float v = seguir[k];
            if (v == v) return v;
            float suma = 0;
            if (otroPlantado) {
                for (int d = 1; d <= 10; d++) suma += decision(t + d, o, true, mascara, false);
            } else {
                for (int d2 = 1; d2 <= 10; d2++) {   // antes de mi siguiente carta juega el otro
                    int n = o + d2;
                    if (n > OBJETIVO) {
                        suma += 1;
                    } else if (n == OBJETIVO || (n >= t && SE_PLANTA[n][Math.min(t, 19)])) {   // por debajo de mi no se planta: me daria la ronda
                        suma += seguir(t, n, true, mascara);
                    } else {
                        float mio = 0;
                        for (int d = 1; d <= 10; d++) mio += decision(t + d, n, false, mascara, false);
                        suma += mio / 10;
                    }
                }
            }
            v = suma / 10;
            seguir[k] = v;
            return v;
        }
    }

    private static Plan plan;   // el ultimo usado: una partida entera tira del mismo casi siempre

    private static synchronized JuegoPartida.Jugada calculada(Situacion s) {
        // en la ronda que decide la partida guardar cartas no sirve de nada; cuando solo decide para uno, sirve a medias
        boolean ultimaMia = s.rondasMias >= JuegoPartida.RONDAS_PARA_GANAR - 1;
        boolean ultimaOtro = s.rondasOtro >= JuegoPartida.RONDAS_PARA_GANAR - 1;
        float coste = ultimaMia && ultimaOtro ? 0 : ultimaMia || ultimaOtro ? COSTE_CARTA / 2 : COSTE_CARTA;
        int supuestas = Math.max(0, Math.min(s.manoOtro, SUPUESTAS));
        if (plan == null || !plan.sirve(s.mano, coste, supuestas)) plan = new Plan(s.mano, coste, supuestas);
        Plan p = plan;

        int t = Math.max(0, Math.min(s.total, T_N - 1));
        int o = Math.max(0, Math.min(s.totalOtro, OBJETIVO));
        int mascara = 0;
        for (int i = 0; i < MANO; i++) if (s.mano[i] != null && !s.usada[i]) mascara |= 1 << i;

        JuegoPartida.Jugada mejor;
        float mejorValor;
        if (t > OBJETIVO) {
            mejor = JuegoPartida.Jugada.TERMINAR_TURNO;
            mejorValor = -2;   // pasado: cualquier carta que lo salve es mejor que no hacer nada
        } else {
            float plantarse = p.plantarse(t, o, s.otroPlantado);
            float seguir = p.seguir(t, o, s.otroPlantado, mascara);
            boolean pierdeSeguro = t < o;   // plantarse por debajo del otro, plantado o no, es darle la ronda
            if (!pierdeSeguro && plantarse >= seguir - 1e-4f) {
                mejor = JuegoPartida.Jugada.PLANTARSE_YA;
                mejorValor = plantarse;
            } else {
                mejor = JuegoPartida.Jugada.TERMINAR_TURNO;
                mejorValor = seguir;
            }
        }
        if (!s.cartaJugada) {
            for (int doble = 0; doble < 2; doble++) {   // primero las sencillas: a igual valor se gastan antes que una doble
                for (int i = 0; i < MANO; i++) {
                    if ((mascara & (1 << i)) == 0) continue;
                    JuegoCarta c = s.mano[i];
                    if (c.eligeSigno() != (doble == 1)) continue;
                    for (int sg = 0; sg < 2; sg++) {
                        if (sg == 1 && !c.eligeSigno()) break;
                        int e = c.efecto(sg == 0);
                        if ((t > OBJETIVO) != (e < 0)) continue;
                        int n = t + e;
                        if (n > OBJETIVO || n < 0) continue;
                        float v = p.decision(n, o, s.otroPlantado, mascara & ~(1 << i), true) - p.coste;
                        if (v > mejorValor + 1e-4f) {
                            mejorValor = v;
                            mejor = JuegoPartida.Jugada.carta(i, sg == 0);
                        }
                    }
                }
            }
        }
        return mejor;
    }
}
