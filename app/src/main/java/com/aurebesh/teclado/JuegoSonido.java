package com.aurebesh.teclado;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * Los sonidos del juego: efectos cortos (sin musica) para lo que pasa en la mesa y en la tienda.
 *
 * <p>La mesa y la tienda solo llaman aqui; que suena, cuando y si esta apagado se decide en esta clase.
 *
 * <p><b>Los efectos.</b> Trece WAV cortos en {@code res/raw/juego_*.wav}, sintetizados por
 * {@code tools/build_sonidos_juego.py} (golpes sordos y notas graves y redondas: sobrios y flojos a proposito).
 * Suenan con un {@link SoundPool} de uso "juego", es decir, por el volumen multimedia, y hasta {@link #VOCES} a la
 * vez. No se cargan al abrir la app: se cargan la primera vez que la pagina del juego queda a la vista con el
 * sonido encendido (o, si no, al pedir el primer efecto), y se sueltan al destruirse la actividad
 * ({@link #liberar(Activity)}).
 *
 * <p><b>Cuando suena.</b> Solo con el sonido encendido (el interruptor del vestibulo, que se guarda con los datos
 * del juego: {@link JuegoBanco#sonido}) y con la pagina del juego a la vista ({@link #aLaVista}): en la pagina de
 * ajustes o con la app en segundo plano no suena nada, lo que estuviera sonando se corta y no queda nada programado.
 *
 * <p><b>Sin pisarse.</b> {@link #tocar} suena en el acto (un toque, una compra, un "no se puede").
 * {@link #eventos} traduce lo que acaba de pasar en la mesa y, cuando llegan varias cosas en la misma lista (la
 * carta que llega, pasarse y el fin de la ronda), las separa {@link #ESPACIO} ms: la primera suena ya y las demas
 * esperan su turno. Un fin de partida hace callar al fin de ronda que llega con el. Si aun quedan sonidos esperando
 * cuando llega otra lista, se ponen detras y, de amontonarse mas de {@link #COLA_MAX}, se quedan los mas importantes.
 *
 * <p><b>Para que no cansen.</b> Lo que mas se repite en una partida ({@link #frecuente}: la carta de cada turno,
 * los botones, el "no se puede") no suena dos veces igual: cada vez sale un pelo mas flojo o mas fuerte y un pelo
 * mas grave o mas agudo ({@link #FUERZA_MIN}, {@link #RITMO_MIN}, {@link #RITMO_MAX}). Y con "Solo lo importante"
 * ({@link #discreto}, el segundo interruptor del vestibulo) eso mismo no suena en absoluto.
 *
 * <p>Todo ocurre en el hilo principal. Lo ultimo que se ha mandado sonar queda apuntado en {@link #registro} (con
 * su hora), que es lo que miran las pruebas: asi no dependen de que haya un altavoz.
 */
final class JuegoSonido {

    private JuegoSonido() {}

    /** Cada sonido: una carta del mazo que llega, una carta de mano jugada, plantarse, clavar 20, pasarse... */
    static final int CARTA = 0, MANO = 1, PLANTARSE = 2, VEINTE = 3, PASADO = 4, RONDA_GANADA = 5, RONDA_PERDIDA = 6,
            EMPATE = 7, PARTIDA_GANADA = 8, PARTIDA_PERDIDA = 9, TOQUE = 10, COMPRA = 11, NO = 12;
    static final int CUANTOS = 13;

    /** Ms entre dos sonidos que llegan juntos en la misma lista de eventos. */
    static final long ESPACIO = 300;
    /** Sonidos que pueden estar esperando turno; si se amontonan mas, se quedan los mas importantes. */
    static final int COLA_MAX = 3;
    /** Efectos que pueden sonar a la vez. */
    static final int VOCES = 4;
    /** Cuanto puede esperar, en ms, un efecto pedido mientras los sonidos aun se estaban cargando. */
    static final long ESPERA_MAX = 600;
    /** Entre que valores cambia, cada vez, la fuerza y la velocidad (el tono) de lo que mas se repite. */
    static final float FUERZA_MIN = 0.80f, RITMO_MIN = 0.97f, RITMO_MAX = 1.03f;
    /** Cuantos sonidos recuerda {@link #registro}. */
    static final int REGISTRO_MAX = 64;

    /** El archivo de cada efecto, en el orden de las constantes. */
    private static final int[] RECURSOS = {R.raw.juego_carta, R.raw.juego_mano, R.raw.juego_plantarse, R.raw.juego_veinte,
            R.raw.juego_pasado, R.raw.juego_ronda_ganada, R.raw.juego_ronda_perdida, R.raw.juego_empate,
            R.raw.juego_partida_ganada, R.raw.juego_partida_perdida, R.raw.juego_toque, R.raw.juego_compra, R.raw.juego_no};
    /** Lo importante que es cada efecto cuando hay que elegir: el fin de la partida, lo que mas; la carta que llega, lo que menos. */
    private static final int[] PESO = {0, 1, 2, 3, 3, 4, 4, 4, 5, 5, 0, 0, 0};

    /** Un sonido que se mando sonar: cual y cuando ({@link SystemClock#uptimeMillis}). */
    static final class Sonado {
        final int cual;
        final long cuando;

        Sonado(int cual, long cuando) {
            this.cual = cual;
            this.cuando = cuando;
        }

        @Override public String toString() { return nombre(cual) + "@" + cuando; }
    }

    private static final java.util.Random azar = new java.util.Random();
    private static SoundPool pool;
    private static boolean sinPool;                          // no se pudo crear: no se reintenta hasta liberar()
    private static final int[] muestra = new int[CUANTOS];   // el id de SoundPool de cada efecto
    private static final boolean[] lista = new boolean[CUANTOS];   // ya esta cargado y puede sonar
    private static final int[] voces = new int[VOCES];       // lo ultimo lanzado, para poder cortarlo
    private static int voz;
    private static int espera = -1;                          // efecto pedido cuando aun se estaba cargando
    private static long esperaDesde;

    private static boolean aLaVista;                         // la pagina del juego esta en pantalla
    private static WeakReference<Activity> duena;            // la actividad que la tiene en pantalla
    private static Context app;                              // para la cola: el contexto de la aplicacion
    private static Handler reloj;
    private static final List<Integer> cola = new ArrayList<>();   // lo que espera turno, en orden
    private static long turnoA;                              // cuando le toca al siguiente de la cola
    private static final List<Sonado> registro = new ArrayList<>();

    // ------------------------------------------------------------------ lo que usan las pantallas

    /** Hace sonar ese efecto ahora (si el sonido del juego esta encendido y el juego a la vista). */
    static void tocar(Context c, int cual) {
        if (cual < 0 || cual >= CUANTOS || !puede(c)) return;
        if (frecuente(cual) && discreto(c)) return;
        sonar(c, cual);
    }

    /**
     * Los efectos que mas se repiten en una partida (la carta que llega en cada turno, los botones, el "no se
     * puede"). Con "solo lo importante" no suenan: es lo que acaba cansando en una sesion larga.
     */
    static boolean frecuente(int cual) {
        return cual == CARTA || cual == TOQUE || cual == NO;
    }

    /** Si se ha pedido "solo lo importante" (el segundo interruptor del vestibulo; de fabrica, no). */
    static boolean discreto(Context c) {
        return JuegoBanco.sonidoDiscreto(c);
    }

    static void ponerDiscreto(Context c, boolean si) {
        JuegoBanco.ponerSonidoDiscreto(c, si);
    }

    /** Lo que acaba de pasar en la mesa, en orden: suena lo que corresponda a cada cosa, sin pisarse. */
    static void eventos(Context c, List<JuegoPartida.Evento> ev) {
        if (ev == null || ev.isEmpty() || !puede(c)) return;
        int[] tanda = traducir(ev);
        if (discreto(c)) {                                   // solo lo importante: fuera lo que mas se repite
            int n = 0;
            for (int i = 0; i < tanda.length; i++) if (!frecuente(tanda[i])) tanda[n++] = tanda[i];
            tanda = java.util.Arrays.copyOf(tanda, n);
        }
        if (tanda.length == 0) return;
        app = c.getApplicationContext();
        long ahora = SystemClock.uptimeMillis();
        boolean libre = cola.isEmpty();
        for (int i = 0; i < tanda.length; i++) cola.add(tanda[i]);
        recortar();
        Handler h = reloj();
        h.removeCallbacks(turno);
        if (libre) turno.run();                              // nada esperaba: el primero suena ya, con lo que se ve
        else h.postAtTime(turno, Math.max(ahora, Math.min(turnoA, ahora + ESPACIO)));
    }

    /**
     * Los efectos que corresponden a esos eventos, en orden: la carta robada, la carta de mano, plantarse (o clavar
     * 20), pasarse y el final de la ronda segun quien la gano; con un fin de partida en la lista, el de la partida
     * en vez del de la ronda. El principio de una ronda, terminar el turno y llenar la mesa no suenan.
     */
    static int[] traducir(List<JuegoPartida.Evento> ev) {
        boolean finPartida = false;
        for (int i = 0; i < ev.size(); i++) if (ev.get(i).tipo == JuegoPartida.Evento.FIN_PARTIDA) finPartida = true;
        int[] out = new int[ev.size()];
        int n = 0;
        for (int i = 0; i < ev.size(); i++) {
            JuegoPartida.Evento e = ev.get(i);
            switch (e.tipo) {
                case JuegoPartida.Evento.ROBO:
                    out[n++] = CARTA;
                    break;
                case JuegoPartida.Evento.CARTA:
                    out[n++] = MANO;
                    break;
                case JuegoPartida.Evento.PLANTADO:
                    out[n++] = e.valor == 1 ? VEINTE : PLANTARSE;
                    break;
                case JuegoPartida.Evento.PASADO:
                    out[n++] = PASADO;
                    break;
                case JuegoPartida.Evento.FIN_RONDA:
                    if (!finPartida) {
                        out[n++] = e.jugador == JuegoPartida.HUMANO ? RONDA_GANADA
                                : e.jugador == JuegoPartida.RIVAL ? RONDA_PERDIDA : EMPATE;
                    }
                    break;
                case JuegoPartida.Evento.FIN_PARTIDA:
                    out[n++] = e.jugador == JuegoPartida.HUMANO ? PARTIDA_GANADA : PARTIDA_PERDIDA;
                    break;
                default:
                    break;
            }
        }
        int[] justo = new int[n];
        System.arraycopy(out, 0, justo, 0, n);
        return justo;
    }

    /** Si el sonido del juego esta encendido (el interruptor del vestibulo; de fabrica, si). */
    static boolean encendido(Context c) {
        return JuegoBanco.sonido(c);
    }

    /**
     * Enciende o apaga el sonido del juego y lo deja guardado. Al apagarlo calla lo que sonaba y lo que esperaba
     * turno; al encenderlo con el juego a la vista, prepara los efectos y suena un toque de confirmacion.
     */
    static void encender(Activity a, boolean si) {
        JuegoBanco.ponerSonido(a, si);
        if (!si) {
            callar();
            espera = -1;
            cortar();
        } else if (aLaVista) {
            cargar(a);
        }
        volumen(a, si && aLaVista);
        if (si && puede(a)) sonar(a, TOQUE);                 // se oye que funciona, tambien con "solo lo importante"
    }

    /**
     * La pagina del juego pasa a estar a la vista o deja de estarlo (otra pagina de la app o la app en segundo
     * plano). A la vista y con el sonido encendido, los efectos se cargan (la primera vez) y las teclas de volumen
     * mueven el volumen multimedia; fuera de la vista se corta lo que sonaba y no queda nada programado.
     */
    static void aLaVista(Activity a, boolean si) {
        if (!si && deOtra(a)) {                              // otra actividad tiene ya el juego en pantalla: su sonido no se toca
            volumen(a, false);
            return;
        }
        aLaVista = si;
        duena = si ? new WeakReference<>(a) : null;
        if (si) {
            if (encendido(a)) cargar(a);
        } else {
            callar();
            espera = -1;
            cortar();
        }
        volumen(a, si && encendido(a));
    }

    /** Olvida lo que esperaba turno: al salir de una pantalla del juego no queda ningun sonido programado. */
    static void callar() {
        cola.clear();
        if (reloj != null) reloj.removeCallbacks(turno);
    }

    /**
     * Esa actividad se destruye: se sueltan los efectos cargados, salvo que otra actividad de la app tenga ahora
     * mismo el juego en pantalla (los esta usando ella). La proxima vez que hagan falta se vuelven a cargar.
     */
    static void liberar(Activity a) {
        if (deOtra(a)) return;
        liberar();
    }

    /** Suelta los efectos cargados y lo olvida todo: como recien abierta la app. */
    static void liberar() {
        callar();
        espera = -1;
        aLaVista = false;
        duena = null;
        SoundPool p = pool;
        pool = null;
        sinPool = false;
        for (int i = 0; i < CUANTOS; i++) {
            muestra[i] = 0;
            lista[i] = false;
        }
        for (int i = 0; i < VOCES; i++) voces[i] = 0;
        if (p != null) {
            try {
                p.release();
            } catch (RuntimeException e) {
                // ya estaba suelto
            }
        }
    }

    // ------------------------------------------------------------------ por dentro

    /** True si el juego esta a la vista en una actividad que no es esa. */
    private static boolean deOtra(Activity a) {
        Activity otra = duena == null ? null : duena.get();
        return aLaVista && otra != null && otra != a;
    }

    private static boolean puede(Context c) {
        return c != null && aLaVista && encendido(c);
    }

    private static Handler reloj() {
        if (reloj == null) reloj = new Handler(Looper.getMainLooper());
        return reloj;
    }

    /** El siguiente de la cola; si quedan mas, se cita a si mismo para dentro de {@link #ESPACIO} ms. */
    private static final Runnable turno = new Runnable() {
        @Override public void run() {
            if (cola.isEmpty()) return;
            if (!puede(app)) {                               // apagado o fuera de la vista mientras esperaba
                callar();
                return;
            }
            sonar(app, cola.remove(0));
            if (!cola.isEmpty()) {
                turnoA = SystemClock.uptimeMillis() + ESPACIO;
                reloj().postAtTime(turno, turnoA);
            }
        }
    };

    /** Con mas de {@link #COLA_MAX} esperando, quita los menos importantes (de dos iguales, el mas antiguo). */
    private static void recortar() {
        while (cola.size() > COLA_MAX) {
            int menos = 0;
            for (int i = 1; i < cola.size(); i++) if (PESO[cola.get(i)] < PESO[cola.get(menos)]) menos = i;
            cola.remove(menos);
        }
    }

    /** Manda sonar el efecto: lo apunta en el registro y, si ya esta cargado, lo lanza; si no, lo deja a la espera. */
    private static void sonar(Context c, int cual) {
        long ahora = SystemClock.uptimeMillis();
        registro.add(new Sonado(cual, ahora));
        while (registro.size() > REGISTRO_MAX) registro.remove(0);
        try {
            cargar(c);
            if (pool == null) return;
            if (lista[cual]) {
                lanzar(cual);
            } else {                                         // aun se esta cargando: sonara al acabar, si es pronto
                espera = cual;
                esperaDesde = ahora;
            }
        } catch (RuntimeException e) {
            // el sonido nunca debe tumbar el juego
        }
    }

    private static void lanzar(int cual) {
        // Lo que se repite no suena dos veces igual: un pelo mas flojo o mas fuerte, un pelo mas grave o mas agudo.
        // El mismo golpe identico cien veces seguidas es lo que mas cansa
        float fuerza = 1f, ritmo = 1f;
        if (frecuente(cual) || cual == MANO) {
            fuerza = FUERZA_MIN + (1f - FUERZA_MIN) * azar.nextFloat();
            ritmo = RITMO_MIN + (RITMO_MAX - RITMO_MIN) * azar.nextFloat();
        }
        int s = pool.play(muestra[cual], fuerza, fuerza, PESO[cual] + 1, 0, ritmo);
        if (s != 0) {
            voces[voz] = s;
            voz = (voz + 1) % VOCES;
        }
    }

    /** Corta lo que este sonando. */
    private static void cortar() {
        SoundPool p = pool;
        for (int i = 0; i < VOCES; i++) {
            if (voces[i] != 0 && p != null) {
                try {
                    p.stop(voces[i]);
                } catch (RuntimeException e) {
                    // esa voz ya habia acabado
                }
            }
            voces[i] = 0;
        }
    }

    /** Crea el SoundPool y pide cargar los trece efectos, si no estaba hecho ya. */
    private static void cargar(Context c) {
        if (pool != null || sinPool) return;
        try {
            Context ctx = c.getApplicationContext();
            AudioAttributes atributos = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)                         // suena por el volumen multimedia
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            final SoundPool p = new SoundPool.Builder().setMaxStreams(VOCES).setAudioAttributes(atributos).build();
            p.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                @Override public void onLoadComplete(SoundPool sp, int id, int estado) { cargado(sp, id, estado); }
            });
            pool = p;
            for (int i = 0; i < CUANTOS; i++) {
                lista[i] = false;
                muestra[i] = p.load(ctx, RECURSOS[i], 1);
            }
        } catch (RuntimeException e) {
            SoundPool p = pool;
            pool = null;
            sinPool = true;                                  // sin sonido, pero el juego sigue
            if (p != null) {
                try {
                    p.release();
                } catch (RuntimeException e2) {
                    // nada que soltar
                }
            }
        }
    }

    /** Un efecto ha terminado de cargarse: ya puede sonar; y si era el que se habia pedido hace nada, suena ahora. */
    private static void cargado(SoundPool sp, int id, int estado) {
        if (sp != pool || estado != 0) return;
        for (int i = 0; i < CUANTOS; i++) {
            if (muestra[i] != id) continue;
            lista[i] = true;
            if (espera == i) {
                espera = -1;
                if (aLaVista && SystemClock.uptimeMillis() - esperaDesde <= ESPERA_MAX) {
                    try {
                        lanzar(i);
                    } catch (RuntimeException e) {
                        // el sonido nunca debe tumbar el juego
                    }
                }
            }
        }
    }

    /** Con el juego a la vista y el sonido encendido, las teclas de volumen de esa actividad mueven el volumen multimedia. */
    private static void volumen(Activity a, boolean delJuego) {
        try {
            a.setVolumeControlStream(delJuego ? AudioManager.STREAM_MUSIC : AudioManager.USE_DEFAULT_STREAM_TYPE);
        } catch (RuntimeException e) {
            // sin ventana: nada que ajustar
        }
    }

    // ------------------------------------------------------------------ para las pruebas

    /** Lo ultimo que se mando sonar, del mas antiguo al mas reciente (hasta {@link #REGISTRO_MAX}). */
    static List<Sonado> registro() {
        return new ArrayList<>(registro);
    }

    /** Vacia el registro. */
    static void olvidar() {
        registro.clear();
    }

    /** Cuantos sonidos esperan turno ahora mismo. */
    static int enCola() {
        return cola.size();
    }

    /** True si los efectos estan pedidos al SoundPool (cargados o cargandose). */
    static boolean cargado() {
        return pool != null;
    }

    /** True si la pagina del juego esta a la vista para el sonido. */
    static boolean visible() {
        return aLaVista;
    }

    /** El SoundPool en uso, o null si no hay efectos cargados. */
    static SoundPool pool() {
        return pool;
    }

    /** El recurso ({@code R.raw}) de ese efecto. */
    static int recurso(int cual) {
        return RECURSOS[cual];
    }

    /** El nombre de ese efecto, como el de su archivo sin "juego_". */
    static String nombre(int cual) {
        String[] nombres = {"carta", "mano", "plantarse", "veinte", "pasado", "ronda_ganada", "ronda_perdida", "empate",
                "partida_ganada", "partida_perdida", "toque", "compra", "no"};
        return cual >= 0 && cual < nombres.length ? nombres[cual] : "?";
    }
}
