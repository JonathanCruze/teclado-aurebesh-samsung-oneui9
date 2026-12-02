package com.aurebesh.teclado;

import android.app.Application;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Las mejoras del deslizado posteriores a la 2.8, una por una y con casos concretos: la cola de la lista, los nombres propios,
 * empezar o acabar en la tecla vecina, las palabras largas, el contexto de la palabra anterior, los titubeos y los
 * casos limite del gesto en la vista (soltar fuera, primer trazo, mayusculas, toque con deriva). En cada una se
 * comprueba tambien que el reconocedor como estaba en la 2.8 ({@link SwipeDecoder#comoLa28}) no lo hacia.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlideMejorasTest {

    private Application app;
    private float dp;
    private AurebeshKeyboardView kb;
    private SwipeDecoder.Geometry g;
    private Dictionary d;
    private Bigrams bg;
    private SwipeDecoder ahora, antes;

    @Before
    public void setUp() throws Exception {
        app = (Application) RuntimeEnvironment.getApplication();
        dp = app.getResources().getDisplayMetrics().density;
        kb = GlideBancoTest.view(app, "es");
        g = kb.glideGeometry();
        d = Dictionary.get(app, "es");
        bg = Bigrams.get(app, "es");
        ahora = new SwipeDecoder(d, g);
        antes = new SwipeDecoder(d, g, d.coreSize() + 40000);
        antes.comoLa28();
    }

    private static List<String> dec(SwipeDecoder s, TrazoDedo.Trazo t) { return s.decode(t.x, t.y, t.t, t.n); }

    private TrazoDedo.Trazo limpio(String w) { return TrazoDedo.trazo(g, dp, w, TrazoDedo.Perfil.limpio(), new Random(1)); }

    private static boolean first(List<String> got, String w) { return !got.isEmpty() && GlideBancoTest.sameWord(got.get(0), w); }

    private static boolean top3(List<String> got, String w) {
        for (int i = 0; i < Math.min(3, got.size()); i++) if (GlideBancoTest.sameWord(got.get(i), w)) return true;
        return false;
    }

    @Test
    public void laColaDeLaListaSeDesliza() {
        String[] words = {"tianguis", "jitomate", "apapachar", "pozole", "elote"};
        int ok = 0;
        for (String w : words) {
            assertTrue(w + " es de la cola que la 2.8 no indexaba", d.rankOf(w) >= d.coreSize() + 40000);
            List<String> got = dec(ahora, limpio(w));
            System.out.println("MEJORAS cola " + d.rankOf(w) + " -> " + got.size() + (first(got, w) ? " ok" : " no"));
            if (first(got, w)) ok++;
            assertTrue(w + " sale escrita o en la cinta: " + got, got.contains(w));
            assertFalse(w + " no salia en la 2.8", dec(antes, limpio(w)).contains(w));
        }
        assertTrue("a la primera al menos 4 de 5: " + ok, ok >= 4);
    }

    @Test
    public void losNombresPropiosSeDeslizan() {
        String[] names = {"Guadalajara", "Oaxaca", "Ximena", "Querétaro", "Veracruz", "Gerardo"};
        int ok = 0;
        for (String w : names) {
            assertEquals(w + " no esta en la lista de palabras", -1, d.rankOf(w.toLowerCase(java.util.Locale.ROOT)));
            List<String> got = dec(ahora, limpio(w));
            if (first(got, w)) ok++;
            assertTrue(w + " entre las tres primeras: " + got, top3(got, w));
            assertFalse(w + " no salia en la 2.8", top3(dec(antes, limpio(w)), w));
        }
        assertTrue("a la primera al menos 5 de 6: " + ok, ok >= 5);
        // sale en minusculas y con su tilde: la caja se la pone el servicio (Dictionary.canonical)
        assertEquals("querétaro", dec(ahora, limpio("Querétaro")).get(0));
        assertEquals("Querétaro", d.canonical("querétaro"));
    }

    @Test
    public void empezarOAcabarEnLaTeclaVecina() {
        // "gracias" empezando en el centro de la h y de la f; "hola" acabando en la s; "también" empezando en la r
        String[][] casos = {{"gracias", "h", "0"}, {"gracias", "f", "0"}, {"hola", "s", "1"}, {"también", "r", "0"}, {"trabajo", "p", "1"}};
        for (String[] c : casos) {
            float[][] v = TrazoDedo.centros(g, c[0]);
            int k = g.indexOf(c[1].charAt(0)), at = c[2].equals("0") ? 0 : v.length - 1;
            v[at] = new float[]{g.cx[k], g.cy[k]};
            TrazoDedo.Trazo s = TrazoDedo.porVertices(v, dp);
            List<String> got = dec(ahora, s), old = dec(antes, s);
            System.out.println("MEJORAS vecina " + c[0] + " por " + c[1] + ": ahora " + got.size() + (first(got, c[0]) ? " primera" : top3(got, c[0]) ? " top3" : " no")
                    + ", 2.8 " + (top3(old, c[0]) ? "top3" : "no"));
            assertTrue(c[0] + " con un extremo en la " + c[1] + ": " + got, top3(got, c[0]));
            assertFalse(c[0] + " con un extremo en la " + c[1] + " no salia en la 2.8: " + old, top3(old, c[0]));
        }
        // y el trazo exacto sigue ganando a la palabra de la tecla vecina
        for (String w : new String[]{"gracias", "hola", "también", "trabajo", "pasa", "casa", "masa"}) assertTrue(w, first(dec(ahora, limpio(w)), w));
    }

    @Test
    public void lasPalabrasLargasNoPierdenContraLaMasFrecuente() {
        String[] words = {"interrumpida", "cooperación", "presentados", "descifrarlo", "prometerme"};
        int ok = 0, okOld = 0;
        for (String w : words) {
            if (first(dec(ahora, limpio(w)), w)) ok++;
            if (first(dec(antes, limpio(w)), w)) okOld++;
        }
        System.out.println("MEJORAS largas ahora " + ok + " de 5, 2.8 " + okOld + " de 5");
        assertTrue("ahora " + ok, ok >= 3);
        assertTrue("la 2.8 " + okOld, okOld <= 1);
    }

    @Test
    public void laPalabraAnteriorDesempata() {
        // sin contexto, y con uno que no dice nada, sale lo de siempre
        TrazoDedo.Trazo que = limpio("que");
        assertEquals("que", dec(ahora, que).get(0));
        assertEquals("que", ahora.decode(que.x, que.y, que.t, que.n, "tengo", bg).get(0));
        assertEquals("que", ahora.decode(que.x, que.y, que.t, que.n, "zzz", bg).get(0));
        assertEquals("que", ahora.decode(que.x, que.y, que.t, que.n, "por", null).get(0));
        System.out.println("MEJORAS contexto por+que -> " + (ahora.decode(que.x, que.y, que.t, que.n, "por", bg).get(0).equals("que") ? "sin tilde" : "con tilde"));
        // el contexto no tuerce un trazo claro: "muchas" + gracia (acaba en la a) no es "gracias"; "muy" + bueno no es "bien"
        TrazoDedo.Trazo gracia = limpio("gracia"), bueno = limpio("bueno");
        assertEquals("gracia", ahora.decode(gracia.x, gracia.y, gracia.t, gracia.n, "muchas", bg).get(0));
        assertEquals("bueno", ahora.decode(bueno.x, bueno.y, bueno.t, bueno.n, "muy", bg).get(0));
        // con trazos torpes, las frases hechas salen mas veces con su palabra anterior que sin ella
        String[][] frases = {{"muchas", "gracias"}, {"buenos", "días"}, {"buenas", "noches"}, {"por", "favor"}, {"hasta", "luego"},
                {"te", "quiero"}, {"muy", "bien"}, {"lo", "siento"}, {"me", "gusta"}, {"sin", "embargo"}, {"tal", "vez"}, {"más", "tarde"}};
        int con = 0, sin = 0, n = 0;
        for (String[] f : frases) {
            assertTrue(f[0] + " " + f[1] + " esta en la tabla", bg.bonus(f[0], f[1]) > 0);
            Random rnd = new Random(f[1].hashCode());
            for (int i = 0; i < 25; i++) {
                TrazoDedo.Trazo s = TrazoDedo.trazo(g, dp, f[1], TrazoDedo.Perfil.torpe(), rnd);
                if (first(ahora.decode(s.x, s.y, s.t, s.n, f[0], bg), f[1])) con++;
                if (first(dec(ahora, s), f[1])) sin++;
                n++;
            }
        }
        System.out.println("MEJORAS contexto frases torpes: con " + con + ", sin " + sin + " de " + n);
        assertTrue("con contexto " + con + " > sin " + sin, con > sin);
    }

    @Test
    public void pararseABuscarLaLetraNoEstropeaLaPalabra() {
        List<String> words = new ArrayList<>();
        for (int r = 0; r < d.size() && words.size() < 120; r++) {
            String w = d.word(r);
            if (w.length() >= 6 && !Dictionary.noSuggest(w) && TrazoDedo.trazable(g, w)) words.add(w);
        }
        int base = 0, pausa = 0, pausaOld = 0;
        for (String w : words) {
            float[][] v = TrazoDedo.centros(g, w);
            TrazoDedo.Trazo s = limpio(w);
            if (first(dec(ahora, s), w)) base++;
            TrazoDedo.pausa(s, v[v.length / 2][0], v[v.length / 2][1], 320);
            if (first(dec(ahora, s), w)) pausa++;
            if (first(dec(antes, s), w)) pausaOld++;
        }
        System.out.println("MEJORAS titubeo: sin pausa " + base + ", con pausa " + pausa + ", 2.8 con pausa " + pausaOld + " de " + words.size());
        assertTrue("con pausa " + pausa + " frente a " + base, pausa >= base - 2);
        assertTrue("mejor que la 2.8 con pausa: " + pausaOld, pausa >= pausaOld);
    }

    // ------------------------------------------------------------------ el gesto en la vista

    private static final class Recorder implements AurebeshKeyboardView.Listener {
        final StringBuilder typed = new StringBuilder();
        final List<String> glides = new ArrayList<>();
        public void onText(String s) { typed.append(s); }
        public void onDelete() { typed.append("<del>"); }
        public void onEnter() { typed.append("\n"); }
        public void onSwitchKeyboard() {}
        public void onSwitchLanguage() {}
        public void onSuggestion(String w) {}
        public void onToolbar(int t) {}
        public void onHandSide(int m) {}
        public void onPasteSuggestion() {}
        public void onGlide(String best, List<String> alternatives) { glides.add(best); }
        public void onCursorMove(int steps, boolean select) {}
        public void onDeleteWord() {}
        public void onHide() {}
        public void onResize(int heightPct, int bottomDp) {}
    }

    private static void event(View v, int action, float x, float y, long down, long t) {
        MotionEvent e = MotionEvent.obtain(down, t, action, x, y, 0);
        v.onTouchEvent(e);
        e.recycle();
    }

    private static void glide(AurebeshKeyboardView kb, TrazoDedo.Trazo s) throws Exception {
        long base = SystemClock.uptimeMillis();
        event(kb, MotionEvent.ACTION_DOWN, s.x[0], s.y[0], base, base);
        for (int i = 1; i < s.n; i++) event(kb, MotionEvent.ACTION_MOVE, s.x[i], s.y[i], base, base + s.t[i] - s.t[0]);
        event(kb, MotionEvent.ACTION_UP, s.x[s.n - 1], s.y[s.n - 1], base, base + s.t[s.n - 1] - s.t[0]);
        Future<?> f = kb.lastGlideTask();
        if (f != null) f.get(30, TimeUnit.SECONDS);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void elGestoEnLaVista() throws Exception {
        // Primer trazo nada mas crear la vista: aunque el indice aun no este, la palabra llega (el trabajo lo construye)
        AurebeshKeyboardView nueva = GlideBancoTest.view(app, "es");
        Recorder rec = new Recorder();
        nueva.setListener(rec);
        nueva.setGlideEnabled(true);
        long t0 = System.nanoTime();
        glide(nueva, limpio("hola"));
        System.out.println("MEJORAS primer trazo: " + rec.glides + " en " + (System.nanoTime() - t0) / 1000000 + " ms");
        assertEquals("[hola]", rec.glides.toString());
        assertEquals("", rec.typed.toString());

        // La vista pregunta la palabra anterior al soltar y se la pasa al reconocedor
        final int[] asked = {0};
        final String[] prev = {"tengo"};
        nueva.setGlideContext(new AurebeshKeyboardView.GlideContext() {
            @Override public String previousWord() { asked[0]++; return prev[0]; }
        });
        TrazoDedo.Trazo que = limpio("que");
        glide(nueva, que);
        assertEquals(1, asked[0]);
        assertEquals("que", rec.glides.get(1));
        prev[0] = "por";
        glide(nueva, que);
        assertEquals("lo mismo que el reconocedor con ese contexto", ahora.decode(que.x, que.y, que.t, que.n, "por", bg).get(0), rec.glides.get(2));
        // una fuente de contexto que falla no impide reconocer
        nueva.setGlideContext(new AurebeshKeyboardView.GlideContext() {
            @Override public String previousWord() { throw new IllegalStateException("sin editor"); }
        });
        glide(nueva, limpio("hola"));
        assertEquals("hola", rec.glides.get(3));
        nueva.setGlideContext(null);

        // Soltar fuera: "que" acaba en la fila de arriba y el dedo sigue hasta la cinta; la cola se recorta
        TrazoDedo.Trazo s = limpio("que");
        float[][] v = TrazoDedo.centros(g, "que");
        float[][] fuera = {v[0], v[1], v[2], {v[2][0], Math.max(2f, v[2][1] - g.keyH * 0.9f)}};
        glide(nueva, TrazoDedo.porVertices(fuera, dp));
        assertEquals("que", rec.glides.get(4));

        // Bloqueo de mayusculas: toda la palabra en mayusculas
        Field caps = AurebeshKeyboardView.class.getDeclaredField("capsLock");
        caps.setAccessible(true);
        caps.setBoolean(nueva, true);
        glide(nueva, limpio("hola"));
        assertEquals("HOLA", rec.glides.get(5));
        caps.setBoolean(nueva, false);

        // Un toque con algo de deriva sigue siendo un toque (0.45 teclas en 24 ms)
        int before = rec.glides.size();
        AurebeshKeyboardView.Key h = nueva.keyFor("h");
        long t = SystemClock.uptimeMillis();
        event(nueva, MotionEvent.ACTION_DOWN, h.rect.centerX(), h.rect.centerY(), t, t);
        event(nueva, MotionEvent.ACTION_MOVE, h.rect.centerX() + 0.25f * g.keyW, h.rect.centerY() + 4, t, t + 12);
        event(nueva, MotionEvent.ACTION_MOVE, h.rect.centerX() + 0.45f * g.keyW, h.rect.centerY() + 8, t, t + 24);
        event(nueva, MotionEvent.ACTION_UP, h.rect.centerX() + 0.45f * g.keyW, h.rect.centerY() + 8, t, t + 40);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("h", rec.typed.toString());
        assertEquals(before, rec.glides.size());

        // Un toque rapido que resbala 1.6 teclas (a -> entre s y d): se mide que hace hoy (letra suelta o palabra)
        rec.typed.setLength(0);
        AurebeshKeyboardView.Key a = nueva.keyFor("a");
        t = SystemClock.uptimeMillis();
        event(nueva, MotionEvent.ACTION_DOWN, a.rect.centerX(), a.rect.centerY(), t, t);
        for (int i = 1; i <= 5; i++) event(nueva, MotionEvent.ACTION_MOVE, a.rect.centerX() + i * 0.32f * g.keyW, a.rect.centerY(), t, t + 8 * i);
        event(nueva, MotionEvent.ACTION_UP, a.rect.centerX() + 1.6f * g.keyW, a.rect.centerY(), t, t + 48);
        Future<?> f = nueva.lastGlideTask();
        if (f != null) f.get(30, TimeUnit.SECONDS);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        System.out.println("MEJORAS resbalon de 1.6 teclas: letras '" + rec.typed + "' palabras " + rec.glides.subList(before, rec.glides.size()));
        assertEquals("o una letra o una palabra, nunca las dos ni nada", 1, rec.typed.length() + (rec.glides.size() - before));
    }
}
