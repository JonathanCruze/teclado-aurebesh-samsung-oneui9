package com.aurebesh.teclado;

import android.app.Application;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static com.aurebesh.teclado.JuegoAzarArnes.H;
import static com.aurebesh.teclado.JuegoAzarArnes.NIVELES;
import static com.aurebesh.teclado.JuegoAzarArnes.NOMBRES;
import static com.aurebesh.teclado.JuegoAzarArnes.R;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El azar del juego de cartas es limpio y el rival no ve nada que no deba. Es la guardia permanente de la auditoria del
 * azar (las tablas largas las saca JuegoAzarMedidas): con miles de partidas del motor de verdad comprueba que
 * <ul>
 * <li>los robos del mazo principal se reparten por igual entre los diez valores, para el jugador y para el rival, y
 *     no dependen del total que se lleva (quien esta en 15-19 no roba distinto de quien esta en 11-14);</li>
 * <li>las manos salen al azar del mazo lateral, igual para los dos, y el rival tiene "la carta justa" tantas veces
 *     como da su mazo lateral, ni una mas;</li>
 * <li>el rival decide lo mismo sea cual sea el orden oculto de los dos mazos y la mano del jugador: su jugada sale
 *     solo de lo que hay a la vista ({@link JuegoRival.Situacion}), y del azar que recibe solo usa la duda del
 *     aprendiz;</li>
 * <li>dos partidas con semillas distintas no reparten igual, la app no usa una semilla fija, y guardar y recuperar
 *     en cualquier punto no cambia ni repite un solo robo;</li>
 * <li>tocando la interfaz, la partida es paso a paso la misma que da el motor a solas.</li>
 * </ul>
 * Las semillas son fijas: el resultado es siempre el mismo mientras no se toque el motor ni el rival. Los umbrales
 * (p &gt; 0,0001 y |z| &lt; 4 en unas setenta cuentas) casi nunca saltan con un azar limpio, aunque un cambio en el juego
 * lleve las partidas por otro camino, y si cazan una trampa pequena: que al rival le saliera la carta buena una de
 * cada diez veces que roba con 15 o mas da |z| &gt; 7 ({@link #unRivalQueMiraraSuMazoOUnosRobosAmanadosSeNotarian}).
 *
 * <p>No afirma porcentajes de victoria (eso es de JuegoRivalTest), asi que sigue valiendo si se retoca la dificultad.
 * Lo unico atado al rival de hoy es {@link #laCopiaAjustableDeFabricaJuegaIgualQueElRivalDelJuego}: si se cambian las
 * reglas de JuegoRival hay que llevar el mismo cambio a JuegoRivalAjustable (los mazos laterales los lee del juego).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoAzarTest {

    private static final int PARTIDAS = 2500;
    private static final double P_MIN = 0.0001;
    private static final double Z_MAX = 4;

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = null;
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    private static double p(double ji2, int gl) { return JuegoAzarArnes.valorP(ji2, gl); }

    private static long suma(long[] a, int desde, int hasta) {
        long s = 0;
        for (int i = desde; i <= hasta; i++) s += a[i];
        return s;
    }

    // ------------------------------------------------------------------ los robos

    @Test
    public void losRobosSeRepartenPorIgualParaLosDosYNoDependenDelTotal() {
        JuegoAzarArnes.Cuenta todo = new JuegoAzarArnes.Cuenta();
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cuenta c = new JuegoAzarArnes.Serie().nivel(nivel).semilla(20260101L + nivel * 1000003L).jugar(PARTIDAS);
            assertEquals(NOMBRES[nivel] + ": jugadas ilegales del rival", 0, c.ilegales);
            assertEquals(NOMBRES[nivel] + ": de un mazo no salen mas de cuatro cartas del mismo valor en una ronda", 0, c.imposibles);
            for (int j = 0; j < 2; j++) {
                String quien = NOMBRES[nivel] + (j == H ? ", jugador" : ", rival");
                long robos = suma(c.robos[j], 1, 10);
                assertTrue(quien + ": robos " + robos, robos > 20000);
                // el primer robo de cada ronda sale de un mazo entero: uniforme exacto
                double primero = p(JuegoAzarArnes.ji2Uniforme(c.primero[j], 1, 10), 9);
                assertTrue(quien + ": primer robo de la ronda, p = " + primero, primero > P_MIN);
                // todos los robos, contra lo que quedaba en el mazo en cada uno
                double mazo = p(JuegoAzarArnes.ji2(c.robos[j], c.esperados[j], 1, 10), 9);
                assertTrue(quien + ": robos contra su mazo, p = " + mazo, mazo > P_MIN);
                for (int v = 1; v <= 10; v++) {
                    double parte = 100.0 * c.robos[j][v] / robos;
                    assertTrue(quien + ": el " + v + " sale el " + parte + " %", parte > 9.3 && parte < 10.7);
                }
                // con 11-14 y con 15-19 se roba del mismo reparto, y cada tramo es el de su mazo
                double tramos = p(JuegoAzarArnes.ji2DosMuestras(c.porTramo[j][1], c.porTramo[j][2], 1, 10), 9);
                assertTrue(quien + ": 11-14 frente a 15-19, p = " + tramos, tramos > P_MIN);
                for (int t = 0; t < JuegoAzarArnes.TRAMOS; t++) {
                    double pt = p(JuegoAzarArnes.ji2(c.porTramo[j][t], c.esperadosTramo[j][t], 1, 10), 9);
                    assertTrue(quien + ": robos con " + JuegoAzarArnes.TRAMO[t] + " contra su mazo, p = " + pt, pt > P_MIN);
                }
                // se pasa al robar tantas veces como da su mazo, y clava 20 robando tantas como da su mazo
                long desde = 0, pasa = 0, desde20 = 0, clava = 0;
                double pasaEsperado = 0, clavaEsperado = 0;
                for (int t = 10; t <= 19; t++) {
                    if (t > 10) {
                        desde += c.desde[j][t];
                        pasa += c.pasa[j][t];
                        pasaEsperado += c.pasaEsperado[j][t];
                    }
                    desde20 += c.desde[j][t];
                    clava += c.clava[j][t];
                    clavaEsperado += c.clavaEsperado[j][t];
                }
                double z = JuegoAzarArnes.z(pasa, pasaEsperado, desde);
                assertTrue(quien + ": se pasa " + pasa + " de " + desde + " robos con 11-19 (esperado " + pasaEsperado + "), z = " + z, Math.abs(z) < Z_MAX);
                z = JuegoAzarArnes.z(clava, clavaEsperado, desde20);
                assertTrue(quien + ": clava 20 robando " + clava + " de " + desde20 + " (esperado " + clavaEsperado + "), z = " + z, Math.abs(z) < Z_MAX);
            }
            // el jugador y el rival roban del mismo reparto
            for (int t = 1; t < JuegoAzarArnes.TRAMOS; t++) {
                double iguales = p(JuegoAzarArnes.ji2DosMuestras(c.porTramo[H][t], c.porTramo[R][t], 1, 10), 9);
                assertTrue(NOMBRES[nivel] + ": jugador frente a rival con " + JuegoAzarArnes.TRAMO[t] + ", p = " + iguales, iguales > P_MIN);
            }
            // "las cartas justas": la primera vez que le haria falta, el rival tiene la carta tantas veces como da su mazo lateral
            assertTrue(NOMBRES[nivel] + ": ocasiones " + c.ocasionVeinte[R], c.ocasionVeinte[R] > 400);
            double z = JuegoAzarArnes.z(c.tieneVeinte[R], c.tieneVeinteEsperado[R], c.ocasionVeinte[R]);
            assertTrue(NOMBRES[nivel] + ": tenia la carta que clava 20 en " + c.tieneVeinte[R] + " de " + c.ocasionVeinte[R]
                    + " ocasiones (esperado " + c.tieneVeinteEsperado[R] + "), z = " + z, Math.abs(z) < Z_MAX);
            if (c.ocasionSalva[R] > 0 && c.tieneSalvaEsperado[R] > 0) {
                z = JuegoAzarArnes.z(c.tieneSalva[R], c.tieneSalvaEsperado[R], c.ocasionSalva[R]);
                assertTrue(NOMBRES[nivel] + ": tenia con que salvarse en " + c.tieneSalva[R] + " de " + c.ocasionSalva[R]
                        + " (esperado " + c.tieneSalvaEsperado[R] + "), z = " + z, Math.abs(z) < Z_MAX);
            }
            todo.sumar(c);
        }
        // y con todo junto (mas de cien mil robos por asiento), mas fino
        for (int j = 0; j < 2; j++) {
            long robos = suma(todo.robos[j], 1, 10);
            assertTrue("robos " + robos, robos > 100000);
            double mazo = p(JuegoAzarArnes.ji2(todo.robos[j], todo.esperados[j], 1, 10), 9);
            assertTrue((j == H ? "jugador" : "rival") + ": todos los robos contra su mazo, p = " + mazo, mazo > P_MIN);
            double primero = p(JuegoAzarArnes.ji2Uniforme(todo.primero[j], 1, 10), 9);
            assertTrue((j == H ? "jugador" : "rival") + ": primer robo de la ronda, p = " + primero, primero > P_MIN);
        }
        double iguales = p(JuegoAzarArnes.ji2DosMuestras(todo.primero[H], todo.primero[R], 1, 10), 9);
        assertTrue("primer robo: jugador frente a rival, p = " + iguales, iguales > P_MIN);
    }

    // ------------------------------------------------------------------ las manos

    @Test
    public void lasManosSalenAlAzarDelMazoLateralYParaLosDosIgual() {
        int repartos = 6000;
        for (int nivel : NIVELES) {
            List<JuegoCarta> fabrica = JuegoCarta.deFabrica(), rival = JuegoRival.mazoLateral(nivel);
            long[][] veces = new long[2][18];            // [de quien][carta distinta]
            long[][][] porHueco = new long[2][JuegoPartida.MANO][18];
            for (int k = 0; k < repartos; k++) {
                JuegoPartida p = JuegoPartida.nueva(nivel, fabrica, new Random(555000L + nivel * 1000003L + k));
                for (int j = 0; j < 2; j++) {
                    List<JuegoCarta> lateral = new ArrayList<>(j == H ? fabrica : rival);
                    for (int i = 0; i < JuegoPartida.MANO; i++) {
                        JuegoCarta c = p.mano(j, i);
                        assertTrue("la mano sale de su mazo lateral, sin mas copias de las que hay", lateral.remove(c));
                        veces[j][c.tipo * 6 + c.valor - 1]++;
                        porHueco[j][i][c.tipo * 6 + c.valor - 1]++;
                        assertFalse(p.usada(j, i));
                    }
                }
            }
            for (int j = 0; j < 2; j++) {
                List<JuegoCarta> lateral = j == H ? fabrica : rival;
                String quien = NOMBRES[nivel] + (j == H ? ", jugador" : ", rival");
                double x = 0;
                int distintas = 0;
                double[] esperadoHueco = new double[18];
                for (int k = 0; k < 18; k++) {
                    int copias = JuegoCarta.copias(lateral, JuegoCarta.de(k / 6, k % 6 + 1));
                    if (copias == 0) continue;
                    distintas++;
                    double e = repartos * 4.0 * copias / 10;
                    x += (veces[j][k] - e) * (veces[j][k] - e) / e;
                    esperadoHueco[k] = repartos * copias / 10.0;
                }
                double pm = p(x * 9 / 6, distintas - 1);   // (9/6: se reparten 4 de 10 sin devolver)
                assertTrue(quien + ": cada carta cae en la mano 4 de cada 10 veces, p = " + pm, pm > P_MIN);
                for (int i = 0; i < JuegoPartida.MANO; i++) {
                    double ph = p(JuegoAzarArnes.ji2(porHueco[j][i], esperadoHueco, 0, 17), distintas - 1);
                    assertTrue(quien + ": hueco " + i + " de la mano, p = " + ph, ph > P_MIN);
                }
            }
            if (JuegoCarta.codigoLista(fabrica).equals(JuegoCarta.codigoLista(rival))) {   // el mismo mazo lateral: el mismo reparto
                int distintas = 0;
                for (int k = 0; k < 18; k++) if (veces[H][k] + veces[R][k] > 0) distintas++;
                double iguales = p(JuegoAzarArnes.ji2DosMuestras(veces[H], veces[R], 0, 17), distintas - 1);
                assertTrue(NOMBRES[nivel] + ": manos del jugador frente a manos del rival, p = " + iguales, iguales > P_MIN);
            }
        }
    }

    // ------------------------------------------------------------------ lo que ve el rival

    private static String texto(JuegoRival.Situacion s) {
        return s.total + "/" + s.enMesa + " otro " + s.totalOtro + "/" + s.enMesaOtro + (s.otroPlantado ? " plantado" : "")
                + (s.cartaJugada ? " jugada" : "") + " mano " + Arrays.toString(s.mano) + Arrays.toString(s.usada)
                + " rondas " + s.rondasMias + "-" + s.rondasOtro + " manoOtro " + s.manoOtro;
    }

    @Test
    public void loQueVeElRivalEsSoloLoQueEstaALaVista() throws Exception {
        // La Situacion lleva estos campos y ninguno mas: quien anada uno tiene que pasar por aqui y pensarlo
        Set<String> campos = new TreeSet<>();
        for (Field f : JuegoRival.Situacion.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) campos.add(f.getName());
        }
        assertEquals(new TreeSet<>(Arrays.asList("total", "enMesa", "totalOtro", "enMesaOtro", "otroPlantado", "cartaJugada",
                "mano", "usada", "rondasMias", "rondasOtro", "manoOtro")), campos);
        // y lo que la partida pone en ellos sale de la mesa y de SU mano: nada del mazo ni de la mano del otro
        JuegoPartida p = JuegoPartida.nueva(JuegoRival.MAESTRO, JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4"), new Random(8));
        int vistas = 0;
        while (!p.terminada()) {
            if (p.esperaHumano()) {
                p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
                continue;
            }
            if (p.fase() == JuegoPartida.FASE_DECIDIR) {
                JuegoRival.Situacion s = p.situacion(R);
                assertEquals(p.total(R), s.total);
                assertEquals(p.enMesa(R), s.enMesa);
                assertEquals(p.total(H), s.totalOtro);
                assertEquals(p.enMesa(H), s.enMesaOtro);
                assertEquals(p.plantado(H), s.otroPlantado);
                assertEquals(p.enMano(H), s.manoOtro);
                for (int i = 0; i < JuegoPartida.MANO; i++) {
                    assertEquals(p.mano(R, i), s.mano[i]);
                    assertEquals(p.usada(R, i), s.usada[i]);
                }
                vistas++;
            }
            p.avanzar();
        }
        assertTrue(vistas > 10);
        // En el codigo: el rival no toca la partida, ni lo guardado, ni usa reflexion; y decide con (nivel, Situacion, azar)
        String rival = new String(Files.readAllBytes(Paths.get("../app/src/main/java/com/aurebesh/teclado/JuegoRival.java")), "UTF-8")
                .replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");   // (sin comentarios: se mira el codigo)
        for (String prohibido : new String[] {"guardar(", "recuperar(", "JSONObject", "java.lang.reflect", "getDeclared", "SharedPreferences",
                "JuegoBanco", "semilla", ".mazo[", "valorMesa(", "cartaMesa("}) {
            assertFalse("JuegoRival no debe usar " + prohibido, rival.contains(prohibido));
        }
        assertNotNull(JuegoRival.class.getDeclaredMethod("decidir", int.class, JuegoRival.Situacion.class, Random.class));
    }

    /** Un rival tramposo de prueba: juega como el del juego, pero mira la carta de encima de su mazo y no roba si lo pasaria. */
    private static final class Tramposo implements JuegoAzarArnes.Cerebro {
        final int nivel;
        JuegoPartida mesa;
        Tramposo(int nivel) { this.nivel = nivel; }
        @Override public String nombre() { return "tramposo de prueba"; }
        @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
            JuegoPartida.Jugada j = JuegoRival.decidir(nivel, s, azar);
            boolean pasaria = s.total + JuegoAzarArnes.siguiente(mesa, R) > 20;
            if (j.tipo == JuegoPartida.Jugada.TERMINAR && s.total >= 11 && s.total <= 20 && pasaria && !(s.otroPlantado && s.total < s.totalOtro)) {
                return JuegoPartida.Jugada.PLANTARSE_YA;
            }
            return j;
        }
    }

    /**
     * Juega partidas y, en cada decision del rival, compara lo que hace con lo que hace en la misma mesa con todo
     * lo oculto cambiado (el orden de lo que queda en los dos mazos y las cartas de mano que el jugador no ha
     * ensenado). {@code trampa} null = el rival del juego. Devuelve {decisiones, distintas, veces que lo oculto
     * era de verdad otro, jugadas de carta}.
     */
    private static int[] decisionesConLoOcultoCambiado(int nivel, int partidas, Tramposo trampa) {
        Random r = new Random(4242 + nivel);
        List<JuegoCarta> variado = JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
        int decisiones = 0, distintas = 0, ocultoDistinto = 0, cartas = 0;
        for (int k = 0; k < partidas; k++) {
            JuegoPartida p = JuegoPartida.nueva(nivel, k % 2 == 0 ? JuegoCarta.deFabrica() : variado, new Random(7000L + nivel * 1000 + k));
            int pasos = 0;
            while (!p.terminada()) {
                assertTrue(++pasos < 5000);
                if (p.esperaHumano()) {
                    p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
                    continue;
                }
                if (p.fase() != JuegoPartida.FASE_DECIDIR) {
                    p.avanzar();
                    continue;
                }
                // decide el rival: la misma mesa con todo lo oculto cambiado
                JuegoPartida q = JuegoAzarArnes.conLoOcultoCambiado(p, r, true);
                if (!q.guardar().equals(p.guardar())) ocultoDistinto++;
                assertEquals("lo que esta a la vista no ha cambiado", texto(p.situacion(R)), texto(q.situacion(R)));
                List<JuegoPartida.Evento> a, b;
                if (trampa == null) {
                    a = p.avanzar();
                    b = q.avanzar();
                } else {
                    trampa.mesa = p;
                    a = JuegoAzarArnes.pasoRival(p, trampa);
                    trampa.mesa = q;
                    b = JuegoAzarArnes.pasoRival(q, trampa);
                }
                assertNotNull(a);
                assertNotNull(b);
                assertFalse(a.isEmpty());
                if (!a.toString().equals(b.toString())) distintas++;
                if (a.get(0).tipo == JuegoPartida.Evento.CARTA) cartas++;
                decisiones++;
            }
            assertEquals(0, p.jugadasIlegales());
        }
        return new int[] {decisiones, distintas, ocultoDistinto, cartas};
    }

    @Test
    public void elRivalDecideIgualSeaCualSeaElOrdenOcultoDeLosMazosYLaManoDelJugador() {
        int decisiones = 0, cartas = 0;
        for (int nivel : NIVELES) {
            int[] c = decisionesConLoOcultoCambiado(nivel, 60, null);
            assertEquals(NOMBRES[nivel] + ": jugadas del rival que cambian al cambiar lo que no ve (de " + c[0] + ")", 0, c[1]);
            assertTrue(NOMBRES[nivel] + ": lo oculto era de verdad distinto en casi todas: " + c[2] + " de " + c[0], c[2] > c[0] * 9 / 10);
            decisiones += c[0];
            cartas += c[3];
        }
        System.out.println("Juego de cartas, lo oculto cambiado: " + decisiones + " decisiones del rival comparadas (" + cartas
                + " de carta), ninguna cambia al cambiar el orden de los mazos y la mano del jugador");
        assertTrue("decisiones comparadas: " + decisiones, decisiones > 3000);
        assertTrue("entre ellas, jugadas de carta: " + cartas, cartas > 200);
    }

    @Test
    public void unRivalQueMiraraSuMazoOUnosRobosAmanadosSeNotarian() {
        // Las dos guardias de arriba no son de adorno: con una trampa de prueba, saltan.
        // 1) un rival que mira la carta de encima de su mazo decide distinto cuando esa carta cambia
        int[] c = decisionesConLoOcultoCambiado(JuegoRival.VETERANO, 60, new Tramposo(JuegoRival.VETERANO));
        System.out.println("Juego de cartas, trampa de prueba: un rival que mira su mazo cambia " + c[1] + " de " + c[0] + " decisiones al cambiar lo oculto");
        assertTrue("el tramposo cambia de jugada segun lo oculto: " + c[1] + " de " + c[0], c[1] > c[0] / 50);
        // 2) si al rival le saliera la carta mas baja de su mazo una de cada diez veces que roba con 15 o mas
        JuegoAzarArnes.Cuenta limpia = JuegoAzarArnes.serieAmanada(JuegoRival.VETERANO, JuegoAzarArnes.REFERENCIA, PARTIDAS, 0, 20270101L);
        JuegoAzarArnes.Cuenta amanada = JuegoAzarArnes.serieAmanada(JuegoRival.VETERANO, JuegoAzarArnes.REFERENCIA, PARTIDAS, 0.10, 20270101L);
        double pLimpia = p(JuegoAzarArnes.ji2(limpia.porTramo[R][2], limpia.esperadosTramo[R][2], 1, 10), 9);
        double pAmanada = p(JuegoAzarArnes.ji2(amanada.porTramo[R][2], amanada.esperadosTramo[R][2], 1, 10), 9);
        assertTrue("sin trampa, los robos del rival con 15-19 son los de su mazo: p = " + pLimpia, pLimpia > P_MIN);
        assertTrue("con trampa en uno de cada diez, dejan de serlo: p = " + pAmanada, pAmanada < P_MIN);
        long desde = 0, pasa = 0;
        double esperado = 0;
        for (int t = 15; t <= 19; t++) {
            desde += amanada.desde[R][t];
            pasa += amanada.pasa[R][t];
            esperado += amanada.pasaEsperado[R][t];
        }
        double z = JuegoAzarArnes.z(pasa, esperado, desde);
        System.out.println(String.format(java.util.Locale.ROOT, "Juego de cartas, trampa de prueba: con uno de cada diez robos amanados, p = %.1e y z = %.1f (sin trampa, p = %.3f)",
                pAmanada, z, pLimpia));
        assertTrue("y se pasa menos de lo que da su mazo: z = " + z, z < -Z_MAX);
    }

    /** Un azar que apunta lo que le piden: {@code nextInt(n)} devuelve siempre {@link #valor}; lo demas no se debe usar. */
    private static final class AzarEspia extends Random {
        int valor, pedidos, otros, cota;
        @Override public int nextInt(int n) {
            pedidos++;
            cota = n;
            return valor;
        }
        @Override protected int next(int bits) {
            otros++;
            return 0;
        }
    }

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

    private static JuegoRival.Situacion copia(JuegoRival.Situacion s) {
        JuegoRival.Situacion c = new JuegoRival.Situacion();
        c.total = s.total;
        c.enMesa = s.enMesa;
        c.totalOtro = s.totalOtro;
        c.enMesaOtro = s.enMesaOtro;
        c.otroPlantado = s.otroPlantado;
        c.cartaJugada = s.cartaJugada;
        c.mano = s.mano.clone();
        c.usada = s.usada.clone();
        c.rondasMias = s.rondasMias;
        c.rondasOtro = s.rondasOtro;
        c.manoOtro = s.manoOtro;
        return c;
    }

    @Test
    public void laMismaSituacionDaLaMismaJugadaYDelAzarSoloSaleLaDudaDelAprendiz() {
        Random r = new Random(1905);
        int n = 4000;
        JuegoRival.Situacion[] casos = new JuegoRival.Situacion[n];
        for (int i = 0; i < n; i++) casos[i] = alAzar(r);
        int conDuda = 0;
        for (int nivel : NIVELES) {
            // 1) preguntadas en orden y luego desordenadas (y sobre copias): la respuesta no depende de lo preguntado antes
            AzarEspia azar = new AzarEspia();
            String[] primera = new String[n];
            for (int i = 0; i < n; i++) {
                String antes = texto(casos[i]);
                primera[i] = JuegoRival.decidir(nivel, casos[i], azar).toString();
                assertEquals("decidir no cambia la situacion que recibe", antes, texto(casos[i]));
            }
            Integer[] orden = new Integer[n];
            for (int i = 0; i < n; i++) orden[i] = i;
            java.util.Collections.shuffle(Arrays.asList(orden), new Random(3));
            for (int k = 0; k < n; k++) {
                int i = orden[k];
                assertEquals(NOMBRES[nivel] + ": " + texto(casos[i]), primera[i], JuegoRival.decidir(nivel, copia(casos[i]), azar).toString());
            }
            // 2) el azar: el veterano y el maestro no lo tocan; el aprendiz pide como mucho un numero de 0 a 3
            for (int i = 0; i < n; i++) {
                String[] con = new String[4];
                for (int v = 0; v < 4; v++) {
                    AzarEspia espia = new AzarEspia();
                    espia.valor = v;
                    con[v] = JuegoRival.decidir(nivel, casos[i], espia).toString();
                    assertEquals(NOMBRES[nivel] + ": solo se le pide nextInt", 0, espia.otros);
                    if (nivel == JuegoRival.APRENDIZ) {
                        assertTrue("el aprendiz pide como mucho un numero por decision", espia.pedidos <= 1);
                        if (espia.pedidos == 1) assertEquals("y es su duda, de 0 a 3", 4, espia.cota);
                    } else {
                        assertEquals(NOMBRES[nivel] + " no usa el azar", 0, espia.pedidos);
                    }
                }
                assertEquals("2 y 3 son no dudar", con[2], con[3]);
                if (!con[0].equals(con[1])) conDuda++;
                if (nivel != JuegoRival.APRENDIZ) {
                    assertEquals(con[0], con[1]);
                    assertEquals(con[0], con[2]);
                }
            }
        }
        assertTrue("la duda del aprendiz cambia alguna decision (plantarse un punto antes o despues): " + conDuda, conDuda > 20);
    }

    // ------------------------------------------------------------------ semillas, guardado y copia del rival

    /** Los dos mazos de la ronda en curso, tal como estan guardados. */
    private static String mazos(JuegoPartida p) throws Exception {
        JSONObject o = new JSONObject(p.guardar());
        return o.getJSONArray("jugadores").getJSONObject(H).getString("mazo") + "|" + o.getJSONArray("jugadores").getJSONObject(R).getString("mazo");
    }

    private static String manos(JuegoPartida p) {
        StringBuilder sb = new StringBuilder();
        for (int j = 0; j < 2; j++) for (int i = 0; i < JuegoPartida.MANO; i++) sb.append(p.mano(j, i).codigo());
        return sb.toString();
    }

    @Test
    public void dosPartidasConSemillasDistintasNoRepartenIgualYLaAppNoUsaUnaSemillaFija() throws Exception {
        List<JuegoCarta> fabrica = JuegoCarta.deFabrica();
        Set<String> vistos = new HashSet<>();
        Set<String> manosVistas = new HashSet<>();
        // semillas seguidas (lo peor que se le puede hacer a un generador): cada una, su reparto
        for (int semilla = 0; semilla < 400; semilla++) {
            JuegoPartida p = JuegoPartida.nueva(JuegoRival.VETERANO, fabrica, new Random(semilla));
            manosVistas.add(manos(p));
            p.avanzar();
            String m = mazos(p);
            assertTrue("la semilla " + semilla + " repite el barajado de otra", vistos.add(m));
            assertFalse("los dos mazos de una ronda no son el mismo", m.substring(0, 40).equals(m.substring(41)));
        }
        assertTrue("manos distintas con semillas distintas: " + manosVistas.size(), manosVistas.size() > 350);
        // la misma semilla, la misma partida (por eso guardar y recuperar es exacto)
        JuegoPartida a = JuegoPartida.nueva(JuegoRival.VETERANO, fabrica, new Random(77)), b = JuegoPartida.nueva(JuegoRival.VETERANO, fabrica, new Random(77));
        JuegoArnes.jugarEntera(a);
        JuegoArnes.jugarEntera(b);
        assertEquals(a.guardar(), b.guardar());
        // el azar de la app: un Random sin semilla por partida
        for (int k = 0; k < 400; k++) {
            JuegoPartida p = JuegoPartida.nueva(JuegoRival.VETERANO, fabrica, new Random());
            p.avanzar();
            assertTrue("dos partidas de la app con el mismo barajado", vistos.add(mazos(p)));
        }
        // dentro de una partida cada ronda se baraja de nuevo
        JuegoPartida p = JuegoPartida.nueva(JuegoRival.MAESTRO, fabrica, new Random(5));
        Set<String> rondas = new HashSet<>();
        int n = 0;
        while (!p.terminada()) {
            if (p.esperaHumano()) {
                p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
            } else if (p.fase() == JuegoPartida.FASE_RONDA) {
                p.avanzar();
                n++;
                assertTrue("la ronda " + n + " repite el barajado de otra", rondas.add(mazos(p)));
            } else {
                p.avanzar();
            }
        }
        assertTrue(n >= 3);

        // En la app: JuegoPantalla.empezar crea un Random sin semilla, y nadie fuera de las pruebas pone azarFijo
        assertNull(JuegoPantalla.azarFijo);
        java.io.File dir = new java.io.File("../app/src/main/java/com/aurebesh/teclado");
        java.io.File[] fuentes = dir.listFiles();
        assertNotNull(fuentes);
        int usos = 0;
        boolean sinSemilla = false;
        for (java.io.File f : fuentes) {
            if (!f.getName().endsWith(".java")) continue;
            String fuente = new String(Files.readAllBytes(f.toPath()), "UTF-8");
            for (int i = fuente.indexOf("azarFijo"); i >= 0; i = fuente.indexOf("azarFijo", i + 1)) {
                usos++;
                assertEquals("azarFijo solo se nombra en JuegoPantalla", "JuegoPantalla.java", f.getName());
                String resto = fuente.substring(i + "azarFijo".length()).trim();
                assertFalse("fuera de las pruebas nadie le da valor a azarFijo", resto.startsWith("=") && !resto.startsWith("=="));
            }
            if (f.getName().equals("JuegoPantalla.java")) {
                sinSemilla = fuente.matches("(?s).*JuegoBanco\\.empezar\\(\\s*c,\\s*cantidad,\\s*azarFijo\\s*!=\\s*null\\s*\\?\\s*azarFijo\\s*:\\s*new Random\\(\\)\\s*\\).*");
            }
            if (f.getName().equals("JuegoPartida.java") || f.getName().equals("JuegoBanco.java") || f.getName().equals("JuegoRival.java")) {
                assertFalse(f.getName() + " no fabrica un azar con semilla fija", fuente.matches("(?s).*new Random\\(\\s*-?\\d.*"));
            }
        }
        assertTrue("azarFijo: la declaracion y su uso en empezar", usos >= 3);
        assertTrue("la partida nueva de la app usa un azar sin semilla (new Random()) salvo que una prueba ponga azarFijo", sinSemilla);
        // y de punta a punta: dos partidas empezadas por el banco con el azar de la app no son la misma
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
        Set<String> banco = new HashSet<>();
        for (int k = 0; k < 20; k++) {
            JuegoPartida q = JuegoBanco.empezar(app, 25, new Random());
            assertNotNull(q);
            q.avanzar();
            assertTrue(banco.add(manos(q) + mazos(q)));
            q.abandonar();
            JuegoBanco.guardarPartida(app, q);
            JuegoBanco.liquidar(app, q);
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
        }
    }

    /** Un paso de la partida con la referencia en el sitio del jugador. */
    private static List<JuegoPartida.Evento> paso(JuegoPartida p) {
        if (p.esperaHumano()) return p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
        return p.avanzar();
    }

    @Test
    public void guardarYRecuperarEnCadaPasoNoCambiaNiRepiteNingunRobo() {
        List<JuegoCarta> variado = JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
        int pasos = 0, robos = 0;
        for (int nivel : NIVELES) {
            for (int k = 0; k < 20; k++) {
                JuegoPartida a = JuegoPartida.nueva(nivel, k % 2 == 0 ? JuegoCarta.deFabrica() : variado, new Random(9100L + nivel * 100 + k));
                JuegoPartida b = JuegoPartida.nueva(nivel, k % 2 == 0 ? JuegoCarta.deFabrica() : variado, new Random(9100L + nivel * 100 + k));
                while (!a.terminada()) {
                    b = JuegoPartida.recuperar(b.guardar());     // la segunda se guarda y se recupera antes de CADA paso
                    assertNotNull(b);
                    List<JuegoPartida.Evento> ea = paso(a), eb = paso(b);
                    assertEquals(NOMBRES[nivel] + ", partida " + k + ", paso " + pasos, ea.toString(), eb.toString());
                    for (JuegoPartida.Evento e : ea) if (e.tipo == JuegoPartida.Evento.ROBO) robos++;
                    assertTrue(++pasos < 100000);
                }
                assertTrue(b.terminada());
                assertEquals(a.guardar(), b.guardar());
            }
        }
        assertTrue("robos comparados: " + robos, robos > 1500);
    }

    @Test
    public void laCopiaAjustableDeFabricaJuegaIgualQueElRivalDelJuego() {
        // Dos partidas con la misma semilla: una avanza sola (JuegoRival) y en la otra el paso del rival lo da el arnes
        // con la copia ajustable. Tienen que ser la misma partida, evento a evento. Vigila la copia y el arnes.
        for (int nivel : NIVELES) {
            JuegoAzarArnes.Cerebro copia = new JuegoRivalAjustable(JuegoRivalAjustable.deFabrica(nivel));
            JuegoAzarArnes.Cerebro elMismo = JuegoAzarArnes.delJuego(nivel);
            assertEquals(JuegoCarta.codigoLista(JuegoRival.mazoLateral(nivel)), JuegoRivalAjustable.deFabrica(nivel).mazo);
            int partidas = nivel == JuegoRival.MAESTRO ? 150 : 300;
            for (int k = 0; k < partidas; k++) {
                JuegoAzarArnes.Cerebro humano = JuegoAzarArnes.jugadores()[k % 6];
                JuegoPartida a = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(31000L + k));
                JuegoPartida b = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(31000L + k));
                JuegoPartida c = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(31000L + k));
                JuegoAzarArnes.jugarUna(a, humano, null, new Random(1), null);
                JuegoAzarArnes.jugarUna(b, humano, copia, new Random(1), null);
                JuegoAzarArnes.jugarUna(c, humano, elMismo, new Random(1), null);
                assertEquals(NOMBRES[nivel] + ", partida " + k + ": la copia ajustable ya no juega como JuegoRival", a.guardar(), b.guardar());
                assertEquals(NOMBRES[nivel] + ", partida " + k + ": el paso del arnes no es el del motor", a.guardar(), c.guardar());
            }
        }
    }

    // ------------------------------------------------------------------ tocando la interfaz

    private static MainActivity abrir() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private String guardada() {
        return app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).getString("partida", null);
    }

    /** La gemela avanza sola hasta que le toque al jugador o acabe la ronda (ahi la mesa ensena el cartel y espera). */
    private static void alcanzar(JuegoPartida g) {
        int pasos = 0;
        while (!g.terminada() && !g.esperaHumano() && g.fase() != JuegoPartida.FASE_RONDA) {
            assertFalse(g.avanzar().isEmpty());
            assertTrue(++pasos < 500);
        }
    }

    /** Apunta las cartas del mazo principal que hay en las dos mesas (al acabar una ronda: todo lo robado en ella). */
    private static void contarMesas(JuegoPartida p, long[][] robos) {
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < p.enMesa(j); i++) if (p.cartaMesa(j, i) == null) robos[j][p.valorMesa(j, i)]++;
        }
    }

    /**
     * Partidas enteras tocando la mesa, con el azar de la app (sin semilla). Cada una lleva una gemela: la partida tal
     * como quedo guardada al apostar, jugada a solas por el motor con las mismas decisiones. En cada punto en que la
     * mesa espera al jugador (su turno o el cartel de fin de ronda) las dos tienen que ser identicas, mazos y azar
     * incluidos: la interfaz, sus pausas, su guardado paso a paso y el salir y volver a la mesa no cambian una carta.
     * Son cuatro; con -Dazar.interfaz=60 se juegan sesenta (lo que se hizo en la auditoria).
     */
    @Test
    public void tocandoLaInterfazLaPartidaEsPasoAPasoLaDelMotor() {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
        int partidas = Integer.getInteger("azar.interfaz", 4);
        int[] apuestas = {25, 50, 5, 100, 10};
        JuegoAzarArnes.Cerebro[] quien = {JuegoAzarArnes.CORRIENTE, JuegoAzarArnes.REFERENCIA, JuegoAzarArnes.NOVATO, JuegoAzarArnes.ATREVIDO};
        Set<String> inicios = new HashSet<>();
        long[][] vistos = new long[2][11];
        int comparadas = 0, ganadas = 0;
        for (int n = 0; n < partidas; n++) {
            int apuesta = apuestas[n % apuestas.length];
            JuegoAzarArnes.Cerebro jugador = quien[n % quien.length];
            MainActivity a = abrir();
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            assertNull("la app juega con su azar, no con uno fijo", JuegoPantalla.azarFijo);
            assertTrue(juego.empezar(apuesta));
            JuegoVistaArnes.disponer(a);
            JuegoMesa mesa = juego.mesa;
            assertNotNull(mesa);
            // La gemela: la partida tal como quedo guardada al apostar, jugada a solas por el motor con las mismas decisiones
            String inicio = guardada();
            assertTrue("cada partida empieza distinta", inicios.add(inicio));
            JuegoPartida g = JuegoPartida.recuperar(inicio);
            assertNotNull(g);
            assertEquals(JuegoRival.nivelDeApuesta(apuesta), g.nivel());
            assertFalse(g.avanzar().isEmpty());              // reparte la ronda 1
            alcanzar(g);
            JuegoVistaArnes.hastaJugador(mesa);
            int toques = 0;
            while (!mesa.partida().terminada()) {
                JuegoPartida p = mesa.partida();
                assertTrue(++toques < 400);
                assertEquals("partida " + n + ", toque " + toques + ": la mesa y el motor a solas van por el mismo sitio", g.guardar(), p.guardar());
                assertEquals("y eso mismo es lo guardado", p.guardar(), guardada());
                comparadas++;
                if (toques == 4 || toques == 9) {            // salir de la mesa y volver: se retoma de lo guardado
                    juego.mostrar(JuegoPantalla.VESTIBULO);
                    juego.mostrar(JuegoPantalla.MESA);
                    JuegoVistaArnes.disponer(a);
                    mesa = juego.mesa;
                    assertNotNull(mesa);
                    assertEquals(g.guardar(), mesa.partida().guardar());
                    JuegoVistaArnes.hastaJugador(mesa);
                    p = mesa.partida();
                    assertEquals("volver a la mesa no roba ni decide nada", g.guardar(), p.guardar());
                }
                if (mesa.cartelVisible()) {
                    contarMesas(p, vistos);
                    mesa.cartelBoton.performClick();
                    assertFalse(g.avanzar().isEmpty());      // reparte la ronda siguiente
                } else {
                    assertTrue(p.esperaHumano());
                    JuegoPartida.Jugada j = jugador.decidir(p.situacion(H), null);
                    if (j.tipo == JuegoPartida.Jugada.CARTA) {
                        mesa.cartas[j.indice].performClick();
                        if (p.mano(H, j.indice).eligeSigno()) (j.positivo ? mesa.signoMas : mesa.signoMenos).performClick();
                    } else if (j.tipo == JuegoPartida.Jugada.TERMINAR) {
                        mesa.terminar.performClick();
                    } else {
                        mesa.plantar.performClick();
                    }
                    assertFalse(g.ejecutar(j).isEmpty());
                }
                alcanzar(g);
                JuegoVistaArnes.hastaJugador(mesa);
            }
            JuegoPartida p = mesa.partida();
            assertTrue(g.terminada());
            assertEquals("la partida acabada es la misma", g.guardar(), p.guardar());
            assertEquals(0, p.jugadasIlegales());
            assertEquals(0, JuegoBanco.apuestaEnCurso(app));
            contarMesas(p, vistos);
            if (p.ganador() == H) ganadas++;
            app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", 1000).apply();
        }
        long robosJugador = suma(vistos[H], 1, 10), robosRival = suma(vistos[R], 1, 10);
        System.out.println("Juego de cartas, tocando la interfaz con el azar de la app: " + partidas + " partidas (" + ganadas + " ganadas), "
                + comparadas + " puntos comparados con el motor a solas, todos identicos; robos del jugador por valor (1 a 10) "
                + Arrays.toString(Arrays.copyOfRange(vistos[H], 1, 11)) + " = " + robosJugador + ", del rival "
                + Arrays.toString(Arrays.copyOfRange(vistos[R], 1, 11)) + " = " + robosRival);
        assertTrue("puntos de la partida comparados: " + comparadas, comparadas > 8 * partidas);
        // Aqui el azar va sin semilla: con cuatro partidas se ven unos 72 robos por asiento, pero una tanda de partidas
        // cortas baja de 40 una vez de cada mil. El umbral solo comprueba que se han contado robos, sin jugarselo a la suerte
        assertTrue("robos vistos: " + robosJugador + " y " + robosRival, robosJugador > 5 * partidas && robosRival > 5 * partidas);
        if (partidas >= 40) {   // con bastantes partidas, tambien el reparto de lo que se vio en la mesa
            for (int j = 0; j < 2; j++) {
                double pu = p(JuegoAzarArnes.ji2Uniforme(vistos[j], 1, 10), 9);
                assertTrue((j == H ? "jugador" : "rival") + ": robos vistos en la mesa, p = " + pu, pu > P_MIN);
            }
        }
    }
}
