package com.aurebesh.teclado;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static com.aurebesh.teclado.JuegoAzarArnes.H;
import static com.aurebesh.teclado.JuegoAzarArnes.NIVELES;
import static com.aurebesh.teclado.JuegoAzarArnes.NOMBRES;
import static com.aurebesh.teclado.JuegoAzarArnes.R;

/**
 * Arnes de medida de la auditoria del azar y de la dificultad del juego de cartas (no es una prueba: su nombre no acaba en
 * Test y la suite no lo ejecuta; lo que se vigila siempre esta en JuegoAzarTest). Juega decenas de miles de partidas
 * del motor de verdad y escribe las tablas en Markdown.
 *
 * <p>Uso, desde screenshot-test:
 * <pre>
 *   mvn -q -o test -Dtest=JuegoAzarMedidas -Dazar.out=/ruta/tablas.md [-Dazar.partes=robos,manos,...] [-Dazar.n=10000]
 * </pre>
 * Partes: {@code robos} (reparto e independencia de los robos, pasarse desde cada total), {@code barajado} (cada
 * puesto del mazo y la cadena de semillas), {@code manos} (el reparto de las manos y "las cartas justas"),
 * {@code control} (las mismas partidas con un azar que no es el del juego), {@code potencia} (que trampa notarian
 * estas cuentas), {@code salida} (la ventaja de empezar y el cambio de
 * asientos), {@code jugadores} (seis jugadores simulados contra los tres niveles), {@code costumbres} (cuanto cuesta
 * cada costumbre del jugador), {@code causas} (cuanto pesa el mazo del rival, su juego y quien empieza) y
 * {@code propuesta} (los ajustes de un rival mas amable, medidos sobre {@link JuegoRivalAjustable}). Sin
 * {@code azar.partes} van todas. {@code busca} y {@code candidatos} son los barridos con los que se eligio la propuesta.
 * No necesita el entorno de Android: es JUnit a secas, asi que tambien corre con {@code java ... JuegoAzarMedidas}.
 */
public class JuegoAzarMedidas {

    private static PrintStream out = System.out;
    private static int n = Integer.getInteger("azar.n", 10000);

    public static void main(String[] args) throws Exception {
        new JuegoAzarMedidas().todo();
    }

    @Test
    public void todo() throws Exception {
        String destino = System.getProperty("azar.out");
        if (destino != null) {
            File f = new File(destino);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            out = new PrintStream(f, "UTF-8");
        }
        String partes = "," + System.getProperty("azar.partes", "robos,barajado,manos,control,potencia,salida,jugadores,costumbres,causas,propuesta") + ",";
        long t0 = System.currentTimeMillis();
        if (partes.contains(",robos,")) robos();
        if (partes.contains(",barajado,")) barajado();
        if (partes.contains(",manos,")) manos();
        if (partes.contains(",salida,")) salida();
        if (partes.contains(",jugadores,")) jugadores();
        if (partes.contains(",causas,")) causas();
        if (partes.contains(",control,")) control();
        if (partes.contains(",costumbres,")) costumbres();
        if (partes.contains(",potencia,")) potencia();
        if (partes.contains(",propuesta,")) propuesta();
        if (partes.contains(",busca,")) busca();
        if (partes.contains(",candidatos,")) candidatos();
        out.println();
        out.println(String.format(Locale.ROOT, "_(medido en %.0f s)_", (System.currentTimeMillis() - t0) / 1000.0));
        out.flush();
        if (destino != null) out.close();
    }

    private static String f(String formato, Object... args) { return String.format(Locale.ROOT, formato, args); }

    private static String pct(double tantoPorUno) { return f("%.2f %%", 100 * tantoPorUno); }

    private static String p(double valorP) { return valorP < 0.0001 ? f("%.1e", valorP) : f("%.3f", valorP); }

    private static long suma(long[] a, int desde, int hasta) {
        long s = 0;
        for (int i = desde; i <= hasta; i++) s += a[i];
        return s;
    }

    // ------------------------------------------------------------------ robos

    /** La cuenta de una serie larga contra cada nivel: la referencia en el sitio del jugador y el rival del juego. */
    private JuegoAzarArnes.Cuenta[] series(boolean azarLibre, long semilla, int partidas) {
        JuegoAzarArnes.Cuenta[] c = new JuegoAzarArnes.Cuenta[3];
        for (int nivel : NIVELES) {
            c[nivel] = new JuegoAzarArnes.Serie().nivel(nivel).semilla(semilla + nivel * 1000003L).azarLibre(azarLibre).jugar(partidas);
        }
        return c;
    }

    private void robos() {
        int partidas = 2 * n;
        out.println("## Robos del mazo principal (las \"cartas grises\")");
        out.println();
        out.println(f("%d partidas enteras por nivel, del motor de verdad, cada una con su semilla; en el sitio del jugador, la referencia.", partidas));
        out.println("\"ji2 uniforme\": contra 10 % por valor. \"ji2 mazo\": contra lo esperable sabiendo que cartas quedaban en ese mazo en cada robo "
                + "(el mazo son 40 cartas, cuatro de cada valor, y se roba sin devolver: tras salir un 3 quedan menos treses). 9 grados de libertad; "
                + "p = probabilidad de ver un ji2 asi o mayor con un azar limpio (sospechoso por debajo de 0.01).");
        out.println();
        JuegoAzarArnes.Cuenta[] c = series(false, 20260000L, partidas);
        tablaReparto(c);
        out.println();
        out.println("### Lo mismo con el azar de la app (`new Random()` en cada partida, sin semilla)");
        out.println();
        JuegoAzarArnes.Cuenta[] libre = series(true, 0, partidas);
        tablaReparto(libre);

        out.println();
        out.println("### ¿Depende la carta robada del total que se lleva?");
        out.println();
        out.println("Reparto de la carta robada segun el total que tenia quien roba (suma de los tres niveles). "
                + "\"p entre tramos\": ¿salen 11-14 y 15-19 del mismo reparto? \"p mazo\": cada tramo contra lo esperable de su mazo.");
        out.println();
        JuegoAzarArnes.Cuenta todo = new JuegoAzarArnes.Cuenta();
        for (int nivel : NIVELES) todo.sumar(c[nivel]);
        out.println("| quien roba | total antes | robos | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | media | p mazo |");
        out.println("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|");
        for (int j = 0; j < 2; j++) {
            for (int t = 0; t < JuegoAzarArnes.TRAMOS; t++) {
                long[] v = todo.porTramo[j][t];
                long tot = suma(v, 1, 10);
                StringBuilder sb = new StringBuilder(f("| %s | %s | %d |", j == H ? "jugador" : "rival", JuegoAzarArnes.TRAMO[t], tot));
                double media = 0;
                for (int k = 1; k <= 10; k++) {
                    sb.append(f(" %.2f |", 100.0 * v[k] / tot));
                    media += k * (double) v[k] / tot;
                }
                double x = JuegoAzarArnes.ji2(v, todo.esperadosTramo[j][t], 1, 10);
                sb.append(f(" %.3f | %s |", media, p(JuegoAzarArnes.valorP(x, 9))));
                out.println(sb);
            }
        }
        out.println();
        for (int j = 0; j < 2; j++) {
            double x = JuegoAzarArnes.ji2DosMuestras(todo.porTramo[j][1], todo.porTramo[j][2], 1, 10);
            out.println(f("- %s, 11-14 frente a 15-19: ji2 = %.2f, p = %s", j == H ? "jugador" : "rival", x, p(JuegoAzarArnes.valorP(x, 9))));
        }
        for (int t = 1; t < JuegoAzarArnes.TRAMOS; t++) {
            double x = JuegoAzarArnes.ji2DosMuestras(todo.porTramo[H][t], todo.porTramo[R][t], 1, 10);
            out.println(f("- jugador frente a rival con %s: ji2 = %.2f, p = %s", JuegoAzarArnes.TRAMO[t], x, p(JuegoAzarArnes.valorP(x, 9))));
        }
        out.println();
        out.println("Por nivel (rival; p de 11-14 frente a 15-19, y p de cada tramo contra su mazo):");
        out.println();
        for (int nivel : NIVELES) {
            double x = JuegoAzarArnes.ji2DosMuestras(c[nivel].porTramo[R][1], c[nivel].porTramo[R][2], 1, 10);
            double a = JuegoAzarArnes.ji2(c[nivel].porTramo[R][1], c[nivel].esperadosTramo[R][1], 1, 10);
            double b = JuegoAzarArnes.ji2(c[nivel].porTramo[R][2], c[nivel].esperadosTramo[R][2], 1, 10);
            double xh = JuegoAzarArnes.ji2DosMuestras(c[nivel].porTramo[H][1], c[nivel].porTramo[H][2], 1, 10);
            out.println(f("- %s: rival p = %s (11-14 contra mazo %s; 15-19 contra mazo %s); jugador p = %s", NOMBRES[nivel],
                    p(JuegoAzarArnes.valorP(x, 9)), p(JuegoAzarArnes.valorP(a, 9)), p(JuegoAzarArnes.valorP(b, 9)), p(JuegoAzarArnes.valorP(xh, 9))));
        }

        out.println();
        out.println("### Pasarse al robar desde cada total");
        out.println();
        out.println("De cada 100 robos hechos con ese total, cuantos dejan mas de 20. \"teoria\" = (total - 10) x 10 con un mazo sin memoria; "
                + "\"mazo\" = lo esperable con las cartas que de verdad quedaban. z = desviaciones tipicas entre lo visto y \"mazo\" (normal entre -3 y 3).");
        out.println();
        out.println("| total | teoria | jugador: robos | se pasa | mazo | z | rival: robos | se pasa | mazo | z |");
        out.println("|---|---|---|---|---|---|---|---|---|---|");
        for (int t = 11; t <= 19; t++) {
            StringBuilder sb = new StringBuilder(f("| %d | %d %% |", t, (t - 10) * 10));
            for (int j = 0; j < 2; j++) {
                long d = todo.desde[j][t];
                if (d == 0) {
                    sb.append(" 0 | - | - | - |");
                    continue;
                }
                sb.append(f(" %d | %.2f %% | %.2f %% | %+.2f |", d, 100.0 * todo.pasa[j][t] / d, 100 * todo.pasaEsperado[j][t] / d,
                        JuegoAzarArnes.z(todo.pasa[j][t], todo.pasaEsperado[j][t], d)));
            }
            out.println(sb);
        }
        long[] dd = new long[2], pp = new long[2];
        double[] ee = new double[2];
        for (int j = 0; j < 2; j++) {
            for (int t = 11; t <= 19; t++) {
                dd[j] += todo.desde[j][t];
                pp[j] += todo.pasa[j][t];
                ee[j] += todo.pasaEsperado[j][t];
            }
        }
        out.println(f("| 11-19 | | %d | %.2f %% | %.2f %% | %+.2f | %d | %.2f %% | %.2f %% | %+.2f |",
                dd[H], 100.0 * pp[H] / dd[H], 100 * ee[H] / dd[H], JuegoAzarArnes.z(pp[H], ee[H], dd[H]),
                dd[R], 100.0 * pp[R] / dd[R], 100 * ee[R] / dd[R], JuegoAzarArnes.z(pp[R], ee[R], dd[R])));
        out.println();
        out.println("Por nivel, el rival (robos con 11-19, se pasa, esperable de su mazo, z) y clavar 20 robando (robos con 10-19, lo clava, esperable, z):");
        out.println();
        out.println("| nivel | quien | robos 11-19 | se pasa | mazo | z | robos 10-19 | clava 20 | mazo | z |");
        out.println("|---|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            for (int j = 0; j < 2; j++) {
                long d = 0, ps = 0, d2 = 0, cl = 0;
                double e = 0, e2 = 0;
                for (int t = 10; t <= 19; t++) {
                    if (t >= 11) {
                        d += c[nivel].desde[j][t];
                        ps += c[nivel].pasa[j][t];
                        e += c[nivel].pasaEsperado[j][t];
                    }
                    d2 += c[nivel].desde[j][t];
                    cl += c[nivel].clava[j][t];
                    e2 += c[nivel].clavaEsperado[j][t];
                }
                out.println(f("| %s | %s | %d | %.2f %% | %.2f %% | %+.2f | %d | %.2f %% | %.2f %% | %+.2f |", NOMBRES[nivel], j == H ? "jugador" : "rival",
                        d, 100.0 * ps / d, 100 * e / d, JuegoAzarArnes.z(ps, e, d), d2, 100.0 * cl / d2, 100 * e2 / d2, JuegoAzarArnes.z(cl, e2, d2)));
            }
        }
        out.println();
    }

    private void tablaReparto(JuegoAzarArnes.Cuenta[] c) {
        out.println("| nivel | quien roba | robos | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | ji2 uniforme (p) | ji2 mazo (p) | primer robo de la ronda: ji2 (p) |");
        out.println("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            for (int j = 0; j < 2; j++) {
                long[] v = c[nivel].robos[j];
                long tot = suma(v, 1, 10);
                StringBuilder sb = new StringBuilder(f("| %s | %s | %d |", NOMBRES[nivel], j == H ? "jugador" : "rival", tot));
                for (int k = 1; k <= 10; k++) sb.append(f(" %.2f |", 100.0 * v[k] / tot));
                double xu = JuegoAzarArnes.ji2Uniforme(v, 1, 10);
                double xm = JuegoAzarArnes.ji2(v, c[nivel].esperados[j], 1, 10);
                double x1 = JuegoAzarArnes.ji2Uniforme(c[nivel].primero[j], 1, 10);
                sb.append(f(" %.2f (%s) | %.2f (%s) | %.2f (%s) |", xu, p(JuegoAzarArnes.valorP(xu, 9)), xm, p(JuegoAzarArnes.valorP(xm, 9)),
                        x1, p(JuegoAzarArnes.valorP(x1, 9))));
                out.println(sb);
            }
        }
    }

    // ------------------------------------------------------------------ barajado y cadena de semillas

    private static final Field SEMILLA;
    static {
        try {
            SEMILLA = JuegoPartida.class.getDeclaredField("semilla");
            SEMILLA.setAccessible(true);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("el motor ha cambiado: " + e);
        }
    }

    private void barajado() throws Exception {
        int partidas = n;
        out.println("## El barajado y la cadena de semillas");
        out.println();
        // 1) cada puesto del mazo: valor que cae en cada uno de los 40 puestos, por jugador
        long[][][] puesto = new long[2][40][11];
        long[][] seguidas = new long[11][11];       // primera carta del jugador en una ronda y en la siguiente
        long[][] cruzadas = new long[11][11];       // primera carta del jugador y primera del rival en la misma ronda
        long[][] dudaYRobo = new long[4][11];       // la duda del aprendiz en una decision y la siguiente carta de su mazo
        long[] dudas = new long[4];
        long rondas = 0;
        for (int nivel : NIVELES) {
            for (int k = 0; k < partidas; k++) {
                JuegoPartida p = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(77000000L + nivel * 1000003L + k));
                int anterior = 0;
                int pasos = 0;
                while (!p.terminada()) {
                    if (++pasos > 5000) throw new IllegalStateException();
                    if (p.esperaHumano()) {
                        p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
                    } else if (p.fase() == JuegoPartida.FASE_RONDA) {
                        p.avanzar();
                        JSONObject o = new JSONObject(p.guardar());
                        int[] primera = new int[2];
                        for (int j = 0; j < 2; j++) {
                            String mazo = o.getJSONArray("jugadores").getJSONObject(j).getString("mazo");
                            for (int i = 0; i < 40; i++) {
                                int v = mazo.charAt(i) == '0' ? 10 : mazo.charAt(i) - '0';
                                puesto[j][i][v]++;
                            }
                            primera[j] = mazo.charAt(0) == '0' ? 10 : mazo.charAt(0) - '0';
                        }
                        cruzadas[primera[H]][primera[R]]++;
                        if (anterior != 0) seguidas[anterior][primera[H]]++;
                        anterior = primera[H];
                        rondas++;
                    } else if (nivel == JuegoRival.APRENDIZ && p.fase() == JuegoPartida.FASE_DECIDIR) {
                        // la duda que el motor va a sacar en esta decision y la carta que hay ahora encima del mazo del rival
                        int duda = new Random(SEMILLA.getLong(p)).nextInt(4);
                        JSONObject jr = new JSONObject(p.guardar()).getJSONArray("jugadores").getJSONObject(R);
                        int robadas = 0;
                        for (int i = 0; i < jr.getJSONArray("origen").length(); i++) if (jr.getJSONArray("origen").getString(i).length() == 0) robadas++;
                        char ch = jr.getString("mazo").charAt(robadas);
                        dudas[duda]++;
                        dudaYRobo[duda][ch == '0' ? 10 : ch - '0']++;
                        p.avanzar();
                    } else {
                        p.avanzar();
                    }
                }
            }
        }
        out.println(f("%d partidas por nivel con la referencia; %d rondas barajadas (dos mazos por ronda).", partidas, rondas));
        out.println();
        for (int j = 0; j < 2; j++) {
            double x = 0;
            double peor = 0;
            for (int i = 0; i < 40; i++) {
                double xi = JuegoAzarArnes.ji2Uniforme(puesto[j][i], 1, 10);
                x += xi;
                peor = Math.max(peor, xi);
            }
            // cada puesto es exactamente uniforme; los 40 puestos de un mazo no son independientes (4 de cada valor):
            // la suma de los 40 ji2 sigue un ji2 de 39 x 9 = 351 grados de libertad
            double pPeor = JuegoAzarArnes.valorP(peor, 9);
            out.println(f("- mazo del %s: valor que cae en cada uno de los 40 puestos, ji2 = %.1f con 351 gl, p = %s (el peor de los 40 puestos: ji2 = %.1f con 9 gl, p = %s, que corregido por haber mirado 40 es p = %s)",
                    j == H ? "jugador" : "rival", x, p(JuegoAzarArnes.valorP(x, 351)), peor, p(pPeor), p(1 - Math.pow(1 - pPeor, 40))));
        }
        out.println(f("- primera carta del jugador y primera del rival en la misma ronda (¿se parecen los dos mazos?): ji2 = %s",
                independencia(cruzadas, 1, 10, 1, 10)));
        out.println(f("- primera carta del jugador en una ronda y en la siguiente (¿recuerda una ronda a la anterior?): ji2 = %s",
                independencia(seguidas, 1, 10, 1, 10)));
        double xd = JuegoAzarArnes.ji2Uniforme(dudas, 0, 3);
        out.println(f("- la duda del aprendiz (0 a 3) en %d decisiones: %d / %d / %d / %d, ji2 = %.2f con 3 gl, p = %s",
                suma(dudas, 0, 3), dudas[0], dudas[1], dudas[2], dudas[3], xd, p(JuegoAzarArnes.valorP(xd, 3))));
        out.println(f("- la duda del aprendiz frente a la carta que tiene encima de su mazo en ese momento (¿\"sabe\" su azar lo que viene?): ji2 = %s",
                independencia(dudaYRobo, 0, 3, 1, 10)));
        out.println();
    }

    /** Ji cuadrado de independencia de una tabla de dos entradas, con sus grados de libertad y su valor p, en texto. */
    private static String independencia(long[][] t, int f0, int f1, int c0, int c1) {
        double total = 0;
        double[] fila = new double[f1 + 1], col = new double[c1 + 1];
        for (int i = f0; i <= f1; i++) {
            for (int j = c0; j <= c1; j++) {
                fila[i] += t[i][j];
                col[j] += t[i][j];
                total += t[i][j];
            }
        }
        double x = 0;
        for (int i = f0; i <= f1; i++) {
            for (int j = c0; j <= c1; j++) {
                double e = fila[i] * col[j] / total;
                if (e > 0) x += (t[i][j] - e) * (t[i][j] - e) / e;
            }
        }
        int gl = (f1 - f0) * (c1 - c0);
        return f("%.1f con %d gl, p = %s", x, gl, p(JuegoAzarArnes.valorP(x, gl)));
    }

    // ------------------------------------------------------------------ manos

    private void manos() {
        int partidas = 2 * n;
        out.println("## Las manos (4 cartas al azar de las 10 del mazo lateral)");
        out.println();
        out.println(f("%d partidas por nivel. Cada carta del mazo lateral debe caer en la mano 4 de cada 10 veces, para los dos igual. "
                + "ji2 corregido por repartir sin devolver (x 9/6); gl = cartas distintas - 1.", partidas));
        out.println();
        out.println("| nivel | de quien | mazo lateral | veces en la mano de cada carta distinta (visto / esperado) | ji2 (p) |");
        out.println("|---|---|---|---|---|");
        JuegoAzarArnes.Cuenta[] c = series(false, 31000000L, partidas);
        for (int nivel : NIVELES) {
            for (int j = 0; j < 2; j++) {
                List<JuegoCarta> lat = j == H ? JuegoCarta.deFabrica() : JuegoRival.mazoLateral(nivel);
                StringBuilder sb = new StringBuilder();
                double x = 0;
                int distintas = 0;
                for (int k = 0; k < 18; k++) {
                    JuegoCarta carta = JuegoCarta.de(k / 6, k % 6 + 1);
                    int copias = JuegoCarta.copias(lat, carta);
                    if (copias == 0) {
                        if (c[nivel].enMano[j][k] != 0) throw new IllegalStateException("carta que no esta en el mazo lateral");
                        continue;
                    }
                    distintas++;
                    double e = partidas * 4.0 * copias / 10;
                    long v = c[nivel].enMano[j][k];
                    x += (v - e) * (v - e) / e;
                    sb.append(f("%s: %d / %.0f; ", carta.texto(), v, e));
                }
                x *= 9.0 / 6.0;
                out.println(f("| %s | %s | %s | %s | %.2f (%s) |", NOMBRES[nivel], j == H ? "jugador" : "rival", JuegoCarta.codigoLista(lat), sb.toString().trim(),
                        x, p(JuegoAzarArnes.valorP(x, distintas - 1))));
            }
        }
        out.println();
        out.println("### ¿Tiene el rival \"las cartas justas\"?");
        out.println();
        out.println("La primera vez en cada partida que el rival roba y se queda entre 14 y 19 (o pasado) sin que hasta entonces haya decidido nada "
                + "que dependa de su mano: ¿tiene en la mano la carta que clava 20 (o una que lo salva)? \"esperado\" es la cuenta exacta sobre las "
                + "210 manos posibles de su mazo lateral. z normal: entre -3 y 3.");
        out.println();
        out.println("| nivel | ocasiones 14-19 | tenia la que clava 20 | esperado | z | ocasiones pasado | tenia con que salvarse | esperado | z |");
        out.println("|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cuenta k = c[nivel];
            String salva = k.ocasionSalva[R] == 0 ? "0 | - | - | - |" : f("%d | %.2f %% | %.2f %% | %+.2f |", k.ocasionSalva[R],
                    100.0 * k.tieneSalva[R] / k.ocasionSalva[R], 100 * k.tieneSalvaEsperado[R] / k.ocasionSalva[R],
                    JuegoAzarArnes.z(k.tieneSalva[R], k.tieneSalvaEsperado[R], k.ocasionSalva[R]));
            out.println(f("| %s | %d | %.2f %% | %.2f %% | %+.2f | %s", NOMBRES[nivel], k.ocasionVeinte[R],
                    100.0 * k.tieneVeinte[R] / k.ocasionVeinte[R], 100 * k.tieneVeinteEsperado[R] / k.ocasionVeinte[R],
                    JuegoAzarArnes.z(k.tieneVeinte[R], k.tieneVeinteEsperado[R], k.ocasionVeinte[R]), salva));
        }
        out.println();
        out.println(f("(partidas descartadas porque el rival toco su mano o se planto antes de esa primera ocasion: %d, %d y %d)",
                c[0].ocasionesSucias, c[1].ocasionesSucias, c[2].ocasionesSucias));
        out.println();
        out.println("### Lo que hace cada uno con sus cartas, por cada 100 rondas");
        out.println();
        out.println("| nivel | quien | acaba la ronda con 20 | clava 20 robando | clava 20 con carta | se salva con carta (estaba pasado) | supera a un plantado con carta | empata a un plantado con carta | otros usos | pierde por pasarse | cartas gastadas por partida |");
        out.println("|---|---|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cuenta k = c[nivel];
            for (int j = 0; j < 2; j++) {
                double r100 = 100.0 / k.rondas;
                out.println(f("| %s | %s | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.2f |", NOMBRES[nivel], j == H ? "jugador (referencia)" : "rival",
                        k.rondasConVeinte[j] * r100, suma(k.clava[j], 0, 19) * r100, k.conCartaVeinte[j] * r100, k.conCartaSalva[j] * r100,
                        k.conCartaSupera[j] * r100, k.conCartaEmpata[j] * r100, k.conCartaOtra[j] * r100, k.pasadas[j] * r100, k.cartas[j] / (double) k.partidas));
            }
        }
        out.println();
    }

    // ------------------------------------------------------------------ salida y asientos

    private void salida() {
        int partidas = n;
        out.println("## Empezar la ronda: ¿ventaja o desventaja?");
        out.println();
        out.println(f("Rondas ganadas segun quien las empezo (%d partidas por fila; los empates aparte).", partidas));
        out.println();
        out.println("| partida | rondas que empezo el jugador | las gano | las empato | rondas que empezo el rival | las gano el jugador | las empato | diferencia por empezar |");
        out.println("|---|---|---|---|---|---|---|---|");
        JuegoAzarArnes.Cerebro[] quien = {JuegoAzarArnes.REFERENCIA, JuegoAzarArnes.CORRIENTE};
        for (int q = 0; q < quien.length; q++) {
            for (int nivel : NIVELES) {
                JuegoAzarArnes.Cuenta c = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).semilla(41000000L + nivel * 1000003L).jugar(partidas);
                filaSalida(quien[q].nombre() + " contra " + NOMBRES[nivel], c);
            }
        }
        out.println();
        out.println("### Cambio de asientos: el mismo cerebro y el mismo mazo lateral en los dos sitios");
        out.println();
        out.println("Si el motor tratara mejor a un asiento (robos, reglas, manos), aqui se veria: con los dos jugando igual, lo unico que distingue "
                + "a los asientos es quien empieza la ronda 1. Las dos columnas de \"gana quien empieza la ronda 1\" deben coincidir.");
        out.println();
        out.println("| los dos juegan como | mazo lateral de los dos | partidas por columna | empieza el jugador: gana la partida el jugador | empieza el rival: gana la partida el rival | p de que sean iguales | ronda: gana quien la empieza | gana el otro | empate |");
        out.println("|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cerebro espejo = new JuegoRivalAjustable(JuegoRivalAjustable.deFabrica(nivel));
            espejo(NOMBRES[nivel], espejo, null, nivel, JuegoRival.mazoLateral(nivel), nivel == JuegoRival.MAESTRO ? partidas : 4 * partidas);
        }
        espejo("referencia", JuegoAzarArnes.REFERENCIA, JuegoAzarArnes.REFERENCIA, JuegoRival.APRENDIZ, JuegoCarta.deFabrica(), 4 * partidas);
        espejo("corriente", JuegoAzarArnes.CORRIENTE, JuegoAzarArnes.CORRIENTE, JuegoRival.APRENDIZ, JuegoCarta.deFabrica(), 4 * partidas);
        out.println();
    }

    private void filaSalida(String nombre, JuegoAzarArnes.Cuenta c) {
        int[] eh = c.porSalida[H], er = c.porSalida[R];
        int nh = eh[0] + eh[1] + eh[2], nr = er[0] + er[1] + er[2];
        double a = 100.0 * eh[H] / nh, b = 100.0 * er[H] / nr;
        out.println(f("| %s | %d | %.1f %% | %.1f %% | %d | %.1f %% | %.1f %% | %+.1f puntos |", nombre, nh, a, 100.0 * eh[2] / nh, nr, b, 100.0 * er[2] / nr, a - b));
    }

    /** Dos series con el mismo cerebro y el mismo mazo en los dos asientos: una empezando el jugador y otra el rival. */
    private void espejo(String nombre, JuegoAzarArnes.Cerebro humano, JuegoAzarArnes.Cerebro rival, int nivel, List<JuegoCarta> mazo, int partidas) {
        JuegoAzarArnes.Cuenta a = new JuegoAzarArnes.Serie().nivel(nivel).humano(humano).rival(rival).mazoHumano(mazo).mazoRival(mazo)
                .semilla(52000000L + nivel * 1000003L).jugar(partidas);
        JuegoAzarArnes.Cuenta b = new JuegoAzarArnes.Serie().nivel(nivel).humano(humano).rival(rival).mazoHumano(mazo).mazoRival(mazo)
                .empiezaRival(true).semilla(53000000L + nivel * 1000003L).jugar(partidas);
        long ganaA = a.ganadas, ganaB = b.partidas - b.ganadas;
        // dos proporciones: z de la diferencia
        double pa = ganaA / (double) a.partidas, pb = ganaB / (double) b.partidas, pm = (ganaA + ganaB) / (double) (a.partidas + b.partidas);
        double z = (pa - pb) / Math.sqrt(pm * (1 - pm) * (1.0 / a.partidas + 1.0 / b.partidas));
        double pIguales = JuegoAzarArnes.valorP(z * z, 1);
        // por ronda: quien la empieza
        long empiezaGana = a.porSalida[H][H] + a.porSalida[R][R] + b.porSalida[H][H] + b.porSalida[R][R];
        long otroGana = a.porSalida[H][R] + a.porSalida[R][H] + b.porSalida[H][R] + b.porSalida[R][H];
        long empate = a.porSalida[H][2] + a.porSalida[R][2] + b.porSalida[H][2] + b.porSalida[R][2];
        double tot = empiezaGana + otroGana + empate;
        out.println(f("| %s | %s | %d | %.1f %% | %.1f %% | %s | %.1f %% | %.1f %% | %.1f %% |", nombre, JuegoCarta.codigoLista(mazo), partidas, 100 * pa, 100 * pb, p(pIguales),
                100 * empiezaGana / tot, 100 * otroGana / tot, 100 * empate / tot));
    }

    // ------------------------------------------------------------------ jugadores simulados

    private void jugadores() {
        int partidas = n;
        out.println("## Seis jugadores simulados contra los tres niveles");
        out.println();
        out.println(f("Mazo de fabrica (solo cartas que suman), %d partidas por casilla, cada una con su semilla. Entre corchetes, el intervalo "
                + "de confianza del 95 %% (Wilson). \"10 de 11\": probabilidad de perder al menos 10 de 11 partidas con ese porcentaje.", partidas));
        out.println();
        out.println("| jugador | aprendiz (5 y 10) | veterano (25 y 50) | maestro (100) | perder 10 de 11 contra el veterano |");
        out.println("|---|---|---|---|---|");
        JuegoAzarArnes.Cerebro[] js = JuegoAzarArnes.jugadores();
        JuegoAzarArnes.Cuenta[] cuentas = new JuegoAzarArnes.Cuenta[js.length];
        for (int q = 0; q < js.length; q++) {
            StringBuilder sb = new StringBuilder("| " + js[q].nombre() + " |");
            double veterano = 0;
            JuegoAzarArnes.Cuenta veteranoDe = null;
            for (int nivel : NIVELES) {
                JuegoAzarArnes.Cuenta c = new JuegoAzarArnes.Serie().nivel(nivel).humano(js[q]).semilla(60000000L + nivel * 1000003L + q * 7919L).jugar(partidas);
                double[] w = JuegoAzarArnes.wilson(c.ganadas, c.partidas);
                sb.append(f(" %.1f %% [%.1f - %.1f] |", c.porcentaje(), 100 * w[0], 100 * w[1]));
                if (nivel == JuegoRival.VETERANO) {
                    veterano = c.ganadas / (double) c.partidas;
                    veteranoDe = c;
                }
                if (c.ilegales != 0) throw new IllegalStateException("jugadas ilegales del rival");
            }
            sb.append(f(" %.1f %% (1 de cada %.0f rachas de 11) |", 100 * JuegoAzarArnes.perderAlMenos(10, 11, veterano), 1 / JuegoAzarArnes.perderAlMenos(10, 11, veterano)));
            out.println(sb);
            cuentas[q] = veteranoDe;
        }
        out.println();
        out.println("Contra el veterano, por dentro (de cada 100 rondas; cartas de mano gastadas por partida):");
        out.println();
        out.println("| jugador | rondas por partida | gana la ronda | empata | la pierde | acaba con 20 (el / el rival) | pierde por pasarse (el / el rival) | cartas gastadas (el / el rival) |");
        out.println("|---|---|---|---|---|---|---|---|");
        for (int q = 0; q < js.length; q++) {
            JuegoAzarArnes.Cuenta c = cuentas[q];
            double r100 = 100.0 / c.rondas;
            out.println(f("| %s | %.1f | %.1f | %.1f | %.1f | %.1f / %.1f | %.1f / %.1f | %.2f / %.2f |", js[q].nombre(), c.rondas / (double) c.partidas,
                    c.rondasDe[H] * r100, c.rondasDe[2] * r100, c.rondasDe[R] * r100, c.rondasConVeinte[H] * r100, c.rondasConVeinte[R] * r100,
                    c.pasadas[H] * r100, c.pasadas[R] * r100, c.cartas[H] / (double) c.partidas, c.cartas[R] / (double) c.partidas));
        }
        out.println();
    }

    // ------------------------------------------------------------------ causas

    private void causas() {
        int partidas = n;
        out.println("## Cuanto pesa cada causa");
        out.println();
        out.println(f("Porcentaje de partidas que gana el jugador; %d partidas por casilla contra el aprendiz y el veterano (error tipico de cada "
                + "casilla: unos %.2f puntos) y %d contra el maestro (%.2f puntos). Se parte de la partida simetrica (el rival es un clon del jugador "
                + "con su mismo mazo de fabrica) y se le van dando al rival sus ventajas de una en una.",
                4 * partidas, 100 * Math.sqrt(0.25 / (4 * partidas)), partidas, 100 * Math.sqrt(0.25 / partidas)));
        out.println();
        out.println("| jugador | nivel | A: clon del jugador, empieza el rival | B: clon, empieza el jugador (como en el juego) | C: + el juego del rival (mazo de fabrica) | D: + su mazo lateral (la partida real) | pesa empezar (B - 50) | pesa su juego (C - B) | pesa su mazo (D - C) | real si empezara el rival |");
        out.println("|---|---|---|---|---|---|---|---|---|---|");
        JuegoAzarArnes.Cerebro[] quien = {JuegoAzarArnes.CORRIENTE, JuegoAzarArnes.REFERENCIA, JuegoAzarArnes.NOVATO};
        List<JuegoCarta> fabrica = JuegoCarta.deFabrica();
        for (int q = 0; q < quien.length; q++) {
            for (int nivel : NIVELES) {
                long s = 70000000L + nivel * 1000003L + q * 7919L;
                int np = nivel == JuegoRival.MAESTRO ? partidas : 4 * partidas;
                double a = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).rival(quien[q]).mazoRival(fabrica).empiezaRival(true).semilla(s).jugar(np).porcentaje();
                double b = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).rival(quien[q]).mazoRival(fabrica).semilla(s + 100000).jugar(np).porcentaje();
                double c = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).mazoRival(fabrica).semilla(s + 200000).jugar(np).porcentaje();
                double d = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).semilla(s + 300000).jugar(np).porcentaje();
                double e = new JuegoAzarArnes.Serie().nivel(nivel).humano(quien[q]).empiezaRival(true).semilla(s + 400000).jugar(np).porcentaje();
                out.println(f("| %s | %s | %.1f %% | %.1f %% | %.1f %% | %.1f %% | %+.1f | %+.1f | %+.1f | %.1f %% |", quien[q].nombre(), NOMBRES[nivel], a, b, c, d,
                        b - 50, c - b, d - c, e));
            }
        }
        out.println();
        out.println("### Y si el jugador comprara cartas");
        out.println();
        out.println("El mismo jugador con cuatro positivas cambiadas por -2, -4, ±2 y ±4 (cuatro cartas de la tienda):");
        out.println();
        out.println("| jugador | aprendiz | veterano | maestro |");
        out.println("|---|---|---|---|");
        List<JuegoCarta> mejorado = JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
        JuegoAzarArnes.Cerebro[] dos = {JuegoAzarArnes.CORRIENTE, JuegoAzarArnes.REFERENCIA};
        for (int q = 0; q < dos.length; q++) {
            StringBuilder sb = new StringBuilder("| " + dos[q].nombre() + " |");
            for (int nivel : NIVELES) {
                double w = new JuegoAzarArnes.Serie().nivel(nivel).humano(dos[q]).mazoHumano(mejorado).semilla(80000000L + nivel * 1000003L + q * 7919L).jugar(partidas).porcentaje();
                sb.append(f(" %.1f %% |", w));
            }
            out.println(sb);
        }
        out.println();
    }

    // ------------------------------------------------------------------ control: con un azar que no es el del juego

    private void control() throws Exception {
        int partidas = 2 * n;
        out.println("## Control: las mismas partidas con un azar que no es el del juego");
        out.println();
        out.println(f("Si el azar del juego favoreciera al rival, al cambiarlo por otro generador el jugador ganaria mas. Aqui las manos y los dos "
                + "mazos de cada ronda los reparte un generador ajeno (SHA1PRNG, de otra familia que el del juego) en vez del azar de la partida; "
                + "todo lo demas (reglas, rival) es el juego. %d partidas por casilla, la referencia en el sitio del jugador.", partidas));
        out.println();
        out.println("| nivel | azar | gana el jugador | rondas empatadas | el jugador se pasa robando (11-19) | el rival se pasa robando (11-19) | el rival clava 20 con carta (por 100 rondas) | robos del rival: media | p de que gane lo mismo |");
        out.println("|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cuenta a = new JuegoAzarArnes.Serie().nivel(nivel).semilla(150000000L + nivel * 1000003L).jugar(partidas);
            java.security.SecureRandom ajeno = java.security.SecureRandom.getInstance("SHA1PRNG");
            ajeno.setSeed(20261223L + nivel);
            JuegoAzarArnes.Cuenta b = JuegoAzarArnes.serieConAzarAjeno(nivel, JuegoAzarArnes.REFERENCIA, partidas, ajeno);
            double pa = a.ganadas / (double) a.partidas, pb = b.ganadas / (double) b.partidas, pm = (a.ganadas + b.ganadas) / (double) (a.partidas + b.partidas);
            double z = (pa - pb) / Math.sqrt(pm * (1 - pm) * (1.0 / a.partidas + 1.0 / b.partidas));
            JuegoAzarArnes.Cuenta[] dos = {a, b};
            for (int k = 0; k < 2; k++) {
                JuegoAzarArnes.Cuenta c = dos[k];
                long[] d = new long[2], ps = new long[2];
                for (int j = 0; j < 2; j++) {
                    for (int t = 11; t <= 19; t++) {
                        d[j] += c.desde[j][t];
                        ps[j] += c.pasa[j][t];
                    }
                }
                double media = 0;
                long tot = suma(c.robos[R], 1, 10);
                for (int v = 1; v <= 10; v++) media += v * (double) c.robos[R][v] / tot;
                out.println(f("| %s | %s | %.1f %% | %.1f %% | %.2f %% | %.2f %% | %.1f | %.3f | %s |", NOMBRES[nivel], k == 0 ? "el del juego" : "ajeno (SHA1PRNG)",
                        c.porcentaje(), 100.0 * c.rondasDe[2] / c.rondas, 100.0 * ps[H] / d[H], 100.0 * ps[R] / d[R], 100.0 * c.conCartaVeinte[R] / c.rondas, media,
                        k == 0 ? "" : p(JuegoAzarArnes.valorP(z * z, 1))));
            }
            out.flush();
        }
        out.println();
    }

    // ------------------------------------------------------------------ costumbres del jugador

    private void costumbres() {
        int partidas = n;
        out.println("## Cuanto cuesta cada costumbre del jugador");
        out.println();
        out.println(f("El mismo jugador cambiando una sola cosa cada vez, con el mazo de fabrica; %d partidas por casilla. "
                + "La primera fila es la referencia (17 o mas; carta para clavar 20 y para superar a un plantado).", partidas));
        out.println();
        out.println("| el jugador... | aprendiz | veterano | maestro | perder 10 de 11 contra el veterano |");
        out.println("|---|---|---|---|---|");
        Object[][] filas = {
                {"referencia", 17, true, true, false, false},
                {"no gasta carta para superar a un plantado (= corriente)", 17, true, false, false, false},
                {"no gasta carta para clavar 20 (solo para superar a un plantado)", 17, false, true, false, false},
                {"no toca la mano", 17, false, false, false, false},
                {"gasta las cartas pronto (la mas alta en cuanto pasa de 10)", 17, true, true, false, true},
                {"se rinde: se planta con 17 o mas aunque el rival plantado le gane", 17, true, true, true, false},
                {"se planta con 14 o mas", 14, true, true, false, false},
                {"se planta con 15 o mas", 15, true, true, false, false},
                {"se planta con 16 o mas", 16, true, true, false, false},
                {"se planta con 18 o mas", 18, true, true, false, false},
                {"se planta con 19 o mas", 19, true, true, false, false},
                {"no toca la mano y se rinde", 17, false, false, true, false},
        };
        for (int q = 0; q < filas.length; q++) {
            Object[] x = filas[q];
            JuegoAzarArnes.Cerebro c = JuegoAzarArnes.jugador((String) x[0], (Integer) x[1], (Boolean) x[2], (Boolean) x[3], (Boolean) x[4], (Boolean) x[5]);
            StringBuilder sb = new StringBuilder("| " + c.nombre() + " |");
            double veterano = 0;
            for (int nivel : NIVELES) {
                JuegoAzarArnes.Cuenta k = new JuegoAzarArnes.Serie().nivel(nivel).humano(c).semilla(65000000L + nivel * 1000003L + q * 7919L).jugar(partidas);
                sb.append(f(" %.1f %% |", k.porcentaje()));
                if (nivel == JuegoRival.VETERANO) veterano = k.ganadas / (double) k.partidas;
            }
            sb.append(f(" %.1f %% |", 100 * JuegoAzarArnes.perderAlMenos(10, 11, veterano)));
            out.println(sb);
            out.flush();
        }
        out.println();
    }

    // ------------------------------------------------------------------ potencia: ¿se notaria una trampa?

    private void potencia() {
        int partidas = n;
        out.println("## ¿Notarian estas cuentas una trampa?");
        out.println();
        out.println(f("Trampa de prueba (solo en el arnes): cada vez que el veterano va a robar con 15 o mas, con cierta probabilidad le sale la carta "
                + "mas baja que le queda en el mazo. %d partidas por fila contra la referencia. Las tres ultimas columnas son las cuentas que vigila "
                + "JuegoAzarTest (con 2500 partidas): saltan con p < 0.0001 o |z| > 4.", partidas));
        out.println();
        out.println("| trampa | gana el jugador | robos del rival con 15-19 | se pasa | esperable de su mazo | z de pasarse | p de 15-19 contra su mazo | p de 11-14 frente a 15-19 |");
        out.println("|---|---|---|---|---|---|---|---|");
        double[] cuantas = {0, 0, 0, 0.05, 0.10, 0.20, 0.40};
        for (int k = 0; k < cuantas.length; k++) {
            double cuanta = cuantas[k];
            // (tres filas limpias con semillas distintas, para ver cuanto baila una p sin trampa; las amanadas, con las de la primera)
            JuegoAzarArnes.Cuenta c = JuegoAzarArnes.serieAmanada(JuegoRival.VETERANO, JuegoAzarArnes.REFERENCIA, partidas, cuanta, k < 3 ? 45000000L + k * 1000003L : 45000000L);
            long d = 0, ps = 0;
            double e = 0;
            for (int t = 15; t <= 19; t++) {
                d += c.desde[R][t];
                ps += c.pasa[R][t];
                e += c.pasaEsperado[R][t];
            }
            double x1 = JuegoAzarArnes.ji2(c.porTramo[R][2], c.esperadosTramo[R][2], 1, 10);
            double x2 = JuegoAzarArnes.ji2DosMuestras(c.porTramo[R][1], c.porTramo[R][2], 1, 10);
            out.println(f("| %s | %.1f %% | %d | %.1f %% | %.1f %% | %+.1f | %s | %s |", cuanta == 0 ? "ninguna (semillas " + (k + 1) + ")" : f("%.0f %% de esos robos", 100 * cuanta),
                    c.porcentaje(), d, 100.0 * ps / d, 100 * e / d,
                    JuegoAzarArnes.z(ps, e, d), p(JuegoAzarArnes.valorP(x1, 9)), p(JuegoAzarArnes.valorP(x2, 9))));
            out.flush();
        }
        out.println();
    }

    // ------------------------------------------------------------------ propuesta

    /**
     * Los ajustes propuestos para un rival mas amable (NO aplicados al juego; ver ENTREGA/NOTAS.md). Solo cambian los
     * mazos laterales del rival, tres constantes de JuegoRival: cartas mas bajas, con las que tiene menos veces "la
     * carta justa". Su forma de jugar no se toca.
     */
    static JuegoRivalAjustable.Ajuste propuesto(int nivel) {
        JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(nivel);
        if (nivel == JuegoRival.APRENDIZ) a.mazo = "p1,p1,p1,p2,p2,p2,p3,p3,p3,p4";
        else if (nivel == JuegoRival.VETERANO) a.mazo = "p1,p1,p1,p2,p2,p2,p3,p3,n2,n3";
        else a.mazo = "d2,d3,d4,p1,p1,p2,p3,p4,p5,p6";
        a.nombre += " propuesto";
        return a;
    }

    /**
     * La otra forma de llegar a lo mismo, tocando el juego del rival y no sus cartas: el aprendiz se planta con 14 en
     * vez de con 16, y el veterano, contra un plantado, roba antes de gastar carta mientras tenga 17 o menos (hoy,
     * 10 o menos). El maestro, igual que en {@link #propuesto}.
     */
    static JuegoRivalAjustable.Ajuste propuestoPorReglas(int nivel) {
        JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(nivel);
        if (nivel == JuegoRival.APRENDIZ) a.planta = 14;
        else if (nivel == JuegoRival.VETERANO) a.roboGratisHasta = 17;
        else a.mazo = "d2,d3,d4,p1,p1,p2,p3,p4,p5,p6";
        a.nombre += " por reglas";
        return a;
    }

    private void propuesta() {
        int partidas = 2 * n;
        out.println("## Propuesta: un rival mas amable (sin aplicar)");
        out.println();
        out.println(f("Medido sobre JuegoRivalAjustable (la copia del rival con los numeros a la vista), %d partidas por casilla con semillas que no se "
                + "usaron para elegir los ajustes. \"hoy\" es la misma copia con los ajustes de fabrica (decide exactamente como JuegoRival). "
                + "Entre corchetes, el intervalo del 95 %%.", partidas));
        out.println();
        out.println("Paquete A, solo mazos laterales (el recomendado):");
        out.println();
        for (int nivel : NIVELES) out.println("- " + propuesto(nivel));
        out.println();
        out.println("Paquete B, por reglas (umbral de plantarse y cuando gasta cartas):");
        out.println();
        for (int nivel : NIVELES) out.println("- " + propuestoPorReglas(nivel));
        out.println();
        out.println("| jugador | aprendiz: hoy | A (mazos) | B (reglas) | veterano: hoy | A (mazos) | B (reglas) | maestro: hoy | A y B (mazo) |");
        out.println("|---|---|---|---|---|---|---|---|---|");
        JuegoAzarArnes.Cerebro[] js = JuegoAzarArnes.jugadores();
        JuegoAzarArnes.Cuenta[][] contraCorriente = new JuegoAzarArnes.Cuenta[3][2];
        for (int q = 0; q < js.length; q++) {
            StringBuilder sb = new StringBuilder("| " + js[q].nombre() + " |");
            for (int nivel : NIVELES) {
                long semilla = 120000000L + nivel * 1000003L + q * 7919L;
                JuegoAzarArnes.Cuenta hoy = cuenta(js[q], nivel, JuegoRivalAjustable.deFabrica(nivel), partidas, semilla);
                JuegoAzarArnes.Cuenta des = cuenta(js[q], nivel, propuesto(nivel), partidas, semilla + 500000);
                double[] w = JuegoAzarArnes.wilson(des.ganadas, des.partidas);
                sb.append(f(" %.1f %% | **%.1f %%** [%.1f - %.1f] |", hoy.porcentaje(), des.porcentaje(), 100 * w[0], 100 * w[1]));
                if (nivel != JuegoRival.MAESTRO) {
                    JuegoAzarArnes.Cuenta reg = cuenta(js[q], nivel, propuestoPorReglas(nivel), partidas, semilla + 900000);
                    w = JuegoAzarArnes.wilson(reg.ganadas, reg.partidas);
                    sb.append(f(" %.1f %% [%.1f - %.1f] |", reg.porcentaje(), 100 * w[0], 100 * w[1]));
                }
                if (js[q] == JuegoAzarArnes.CORRIENTE) {
                    contraCorriente[nivel][0] = hoy;
                    contraCorriente[nivel][1] = des;
                }
            }
            out.println(sb);
            out.flush();
        }
        out.println();
        out.println("Lo que cambia a la vista con el paquete A (contra el jugador corriente, por cada 100 rondas):");
        out.println();
        out.println("| nivel | | rondas por partida | el rival acaba con 20 | clava 20 con carta | se salva con carta | supera a un plantado con carta | el rival se pasa | empates |");
        out.println("|---|---|---|---|---|---|---|---|---|");
        for (int nivel : NIVELES) {
            for (int k = 0; k < 2; k++) {
                JuegoAzarArnes.Cuenta c = contraCorriente[nivel][k];
                double r100 = 100.0 / c.rondas;
                out.println(f("| %s | %s | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f |", NOMBRES[nivel], k == 0 ? "hoy" : "propuesto", c.rondas / (double) c.partidas,
                        c.rondasConVeinte[R] * r100, c.conCartaVeinte[R] * r100, c.conCartaSalva[R] * r100, c.conCartaSupera[R] * r100, c.pasadas[R] * r100,
                        c.rondasDe[2] * r100));
            }
        }
        out.println();
        out.println("Otras formas de mover cada nivel (gana el corriente / gana la referencia):");
        out.println();
        out.println("| nivel | ajuste | corriente | referencia |");
        out.println("|---|---|---|---|");
        List<JuegoRivalAjustable.Ajuste> otras = new ArrayList<>();
        JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        otras.add(a.copia());
        for (String mazo : new String[] {"p1,p1,p1,p2,p2,p2,p3,p3,p4,p5", "p1,p1,p1,p2,p2,p2,p3,p3,p3,p4", "p1,p1,p1,p1,p2,p2,p2,p3,p3,p4"}) {
            a.mazo = mazo;
            otras.add(a.copia());
        }
        a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        a.planta = 15;
        otras.add(a.copia());
        a.planta = 14;
        otras.add(a.copia());
        a.dudaMenos = 2;
        otras.add(a.copia());
        a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        a.supera = false;
        otras.add(a.copia());
        a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        a.clava = false;
        otras.add(a.copia());
        a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
        otras.add(a.copia());
        for (String mazo : new String[] {"p1,p1,p1,p2,p2,p2,p3,p3,n2,n3", "p1,p1,p1,p1,p2,p2,p2,p3,n2,n3", "p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", "p1,p2,p3,p4,p5,p6,n1,n2,n3,n4"}) {
            a.mazo = mazo;
            otras.add(a.copia());
        }
        a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
        for (int gratis : new int[] {16, 17, 18, 19}) {
            a.roboGratisHasta = gratis;
            otras.add(a.copia());
        }
        a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
        a.planta = 16;
        otras.add(a.copia());
        a.planta = 15;
        otras.add(a.copia());
        a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
        a.cercaDesde = 99;
        otras.add(a.copia());
        a = JuegoRivalAjustable.deFabrica(JuegoRival.MAESTRO);
        otras.add(a.copia());
        for (String mazo : new String[] {"d2,d3,d4,p1,p1,p2,p3,p4,p5,p6", "d2,d3,p1,p2,p3,p4,p4,p5,p6,n3", "d3,d4,p1,p2,p2,p3,p4,p5,p6,n2", "d2,p1,p2,p3,p3,p4,p4,p5,p6,n3"}) {
            a.mazo = mazo;
            otras.add(a.copia());
        }
        a = JuegoRivalAjustable.deFabrica(JuegoRival.MAESTRO);
        a.coste = 0.6f;
        otras.add(a.copia());
        for (int k = 0; k < otras.size(); k++) {
            JuegoRivalAjustable.Ajuste x = otras.get(k);
            int nivel = x.calculado ? JuegoRival.MAESTRO : x.afinado ? JuegoRival.VETERANO : JuegoRival.APRENDIZ;
            int np = nivel == JuegoRival.MAESTRO ? n : partidas;
            out.println(f("| %s | %s | %.1f %% | %.1f %% |", NOMBRES[nivel], x.toString().replace(NOMBRES[nivel] + " ", ""),
                    contra(JuegoAzarArnes.CORRIENTE, nivel, x, np, 130000000L + k * 7919L), contra(JuegoAzarArnes.REFERENCIA, nivel, x, np, 131000000L + k * 7919L)));
            out.flush();
        }
        out.println();
        out.println("Y para quien no usa la mano, contra el aprendiz (ningun ajuste razonable del rival arregla eso):");
        out.println();
        out.println("| el aprendiz... | corriente | novato | nunca usa la mano |");
        out.println("|---|---|---|---|");
        JuegoRivalAjustable.Ajuste[] blandos = new JuegoRivalAjustable.Ajuste[4];
        blandos[0] = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        blandos[0].nombre = "de hoy";
        blandos[1] = propuesto(JuegoRival.APRENDIZ);
        blandos[1].nombre = "propuesto (paquete A)";
        blandos[2] = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        blandos[2].clava = false;
        blandos[2].nombre = "que no gasta carta para clavar 20";
        blandos[3] = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
        blandos[3].clava = false;
        blandos[3].supera = false;
        blandos[3].nombre = "que no usa su mano nunca";
        for (int k = 0; k < blandos.length; k++) {
            out.println(f("| %s | %.1f %% | %.1f %% | %.1f %% |", blandos[k].nombre,
                    contra(JuegoAzarArnes.CORRIENTE, 0, blandos[k], partidas, 140000000L + k * 7919L),
                    contra(JuegoAzarArnes.NOVATO, 0, blandos[k], partidas, 141000000L + k * 7919L),
                    contra(JuegoAzarArnes.SIN_MANO, 0, blandos[k], partidas, 142000000L + k * 7919L)));
        }
        out.println();
    }

    private static JuegoAzarArnes.Cuenta cuenta(JuegoAzarArnes.Cerebro jugador, int nivel, JuegoRivalAjustable.Ajuste a, int partidas, long semilla) {
        JuegoRivalAjustable rival = new JuegoRivalAjustable(a);
        return new JuegoAzarArnes.Serie().nivel(nivel).humano(jugador).rival(rival).mazoRival(rival.mazoLateral()).semilla(semilla).jugar(partidas);
    }

    /** Los finalistas del barrido, con mas partidas. */
    private void candidatos() {
        int partidas = n;
        JuegoAzarArnes.Cerebro cor = JuegoAzarArnes.CORRIENTE, ref = JuegoAzarArnes.REFERENCIA;
        String que = System.getProperty("azar.busca", "aprendiz,veterano,maestro");
        if (que.contains("aprendiz")) {
            out.println("### candidatos del aprendiz (corriente / referencia)");
            int[][] v = {{16, 1, 1, 1}, {15, 1, 1, 1}, {14, 1, 1, 1}, {14, 0, 0, 1}, {14, 2, 1, 1}, {15, 2, 1, 1}, {16, 1, 1, 0}, {13, 1, 1, 1}};
            for (int[] x : v) {
                JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
                a.planta = x[0];
                a.dudaMenos = x[1];
                a.dudaMas = x[2];
                a.supera = x[3] == 1;
                out.println(f("%.1f / %.1f  %s", contra(cor, 0, a, partidas, 96000000L), contra(ref, 0, a, partidas, 97000000L), a));
                out.flush();
            }
        }
        if (que.contains("veterano")) {
            out.println("### candidatos del veterano (corriente / referencia)");
            for (int gratis : new int[] {10, 14, 15, 16, 17, 18, 19}) {
                JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
                a.roboGratisHasta = gratis;
                out.println(f("%.1f / %.1f  %s", contra(cor, 1, a, partidas, 96000000L), contra(ref, 1, a, partidas, 97000000L), a));
                out.flush();
            }
            JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
            a.planta = 16;
            a.roboGratisHasta = 17;
            out.println(f("%.1f / %.1f  %s", contra(cor, 1, a, partidas, 96000000L), contra(ref, 1, a, partidas, 97000000L), a));
            a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
            a.planta = 15;
            out.println(f("%.1f / %.1f  %s", contra(cor, 1, a, partidas, 96000000L), contra(ref, 1, a, partidas, 97000000L), a));
            for (String mazo : new String[] {"p1,p2,p3,p4,p5,p6,n1,n2,n3,n4", "p1,p2,p3,p4,p5,p5,p6,p6,n2,n3", "p2,p2,p4,p4,p5,p5,p6,p6,n2,n3",
                    "p3,p3,p4,p4,p5,p5,p6,p6,n2,n3", "p1,p1,p2,p2,p5,p5,p6,p6,n2,n3", "p1,p1,p1,p2,p2,p2,p3,p3,n2,n3", "p1,p1,p1,p1,p2,p2,p2,p3,n2,n3",
                    "p4,p4,p5,p5,p5,p6,p6,p6,n2,n3", "p1,p1,p2,p2,p3,p3,n1,n2,n3,n4", "p1,p2,p3,p4,n1,n1,n2,n2,n3,n3"}) {
                a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
                a.mazo = mazo;
                out.println(f("%.1f / %.1f  %s", contra(cor, 1, a, partidas, 96000000L), contra(ref, 1, a, partidas, 97000000L), a));
            }
            for (String mazo : new String[] {"p1,p1,p1,p2,p2,p2,p3,p3,p4,p5", "p1,p1,p1,p1,p2,p2,p2,p3,p3,p4", "p1,p1,p1,p2,p2,p2,p3,p3,p3,p4"}) {
                a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
                a.mazo = mazo;
                out.println(f("%.1f / %.1f  %s", contra(cor, 0, a, partidas, 96000000L), contra(ref, 0, a, partidas, 97000000L), a));
            }
        }
        if (que.contains("maestro")) {
            out.println("### candidatos del maestro (corriente / referencia)");
            String[] mazos = {"d2,d3,d4,p1,p2,p3,p4,p5,p6,n3", "d2,d3,d4,p1,p1,p2,p3,p4,p5,p6", "d2,d3,p1,p2,p3,p4,p4,p5,p6,n3", "d2,d4,p1,p2,p3,p3,p4,p5,p6,n3",
                    "d3,d4,p1,p2,p2,p3,p4,p5,p6,n2", "d2,d3,p1,p2,p3,p4,p5,p6,n2,n3", "d2,d3,d4,p1,p2,p3,p4,p5,p6,n1"};
            for (String mazo : mazos) {
                JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.MAESTRO);
                a.mazo = mazo;
                out.println(f("%.1f / %.1f  %s", contra(cor, 2, a, partidas, 96000000L), contra(ref, 2, a, partidas, 97000000L), a));
                out.flush();
            }
        }
    }

    /** Barrido de ajustes (para elegir la propuesta): gana el corriente / gana la referencia, por cada variante. */
    private void busca() {
        int partidas = n;
        String que = System.getProperty("azar.busca", "aprendiz,veterano,maestro");
        JuegoAzarArnes.Cerebro cor = JuegoAzarArnes.CORRIENTE, ref = JuegoAzarArnes.REFERENCIA;
        if (que.contains("aprendiz")) {
            out.println("### barrido del aprendiz (corriente / referencia)");
            String[] mazos = {"p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", "p1,p1,p1,p2,p2,p2,p3,p3,p4,p5", "p1,p1,p1,p1,p2,p2,p2,p3,p3,p4", "p1,p1,p2,p2,p3,p3,p4,p5,p5,p6"};
            for (String mazo : mazos) {
                for (int planta = 14; planta <= 18; planta++) {
                    for (int duda = 0; duda <= 2; duda++) {
                        for (int modo = 0; modo < 4; modo++) {
                            JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.APRENDIZ);
                            a.mazo = mazo;
                            a.planta = planta;
                            a.dudaMenos = duda == 2 ? 2 : duda;
                            a.dudaMas = duda == 2 ? 1 : duda;
                            a.clava = (modo & 1) == 0;
                            a.supera = (modo & 2) == 0;
                            out.println(f("%.1f / %.1f  %s", contra(cor, 0, a, partidas, 90000000L), contra(ref, 0, a, partidas, 91000000L), a));
                        }
                    }
                }
            }
        }
        if (que.contains("veterano")) {
            out.println("### barrido del veterano (corriente / referencia)");
            String[] mazos = {"p1,p1,p2,p2,p3,p3,p4,p4,n2,n3", "p1,p1,p2,p2,p3,p3,p4,p4,p5,n2"};
            for (String mazo : mazos) {
                for (int planta = 15; planta <= 17; planta++) {
                    for (int duda = 0; duda <= 1; duda++) {
                        for (int gratis : new int[] {10, 13, 15, 99}) {
                            for (int modo = 0; modo < 4; modo++) {
                                JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.VETERANO);
                                a.mazo = mazo;
                                a.planta = planta;
                                a.dudaMenos = duda;
                                a.dudaMas = duda;
                                a.roboGratisHasta = gratis;
                                a.cercaDesde = (modo & 1) == 0 ? 14 : 99;
                                a.clava = (modo & 2) == 0;
                                if (a.cercaDesde < 99 && a.cercaDesde >= planta) continue;
                                out.println(f("%.1f / %.1f  %s", contra(cor, 1, a, partidas, 92000000L), contra(ref, 1, a, partidas, 93000000L), a));
                            }
                        }
                    }
                }
            }
        }
        if (que.contains("maestro")) {
            out.println("### barrido del maestro (corriente / referencia)");
            String[] mazos = {"d2,d3,d4,p1,p2,p3,p4,p5,p6,n3", "d2,d3,p1,p2,p3,p4,p4,p5,p6,n3", "d2,d3,p1,p2,p3,p4,p5,p6,n2,n3", "d2,d4,p1,p2,p3,p3,p4,p5,p6,n3",
                    "d2,d3,d4,p1,p1,p2,p3,p4,p5,p6", "d1,d2,d3,p1,p2,p3,p4,p5,p6,n3", "d3,d4,p1,p2,p2,p3,p4,p5,p6,n2", "d2,p1,p2,p3,p3,p4,p4,p5,p6,n3"};
            float[] costes = {0.4f, 0.6f, 0.25f};
            for (String mazo : mazos) {
                for (float coste : costes) {
                    JuegoRivalAjustable.Ajuste a = JuegoRivalAjustable.deFabrica(JuegoRival.MAESTRO);
                    a.mazo = mazo;
                    a.coste = coste;
                    out.println(f("%.1f / %.1f  %s", contra(cor, 2, a, partidas, 94000000L), contra(ref, 2, a, partidas, 95000000L), a));
                    out.flush();
                }
            }
        }
    }

    /** Porcentaje de partidas que gana ese jugador contra un rival con esos ajustes. */
    static double contra(JuegoAzarArnes.Cerebro jugador, int nivel, JuegoRivalAjustable.Ajuste a, int partidas, long semilla) {
        JuegoRivalAjustable rival = new JuegoRivalAjustable(a);
        return new JuegoAzarArnes.Serie().nivel(nivel).humano(jugador).rival(rival).mazoRival(rival.mazoLateral()).semilla(semilla).jugar(partidas).porcentaje();
    }
}
