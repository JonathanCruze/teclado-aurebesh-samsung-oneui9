package com.aurebesh.teclado;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Utiles de las pruebas del juego de cartas (no es una clase de pruebas): partidas con las manos y los robos amanados, el
 * jugador de referencia con el que se mide la dificultad del rival y un par de atajos para mover la partida.
 *
 * <p>Para amanar una partida no hace falta ningun gancho en el motor: se guarda, se cambia en el JSON el orden de
 * los mazos y las manos, y se recupera. {@link JuegoPartida#recuperar} sigue comprobando que el resultado es una
 * partida posible (40 cartas por mazo, cuatro de cada valor).
 */
final class JuegoArnes {
    private JuegoArnes() {}

    static final int H = JuegoPartida.HUMANO;
    static final int R = JuegoPartida.RIVAL;

    /** Una mano que no estorba: cuatro +1 (no clava 20 ni acerca a 19 desde los totales de las pruebas). */
    static final String UNOS = "p1,p1,p1,p1";

    /**
     * Partida con la ronda 1 recien repartida (sin robar todavia), con esas manos (codigos de cuatro cartas, o null
     * para dejar la repartida) y esos primeros robos de cada mazo (el resto del mazo sigue detras, en orden).
     */
    static JuegoPartida preparada(int nivel, String manoHumano, String manoRival, int[] robosHumano, int[] robosRival) {
        JuegoPartida p = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(1));
        p.avanzar();
        return amanar(p, manoHumano, manoRival, robosHumano, robosRival);
    }

    /**
     * La misma partida con otras manos y otros primeros robos. Solo vale con una ronda recien repartida (nadie ha
     * robado): es cuando el orden del mazo se puede cambiar sin contradecir la mesa. null = no tocar.
     */
    static JuegoPartida amanar(JuegoPartida p, String manoHumano, String manoRival, int[] robosHumano, int[] robosRival) {
        if (p.fase() != JuegoPartida.FASE_ROBAR || p.enMesa(H) != 0 || p.enMesa(R) != 0) {
            throw new IllegalStateException("solo se amana una ronda recien repartida");
        }
        try {
            JSONObject o = new JSONObject(p.guardar());
            String[] manos = {manoHumano, manoRival};
            int[][] robos = {robosHumano, robosRival};
            for (int j = 0; j < 2; j++) {
                JSONObject jug = o.getJSONArray("jugadores").getJSONObject(j);
                if (manos[j] != null) jug.put("mano", manos[j]);
                if (robos[j] != null) jug.put("mazo", mazoCon(robos[j]));
            }
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) throw new IllegalStateException("la partida amanada no es valida");
            return q;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un mazo de 40 (texto guardado: el 10 es '0') que empieza por esas cartas; el resto, de menor a mayor. */
    static String mazoCon(int[] primeras) {
        int[] quedan = new int[11];
        for (int v = 1; v <= 10; v++) quedan[v] = 4;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < primeras.length; i++) {
            if (--quedan[primeras[i]] < 0) throw new IllegalArgumentException("mas de cuatro " + primeras[i]);
            sb.append((char) ('0' + primeras[i] % 10));
        }
        for (int v = 1; v <= 10; v++) {
            for (int k = 0; k < quedan[v]; k++) sb.append((char) ('0' + v % 10));
        }
        return sb.toString();
    }

    /** Da pasos automaticos hasta que le toque decidir al humano, acabe la ronda o la partida; devuelve lo que paso. */
    static List<JuegoPartida.Evento> hastaHumano(JuegoPartida p) {
        List<JuegoPartida.Evento> ev = new ArrayList<>();
        int pasos = 0;
        while (!p.terminada() && !p.esperaHumano()) {
            if (p.fase() == JuegoPartida.FASE_RONDA && pasos > 0) break;   // ronda acabada: no reparte la siguiente
            ev.addAll(p.avanzar());
            if (++pasos > 500) throw new IllegalStateException("la partida no avanza");
        }
        return ev;
    }

    /** Los tipos de los eventos, en orden. */
    static int[] tipos(List<JuegoPartida.Evento> ev) {
        int[] out = new int[ev.size()];
        for (int i = 0; i < out.length; i++) out[i] = ev.get(i).tipo;
        return out;
    }

    /** El primer evento de ese tipo, o null. */
    static JuegoPartida.Evento primero(List<JuegoPartida.Evento> ev, int tipo) {
        for (int i = 0; i < ev.size(); i++) if (ev.get(i).tipo == tipo) return ev.get(i);
        return null;
    }

    // ------------------------------------------------------------------ jugador de referencia

    /**
     * El jugador sensato con el que se mide al rival. Se planta con 17 o mas y usa sus cartas con una regla simple:
     * pasado de 20, la que lo deja mas alto sin pasarse; si una clava 20, la juega; contra un plantado, la que lo
     * supera; si ya le gana, se planta sin gastar nada, y nunca se planta con un total que pierde.
     */
    static JuegoPartida.Jugada referencia(JuegoRival.Situacion s) {
        int t = s.total;
        int o = s.totalOtro;
        if (t > 20) {
            JuegoPartida.Jugada salva = cartaMasAlta(s, Integer.MIN_VALUE, 20);
            return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        if (s.otroPlantado && t > o) return JuegoPartida.Jugada.PLANTARSE_YA;
        JuegoPartida.Jugada veinte = cartaMasAlta(s, 20, 20);
        if (veinte != null) return veinte;
        if (s.otroPlantado) {
            JuegoPartida.Jugada gana = cartaMasAlta(s, o + 1, 20);
            if (gana != null) return gana;
            if (t == o && t >= 17) return JuegoPartida.Jugada.PLANTARSE_YA;
            return JuegoPartida.Jugada.TERMINAR_TURNO;
        }
        if (t < o) return JuegoPartida.Jugada.TERMINAR_TURNO;   // por debajo del otro la mesa no deja plantarse: seria darle la ronda
        return t >= 17 ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
    }

    /** La carta de mano que deja el total mas alto dentro de [min, max], o null. */
    static JuegoPartida.Jugada cartaMasAlta(JuegoRival.Situacion s, int min, int max) {
        JuegoPartida.Jugada mejor = null;
        int mejorTotal = Integer.MIN_VALUE;
        for (int i = 0; i < JuegoPartida.MANO; i++) {
            if (!s.libre(i)) continue;
            for (int signo = 0; signo < 2; signo++) {
                if (signo == 1 && !s.mano[i].eligeSigno()) break;
                int r = s.total + s.mano[i].efecto(signo == 0);
                if (r < min || r > max || r <= mejorTotal) continue;
                mejorTotal = r;
                mejor = JuegoPartida.Jugada.carta(i, signo == 0);
            }
        }
        return mejor;
    }

    /** Juega la partida hasta el final con el jugador de referencia en el lado humano. Devuelve los pasos dados, o -1 si no acaba. */
    static int jugarEntera(JuegoPartida p) {
        int pasos = 0;
        while (!p.terminada()) {
            if (++pasos > 5000) return -1;
            if (p.esperaHumano()) {
                JuegoPartida.Jugada j = referencia(p.situacion(H));
                if (p.ejecutar(j).isEmpty()) throw new IllegalStateException("la referencia hizo una jugada ilegal: " + j);
            } else if (p.avanzar().isEmpty()) {
                throw new IllegalStateException("un paso automatico no hizo nada");
            }
        }
        return pasos;
    }
}
