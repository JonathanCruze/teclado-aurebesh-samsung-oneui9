package com.aurebesh.teclado;

import android.app.AlertDialog;
import android.app.Application;
import android.os.Bundle;
import android.view.View;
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
 * Partidas enteras tocando la interfaz, con cortes en cualquier momento: girar el telefono (la actividad se recrea
 * con su estado), cerrar la app y volver a abrirla, Atras en mitad del turno del rival, salir a la pagina de ajustes
 * y volver, toques dobles en todos los botones y toques donde no toca. En cada paso lo que se ve coincide con el
 * motor y las cuentas cuadran: mientras se juega, saldo mas apuesta es lo que habia; al acabar, se gana o se pierde
 * la apuesta una sola vez. Ninguna partida se queda colgada.
 *
 * <p>Los toques dobles de la mesa son de dedo ({@link JuegoVistaArnes#tocarDosVeces}): dos toques en el mismo punto
 * de la ventana, con la pantalla dispuesta entre uno y otro. El segundo cae en lo que haya entonces en ese punto,
 * que tras el primero puede ser la hoja de signo, el cartel o los botones que vuelven: no hace ninguna jugada.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rMX-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoCortesTest {

    private static final int H = JuegoPartida.HUMANO, RIVAL = JuegoPartida.RIVAL;
    private static final int SALDO = 500;
    /** Lo que tarda en bajar el dedo por segunda vez en un toque doble, en ms, desde que subio la primera. */
    private static final long DOBLE_MS = 120;

    private Application app;
    private ActivityController<MainActivity> ctl;
    private MainActivity act;

    @Before
    public void setUp() {
        app = (Application) RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().clear().apply();
        Prefs.ui(app).edit().clear().apply();
        JuegoBanco.borrarTodo(app);
        ShadowAlertDialog.reset();
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        JuegoPantalla.azarFijo = null;
    }

    private void creditos(int n) {
        app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putInt("creditos", n).apply();
    }

    private void abrir(Bundle estado) {
        ctl = estado == null ? Robolectric.buildActivity(MainActivity.class).setup() : Robolectric.buildActivity(MainActivity.class).setup(estado);
        act = ctl.get();
        JuegoVistaArnes.disponer(act);
    }

    /** Giro: la actividad se guarda, se destruye y se vuelve a crear con su estado. */
    private void girar() {
        Bundle estado = new Bundle();
        ctl.saveInstanceState(estado);
        ctl.pause().stop().destroy();
        abrir(estado);
    }

    /** La app se cierra del todo y se abre de nuevo (sin estado guardado). */
    private void cerrarYAbrir() {
        ctl.pause().stop().destroy();
        abrir(null);
    }

    private JuegoPantalla juego() {
        return JuegoVistaArnes.paginador(act).juego();
    }

    private static JuegoCifra ficha(JuegoPantalla juego, int cantidad) {
        for (JuegoCifra f : juego.fichas) if (((Integer) f.getTag()) == cantidad) return f;
        throw new AssertionError("no hay ficha de " + cantidad);
    }

    /** Lo que se ve en la mesa coincide con el motor. */
    private void coherente(JuegoMesa mesa, String donde) {
        JuegoPartida p = mesa.partida();
        boolean fin = p.terminada();
        boolean cartel = mesa.cartelVisible();
        if (fin) assertTrue(donde + ": partida acabada sin cartel", cartel);
        if (cartel) {
            assertTrue(donde + ": cartel con la ronda en marcha", fin || p.fase() == JuegoPartida.FASE_RONDA);
            int g = fin ? p.ganador() : p.ganadorRonda();
            int titulo = fin ? (g == H ? R.string.juego_fin_ganada : R.string.juego_fin_perdida)
                    : g == H ? R.string.juego_ronda_ganada : g == RIVAL ? R.string.juego_ronda_perdida : R.string.juego_ronda_empate;
            assertEquals(donde + ": el cartel dice quien gana", app.getString(titulo), mesa.cartelTitulo.getText().toString());
            assertEquals(donde + ": y las rondas que lleva cada uno",
                    app.getString(R.string.juego_rondas_marcador, p.rondasGanadas(H), JuegoRival.nombre(app), p.rondasGanadas(RIVAL)), mesa.cartelRondas.getText().toString());
            assertEquals(donde + ": el panel del ganador, marcado", g == H, mesa.panel[H].ganador());
            assertEquals(g == RIVAL, mesa.panel[RIVAL].ganador());
            assertEquals(donde + ": los creditos solo al acabar la partida", fin ? View.VISIBLE : View.GONE, mesa.cartelCreditos.getVisibility());
            if (fin) {
                String cambio = app.getString(g == H ? R.string.juego_cambio_mas : R.string.juego_cambio_menos, apuestaEnMesa);
                assertTrue(donde + ": " + mesa.cartelCreditos.getText(), mesa.cartelCreditos.getText().toString().startsWith(cambio));
            }
        }
        boolean humano = p.esperaHumano();
        assertEquals(donde + ": Terminar encendido solo con el turno", humano, mesa.terminar.isEnabled());
        // Con mas de 20 plantarse seria perder la ronda, que es lo que entonces dice el boton grande: "Plantarse" se apaga
        boolean pasado = humano && p.total(H) > JuegoPartida.OBJETIVO;
        // Y por debajo de lo que el oponente ya tiene en la mesa, plantarse seria darle la ronda: tambien apagado
        assertEquals(donde + ": Plantarse encendido solo con el turno, con 20 o menos y sin ir por debajo del oponente",
                humano && !pasado && !p.plantarsePierde(), mesa.plantar.isEnabled());
        assertEquals(donde + ": el boton grande dice lo que hace", app.getString(pasado ? R.string.juego_rendir : R.string.juego_terminar), mesa.terminar.getText().toString());
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            assertEquals(donde + ": carta " + i + " gastada", p.usada(H, i), mesa.cartas[i].gastada());
            assertEquals(donde + ": carta " + i + " apagada", !p.usada(H, i) && !p.puedeJugarCarta(i), mesa.cartas[i].apagada());
            assertEquals(donde + ": la carta de la mano", p.mano(H, i), mesa.cartas[i].carta());
        }
        assertEquals(donde + ": ronda", String.valueOf(Math.max(1, p.ronda())), mesa.cifraRonda.getText().toString());
        assertEquals(donde + ": apuesta", String.valueOf(apuestaEnMesa), mesa.cifraApuesta.getText().toString());
        for (int j = 0; j < 2; j++) {
            assertEquals(donde + ": contador de " + j, p.total(j), mesa.panel[j].total());
            if (!cartel) {
                boolean suTurno = p.fase() != JuegoPartida.FASE_RONDA && p.turno() == j;
                assertEquals(donde + ": anillo del turno de " + j, suTurno, mesa.panel[j].activo());
                // Pedida la ronda siguiente y aun sin repartir, los paneles siguen contando la que acabo: quien la gano lleva su marca
                boolean ganoLaAnterior = p.fase() == JuegoPartida.FASE_RONDA && p.ronda() > 0 && p.ganadorRonda() == j;
                if (p.plantado(j) || p.total(j) >= JuegoPartida.OBJETIVO || ganoLaAnterior) {
                    assertFalse(donde + ": plantado, 20 o pasado llevan su marca escrita", mesa.panel[j].marca().isEmpty());
                } else {
                    assertEquals(donde + ": sin marca", "", mesa.panel[j].marca());
                }
            }
        }
        if (!cartel && !mesa.eligiendoSigno()) {
            assertEquals(donde + ": la mano a la vista", View.VISIBLE, mesa.cartas[0].getVisibility());
            assertEquals(View.VISIBLE, mesa.terminar.getVisibility());
        }
    }

    private int apuestaEnMesa;

    /** Mientras la partida no ha acabado: el saldo mas la apuesta en juego es lo que habia, y la partida guardada es la de la mesa. */
    private void cuentasEnJuego(JuegoMesa mesa, int saldo, int apuesta, String donde) {
        assertEquals(donde + ": saldo durante la partida", saldo - apuesta, JuegoBanco.creditos(app));
        assertEquals(donde + ": apuesta en juego", apuesta, JuegoBanco.apuestaEnCurso(app));
        JuegoPartida guardada = JuegoBanco.partidaEnCurso(app);
        assertNotNull(donde + ": la partida esta guardada", guardada);
        assertEquals(donde + ": y es la de la mesa", mesa.partida().guardar(), guardada.guardar());
    }

    @Test
    public void partidasEnterasConCortesToquesDoblesYGirosCuadranSiempre() {
        int ganadas = 0, perdidas = 0, giros = 0, cierres = 0, atras = 0, salidas = 0, dobles = 0, carteles = 0, hojas = 0;
        int[] apuestas = JuegoBanco.apuestas();
        for (int semilla = 0; semilla < 48; semilla++) {
            JuegoBanco.borrarTodo(app);
            Prefs.ui(app).edit().clear().apply();
            creditos(SALDO);
            if (semilla % 2 == 1) {
                // En la mitad de las partidas el jugador lleva cartas dobles (con las de fabrica, todas suman, la hoja de signo no saldria nunca)
                app.getSharedPreferences(JuegoBanco.ARCHIVO, 0).edit().putString("compradas", "d1,d2,d3,d4,d5,d6").apply();
                assertTrue(JuegoBanco.ponerMazo(app, JuegoCarta.leerLista("d1,d2,d3,d4,d5,d6,p1,p2,p3,p4")));
            }
            JuegoPantalla.azarFijo = new Random(900 + semilla);
            Random azar = new Random(5000 + semilla);
            int apuesta = apuestas[semilla % apuestas.length];
            apuestaEnMesa = apuesta;
            String s = "semilla " + semilla;
            abrir(null);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(act);
            ficha(juego, apuesta).performClick();
            View jugar = juego.jugar;
            jugar.performClick();
            jugar.performClick();                        // toque doble en Jugar: una sola apuesta
            JuegoVistaArnes.disponer(act);
            assertEquals(s, JuegoPantalla.MESA, juego.pantalla());
            assertEquals(s + ": una sola apuesta", SALDO - apuesta, JuegoBanco.creditos(app));
            JuegoMesa mesa = juego.mesa;
            int pasos = 0;
            while (true) {
                if (++pasos > 900) throw new AssertionError(s + ": la partida no acaba");
                JuegoPartida p = mesa.partida();
                if (p.terminada()) break;
                String donde = s + " paso " + pasos;
                cuentasEnJuego(mesa, SALDO, apuesta, donde);
                coherente(mesa, donde);
                int corte = azar.nextInt(100);
                if (corte < 7) {                          // giro en cualquier momento (tambien con una animacion o un cartel)
                    String antes = p.guardar();
                    girar();
                    giros++;
                    juego = juego();
                    assertNotNull(donde + ": tras el giro sigue en el juego", juego);
                    assertEquals(donde + ": y en la mesa", JuegoPantalla.MESA, juego.pantalla());
                    mesa = juego.mesa;
                    assertEquals(donde + ": con la misma partida", antes, mesa.partida().guardar());
                    coherente(mesa, donde + " (tras el giro)");
                    continue;
                }
                if (corte < 10) {                         // la app se cierra y se vuelve a abrir
                    String antes = p.guardar();
                    cerrarYAbrir();
                    cierres++;
                    assertEquals(JuegoPaginador.PRINCIPAL, JuegoVistaArnes.paginador(act).pagina());
                    juego = JuegoVistaArnes.alJuego(act);
                    assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
                    assertNotNull(donde + ": el vestibulo ofrece continuar", juego.continuar);
                    assertNull(juego.jugar);
                    assertEquals(String.valueOf(SALDO - apuesta), juego.saldo.getText().toString());
                    juego.continuar.performClick();
                    juego.continuar.performClick();
                    JuegoVistaArnes.disponer(act);
                    mesa = juego.mesa;
                    assertEquals(donde + ": misma partida tras cerrar", antes, mesa.partida().guardar());
                    coherente(mesa, donde + " (tras cerrar)");
                    continue;
                }
                if (corte < 14) {                         // Atras: al vestibulo sin abandonar, y de vuelta
                    String antes = p.guardar();
                    if (mesa.eligiendoSigno()) act.onBackPressed();
                    act.onBackPressed();
                    atras++;
                    JuegoVistaArnes.pasar(3000);
                    assertEquals(donde, JuegoPantalla.VESTIBULO, juego.pantalla());
                    assertEquals(donde + ": en el vestibulo la partida no corre", antes, JuegoBanco.partidaEnCurso(app).guardar());
                    assertEquals(apuesta, JuegoBanco.apuestaEnCurso(app));
                    juego.continuar.performClick();
                    JuegoVistaArnes.disponer(act);
                    mesa = juego.mesa;
                    assertEquals(antes, mesa.partida().guardar());
                    continue;
                }
                if (corte < 18) {                         // a la pagina de ajustes y de vuelta
                    String antes = p.guardar();
                    JuegoPaginador pg = JuegoVistaArnes.paginador(act);
                    pg.irA(JuegoPaginador.PRINCIPAL, false);
                    salidas++;
                    JuegoVistaArnes.pasar(3000);
                    assertEquals(donde + ": fuera de su pagina la partida no corre", antes, mesa.partida().guardar());
                    pg.irA(JuegoPaginador.JUEGO, false);
                    JuegoVistaArnes.idle();
                    assertTrue(juego.mesa == mesa);
                    continue;
                }
                if (mesa.cartelVisible()) {
                    mesa.plantar.performClick();          // bajo el cartel no se juega
                    mesa.cartas[0].performClick();
                    assertEquals(donde + ": con el cartel no se juega", p.guardar(), JuegoBanco.partidaEnCurso(app).guardar());
                    int ronda = p.ronda();
                    JuegoVistaArnes.disponer(act);
                    JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);       // el cartel ya lleva un rato a la vista: su boton atiende
                    // Toque doble de dedo en «Siguiente ronda»: el primero quita el cartel; el segundo cae en la mano o los botones, aun apagados
                    JuegoVistaArnes.tocarDosVeces(act, mesa.cartelBoton, 0.5f, 0.5f, DOBLE_MS);
                    dobles++;
                    assertFalse(donde + ": el boton del cartel pide la ronda siguiente", mesa.cartelVisible());
                    assertEquals(donde + ": que aun no se ha repartido", ronda, p.ronda());
                    JuegoVistaArnes.hastaJugador(mesa);
                    assertTrue(donde + ": una sola ronda mas", p.terminada() || p.ronda() == ronda + 1);
                    continue;
                }
                if (!p.esperaHumano()) {
                    // Turno del rival o robo pendiente: tocar no hace nada
                    String antes = p.guardar();
                    mesa.terminar.performClick();
                    mesa.plantar.performClick();
                    mesa.cartas[azar.nextInt(4)].performClick();
                    assertEquals(donde + ": fuera de turno no se juega", antes, p.guardar());
                    assertFalse(mesa.eligiendoSigno());
                    JuegoVistaArnes.pasar(120);
                    continue;
                }
                JuegoPartida.Jugada j = JuegoArnes.referencia(p.situacion(H));
                JuegoVistaArnes.disponer(act);
                JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);           // si la hoja de signo acaba de quitarse, la mano y los botones ya atienden
                if (j.tipo == JuegoPartida.Jugada.CARTA) {
                    int enMesa = p.enMesa(H), ronda = p.ronda();
                    // Toque doble de dedo sobre la carta, a distintas alturas: el segundo cae en lo que haya ahora en ese punto
                    JuegoVistaArnes.tocarDosVeces(act, mesa.cartas[j.indice], 0.5f, 0.3f + 0.2f * azar.nextInt(3), DOBLE_MS);
                    JuegoVistaArnes.disponer(act);
                    if (p.mano(H, j.indice).eligeSigno()) {
                        hojas++;
                        assertTrue(donde + ": una doble pregunta el signo, y el segundo toque no contesta por el jugador", mesa.eligiendoSigno());
                        assertFalse(donde + ": la doble no se ha jugado sola", p.usada(H, j.indice));
                        assertEquals(enMesa, p.enMesa(H));
                        if (azar.nextInt(3) == 0) {       // giro con la hoja del signo abierta: no se ha jugado nada
                            String antes = p.guardar();
                            girar();
                            giros++;
                            juego = juego();
                            mesa = juego.mesa;
                            assertEquals(antes, mesa.partida().guardar());
                            coherente(mesa, donde + " (giro con el signo abierto)");
                            continue;
                        }
                        View opcion = j.positivo ? mesa.signoMas : mesa.signoMenos;
                        JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);   // la hoja ya lleva un rato a la vista: sus opciones atienden
                        // Toque doble de dedo en la opcion: una sola carta, y el segundo no llega a los botones que vuelven debajo
                        JuegoVistaArnes.tocarDosVeces(act, opcion, 0.5f, 0.3f + 0.3f * azar.nextInt(3), DOBLE_MS);
                        JuegoVistaArnes.disponer(act);
                        assertEquals(donde + ": con el signo elegido", j.positivo ? p.mano(H, j.indice).valor : -p.mano(H, j.indice).valor, p.valorMesa(H, enMesa));
                        dobles++;
                    }
                    dobles++;
                    assertTrue(donde + ": la carta se ha gastado", p.usada(H, j.indice));
                    assertTrue(donde + ": una sola carta", p.ronda() != ronda || p.terminada() || p.enMesa(H) == enMesa + 1);
                    if (p.terminada() || p.fase() == JuegoPartida.FASE_RONDA) {
                        // La carta acabo la ronda (20 justos, mesa llena): el cartel sale bajo el dedo y el segundo toque no lo cierra
                        assertTrue(donde + ": el cartel sigue a la vista tras el toque doble", mesa.cartelVisible() && juego.pantalla() == JuegoPantalla.MESA && p.ronda() == ronda);
                        carteles++;
                    } else {
                        // Si no, la carta jugada no trae consigo ni plantarse ni terminar el turno: eso lo decide el jugador (salvo con 20 justos, que planta el motor)
                        assertTrue(donde + ": tras la carta sigue el turno del jugador, o se planto solo con 20", p.esperaHumano() || p.total(H) == JuegoPartida.OBJETIVO);
                    }
                    // Otra carta en el mismo turno no entra
                    if (p.esperaHumano()) {
                        String antes = p.guardar();
                        for (int i = 0; i < 4; i++) mesa.cartas[i].performClick();
                        assertFalse(mesa.eligiendoSigno());
                        assertEquals(donde + ": una carta por turno", antes, p.guardar());
                    }
                } else {
                    View boton = j.tipo == JuegoPartida.Jugada.TERMINAR ? mesa.terminar : mesa.plantar;
                    int enMesaRival = p.enMesa(RIVAL), ronda = p.ronda();
                    String antes = p.guardar();
                    // Toque doble de dedo en el boton: un solo turno; y si la jugada acaba la ronda, el cartel sale bajo el dedo
                    JuegoVistaArnes.tocarDosVeces(act, boton, 0.5f, 0.5f, DOBLE_MS);
                    JuegoVistaArnes.disponer(act);
                    dobles++;
                    assertFalse(donde + ": el boton ha hecho su jugada", antes.equals(p.guardar()));
                    assertEquals(donde + ": el rival no ha jugado de golpe", enMesaRival, p.terminada() || p.fase() == JuegoPartida.FASE_RONDA ? enMesaRival : p.enMesa(RIVAL));
                    if (p.terminada() || p.fase() == JuegoPartida.FASE_RONDA) {
                        assertTrue(donde + ": el cartel sigue a la vista tras el toque doble: el segundo toque no lo cierra", mesa.cartelVisible());
                        assertEquals(donde + ": ni se lleva al vestibulo", JuegoPantalla.MESA, juego.pantalla());
                        assertEquals(donde + ": ni pide la ronda siguiente", ronda, p.ronda());
                        carteles++;
                    }
                }
                if (azar.nextInt(4) == 0) continue;       // sin dejar pasar el tiempo: el corte siguiente cae en plena animacion
                JuegoVistaArnes.pasar(150);
            }

            // Fin: cartel, cuentas hechas una sola vez
            JuegoPartida p = mesa.partida();
            assertTrue(s, mesa.cartelVisible());
            coherente(mesa, s + " fin");
            boolean gana = p.ganador() == H;
            if (gana) ganadas++; else perdidas++;
            int esperado = SALDO + (gana ? apuesta : -apuesta);
            assertEquals(s + ": saldo final", esperado, JuegoBanco.creditos(app));
            assertEquals(0, JuegoBanco.apuestaEnCurso(app));
            assertNull(JuegoBanco.partidaEnCurso(app));
            assertEquals(s, gana ? 1 : 0, JuegoBanco.ganadas(app));
            assertEquals(s, gana ? 0 : 1, JuegoBanco.perdidas(app));
            assertEquals(0, p.jugadasIlegales());
            // Con el cartel final a la vista: giro, cierre y toque doble no cambian las cuentas
            girar();
            juego = juego();
            assertEquals(s + ": tras girar con la partida acabada, sigue el resultado", JuegoPantalla.MESA, juego.pantalla());
            assertTrue(s, juego.mesa.cartelVisible());
            assertEquals(s, app.getString(gana ? R.string.juego_fin_ganada : R.string.juego_fin_perdida), juego.mesa.cartelTitulo.getText().toString());
            assertEquals(s + ": sin tocar las cuentas", esperado, JuegoBanco.creditos(app));
            JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
            juego.mesa.cartelBoton.performClick();
            JuegoVistaArnes.disponer(act);
            assertEquals(s + ": y de ahi, al vestibulo", JuegoPantalla.VESTIBULO, juego.pantalla());
            assertEquals(String.valueOf(esperado), juego.saldo.getText().toString());
            assertNotNull(juego.jugar);
            assertEquals(esperado, JuegoBanco.creditos(app));
            assertEquals(gana ? 1 : 0, JuegoBanco.ganadas(app));
            assertEquals(gana ? 0 : 1, JuegoBanco.perdidas(app));
            ctl.pause().stop().destroy();
        }
        System.out.println("CORTES ganadas=" + ganadas + " perdidas=" + perdidas + " giros=" + giros + " cierres=" + cierres
                + " atras=" + atras + " salidas=" + salidas + " dobles=" + dobles + " cartelesBajoElDedo=" + carteles + " hojasDeSigno=" + hojas);
        assertTrue("hay de todo", ganadas > 5 && perdidas > 5 && giros > 20 && cierres > 5 && atras > 5 && salidas > 5);
        assertTrue("y toques dobles de dedo que hacen salir el cartel (" + carteles + ") y la hoja de signo (" + hojas + ") bajo el dedo", dobles > 300 && carteles > 20 && hojas > 5);
    }

    // ------------------------------------------------------------------ abandonar

    @Test
    public void abandonarDosVecesPierdeUnaSolaVez() {
        creditos(200);
        JuegoPantalla.azarFijo = new Random(11);
        abrir(null);
        JuegoPantalla juego = JuegoVistaArnes.alJuego(act);
        ficha(juego, 50).performClick();
        juego.jugar.performClick();
        JuegoVistaArnes.disponer(act);
        JuegoMesa mesa = juego.mesa;
        JuegoVistaArnes.hastaJugador(mesa);
        // Dos toques en Abandonar: dos dialogos; confirmar los dos pierde una sola vez
        mesa.abandonar.performClick();
        AlertDialog uno = ShadowAlertDialog.getLatestAlertDialog();
        mesa.abandonar.performClick();
        AlertDialog dos = ShadowAlertDialog.getLatestAlertDialog();
        dos.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        JuegoVistaArnes.idle();
        if (uno != dos && uno.isShowing()) uno.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        JuegoVistaArnes.idle();
        assertEquals(150, JuegoBanco.creditos(app));
        assertEquals(1, JuegoBanco.perdidas(app));
        assertEquals(0, JuegoBanco.ganadas(app));
        assertEquals(0, JuegoBanco.apuestaEnCurso(app));
        assertEquals(JuegoPantalla.VESTIBULO, juego.pantalla());
        assertNotNull(juego.jugar);
    }

    /**
     * El dialogo de abandonar no detiene la mesa: si el rival acaba la partida mientras esta abierto, confirmar
     * despues no cambia las cuentas (ya estan hechas), no anuncia un abandono que no ha ocurrido y deja a la vista
     * el resultado.
     */
    @Test
    public void confirmarElAbandonoConLaPartidaYaAcabadaNoCambiaNadaNiMiente() {
        int vistos = 0, ganadas = 0;
        for (int semilla = 0; semilla < 80 && (vistos < 4 || ganadas == 0); semilla++) {
            JuegoBanco.borrarTodo(app);
            Prefs.ui(app).edit().clear().apply();
            creditos(200);
            JuegoPantalla.azarFijo = new Random(300 + semilla);
            abrir(null);
            JuegoPantalla juego = JuegoVistaArnes.alJuego(act);
            ficha(juego, 25).performClick();
            juego.jugar.performClick();
            JuegoVistaArnes.disponer(act);
            JuegoMesa mesa = juego.mesa;
            JuegoPartida p = mesa.partida();
            for (int pasos = 0; pasos < 400 && !p.terminada(); pasos++) {
                JuegoVistaArnes.hastaJugador(mesa);
                if (p.terminada()) break;
                if (mesa.cartelVisible()) {
                    mesa.cartelBoton.performClick();
                    continue;
                }
                JuegoPartida.Jugada j = JuegoArnes.referencia(p.situacion(H));
                if (j.tipo == JuegoPartida.Jugada.CARTA) {
                    mesa.cartas[j.indice].performClick();
                    if (mesa.eligiendoSigno()) (j.positivo ? mesa.signoMas : mesa.signoMenos).performClick();
                    continue;
                }
                boolean decisiva = j.tipo == JuegoPartida.Jugada.PLANTARSE && (p.rondasGanadas(H) == 2 || p.rondasGanadas(RIVAL) == 2);
                (j.tipo == JuegoPartida.Jugada.TERMINAR ? mesa.terminar : mesa.plantar).performClick();
                if (!decisiva || p.terminada()) continue;
                // Plantado en la ronda que puede decidir la partida, y enseguida "Abandonar": el rival sigue jugando debajo
                mesa.abandonar.performClick();
                AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
                assertTrue(d.isShowing());
                JuegoVistaArnes.hastaJugador(mesa);
                if (!p.terminada()) {
                    d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
                    JuegoVistaArnes.idle();
                    continue;
                }
                vistos++;
                boolean gana = p.ganador() == H;
                if (gana) ganadas++;
                assertEquals(200 + (gana ? 25 : -25), JuegoBanco.creditos(app));
                ShadowToast.reset();
                d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                JuegoVistaArnes.idle();
                assertEquals("las cuentas no cambian", 200 + (gana ? 25 : -25), JuegoBanco.creditos(app));
                assertEquals(gana ? 1 : 0, JuegoBanco.ganadas(app));
                assertEquals(gana ? 0 : 1, JuegoBanco.perdidas(app));
                assertNull("no se anuncia un abandono que no ha ocurrido", ShadowToast.getLatestToast());
                assertEquals("y el resultado sigue a la vista", JuegoPantalla.MESA, juego.pantalla());
                assertTrue(juego.mesa.cartelVisible());
                assertEquals(app.getString(gana ? R.string.juego_fin_ganada : R.string.juego_fin_perdida), juego.mesa.cartelTitulo.getText().toString());
            }
            ctl.pause().stop().destroy();
        }
        assertTrue("se ha dado el caso, y alguna vez ganando", vistos >= 1 && ganadas >= 1);
    }

    /**
     * Si la app muere justo al acabar una partida, queda guardada ya acabada y con la apuesta sin liquidar. Se entre
     * por donde se entre (continuar, abandonar desde el vestibulo, abrir la mesa tras un giro), se paga o se pierde
     * lo que toca una sola vez.
     */
    @Test
    public void unaPartidaGuardadaYaAcabadaSeLiquidaUnaSolaVez() {
        String[] caminos = {"continuar", "abandonar", "giro"};
        for (String camino : caminos) {
            boolean ganada = false, perdida = false;
            for (int semilla = 0; semilla < 40 && !(ganada && perdida); semilla++) {
                JuegoBanco.borrarTodo(app);
                creditos(200);
                JuegoPartida p = JuegoBanco.empezar(app, 50, new Random(70 + semilla));
                assertTrue(JuegoArnes.jugarEntera(p) > 0);
                JuegoBanco.guardarPartida(app, p);       // acabada y guardada, sin pasar por el banco
                boolean gana = p.ganador() == H;
                if (gana) ganada = true; else perdida = true;
                int esperado = 200 + (gana ? 50 : -50);
                String s = camino + " semilla " + semilla;
                assertEquals(150, JuegoBanco.creditos(app));
                abrir(null);
                JuegoPantalla juego = JuegoVistaArnes.alJuego(act);
                ShadowToast.reset();
                if (camino.equals("continuar")) {
                    assertNotNull(s, juego.continuar);
                    juego.continuar.performClick();
                    JuegoVistaArnes.disponer(act);
                    assertEquals(JuegoPantalla.MESA, juego.pantalla());
                    assertTrue(s + ": la mesa ensena el resultado", juego.mesa.cartelVisible());
                    assertEquals(app.getString(gana ? R.string.juego_fin_ganada : R.string.juego_fin_perdida), juego.mesa.cartelTitulo.getText().toString());
                    assertEquals(s, esperado, JuegoBanco.creditos(app));
                    JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);       // el cartel ya lleva un rato a la vista
                    // Toque doble de dedo en «Continuar»: al vestibulo, y el segundo toque no hace nada alli
                    JuegoVistaArnes.tocarDosVeces(act, juego.mesa.cartelBoton, 0.5f, 0.5f, DOBLE_MS);
                    JuegoVistaArnes.idle();
                } else if (camino.equals("abandonar")) {
                    assertNotNull(s, juego.abandonar);
                    juego.abandonar.performClick();
                    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                    JuegoVistaArnes.idle();
                    assertNull(s + ": no se anuncia como abandonada una partida que ya habia acabado", ShadowToast.getLatestToast());
                } else {
                    juego.mostrar(JuegoPantalla.MESA);
                    JuegoVistaArnes.disponer(act);
                    assertTrue(juego.mesa.cartelVisible());
                    girar();
                    juego = juego();
                    assertEquals(s + ": tras girar sigue el resultado", JuegoPantalla.MESA, juego.pantalla());
                    assertTrue(s, juego.mesa.cartelVisible());
                    JuegoVistaArnes.pasar(JuegoMesa.GUARDA_MS);
                    juego.mesa.cartelBoton.performClick();
                    JuegoVistaArnes.disponer(act);
                }
                assertEquals(s, JuegoPantalla.VESTIBULO, juego.pantalla());
                assertEquals(s + ": saldo", esperado, JuegoBanco.creditos(app));
                assertEquals(s, gana ? 1 : 0, JuegoBanco.ganadas(app));
                assertEquals(s, gana ? 0 : 1, JuegoBanco.perdidas(app));
                assertEquals(0, JuegoBanco.apuestaEnCurso(app));
                assertNull(JuegoBanco.partidaEnCurso(app));
                assertNotNull(s + ": se puede volver a apostar", juego.jugar);
                assertEquals(String.valueOf(esperado), juego.saldo.getText().toString());
                ctl.pause().stop().destroy();
            }
            assertTrue(camino + ": una ganada y una perdida", ganada && perdida);
        }
    }
}
