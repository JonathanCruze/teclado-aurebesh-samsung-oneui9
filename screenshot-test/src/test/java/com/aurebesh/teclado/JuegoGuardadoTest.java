package com.aurebesh.teclado;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Random;

import static com.aurebesh.teclado.JuegoArnes.H;
import static com.aurebesh.teclado.JuegoArnes.R;
import static com.aurebesh.teclado.JuegoArnes.hastaHumano;
import static com.aurebesh.teclado.JuegoArnes.preparada;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Guardar y recuperar una partida del juego de cartas ({@link JuegoPartida#guardar}, {@link JuegoPartida#recuperar}): una
 * partida a medias se retoma identica (mismo estado, mismas cartas por venir, mismas decisiones del rival) se corte
 * donde se corte, y un texto estropeado no se convierte nunca en una partida.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class JuegoGuardadoTest {

    /** Un mazo lateral con las tres clases de carta, para que en las mesas guardadas haya de todo. */
    private static List<JuegoCarta> mazoVariado() {
        return JuegoCarta.leerLista("p1,p2,p3,p4,p5,p6,n2,n4,d2,d4");
    }

    /** Un paso de la partida: decide la referencia si le toca al humano; si no, el paso automatico. */
    private static List<JuegoPartida.Evento> paso(JuegoPartida p) {
        if (p.esperaHumano()) return p.ejecutar(JuegoArnes.referencia(p.situacion(H)));
        return p.avanzar();
    }

    private static void assertMismoEstado(JuegoPartida a, JuegoPartida b) {
        assertEquals(a.nivel(), b.nivel());
        assertEquals(a.fase(), b.fase());
        assertEquals(a.ronda(), b.ronda());
        assertEquals(a.turno(), b.turno());
        assertEquals(a.empieza(), b.empieza());
        assertEquals(a.cartaJugada(), b.cartaJugada());
        assertEquals(a.ganadorRonda(), b.ganadorRonda());
        assertEquals(a.ganador(), b.ganador());
        assertEquals(a.terminada(), b.terminada());
        assertEquals(a.abandonada(), b.abandonada());
        assertEquals(a.esperaHumano(), b.esperaHumano());
        for (int j = 0; j < 2; j++) {
            assertEquals(a.rondasGanadas(j), b.rondasGanadas(j));
            assertEquals(a.total(j), b.total(j));
            assertEquals(a.plantado(j), b.plantado(j));
            assertEquals(a.enMesa(j), b.enMesa(j));
            assertEquals(a.enMano(j), b.enMano(j));
            for (int i = 0; i < a.enMesa(j); i++) {
                assertEquals(a.valorMesa(j, i), b.valorMesa(j, i));
                assertEquals(a.cartaMesa(j, i), b.cartaMesa(j, i));
            }
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                assertEquals(a.mano(j, i), b.mano(j, i));
                assertEquals(a.usada(j, i), b.usada(j, i));
            }
        }
        assertEquals(a.jugadasValidas().toString(), b.jugadasValidas().toString());
    }

    @Test
    public void unaPartidaAMediasSeRetomaIdentica() {
        int cortadasDecidiendo = 0;
        for (int nivel = JuegoRival.APRENDIZ; nivel <= JuegoRival.MAESTRO; nivel++) {
            for (int semilla = 0; semilla < 40; semilla++) {
                JuegoPartida a = JuegoPartida.nueva(nivel, mazoVariado(), new Random(semilla));
                int corte = 1 + new Random(semilla * 31 + nivel).nextInt(70);
                for (int i = 0; i < corte && !a.terminada(); i++) paso(a);
                if (a.fase() == JuegoPartida.FASE_DECIDIR) cortadasDecidiendo++;

                String texto = a.guardar();
                JuegoPartida b = JuegoPartida.recuperar(texto);
                assertNotNull("nivel " + nivel + " semilla " + semilla, b);
                assertEquals(texto, b.guardar());
                assertMismoEstado(a, b);

                // las dos siguen igual hasta el final: mismos eventos en cada paso
                int pasos = 0;
                while (!a.terminada()) {
                    String ea = paso(a).toString();
                    String eb = paso(b).toString();
                    assertEquals("nivel " + nivel + " semilla " + semilla + " paso " + pasos, ea, eb);
                    assertTrue(++pasos < 5000);
                }
                assertTrue(b.terminada());
                assertEquals(a.guardar(), b.guardar());
                assertMismoEstado(a, b);
            }
        }
        assertTrue("hay cortes en mitad de un turno", cortadasDecidiendo > 20);
    }

    @Test
    public void seGuardaYSeRecuperaEnCualquierPaso() {
        for (int nivel = JuegoRival.APRENDIZ; nivel <= JuegoRival.MAESTRO; nivel++) {
            for (int semilla = 100; semilla < 106; semilla++) {
                JuegoPartida p = JuegoPartida.nueva(nivel, mazoVariado(), new Random(semilla));
                int pasos = 0;
                while (true) {
                    String texto = p.guardar();
                    JuegoPartida q = JuegoPartida.recuperar(texto);
                    assertNotNull("nivel " + nivel + " semilla " + semilla + " paso " + pasos + ": " + texto, q);
                    assertEquals(texto, q.guardar());
                    if (p.terminada()) break;
                    p = q;            // sigue con la recuperada: como si la app se cerrara tras cada paso
                    paso(p);
                    assertTrue(++pasos < 5000);
                }
                assertTrue(p.ronda() >= 3);
            }
        }
    }

    @Test
    public void recuperaLaMesaLaManoYElTurno() {
        JuegoPartida p = preparada(JuegoRival.VETERANO, "d3,p2,n2,d1", "p4,p1,p1,p1", new int[] {10, 4}, new int[] {10, 5});
        hastaHumano(p);
        p.jugarCarta(0, false);        // 10 - 3 = 7
        p.terminarTurno();
        hastaHumano(p);                // el rival roba 10 y sigue; el humano roba 4
        JuegoPartida q = JuegoPartida.recuperar(p.guardar());
        assertNotNull(q);
        assertTrue(q.esperaHumano());
        assertEquals(1, q.ronda());
        assertEquals(11, q.total(H));
        assertEquals(3, q.enMesa(H));
        assertEquals(10, q.valorMesa(H, 0));
        assertNull(q.cartaMesa(H, 0));
        assertEquals(-3, q.valorMesa(H, 1));
        assertEquals(JuegoCarta.doble(3), q.cartaMesa(H, 1));
        assertEquals(4, q.valorMesa(H, 2));
        assertTrue(q.usada(H, 0));
        assertFalse(q.usada(H, 1));
        assertEquals(JuegoCarta.doble(3), q.mano(H, 0));
        assertEquals(JuegoCarta.doble(1), q.mano(H, 3));
        assertEquals(10, q.total(R));
        assertEquals(JuegoCarta.positiva(4), q.mano(R, 0));
        assertFalse(q.cartaJugada());

        // a mitad de turno, con la carta ya jugada: sigue sin poder jugar otra
        q.jugarCarta(1, true);
        JuegoPartida r = JuegoPartida.recuperar(q.guardar());
        assertTrue(r.cartaJugada());
        assertFalse(r.puedeJugarCarta(2));
        assertEquals(13, r.total(H));

        // y el rival hace lo mismo en las dos: roba 5, juega su +4 y se planta
        q.terminarTurno();
        r.terminarTurno();
        assertEquals(hastaHumano(q).toString(), hastaHumano(r).toString());
        assertTrue(r.plantado(R));
        assertEquals(19, r.total(R));
    }

    @Test
    public void laPartidaTerminadaSeRecuperaTerminada() {
        JuegoPartida p = JuegoPartida.nueva(JuegoRival.APRENDIZ, JuegoCarta.deFabrica(), new Random(9));
        JuegoArnes.jugarEntera(p);
        JuegoPartida q = JuegoPartida.recuperar(p.guardar());
        assertNotNull(q);
        assertTrue(q.terminada());
        assertEquals(p.ganador(), q.ganador());
        assertEquals(3, q.rondasGanadas(q.ganador()));
        assertTrue(q.avanzar().isEmpty());

        JuegoPartida a = preparada(JuegoRival.MAESTRO, null, null, new int[] {5}, new int[] {5});
        hastaHumano(a);
        a.abandonar();
        JuegoPartida b = JuegoPartida.recuperar(a.guardar());
        assertNotNull(b);
        assertTrue(b.terminada());
        assertTrue(b.abandonada());
        assertEquals(R, b.ganador());
    }

    // ------------------------------------------------------------------ textos estropeados

    /** Un guardado valido de una partida a medias (el humano decide, con cartas en las dos mesas). */
    private static String guardadoValido() {
        JuegoPartida p = preparada(JuegoRival.VETERANO, "d3,p2,n2,d1", "p4,p1,p1,p1", new int[] {10, 4}, new int[] {10, 5});
        hastaHumano(p);
        p.jugarCarta(0, false);
        p.terminarTurno();
        hastaHumano(p);
        assertNotNull(JuegoPartida.recuperar(p.guardar()));
        return p.guardar();
    }

    private static String conCampo(String texto, String clave, Object valor) throws Exception {
        JSONObject o = new JSONObject(texto);
        if (valor == null) o.remove(clave); else o.put(clave, valor);
        return o.toString();
    }

    private static String conCampoDeJugador(String texto, int jugador, String clave, Object valor) throws Exception {
        JSONObject o = new JSONObject(texto);
        JSONObject j = o.getJSONArray("jugadores").getJSONObject(jugador);
        if (valor == null) j.remove(clave); else j.put(clave, valor);
        return o.toString();
    }

    @Test
    public void unTextoQueNoEsUnaPartidaDevuelveNull() {
        String bueno = guardadoValido();
        String[] malos = {null, "", " ", "nada", "{}", "[]", "null", "42", "{\"v\":1}",
                bueno.substring(0, bueno.length() / 2), bueno.substring(1)};
        for (String m : malos) assertNull(String.valueOf(m), JuegoPartida.recuperar(m));
    }

    @Test
    public void unCampoEstropeadoAnulaLaPartidaEntera() throws Exception {
        String bueno = guardadoValido();
        String mazo = new JSONObject(bueno).getJSONArray("jugadores").getJSONObject(0).getString("mazo");
        String[][] deArriba = {
                {"v", "2"}, {"v", null}, {"nivel", "3"}, {"nivel", "-1"}, {"fase", "4"}, {"fase", "-1"}, {"turno", "2"},
                {"empieza", "5"}, {"ronda", "-3"}, {"ronda", "0"}, {"ultima", "2"}, {"ganador", "1"}, {"ganador", "7"},
                {"semilla", "doce"}, {"semilla", null}, {"jugada", null}, {"abandono", "true"}, {"fase", "3"},
                {"jugadores", null}};
        for (String[] caso : deArriba) {
            Object valor = caso[1] == null ? null : esNumero(caso[1]) ? (Object) Integer.valueOf(caso[1]) : "true".equals(caso[1]) ? (Object) Boolean.TRUE : caso[1];
            assertNull(caso[0] + "=" + caso[1], JuegoPartida.recuperar(conCampo(bueno, caso[0], valor)));
        }
        Object[][] deJugador = {
                {"ganadas", 4}, {"ganadas", -1}, {"ganadas", "muchas"}, {"plantado", true},
                {"mano", "p1,p2,p3"}, {"mano", "p1,p2,p3,p4,p5"}, {"mano", "p1,p2,p3,x9"}, {"mano", ""}, {"mano", null},
                {"usada", "01"}, {"usada", "0a00"}, {"usada", "00000"},
                {"mazo", mazo.substring(1)}, {"mazo", mazo + "1"}, {"mazo", "x" + mazo.substring(1)},
                {"mazo", (mazo.charAt(0) == '1' ? '2' : '1') + mazo.substring(1)},   // cinco cartas de un valor y tres de otro
                {"mazo", mazo.substring(20) + mazo.substring(0, 20)},                // un mazo posible, pero la mesa no sale de el
                {"mesa", new JSONArray("[10,-3]")}, {"mesa", new JSONArray("[10,-2,4]")}, {"mesa", new JSONArray("[9,-3,4]")},
                {"mesa", new JSONArray("[1,1,1,1,1,1,1,1,1,1]")}, {"mesa", null},
                {"origen", new JSONArray("[\"\",\"d9\",\"\"]")}, {"origen", new JSONArray("[\"\",\"p2\",\"\"]")},
                {"origen", new JSONArray("[\"\",\"\"]")}, {"origen", null}};
        for (Object[] caso : deJugador) {
            assertNull("humano " + caso[0] + "=" + caso[1], JuegoPartida.recuperar(conCampoDeJugador(bueno, 0, (String) caso[0], caso[1])));
        }
        // mas cartas de mano en la mesa que huecos gastados
        assertNull(JuegoPartida.recuperar(conCampoDeJugador(bueno, 0, "usada", "0000")));
        // un solo jugador
        JSONObject o = new JSONObject(bueno);
        o.getJSONArray("jugadores").remove(1);
        assertNull(JuegoPartida.recuperar(o.toString()));
        // y el bueno sigue siendo bueno
        assertNotNull(JuegoPartida.recuperar(bueno));
    }

    private static boolean esNumero(String s) {
        return s.matches("-?\\d+");
    }

    @Test
    public void laSemillaLargaNoPierdePrecision() throws Exception {
        // un long de 19 cifras no cabe en un double: si se guardara como numero, la partida recuperada barajaria distinto
        JuegoPartida p = JuegoPartida.nueva(JuegoRival.MAESTRO, JuegoCarta.deFabrica(), new Random(77));
        p.avanzar();
        String semilla = new JSONObject(p.guardar()).getString("semilla");
        assertTrue(semilla, Math.abs(Long.parseLong(semilla)) > (1L << 53));
        JuegoPartida q = JuegoPartida.recuperar(p.guardar());
        JuegoArnes.jugarEntera(p);
        JuegoArnes.jugarEntera(q);
        assertEquals(p.guardar(), q.guardar());
    }
}
