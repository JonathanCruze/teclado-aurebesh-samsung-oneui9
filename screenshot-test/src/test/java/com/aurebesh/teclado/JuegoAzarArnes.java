package com.aurebesh.teclado;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Utiles de la auditoria del azar y de la dificultad del juego de cartas (no es una clase de pruebas): jugadores
 * simulados, una forma de jugar partidas del motor de verdad con otro "cerebro" en el asiento del rival, el
 * contador que apunta todo lo que pasa en miles de partidas y las cuentas de estadistica (ji cuadrado, intervalos).
 *
 * <p><b>Las partidas son siempre las del motor</b> ({@link JuegoPartida}): los mazos, el barajado, las reglas y el
 * azar son los suyos. Para sentar a otro cerebro en el sitio del rival no se copia el motor: se da el mismo paso que
 * {@link JuegoPartida#avanzar} da en el turno del rival (sacar el azar de ese paso, pedir la jugada y aplicarla)
 * llamando por reflexion a sus dos metodos privados. Con el cerebro {@link #delJuego} el resultado es identico,
 * evento a evento, al de dejar que la partida avance sola (JuegoAzarTest lo comprueba).
 */
final class JuegoAzarArnes {
    private JuegoAzarArnes() {}

    static final int H = JuegoPartida.HUMANO;
    static final int R = JuegoPartida.RIVAL;
    static final int NADIE = JuegoPartida.NADIE;
    static final int[] NIVELES = {JuegoRival.APRENDIZ, JuegoRival.VETERANO, JuegoRival.MAESTRO};
    static final String[] NOMBRES = {"aprendiz", "veterano", "maestro"};

    // ------------------------------------------------------------------ cerebros

    /** Quien decide por un jugador a partir de lo que ve de la mesa (lo mismo que recibe el rival del juego). */
    interface Cerebro {
        JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar);
        String nombre();
    }

    private abstract static class ConNombre implements Cerebro {
        private final String nombre;
        ConNombre(String nombre) { this.nombre = nombre; }
        @Override public String nombre() { return nombre; }
        @Override public String toString() { return nombre; }
    }

    /** El rival del juego de ese nivel, tal cual ({@link JuegoRival#decidir}). */
    static Cerebro delJuego(final int nivel) {
        return new ConNombre(NOMBRES[nivel] + " (el del juego)") {
            @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
                return JuegoRival.decidir(nivel, s, azar);
            }
        };
    }

    /** El jugador de referencia de las pruebas ({@link JuegoArnes#referencia}): 17 o mas y sus cartas bien usadas. */
    static final Cerebro REFERENCIA = new ConNombre("referencia") {
        @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
            return JuegoArnes.referencia(s);
        }
    };

    /**
     * Como la referencia, pero plantandose con {@code umbral} o mas: gasta carta para salvarse, para clavar 20 y
     * para superar a un plantado; nunca se planta por detras de un plantado.
     */
    static Cerebro conUmbral(String nombre, final int umbral) {
        return new ConNombre(nombre) {
            @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
                int t = s.total;
                int o = s.totalOtro;
                if (t > 20) {
                    JuegoPartida.Jugada salva = JuegoArnes.cartaMasAlta(s, Integer.MIN_VALUE, 20);
                    return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                if (s.otroPlantado && t > o) return JuegoPartida.Jugada.PLANTARSE_YA;
                JuegoPartida.Jugada veinte = JuegoArnes.cartaMasAlta(s, 20, 20);
                if (veinte != null) return veinte;
                if (s.otroPlantado) {
                    JuegoPartida.Jugada gana = JuegoArnes.cartaMasAlta(s, o + 1, 20);
                    if (gana != null) return gana;
                    if (t == o && t >= umbral) return JuegoPartida.Jugada.PLANTARSE_YA;
                    return JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                return t >= umbral ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
            }
        };
    }

    /** Prudente: se planta con 15 o mas; las cartas, como la referencia. */
    static final Cerebro PRUDENTE = conUmbral("prudente (15+)", 15);
    /** Atrevido: pide hasta tener 18 o mas; las cartas, como la referencia. */
    static final Cerebro ATREVIDO = conUmbral("atrevido (18+)", 18);

    /**
     * El jugador corriente: se planta con 17 o mas y solo gasta una carta de mano para clavar 20 (o para salvarse
     * si esta pasado y tiene con que). Contra un plantado que le gana sigue robando, pero NO gasta carta para
     * quedarse por delante con menos de 20; empatado con 17 o mas, se queda con el empate.
     */
    static final Cerebro CORRIENTE = soloVeinte("corriente (17+, carta solo para 20)", true);
    /** Como el corriente, pero no toca la mano nunca. */
    static final Cerebro SIN_MANO = soloVeinte("nunca usa la mano (17+)", false);

    private static Cerebro soloVeinte(String nombre, final boolean conCartas) {
        return new ConNombre(nombre) {
            @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
                int t = s.total;
                int o = s.totalOtro;
                if (t > 20) {
                    JuegoPartida.Jugada salva = conCartas ? JuegoArnes.cartaMasAlta(s, Integer.MIN_VALUE, 20) : null;
                    return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                if (s.otroPlantado && t > o) return JuegoPartida.Jugada.PLANTARSE_YA;
                if (conCartas) {
                    JuegoPartida.Jugada veinte = JuegoArnes.cartaMasAlta(s, 20, 20);
                    if (veinte != null) return veinte;
                }
                if (s.otroPlantado) {
                    if (t == o && t >= 17) return JuegoPartida.Jugada.PLANTARSE_YA;
                    return JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                return t >= 17 ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
            }
        };
    }

    /**
     * El novato: se planta con 14 o mas y usa las cartas pronto y mal: en cuanto pasa de 10 echa su carta mas alta
     * que no lo pase de 20 (la mano se le acaba en las dos primeras rondas) y despues se planta con lo que tenga
     * si son 14 o mas. Lo unico que hace bien: no se planta por detras de un plantado.
     */
    static final Cerebro NOVATO = new ConNombre("novato (14+, cartas pronto y mal)") {
        @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
            int t = s.total;
            int o = s.totalOtro;
            if (t > 20) {
                JuegoPartida.Jugada salva = JuegoArnes.cartaMasAlta(s, Integer.MIN_VALUE, 20);
                return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
            }
            if (s.otroPlantado && t > o) return JuegoPartida.Jugada.PLANTARSE_YA;
            if (t > 10) {
                JuegoPartida.Jugada alta = JuegoArnes.cartaMasAlta(s, t + 1, 20);
                if (alta != null) return alta;
            }
            if (s.otroPlantado && t < o) return JuegoPartida.Jugada.TERMINAR_TURNO;
            return t >= 14 ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
        }
    };

    /**
     * Un jugador con sus costumbres a la vista, para medir cuanto cuesta cada una: se planta con {@code umbral} o
     * mas; {@code clava}: gasta carta para clavar 20; {@code supera}: gasta carta para ponerse por delante de un
     * plantado; {@code seRinde}: se planta con su total aunque el plantado le gane (da la ronda por perdida);
     * {@code pronto}: en cuanto pasa de 10 echa su carta mas alta que no lo pase. Pasado de 20 se salva si puede.
     * Con (17, si, si, no, no) es la referencia.
     */
    static Cerebro jugador(String nombre, final int umbral, final boolean clava, final boolean supera, final boolean seRinde, final boolean pronto) {
        return new ConNombre(nombre) {
            @Override public JuegoPartida.Jugada decidir(JuegoRival.Situacion s, Random azar) {
                int t = s.total;
                int o = s.totalOtro;
                if (t > 20) {
                    JuegoPartida.Jugada salva = JuegoArnes.cartaMasAlta(s, Integer.MIN_VALUE, 20);
                    return salva != null ? salva : JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                if (s.otroPlantado && t > o) return JuegoPartida.Jugada.PLANTARSE_YA;
                if (pronto && t > 10) {
                    JuegoPartida.Jugada alta = JuegoArnes.cartaMasAlta(s, t + 1, 20);
                    if (alta != null) return alta;
                }
                if (clava) {
                    JuegoPartida.Jugada veinte = JuegoArnes.cartaMasAlta(s, 20, 20);
                    if (veinte != null) return veinte;
                }
                if (s.otroPlantado) {
                    if (supera) {
                        JuegoPartida.Jugada gana = JuegoArnes.cartaMasAlta(s, o + 1, 20);
                        if (gana != null) return gana;
                    }
                    if (t == o && t >= umbral) return JuegoPartida.Jugada.PLANTARSE_YA;
                    if (t < o && seRinde && t >= umbral) return JuegoPartida.Jugada.PLANTARSE_YA;
                    return JuegoPartida.Jugada.TERMINAR_TURNO;
                }
                return t >= umbral ? JuegoPartida.Jugada.PLANTARSE_YA : JuegoPartida.Jugada.TERMINAR_TURNO;
            }
        };
    }

    /** Los seis jugadores simulados de la auditoria, en el orden de las tablas. */
    static Cerebro[] jugadores() {
        return new Cerebro[] {REFERENCIA, PRUDENTE, CORRIENTE, ATREVIDO, NOVATO, SIN_MANO};
    }

    // ------------------------------------------------------------------ el paso del rival con otro cerebro

    private static final Method APLICAR, AZAR;
    static {
        try {
            APLICAR = JuegoPartida.class.getDeclaredMethod("aplicar", JuegoPartida.Jugada.class, List.class);
            APLICAR.setAccessible(true);
            AZAR = JuegoPartida.class.getDeclaredMethod("azar");
            AZAR.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("el motor ha cambiado: " + e);
        }
    }

    /**
     * Lo mismo que {@link JuegoPartida#avanzar} en el turno del rival, pero con la jugada de {@code cerebro}: saca
     * el azar de ese paso del propio de la partida (como hace el motor en cada decision del rival), pide la jugada
     * y la aplica con las reglas del motor. Devuelve los eventos, o null si la jugada no era legal.
     */
    static List<JuegoPartida.Evento> pasoRival(JuegoPartida p, Cerebro cerebro) {
        if (p.fase() != JuegoPartida.FASE_DECIDIR || p.turno() != R) throw new IllegalStateException("no decide el rival");
        try {
            Random r = (Random) AZAR.invoke(p);
            JuegoPartida.Jugada j = cerebro.decidir(p.situacion(R), r);
            if (!p.valida(j)) return null;
            List<JuegoPartida.Evento> ev = new ArrayList<>();
            APLICAR.invoke(p, j, ev);
            return ev;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** La misma partida recien creada (sin ronda repartida), pero con ese jugador empezando la ronda 1. */
    static JuegoPartida conSalida(JuegoPartida p, int empieza) {
        if (p.ronda() != 0) throw new IllegalStateException("solo antes de la primera ronda");
        try {
            JSONObject o = new JSONObject(p.guardar());
            o.put("empieza", empieza);
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) throw new IllegalStateException("partida no valida");
            return q;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * La misma partida con lo OCULTO cambiado: las cartas que quedan por robar en los dos mazos, en otro orden
     * (las ya robadas siguen donde estaban, o la mesa no cuadraria), y, si {@code manoHumano} no es null, las cartas
     * de mano del jugador que aun no ha ensenado cambiadas por otras. Lo que esta a la vista no cambia.
     */
    static JuegoPartida conLoOcultoCambiado(JuegoPartida p, Random r, boolean manoHumano) {
        try {
            JSONObject o = new JSONObject(p.guardar());
            JSONArray js = o.getJSONArray("jugadores");
            for (int j = 0; j < 2; j++) {
                JSONObject jug = js.getJSONObject(j);
                char[] mazo = jug.getString("mazo").toCharArray();
                int robadas = 0;
                JSONArray origen = jug.getJSONArray("origen");
                boolean enRonda = p.fase() == JuegoPartida.FASE_ROBAR || p.fase() == JuegoPartida.FASE_DECIDIR;
                if (enRonda) {
                    for (int i = 0; i < origen.length(); i++) if (origen.getString(i).length() == 0) robadas++;
                } else {
                    robadas = mazo.length;   // entre rondas el mazo viejo ya no cuenta: se baraja otro al empezar
                }
                for (int i = mazo.length - 1; i > robadas; i--) {
                    int k = robadas + r.nextInt(i - robadas + 1);
                    char t = mazo[i];
                    mazo[i] = mazo[k];
                    mazo[k] = t;
                }
                jug.put("mazo", new String(mazo));
                if (j == H && manoHumano) {
                    List<JuegoCarta> mano = JuegoCarta.leerLista(jug.getString("mano"));
                    String usada = jug.getString("usada");
                    for (int i = 0; i < mano.size(); i++) {
                        if (usada.charAt(i) == '0') mano.set(i, JuegoCarta.de(r.nextInt(3), 1 + r.nextInt(6)));
                    }
                    jug.put("mano", JuegoCarta.codigoLista(mano));
                }
            }
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) throw new IllegalStateException("la partida cambiada no es valida");
            return q;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * TRAMPA DE PRUEBA (para comprobar que la auditoria la cazaria): la misma partida, a punto de robar el rival,
     * con lo que queda de su mazo reordenado para que su siguiente carta sea la mas baja que le quede.
     */
    static JuegoPartida conRoboAmanado(JuegoPartida p) {
        if (p.fase() != JuegoPartida.FASE_ROBAR || p.turno() != R) throw new IllegalStateException("no va a robar el rival");
        try {
            JSONObject o = new JSONObject(p.guardar());
            JSONObject jug = o.getJSONArray("jugadores").getJSONObject(R);
            char[] mazo = jug.getString("mazo").toCharArray();
            JSONArray origen = jug.getJSONArray("origen");
            int robadas = 0;
            for (int i = 0; i < origen.length(); i++) if (origen.getString(i).length() == 0) robadas++;
            int mejor = robadas;
            for (int i = robadas + 1; i < mazo.length; i++) {
                if (valor(mazo[i]) < valor(mazo[mejor])) mejor = i;
            }
            char t = mazo[robadas];
            mazo[robadas] = mazo[mejor];
            mazo[mejor] = t;
            jug.put("mazo", new String(mazo));
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) throw new IllegalStateException("la partida amanada no es valida");
            return q;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int valor(char c) { return c == '0' ? 10 : c - '0'; }

    /** La carta que hay ahora encima del mazo de ese jugador (la que robaria), leida de lo guardado. Solo dentro de una ronda. */
    static int siguiente(JuegoPartida p, int jugador) {
        try {
            JSONObject jug = new JSONObject(p.guardar()).getJSONArray("jugadores").getJSONObject(jugador);
            JSONArray origen = jug.getJSONArray("origen");
            int robadas = 0;
            for (int i = 0; i < origen.length(); i++) if (origen.getString(i).length() == 0) robadas++;
            return valor(jug.getString("mazo").charAt(robadas));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Una serie contra el rival del juego con trampa de prueba: cada vez que el rival va a robar con 15 o mas, con
     * probabilidad {@code cuanta} le sale la carta mas baja que le queda ({@link #conRoboAmanado}). Con 0 es una
     * serie limpia. Sirve para saber que tamano de trampa notarian las cuentas de la auditoria.
     */
    static Cuenta serieAmanada(int nivel, Cerebro humano, int partidas, double cuanta, long semilla) {
        Cuenta c = new Cuenta();
        c.laterales(JuegoCarta.deFabrica(), JuegoRival.mazoLateral(nivel));
        Random trampa = new Random(semilla * 977 + 13);
        for (int k = 0; k < partidas; k++) {
            JuegoPartida p = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), new Random(semilla + k));
            c.empezar(p);
            int pasos = 0;
            while (!p.terminada()) {
                if (++pasos > 5000) throw new IllegalStateException("la partida no acaba");
                List<JuegoPartida.Evento> ev;
                if (p.esperaHumano()) {
                    ev = p.ejecutar(humano.decidir(p.situacion(H), null));
                } else {
                    if (p.fase() == JuegoPartida.FASE_ROBAR && p.turno() == R && p.total(R) >= 15 && trampa.nextDouble() < cuanta) {
                        p = conRoboAmanado(p);
                    }
                    ev = p.avanzar();
                }
                c.anotar(p, ev);
            }
            c.terminar(p);
        }
        return c;
    }

    /**
     * La misma partida, con la ronda recien repartida (nadie ha robado), pero con los dos mazos barajados por
     * {@code ajeno}: un generador que no es el de la partida. Sirve de control: si el barajado del juego tuviera
     * algun sesgo, con un barajado ajeno las cuentas saldrian distintas.
     */
    static JuegoPartida conMazosDe(JuegoPartida p, Random ajeno) {
        if (p.fase() != JuegoPartida.FASE_ROBAR || p.enMesa(H) != 0 || p.enMesa(R) != 0) {
            throw new IllegalStateException("solo con la ronda recien repartida");
        }
        try {
            JSONObject o = new JSONObject(p.guardar());
            for (int j = 0; j < 2; j++) {
                char[] mazo = new char[JuegoPartida.MAZO_PRINCIPAL];
                for (int i = 0; i < mazo.length; i++) mazo[i] = (char) ('0' + (i % 10 + 1) % 10);
                for (int i = mazo.length - 1; i > 0; i--) {
                    int k = ajeno.nextInt(i + 1);
                    char t = mazo[i];
                    mazo[i] = mazo[k];
                    mazo[k] = t;
                }
                o.getJSONArray("jugadores").getJSONObject(j).put("mazo", new String(mazo));
            }
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) throw new IllegalStateException("la partida con mazos ajenos no es valida");
            return q;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Una serie contra el rival del juego en la que NADA del azar de las cartas es del juego: las manos las reparte
     * {@code ajeno} (es el azar que se le da a la partida al crearla) y los dos mazos de cada ronda los baraja
     * {@code ajeno} ({@link #conMazosDe}). Del azar propio de la partida solo queda la duda del aprendiz.
     */
    static Cuenta serieConAzarAjeno(int nivel, Cerebro humano, int partidas, Random ajeno) {
        Cuenta c = new Cuenta();
        c.laterales(JuegoCarta.deFabrica(), JuegoRival.mazoLateral(nivel));
        for (int k = 0; k < partidas; k++) {
            JuegoPartida p = JuegoPartida.nueva(nivel, JuegoCarta.deFabrica(), ajeno);
            c.empezar(p);
            int pasos = 0;
            while (!p.terminada()) {
                if (++pasos > 5000) throw new IllegalStateException("la partida no acaba");
                List<JuegoPartida.Evento> ev;
                if (p.esperaHumano()) {
                    ev = p.ejecutar(humano.decidir(p.situacion(H), null));
                } else if (p.fase() == JuegoPartida.FASE_RONDA) {
                    ev = p.avanzar();
                    p = conMazosDe(p, ajeno);
                } else {
                    ev = p.avanzar();
                }
                c.anotar(p, ev);
            }
            c.terminar(p);
        }
        return c;
    }

    // ------------------------------------------------------------------ una serie de partidas

    /** Como se juega una serie: quien se sienta en cada sitio, con que mazo lateral y quien empieza. */
    static final class Serie {
        int nivel = JuegoRival.VETERANO;
        /** El jugador (asiento del humano). */
        Cerebro humano = REFERENCIA;
        List<JuegoCarta> mazoHumano = JuegoCarta.deFabrica();
        /** null = el rival del juego, dejando que la partida avance sola. */
        Cerebro rival;
        /** null = el mazo lateral de fabrica de ese nivel. */
        List<JuegoCarta> mazoRival;
        /** true = la ronda 1 la empieza el rival (en el juego la empieza siempre el jugador). */
        boolean empiezaRival;
        /** Semilla de la partida k: {@code semilla + k}. Con {@code azarLibre}, cada partida usa un {@code new Random()} como la app. */
        long semilla = 1;
        boolean azarLibre;

        Serie nivel(int n) { nivel = n; return this; }
        Serie humano(Cerebro c) { humano = c; return this; }
        Serie mazoHumano(List<JuegoCarta> m) { mazoHumano = m; return this; }
        Serie rival(Cerebro c) { rival = c; return this; }
        Serie mazoRival(List<JuegoCarta> m) { mazoRival = m; return this; }
        Serie empiezaRival(boolean b) { empiezaRival = b; return this; }
        Serie semilla(long s) { semilla = s; return this; }
        Serie azarLibre(boolean b) { azarLibre = b; return this; }

        JuegoPartida nueva(int k) {
            Random azar = azarLibre ? new Random() : new Random(semilla + k);
            List<JuegoCarta> mr = mazoRival != null ? mazoRival : JuegoRival.mazoLateral(nivel);
            JuegoPartida p = JuegoPartida.nueva(nivel, mazoHumano, mr, azar);
            return empiezaRival ? conSalida(p, R) : p;
        }

        /** Juega {@code n} partidas y devuelve la cuenta de todo lo que paso. */
        Cuenta jugar(int n) {
            Cuenta c = new Cuenta();
            c.laterales(mazoHumano, mazoRival != null ? mazoRival : JuegoRival.mazoLateral(nivel));
            for (int k = 0; k < n; k++) jugarUna(nueva(k), humano, rival, new Random(semilla * 31 + k), c);
            return c;
        }
    }

    /**
     * Juega una partida hasta el final apuntando en {@code c} (puede ser null). {@code rival} null = el del juego.
     * {@code azarHumano} solo lo usan los cerebros con dudas sentados en el sitio del jugador.
     */
    static void jugarUna(JuegoPartida p, Cerebro humano, Cerebro rival, Random azarHumano, Cuenta c) {
        if (c != null) c.empezar(p);
        int pasos = 0;
        while (!p.terminada()) {
            if (++pasos > 5000) throw new IllegalStateException("la partida no acaba");
            List<JuegoPartida.Evento> ev;
            if (p.esperaHumano()) {
                JuegoPartida.Jugada j = humano.decidir(p.situacion(H), azarHumano);
                ev = p.ejecutar(j);
                if (ev.isEmpty()) throw new IllegalStateException(humano.nombre() + " hizo una jugada ilegal: " + j);
            } else if (rival != null && p.fase() == JuegoPartida.FASE_DECIDIR) {
                ev = pasoRival(p, rival);
                if (ev == null) throw new IllegalStateException(rival.nombre() + " hizo una jugada ilegal");
            } else {
                ev = p.avanzar();
                if (ev.isEmpty()) throw new IllegalStateException("un paso automatico no hizo nada");
            }
            if (c != null) c.anotar(p, ev);
        }
        if (c != null) c.terminar(p);
    }

    // ------------------------------------------------------------------ la cuenta

    /** Tramos del total que se lleva antes de robar: 0 a 10 (no hay riesgo), 11 a 14 y 15 a 19. */
    static final int TRAMOS = 3;
    static final String[] TRAMO = {"0-10", "11-14", "15-19"};

    static int tramo(int total) { return total <= 10 ? 0 : total <= 14 ? 1 : 2; }

    /** Todo lo que se apunta de una serie de partidas. Los indices [j] son {@link #H} y {@link #R}. */
    static final class Cuenta {
        List<JuegoCarta> mazoRival;

        int partidas, ganadas;                         // ganadas por el jugador
        int rondas;
        final int[] rondasDe = new int[3];             // H, R, empate
        final int[][] porSalida = new int[2][3];       // [quien empezo la ronda][quien la gano: H, R, empate]
        final int[][] motivo = new int[3][6];          // [quien gano][motivo de fin de ronda]
        long ilegales;
        /** Robos imposibles: una quinta carta del mismo valor en una ronda (un mazo solo tiene cuatro). Debe ser 0. */
        long imposibles;

        // robos del mazo principal
        final long[][] robos = new long[2][11];        // [j][valor]
        final double[][] esperados = new double[2][11];   // lo esperable segun lo que quedaba en su mazo en cada robo
        final long[][] primero = new long[2][11];      // el primer robo de cada ronda
        final long[][][] porTramo = new long[2][TRAMOS][11];
        final double[][][] esperadosTramo = new double[2][TRAMOS][11];
        final long[][] desde = new long[2][20];        // robos hechos llevando ese total
        final long[][] pasa = new long[2][20];         // ...que dejaron mas de 20
        final double[][] pasaEsperado = new double[2][20];
        final long[][] clava = new long[2][20];        // ...que dejaron 20 justos
        final double[][] clavaEsperado = new double[2][20];

        // cartas de mano
        final long[] cartas = new long[2];             // jugadas en total
        final long[] conCartaVeinte = new long[2];     // la carta dejo 20 justos (sin estar pasado)
        final long[] conCartaSalva = new long[2];      // estaba pasado y la carta lo devolvio a 20 o menos
        final long[] conCartaSupera = new long[2];     // el otro estaba plantado y la carta lo puso por delante (sin llegar a 20)
        final long[] conCartaEmpata = new long[2];     // el otro estaba plantado y la carta lo dejo igualado
        final long[] conCartaOtra = new long[2];       // cualquier otro uso
        final long[] rondasConVeinte = new long[2];    // rondas que acabo con 20 justos
        final long[] pasadas = new long[2];            // rondas perdidas por pasarse
        final long[][] plantadoCon = new long[2][21];  // total con el que se planto (a mano o solo)

        // manos repartidas: cuantas veces salio cada carta distinta (indice tipo*6 + valor-1)
        final long[][] enMano = new long[2][18];

        // "las cartas justas": la primera vez en la partida que el rival, sin haber decidido nada que dependa de su
        // mano, roba y se queda en 14-19 (¿tiene la carta que clava 20?) o pasado (¿tiene con que salvarse?)
        final long[] ocasionVeinte = new long[2], tieneVeinte = new long[2];
        final double[] tieneVeinteEsperado = new double[2];
        final long[] ocasionSalva = new long[2], tieneSalva = new long[2];
        final double[] tieneSalvaEsperado = new double[2];
        long ocasionesSucias;                           // partidas en que el rival toco su mano antes de esa primera ocasion

        // estado de la partida que se esta apuntando
        private final int[][] quedan = new int[2][11];
        private final int[] quedanN = new int[2];
        private int empezo;
        private final boolean[] primerRobo = new boolean[2];
        private boolean limpio;
        private double[][] pVeinte, pSalva;             // [j][total]: probabilidad exacta sobre las 210 manos posibles

        void empezar(JuegoPartida p) {
            limpio = true;
            for (int j = 0; j < 2; j++) {
                for (int i = 0; i < JuegoPartida.MANO; i++) {
                    JuegoCarta c = p.mano(j, i);
                    enMano[j][c.tipo * 6 + c.valor - 1]++;
                }
            }
        }

        /** Para la comparacion con lo esperable hace falta saber de que mazos laterales salieron las manos. */
        void laterales(List<JuegoCarta> humano, List<JuegoCarta> rival) {
            mazoRival = rival;
            pVeinte = new double[2][40];
            pSalva = new double[2][40];
            for (int j = 0; j < 2; j++) {
                List<JuegoCarta> lat = j == H ? humano : rival;
                for (int t = 14; t <= 19; t++) pVeinte[j][t] = fraccionDeManos(lat, t, true);
                for (int t = 21; t <= 29; t++) pSalva[j][t] = fraccionDeManos(lat, t, false);
            }
        }

        void anotar(JuegoPartida p, List<JuegoPartida.Evento> ev) {
            for (int n = 0; n < ev.size(); n++) {
                JuegoPartida.Evento e = ev.get(n);
                int j = e.jugador;
                switch (e.tipo) {
                    case JuegoPartida.Evento.RONDA:
                        empezo = j;
                        for (int k = 0; k < 2; k++) {
                            for (int v = 1; v <= 10; v++) quedan[k][v] = 4;
                            quedanN[k] = 40;
                            primerRobo[k] = true;
                        }
                        break;
                    case JuegoPartida.Evento.ROBO: {
                        int v = e.valor;
                        int antes = e.total - v;
                        int tr = tramo(antes);
                        robos[j][v]++;
                        porTramo[j][tr][v]++;
                        if (primerRobo[j]) {
                            primero[j][v]++;
                            primerRobo[j] = false;
                        }
                        double n40 = quedanN[j];
                        for (int w = 1; w <= 10; w++) {
                            double pr = quedan[j][w] / n40;
                            esperados[j][w] += pr;
                            esperadosTramo[j][tr][w] += pr;
                            if (antes + w > 20) pasaEsperado[j][antes] += pr;
                            if (antes + w == 20) clavaEsperado[j][antes] += pr;
                        }
                        if (--quedan[j][v] < 0) imposibles++;
                        quedanN[j]--;
                        desde[j][antes]++;
                        if (e.total > 20) pasa[j][antes]++;
                        if (e.total == 20) clava[j][antes]++;
                        if (j == R && limpio) primeraOcasion(p, e.total);
                        break;
                    }
                    case JuegoPartida.Evento.CARTA: {
                        int antes = e.total - e.valor;
                        cartas[j]++;
                        boolean otroPlantado = p.plantado(1 - j);
                        int o = p.total(1 - j);
                        if (antes > 20 && e.total <= 20) conCartaSalva[j]++;
                        else if (e.total == 20) conCartaVeinte[j]++;
                        else if (otroPlantado && antes <= o && e.total > o) conCartaSupera[j]++;
                        else if (otroPlantado && antes < o && e.total == o) conCartaEmpata[j]++;
                        else conCartaOtra[j]++;
                        if (j == R && limpio) {
                            limpio = false;
                            ocasionesSucias++;
                        }
                        break;
                    }
                    case JuegoPartida.Evento.PLANTADO:
                        plantadoCon[j][Math.max(0, Math.min(20, e.total))]++;
                        if (j == R && limpio && e.valor == 0) {   // (con 20 se planta solo: eso no depende de su mano)
                            limpio = false;
                            ocasionesSucias++;
                        }
                        break;
                    case JuegoPartida.Evento.PASADO:
                        pasadas[j]++;
                        break;
                    case JuegoPartida.Evento.FIN_RONDA: {
                        int g = j == NADIE ? 2 : j;
                        rondas++;
                        rondasDe[g]++;
                        porSalida[empezo][g]++;
                        motivo[g][e.valor]++;
                        for (int k = 0; k < 2; k++) if (p.total(k) == 20) rondasConVeinte[k]++;
                        break;
                    }
                    default:
                        break;
                }
            }
        }

        /** El rival acaba de robar y se queda con {@code total}; hasta ahora no ha decidido nada que dependa de su mano. */
        private void primeraOcasion(JuegoPartida p, int total) {
            if (p.plantado(H)) {
                limpio = false;                          // contra un plantado sus decisiones ya dependen de la mano: fuera
                return;
            }
            if (total < 14 || total == 20) return;       // con 13 o menos no hay carta que cuente; 20 se planta solo
            limpio = false;
            if (pVeinte == null) return;
            if (total < 20) {
                ocasionVeinte[R]++;
                tieneVeinteEsperado[R] += pVeinte[R][total];
                for (int i = 0; i < JuegoPartida.MANO; i++) {
                    JuegoCarta c = p.mano(R, i);
                    if (c.tipo != JuegoCarta.NEGATIVA && total + c.valor == 20) {
                        tieneVeinte[R]++;
                        break;
                    }
                }
            } else {
                ocasionSalva[R]++;
                tieneSalvaEsperado[R] += pSalva[R][Math.min(total, 39)];
                for (int i = 0; i < JuegoPartida.MANO; i++) {
                    JuegoCarta c = p.mano(R, i);
                    if (c.tipo != JuegoCarta.POSITIVA && total - c.valor <= 20) {
                        tieneSalva[R]++;
                        break;
                    }
                }
            }
        }

        void terminar(JuegoPartida p) {
            partidas++;
            if (p.ganador() == H) ganadas++;
            ilegales += p.jugadasIlegales();
        }

        /** Porcentaje de partidas que gano el jugador. */
        double porcentaje() { return 100.0 * ganadas / partidas; }

        /** Suma otra cuenta a esta (mismos mazos laterales). */
        void sumar(Cuenta o) {
            partidas += o.partidas;
            ganadas += o.ganadas;
            rondas += o.rondas;
            ilegales += o.ilegales;
            imposibles += o.imposibles;
            ocasionesSucias += o.ocasionesSucias;
            for (int g = 0; g < 3; g++) {
                rondasDe[g] += o.rondasDe[g];
                for (int m = 0; m < 6; m++) motivo[g][m] += o.motivo[g][m];
            }
            for (int j = 0; j < 2; j++) {
                for (int g = 0; g < 3; g++) porSalida[j][g] += o.porSalida[j][g];
                for (int v = 0; v <= 10; v++) {
                    robos[j][v] += o.robos[j][v];
                    esperados[j][v] += o.esperados[j][v];
                    primero[j][v] += o.primero[j][v];
                    for (int t = 0; t < TRAMOS; t++) {
                        porTramo[j][t][v] += o.porTramo[j][t][v];
                        esperadosTramo[j][t][v] += o.esperadosTramo[j][t][v];
                    }
                }
                for (int t = 0; t < 20; t++) {
                    desde[j][t] += o.desde[j][t];
                    pasa[j][t] += o.pasa[j][t];
                    pasaEsperado[j][t] += o.pasaEsperado[j][t];
                    clava[j][t] += o.clava[j][t];
                    clavaEsperado[j][t] += o.clavaEsperado[j][t];
                }
                for (int t = 0; t <= 20; t++) plantadoCon[j][t] += o.plantadoCon[j][t];
                for (int k = 0; k < 18; k++) enMano[j][k] += o.enMano[j][k];
                cartas[j] += o.cartas[j];
                conCartaVeinte[j] += o.conCartaVeinte[j];
                conCartaSalva[j] += o.conCartaSalva[j];
                conCartaSupera[j] += o.conCartaSupera[j];
                conCartaEmpata[j] += o.conCartaEmpata[j];
                conCartaOtra[j] += o.conCartaOtra[j];
                rondasConVeinte[j] += o.rondasConVeinte[j];
                pasadas[j] += o.pasadas[j];
                ocasionVeinte[j] += o.ocasionVeinte[j];
                tieneVeinte[j] += o.tieneVeinte[j];
                tieneVeinteEsperado[j] += o.tieneVeinteEsperado[j];
                ocasionSalva[j] += o.ocasionSalva[j];
                tieneSalva[j] += o.tieneSalva[j];
                tieneSalvaEsperado[j] += o.tieneSalvaEsperado[j];
            }
        }
    }

    /**
     * De las 210 manos de cuatro cartas que se pueden repartir de ese mazo lateral, la fraccion que tiene una carta
     * que, con ese total, clava 20 ({@code veinte}) o, pasado, lo devuelve a 20 o menos.
     */
    static double fraccionDeManos(List<JuegoCarta> lateral, int total, boolean veinte) {
        int n = lateral.size(), con = 0, todas = 0;
        for (int a = 0; a < n; a++) for (int b = a + 1; b < n; b++) for (int c = b + 1; c < n; c++) for (int d = c + 1; d < n; d++) {
            todas++;
            int[] idx = {a, b, c, d};
            for (int i = 0; i < 4; i++) {
                JuegoCarta k = lateral.get(idx[i]);
                boolean vale = veinte ? k.tipo != JuegoCarta.NEGATIVA && total + k.valor == 20
                        : k.tipo != JuegoCarta.POSITIVA && total - k.valor <= 20;
                if (vale) {
                    con++;
                    break;
                }
            }
        }
        return con / (double) todas;
    }

    // ------------------------------------------------------------------ estadistica

    /** Ji cuadrado de unas cuentas contra lo esperado (misma longitud; se saltan las casillas con esperado 0). */
    static double ji2(long[] visto, double[] esperado, int desde, int hasta) {
        double x = 0;
        for (int i = desde; i <= hasta; i++) {
            if (esperado[i] <= 0) continue;
            double d = visto[i] - esperado[i];
            x += d * d / esperado[i];
        }
        return x;
    }

    /** Ji cuadrado contra el reparto uniforme de las casillas [desde, hasta]. */
    static double ji2Uniforme(long[] visto, int desde, int hasta) {
        long n = 0;
        for (int i = desde; i <= hasta; i++) n += visto[i];
        double esperado = n / (double) (hasta - desde + 1);
        double x = 0;
        for (int i = desde; i <= hasta; i++) {
            double d = visto[i] - esperado;
            x += d * d / esperado;
        }
        return x;
    }

    /** Ji cuadrado de homogeneidad de dos repartos (tabla de 2 por k): ¿salen las dos muestras de la misma distribucion? */
    static double ji2DosMuestras(long[] a, long[] b, int desde, int hasta) {
        double na = 0, nb = 0;
        for (int i = desde; i <= hasta; i++) {
            na += a[i];
            nb += b[i];
        }
        double x = 0;
        for (int i = desde; i <= hasta; i++) {
            double col = a[i] + b[i];
            if (col == 0) continue;
            double ea = col * na / (na + nb), eb = col * nb / (na + nb);
            x += (a[i] - ea) * (a[i] - ea) / ea + (b[i] - eb) * (b[i] - eb) / eb;
        }
        return x;
    }

    /** Probabilidad de un ji cuadrado igual o mayor con {@code gl} grados de libertad si no hay ningun sesgo (valor p). */
    static double valorP(double ji2, int gl) {
        if (ji2 <= 0) return 1;
        return gammaQ(gl / 2.0, ji2 / 2.0);
    }

    private static double lnGamma(double x) {
        double[] cof = {76.18009172947146, -86.50532032941677, 24.01409824083091, -1.231739572450155, 0.1208650973866179e-2, -0.5395239384953e-5};
        double y = x, tmp = x + 5.5;
        tmp -= (x + 0.5) * Math.log(tmp);
        double ser = 1.000000000190015;
        for (int j = 0; j < 6; j++) ser += cof[j] / ++y;
        return -tmp + Math.log(2.5066282746310005 * ser / x);
    }

    /** Gamma incompleta regularizada superior Q(a, x). */
    private static double gammaQ(double a, double x) {
        if (x < a + 1) {
            double ap = a, sum = 1 / a, del = sum;
            for (int n = 0; n < 1000; n++) {
                ap++;
                del *= x / ap;
                sum += del;
                if (Math.abs(del) < Math.abs(sum) * 1e-14) break;
            }
            return 1 - sum * Math.exp(-x + a * Math.log(x) - lnGamma(a));
        }
        double b = x + 1 - a, c = 1 / 1e-300, d = 1 / b, h = d;
        for (int i = 1; i < 1000; i++) {
            double an = -i * (i - a);
            b += 2;
            d = an * d + b;
            if (Math.abs(d) < 1e-300) d = 1e-300;
            c = b + an / c;
            if (Math.abs(c) < 1e-300) c = 1e-300;
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1) < 1e-14) break;
        }
        return Math.exp(-x + a * Math.log(x) - lnGamma(a)) * h;
    }

    /** Intervalo de Wilson al 95 % de una proporcion: {bajo, alto}, en tanto por uno. */
    static double[] wilson(long exitos, long n) {
        double z = 1.959964, p = exitos / (double) n;
        double den = 1 + z * z / n;
        double centro = (p + z * z / (2 * n)) / den;
        double medio = z * Math.sqrt(p * (1 - p) / n + z * z / (4.0 * n * n)) / den;
        return new double[] {centro - medio, centro + medio};
    }

    /** Probabilidad de perder al menos {@code perdidas} de {@code n} partidas ganando cada una con probabilidad {@code p}. */
    static double perderAlMenos(int perdidas, int n, double p) {
        double suma = 0;
        for (int k = perdidas; k <= n; k++) suma += combinaciones(n, k) * Math.pow(1 - p, k) * Math.pow(p, n - k);
        return suma;
    }

    static double combinaciones(int n, int k) {
        double c = 1;
        for (int i = 1; i <= k; i++) c = c * (n - k + i) / i;
        return c;
    }

    /** Cuantas desviaciones tipicas se aparta una cuenta de lo esperado en {@code n} pruebas de probabilidad media {@code esperado/n}. */
    static double z(long visto, double esperado, long n) {
        double p = esperado / n;
        double sd = Math.sqrt(n * p * (1 - p));
        return sd == 0 ? 0 : (visto - esperado) / sd;
    }
}
