package com.aurebesh.teclado;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Utiles de las pruebas de la interfaz del juego (no es una clase de pruebas): llegar al paginador y a la pagina
 * del juego, dejar pasar el tiempo de las pausas de la mesa, arrastrar con el dedo, preparar una partida con las
 * manos y los robos decididos de antemano y sacar capturas de la actividad entera.
 */
final class JuegoVistaArnes {
    private JuegoVistaArnes() {}

    static final int H = JuegoPartida.HUMANO;
    static final int R = JuegoPartida.RIVAL;

    static void idle() { ShadowLooper.shadowMainLooper().idle(); }

    /** Deja pasar ese tiempo de reloj (animaciones y pausas de la mesa) y lo que quede encolado. */
    static void pasar(long ms) {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(ms));
        idle();
    }

    /** El paginador que envuelve el contenido de la ventana. */
    static JuegoPaginador paginador(Activity a) {
        return (JuegoPaginador) a.findViewById(android.R.id.content).getParent();
    }

    /** Va a la pagina del juego sin animacion y devuelve su pantalla. */
    static JuegoPantalla alJuego(Activity a) {
        JuegoPaginador pg = paginador(a);
        pg.irA(JuegoPaginador.JUEGO, false);
        idle();
        return pg.juego();
    }

    /** Deja correr la mesa hasta que le toque al jugador, salga el cartel o la partida acabe. */
    static void hastaJugador(JuegoMesa mesa) {
        for (int i = 0; i < 400; i++) {
            if (mesa.partida().esperaHumano() || mesa.cartelVisible()) {
                pasar(400);                              // la animacion de la ultima carta
                return;
            }
            pasar(100);
        }
        throw new AssertionError("la mesa no avanza");
    }

    /**
     * Deja guardada una partida recien empezada con esa apuesta, esas manos y esos primeros robos (como
     * {@link JuegoArnes#amanar}); la mesa la abre despues con "Continuar partida" o {@code mostrar(MESA)}.
     */
    static void prepararPartida(Application app, int apuesta, String manoHumano, String manoRival, int[] robosHumano, int[] robosRival) {
        JuegoPartida p = JuegoBanco.empezar(app, apuesta, new Random(7));
        if (p == null) throw new AssertionError("no se pudo apostar " + apuesta);
        p.avanzar();
        JuegoPartida q = JuegoArnes.amanar(p, manoHumano, manoRival, robosHumano, robosRival);
        JuegoBanco.guardarPartida(app, q);
    }

    // ------------------------------------------------------------------ arbol de vistas

    static void recoger(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recoger(g.getChildAt(i), out);
        }
    }

    static List<View> todas(View raiz) {
        List<View> out = new ArrayList<>();
        recoger(raiz, out);
        return out;
    }

    static boolean visible(View v) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
            if (p.getVisibility() != View.VISIBLE) return false;
        }
        return true;
    }

    /** Primera vista visible bajo {@code raiz} cuyo texto es exactamente ese, o null. */
    static TextView conTexto(View raiz, String s) {
        for (View v : todas(raiz)) {
            if (v instanceof TextView && visible(v) && s.contentEquals(((TextView) v).getText())) return (TextView) v;
        }
        return null;
    }

    /** True si bajo {@code raiz} hay algun texto visible que contiene ese trozo. */
    static boolean hayTexto(View raiz, String trozo) {
        for (View v : todas(raiz)) {
            if (v instanceof TextView && visible(v) && ((TextView) v).getText().toString().contains(trozo)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ dedo

    /** Arrastra el dedo sobre {@code v} de (x0, y0) a (x1, y1) en {@code pasos} movimientos, durante {@code ms}. */
    static void arrastrar(View v, float x0, float y0, float x1, float y1, int pasos, long ms) {
        long t0 = SystemClock.uptimeMillis();
        enviar(v, MotionEvent.ACTION_DOWN, t0, t0, x0, y0);
        for (int i = 1; i <= pasos; i++) {
            float f = i / (float) pasos;
            enviar(v, MotionEvent.ACTION_MOVE, t0, t0 + ms * i / pasos, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f);
        }
        enviar(v, MotionEvent.ACTION_UP, t0, t0 + ms, x1, y1);
        idle();
    }

    static void enviar(View v, int accion, long t0, long t, float x, float y) {
        MotionEvent e = MotionEvent.obtain(t0, t, accion, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }

    /** Lo que dura un toque corto, en ms: de bajar el dedo a subirlo. */
    static final long TOQUE_MS = 60;

    /**
     * Un toque de dedo de verdad en ese punto de la ventana (px de la actividad): baja, {@link #TOQUE_MS} despues
     * sube, y se da el clic. A diferencia de {@code performClick()}, llega a lo que haya EN ESE PUNTO en ese momento,
     * como en un telefono. Devuelve la hora ({@code uptimeMillis}) a la que bajo el dedo.
     */
    static long tocar(Activity a, float x, float y) {
        View raiz = a.getWindow().getDecorView();
        long t0 = SystemClock.uptimeMillis();
        enviar(raiz, MotionEvent.ACTION_DOWN, t0, t0, x, y);
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(TOQUE_MS));
        enviar(raiz, MotionEvent.ACTION_UP, t0, SystemClock.uptimeMillis(), x, y);
        idle();                                          // el clic no se da al subir el dedo: va en un mensaje aparte
        return t0;
    }

    /** Un toque de dedo en ese punto de una vista: {@code fx} y {@code fy}, de 0 a 1, a lo ancho y a lo alto. */
    static long tocar(Activity a, View v, float fx, float fy) {
        android.graphics.Rect r = JuegoMedidasArnes.enPantalla(v);
        return tocar(a, r.left + r.width() * fx, r.top + r.height() * fy);
    }

    /**
     * Un toque doble: dos toques de dedo en el MISMO punto de la ventana. Tras el primero se dispone la pantalla (lo
     * que haya hecho aparecer ya esta en su sitio) y el segundo baja {@code entre} ms despues de subir el primero;
     * cae, por tanto, en lo que haya ahora bajo el dedo, que puede no ser lo que se toco primero. Los fotogramas van
     * parados mientras dura, para que entre los dos toques pase ese tiempo y no el de las animaciones que el primero
     * ponga en marcha. Devuelve la hora ({@code uptimeMillis}) a la que bajo el dedo la segunda vez.
     */
    static long tocarDosVeces(Activity a, float x, float y, long entre) {
        boolean parado = org.robolectric.shadows.ShadowChoreographer.isPaused();
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        try {
            long sube = tocar(a, x, y) + TOQUE_MS;
            disponer(a);
            long falta = sube + entre - SystemClock.uptimeMillis();
            if (falta < 0) throw new AssertionError("entre los dos toques ya han pasado " + (entre - falta) + " ms: mas de los " + entre + " pedidos");
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(falta));
            return tocar(a, x, y);
        } finally {
            org.robolectric.shadows.ShadowChoreographer.setPaused(parado);
        }
    }

    /** Lo mismo, en ese punto de una vista (donde este al dar el primer toque). */
    static long tocarDosVeces(Activity a, View v, float fx, float fy, long entre) {
        android.graphics.Rect r = JuegoMedidasArnes.enPantalla(v);
        return tocarDosVeces(a, r.left + r.width() * fx, r.top + r.height() * fy, entre);
    }

    // ------------------------------------------------------------------ capturas

    /** Mide y dispone la actividad entera al tamano de su pantalla (dos veces: la segunda recoge rellenos pedidos). */
    static void disponer(Activity a) {
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        View raiz = a.getWindow().getDecorView();
        for (int i = 0; i < 2; i++) {
            raiz.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.EXACTLY));
            raiz.layout(0, 0, dm.widthPixels, dm.heightPixels);
            idle();
        }
    }

    static Bitmap foto(Activity a) {
        disponer(a);
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        Bitmap b = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(b));
        return b;
    }

    static void guardar(Bitmap b, String nombre) throws Exception {
        File out = new File(System.getProperty("fotos.dir", "target/fotos-juego"), nombre);
        out.getParentFile().mkdirs();
        try (FileOutputStream fos = new FileOutputStream(out)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        System.out.println("FOTO " + out.getAbsolutePath() + " " + b.getWidth() + "x" + b.getHeight());
    }
}
