package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * El juego de punta a punta tocando la interfaz, con el azar fijo: apostar en el vestibulo, jugar partidas enteras
 * en la mesa (cartas de mano, eleccion de signo, terminar turno, plantarse, carteles de ronda y de partida), cobrar
 * o perder y ver los creditos guardados; abandonar con su confirmacion; recuperar una partida a medias tras recrear
 * la actividad o tras cerrar la app; la mesa que se detiene al salir de su pagina, y el vestibulo sin creditos.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFlujoTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;

    private Application app;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        JuegoPantalla.azarFijo = new Random(3);
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    private static MainActivity abrir() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        JuegoVistaArnes.disponer(a);
        return a;
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    private static JuegoCifra ficha(JuegoPantalla juego, int cantidad) {
        for (JuegoCifra f : juego.fichas) if (((Integer) f.getTag()) == cantidad) return f;
        throw new AssertionError("no hay ficha de " + cantidad);
    }

    /**
     * En la mesa no hay linea de estado ni texto que narre la partida: fuera del cartel y de la eleccion de signo,
     * lo unico escrito son los rotulos de la barra y los botones. Lo demas son los dos paneles con su contador.
     */
    private void sinNarracion(JuegoMesa mesa) {
        java.util.Set<String> permitidos = new java.util.HashSet<>(java.util.Arrays.asList(
                app.getString(R.string.juego_ronda), app.getString(R.string.juego_apuesta), app.getString(R.string.juego_abandonar),
                app.getString(R.string.juego_plantarse), app.getString(R.string.juego_terminar)));
        for (View v : JuegoVistaArnes.todas(mesa)) {
            if (!(v instanceof TextView) || !JuegoVistaArnes.visible(v)) continue;
            if (dentroDe(v, mesa.cartel) || dentroDe(v, mesa.signo)) continue;
            String texto = ((TextView) v).getText().toString();
            assertTrue("texto de sobra en la mesa: " + texto, texto.isEmpty() || permitidos.contains(texto));
        }
        assertEquals("un contador por jugador", mesa.partida().total(H), mesa.panel[H].total());
        assertEquals(mesa.partida().total(RIVAL), mesa.panel[RIVAL].total());
    }

    private static boolean dentroDe(View v, View grupo) {
        for (android.view.ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p == grupo) return true;
        return v == grupo;
    }

    /** Juega la partida de la mesa hasta el final tocando la interfaz como el jugador de referencia. Devuelve los toques dados. */
    private static int jugarEntera(JuegoMesa mesa) {
        JuegoPartida p = mesa.partida();
        int toques = 0;
        JuegoVistaArnes.hastaJugador(mesa);
        while (!p.terminada()) {
            if (++toques > 400) throw new AssertionError("la partida no acaba");
            if (mesa.cartelVisible()) {
                assertEquals(View.INVISIBLE, mesa.terminar.getVisibility());
                mesa.cartelBoton.performClick();
            } else {
                assertTrue(p.esperaHumano());
                assertTrue("con el turno, terminar esta encendido", mesa.terminar.isEnabled());
                assertEquals("y plantarse, salvo que sea perder la ronda (mas de 20, o por debajo del oponente)",
                        p.total(H) <= JuegoPartida.OBJETIVO && !p.plantarsePierde(), mesa.plantar.isEnabled());
                assertTrue("y el anillo del turno esta en el panel del jugador", mesa.panel[H].activo() && !mesa.panel[RIVAL].activo());
                JuegoPartida.Jugada j = JuegoArnes.referencia(p.situacion(H));
                if (j.tipo == JuegoPartida.Jugada.CARTA) {
                    int antes = p.enMesa(H);
                    mesa.cartas[j.indice].performClick();
                    if (p.mano(H, j.indice).eligeSigno()) {
                        assertTrue("una doble pregunta el signo", mesa.eligiendoSigno());
                        assertEquals(antes, p.enMesa(H));
                        (j.positivo ? mesa.signoMas : mesa.signoMenos).performClick();
                    }
                    assertFalse(mesa.eligiendoSigno());
                    assertTrue("la carta ha llegado a la mesa", p.enMesa(H) == antes + 1 || p.fase() != JuegoPartida.FASE_DECIDIR || p.ronda() > 0);
                    assertTrue(p.usada(H, j.indice));
                    assertTrue(mesa.cartas[j.indice].gastada());
                } else if (j.tipo == JuegoPartida.Jugada.TERMINAR) {
                    mesa.terminar.performClick();
                } else {
                    mesa.plantar.performClick();
                }
            }
            JuegoVistaArnes.hastaJugador(mesa);
        }
        return toques;
    }

    // ------------------------------------------------------------------ partida entera

    @Test
    public void partidasEnterasTocandoLaInterfazGanandoYPerdiendo() {
        boolean ganada = false, perdida = false;
        int saldo = 100, ganadas = 0, perdidas = 0;
        int[] apuestas = {25, 10, 5, 50, 10, 25, 5, 10};
        for (int n = 0; n < apuestas.length && !(ganada && perdida && n >= 3); n++) {
            JuegoPantalla.azarFijo = new Random(40 + n);
            int apuesta = apuestas[n];
            if (apuesta > saldo) apuesta = 5;
            MainActivity a = abrir();
            JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
            assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(String.valueOf(saldo), juego.saldo.getText().toString());
            assertNotNull("sin partida a medias, se puede apostar", juego.jugar);
            assertNull(juego.continuar);

            // Apostar: la ficha elegida, el rival que toca y lo que se juega
            JuegoCifra ficha = ficha(juego, apuesta);
            assertEquals("la ficha lleva su cantidad", String.valueOf(apuesta), ficha.getText().toString());
            assertTrue(ficha.isEnabled());
            ficha.performClick();
            assertTrue(ficha.isSelected());
            int nivel = JuegoRival.nivelDeApuesta(apuesta);
            assertTrue(juego.lineaRival.getText().toString().contains(JuegoRival.nombre(app)));
            assertTrue(juego.lineaRival.getText().toString().contains(JuegoPantalla.nivel(app, nivel)));
            assertTrue(juego.lineaPremio.getText().toString().contains("+" + apuesta));
            juego.jugar.performClick();
            JuegoVistaArnes.disponer(a);
            assertEquals(JuegoPantalla.MESA, juego.pantalla());
            assertEquals("la apuesta sale del saldo al empezar", saldo - apuesta, JuegoBanco.creditos(app));
            assertEquals(apuesta, JuegoBanco.apuestaEnCurso(app));
            JuegoMesa mesa = juego.mesa;
            assertEquals(nivel, mesa.partida().nivel());

            int toques = jugarEntera(mesa);
            assertTrue(toques > 3);
            JuegoPartida p = mesa.partida();
            assertTrue(p.terminada());
            assertEquals("el rival nunca hace una jugada ilegal", 0, p.jugadasIlegales());
            boolean gana = p.ganador() == H;
            assertEquals(3, p.rondasGanadas(p.ganador()));
            saldo += gana ? apuesta : -apuesta;
            if (gana) { ganadas++; ganada = true; } else { perdidas++; perdida = true; }

            // Cartel de fin de partida, con lo ganado o perdido, y el banco ya liquidado
            assertTrue(mesa.cartelVisible());
            assertEquals(app.getString(gana ? R.string.juego_fin_ganada : R.string.juego_fin_perdida), mesa.cartelTitulo.getText().toString());
            assertEquals(View.VISIBLE, mesa.cartelCreditos.getVisibility());
            String cambio = app.getString(gana ? R.string.juego_cambio_mas : R.string.juego_cambio_menos, apuesta);
            assertTrue(mesa.cartelCreditos.getText().toString(), mesa.cartelCreditos.getText().toString().startsWith(cambio));
            assertTrue(mesa.cartelCreditos.getText().toString().endsWith(app.getString(R.string.juego_saldo, saldo)));
            assertEquals(app.getString(R.string.juego_continuar), mesa.cartelBoton.getText().toString());
            assertEquals(View.INVISIBLE, mesa.abandonar.getVisibility());
            assertEquals(saldo, JuegoBanco.creditos(app));
            assertEquals(0, JuegoBanco.apuestaEnCurso(app));
            assertNull(JuegoBanco.partidaEnCurso(app));
            assertEquals(ganadas, JuegoBanco.ganadas(app));
            assertEquals(perdidas, JuegoBanco.perdidas(app));

            // Continuar: de vuelta al vestibulo con el saldo nuevo
            mesa.cartelBoton.performClick();
            JuegoVistaArnes.idle();
            assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(String.valueOf(saldo), juego.saldo.getText().toString());
            assertEquals(String.valueOf(ganadas), juego.cifraGanadas.getText().toString());
            assertEquals(String.valueOf(perdidas), juego.cifraPerdidas.getText().toString());
            assertEquals(app.getString(R.string.juego_ganadas, ganadas), ((View) juego.cifraGanadas.getParent()).getContentDescription().toString());
            assertEquals(app.getString(R.string.juego_perdidas, perdidas), ((View) juego.cifraPerdidas.getParent()).getContentDescription().toString());
        }
        assertTrue("alguna partida ganada", ganada);
        assertTrue("alguna partida perdida", perdida);
        // Los creditos quedan guardados: otra apertura de la app los lee
        MainActivity otra = abrir();
        assertEquals(String.valueOf(saldo), JuegoVistaArnes.alJuego(otra).saldo.getText().toString());
    }

    // ------------------------------------------------------------------ la mesa por dentro

    /** Mano +3, -2, ±4, +5; el jugador roba 7, 4, 6 y el rival 9, 8. */
    private JuegoMesa mesaPreparada(MainActivity a) {
        JuegoVistaArnes.prepararPartida(app, 25, "p3,n2,d4,p5", "p1,p2,n2,p4", new int[]{7, 4, 6, 9, 2}, new int[]{9, 8, 5, 10});
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertNotNull("con una partida guardada, el vestibulo ofrece continuarla", juego.continuar);
        assertNull(juego.jugar);
        assertTrue(juego.fichas.isEmpty());
        juego.continuar.performClick();
        JuegoVistaArnes.disponer(a);
        assertEquals(JuegoPantalla.MESA, juego.pantalla());
        JuegoVistaArnes.hastaJugador(juego.mesa);
        return juego.mesa;
    }

    @Test
    public void elTurnoDelRivalSeVePasoAPasoYElTableroLoCuenta() {
        MainActivity a = abrir();
        JuegoMesa mesa = mesaPreparada(a);
        JuegoPartida p = mesa.partida();
        assertEquals(7, p.total(H));
        sinNarracion(mesa);
        assertEquals("el contador del jugador ensena su total", 7, mesa.panel[H].total());
        assertTrue("lo que ya no se escribe, se sigue anunciando", mesa.anunciado.contains("7"));
        assertEquals("25", mesa.cifraApuesta.getText().toString());
        assertEquals(app.getString(R.string.juego_titulo_apuesta, 25), ((View) mesa.cifraApuesta.getParent()).getContentDescription().toString());
        assertEquals("1", mesa.cifraRonda.getText().toString());
        assertEquals(app.getString(R.string.juego_titulo_ronda, 1), ((View) mesa.cifraRonda.getParent()).getContentDescription().toString());

        mesa.terminar.performClick();
        assertFalse("el turno pasa al rival: los botones se apagan", mesa.terminar.isEnabled() || mesa.plantar.isEnabled());
        assertTrue("y el anillo del turno pasa a su panel", mesa.panel[RIVAL].activo() && !mesa.panel[H].activo());
        assertEquals("nada pasa de golpe: el rival aun no ha robado", 0, p.enMesa(RIVAL));
        assertTrue(mesa.cartas[0].apagada());
        // Fuera de turno, tocar una carta no juega nada y lo explica
        mesa.cartas[0].performClick();
        assertFalse(p.usada(H, 0));
        assertEquals(app.getString(R.string.juego_espera_turno), mesa.anunciado);
        sinNarracion(mesa);

        JuegoVistaArnes.pasar(JuegoMesa.PAUSA_ROBO + 50);
        assertEquals("primero roba", 1, p.enMesa(RIVAL));
        assertEquals(9, p.total(RIVAL));
        assertEquals(JuegoPartida.FASE_DECIDIR, p.fase());
        assertEquals(RIVAL, p.turno());
        assertTrue(mesa.anunciado, mesa.anunciado.toLowerCase(java.util.Locale.ROOT).contains(JuegoRival.nombre(app).toLowerCase(java.util.Locale.ROOT)));
        assertEquals("su carta llega y su contador cambia", 9, mesa.panel[RIVAL].total());
        sinNarracion(mesa);
        JuegoVistaArnes.pasar(JuegoMesa.PAUSA_RIVAL + 50);
        assertEquals("despues decide", JuegoPartida.FASE_ROBAR, p.fase());
        assertEquals(H, p.turno());
        JuegoVistaArnes.pasar(JuegoMesa.PAUSA_ROBO + 50);
        assertTrue(p.esperaHumano());
        assertEquals(11, p.total(H));
        assertTrue(mesa.terminar.isEnabled());

        // Lo que oye un lector de pantalla de cada panel y de las cartas (siempre con numeros normales)
        String mio = mesa.panel[H].getContentDescription().toString();
        String suyo = mesa.panel[RIVAL].getContentDescription().toString();
        assertTrue(mio, mio.contains(app.getString(R.string.juego_tu) + ": 11"));
        assertTrue(suyo, suyo.contains(JuegoRival.nombre(app) + ": 9"));
        assertTrue(mio, mio.contains("7, 4"));
        assertTrue(suyo, suyo.contains(app.getString(R.string.juego_a11y_mano_rival, 4)));
        assertEquals("Suma 3", mesa.cartas[0].getContentDescription().toString());
        assertEquals("Resta 2", mesa.cartas[1].getContentDescription().toString());
        assertEquals("Doble 4: suma o resta", mesa.cartas[2].getContentDescription().toString());
        assertEquals(app.getString(R.string.juego_a11y_resta, 2), mesa.cartas[1].getContentDescription().toString());
        float dp = a.getResources().getDisplayMetrics().density;
        for (JuegoCartaView v : mesa.cartas) {
            assertTrue("cartas de mano de 48 dp o mas", v.getWidth() >= Math.round(48 * dp) && v.getHeight() >= Math.round(48 * dp));
        }
        assertTrue(mesa.terminar.getHeight() >= Math.round(48 * dp) && mesa.plantar.getHeight() >= Math.round(48 * dp));
    }

    @Test
    public void laCartaDobleEligeSignoYSoloSeJuegaUnaCartaPorTurno() {
        MainActivity a = abrir();
        JuegoMesa mesa = mesaPreparada(a);
        JuegoPartida p = mesa.partida();
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertEquals(11, p.total(H));

        mesa.cartas[2].performClick();                   // ±4
        assertTrue(mesa.eligiendoSigno());
        assertEquals(View.VISIBLE, mesa.signo.getVisibility());
        assertTrue(mesa.cartas[2].elegida());
        assertEquals("la opcion de sumar es la carta azul +4", JuegoCarta.positiva(4), mesa.signoMasCarta.carta());
        assertEquals("y la de restar, la roja −4", JuegoCarta.negativa(4), mesa.signoMenosCarta.carta());
        assertTrue(mesa.signoMasTexto.getText().toString().contains("15"));
        assertTrue(mesa.signoMenosTexto.getText().toString().contains("7"));
        assertEquals(app.getString(R.string.juego_signo_mas_a11y, 4, 15), mesa.signoMas.getContentDescription().toString());
        assertEquals(app.getString(R.string.juego_signo_menos_a11y, 4, 7), mesa.signoMenos.getContentDescription().toString());
        assertEquals("elegir no juega nada todavia", 2, p.enMesa(H));
        // Atras cierra la eleccion, no la mesa
        a.onBackPressed();
        assertFalse(mesa.eligiendoSigno());
        assertEquals(View.GONE, mesa.signo.getVisibility());
        assertEquals(JuegoPantalla.MESA, JuegoVistaArnes.paginador(a).juego().pantalla());
        assertFalse(mesa.cartas[2].elegida());

        mesa.cartas[2].performClick();
        mesa.signoMenos.performClick();
        assertEquals(7, p.total(H));
        assertEquals(-4, p.valorMesa(H, 2));
        assertTrue(mesa.cartas[2].gastada());
        assertFalse(mesa.eligiendoSigno());
        // Una por turno: otra carta ya no entra y se explica
        mesa.cartas[0].performClick();
        assertFalse(p.usada(H, 0));
        assertEquals(app.getString(R.string.juego_una_por_turno), mesa.anunciado);
        sinNarracion(mesa);
        assertTrue(mesa.cartas[0].apagada());
        assertTrue("pero se puede terminar el turno", mesa.terminar.isEnabled());
    }

    @Test
    public void finDeRondaEnsenaElCartelYEsperaAlJugador() {
        MainActivity a = abrir();
        JuegoMesa mesa = mesaPreparada(a);
        JuegoPartida p = mesa.partida();
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertEquals(17, p.total(H));
        assertTrue("el rival se ha plantado con 17", p.plantado(RIVAL));
        assertEquals("plantado: una marca breve en su panel, no una frase", app.getString(R.string.juego_marca_plantado), mesa.panel[RIVAL].marca());
        assertEquals(JuegoTablero.PLANTADO, mesa.panel[RIVAL].marcaTipo());
        assertEquals("", mesa.panel[H].marca());
        mesa.cartas[0].performClick();                   // +3: 20 justos
        JuegoVistaArnes.hastaJugador(mesa);
        assertTrue(mesa.cartelVisible());
        assertEquals(app.getString(R.string.juego_ronda_ganada), mesa.cartelTitulo.getText().toString());
        assertEquals(app.getString(R.string.juego_motivo_total_tu, 20, 17), mesa.cartelDetalle.getText().toString());
        assertEquals(app.getString(R.string.juego_rondas_marcador, 1, JuegoRival.nombre(app), 0), mesa.cartelRondas.getText().toString());
        assertEquals(View.GONE, mesa.cartelCreditos.getVisibility());
        assertEquals(app.getString(R.string.juego_siguiente_ronda), mesa.cartelBoton.getText().toString());
        assertEquals("los controles ceden su sitio al cartel", View.INVISIBLE, mesa.cartas[1].getVisibility());
        assertEquals("quien gana la ronda lo lleva escrito, no solo con color", app.getString(R.string.juego_marca_gana_tu), mesa.panel[H].marca());
        assertEquals(JuegoTablero.GANA, mesa.panel[H].marcaTipo());
        assertEquals("y quien la pierde, tambien", JuegoTablero.PIERDE, mesa.panel[RIVAL].marcaTipo());
        assertEquals(app.getString(R.string.juego_marca_pierde), mesa.panel[RIVAL].marca());
        assertTrue("y el panel del ganador queda marcado", mesa.panel[H].ganador() && !mesa.panel[RIVAL].ganador());
        assertEquals("las mesas siguen como acabaron", 4, p.enMesa(H));
        JuegoVistaArnes.pasar(5000);
        assertEquals("y la ronda siguiente no empieza sola", JuegoPartida.FASE_RONDA, p.fase());
        assertEquals(1, p.ronda());

        mesa.cartelBoton.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        assertFalse(mesa.cartelVisible());
        assertEquals(2, p.ronda());
        assertEquals(View.VISIBLE, mesa.cartas[1].getVisibility());
        assertTrue("la carta jugada sigue gastada en la ronda siguiente", mesa.cartas[0].gastada());
        assertEquals("2", mesa.cifraRonda.getText().toString());
        assertEquals(app.getString(R.string.juego_titulo_ronda, 2), ((View) mesa.cifraRonda.getParent()).getContentDescription().toString());
    }

    // ------------------------------------------------------------------ abandonar

    @Test
    public void abandonarPideConfirmacionYPierdeLaApuesta() {
        MainActivity a = abrir();
        JuegoMesa mesa = mesaPreparada(a);
        JuegoPantalla juego = JuegoVistaArnes.paginador(a).juego();
        assertEquals(75, JuegoBanco.creditos(app));
        mesa.abandonar.performClick();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        assertTrue(d.isShowing());
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        JuegoVistaArnes.idle();
        assertEquals("seguir jugando: no ha pasado nada", JuegoPantalla.MESA, juego.pantalla());
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
        assertEquals(0, JuegoBanco.perdidas(app));

        // Volver al vestibulo no abandona: la partida queda a medias y desde alli tambien se puede dejar
        a.onBackPressed();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
        assertNotNull(juego.continuar);
        assertNotNull(juego.abandonar);
        juego.abandonar.performClick();
        d = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(d.isShowing());
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        JuegoVistaArnes.idle();
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertEquals("la apuesta se pierde", 75, JuegoBanco.creditos(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertNull(JuegoBanco.partidaEnCurso(app));
        assertEquals(1, JuegoBanco.perdidas(app));
        assertEquals(app.getString(R.string.juego_abandonada, 25), ShadowToast.getTextOfLatestToast());
        assertNotNull("y se puede volver a apostar", juego.jugar);
        assertEquals("75", juego.saldo.getText().toString());
    }

    // ------------------------------------------------------------------ guardar y recuperar

    @Test
    public void unaPartidaAMediasSeRecuperaTrasRecrearLaActividad() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        JuegoVistaArnes.disponer(a);
        JuegoMesa mesa = mesaPreparada(a);
        mesa.terminar.performClick();
        JuegoVistaArnes.hastaJugador(mesa);
        mesa.cartas[2].performClick();
        mesa.signoMas.performClick();                    // 11 + 4 = 15
        String antes = mesa.partida().guardar();
        assertEquals(15, mesa.partida().total(H));

        // Giro: la mesa vuelve a abrirse sola, con la misma partida
        Bundle estado = new Bundle();
        c.saveInstanceState(estado);
        c.pause().stop().destroy();
        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup(estado).get();
        JuegoVistaArnes.disponer(b);
        JuegoPaginador pg = JuegoVistaArnes.paginador(b);
        assertEquals(JuegoPaginador.JUEGO, pg.pagina());
        assertEquals(JuegoPantalla.MESA, pg.juego().pantalla());
        JuegoMesa otra = pg.juego().mesa;
        assertEquals("exactamente la misma partida", antes, otra.partida().guardar());
        assertEquals(15, otra.partida().total(H));
        assertTrue(otra.cartas[2].gastada());
        assertTrue(otra.partida().esperaHumano());
        assertTrue(otra.cartas[0].apagada());
        otra.plantar.performClick();
        JuegoVistaArnes.hastaJugador(otra);
        assertTrue("y sigue jugandose", otra.partida().plantado(H) || otra.cartelVisible());
        String despues = otra.partida().guardar();

        // App cerrada del todo (sin estado guardado): arranca en la principal y el vestibulo ofrece continuar
        MainActivity d = abrir();
        JuegoPaginador pg2 = JuegoVistaArnes.paginador(d);
        assertEquals(JuegoPaginador.PRINCIPAL, pg2.pagina());
        JuegoPantalla juego = JuegoVistaArnes.alJuego(d);
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertNotNull(juego.continuar);
        assertTrue("la partida en curso dice contra que nivel es", JuegoVistaArnes.hayTexto(juego, JuegoPantalla.nivel(app, JuegoRival.VETERANO)));
        juego.continuar.performClick();
        assertEquals(despues, juego.mesa.partida().guardar());
        assertEquals(25, JuegoBanco.apuestaEnCurso(app));
    }

    @Test
    public void laMesaSeDetieneAlSalirDeSuPaginaYSigueAlVolver() {
        MainActivity a = abrir();
        JuegoMesa mesa = mesaPreparada(a);
        JuegoPartida p = mesa.partida();
        JuegoPaginador pg = JuegoVistaArnes.paginador(a);
        mesa.terminar.performClick();                    // le toca robar al rival
        pg.irA(JuegoPaginador.PRINCIPAL, false);
        JuegoVistaArnes.pasar(6000);
        assertEquals("fuera de la pagina del juego la partida no corre", 0, p.enMesa(RIVAL));
        assertEquals("y esta guardada tal cual", p.guardar(), JuegoBanco.partidaEnCurso(app).guardar());
        pg.irA(JuegoPaginador.JUEGO, false);
        assertSame(mesa, pg.juego().mesa);
        JuegoVistaArnes.hastaJugador(mesa);
        assertTrue(p.enMesa(RIVAL) > 0);
        assertTrue(p.esperaHumano());
    }

    private static void assertSame(Object esperado, Object real) {
        org.junit.Assert.assertSame(esperado, real);
    }

    // ------------------------------------------------------------------ apuestas y falta de creditos

    @Test
    public void lasApuestasQueNoAlcanzanEstanApagadas() {
        creditos(30);
        Prefs.ui(app).edit().putInt(JuegoPantalla.UI_APUESTA, 100).apply();   // la ultima apuesta ya no alcanza
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertEquals(5, juego.fichas.size());
        assertTrue(ficha(juego, 5).isEnabled());
        assertTrue(ficha(juego, 10).isEnabled());
        assertTrue(ficha(juego, 25).isEnabled());
        assertFalse(ficha(juego, 50).isEnabled());
        assertFalse(ficha(juego, 100).isEnabled());
        assertEquals(app.getString(R.string.juego_apuesta_no_alcanza, 100), ficha(juego, 100).getContentDescription().toString());
        assertTrue("queda elegida la mayor que si alcanza", ficha(juego, 25).isSelected());
        ficha(juego, 100).performClick();
        assertFalse("una ficha apagada no se elige", ficha(juego, 100).isSelected());
        assertFalse(juego.empezar(100));
        assertEquals(30, JuegoBanco.creditos(app));
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        // Cada ficha con su rival
        int[] apuestas = JuegoBanco.apuestas();
        for (int i = 0; i < 3; i++) {
            ficha(juego, apuestas[i]).performClick();
            assertTrue(juego.lineaRival.getText().toString().contains(JuegoPantalla.nivel(app, JuegoRival.nivelDeApuesta(apuestas[i]))));
            assertTrue(juego.lineaRival.getText().toString().contains(JuegoRival.nombre(app)));
        }
    }

    @Test
    public void sinCreditosSeReponenSolosYElVestibuloLoDiceUnaVez() {
        assertEquals(75, JuegoBanco.CREDITOS_RESCATE);
        creditos(4);
        MainActivity a = abrir();
        JuegoPantalla juego = JuegoVistaArnes.alJuego(a);
        assertEquals("sin creditos para la apuesta minima, se reponen solos", JuegoBanco.CREDITOS_RESCATE, JuegoBanco.creditos(app));
        assertEquals("75", juego.saldo.getText().toString());
        assertNotNull("y se puede jugar", juego.jugar);
        assertFalse(juego.fichas.isEmpty());
        assertNotNull("el vestibulo lo dice", juego.rescatado);
        assertTrue(JuegoVistaArnes.visible(juego.rescatado));
        assertEquals(app.getString(R.string.juego_rescate_auto, 75), juego.rescatado.getText().toString());
        // Una sola vez: al volver al vestibulo ya no lo repite, y el saldo sigue igual
        juego.filaReglas.performClick();
        assertEquals(JuegoPantalla.REGLAS, juego.pantalla());
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertNull(juego.rescatado);
        assertEquals(75, JuegoBanco.creditos(app));
        // Con 5 justos aun se puede apostar: no se repone nada
        creditos(5);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertEquals(5, JuegoBanco.creditos(app));
        assertNull(juego.rescatado);
        assertNotNull(juego.jugar);
        assertTrue(ficha(juego, 5).isSelected());
        // Con 0, tambien se reponen
        creditos(0);
        juego.mostrar(JuegoPantalla.VESTIBULO);
        assertEquals(75, JuegoBanco.creditos(app));
        assertNotNull(juego.rescatado);
        assertNotNull("y se puede volver a apostar", juego.jugar);
    }
}
