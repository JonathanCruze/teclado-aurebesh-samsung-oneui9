package com.aurebesh.teclado;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static com.aurebesh.teclado.JuegoArnes.H;
import static com.aurebesh.teclado.JuegoArnes.R;
import static com.aurebesh.teclado.JuegoArnes.UNOS;
import static com.aurebesh.teclado.JuegoArnes.amanar;
import static com.aurebesh.teclado.JuegoArnes.hastaHumano;
import static com.aurebesh.teclado.JuegoArnes.preparada;
import static com.aurebesh.teclado.JuegoArnes.primero;
import static com.aurebesh.teclado.JuegoArnes.tipos;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Las reglas del juego de cartas ({@link JuegoPartida}) y sus cartas ({@link JuegoCarta}): robo automatico, pasarse, 20 se
 * planta solo, mesa llena, empate, carta doble con cada signo, una carta por turno, carta usada que no vuelve, quien
 * empieza cada ronda y partida a tres rondas. Las partidas van amanadas ({@link JuegoArnes}): se sabe que roba cada
 * uno. El rival es el veterano, que ante lo mismo decide siempre igual, con una mano de cuatro +1 que no interviene.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class JuegoReglasTest {

    private static final int VET = JuegoRival.VETERANO;
    private static final int ROBO = JuegoPartida.Evento.ROBO;
    private static final int CARTA = JuegoPartida.Evento.CARTA;
    private static final int TURNO_FIN = JuegoPartida.Evento.TURNO_FIN;
    private static final int PLANTADO = JuegoPartida.Evento.PLANTADO;
    private static final int PASADO = JuegoPartida.Evento.PASADO;
    private static final int MESA_LLENA = JuegoPartida.Evento.MESA_LLENA;
    private static final int FIN_RONDA = JuegoPartida.Evento.FIN_RONDA;
    private static final int FIN_PARTIDA = JuegoPartida.Evento.FIN_PARTIDA;

    /** Robos con los que el rival se pasa: 10, 6 (no se planta con 16) y 10. */
    private static final int[] RIVAL_SE_PASA = {10, 6, 10};
    /** Robos con los que el rival clava 20 en dos turnos. */
    private static final int[] RIVAL_20 = {10, 10};
    /** Robos pequenos: el rival sigue robando sin plantarse ni pasarse (1, 2, 3, 4, 6, 8, 10, 12). */
    private static final int[] RIVAL_LENTO = {1, 1, 1, 1, 2, 2, 2, 2};

    private static void assertTipos(List<JuegoPartida.Evento> ev, int... esperados) {
        assertArrayEquals(ev.toString(), esperados, tipos(ev));
    }

    /** Los ultimos eventos de la lista son de esos tipos. */
    private static void assertAcabaEn(List<JuegoPartida.Evento> ev, int... esperados) {
        assertTrue(ev.toString(), ev.size() >= esperados.length);
        assertTipos(ev.subList(ev.size() - esperados.length, ev.size()), esperados);
    }

    // ------------------------------------------------------------------ cartas

    @Test
    public void cartaTextoCodigoYEfecto() {
        assertEquals("+3", JuegoCarta.positiva(3).texto());
        assertEquals("-2", JuegoCarta.negativa(2).texto());
        assertEquals("\u00b14", JuegoCarta.doble(4).texto());
        assertEquals("p3", JuegoCarta.positiva(3).codigo());
        assertEquals("n2", JuegoCarta.negativa(2).codigo());
        assertEquals("d4", JuegoCarta.doble(4).codigo());

        assertEquals(3, JuegoCarta.positiva(3).efecto(true));
        assertEquals(3, JuegoCarta.positiva(3).efecto(false));      // el signo solo cuenta en las dobles
        assertEquals(-2, JuegoCarta.negativa(2).efecto(true));
        assertEquals(-2, JuegoCarta.negativa(2).efecto(false));
        assertEquals(4, JuegoCarta.doble(4).efecto(true));
        assertEquals(-4, JuegoCarta.doble(4).efecto(false));

        assertFalse(JuegoCarta.positiva(1).seCompra());
        assertTrue(JuegoCarta.negativa(1).seCompra());
        assertTrue(JuegoCarta.doble(1).seCompra());
        assertTrue(JuegoCarta.doble(1).eligeSigno());
        assertFalse(JuegoCarta.negativa(1).eligeSigno());
    }

    @Test
    public void cartaSeGuardaYSeLeeIgual() {
        List<JuegoCarta> todas = new ArrayList<>();
        for (int tipo = JuegoCarta.POSITIVA; tipo <= JuegoCarta.DOBLE; tipo++) {
            for (int v = 1; v <= 6; v++) {
                JuegoCarta c = JuegoCarta.de(tipo, v);
                assertSame(c, JuegoCarta.leer(c.codigo()));
                todas.add(c);
            }
        }
        assertEquals(18, new HashSet<>(todas).size());
        assertEquals(todas, JuegoCarta.leerLista(JuegoCarta.codigoLista(todas)));
        assertEquals(0, JuegoCarta.leerLista("").size());
    }

    @Test
    public void cartaIlegibleEsNullYNoRevienta() {
        String[] malos = {null, "", "p", "p0", "p7", "x3", "p33", "3p", "P3", "p-1", " p3"};
        for (String m : malos) assertNull(String.valueOf(m), JuegoCarta.leer(m));
        assertNull(JuegoCarta.leerLista(null));
        assertNull(JuegoCarta.leerLista("p1,,p2"));
        assertNull(JuegoCarta.leerLista("p1,p9"));
        assertNull(JuegoCarta.leerLista("p1,p2,"));
        try {
            JuegoCarta.de(JuegoCarta.DOBLE, 7);
            fail("una carta de valor 7 no existe");
        } catch (IllegalArgumentException esperado) {
            // bien
        }
    }

    @Test
    public void mazoDeFabricaSonDiezPositivas() {
        assertEquals("p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", JuegoCarta.codigoLista(JuegoCarta.deFabrica()));
    }

    // ------------------------------------------------------------------ reparto y robo

    @Test
    public void manosDeCuatroCartasDelMazoLateral() {
        List<JuegoCarta> lateral = JuegoCarta.leerLista("p1,p2,p3,n1,n2,n3,d1,d2,d3,d4");
        HashSet<String> manosVistas = new HashSet<>();
        for (int semilla = 0; semilla < 40; semilla++) {
            JuegoPartida p = JuegoPartida.nueva(JuegoRival.MAESTRO, lateral, new Random(semilla));
            List<JuegoCarta> restoH = new ArrayList<>(lateral);
            List<JuegoCarta> restoR = new ArrayList<>(JuegoRival.mazoLateral(JuegoRival.MAESTRO));
            StringBuilder mano = new StringBuilder();
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                assertTrue("la mano sale del mazo lateral, sin repetir carta", restoH.remove(p.mano(H, i)));
                assertTrue(restoR.remove(p.mano(R, i)));
                assertFalse(p.usada(H, i));
                mano.append(p.mano(H, i).codigo());
            }
            assertEquals(4, p.enMano(H));
            assertEquals(4, p.enMano(R));
            manosVistas.add(mano.toString());
        }
        assertTrue("el reparto es al azar", manosVistas.size() > 20);
    }

    @Test
    public void mazoLateralQueNoSonDiezCartasNoVale() {
        List<JuegoCarta> nueve = JuegoCarta.deFabrica().subList(0, 9);
        try {
            JuegoPartida.nueva(VET, nueve, new Random(1));
            fail("nueve cartas no son un mazo lateral");
        } catch (IllegalArgumentException esperado) {
            // bien
        }
    }

    @Test
    public void mazoPrincipalDeCuarentaYBarajadoEnCadaRonda() throws Exception {
        JuegoPartida p = JuegoPartida.nueva(VET, JuegoCarta.deFabrica(), new Random(7));
        p.avanzar();
        String[] primera = new String[2];
        for (int j = 0; j < 2; j++) {
            primera[j] = new JSONObject(p.guardar()).getJSONArray("jugadores").getJSONObject(j).getString("mazo");
            assertEquals(40, primera[j].length());
            for (char c = '0'; c <= '9'; c++) {
                int veces = 0;
                for (int i = 0; i < 40; i++) if (primera[j].charAt(i) == c) veces++;
                assertEquals("cuatro cartas de cada valor", 4, veces);
            }
        }
        assertFalse("cada jugador tiene su mazo, barajado aparte", primera[0].equals(primera[1]));
        JuegoArnes.jugarEntera(p);   // al acabar, los mazos son los de la ultima ronda
        assertTrue(p.ronda() >= 3);
        String ultima = new JSONObject(p.guardar()).getJSONArray("jugadores").getJSONObject(0).getString("mazo");
        assertFalse("se baraja de nuevo en cada ronda", primera[0].equals(ultima));
    }

    @Test
    public void laRondaUnoLaEmpiezaElHumanoYLaCartaSeRobaSola() {
        JuegoPartida p = JuegoPartida.nueva(VET, JuegoCarta.deFabrica(), new Random(3));
        assertEquals(JuegoPartida.FASE_RONDA, p.fase());
        assertEquals(0, p.ronda());
        List<JuegoPartida.Evento> ev = p.avanzar();
        assertTipos(ev, JuegoPartida.Evento.RONDA);
        assertEquals(1, ev.get(0).valor);
        assertEquals(H, ev.get(0).jugador);
        assertEquals(JuegoPartida.FASE_ROBAR, p.fase());
        assertEquals(H, p.turno());
        assertFalse("antes de robar no decide nadie", p.esperaHumano());

        p = amanar(p, UNOS, UNOS, new int[] {7}, RIVAL_LENTO);
        ev = p.avanzar();
        assertTipos(ev, ROBO);
        assertEquals(H, ev.get(0).jugador);
        assertEquals(7, ev.get(0).valor);
        assertEquals(7, ev.get(0).total);
        assertTrue(p.esperaHumano());
        assertEquals(7, p.total(H));
        assertEquals(1, p.enMesa(H));
        assertEquals(7, p.valorMesa(H, 0));
        assertNull("vino del mazo principal", p.cartaMesa(H, 0));
        assertTrue(p.avanzar().isEmpty());   // mientras decide el humano no hay pasos automaticos
    }

    // ------------------------------------------------------------------ pasarse

    /** El humano con 24 en la mesa y una -4 en la mano: todavia decide. */
    private static JuegoPartida conVeinticuatro() {
        JuegoPartida p = preparada(VET, "n4,p1,p1,p1", UNOS, new int[] {10, 9, 5}, RIVAL_LENTO);
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(19, p.total(H));
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO);   // pasado pero con remedio: no se resuelve solo
        assertEquals(24, p.total(H));
        assertTrue(p.esperaHumano());
        return p;
    }

    @Test
    public void terminarElTurnoPasadoDeVeintePierdeLaRonda() {
        JuegoPartida p = conVeinticuatro();
        List<JuegoPartida.Evento> ev = p.terminarTurno();
        assertTipos(ev, PASADO, FIN_RONDA);
        assertEquals(H, ev.get(0).jugador);
        assertEquals(24, ev.get(0).total);
        assertEquals(R, ev.get(1).jugador);
        assertEquals(JuegoPartida.MOTIVO_PASARSE, ev.get(1).valor);
        assertEquals(1, ev.get(1).total);
        assertEquals(1, p.rondasGanadas(R));
        assertEquals(0, p.rondasGanadas(H));
        assertEquals(R, p.ganadorRonda());
        assertEquals(JuegoPartida.FASE_RONDA, p.fase());
    }

    @Test
    public void plantarsePasadoDeVeintePierdeLaRonda() {
        JuegoPartida p = conVeinticuatro();
        List<JuegoPartida.Evento> ev = p.plantarse();
        assertTipos(ev, PASADO, FIN_RONDA);
        assertEquals(R, ev.get(1).jugador);
        assertFalse("pasarse no es plantarse", p.plantado(H));
    }

    @Test
    public void unaNegativaSalvaDePasarse() {
        JuegoPartida p = conVeinticuatro();
        assertEquals(20, p.totalCon(0, true));
        List<JuegoPartida.Evento> ev = p.jugarCarta(0, true);
        assertTipos(ev, CARTA, PLANTADO);   // 24 - 4 = 20: se planta solo
        assertEquals(-4, ev.get(0).valor);
        assertEquals(20, ev.get(0).total);
        assertTrue(p.plantado(H));
        assertEquals(0, p.rondasGanadas(R));
    }

    @Test
    public void unaCartaQueNoArreglaElPasarsePierdeAlJugarla() {
        JuegoPartida p = conVeinticuatro();
        List<JuegoPartida.Evento> ev = p.jugarCarta(1, true);   // +1: 25, y ya no puede jugar otra
        assertTipos(ev, CARTA, PASADO, FIN_RONDA);
        assertEquals(25, ev.get(1).total);
        assertEquals(1, p.rondasGanadas(R));
    }

    @Test
    public void pasadoSinRemedioSeResuelveSolo() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 6, 10}, RIVAL_LENTO);
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, PASADO, FIN_RONDA);   // 26 y solo positivas en la mano: no hay nada que decidir
        assertEquals(26, p.total(H));
        assertFalse(p.esperaHumano());
        assertEquals(1, p.rondasGanadas(R));
    }

    @Test
    public void elRivalTambienSePasa() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 9}, RIVAL_SE_PASA);
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        List<JuegoPartida.Evento> ev = p.plantarse();   // 19
        assertTipos(ev, PLANTADO);
        ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, PASADO, FIN_RONDA);
        JuegoPartida.Evento fin = primero(ev, FIN_RONDA);
        assertEquals(H, fin.jugador);
        assertEquals(JuegoPartida.MOTIVO_PASARSE, fin.valor);
        assertEquals(26, p.total(R));
        assertEquals(1, p.rondasGanadas(H));
    }

    // ------------------------------------------------------------------ veinte y plantarse

    @Test
    public void conVeinteJustosSePlantaSolo() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 10}, RIVAL_SE_PASA);
        hastaHumano(p);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        JuegoPartida.Evento plantado = primero(ev, PLANTADO);
        assertNotNull(ev.toString(), plantado);
        assertEquals(H, plantado.jugador);
        assertEquals(20, plantado.total);
        assertEquals("se planto solo", 1, plantado.valor);
        assertTrue(p.plantado(H));
    }

    @Test
    public void clavarVeinteConUnaCartaDeManoTambienPlanta() {
        JuegoPartida p = preparada(VET, "p3,p1,p1,p1", UNOS, new int[] {10, 7}, RIVAL_LENTO);
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(17, p.total(H));
        List<JuegoPartida.Evento> ev = p.jugarCarta(0, true);
        assertTipos(ev, CARTA, PLANTADO);
        assertEquals(JuegoCarta.positiva(3), ev.get(0).carta);
        assertEquals(0, ev.get(0).indice);
        assertEquals(3, ev.get(0).valor);
        assertEquals(20, ev.get(0).total);
        assertEquals(1, ev.get(1).valor);
        assertEquals(R, p.turno());
        assertEquals(JuegoPartida.FASE_ROBAR, p.fase());
    }

    @Test
    public void conLosDosPlantadosGanaElTotalMasAlto() {
        // gana el humano: 10 + 7, sigue, el rival se planta con 18 y el humano roba un 2: lo supera y se planta solo
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 7, 2}, new int[] {10, 8});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, PLANTADO, ROBO, PLANTADO, FIN_RONDA);
        JuegoPartida.Evento fin = ev.get(ev.size() - 1);
        assertEquals(H, fin.jugador);
        assertEquals(JuegoPartida.MOTIVO_TOTAL, fin.valor);
        assertEquals(18, p.total(R));
        assertEquals(19, p.total(H));
        assertTrue(p.plantado(H) && p.plantado(R));
        assertEquals("no es el plantarse solo de los 20", 0, ev.get(ev.size() - 2).valor);

        // gana el rival: el humano se planta con 18 y el rival llega a 19
        p = preparada(VET, UNOS, UNOS, new int[] {10, 8}, new int[] {10, 9});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertTipos(p.plantarse(), PLANTADO);
        ev = hastaHumano(p);
        assertTipos(ev, ROBO, PLANTADO, FIN_RONDA);
        assertEquals(R, ev.get(2).jugador);
        assertEquals(JuegoPartida.MOTIVO_TOTAL, ev.get(2).valor);
        assertEquals(1, p.rondasGanadas(R));
    }

    @Test
    public void conLosDosIgualesEsEmpateYNoCuentaParaNadie() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 10}, RIVAL_20);
        hastaHumano(p);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        JuegoPartida.Evento fin = ev.get(ev.size() - 1);
        assertEquals(FIN_RONDA, fin.tipo);
        assertEquals(JuegoPartida.NADIE, fin.jugador);
        assertEquals(JuegoPartida.MOTIVO_EMPATE, fin.valor);
        assertEquals(0, p.rondasGanadas(H));
        assertEquals(0, p.rondasGanadas(R));
        assertEquals(JuegoPartida.NADIE, p.ganadorRonda());
        assertFalse(p.terminada());
        assertEquals(1, p.ronda());
        // la mesa sigue como acabo hasta que se reparte la siguiente
        assertEquals(20, p.total(H));
        assertEquals(20, p.total(R));
        ev = p.avanzar();
        assertTipos(ev, JuegoPartida.Evento.RONDA);
        assertEquals(2, ev.get(0).valor);
        assertEquals(0, p.total(H));
        assertEquals(0, p.enMesa(R));
        assertFalse(p.plantado(H));
    }

    @Test
    public void cuandoUnoSePlantaElOtroSigueJugandoTurnos() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 8}, new int[] {2, 3, 4, 5, 6});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertTipos(p.plantarse(), PLANTADO);   // 18
        int robosSeguidos = 0;
        while (p.fase() != JuegoPartida.FASE_RONDA) {
            assertFalse("plantado, el humano ya no decide", p.esperaHumano());
            assertEquals(R, p.turno());
            List<JuegoPartida.Evento> ev = p.avanzar();
            for (JuegoPartida.Evento e : ev) {
                if (e.tipo != FIN_RONDA) assertEquals(R, e.jugador);
                if (e.tipo == ROBO) robosSeguidos++;
            }
        }
        assertEquals("3, 4, 5 y 6 seguidos, sin turno del humano en medio", 4, robosSeguidos);
        assertEquals(20, p.total(R));
        assertEquals(R, p.ganadorRonda());
    }

    // ------------------------------------------------------------------ contra un plantado, la ronda se decide sola

    @Test
    public void siElRivalSePlantaConMenosDeLoQueElHumanoYaTieneElHumanoGanaSinRobar() {
        // el aprendiz se planta con 18 sin mirar la mesa de enfrente, donde hay 19 sin plantar
        JuegoPartida p = preparada(JuegoRival.APRENDIZ, UNOS, UNOS, new int[] {10, 9, 5}, new int[] {10, 8});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(19, p.total(H));
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertTipos(ev, ROBO, PLANTADO, FIN_RONDA);
        assertEquals(R, ev.get(1).jugador);
        assertEquals(18, ev.get(1).total);
        assertEquals(H, ev.get(2).jugador);
        assertEquals(JuegoPartida.MOTIVO_TOTAL, ev.get(2).valor);
        assertEquals("el humano no roba otra carta: con el 5 se habria pasado", 2, p.enMesa(H));
        assertEquals(19, p.total(H));
        assertFalse("gana sin haberse plantado", p.plantado(H));
        assertEquals(1, p.rondasGanadas(H));
        assertEquals(H, p.ganadorRonda());
        assertEquals(JuegoPartida.FASE_RONDA, p.fase());
    }

    @Test
    public void siElHumanoSePlantaConMenosDeLoQueElRivalYaTieneElRivalGanaSinRobar() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {5, 4, 3}, new int[] {10, 6, 10});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(12, p.total(H));
        assertEquals(16, p.total(R));
        assertFalse(p.plantado(R));
        assertTrue("la mesa lo sabe y apaga Plantarse", p.plantarsePierde());
        List<JuegoPartida.Evento> ev = p.plantarse();
        assertTipos(ev, PLANTADO, FIN_RONDA);
        assertEquals(R, ev.get(1).jugador);
        assertEquals(JuegoPartida.MOTIVO_TOTAL, ev.get(1).valor);
        assertEquals("el rival no roba otra carta: con el 10 se habria pasado", 2, p.enMesa(R));
        assertEquals(1, p.rondasGanadas(R));
        assertEquals(0, p.rondasGanadas(H));
    }

    @Test
    public void superarAUnPlantadoConUnaCartaDeManoGanaAlMomento() {
        JuegoPartida p = preparada(VET, "p2,p1,p1,p1", UNOS, new int[] {10, 6, 1}, new int[] {10, 8});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertTrue(p.plantado(R));
        assertEquals(18, p.total(R));
        assertEquals(17, p.total(H));
        assertTrue("por debajo del plantado sigue decidiendo", p.esperaHumano());
        assertTrue("y plantarse ahi seria perder", p.plantarsePierde());
        List<JuegoPartida.Evento> ev = p.jugarCarta(0, true);
        assertTipos(ev, CARTA, PLANTADO, FIN_RONDA);
        assertEquals(19, p.total(H));
        assertEquals(0, ev.get(1).valor);
        assertEquals(H, ev.get(2).jugador);
        assertEquals(JuegoPartida.MOTIVO_TOTAL, ev.get(2).valor);
    }

    @Test
    public void igualarAUnPlantadoNoDecideNada() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 6, 2, 1}, new int[] {10, 8});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, PLANTADO, ROBO);
        assertEquals(18, p.total(H));
        assertEquals(18, p.total(R));
        assertTrue("con lo mismo que el plantado elige el: empatar o jugarsela", p.esperaHumano());
        assertFalse(p.plantarsePierde());
        JuegoPartida q = JuegoPartida.recuperar(p.guardar());
        ev = p.plantarse();
        assertTipos(ev, PLANTADO, FIN_RONDA);
        assertEquals(JuegoPartida.MOTIVO_EMPATE, ev.get(1).valor);
        // y si sigue y roba un 1, lo supera y gana
        q.terminarTurno();
        ev = hastaHumano(q);
        assertTipos(ev, ROBO, PLANTADO, FIN_RONDA);
        assertEquals(19, q.total(H));
        assertEquals(H, ev.get(2).jugador);
    }

    @Test
    public void plantarsePierdeSoloPorDebajoDelOtroYSoloCuandoDecideElHumano() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {2, 3}, new int[] {9, 1});
        assertFalse("antes de robar no decide", p.plantarsePierde());
        hastaHumano(p);
        assertEquals(2, p.total(H));
        assertFalse("por delante", p.plantarsePierde());
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(5, p.total(H));
        assertEquals(9, p.total(R));
        assertFalse(p.plantado(R));
        assertTrue("por debajo de lo que el otro ya tiene, aunque siga jugando", p.plantarsePierde());
        p.jugarCarta(0, true);
        p.jugarCarta(1, true);   // la segunda no cuenta: una por turno
        assertEquals(6, p.total(H));
        assertTrue(p.plantarsePierde());
    }

    @Test
    public void unaPartidaGuardadaConLasReglasDeAntesNoHaceRobarAQuienYaGana() throws Exception {
        // el humano con 19 sin plantar y a punto de robar, contra un rival plantado con 18: asi quedaba antes
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 9, 5}, new int[] {10, 8});
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(19, p.total(H));
        JSONObject o = new JSONObject(p.guardar());
        o.put("fase", JuegoPartida.FASE_ROBAR);
        o.put("turno", H);
        o.put("jugada", false);
        JSONObject rival = o.getJSONArray("jugadores").getJSONObject(R);
        rival.put("plantado", true);
        rival.put("mesa", new org.json.JSONArray("[10,8]"));
        rival.put("origen", new org.json.JSONArray("[\"\",\"\"]"));
        JuegoPartida q = JuegoPartida.recuperar(o.toString());
        assertNotNull("la partida de antes se sigue pudiendo recuperar", q);
        assertEquals(18, q.total(R));
        assertTrue(q.plantado(R));
        List<JuegoPartida.Evento> ev = q.avanzar();
        assertTipos(ev, PLANTADO, FIN_RONDA);
        assertEquals(H, ev.get(1).jugador);
        assertEquals("sin robar", 2, q.enMesa(H));
        assertEquals(19, q.total(H));
    }

    // ------------------------------------------------------------------ mesa llena

    /**
     * El humano con ocho cartas en la mesa (12) y decidiendo, contra un rival plantado con 18. (Con un rival que
     * tambien fuera llenando su mesa no valdria: al llegar a ocho cartas cierra el con una de mano.)
     */
    private static JuegoPartida conOchoCartas(String mano, int novena) {
        JuegoPartida p = preparada(VET, mano, UNOS, new int[] {1, 1, 1, 1, 2, 2, 2, 2, novena}, new int[] {10, 8});
        for (int i = 0; i < 8; i++) {
            hastaHumano(p);
            assertEquals(i + 1, p.enMesa(H));
            if (i < 7) p.terminarTurno();
        }
        assertEquals(12, p.total(H));
        assertTrue(p.plantado(R));
        assertEquals(18, p.total(R));
        return p;
    }

    @Test
    public void llenarLaMesaSinPasarseGanaLaRondaAlMomento() {
        JuegoPartida p = conOchoCartas(UNOS, 3);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, MESA_LLENA, FIN_RONDA);
        JuegoPartida.Evento fin = ev.get(ev.size() - 1);
        assertEquals(H, fin.jugador);
        assertEquals(JuegoPartida.MOTIVO_MESA, fin.valor);
        assertEquals(9, p.enMesa(H));
        assertEquals("gana con 15 aunque el rival este plantado con 18", 15, p.total(H));
        assertFalse("gana sin plantarse", p.plantado(H));
        assertEquals(1, p.rondasGanadas(H));
    }

    @Test
    public void laNovenaCartaPuedeSerDeMano() {
        JuegoPartida p = conOchoCartas("n2,p1,p1,p1", 3);
        List<JuegoPartida.Evento> ev = p.jugarCarta(0, true);
        assertTipos(ev, CARTA, MESA_LLENA, FIN_RONDA);
        assertEquals(10, p.total(H));
        assertEquals(H, ev.get(2).jugador);
        assertEquals(JuegoCarta.negativa(2), p.cartaMesa(H, 8));
        assertEquals(-2, p.valorMesa(H, 8));
    }

    @Test
    public void elRivalCierraSuMesaConUnaCartaDeMano() {
        // los dos van llenando la mesa con cartas pequenas; el rival, con ocho, juega una +1 y gana antes del noveno robo del humano
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {1, 1, 1, 1, 2, 2, 2, 2, 3}, RIVAL_LENTO);
        List<JuegoPartida.Evento> ev = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ev = hastaHumano(p);
            if (p.esperaHumano()) p.terminarTurno();
        }
        ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, CARTA, MESA_LLENA, FIN_RONDA);
        assertEquals(R, ev.get(ev.size() - 1).jugador);
        assertEquals(JuegoPartida.MOTIVO_MESA, ev.get(ev.size() - 1).valor);
        assertEquals(9, p.enMesa(R));
        assertEquals(13, p.total(R));
        assertEquals(8, p.enMesa(H));
        assertEquals(0, p.jugadasIlegales());
    }

    @Test
    public void laNovenaCartaQuePasaDeVeintePierdeAunqueHayaNegativas() {
        JuegoPartida p = conOchoCartas("n4,n4,n4,n4", 10);
        p.terminarTurno();
        List<JuegoPartida.Evento> ev = hastaHumano(p);
        assertAcabaEn(ev, ROBO, PASADO, FIN_RONDA);   // 22 con la mesa llena: no queda hueco para la -4
        assertEquals(22, p.total(H));
        assertEquals(1, p.rondasGanadas(R));
    }

    // ------------------------------------------------------------------ cartas de mano

    @Test
    public void laCartaDobleSeJuegaConCadaSigno() {
        JuegoPartida p = preparada(VET, "d3,d3,p2,n2", UNOS, new int[] {10}, RIVAL_LENTO);
        hastaHumano(p);
        assertEquals(13, p.totalCon(0, true));
        assertEquals(7, p.totalCon(0, false));
        List<JuegoPartida.Evento> ev = p.jugarCarta(0, true);
        assertTipos(ev, CARTA);
        assertEquals(3, ev.get(0).valor);
        assertEquals(13, p.total(H));
        assertEquals(3, p.valorMesa(H, 1));
        assertEquals(JuegoCarta.doble(3), p.cartaMesa(H, 1));

        p = preparada(VET, "d3,d3,p2,n2", UNOS, new int[] {10}, RIVAL_LENTO);
        hastaHumano(p);
        ev = p.jugarCarta(0, false);
        assertEquals(-3, ev.get(0).valor);
        assertEquals(7, p.total(H));
        assertEquals(-3, p.valorMesa(H, 1));

        // en las sencillas el signo pedido no cuenta
        p = preparada(VET, "d3,d3,p2,n2", UNOS, new int[] {10}, RIVAL_LENTO);
        hastaHumano(p);
        p.jugarCarta(2, false);
        assertEquals(12, p.total(H));
        p = preparada(VET, "d3,d3,p2,n2", UNOS, new int[] {10}, RIVAL_LENTO);
        hastaHumano(p);
        p.jugarCarta(3, true);
        assertEquals(8, p.total(H));
    }

    @Test
    public void lasJugadasValidasIncluyenLosDosSignosDeLaDoble() {
        JuegoPartida p = preparada(VET, "d3,p2,n2,d1", UNOS, new int[] {10}, RIVAL_LENTO);
        assertTrue("antes de robar no hay jugadas", p.jugadasValidas().isEmpty());
        hastaHumano(p);
        List<JuegoPartida.Jugada> validas = p.jugadasValidas();
        assertEquals("d3 x2, p2, n2, d1 x2, terminar y plantarse", 8, validas.size());
        for (JuegoPartida.Jugada j : validas) assertTrue(p.valida(j));
        assertFalse(p.valida(JuegoPartida.Jugada.carta(4, true)));
        assertFalse(p.valida(JuegoPartida.Jugada.carta(-1, true)));
        assertFalse(p.valida(null));
        for (int i = 0; i < 4; i++) assertTrue(p.puedeJugarCarta(i));
        assertTrue(p.puedeTerminar());
    }

    @Test
    public void soloUnaCartaDeManoPorTurno() {
        JuegoPartida p = preparada(VET, "p2,p3,n2,d1", UNOS, new int[] {5, 4}, RIVAL_LENTO);
        hastaHumano(p);
        assertTipos(p.jugarCarta(0, true), CARTA);
        assertEquals(7, p.total(H));
        assertTrue(p.cartaJugada());
        for (int i = 0; i < 4; i++) assertFalse(p.puedeJugarCarta(i));
        String antes = p.guardar();
        assertTrue("la segunda carta del turno no se juega", p.jugarCarta(1, true).isEmpty());
        assertEquals(antes, p.guardar());
        assertEquals("solo queda terminar o plantarse", 2, p.jugadasValidas().size());
        assertTrue(p.puedeTerminar());

        assertTipos(p.terminarTurno(), TURNO_FIN);
        hastaHumano(p);
        assertFalse(p.cartaJugada());
        assertTrue("en el turno siguiente puede jugar otra", p.puedeJugarCarta(1));
        assertTipos(p.jugarCarta(1, true), CARTA);
        assertEquals(5 + 2 + 4 + 3, p.total(H));
    }

    @Test
    public void laCartaUsadaNoVuelveEnTodaLaPartida() {
        JuegoPartida p = preparada(VET, "p2,p3,n2,d1", UNOS, new int[] {10, 9}, RIVAL_SE_PASA);
        hastaHumano(p);
        p.jugarCarta(0, true);
        assertTrue(p.usada(H, 0));
        assertEquals(3, p.enMano(H));
        assertEquals("el hueco sigue ensenando que carta era", JuegoCarta.positiva(2), p.mano(H, 0));
        p.terminarTurno();
        hastaHumano(p);
        assertFalse("gastada: tampoco en otro turno", p.puedeJugarCarta(0));
        assertTrue(p.jugarCarta(0, true).isEmpty());
        p.plantarse();   // 21: se pasa y pierde la ronda
        assertEquals(1, p.rondasGanadas(R));

        p.avanzar();     // ronda 2
        p = amanar(p, null, null, new int[] {5}, RIVAL_LENTO);
        hastaHumano(p);
        assertTrue(p.esperaHumano());
        assertTrue("ni en otra ronda", p.usada(H, 0));
        assertFalse(p.puedeJugarCarta(0));
        assertTrue(p.jugarCarta(0, true).isEmpty());
        assertEquals(3, p.enMano(H));
        assertEquals(6, p.jugadasValidas().size());   // p3, n2, d1 x2, terminar y plantarse
    }

    @Test
    public void elRivalJuegaPasoAPaso() {
        JuegoPartida p = preparada(VET, UNOS, "p4,p1,p1,p1", new int[] {5, 5}, new int[] {10, 5});
        hastaHumano(p);
        p.terminarTurno();
        assertTipos(p.avanzar(), ROBO);        // el rival roba 10...
        assertEquals(R, p.turno());
        assertEquals(JuegoPartida.FASE_DECIDIR, p.fase());
        assertTipos(p.avanzar(), TURNO_FIN);   // ...y en otro paso decide
        hastaHumano(p);
        p.terminarTurno();
        assertTipos(p.avanzar(), ROBO);        // 15
        List<JuegoPartida.Evento> ev = p.avanzar();
        assertTipos(ev, CARTA);                // +4: se queda en 19
        assertEquals(R, ev.get(0).jugador);
        assertEquals(JuegoCarta.positiva(4), ev.get(0).carta);
        assertEquals(0, ev.get(0).indice);
        assertEquals(19, ev.get(0).total);
        assertEquals(JuegoPartida.FASE_DECIDIR, p.fase());
        assertEquals(R, p.turno());
        assertTrue(p.usada(R, 0));
        ev = p.avanzar();
        assertTipos(ev, PLANTADO);             // y plantarse es otro paso mas
        assertEquals(0, ev.get(0).valor);
        assertTrue(p.plantado(R));
        assertEquals(H, p.turno());
        assertEquals(0, p.jugadasIlegales());
    }

    @Test
    public void fueraDeSuMomentoLasAccionesDelHumanoNoHacenNada() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {5}, new int[] {10, 5});
        String antes = p.guardar();            // por robar
        assertTrue(p.jugarCarta(0, true).isEmpty());
        assertTrue(p.terminarTurno().isEmpty());
        assertTrue(p.plantarse().isEmpty());
        assertEquals(antes, p.guardar());
        hastaHumano(p);
        p.terminarTurno();
        p.avanzar();                           // el rival ha robado y le toca decidir a el
        antes = p.guardar();
        assertTrue(p.jugarCarta(0, true).isEmpty());
        assertTrue(p.terminarTurno().isEmpty());
        assertTrue(p.plantarse().isEmpty());
        assertFalse(p.puedeTerminar());
        assertEquals(antes, p.guardar());
    }

    // ------------------------------------------------------------------ rondas y partida

    @Test
    public void empiezaQuienPerdioLaRondaAnteriorYTrasUnEmpateElOtro() {
        // ronda 1: empieza el humano y se pasa
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10, 6, 10}, RIVAL_LENTO);
        assertEquals(H, p.empieza());
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(R, p.ganadorRonda());
        assertEquals("empieza quien perdio", H, p.empieza());

        // ronda 2: la empieza el humano y la gana
        List<JuegoPartida.Evento> ev = p.avanzar();
        assertEquals(2, ev.get(0).valor);
        assertEquals(H, ev.get(0).jugador);
        p = amanar(p, null, null, new int[] {10, 10}, RIVAL_SE_PASA);
        assertEquals(H, hastaHumano(p).get(0).jugador);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(H, p.ganadorRonda());
        assertEquals(R, p.empieza());

        // ronda 3: la empieza el rival y acaba en empate
        ev = p.avanzar();
        assertEquals(3, ev.get(0).valor);
        assertEquals(R, ev.get(0).jugador);
        assertEquals(R, p.turno());
        p = amanar(p, null, null, new int[] {10, 10}, RIVAL_20);
        ev = hastaHumano(p);
        assertEquals("el primer robo de la ronda es del rival", R, ev.get(0).jugador);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(JuegoPartida.NADIE, p.ganadorRonda());
        assertEquals("tras un empate empieza el que no empezo", H, p.empieza());

        // ronda 4: la empieza el humano; otro empate
        ev = p.avanzar();
        assertEquals(4, ev.get(0).valor);
        assertEquals(H, ev.get(0).jugador);
        p = amanar(p, null, null, new int[] {10, 10}, RIVAL_20);
        hastaHumano(p);
        p.terminarTurno();
        hastaHumano(p);
        assertEquals(JuegoPartida.NADIE, p.ganadorRonda());
        assertEquals(R, p.empieza());
        assertEquals(1, p.rondasGanadas(H));
        assertEquals(1, p.rondasGanadas(R));
    }

    /** Juega una ronda en la que el humano clava 20 y el rival se pasa (o los dos clavan 20, si {@code empate}). */
    private static JuegoPartida rondaDelHumano(JuegoPartida p, boolean empate, List<JuegoPartida.Evento> todos) {
        todos.addAll(p.avanzar());
        p = amanar(p, UNOS, UNOS, new int[] {10, 10}, empate ? RIVAL_20 : RIVAL_SE_PASA);
        todos.addAll(hastaHumano(p));
        todos.addAll(p.terminarTurno());
        todos.addAll(hastaHumano(p));
        return p;
    }

    @Test
    public void ganaLaPartidaQuienGanaTresRondas() {
        JuegoPartida p = JuegoPartida.nueva(VET, JuegoCarta.deFabrica(), new Random(5));
        List<JuegoPartida.Evento> ev = new ArrayList<>();
        p = rondaDelHumano(p, false, ev);
        p = rondaDelHumano(p, false, ev);
        assertEquals(2, p.rondasGanadas(H));
        assertFalse(p.terminada());
        assertEquals(JuegoPartida.NADIE, p.ganador());
        p = rondaDelHumano(p, true, ev);    // un empate en medio no cuenta
        assertEquals(2, p.rondasGanadas(H));
        assertFalse(p.terminada());
        assertNull(primero(ev, FIN_PARTIDA));

        ev.clear();
        p = rondaDelHumano(p, false, ev);
        assertAcabaEn(ev, PASADO, FIN_RONDA, FIN_PARTIDA);
        JuegoPartida.Evento fin = ev.get(ev.size() - 1);
        assertEquals(H, fin.jugador);
        assertEquals(JuegoPartida.MOTIVO_RONDAS, fin.valor);
        assertEquals(3, ev.get(ev.size() - 2).total);   // rondas del ganador en el fin de ronda
        assertTrue(p.terminada());
        assertEquals(H, p.ganador());
        assertEquals(3, p.rondasGanadas(H));
        assertEquals(0, p.rondasGanadas(R));
        assertEquals(4, p.ronda());
        assertFalse(p.abandonada());

        // terminada, ya no pasa nada
        assertTrue(p.avanzar().isEmpty());
        assertTrue(p.plantarse().isEmpty());
        assertTrue(p.jugadasValidas().isEmpty());
        assertTrue(p.abandonar().isEmpty());
        assertEquals(H, p.ganador());
    }

    @Test
    public void elRivalTambienGanaLaPartida() {
        JuegoPartida p = JuegoPartida.nueva(VET, JuegoCarta.deFabrica(), new Random(5));
        List<JuegoPartida.Evento> ev = new ArrayList<>();
        for (int ronda = 1; ronda <= 3; ronda++) {
            assertFalse(p.terminada());
            p.avanzar();
            p = amanar(p, UNOS, UNOS, new int[] {10, 6, 10}, RIVAL_LENTO);
            assertEquals("perdio la anterior: empieza el", H, p.turno());
            for (int turno = 0; turno < 3; turno++) {
                ev = hastaHumano(p);
                if (p.esperaHumano()) p.terminarTurno();
            }
            assertEquals(ronda, p.rondasGanadas(R));
        }
        assertAcabaEn(ev, PASADO, FIN_RONDA, FIN_PARTIDA);
        assertTrue(p.terminada());
        assertEquals(R, p.ganador());
        assertEquals(3, p.ronda());
    }

    @Test
    public void abandonarPierdeLaPartida() {
        JuegoPartida p = preparada(VET, UNOS, UNOS, new int[] {10}, RIVAL_LENTO);
        hastaHumano(p);
        List<JuegoPartida.Evento> ev = p.abandonar();
        assertTipos(ev, FIN_PARTIDA);
        assertEquals(R, ev.get(0).jugador);
        assertEquals(JuegoPartida.MOTIVO_ABANDONO, ev.get(0).valor);
        assertTrue(p.terminada());
        assertTrue(p.abandonada());
        assertEquals(R, p.ganador());
        assertTrue(p.terminarTurno().isEmpty());
        assertTrue(p.avanzar().isEmpty());
    }

    /**
     * Partidas enteras de los tres niveles, siguiendo solo los eventos: lo que cuentan (totales, mesas, plantados,
     * rondas) coincide paso a paso con el estado, y cada fin de ronda trae el motivo que le corresponde. La interfaz
     * anima a partir de estos eventos, asi que no puede faltar ni sobrar ninguno.
     */
    @Test
    public void losEventosCuentanTodoLoQuePasa() {
        List<JuegoCarta> variado = JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
        int[] motivos = new int[6];
        int sinPlantarse = 0;   // rondas que alguien gano sin plantarse: el otro se planto por debajo
        for (int nivel = JuegoRival.APRENDIZ; nivel <= JuegoRival.MAESTRO; nivel++) {
            for (int semilla = 0; semilla < 150; semilla++) {
                JuegoPartida p = JuegoPartida.nueva(nivel, variado, new Random(semilla));
                int[] total = new int[2];
                int[] enMesa = new int[2];
                boolean[] plantado = new boolean[2];
                int[] rondas = new int[2];
                int ronda = 0;
                boolean enRonda = false;
                boolean fin = false;
                while (!p.terminada()) {
                    boolean decideHumano = p.esperaHumano();
                    List<JuegoPartida.Evento> ev = decideHumano ? p.ejecutar(JuegoArnes.referencia(p.situacion(H))) : p.avanzar();
                    assertFalse("cada paso hace algo", ev.isEmpty());
                    for (JuegoPartida.Evento e : ev) {
                        String donde = "nivel " + nivel + " semilla " + semilla + " ronda " + ronda + ": " + ev;
                        assertFalse(donde, fin);
                        int j = e.jugador;
                        if (e.tipo == JuegoPartida.Evento.RONDA) {
                            assertFalse(donde, enRonda);
                            enRonda = true;
                            assertEquals(donde, ++ronda, e.valor);
                            for (int k = 0; k < 2; k++) {
                                total[k] = 0;
                                enMesa[k] = 0;
                                plantado[k] = false;
                            }
                            continue;
                        }
                        assertEquals(donde, e.tipo != FIN_PARTIDA, enRonda);   // el fin de partida llega tras el fin de su ultima ronda
                        if (e.tipo == ROBO) {
                            assertTrue(donde, e.valor >= 1 && e.valor <= 10);
                            assertFalse(donde, plantado[j]);
                            total[j] += e.valor;
                            enMesa[j]++;
                            assertEquals(donde, total[j], e.total);
                        } else if (e.tipo == CARTA) {
                            assertEquals(donde, p.mano(j, e.indice), e.carta);
                            assertTrue(donde, e.valor == e.carta.efecto(true) || e.valor == e.carta.efecto(false));
                            total[j] += e.valor;
                            enMesa[j]++;
                            assertEquals(donde, total[j], e.total);
                        } else if (e.tipo == TURNO_FIN) {
                            assertEquals(donde, total[j], e.total);
                            assertTrue(donde, e.total < 20);
                        } else if (e.tipo == PLANTADO) {
                            assertEquals(donde, total[j], e.total);
                            assertTrue(donde, e.total <= 20);
                            assertEquals(donde, e.total == 20 ? 1 : 0, e.valor);
                            plantado[j] = true;
                        } else if (e.tipo == PASADO) {
                            assertEquals(donde, total[j], e.total);
                            assertTrue(donde, e.total > 20);
                        } else if (e.tipo == MESA_LLENA) {
                            assertEquals(donde, 9, enMesa[j]);
                            assertTrue(donde, e.total <= 20);
                        } else if (e.tipo == FIN_RONDA) {
                            enRonda = false;
                            motivos[e.valor]++;
                            if (j == JuegoPartida.NADIE) {
                                assertEquals(donde, JuegoPartida.MOTIVO_EMPATE, e.valor);
                                assertTrue(donde, plantado[H] && plantado[R] && total[H] == total[R]);
                                assertEquals(donde, 0, e.total);
                            } else {
                                assertEquals(donde, ++rondas[j], e.total);
                                if (e.valor == JuegoPartida.MOTIVO_TOTAL) {
                                    // el que pierde esta plantado; el que gana, plantado tambien o por delante cuando el otro se planto
                                    assertTrue(donde, plantado[1 - j] && total[j] > total[1 - j] && total[j] <= 20);
                                    if (!plantado[j]) sinPlantarse++;
                                } else if (e.valor == JuegoPartida.MOTIVO_PASARSE) {
                                    assertTrue(donde, total[1 - j] > 20 && total[j] <= 20);
                                } else {
                                    assertEquals(donde, JuegoPartida.MOTIVO_MESA, e.valor);
                                    assertTrue(donde, enMesa[j] == 9 && total[j] <= 20);
                                }
                            }
                        } else {
                            assertEquals(donde, FIN_PARTIDA, e.tipo);
                            assertEquals(donde, JuegoPartida.MOTIVO_RONDAS, e.valor);
                            assertEquals(donde, 3, rondas[j]);
                            fin = true;
                        }
                    }
                    for (int k = 0; k < 2; k++) {
                        assertEquals(total[k], p.total(k));
                        assertEquals(enMesa[k], p.enMesa(k));
                        assertEquals(plantado[k], p.plantado(k));
                        assertEquals(rondas[k], p.rondasGanadas(k));
                        assertTrue(p.enMesa(k) <= JuegoPartida.MESA_MAX);
                    }
                    assertEquals(ronda, p.ronda());
                    if (p.esperaHumano()) assertTrue("con 20 o con la mesa llena no hay nada que decidir", p.total(H) != 20 && p.enMesa(H) < 9);
                    // en una ronda en marcha nadie va por delante de un plantado sin pasarse: eso ya la habria acabado
                    if (enRonda) {
                        for (int k = 0; k < 2; k++) {
                            if (plantado[k] && !plantado[1 - k]) {
                                assertTrue("nivel " + nivel + " semilla " + semilla + ": " + ev, total[1 - k] <= total[k] || total[1 - k] > 20);
                            }
                        }
                    }
                }
                assertTrue(fin);
                assertEquals(0, p.jugadasIlegales());
            }
        }
        // en 450 partidas se ven todos los finales de ronda
        assertTrue(motivos[JuegoPartida.MOTIVO_TOTAL] > 100);
        assertTrue(motivos[JuegoPartida.MOTIVO_EMPATE] > 50);
        assertTrue(motivos[JuegoPartida.MOTIVO_PASARSE] > 100);
        assertTrue("tambien el de plantarse por debajo del otro: " + sinPlantarse, sinPlantarse > 0);
    }

    @Test
    public void conElMismoAzarLaPartidaEsLaMisma() {
        for (int nivel = JuegoRival.APRENDIZ; nivel <= JuegoRival.MAESTRO; nivel++) {
            JuegoPartida a = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(2024));
            JuegoPartida b = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(2024));
            assertTrue(JuegoArnes.jugarEntera(a) > 0);
            assertTrue(JuegoArnes.jugarEntera(b) > 0);
            assertEquals(a.guardar(), b.guardar());
            JuegoPartida c = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(2025));
            JuegoArnes.jugarEntera(c);
            assertFalse("otra semilla, otra partida", a.guardar().equals(c.guardar()));
        }
    }
}
