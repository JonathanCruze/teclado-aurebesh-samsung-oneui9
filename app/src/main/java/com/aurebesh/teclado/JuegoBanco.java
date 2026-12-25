package com.aurebesh.teclado;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * La economia del juego de cartas: creditos, cartas compradas, mazo lateral elegido, estadisticas y la partida en curso con
 * su apuesta. Todo vive en su propio archivo de preferencias ({@link #ARCHIVO}), aparte de los ajustes del teclado.
 * En el mismo archivo se guarda el interruptor de sonido del juego ({@link #sonido}), encendido de fabrica.
 *
 * <p><b>Creditos.</b> Se empieza con {@link #CREDITOS_INICIALES}. Antes de cada partida se apuesta una de
 * {@link #APUESTAS} (nunca mas de lo que se tiene): la apuesta se descuenta al empezar ({@link #apostar},
 * {@link #empezar}); ganar devuelve la apuesta y otro tanto ({@link #cobrar}); perder o abandonar no devuelve nada
 * ({@link #perder}). {@link #liquidar} hace lo que toque con una partida terminada. Mientras hay una apuesta en
 * juego no se puede hacer otra.
 *
 * <p><b>Cartas.</b> La coleccion son las diez positivas de fabrica ({@link JuegoCarta#deFabrica}), que no se pueden
 * perder, mas las compradas, repetidas si se quiere: las que restan a {@link #PRECIO_RESTA} creditos y las dobles a
 * {@link #PRECIO_DOBLE} ({@link #precio}). Lo ya comprado se conserva tal cual aunque el precio cambie: ni se
 * devuelve ni se cobra nada despues. El mazo lateral son exactamente diez cartas de la coleccion, sin usar mas
 * copias de las que se tienen.
 *
 * <p><b>Rescate.</b> Con menos de {@link #APUESTA_MINIMA} creditos y sin apuesta en juego no se puede jugar:
 * {@link #rescate} deja entonces el contador en {@link #CREDITOS_RESCATE}, solo y sin que nadie lo pida (lo llama
 * el vestibulo cada vez que se pinta). En cualquier otro caso no hace nada.
 *
 * <p><b>Datos estropeados.</b> Nada de lo guardado es de fiar: un valor de otro tipo, fuera de rango o incoherente
 * se lee como el de fabrica (100 creditos, ninguna carta comprada, el mazo de fabrica, cero partidas) y una partida
 * en curso ilegible se anula devolviendo su apuesta. Ninguna lectura lanza.
 */
final class JuegoBanco {
    private JuegoBanco() {}

    /** Nombre del archivo de preferencias del juego. */
    static final String ARCHIVO = "juego";

    static final int CREDITOS_INICIALES = 100;
    /** Los creditos con los que se sigue jugando tras quedarse sin ninguno: se reponen solos. */
    static final int CREDITOS_RESCATE = 75;
    /** Lo que cuesta en la tienda una carta que resta y lo que cuesta una doble (que vale por dos: suma o resta). */
    static final int PRECIO_RESTA = 120, PRECIO_DOBLE = 175;
    static final int APUESTA_MINIMA = 5;
    /** Tope del contador, para que no desborde ni la cuenta ni el rotulo; lo que pase de aqui se pierde. */
    static final int CREDITOS_MAX = 999999;
    /** Cartas compradas que se guardan como mucho. */
    static final int COMPRADAS_MAX = 240;

    private static final int[] APUESTAS = {5, 10, 25, 50, 100};

    private static final String K_CREDITOS = "creditos";
    private static final String K_COMPRADAS = "compradas";   // codigos de las cartas compradas, separados por comas
    private static final String K_MAZO = "mazo";             // codigos de las diez cartas del mazo lateral
    private static final String K_GANADAS = "ganadas";
    private static final String K_PERDIDAS = "perdidas";
    private static final String K_APUESTA = "apuesta";       // apuesta de la partida en curso; 0 o ausente = no hay
    private static final String K_PARTIDA = "partida";       // la partida en curso (JuegoPartida.guardar)
    private static final String K_SONIDO = "sonido";         // el interruptor de sonido; ausente = encendido
    private static final String K_CHILL = "chill";           // el modo chill; ausente = apagado
    private static final String K_SONIDO_CHILL = "sonido_chill";   // el sonido en modo chill; ausente = apagado
    private static final String K_LIBRE = "libre";           // hay una partida sin apuesta en curso (modo chill)
    private static final String K_RACHA = "racha_libre";     // las partidas sin apuesta ganadas seguidas; ausente = 0
    private static final String K_TABLEROS = "tableros";     // los tableros comprados, un bit por tablero (el 1 y el 2)
    private static final String K_TABLERO = "tablero";       // el tablero elegido; ausente = el clasico
    private static final int TODOS_LOS_TABLEROS = (1 << 1) | (1 << 2);

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------------ lectura a prueba de datos estropeados

    private static int leerInt(SharedPreferences sp, String clave, int fabrica, int min, int max) {
        int v;
        try {
            v = sp.getInt(clave, fabrica);
        } catch (ClassCastException e) {   // guardado con otro tipo
            return fabrica;
        }
        return v < min || v > max ? fabrica : v;
    }

    private static String leerTexto(SharedPreferences sp, String clave) {
        try {
            return sp.getString(clave, null);
        } catch (ClassCastException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ creditos y apuestas

    /** Creditos disponibles ahora (la apuesta en juego ya esta descontada). */
    static synchronized int creditos(Context c) {
        return leerInt(prefs(c), K_CREDITOS, CREDITOS_INICIALES, 0, CREDITOS_MAX);
    }

    /** Todas las apuestas que existen, de menor a mayor: 5, 10, 25, 50 y 100. */
    static int[] apuestas() {
        return APUESTAS.clone();
    }

    /** Las apuestas que se pueden hacer ahora: las que caben en el saldo; ninguna si ya hay una apuesta en juego. */
    static synchronized int[] apuestasPermitidas(Context c) {
        int saldo = creditos(c);
        boolean libre = apuestaEnCurso(c) == 0;
        int n = 0;
        for (int i = 0; i < APUESTAS.length; i++) if (libre && APUESTAS[i] <= saldo) n++;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = APUESTAS[i];
        return out;
    }

    /** Si esa cantidad es una apuesta que se puede hacer ahora. */
    static synchronized boolean puedeApostar(Context c, int cantidad) {
        int[] ok = apuestasPermitidas(c);
        for (int i = 0; i < ok.length; i++) if (ok[i] == cantidad) return true;
        return false;
    }

    /** La apuesta de la partida en curso, o 0 si no hay ninguna. */
    static synchronized int apuestaEnCurso(Context c) {
        int a = leerInt(prefs(c), K_APUESTA, 0, 0, APUESTAS[APUESTAS.length - 1]);
        for (int i = 0; i < APUESTAS.length; i++) if (APUESTAS[i] == a) return a;
        return 0;
    }

    /**
     * Descuenta la apuesta y la deja en juego. Devuelve false, sin tocar nada, si la cantidad no es una de las
     * permitidas ahora. Quien llama debe guardar enseguida la partida ({@link #guardarPartida}); {@link #empezar}
     * hace las dos cosas de una vez.
     */
    static synchronized boolean apostar(Context c, int cantidad) {
        if (!puedeApostar(c, cantidad)) return false;
        prefs(c).edit()
                .putInt(K_CREDITOS, creditos(c) - cantidad)
                .putInt(K_APUESTA, cantidad)
                .remove(K_PARTIDA)
                .remove(K_LIBRE)
                .apply();
        return true;
    }

    /**
     * Empieza una partida: descuenta la apuesta, crea la partida contra el rival que le corresponde
     * ({@link JuegoRival#nivelDeApuesta}) con el mazo lateral elegido y la deja guardada. Devuelve null, sin tocar
     * nada, si esa apuesta no se puede hacer ahora.
     */
    static synchronized JuegoPartida empezar(Context c, int cantidad, Random azar) {
        if (!puedeApostar(c, cantidad)) return null;
        JuegoPartida p = JuegoPartida.nueva(JuegoRival.nivelDeApuesta(cantidad), mazo(c), azar);
        prefs(c).edit()
                .putInt(K_CREDITOS, creditos(c) - cantidad)
                .putInt(K_APUESTA, cantidad)
                .putString(K_PARTIDA, p.guardar())
                .remove(K_LIBRE)
                .apply();
        return p;
    }

    // ------------------------------------------------------------------ partidas sin apuesta (modo chill)

    /** El nivel del oponente en las partidas sin apuesta: el mas tranquilo. */
    static final int NIVEL_LIBRE = 0;

    /** Si la partida en curso es sin apuesta: ni se descontaron creditos al empezarla ni se ganan o pierden al acabar. */
    static synchronized boolean libre(Context c) {
        try {
            return apuestaEnCurso(c) == 0 && prefs(c).getBoolean(K_LIBRE, false);
        } catch (ClassCastException e) {   // guardado con otro tipo
            return false;
        }
    }

    /** Si hay una partida en juego, con apuesta o sin ella. */
    static synchronized boolean enJuego(Context c) {
        return apuestaEnCurso(c) != 0 || libre(c);
    }

    /**
     * Empieza una partida sin apuesta contra el oponente mas tranquilo, con el mazo lateral elegido, y la deja
     * guardada. No toca los creditos ni las partidas ganadas y perdidas. Devuelve null, sin tocar nada, si hay una
     * apuesta en juego (esa partida va antes).
     */
    static synchronized JuegoPartida empezarLibre(Context c, Random azar) {
        if (apuestaEnCurso(c) != 0) return null;
        JuegoPartida p = JuegoPartida.nueva(NIVEL_LIBRE, mazo(c), azar);
        prefs(c).edit().putBoolean(K_LIBRE, true).putString(K_PARTIDA, p.guardar()).apply();
        return p;
    }

    /**
     * Cierra la partida sin apuesta en curso (acabada o dejada): no hay cuentas que hacer. Si la que habia guardada
     * estaba acabada, cuenta para la racha; una dejada a medias, no.
     */
    static synchronized void cerrarLibre(Context c) {
        if (libre(c)) cerrarLibre(c, JuegoPartida.recuperar(leerTexto(prefs(c), K_PARTIDA)));
    }

    /**
     * Cierra {@code p}, la partida sin apuesta en curso, y en la misma edicion apunta como deja la racha. Solo se llama
     * con una partida sin apuesta abierta, y la deja cerrada: por eso cada partida cuenta una sola vez.
     */
    private static void cerrarLibre(Context c, JuegoPartida p) {
        SharedPreferences.Editor e = prefs(c).edit().remove(K_LIBRE).remove(K_PARTIDA);
        if (p != null && p.terminada() && !p.abandonada()) {
            if (p.ganador() == JuegoPartida.HUMANO) e.putInt(K_RACHA, Math.min(RACHA_MAX, racha(c) + 1));
            else if (p.ganador() == JuegoPartida.RIVAL) e.remove(K_RACHA);
        }
        e.apply();
    }

    /** Lo mas que cuenta la racha. */
    static final int RACHA_MAX = 9999;

    /**
     * Las partidas sin apuesta que el jugador lleva ganadas seguidas: una mas con cada una que gana y cero con la que
     * pierde. Ni las que se dejan a medias ni las partidas con apuesta la cambian.
     */
    static synchronized int racha(Context c) {
        return Math.min(RACHA_MAX, leerInt(prefs(c), K_RACHA, 0, 0, Integer.MAX_VALUE));
    }

    /**
     * Partida ganada: devuelve la apuesta y otro tanto de ganancia, suma una victoria y cierra la partida en curso.
     * Devuelve los creditos ingresados (0 si no habia apuesta en juego).
     */
    static synchronized int cobrar(Context c) {
        int apuesta = apuestaEnCurso(c);
        if (apuesta == 0) return 0;
        int antes = creditos(c);
        int despues = Math.min(CREDITOS_MAX, antes + 2 * apuesta);
        SharedPreferences sp = prefs(c);
        sp.edit()
                .putInt(K_CREDITOS, despues)
                .putInt(K_GANADAS, ganadas(c) + 1)
                .remove(K_APUESTA)
                .remove(K_PARTIDA)
                .apply();
        return despues - antes;
    }

    /**
     * Partida perdida o abandonada: la apuesta ya estaba descontada, asi que solo suma una derrota y cierra la
     * partida en curso. Devuelve los creditos perdidos (0 si no habia apuesta en juego).
     */
    static synchronized int perder(Context c) {
        int apuesta = apuestaEnCurso(c);
        if (apuesta == 0) return 0;
        prefs(c).edit()
                .putInt(K_PERDIDAS, perdidas(c) + 1)
                .remove(K_APUESTA)
                .remove(K_PARTIDA)
                .apply();
        return apuesta;
    }

    /**
     * Cierra las cuentas de una partida terminada: cobra si la gano el jugador y, si no, la da por perdida.
     * Devuelve lo que gano (positivo) o perdio (negativo) respecto a antes de apostar; 0 si la partida no ha
     * terminado o no habia apuesta en juego (llamarla dos veces no paga dos veces).
     */
    static synchronized int liquidar(Context c, JuegoPartida p) {
        if (p == null || !p.terminada()) return 0;
        int apuesta = apuestaEnCurso(c);
        if (apuesta == 0) {
            if (libre(c)) cerrarLibre(c, p);             // una partida sin apuesta: se cierra sin mas cuentas que la racha
            return 0;
        }
        if (p.ganador() == JuegoPartida.HUMANO) {
            cobrar(c);
            return apuesta;
        }
        perder(c);
        return -apuesta;
    }

    /** Si {@link #rescate} haria algo ahora: menos de la apuesta minima y ninguna apuesta en juego. */
    static synchronized boolean puedeRescatar(Context c) {
        return creditos(c) < APUESTA_MINIMA && apuestaEnCurso(c) == 0;
    }

    /**
     * El rescate automatico: deja el contador en {@link #CREDITOS_RESCATE} solo si el jugador no puede jugar (menos
     * de {@link #APUESTA_MINIMA} creditos y sin apuesta en juego). Devuelve si actuo.
     */
    static synchronized boolean rescate(Context c) {
        if (!puedeRescatar(c)) return false;
        prefs(c).edit().putInt(K_CREDITOS, CREDITOS_RESCATE).apply();
        return true;
    }

    // ------------------------------------------------------------------ partida en curso

    /** Guarda el estado de la partida en curso. No hace nada si no hay partida en juego (con apuesta o sin ella). */
    static synchronized void guardarPartida(Context c, JuegoPartida p) {
        if (p == null || !enJuego(c)) return;
        prefs(c).edit().putString(K_PARTIDA, p.guardar()).apply();
    }

    /**
     * La partida en curso tal como se guardo, o null si no hay. Si hay una apuesta en juego pero su partida falta,
     * no se puede leer o no es del nivel de esa apuesta, se anula y se devuelve la apuesta al jugador.
     */
    static synchronized JuegoPartida partidaEnCurso(Context c) {
        SharedPreferences sp = prefs(c);
        int apuesta = apuestaEnCurso(c);
        if (apuesta == 0) {
            if (libre(c)) {
                // Una partida sin apuesta: vale si se puede leer y es contra el oponente tranquilo; si no, se olvida
                JuegoPartida libre = JuegoPartida.recuperar(leerTexto(sp, K_PARTIDA));
                if (libre != null && libre.nivel() == NIVEL_LIBRE) return libre;
                sp.edit().remove(K_LIBRE).remove(K_PARTIDA).apply();
                return null;
            }
            if (sp.contains(K_PARTIDA) || sp.contains(K_APUESTA)) sp.edit().remove(K_PARTIDA).remove(K_APUESTA).apply();   // restos sin apuesta valida
            return null;
        }
        JuegoPartida p = JuegoPartida.recuperar(leerTexto(sp, K_PARTIDA));
        if (p != null && p.nivel() == JuegoRival.nivelDeApuesta(apuesta)) return p;
        sp.edit()
                .putInt(K_CREDITOS, Math.min(CREDITOS_MAX, creditos(c) + apuesta))
                .remove(K_APUESTA)
                .remove(K_PARTIDA)
                .apply();
        return null;
    }

    // ------------------------------------------------------------------ coleccion, tienda y mazo lateral

    /** Las cartas compradas, en el orden en que se compraron. */
    static synchronized List<JuegoCarta> compradas(Context c) {
        List<JuegoCarta> l = JuegoCarta.leerLista(leerTexto(prefs(c), K_COMPRADAS));
        if (l == null || l.size() > COMPRADAS_MAX) return new ArrayList<>();
        for (int i = 0; i < l.size(); i++) if (!l.get(i).seCompra()) return new ArrayList<>();   // una positiva "comprada": estropeado
        return l;
    }

    /** Todas las cartas del jugador, ordenadas: las diez de fabrica y las compradas. */
    static synchronized List<JuegoCarta> coleccion(Context c) {
        List<JuegoCarta> l = JuegoCarta.deFabrica();
        l.addAll(compradas(c));
        return JuegoCarta.ordenadas(l);
    }

    /** Cuantas copias de esa carta tiene el jugador. */
    static synchronized int copias(Context c, JuegoCarta carta) {
        return JuegoCarta.copias(coleccion(c), carta);
    }

    /**
     * Lo que cuesta esa carta en la tienda: {@link #PRECIO_RESTA} si resta y {@link #PRECIO_DOBLE} si es doble.
     * Las que suman no se venden (ni null): 0.
     */
    static int precio(JuegoCarta carta) {
        if (carta == null || !carta.seCompra()) return 0;
        return carta.eligeSigno() ? PRECIO_DOBLE : PRECIO_RESTA;
    }

    /** Lo que cuesta la carta mas barata de la tienda: con menos creditos no se puede comprar ninguna. */
    static int precioMinimo() {
        return Math.min(PRECIO_RESTA, PRECIO_DOBLE);
    }

    /** Si esa carta se puede comprar ahora: es negativa o doble, hay saldo para su precio y queda sitio. */
    static synchronized boolean puedeComprar(Context c, JuegoCarta carta) {
        return carta != null && carta.seCompra() && creditos(c) >= precio(carta) && compradas(c).size() < COMPRADAS_MAX;
    }

    /**
     * Compra una carta por lo que cuesta ({@link #precio}) y la anade a la coleccion (no al mazo lateral).
     * Devuelve false, sin tocar nada, si no se puede ({@link #puedeComprar}).
     */
    static synchronized boolean comprar(Context c, JuegoCarta carta) {
        if (!puedeComprar(c, carta)) return false;
        List<JuegoCarta> l = compradas(c);
        l.add(carta);
        prefs(c).edit()
                .putInt(K_CREDITOS, creditos(c) - precio(carta))
                .putString(K_COMPRADAS, JuegoCarta.codigoLista(l))
                .apply();
        return true;
    }

    /**
     * Si esas cartas valen como mazo lateral con esa coleccion: exactamente {@link JuegoPartida#MAZO_LATERAL},
     * y de cada carta no mas copias de las que hay en la coleccion.
     */
    static boolean mazoValido(List<JuegoCarta> mazo, List<JuegoCarta> coleccion) {
        if (mazo == null || coleccion == null || mazo.size() != JuegoPartida.MAZO_LATERAL) return false;
        for (int i = 0; i < mazo.size(); i++) {
            JuegoCarta carta = mazo.get(i);
            if (carta == null || JuegoCarta.copias(mazo, carta) > JuegoCarta.copias(coleccion, carta)) return false;
        }
        return true;
    }

    /** El mazo lateral elegido (diez cartas, ordenadas); el de fabrica si no se eligio ninguno o el guardado no vale. */
    static synchronized List<JuegoCarta> mazo(Context c) {
        List<JuegoCarta> l = JuegoCarta.leerLista(leerTexto(prefs(c), K_MAZO));
        if (!mazoValido(l, coleccion(c))) return JuegoCarta.deFabrica();
        return JuegoCarta.ordenadas(l);
    }

    /**
     * Elige el mazo lateral para las proximas partidas (la que este en curso sigue con su mano). Devuelve false,
     * sin tocar nada, si no es un mazo valido ({@link #mazoValido}).
     */
    static synchronized boolean ponerMazo(Context c, List<JuegoCarta> mazo) {
        if (!mazoValido(mazo, coleccion(c))) return false;
        prefs(c).edit().putString(K_MAZO, JuegoCarta.codigoLista(JuegoCarta.ordenadas(mazo))).apply();
        return true;
    }

    // ------------------------------------------------------------------ tableros

    /**
     * Los tableros de la mesa. El clasico viene de fabrica; el vintage y el zen se compran en la tienda, una sola
     * vez, y desde entonces se elige cualquiera de los que se tienen para las partidas con apuesta. (El modo zen no
     * mira esta eleccion: su mesa es siempre la suya.)
     */
    static final int TABLERO_CLASICO = 0, TABLERO_VINTAGE = 1, TABLERO_ZEN = 2;
    /** Cuantos tableros hay. */
    static final int TABLEROS = 3;
    /** Lo que cuesta en la tienda cada tablero que se vende. */
    static final int PRECIO_VINTAGE = 400, PRECIO_ZEN = 600;

    /** Lo que cuesta ese tablero en la tienda; el clasico no se vende (ni uno que no existe): 0. */
    static int precioTablero(int tablero) {
        return tablero == TABLERO_VINTAGE ? PRECIO_VINTAGE : tablero == TABLERO_ZEN ? PRECIO_ZEN : 0;
    }

    /** Si el jugador tiene ese tablero: el clasico siempre, los otros si los compro. */
    static synchronized boolean tieneTablero(Context c, int tablero) {
        if (tablero == TABLERO_CLASICO) return true;
        if (tablero != TABLERO_VINTAGE && tablero != TABLERO_ZEN) return false;
        return (leerInt(prefs(c), K_TABLEROS, 0, 0, TODOS_LOS_TABLEROS) & (1 << tablero)) != 0;
    }

    /** Si ese tablero se puede comprar ahora: se vende, no se tiene ya y hay saldo para su precio. */
    static synchronized boolean puedeComprarTablero(Context c, int tablero) {
        return precioTablero(tablero) > 0 && !tieneTablero(c, tablero) && creditos(c) >= precioTablero(tablero);
    }

    /**
     * Compra ese tablero por lo que cuesta ({@link #precioTablero}) y lo deja puesto. Devuelve false, sin tocar
     * nada, si no se puede ({@link #puedeComprarTablero}).
     */
    static synchronized boolean comprarTablero(Context c, int tablero) {
        if (!puedeComprarTablero(c, tablero)) return false;
        int tengo = leerInt(prefs(c), K_TABLEROS, 0, 0, TODOS_LOS_TABLEROS) & TODOS_LOS_TABLEROS;
        prefs(c).edit()
                .putInt(K_CREDITOS, creditos(c) - precioTablero(tablero))
                .putInt(K_TABLEROS, tengo | (1 << tablero))
                .putInt(K_TABLERO, tablero)
                .apply();
        return true;
    }

    /** El tablero elegido para las partidas con apuesta; el clasico si no se eligio ninguno o el guardado no se tiene. */
    static synchronized int tablero(Context c) {
        int t = leerInt(prefs(c), K_TABLERO, TABLERO_CLASICO, 0, TABLEROS - 1);
        return tieneTablero(c, t) ? t : TABLERO_CLASICO;
    }

    /** Elige el tablero de las partidas con apuesta. Devuelve false, sin tocar nada, si no se tiene. */
    static synchronized boolean ponerTablero(Context c, int tablero) {
        if (!tieneTablero(c, tablero)) return false;
        prefs(c).edit().putInt(K_TABLERO, tablero).apply();
        return true;
    }

    // ------------------------------------------------------------------ estadisticas

    /** Partidas ganadas. */
    static synchronized int ganadas(Context c) {
        return leerInt(prefs(c), K_GANADAS, 0, 0, Integer.MAX_VALUE - 1);
    }

    /** Partidas perdidas (las abandonadas tambien cuentan). */
    static synchronized int perdidas(Context c) {
        return leerInt(prefs(c), K_PERDIDAS, 0, 0, Integer.MAX_VALUE - 1);
    }

    // ------------------------------------------------------------------ sonido

    /**
     * Si el sonido del juego esta encendido. De fabrica lo esta; un valor guardado que no se entiende, tambien. El
     * modo chill lleva su propio interruptor, que de fabrica esta apagado: encenderlo o apagarlo alli no cambia el
     * del juego normal, y al reves.
     */
    static synchronized boolean sonido(Context c) {
        boolean chill = chill(c);
        try {
            return chill ? prefs(c).getBoolean(K_SONIDO_CHILL, false) : prefs(c).getBoolean(K_SONIDO, true);
        } catch (ClassCastException e) {   // guardado con otro tipo
            return !chill;
        }
    }

    /** Enciende o apaga el sonido del juego (el del modo que este puesto). */
    static synchronized void ponerSonido(Context c, boolean encendido) {
        prefs(c).edit().putBoolean(chill(c) ? K_SONIDO_CHILL : K_SONIDO, encendido).apply();
    }

    // ------------------------------------------------------------------ modo chill

    /** Si el modo chill esta encendido: sin apuestas, con poca luz y sin prisas. De fabrica, apagado. */
    static synchronized boolean chill(Context c) {
        try {
            return prefs(c).getBoolean(K_CHILL, false);
        } catch (ClassCastException e) {   // guardado con otro tipo
            return false;
        }
    }

    /** Enciende o apaga el modo chill. */
    static synchronized void ponerChill(Context c, boolean encendido) {
        prefs(c).edit().putBoolean(K_CHILL, encendido).apply();
    }

    /** Borra todo lo del juego: vuelve a los datos de fabrica. */
    static synchronized void borrarTodo(Context c) {
        prefs(c).edit().clear().apply();
    }
}
