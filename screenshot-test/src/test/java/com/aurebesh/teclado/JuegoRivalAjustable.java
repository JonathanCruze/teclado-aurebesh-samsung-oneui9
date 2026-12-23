package com.aurebesh.teclado;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Copia de trabajo del rival del juego de cartas con sus numeros a la vista (no es una clase de pruebas ni la usa el
 * juego): la misma logica que {@link JuegoRival}, linea por linea, pero con los umbrales, las reglas de gasto de cartas
 * y el mazo lateral en un {@link Ajuste} en vez de en constantes. Sirve para medir que pasaria si se tocaran esos
 * numeros sin tocar el rival de verdad.
 *
 * <p>Con los ajustes {@link #deFabrica} decide EXACTAMENTE igual que {@link JuegoRival} (JuegoAzarTest lo comprueba
 * partida a partida); si alguien cambia el rival del juego, esa prueba avisa de que esta copia se ha quedado atras.
 */
final class JuegoRivalAjustable implements JuegoAzarArnes.Cerebro {

    /** Los numeros de un nivel del rival. Los que no son de su forma de decidir (reglas o calculada) no cuentan. */
    static final class Ajuste implements Cloneable {
        String nombre = "";
        /** Mazo lateral: diez codigos de carta. */
        String mazo;
        /** true = decision calculada (el maestro); false = por reglas (aprendiz y veterano). */
        boolean calculado;

        // ---- por reglas
        /** Las reglas afinadas del veterano (robo gratis con 10 o menos, empatar cuando robar es mal negocio, zona mala). */
        boolean afinado;
        /** Total con el que se planta mientras el otro sigue jugando. */
        int planta;
        /** De cada cuatro veces, cuantas se planta un punto antes y cuantas un punto despues (el aprendiz: 1 y 1). */
        int dudaMenos, dudaMas;
        /** Desde que total, sin llegar al de plantarse, gasta una carta que lo deje en 19 (solo afinado); 99 = nunca. */
        int cercaDesde = 99;
        /** Gasta una carta para clavar 20 mientras el otro sigue jugando. */
        boolean clava = true;
        /** Contra un plantado, gasta la carta que lo supera en vez de seguir robando. */
        boolean supera = true;
        /** Contra un plantado, con este total o menos roba antes de gastar carta (el veterano: 10, donde robar no arriesga; -1 = nunca). */
        int roboGratisHasta = -1;

        // ---- calculada
        /** Lo que descuenta por gastar una carta de mano. */
        float coste;
        /** Cartas de mano que como mucho supone al otro al valorar plantarse. */
        int supuestas;
        /** Cartas de mano que supone a los dos al calcular cuando se plantaria el otro. */
        int supuestasAmbos;
        /** Lo que le sobra a "seguir" para preferirlo a plantarse (0 = el del juego; mas alto = se planta antes). */
        float prudencia;

        Ajuste copia() {
            try {
                return (Ajuste) clone();
            } catch (CloneNotSupportedException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public String toString() {
            if (calculado) {
                return nombre + " [mazo " + mazo + "; coste de carta " + coste + "; supuestas " + supuestas + "/" + supuestasAmbos
                        + (prudencia != 0 ? "; prudencia " + prudencia : "") + "]";
            }
            return nombre + " [mazo " + mazo + "; se planta con " + planta
                    + (dudaMenos + dudaMas > 0 ? " (duda -" + dudaMenos + "/+" + dudaMas + " de 4)" : "")
                    + (afinado ? "; afinado" + (cercaDesde < 99 ? ", a 19 desde " + cercaDesde : ", sin zona mala") : "")
                    + (roboGratisHasta >= 0 ? "; contra un plantado roba antes de gastar carta hasta " + roboGratisHasta : "")
                    + (clava ? "" : "; no clava 20 con carta") + (supera ? "" : "; no supera con carta") + "]";
        }
    }

    /** Los ajustes con los que el rival del juego juega hoy ese nivel. */
    static Ajuste deFabrica(int nivel) {
        Ajuste a = new Ajuste();
        a.mazo = JuegoCarta.codigoLista(JuegoRival.mazoLateral(nivel));
        if (nivel == JuegoRival.MAESTRO) {
            a.nombre = "maestro";
            a.calculado = true;
            a.coste = 0.4f;
            a.supuestas = 2;
            a.supuestasAmbos = 1;
        } else if (nivel == JuegoRival.VETERANO) {
            a.nombre = "veterano";
            a.afinado = true;
            a.planta = 17;
            a.cercaDesde = 14;
            a.roboGratisHasta = 10;
        } else {
            a.nombre = "aprendiz";
            a.planta = 16;
            a.dudaMenos = 1;
            a.dudaMas = 1;
        }
        return a;
    }

    private static final int OBJETIVO = JuegoPartida.OBJETIVO;
    private static final int MANO = JuegoPartida.MANO;

    final Ajuste a;

    JuegoRivalAjustable(Ajuste ajuste) {
        a = ajuste.copia();
        if (a.calculado) tablas();
    }

    List<JuegoCarta> mazoLateral() { return JuegoCarta.leerLista(a.mazo); }

    @Override public String nombre() { return a.nombre; }

    @Override
    public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
        int t = s.total;
        if (t == OBJETIVO) return JuegoPartida.Jugada.PLANTARSE_YA;
        if (t < OBJETIVO && s.otroPlantado && t > s.totalOtro) return JuegoPartida.Jugada.PLANTARSE_YA;
        if (t < OBJETIVO && s.enMesa == JuegoPartida.MESA_MAX - 1) {
            JuegoPartida.Jugada novena = cartaBarata(s, Integer.MIN_VALUE, OBJETIVO);
            if (novena != null) return novena;
        }
        if (a.calculado) return calculada(s);
        return porReglas(s, azar);
    }

    // ------------------------------------------------------------------ por reglas

    private JuegoPartida.Jugada porReglas(JuegoRival.Situacion s, Random azar) {
        boolean veterano = a.afinado;
        int t = s.total;
        int o = s.totalOtro;
        if (t > OBJETIVO) {
            JuegoPartida.Jugada salva = salvacion(s);
            return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        double riesgo = Math.max(0, t - 10) / 10.0;
        if (s.otroPlantado) {
            boolean roboGratis = t <= a.roboGratisHasta;
            if (!roboGratis && a.supera) {
                JuegoPartida.Jugada gana = cartaBarata(s, o + 1, OBJETIVO);
                if (gana != null) return gana;
            }
            if (t == o) return riesgo >= 0.5 ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
            if (veterano) {
                double gana = Math.max(0, Math.min(OBJETIVO, t + 10) - Math.max(o, t)) / 10.0;
                if (riesgo - gana >= 0.3) {
                    JuegoPartida.Jugada empata = cartaBarata(s, o, o);
                    if (empata != null) return empata;
                }
            }
            return JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        if (a.clava && (!veterano || t > 10)) {
            JuegoPartida.Jugada veinte = cartaBarata(s, OBJETIVO, OBJETIVO);
            if (veinte != null) return veinte;
        }
        int umbral = a.planta;
        if (veterano && t >= a.cercaDesde && t < umbral) {
            JuegoPartida.Jugada cerca = cartaBarata(s, OBJETIVO - 1, OBJETIVO - 1);
            if (cerca != null) return cerca;
        }
        if (a.dudaMenos + a.dudaMas > 0) {
            int duda = azar.nextInt(4);
            if (duda < a.dudaMenos) umbral--;
            else if (duda < a.dudaMenos + a.dudaMas) umbral++;
        }
        return t >= umbral ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
    }

    private static JuegoPartida.Jugada cartaBarata(JuegoRival.Situacion s, int min, int max) {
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

    private static JuegoPartida.Jugada salvacion(JuegoRival.Situacion s) {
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

    // ------------------------------------------------------------------ calculada

    private final float[][][] solo = new float[MANO + 1][21][21];
    private final boolean[][] sePlanta = new boolean[21][21];

    private void tablas() {
        for (int n = 0; n <= MANO; n++) {
            float[][] decidoSolo = new float[21][21];
            for (int y = 19; y >= 0; y--) {
                for (int x = 0; x <= 20; x++) {
                    float suma = 0;
                    for (int d = 1; d <= 10; d++) {
                        int m = y + d;
                        suma += m > 20 ? -1 : m == 20 ? signo(20 - x) : decidoSolo[m][x];
                    }
                    solo[n][y][x] = suma / 10;
                    if (y > x) {
                        decidoSolo[y][x] = 1;
                    } else {
                        int sirven = 0;
                        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) if (y + v > x && y + v <= 20) sirven++;
                        float sinCarta = (float) Math.pow(1 - sirven / 6.0, n);
                        decidoSolo[y][x] = (1 - sinCarta) + sinCarta * Math.max(signo(y - x), solo[n][y][x]);
                    }
                }
            }
        }
        float[][] s1 = solo[a.supuestasAmbos];
        float[][] trasEl = new float[21][21];
        float[][] decido = new float[21][21];
        for (int suma = 38; suma >= 0; suma--) {
            for (int x = Math.max(0, suma - 19); x <= 19 && x <= suma; x++) {
                int y = suma - x;
                float acum = 0;
                for (int d = 1; d <= 10; d++) {
                    int m = y + d;
                    acum += m > 20 ? -1 : m == 20 ? -s1[x][20] : decido[m][x];
                }
                trasEl[y][x] = acum / 10;
                float plantarse = -s1[y][x];
                float seguir = -trasEl[y][x];
                sePlanta[x][y] = plantarse >= seguir;
                decido[x][y] = Math.max(plantarse, seguir);
            }
        }
    }

    private static int signo(int n) { return n > 0 ? 1 : n < 0 ? -1 : 0; }

    private static final int T_N = 31;
    private static final int O_N = 21;

    private final class Plan {
        final JuegoCarta[] mano;
        final float coste;
        final int supuestas;
        final float[] decision = new float[T_N * O_N * 2 * 16 * 2];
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

        float plantarse(int t, int o, boolean otroPlantado) {
            if (otroPlantado) return signo(t - o);
            return -solo[supuestas][o][t];
        }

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
                        if ((t > OBJETIVO) != (e < 0)) continue;
                        int n = t + e;
                        if (n > OBJETIVO || n < 0) continue;
                        v = Math.max(v, decision(n, o, otroPlantado, mascara & ~(1 << i), true) - coste);
                    }
                }
            }
            decision[k] = v;
            return v;
        }

        float seguir(int t, int o, boolean otroPlantado, int mascara) {
            int k = ((t * O_N + o) * 2 + (otroPlantado ? 1 : 0)) * 16 + mascara;
            float v = seguir[k];
            if (v == v) return v;
            float suma = 0;
            if (otroPlantado) {
                for (int d = 1; d <= 10; d++) suma += decision(t + d, o, true, mascara, false);
            } else {
                for (int d2 = 1; d2 <= 10; d2++) {
                    int n = o + d2;
                    if (n > OBJETIVO) {
                        suma += 1;
                    } else if (n == OBJETIVO || sePlanta[n][Math.min(t, 19)]) {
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

    private Plan plan;

    private synchronized JuegoPartida.Jugada calculada(JuegoRival.Situacion s) {
        boolean ultimaMia = s.rondasMias >= JuegoPartida.RONDAS_PARA_GANAR - 1;
        boolean ultimaOtro = s.rondasOtro >= JuegoPartida.RONDAS_PARA_GANAR - 1;
        float coste = ultimaMia && ultimaOtro ? 0 : ultimaMia || ultimaOtro ? a.coste / 2 : a.coste;
        int supuestas = Math.max(0, Math.min(s.manoOtro, a.supuestas));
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
            mejorValor = -2;
        } else {
            float plantarse = p.plantarse(t, o, s.otroPlantado);
            float seguir = p.seguir(t, o, s.otroPlantado, mascara);
            boolean pierdeSeguro = s.otroPlantado && t < o;
            if (!pierdeSeguro && plantarse >= seguir - 1e-4f - a.prudencia) {
                mejor = JuegoPartida.Jugada.PLANTARSE_YA;
                mejorValor = plantarse;
            } else {
                mejor = JuegoPartida.Jugada.TERMINAR_TURNO;
                mejorValor = seguir;
            }
        }
        if (!s.cartaJugada) {
            for (int doble = 0; doble < 2; doble++) {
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
