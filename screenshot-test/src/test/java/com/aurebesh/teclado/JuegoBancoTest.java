package com.aurebesh.teclado;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.aurebesh.teclado.JuegoArnes.H;
import static com.aurebesh.teclado.JuegoArnes.R;
import static com.aurebesh.teclado.JuegoArnes.UNOS;
import static com.aurebesh.teclado.JuegoArnes.amanar;
import static com.aurebesh.teclado.JuegoArnes.hastaHumano;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * La economia del juego de cartas ({@link JuegoBanco}): 100 creditos de salida, apuestas de 5, 10, 25, 50 y 100 segun el
 * saldo, ganar da la apuesta y perder o abandonar la quita; las negativas se compran a 120 y las dobles a 175 (lo ya comprado
 * se conserva, sin reembolsos ni cobros); el mazo
 * lateral son diez cartas de la coleccion; el rescate devuelve el contador a 100 solo con menos de 5; la partida en
 * curso se guarda con su apuesta, y nada revienta con datos guardados estropeados.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
public class JuegoBancoTest {

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        JuegoBanco.borrarTodo(app);
    }

    private SharedPreferences prefs() {
        return app.getSharedPreferences(JuegoBanco.ARCHIVO, Context.MODE_PRIVATE);
    }

    /** Pone el saldo a mano, como si se hubiera ganado o perdido jugando. */
    private void saldo(int creditos) {
        prefs().edit().putInt("creditos", creditos).apply();
    }

    /** Una partida del banco llevada hasta el final: la gana el humano (20 contra un rival que se pasa) o la pierde (se pasa el). */
    private JuegoPartida acabar(JuegoPartida p, boolean ganaHumano) {
        while (!p.terminada()) {
            p.avanzar();   // reparte la ronda
            p = amanar(p, UNOS, UNOS, ganaHumano ? new int[] {10, 10} : new int[] {10, 6, 10},
                    ganaHumano ? new int[] {10, 6, 10} : new int[] {1, 1, 1});
            while (p.fase() != JuegoPartida.FASE_RONDA && !p.terminada()) {
                hastaHumano(p);
                if (p.esperaHumano()) p.terminarTurno();
            }
        }
        assertEquals(ganaHumano ? H : R, p.ganador());
        return p;
    }

    // ------------------------------------------------------------------ de fabrica

    @Test
    public void deFabricaCienCreditosYDiezPositivas() {
        assertEquals(100, JuegoBanco.creditos(app));
        assertArrayEquals(new int[] {5, 10, 25, 50, 100}, JuegoBanco.apuestasPermitidas(app));
        assertArrayEquals(new int[] {5, 10, 25, 50, 100}, JuegoBanco.apuestas());
        assertEquals("p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", JuegoCarta.codigoLista(JuegoBanco.coleccion(app)));
        assertEquals("p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", JuegoCarta.codigoLista(JuegoBanco.mazo(app)));
        assertTrue(JuegoBanco.compradas(app).isEmpty());
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertFalse(JuegoBanco.puedeRescatar(app));
        assertEquals(2, JuegoBanco.copias(app, JuegoCarta.positiva(1)));
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.positiva(6)));
        assertEquals(0, JuegoBanco.copias(app, JuegoCarta.doble(1)));
    }

    // ------------------------------------------------------------------ apuestas

    @Test
    public void lasApuestasPermitidasDependenDelSaldo() {
        int[][] casos = {{100, 5}, {250, 5}, {99, 4}, {50, 4}, {49, 3}, {25, 3}, {24, 2}, {10, 2}, {9, 1}, {5, 1}, {4, 0}, {0, 0}};
        int[] todas = {5, 10, 25, 50, 100};
        for (int[] caso : casos) {
            saldo(caso[0]);
            int[] permitidas = JuegoBanco.apuestasPermitidas(app);
            assertEquals("saldo " + caso[0], caso[1], permitidas.length);
            for (int i = 0; i < permitidas.length; i++) assertEquals(todas[i], permitidas[i]);
            for (int apuesta : todas) {
                assertEquals("saldo " + caso[0] + " apuesta " + apuesta, apuesta <= caso[0], JuegoBanco.puedeApostar(app, apuesta));
            }
        }
    }

    @Test
    public void apostarDescuentaYNoAdmiteOtraCantidad() {
        int[] raras = {0, -5, 1, 7, 20, 75, 200};
        for (int rara : raras) {
            assertFalse("apuesta " + rara, JuegoBanco.apostar(app, rara));
            assertNull(JuegoBanco.empezar(app, rara, new Random(1)));
        }
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));

        assertTrue(JuegoBanco.apostar(app, 25));
        assertEquals(75, JuegoBanco.creditos(app));
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));

        // con una apuesta en juego no se hace otra
        assertEquals(0, JuegoBanco.apuestasPermitidas(app).length);
        assertFalse(JuegoBanco.apostar(app, 5));
        assertNull(JuegoBanco.empezar(app, 5, new Random(1)));
        assertEquals(75, JuegoBanco.creditos(app));
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
    }

    @Test
    public void noSeApuestaMasDeLoQueSeTiene() {
        saldo(30);
        assertFalse(JuegoBanco.apostar(app, 50));
        assertFalse(JuegoBanco.apostar(app, 100));
        assertEquals(30, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.apostar(app, 25));
        assertEquals(5, JuegoBanco.creditos(app));
    }

    @Test
    public void cadaApuestaTieneSuRival() {
        assertEquals(JuegoRival.APRENDIZ, JuegoRival.nivelDeApuesta(5));
        assertEquals(JuegoRival.APRENDIZ, JuegoRival.nivelDeApuesta(10));
        assertEquals(JuegoRival.VETERANO, JuegoRival.nivelDeApuesta(25));
        assertEquals(JuegoRival.VETERANO, JuegoRival.nivelDeApuesta(50));
        assertEquals(JuegoRival.MAESTRO, JuegoRival.nivelDeApuesta(100));
        int[] apuestas = JuegoBanco.apuestas();
        for (int apuesta : apuestas) {
            JuegoBanco.borrarTodo(app);
            JuegoPartida p = JuegoBanco.empezar(app, apuesta, new Random(apuesta));
            assertNotNull(p);
            assertEquals(JuegoRival.nivelDeApuesta(apuesta), p.nivel());
            assertEquals(100 - apuesta, JuegoBanco.creditos(app));
        }
    }

    // ------------------------------------------------------------------ ganar, perder, abandonar

    @Test
    public void ganarDaLaApuesta() {
        JuegoPartida p = JuegoBanco.empezar(app, 25, new Random(4));
        assertEquals(75, JuegoBanco.creditos(app));
        p = acabar(p, true);
        assertEquals("gana lo apostado", 25, JuegoBanco.liquidar(app, p));
        assertEquals(125, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertEquals(5, JuegoBanco.apuestasPermitidas(app).length);

        // liquidar dos veces no paga dos veces
        assertEquals(0, JuegoBanco.liquidar(app, p));
        assertEquals(125, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.ganadas(app));
    }

    @Test
    public void perderQuitaLaApuesta() {
        JuegoPartida p = JuegoBanco.empezar(app, 50, new Random(4));
        p = acabar(p, false);
        assertEquals(-50, JuegoBanco.liquidar(app, p));
        assertEquals(50, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(1, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertEquals(0, JuegoBanco.liquidar(app, p));
        assertEquals(50, JuegoBanco.creditos(app));
    }

    @Test
    public void abandonarUnaPartidaEmpezadaLaPierde() {
        JuegoPartida p = JuegoBanco.empezar(app, 10, new Random(4));
        hastaHumano(p);
        assertEquals("sin terminar no hay nada que liquidar", 0, JuegoBanco.liquidar(app, p));
        assertEquals(90, JuegoBanco.creditos(app));
        assertEquals(10, JuegoBanco.apuestaEnCurso(app));

        p.abandonar();
        assertEquals(-10, JuegoBanco.liquidar(app, p));
        assertEquals(90, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
    }

    @Test
    public void cobrarYPerderSueltos() {
        assertEquals("sin apuesta no se cobra", 0, JuegoBanco.cobrar(app));
        assertEquals(0, JuegoBanco.perder(app));
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.ganadas(app) + JuegoBanco.perdidas(app));

        assertTrue(JuegoBanco.apostar(app, 100));
        assertEquals(0, JuegoBanco.creditos(app));
        assertEquals("la apuesta y otro tanto", 200, JuegoBanco.cobrar(app));
        assertEquals(200, JuegoBanco.creditos(app));

        assertTrue(JuegoBanco.apostar(app, 5));
        assertEquals(5, JuegoBanco.perder(app));
        assertEquals(195, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.ganadas(app));
        assertEquals(1, JuegoBanco.perdidas(app));
    }

    @Test
    public void elContadorTieneTope() {
        saldo(JuegoBanco.CREDITOS_MAX - 30);
        assertTrue(JuegoBanco.apostar(app, 100));
        JuegoBanco.cobrar(app);
        assertEquals(JuegoBanco.CREDITOS_MAX, JuegoBanco.creditos(app));
    }

    // ------------------------------------------------------------------ tienda

    @Test
    public void lasQueRestanCuestanCientoVeinteYLasDoblesCientoSetentaYCinco() {
        assertEquals(120, JuegoBanco.PRECIO_RESTA);
        assertEquals(175, JuegoBanco.PRECIO_DOBLE);
        assertEquals(120, JuegoBanco.precioMinimo());
        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) {
            assertEquals("resta " + v, 120, JuegoBanco.precio(JuegoCarta.negativa(v)));
            assertEquals("doble " + v, 175, JuegoBanco.precio(JuegoCarta.doble(v)));
            assertEquals("las que suman no se venden", 0, JuegoBanco.precio(JuegoCarta.positiva(v)));
        }
        assertEquals(0, JuegoBanco.precio(null));

        assertFalse("con 100 no llega", JuegoBanco.puedeComprar(app, JuegoCarta.negativa(3)));
        assertFalse(JuegoBanco.comprar(app, JuegoCarta.negativa(3)));
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(10, JuegoBanco.coleccion(app).size());

        saldo(119);
        assertFalse(JuegoBanco.comprar(app, JuegoCarta.negativa(1)));
        assertFalse(JuegoBanco.comprar(app, JuegoCarta.doble(1)));
        saldo(305);
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(3)));
        assertEquals(185, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(6)));
        assertEquals(10, JuegoBanco.creditos(app));
        assertFalse("sin saldo no compra", JuegoBanco.comprar(app, JuegoCarta.doble(2)));
        assertEquals(10, JuegoBanco.creditos(app));

        assertEquals("p1,p1,p2,p2,p3,p3,p4,p4,p5,p6,n3,d6", JuegoCarta.codigoLista(JuegoBanco.coleccion(app)));
        assertEquals("n3,d6", JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.negativa(3)));
        assertEquals("comprar no cambia el mazo lateral", "p1,p1,p2,p2,p3,p3,p4,p4,p5,p6", JuegoCarta.codigoLista(JuegoBanco.mazo(app)));
    }

    /** Con 130 creditos alcanza una que resta y no una doble; con 174 falta uno para la doble y con 175 justos se compra. */
    @Test
    public void conCientoTreintaAlcanzaUnaQueRestaYNoUnaDoble() {
        saldo(130);
        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) {
            assertTrue(JuegoBanco.puedeComprar(app, JuegoCarta.negativa(v)));
            assertFalse(JuegoBanco.puedeComprar(app, JuegoCarta.doble(v)));
        }
        assertFalse(JuegoBanco.comprar(app, JuegoCarta.doble(5)));
        assertEquals("una compra que no se puede no cobra nada", 130, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.compradas(app).isEmpty());
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(5)));
        assertEquals(10, JuegoBanco.creditos(app));

        saldo(174);
        assertFalse(JuegoBanco.puedeComprar(app, JuegoCarta.doble(1)));
        assertFalse(JuegoBanco.comprar(app, JuegoCarta.doble(1)));
        assertEquals(174, JuegoBanco.creditos(app));
        saldo(175);
        assertTrue(JuegoBanco.puedeComprar(app, JuegoCarta.doble(1)));
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(1)));
        assertEquals(0, JuegoBanco.creditos(app));
        assertEquals("n5,d1", JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
    }

    /** Las cartas compradas cuando todas costaban 120 se conservan tal cual: ni reembolso ni cobro de la diferencia. */
    @Test
    public void lasCartasYaCompradasSeConservanSinReembolsosNiCobros() {
        prefs().edit()
                .putInt("creditos", 37)
                .putString("compradas", "d4,n2,d4,d6")          // tres dobles compradas a 120 cada una
                .putString("mazo", "p1,p1,p2,p2,p3,p3,n2,d4,d4,d6")
                .putInt("ganadas", 9)
                .apply();
        assertEquals("el saldo no cambia por el precio nuevo", 37, JuegoBanco.creditos(app));
        assertEquals("d4,n2,d4,d6", JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
        assertEquals(2, JuegoBanco.copias(app, JuegoCarta.doble(4)));
        assertEquals(14, JuegoBanco.coleccion(app).size());
        assertEquals("y el mazo elegido sigue valiendo", "p1,p1,p2,p2,p3,p3,n2,d4,d4,d6", JuegoCarta.codigoLista(JuegoBanco.mazo(app)));
        JuegoPartida p = JuegoBanco.empezar(app, 25, new Random(4));
        assertNotNull(p);
        assertEquals(12, JuegoBanco.creditos(app));
        assertEquals("leer y jugar no toca lo guardado", "d4,n2,d4,d6", prefs().getString("compradas", null));
        assertEquals(9, JuegoBanco.ganadas(app));
    }

    @Test
    public void soloSeCompranNegativasYDoblesDeCualquierValorYRepetidas() {
        saldo(120 * 6 + 175 * 7);
        for (int v = 1; v <= 6; v++) {
            assertFalse("las positivas no se venden", JuegoBanco.comprar(app, JuegoCarta.positiva(v)));
            assertTrue(JuegoBanco.comprar(app, JuegoCarta.negativa(v)));
            assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(v)));
        }
        assertFalse(JuegoBanco.comprar(app, null));
        assertTrue("se pueden tener varias iguales", JuegoBanco.comprar(app, JuegoCarta.doble(2)));
        assertEquals(2, JuegoBanco.copias(app, JuegoCarta.doble(2)));
        assertEquals(0, JuegoBanco.creditos(app));
        assertEquals(23, JuegoBanco.coleccion(app).size());
    }

    // ------------------------------------------------------------------ mazo lateral

    @Test
    public void elMazoLateralSonDiezCartasDeLaColeccion() {
        saldo(120 + 175 * 2);
        JuegoBanco.comprar(app, JuegoCarta.negativa(2));
        JuegoBanco.comprar(app, JuegoCarta.doble(4));
        JuegoBanco.comprar(app, JuegoCarta.doble(4));

        List<JuegoCarta> bueno = JuegoCarta.leerLista("d4,p1,p2,p3,p4,p5,p6,n2,d4,p1");
        assertTrue(JuegoBanco.ponerMazo(app, bueno));
        assertEquals("se guarda ordenado", "p1,p1,p2,p3,p4,p5,p6,n2,d4,d4", JuegoCarta.codigoLista(JuegoBanco.mazo(app)));

        String[] malos = {
                "p1,p1,p2,p3,p4,p5,p6,n2,d4",            // nueve
                "p1,p1,p2,p3,p4,p5,p6,n2,d4,d4,p2",      // once
                "p1,p1,p2,p3,p4,p5,p6,n2,d4,d6",         // una que no tiene
                "p1,p1,p1,p3,p4,p5,p6,n2,d4,d4",         // tres +1 y solo tiene dos
                "p1,p1,p2,p3,p4,p5,p6,n2,n2,d4",         // dos -2 y solo compro una
                "p1,p2,p3,p4,p5,p6,p6,n2,d4,d4",         // dos +6 y de fabrica viene uno
                ""};
        for (String malo : malos) {
            assertFalse(malo, JuegoBanco.ponerMazo(app, JuegoCarta.leerLista(malo)));
            assertFalse(malo, JuegoBanco.mazoValido(JuegoCarta.leerLista(malo), JuegoBanco.coleccion(app)));
        }
        assertFalse(JuegoBanco.ponerMazo(app, null));
        List<JuegoCarta> conNull = new ArrayList<>(bueno);
        conNull.set(3, null);
        assertFalse(JuegoBanco.ponerMazo(app, conNull));
        assertEquals("un mazo rechazado no cambia el elegido", "p1,p1,p2,p3,p4,p5,p6,n2,d4,d4", JuegoCarta.codigoLista(JuegoBanco.mazo(app)));

        assertTrue("el de fabrica siempre vale", JuegoBanco.ponerMazo(app, JuegoCarta.deFabrica()));
        assertEquals(JuegoCarta.deFabrica(), JuegoBanco.mazo(app));
    }

    @Test
    public void laPartidaReparteLaManoDelMazoElegido() {
        saldo((120 + 175) * 5 + 5);
        for (int v = 1; v <= 5; v++) {
            JuegoBanco.comprar(app, JuegoCarta.doble(v));
            JuegoBanco.comprar(app, JuegoCarta.negativa(v));
        }
        assertTrue(JuegoBanco.ponerMazo(app, JuegoCarta.leerLista("d1,d2,d3,d4,d5,n1,n2,n3,n4,n5")));
        JuegoPartida p = JuegoBanco.empezar(app, 5, new Random(8));
        for (int i = 0; i < JuegoPartida.MANO; i++) assertTrue("ninguna positiva en el mazo", p.mano(H, i).seCompra());
        // cambiar el mazo a media partida no toca la mano repartida
        assertTrue(JuegoBanco.ponerMazo(app, JuegoCarta.deFabrica()));
        JuegoPartida q = JuegoBanco.partidaEnCurso(app);
        for (int i = 0; i < JuegoPartida.MANO; i++) assertEquals(p.mano(H, i), q.mano(H, i));
    }

    // ------------------------------------------------------------------ rescate

    @Test
    public void elRescateSoloActuaConMenosDeCinco() {
        assertFalse(JuegoBanco.rescate(app));
        assertEquals(100, JuegoBanco.creditos(app));
        int[] conSaldo = {5, 6, 50, 120, 4000};
        for (int s : conSaldo) {
            saldo(s);
            assertFalse("saldo " + s, JuegoBanco.puedeRescatar(app));
            assertFalse("saldo " + s, JuegoBanco.rescate(app));
            assertEquals(s, JuegoBanco.creditos(app));
        }
        for (int s = 0; s < 5; s++) {
            saldo(s);
            assertEquals(0, JuegoBanco.apuestasPermitidas(app).length);
            assertTrue("saldo " + s, JuegoBanco.puedeRescatar(app));
            assertTrue("saldo " + s, JuegoBanco.rescate(app));
            assertEquals("se reponen a 75, no a los 100 del principio", 75, JuegoBanco.creditos(app));
            assertEquals(75, JuegoBanco.CREDITOS_RESCATE);
            assertFalse("ya no hace falta", JuegoBanco.rescate(app));
        }
    }

    @Test
    public void elRescateNoTocaCartasNiEstadisticasNiActuaConUnaApuestaEnJuego() {
        saldo(275);
        JuegoBanco.comprar(app, JuegoCarta.doble(3));           // quedan 100
        JuegoPartida p = JuegoBanco.empezar(app, 100, new Random(2));
        assertEquals(0, JuegoBanco.creditos(app));
        assertFalse("tiene una partida en juego: puede jugar", JuegoBanco.puedeRescatar(app));
        assertFalse(JuegoBanco.rescate(app));
        assertEquals(0, JuegoBanco.creditos(app));

        p = acabar(p, false);
        JuegoBanco.liquidar(app, p);
        assertEquals(0, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.rescate(app));
        assertEquals(JuegoBanco.CREDITOS_RESCATE, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.perdidas(app));
        assertEquals(1, JuegoBanco.copias(app, JuegoCarta.doble(3)));
    }

    // ------------------------------------------------------------------ partida en curso

    @Test
    public void laPartidaEnCursoSeGuardaConSuApuesta() {
        JuegoPartida p = JuegoBanco.empezar(app, 50, new Random(6));
        assertNotNull(p);
        JuegoPartida q = JuegoBanco.partidaEnCurso(app);
        assertNotNull("guardada nada mas empezar", q);
        assertEquals(p.guardar(), q.guardar());
        assertEquals(50, JuegoBanco.apuestaEnCurso(app));

        // unos cuantos pasos, guardando; al volver esta donde se dejo y sigue igual
        for (int i = 0; i < 9 && !p.terminada(); i++) {
            if (p.esperaHumano()) p.ejecutar(JuegoArnes.referencia(p.situacion(H))); else p.avanzar();
            JuegoBanco.guardarPartida(app, p);
        }
        q = JuegoBanco.partidaEnCurso(app);
        assertEquals(p.guardar(), q.guardar());
        JuegoArnes.jugarEntera(p);
        JuegoArnes.jugarEntera(q);
        assertEquals(p.guardar(), q.guardar());

        // la partida terminada sigue guardada hasta que se liquida (por si la app se cierra justo ahi)
        JuegoBanco.guardarPartida(app, q);
        JuegoPartida r = JuegoBanco.partidaEnCurso(app);
        assertTrue(r.terminada());
        int cambio = JuegoBanco.liquidar(app, r);
        assertEquals(r.ganador() == H ? 50 : -50, cambio);
        assertEquals(100 + cambio, JuegoBanco.creditos(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
    }

    @Test
    public void sinApuestaNoSeGuardaPartida() {
        JuegoPartida suelta = JuegoPartida.nueva(JuegoRival.APRENDIZ, JuegoCarta.deFabrica(), new Random(1));
        JuegoBanco.guardarPartida(app, suelta);
        JuegoBanco.guardarPartida(app, null);
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertFalse(prefs().contains("partida"));
        assertEquals(100, JuegoBanco.creditos(app));
    }

    // ------------------------------------------------------------------ datos estropeados

    @Test
    public void conDatosDeOtroTipoVuelveALosDeFabrica() {
        prefs().edit()
                .putString("creditos", "muchos")
                .putInt("compradas", 7)
                .putBoolean("mazo", true)
                .putString("ganadas", "x")
                .putFloat("perdidas", 2.5f)
                .putString("apuesta", "25")
                .putInt("partida", 3)
                .apply();
        assertEquals(100, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.compradas(app).isEmpty());
        assertEquals(JuegoCarta.deFabrica(), JuegoBanco.coleccion(app));
        assertEquals(JuegoCarta.deFabrica(), JuegoBanco.mazo(app));
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertEquals(5, JuegoBanco.apuestasPermitidas(app).length);
        assertFalse(JuegoBanco.rescate(app));

        // y se puede seguir jugando encima: lo estropeado se pisa
        JuegoPartida p = JuegoBanco.empezar(app, 10, new Random(3));
        assertNotNull(p);
        assertEquals(90, JuegoBanco.creditos(app));
        assertNotNull(JuegoBanco.partidaEnCurso(app));
        p.abandonar();
        assertEquals(-10, JuegoBanco.liquidar(app, p));
        assertEquals(1, JuegoBanco.perdidas(app));
    }

    @Test
    public void conValoresImposiblesVuelveALosDeFabrica() {
        int[] saldosMalos = {-1, -500, JuegoBanco.CREDITOS_MAX + 1, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (int s : saldosMalos) {
            saldo(s);
            assertEquals("saldo " + s, 100, JuegoBanco.creditos(app));
        }
        prefs().edit().putInt("ganadas", -3).putInt("perdidas", -1).apply();
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.perdidas(app));

        String[] compradasMalas = {"n3,zz", "n3,,d2", "p3", "n3,p1", "n7", ",", "n3;d2"};
        for (String malas : compradasMalas) {
            prefs().edit().putString("compradas", malas).apply();
            assertTrue(malas, JuegoBanco.compradas(app).isEmpty());
            assertEquals(malas, 10, JuegoBanco.coleccion(app).size());
        }
    }

    @Test
    public void unMazoGuardadoQueYaNoValeVuelveAlDeFabrica() {
        saldo(120 + 175);
        JuegoBanco.comprar(app, JuegoCarta.negativa(2));
        JuegoBanco.comprar(app, JuegoCarta.doble(4));
        assertTrue(JuegoBanco.ponerMazo(app, JuegoCarta.leerLista("p1,p1,p2,p2,p3,p3,p4,p4,n2,d4")));

        prefs().edit().putString("compradas", "roto").apply();   // se pierden las compradas: el mazo usa cartas que ya no hay
        assertEquals(JuegoCarta.deFabrica(), JuegoBanco.mazo(app));

        String[] mazosMalos = {"p1,p1", "p1,p1,p2,p2,p3,p3,p4,p4,p5,x6", "d1,d1,d1,d1,d1,d1,d1,d1,d1,d1", "", "p1,p1,p2,p2,p3,p3,p4,p4,p5,p6,p6"};
        for (String malo : mazosMalos) {
            prefs().edit().putString("mazo", malo).apply();
            assertEquals(malo, JuegoCarta.deFabrica(), JuegoBanco.mazo(app));
            assertNotNull(JuegoPartida.nueva(JuegoRival.APRENDIZ, JuegoBanco.mazo(app), new Random(1)));
        }
    }

    @Test
    public void unaPartidaGuardadaIlegibleSeAnulaYDevuelveLaApuesta() {
        String[] rotas = {"esto no es una partida", "{}", "", null};
        for (String rota : rotas) {
            JuegoBanco.borrarTodo(app);
            assertNotNull(JuegoBanco.empezar(app, 25, new Random(1)));
            assertEquals(75, JuegoBanco.creditos(app));
            if (rota == null) prefs().edit().remove("partida").apply();
            else prefs().edit().putString("partida", rota).apply();
            assertNull(String.valueOf(rota), JuegoBanco.partidaEnCurso(app));
            assertEquals("devuelve la apuesta", 100, JuegoBanco.creditos(app));
            assertEquals(0, JuegoBanco.apuestaEnCurso(app));
            assertEquals(0, JuegoBanco.perdidas(app));
            assertNull(JuegoBanco.partidaEnCurso(app));
            assertEquals("solo la devuelve una vez", 100, JuegoBanco.creditos(app));
            assertEquals(5, JuegoBanco.apuestasPermitidas(app).length);
        }
    }

    @Test
    public void unaPartidaDeOtroNivelQueElDeLaApuestaTambienSeAnula() {
        assertNotNull(JuegoBanco.empezar(app, 5, new Random(1)));
        JuegoPartida maestro = JuegoPartida.nueva(JuegoRival.MAESTRO, JuegoCarta.deFabrica(), new Random(1));
        prefs().edit().putString("partida", maestro.guardar()).apply();
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertEquals(100, JuegoBanco.creditos(app));
    }

    @Test
    public void unaApuestaGuardadaQueNoExisteNoCuenta() {
        JuegoPartida suelta = JuegoPartida.nueva(JuegoRival.APRENDIZ, JuegoCarta.deFabrica(), new Random(1));
        int[] raras = {7, -25, 1000};
        for (int rara : raras) {
            JuegoBanco.borrarTodo(app);
            prefs().edit().putInt("apuesta", rara).putString("partida", suelta.guardar()).apply();
            assertEquals(0, JuegoBanco.apuestaEnCurso(app));
            assertNull(JuegoBanco.partidaEnCurso(app));
            assertEquals("no se devuelve una apuesta que no se pudo hacer", 100, JuegoBanco.creditos(app));
            assertEquals(0, JuegoBanco.liquidar(app, suelta));
            assertEquals(0, JuegoBanco.cobrar(app));
            assertFalse("los restos se limpian", prefs().contains("partida"));
            assertEquals(5, JuegoBanco.apuestasPermitidas(app).length);
        }
    }

    @Test
    public void borrarTodoVuelveAlPrincipio() {
        saldo(500);
        JuegoBanco.comprar(app, JuegoCarta.doble(1));
        JuegoBanco.empezar(app, 100, new Random(1));
        JuegoBanco.borrarTodo(app);
        assertEquals(100, JuegoBanco.creditos(app));
        assertEquals(10, JuegoBanco.coleccion(app).size());
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
    }

    // ------------------------------------------------------------------ tableros

    private static final int CLASICO = JuegoBanco.TABLERO_CLASICO, VINTAGE = JuegoBanco.TABLERO_VINTAGE, ZEN = JuegoBanco.TABLERO_ZEN;

    @Test
    public void deFabricaSoloSeTieneElTableroClasico() {
        assertEquals(CLASICO, JuegoBanco.tablero(app));
        assertTrue(JuegoBanco.tieneTablero(app, CLASICO));
        assertFalse(JuegoBanco.tieneTablero(app, VINTAGE));
        assertFalse(JuegoBanco.tieneTablero(app, ZEN));
        assertEquals(0, JuegoBanco.precioTablero(CLASICO));
        assertEquals("los precios que pidio el dueno", 400, JuegoBanco.precioTablero(VINTAGE));
        assertEquals(600, JuegoBanco.precioTablero(ZEN));
        for (int raro : new int[]{-1, 3, 31, 32, 33, 1000}) {
            assertEquals(0, JuegoBanco.precioTablero(raro));
            assertFalse("uno que no existe no se tiene", JuegoBanco.tieneTablero(app, raro));
            assertFalse(JuegoBanco.ponerTablero(app, raro));
        }
        assertEquals(CLASICO, JuegoBanco.tablero(app));
    }

    @Test
    public void unTableroSeCompraConSaldoJustoUnaVezYQuedaPuesto() {
        saldo(399);
        assertFalse(JuegoBanco.puedeComprarTablero(app, VINTAGE));
        assertFalse("sin saldo no se compra", JuegoBanco.comprarTablero(app, VINTAGE));
        assertEquals(399, JuegoBanco.creditos(app));
        assertFalse(JuegoBanco.tieneTablero(app, VINTAGE));
        assertEquals(CLASICO, JuegoBanco.tablero(app));

        saldo(400);
        assertTrue(JuegoBanco.puedeComprarTablero(app, VINTAGE));
        assertTrue(JuegoBanco.comprarTablero(app, VINTAGE));
        assertEquals("con el saldo justo queda en cero", 0, JuegoBanco.creditos(app));
        assertTrue(JuegoBanco.tieneTablero(app, VINTAGE));
        assertEquals("comprarlo lo deja puesto", VINTAGE, JuegoBanco.tablero(app));

        saldo(5000);
        assertFalse("no se compra dos veces", JuegoBanco.comprarTablero(app, VINTAGE));
        assertFalse("el clasico no se vende", JuegoBanco.comprarTablero(app, CLASICO));
        for (int raro : new int[]{-1, 3, 33}) assertFalse("ni uno que no existe", JuegoBanco.comprarTablero(app, raro));
        assertEquals(5000, JuegoBanco.creditos(app));

        assertTrue(JuegoBanco.comprarTablero(app, ZEN));
        assertEquals(4400, JuegoBanco.creditos(app));
        assertEquals(ZEN, JuegoBanco.tablero(app));
        assertTrue("el otro se sigue teniendo", JuegoBanco.tieneTablero(app, VINTAGE));
    }

    @Test
    public void seEligeCualquieraDeLosTablerosQueSeTienen() {
        assertFalse("uno que no se tiene no se puede poner", JuegoBanco.ponerTablero(app, ZEN));
        assertEquals(CLASICO, JuegoBanco.tablero(app));
        assertFalse(prefs().contains("tablero"));
        saldo(1000);
        assertTrue(JuegoBanco.comprarTablero(app, ZEN));
        assertTrue(JuegoBanco.ponerTablero(app, CLASICO));
        assertEquals(CLASICO, JuegoBanco.tablero(app));
        assertFalse(JuegoBanco.ponerTablero(app, VINTAGE));
        assertEquals("y no cambia el que estaba", CLASICO, JuegoBanco.tablero(app));
        assertTrue(JuegoBanco.ponerTablero(app, ZEN));
        assertEquals(ZEN, JuegoBanco.tablero(app));
    }

    @Test
    public void losTablerosEstropeadosSeLeenComoDeFabrica() {
        prefs().edit().putString("tableros", "seis").putString("tablero", "zen").commit();
        assertEquals(CLASICO, JuegoBanco.tablero(app));
        assertFalse(JuegoBanco.tieneTablero(app, VINTAGE));
        saldo(400);
        assertTrue("y se puede seguir comprando", JuegoBanco.comprarTablero(app, VINTAGE));
        assertEquals(VINTAGE, JuegoBanco.tablero(app));
        for (int raro : new int[]{-1, 7, 8, 64, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            JuegoBanco.borrarTodo(app);
            prefs().edit().putInt("tableros", raro).putInt("tablero", ZEN).commit();
            assertFalse(String.valueOf(raro), JuegoBanco.tieneTablero(app, VINTAGE));
            assertFalse(JuegoBanco.tieneTablero(app, ZEN));
            assertTrue(JuegoBanco.tieneTablero(app, CLASICO));
            assertEquals(CLASICO, JuegoBanco.tablero(app));
        }
        // El elegido guardado no existe, o no se tiene
        for (int raro : new int[]{-1, 3, 99}) {
            prefs().edit().putInt("tableros", 6).putInt("tablero", raro).commit();
            assertEquals(CLASICO, JuegoBanco.tablero(app));
        }
        prefs().edit().putInt("tableros", 2).putInt("tablero", ZEN).commit();
        assertEquals(CLASICO, JuegoBanco.tablero(app));
        prefs().edit().putInt("tablero", VINTAGE).commit();
        assertEquals(VINTAGE, JuegoBanco.tablero(app));
    }

    @Test
    public void comprarUnTableroNoTocaCartasNiMazoNiPartida() {
        saldo(1000);
        assertTrue(JuegoBanco.comprar(app, JuegoCarta.doble(4)));
        assertNotNull(JuegoBanco.empezar(app, 25, new Random(1)));
        String compradas = JuegoCarta.codigoLista(JuegoBanco.compradas(app)), mazo = JuegoCarta.codigoLista(JuegoBanco.mazo(app));
        String partida = JuegoBanco.partidaEnCurso(app).guardar();
        assertTrue(JuegoBanco.comprarTablero(app, ZEN));
        assertEquals(1000 - 175 - 25 - 600, JuegoBanco.creditos(app));
        assertEquals(compradas, JuegoCarta.codigoLista(JuegoBanco.compradas(app)));
        assertEquals(mazo, JuegoCarta.codigoLista(JuegoBanco.mazo(app)));
        assertEquals(partida, JuegoBanco.partidaEnCurso(app).guardar());
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
        JuegoBanco.borrarTodo(app);
        assertFalse("borrarTodo tambien se lleva los tableros", JuegoBanco.tieneTablero(app, ZEN));
        assertEquals(CLASICO, JuegoBanco.tablero(app));
    }
}
