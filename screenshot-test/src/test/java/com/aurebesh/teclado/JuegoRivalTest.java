package com.aurebesh.teclado;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static com.aurebesh.teclado.JuegoArnes.H;
import static com.aurebesh.teclado.JuegoArnes.R;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * El rival del juego de cartas ({@link JuegoRival}): juega con sentido en los tres niveles (no se planta perdiendo, clava
 * 20, se salva con negativas y dobles, no tira cartas, cierra la mesa), nunca hace una jugada ilegal y su dificultad
 * crece con el nivel.
 *
 * <p>La dificultad se mide con 3000 partidas por nivel contra el jugador de referencia ({@link JuegoArnes#referencia})
 * con el mazo de fabrica. Medido al ajustar los niveles (60000 partidas por nivel): gana el 59,0 % contra el
 * aprendiz, el 49,0 % contra el veterano y el 39,3 % contra el maestro; con cuatro positivas cambiadas por dos
 * negativas y dos dobles (30000 partidas), el 64,6 %, el 56,3 % y el 45,5 %. Las pruebas afirman rangos con holgura
 * alrededor de eso; con las semillas fijas el resultado es siempre el mismo mientras no se toque el motor.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class JuegoRivalTest {

    private static final int PARTIDAS = 3000;
    private static final int[] NIVELES = {JuegoRival.APRENDIZ, JuegoRival.VETERANO, JuegoRival.MAESTRO};
    private static final String[] NOMBRES = {"aprendiz", "veterano", "maestro"};

    private static final int CARTA = JuegoPartida.Jugada.CARTA;
    private static final int TERMINAR = JuegoPartida.Jugada.TERMINAR;
    private static final int PLANTARSE = JuegoPartida.Jugada.PLANTARSE;

    /** Una situacion a mano: mi total y mi mano contra el total del otro, plantado o no. */
    private static JuegoRival.Situacion situacion(int total, String mano, int totalOtro, boolean otroPlantado) {
        JuegoRival.Situacion s = new JuegoRival.Situacion();
        s.total = total;
        s.enMesa = 3;
        s.totalOtro = totalOtro;
        s.enMesaOtro = 3;
        s.otroPlantado = otroPlantado;
        List<JuegoCarta> cartas = JuegoCarta.leerLista(mano);
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            if (i < cartas.size()) s.mano[i] = cartas.get(i);
            else { s.mano[i] = JuegoCarta.positiva(1); s.usada[i] = true; }   // hueco ya gastado
        }
        s.manoOtro = 4;
        return s;
    }

    /** Lo que decide ese nivel; preguntado varias veces, por si el azar del aprendiz cambiara la respuesta. */
    private static JuegoPartida.Jugada decide(int nivel, JuegoRival.Situacion s) {
        Random azar = new Random(99);   // uno solo y muchas tiradas: los primeros numeros de semillas vecinas se parecen
        JuegoPartida.Jugada primera = JuegoRival.decidir(nivel, s, azar);
        for (int i = 0; i < 40; i++) {
            JuegoPartida.Jugada otra = JuegoRival.decidir(nivel, s, azar);
            assertEquals("la decision no debe depender del azar aqui", primera.toString(), otra.toString());
        }
        return primera;
    }

    /** El total que deja la jugada (el mismo si no es una carta). */
    private static int totalTras(JuegoRival.Situacion s, JuegoPartida.Jugada j) {
        return j.tipo == CARTA ? s.total + s.mano[j.indice].efecto(j.positivo) : s.total;
    }

    // ------------------------------------------------------------------ niveles, nombres y mazos

    @Test
    public void elRivalSeLlamaOponenteYCadaNivelTieneSuMazo() {
        // Un solo nombre para los tres niveles, y traducido
        android.content.Context app = org.robolectric.RuntimeEnvironment.getApplication();
        assertEquals("Oponente", JuegoRival.nombre(app));
        assertEquals(app.getString(com.aurebesh.teclado.R.string.juego_oponente), JuegoRival.nombre(app));
        HashSet<String> mazos = new HashSet<>();
        for (int nivel : NIVELES) {
            StringBuilder firma = new StringBuilder();
            for (JuegoCarta c : JuegoRival.mazoLateral(nivel)) firma.append(c.tipo).append(':').append(c.valor).append(',');
            mazos.add(firma.toString());
            List<JuegoCarta> mazo = JuegoRival.mazoLateral(nivel);
            assertEquals(JuegoPartida.MAZO_LATERAL, mazo.size());
            int positivas = 0, negativas = 0, dobles = 0;
            for (JuegoCarta c : mazo) {
                if (c.tipo == JuegoCarta.POSITIVA) positivas++;
                else if (c.tipo == JuegoCarta.NEGATIVA) negativas++;
                else dobles++;
            }
            if (nivel == JuegoRival.APRENDIZ) {
                assertEquals("el aprendiz solo lleva positivas", 10, positivas);
            } else if (nivel == JuegoRival.VETERANO) {
                assertTrue("el veterano lleva positivas y negativas", positivas > 0 && negativas > 0);
                assertEquals(0, dobles);
            } else {
                assertTrue("el maestro lleva dobles", dobles >= 2);
            }
        }
        assertEquals("cada nivel, su mazo", 3, mazos.size());
    }

    // ------------------------------------------------------------------ jugar con sentido

    @Test
    public void porDelanteDeUnPlantadoSePlantaSinGastarCartas() {
        for (int nivel : NIVELES) {
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, situacion(18, "p2,p1,d2,n1", 17, true)).tipo);
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, situacion(12, "p2,p5,d2,n1", 11, true)).tipo);
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, situacion(19, "p1", 18, true)).tipo);   // ni para clavar 20
        }
    }

    @Test
    public void nuncaSePlantaPorDetrasDeUnPlantado() {
        for (int nivel : NIVELES) {
            for (int o = 12; o <= 20; o++) {
                for (int t = 1; t < o; t++) {
                    // sin cartas utiles: solo queda robar, aunque sea con 19 contra 20
                    JuegoPartida.Jugada j = decide(nivel, situacion(t, "", o, true));
                    assertEquals(NOMBRES[nivel] + " " + t + " contra " + o, TERMINAR, j.tipo);
                    j = decide(nivel, situacion(t, "p1,p2,d3,n4", o, true));
                    assertFalse(NOMBRES[nivel] + " " + t + " contra " + o + ": " + j, j.tipo == PLANTARSE);
                }
            }
        }
    }

    @Test
    public void conUnaCartaQueSuperaAlPlantadoLaJuegaYSePlanta() {
        for (int nivel : NIVELES) {
            JuegoRival.Situacion s = situacion(15, "p1,p4,p2,p1", 18, true);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals("la +4, que es la unica que gana", 1, j.indice);
            s.total = 19;
            s.usada[1] = true;
            s.cartaJugada = true;
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, s).tipo);

            // con una doble: en positivo
            s = situacion(16, "d3", 18, true);
            j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertTrue(j.positivo);
        }
    }

    @Test
    public void contraUnPlantadoConElTotalBajoRobaAntesDeGastarCarta() {
        // con 8 no hay riesgo: el veterano y el maestro roban; el aprendiz, mas simple, gasta la carta
        for (int nivel = JuegoRival.VETERANO; nivel <= JuegoRival.MAESTRO; nivel++) {
            assertEquals(NOMBRES[nivel], TERMINAR, decide(nivel, situacion(8, "p6,p5,p4,p3", 13, true)).tipo);
        }
    }

    @Test
    public void clavaVeinteConUnaCartaDeMano() {
        for (int nivel : NIVELES) {
            JuegoRival.Situacion s = situacion(16, "p1,p4,p3,p2", 12, false);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals(NOMBRES[nivel], 20, totalTras(s, j));
        }
        // a igualdad, una sencilla antes que una doble
        for (int nivel : NIVELES) {
            JuegoRival.Situacion s = situacion(16, "d4,p4", 12, false);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals(NOMBRES[nivel], 1, j.indice);
        }
    }

    @Test
    public void pasadoDeVeinteSeSalvaConNegativasYDobles() {
        for (int nivel : NIVELES) {
            // 23: la -4 lo deja en 19; la -1 no lo salva
            JuegoRival.Situacion s = situacion(23, "n1,n4,p2", 14, false);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals(NOMBRES[nivel], 1, j.indice);

            // 22 con una doble: en negativo, a 20
            s = situacion(22, "d2,p3", 14, false);
            j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals(0, j.indice);
            assertFalse("en negativo", j.positivo);
            assertEquals(20, totalTras(s, j));

            // con varias que salvan, la que mejor lo deja
            s = situacion(24, "n6,n4,n5", 14, false);
            j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], 20, totalTras(s, j));

            // contra un plantado con 19, la que lo supera y no la que se queda corta
            s = situacion(22, "n4,n2,n6", 19, true);
            j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], 20, totalTras(s, j));
        }
    }

    @Test
    public void noGastaCartasQueNoHacenFalta() {
        for (int nivel : NIVELES) {
            // con el total bajo y el otro jugando: robar es gratis
            assertEquals(NOMBRES[nivel], TERMINAR, decide(nivel, situacion(8, "p2,p3,p1,p4", 9, false)).tipo);
            assertEquals(NOMBRES[nivel], TERMINAR, decide(nivel, situacion(5, "d2,n3,p6,d1", 14, false)).tipo);
            // nada de restar sin estar pasado
            JuegoRival.Situacion s = situacion(18, "n2,n1,d3,n4", 12, false);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertTrue(NOMBRES[nivel] + ": " + j, j.tipo != CARTA || totalTras(s, j) > s.total);
            // y despues de jugar una, ninguna mas en el mismo turno
            s = situacion(17, "p1,p2,p3", 12, false);
            s.cartaJugada = true;
            assertTrue(NOMBRES[nivel], decide(nivel, s).tipo != CARTA);
        }
    }

    @Test
    public void nuncaSePasaDeVeinteConUnaCartaSuya() {
        Random r = new Random(11);
        for (int nivel : NIVELES) {
            for (int caso = 0; caso < 3000; caso++) {
                JuegoRival.Situacion s = alAzar(r);
                if (s.total > 20) continue;
                JuegoPartida.Jugada j = JuegoRival.decidir(nivel, s, r);
                assertTrue(NOMBRES[nivel] + ": de " + s.total + " a " + totalTras(s, j), totalTras(s, j) <= 20);
            }
        }
    }

    @Test
    public void conOchoCartasEnLaMesaCierraConUnaDeMano() {
        for (int nivel : NIVELES) {
            JuegoRival.Situacion s = situacion(14, "d5,p3,n2", 19, true);
            s.enMesa = 8;
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertTrue("la novena no puede pasarlo", totalTras(s, j) <= 20);
            assertTrue("y gasta una sencilla antes que la doble", j.indice != 0);

            // si ya gana al plantado, ni eso: se planta
            s = situacion(19, "p1,n2", 18, true);
            s.enMesa = 8;
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, s).tipo);
        }
    }

    @Test
    public void elVeteranoYElMaestroEmpatanCuandoRobarEsMalNegocio() {
        // 19 contra un plantado con 20: robar es pasarse nueve de cada diez veces; con una +1 se empata
        for (int nivel = JuegoRival.VETERANO; nivel <= JuegoRival.MAESTRO; nivel++) {
            JuegoRival.Situacion s = situacion(19, "p1,p3", 20, true);
            JuegoPartida.Jugada j = decide(nivel, s);
            assertEquals(NOMBRES[nivel], CARTA, j.tipo);
            assertEquals(20, totalTras(s, j));
        }
        // empatado con 18 contra un plantado y sin cartas: se queda con el empate
        for (int nivel : NIVELES) {
            assertEquals(NOMBRES[nivel], PLANTARSE, decide(nivel, situacion(18, "", 18, true)).tipo);
            // empatado con 11: robar no cuesta casi nada
            assertEquals(NOMBRES[nivel], TERMINAR, decide(nivel, situacion(11, "", 11, true)).tipo);
        }
    }

    @Test
    public void sePlantaSegunSuTotalMientrasElOtroJuega() {
        for (int nivel : NIVELES) {
            for (int o = 3; o <= 15; o += 4) {
                for (int t = 2; t <= 13; t++) {
                    assertEquals(NOMBRES[nivel] + " con " + t, TERMINAR, decide(nivel, situacion(t, "", o, false)).tipo);
                }
                assertEquals(NOMBRES[nivel] + " con 19", PLANTARSE, decide(nivel, situacion(19, "", o, false)).tipo);
            }
            // con 18, contra un rival al que ya no le quedan cartas de mano con las que superarlo
            JuegoRival.Situacion s = situacion(18, "", 12, false);
            s.manoOtro = 0;
            assertEquals(NOMBRES[nivel] + " con 18", PLANTARSE, decide(nivel, s).tipo);
        }
        assertEquals(PLANTARSE, decide(JuegoRival.APRENDIZ, situacion(18, "", 12, false)).tipo);
        assertEquals(PLANTARSE, decide(JuegoRival.VETERANO, situacion(18, "", 12, false)).tipo);
        // el veterano se planta justo desde 17
        assertEquals(TERMINAR, decide(JuegoRival.VETERANO, situacion(16, "", 12, false)).tipo);
        assertEquals(PLANTARSE, decide(JuegoRival.VETERANO, situacion(17, "", 12, false)).tipo);
        // el aprendiz duda entre 15 y 17: con 14 siempre sigue y con 17 siempre se planta
        Random azar = new Random(7);
        int[] plantaCon = new int[18];
        for (int i = 0; i < 400; i++) {
            assertEquals(TERMINAR, JuegoRival.decidir(JuegoRival.APRENDIZ, situacion(14, "", 12, false), azar).tipo);
            assertEquals(PLANTARSE, JuegoRival.decidir(JuegoRival.APRENDIZ, situacion(17, "", 12, false), azar).tipo);
            for (int t = 15; t <= 16; t++) {
                if (JuegoRival.decidir(JuegoRival.APRENDIZ, situacion(t, "", 12, false), azar).tipo == PLANTARSE) plantaCon[t]++;
            }
        }
        // con 15 se planta una de cada cuatro veces; con 16, tres de cada cuatro
        assertTrue("con 15: " + plantaCon[15], plantaCon[15] > 60 && plantaCon[15] < 140);
        assertTrue("con 16: " + plantaCon[16], plantaCon[16] > 260 && plantaCon[16] < 340);
    }

    /** Plantarse con menos de lo que el otro ya tiene en la mesa es darle la ronda, siga jugando o no. */
    @Test
    public void elVeteranoYElMaestroNoSePlantanPorDebajoDelOtroAunqueSigaJugando() {
        String[] manos = {"", "p1,p2,p3,p4", "n2,n4,d2,d4", "p6,d3,n1,p1"};
        for (int nivel : new int[] {JuegoRival.VETERANO, JuegoRival.MAESTRO}) {
            for (int o = 1; o <= 19; o++) {
                for (int t = 0; t < o; t++) {
                    for (String mano : manos) {
                        for (int manoOtro = 0; manoOtro <= 4; manoOtro += 2) {
                            JuegoRival.Situacion s = situacion(t, mano, o, false);
                            s.manoOtro = manoOtro;
                            JuegoPartida.Jugada j = decide(nivel, s);
                            assertFalse(NOMBRES[nivel] + " con " + t + " contra " + o + " (" + mano + "): " + j, j.tipo == PLANTARSE);
                        }
                    }
                }
            }
        }
        // con lo mismo o por delante, el veterano se sigue plantando como siempre (el maestro lo calcula cada vez)
        assertEquals(PLANTARSE, decide(JuegoRival.VETERANO, situacion(19, "", 19, false)).tipo);
        assertEquals(PLANTARSE, decide(JuegoRival.VETERANO, situacion(19, "", 18, false)).tipo);
        assertEquals(PLANTARSE, decide(JuegoRival.MAESTRO, situacion(19, "", 15, false)).tipo);
        // con 18 y el otro en 19 sin plantar, terminan el turno: es el otro quien tiene que robar
        assertEquals(TERMINAR, decide(JuegoRival.VETERANO, situacion(18, "", 19, false)).tipo);
        assertEquals(TERMINAR, decide(JuegoRival.MAESTRO, situacion(18, "", 19, false)).tipo);
        // el aprendiz se planta al llegar a su numero sin mirar la mesa de enfrente: es una de las maneras de ganarle
        assertEquals(PLANTARSE, decide(JuegoRival.APRENDIZ, situacion(18, "", 19, false)).tipo);
    }

    @Test
    public void elVeteranoSeAcercaConUnaCartaEnLaZonaMala() {
        // 15 con el otro jugando: plantarse es poco y robar es pasarse la mitad de las veces; con la +4 se queda en 19
        JuegoRival.Situacion s = situacion(15, "p1,p4,p2", 9, false);
        JuegoPartida.Jugada j = decide(JuegoRival.VETERANO, s);
        assertEquals(CARTA, j.tipo);
        assertEquals(19, totalTras(s, j));
        // con 12 todavia no
        assertEquals(TERMINAR, decide(JuegoRival.VETERANO, situacion(12, "p1,p4,p2,p6", 9, false)).tipo);
    }

    @Test
    public void elMaestroGuardaLasCartasHastaQueDecidenAlgo() {
        // con 18, el otro en 8 y ya sin cartas de mano: gastar una +1 para quedarse en 19 no compensa
        JuegoRival.Situacion s = situacion(18, "p1,d1", 8, false);
        s.manoOtro = 0;
        assertEquals(PLANTARSE, decide(JuegoRival.MAESTRO, s).tipo);
        // la misma mesa en la ronda que decide la partida para los dos: ya no hay nada que guardar
        s.rondasMias = 2;
        s.rondasOtro = 2;
        JuegoPartida.Jugada j = decide(JuegoRival.MAESTRO, s);
        assertEquals(CARTA, j.tipo);
        assertEquals("y gasta la sencilla, no la doble", 0, j.indice);
        assertEquals(19, totalTras(s, j));
        // con 10 y el otro en 9: ni se planta ni tira una +2 o una +3 para quedarse corto
        assertEquals(TERMINAR, decide(JuegoRival.MAESTRO, situacion(10, "p2,p3", 9, false)).tipo);
    }

    // ------------------------------------------------------------------ jugadas legales

    /** Una situacion cualquiera de las que se dan jugando (y alguna mas rara). */
    private static JuegoRival.Situacion alAzar(Random r) {
        JuegoRival.Situacion s = new JuegoRival.Situacion();
        s.total = 1 + r.nextInt(r.nextInt(4) == 0 ? 29 : 20);
        s.enMesa = 1 + r.nextInt(8);
        s.otroPlantado = r.nextBoolean();
        s.totalOtro = s.otroPlantado ? 5 + r.nextInt(16) : r.nextInt(20);
        s.enMesaOtro = r.nextInt(9);
        s.cartaJugada = r.nextInt(4) == 0;
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            s.mano[i] = JuegoCarta.de(r.nextInt(3), 1 + r.nextInt(6));
            s.usada[i] = r.nextInt(3) == 0;
        }
        s.rondasMias = r.nextInt(3);
        s.rondasOtro = r.nextInt(3);
        s.manoOtro = r.nextInt(5);
        return s;
    }

    @Test
    public void nuncaDevuelveUnaJugadaIlegal() {
        Random r = new Random(2718);
        int cartas = 0;
        for (int nivel : NIVELES) {
            for (int caso = 0; caso < 20000; caso++) {
                JuegoRival.Situacion s = alAzar(r);
                JuegoPartida.Jugada j = JuegoRival.decidir(nivel, s, r);
                assertNotNull(j);
                String donde = NOMBRES[nivel] + " total " + s.total + " otro " + s.totalOtro + (s.otroPlantado ? "P" : "") + ": " + j;
                if (j.tipo == CARTA) {
                    cartas++;
                    assertFalse(donde + " (ya habia jugado carta)", s.cartaJugada);
                    assertTrue(donde, j.indice >= 0 && j.indice < JuegoPartida.MANO);
                    assertFalse(donde + " (carta gastada)", s.usada[j.indice]);
                } else {
                    assertTrue(donde, j.tipo == TERMINAR || j.tipo == PLANTARSE);
                }
                // y con sentido: no se planta perdiendo ni pasado, y por delante de un plantado se planta
                if (j.tipo == PLANTARSE) {
                    assertTrue(donde, s.total <= 20);
                    assertFalse(donde, s.otroPlantado && s.total < s.totalOtro);
                }
                if (s.total < 20 && s.otroPlantado && s.total > s.totalOtro) assertEquals(donde, PLANTARSE, j.tipo);
            }
        }
        assertTrue("el barrido incluye jugadas de carta", cartas > 3000);
    }

    // ------------------------------------------------------------------ partidas enteras y dificultad

    /** Juega una serie contra ese nivel; devuelve el porcentaje de victorias de la referencia. */
    private static double serie(int nivel, List<JuegoCarta> mazoReferencia, long semilla) {
        int ganadas = 0;
        for (int k = 0; k < PARTIDAS; k++) {
            JuegoPartida p = JuegoPartida.nueva(nivel, mazoReferencia, new Random(semilla + k));
            int pasos = JuegoArnes.jugarEntera(p);
            assertTrue(NOMBRES[nivel] + ": la partida " + k + " no acaba", pasos > 0);
            assertEquals(NOMBRES[nivel] + ": jugada ilegal del rival en la partida " + k, 0, p.jugadasIlegales());
            assertTrue(p.terminada());
            int g = p.ganador();
            assertTrue(g == H || g == R);
            assertEquals(3, p.rondasGanadas(g));
            assertTrue(p.rondasGanadas(1 - g) < 3);
            assertTrue(p.ronda() >= 3);
            if (g == H) ganadas++;
        }
        return 100.0 * ganadas / PARTIDAS;
    }

    @Test
    public void tresMilPartidasPorNivelSinJugadasIlegalesYConDificultadCreciente() {
        List<JuegoCarta> fabrica = JuegoCarta.deFabrica();
        double aprendiz = serie(JuegoRival.APRENDIZ, fabrica, 5000);
        double veterano = serie(JuegoRival.VETERANO, fabrica, 5000);
        double maestro = serie(JuegoRival.MAESTRO, fabrica, 5000);
        System.out.println(String.format("Juego de cartas, referencia con el mazo de fabrica: gana %.1f %% al aprendiz, %.1f %% al veterano, %.1f %% al maestro",
                aprendiz, veterano, maestro));
        // objetivos: 55-65, 45-55 y 35-45; medido con 60000 partidas por nivel: 59,0 / 49,0 / 39,3
        assertTrue("aprendiz: " + aprendiz, aprendiz >= 54 && aprendiz <= 66);
        assertTrue("veterano: " + veterano, veterano >= 44 && veterano <= 56);
        assertTrue("maestro: " + maestro, maestro >= 34 && maestro <= 46);
        assertTrue("el veterano es claramente mas dificil que el aprendiz", aprendiz - veterano >= 5);
        assertTrue("el maestro es claramente mas dificil que el veterano", veterano - maestro >= 5);
    }

    @Test
    public void comprarCartasSirveDeAlgo() {
        // la referencia cambia +1, +2, +3 y +4 por -2, -4, ±2 y ±4
        List<JuegoCarta> fabrica = JuegoCarta.deFabrica();
        List<JuegoCarta> mejorado = JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
        StringBuilder informe = new StringBuilder("Juego de cartas, referencia con 2 negativas y 2 dobles:");
        for (int nivel : NIVELES) {
            double antes = serie(nivel, fabrica, 9000);
            double despues = serie(nivel, mejorado, 9000);
            informe.append(String.format(" %s %.1f %% -> %.1f %%;", NOMBRES[nivel], antes, despues));
            // medido con 30000 partidas por serie: +5,5 / +7,3 / +6,2 puntos
            assertTrue(NOMBRES[nivel] + ": " + antes + " -> " + despues, despues - antes >= 2);
        }
        System.out.println(informe);
    }
}
