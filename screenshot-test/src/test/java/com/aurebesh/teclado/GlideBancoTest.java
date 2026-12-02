package com.aurebesh.teclado;

import android.app.Application;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Banco de medidas del deslizado con ruido de dedo creible ({@link TrazoDedo}): acierto a la primera y entre las tres
 * primeras por perfil de ruido, por tramo de longitud y de frecuencia, palabras de la cola, mexicanismos, nombres
 * propios, letras dobles, titubeos, frases con su contexto y tiempo por trazo. Cada conjunto se reconoce dos veces
 * con los mismos trazos: con el reconocedor como estaba en la 2.8 ({@link SwipeDecoder#comoLa28}) y con el actual.
 * Los minimos que exige estan por encima de lo que daba la 2.8, asi que una regresion lo hace fallar. La tabla
 * completa queda en target/glide-banco.txt (o donde diga la variable de entorno GLIDE_OUT), en UTF-8.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlideBancoTest {

    static final int W = 1080;
    static final int K = 20;                                     // palabras por celda (frecuencia x longitud)
    static final int[] LEN_LO = {2, 4, 6, 8, 11}, LEN_HI = {3, 5, 7, 10, 14};
    static final String[] LEN_NAME = {"2-3 letras", "4-5 letras", "6-7 letras", "8-10 letras", "11-14 letras"};
    static final String[] FREQ_NAME = {"rango 0-2k", "rango 2k-10k", "rango 10k-nucleo", "cola (hasta +40k)", "cola (resto)"};

    static final String[] MEX = {"chamba", "chido", "ahorita", "platicar", "güey", "wey", "neta", "órale", "camión", "aguacate",
            "jitomate", "popote", "banqueta", "alberca", "cajuela", "tianguis", "chilaquiles", "quesadillas", "apapachar",
            "licuadora", "refrigerador", "estacionamiento", "computadora", "padrísimo", "chavos", "cuates", "chela", "antojitos",
            "tortillas", "tacos", "pozole", "mande", "híjole", "ándale", "chamarra", "playera", "camioneta", "departamento",
            "colonia", "fraccionamiento", "elote", "guacamole", "enchiladas", "tamales", "mezcal", "tequila", "chambeando",
            "platicamos", "checar", "checaste", "estacionar", "rentar", "celular", "mensajito", "ahorita", "lonche", "torta",
            "pesero", "camellón", "colonia", "delegación", "chilango", "regiomontano", "tapatío", "chamaco", "escuincle",
            "mordida", "cruda", "desvelado", "apenas", "luego", "mero", "padre", "gacho", "fresa", "naco", "pinche", "chingón"};

    /** Frases: la palabra anterior y la que se desliza. */
    static final String[][] FRASES = {{"muchas", "gracias"}, {"buenos", "días"}, {"buenas", "noches"}, {"buenas", "tardes"},
            {"por", "favor"}, {"de", "nada"}, {"hasta", "luego"}, {"hasta", "mañana"}, {"te", "quiero"}, {"te", "amo"},
            {"cómo", "estás"}, {"qué", "tal"}, {"qué", "onda"}, {"nos", "vemos"}, {"feliz", "cumpleaños"}, {"la", "casa"},
            {"la", "tienda"}, {"la", "escuela"}, {"la", "verdad"}, {"el", "trabajo"}, {"mi", "mamá"}, {"mi", "amor"},
            {"no", "manches"}, {"no", "sé"}, {"ya", "voy"}, {"voy", "a"}, {"a", "la"}, {"muy", "bien"}, {"todo", "bien"},
            {"está", "bien"}, {"lo", "siento"}, {"me", "gusta"}, {"tengo", "que"}, {"hay", "que"}, {"al", "rato"},
            {"un", "rato"}, {"por", "qué"}, {"sin", "embargo"}, {"a", "veces"}, {"tal", "vez"}, {"más", "tarde"},
            {"otra", "vez"}, {"cada", "vez"}, {"<s>", "hola"}, {"<s>", "gracias"}, {"fin", "de"}, {"de", "semana"},
            {"en", "la"}, {"para", "que"}, {"lo", "que"}, {"a", "ver"}, {"qué", "haces"}, {"estoy", "en"}, {"vamos", "a"}};

    static AurebeshKeyboardView view(Application app, String lang) {
        AurebeshKeyboardView kb = new AurebeshKeyboardView(app);
        kb.applyPrefs(false, false, false, true, Themes.ESTELAR.id);
        kb.setLanguage(lang);
        kb.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        kb.layout(0, 0, W, kb.getMeasuredHeight());
        return kb;
    }

    static boolean sameWord(String a, String b) {
        return Dictionary.deaccent(a.toLowerCase(Locale.ROOT)).equals(Dictionary.deaccent(b.toLowerCase(Locale.ROOT)));
    }

    static final class Caso { String w; TrazoDedo.Trazo s; String prev; int f = -1, l = -1; }

    static final class Stat {
        int n, top1, top3, vacio;
        void add(List<String> got, String w) {
            n++;
            if (got.isEmpty()) { vacio++; return; }
            if (sameWord(got.get(0), w)) top1++;
            for (int i = 0; i < Math.min(3, got.size()); i++) if (sameWord(got.get(i), w)) { top3++; break; }
        }
        double t1() { return n == 0 ? 0 : top1 / (double) n; }
        double t3() { return n == 0 ? 0 : top3 / (double) n; }
        String row() {
            if (n == 0) return "    -     -     -";
            return String.format(Locale.ROOT, "%5.1f %5.1f %5.1f", 100.0 * top1 / n, 100.0 * top3 / n, 100.0 * vacio / n);
        }
    }

    private Dictionary d;
    private Bigrams bg;
    private SwipeDecoder.Geometry g;
    private float dp;
    private final Map<String, List<Caso>> sets = new LinkedHashMap<>();

    private void addSet(String name, List<String> words, List<String> prevs, List<int[]> cell, TrazoDedo.Perfil p, int reps, long seed) {
        Random rnd = new Random(seed);
        List<Caso> l = new ArrayList<>();
        for (int rep = 0; rep < reps; rep++) {
            for (int i = 0; i < words.size(); i++) {
                Caso c = new Caso();
                c.w = words.get(i);
                c.s = TrazoDedo.trazo(g, dp, c.w, p, rnd);
                c.prev = prevs == null ? null : prevs.get(i);
                if (cell != null) { c.f = cell.get(i)[0]; c.l = cell.get(i)[1]; }
                l.add(c);
            }
        }
        sets.put(name, l);
    }

    private Stat run(SwipeDecoder dec, List<Caso> casos, boolean contexto, List<Long> times, Stat[] byLen, Stat[] byFreq) {
        Stat st = new Stat();
        for (Caso k : casos) {
            long a = System.nanoTime();
            List<String> got = dec.decode(k.s.x, k.s.y, k.s.t, k.s.n, contexto ? k.prev : null, contexto && k.prev != null ? bg : null);
            if (times != null) times.add((System.nanoTime() - a) / 1000);
            st.add(got, k.w);
            if (byLen != null && k.l >= 0) byLen[k.l].add(got, k.w);
            if (byFreq != null && k.f >= 0) byFreq[k.f].add(got, k.w);
        }
        return st;
    }

    private static Stat[] stats(int n) {
        Stat[] s = new Stat[n];
        for (int i = 0; i < n; i++) s[i] = new Stat();
        return s;
    }

    @Test
    public void banco() throws Exception {
        Application app = (Application) RuntimeEnvironment.getApplication();
        dp = app.getResources().getDisplayMetrics().density;
        g = view(app, "es").glideGeometry();
        assertNotNull(g);
        d = Dictionary.get(app, "es");
        bg = Bigrams.get(app, "es");
        SwipeDecoder antes = new SwipeDecoder(d, g, d.coreSize() + 40000);
        antes.comoLa28();
        long t0 = System.nanoTime();
        SwipeDecoder ahora = new SwipeDecoder(d, g);
        long build = (System.nanoTime() - t0) / 1000000;

        // ---- muestra por celdas (5 tramos de frecuencia x 5 de longitud) y muestra "uso real" (Zipf)
        int[] bound = {0, 2000, 10000, d.coreSize(), d.coreSize() + 40000, d.size()};
        List<List<String>> cells = new ArrayList<>();
        for (int i = 0; i < 25; i++) cells.add(new ArrayList<String>());
        List<String> usable = new ArrayList<>();
        List<Integer> usableRank = new ArrayList<>();
        for (int r = 0; r < d.size(); r++) {
            String w = d.word(r);
            if (Dictionary.noSuggest(w) || d.vetoed(w) || !TrazoDedo.trazable(g, w)) continue;
            usable.add(w); usableRank.add(r);
            int f = 0;
            while (f < 4 && r >= bound[f + 1]) f++;
            int len = w.length(), l = -1;
            for (int i = 0; i < 5; i++) if (len >= LEN_LO[i] && len <= LEN_HI[i]) l = i;
            if (l >= 0) cells.get(f * 5 + l).add(w);
        }
        Random pick = new Random(2026);
        List<String> idx = new ArrayList<>(), cola = new ArrayList<>();
        List<int[]> idxCell = new ArrayList<>(), colaCell = new ArrayList<>();
        for (int f = 0; f < 5; f++) for (int l = 0; l < 5; l++) {
            List<String> c = cells.get(f * 5 + l);
            Collections.shuffle(c, pick);
            for (int i = 0; i < Math.min(K, c.size()); i++) {
                (f < 4 ? idx : cola).add(c.get(i));
                (f < 4 ? idxCell : colaCell).add(new int[]{f, l});
            }
        }
        double[] cum = new double[usable.size()];
        double acc = 0;
        for (int i = 0; i < cum.length; i++) { acc += 1.0 / (usableRank.get(i) + 10); cum[i] = acc; }
        List<String> zipf = new ArrayList<>();
        Random zr = new Random(11);
        for (int i = 0; i < 500; i++) {
            int k = Arrays.binarySearch(cum, zr.nextDouble() * acc);
            if (k < 0) k = -k - 1;
            zipf.add(usable.get(Math.min(k, usable.size() - 1)));
        }
        addSet("limpio", idx, null, idxCell, TrazoDedo.Perfil.limpio(), 1, 77);
        addSet("gauss15", idx, null, idxCell, TrazoDedo.Perfil.gauss15(), 2, 77);
        addSet("dedo", idx, null, idxCell, TrazoDedo.Perfil.dedo(), 2, 77);
        addSet("torpe", idx, null, idxCell, TrazoDedo.Perfil.torpe(), 2, 77);
        addSet("extremo", idx, null, idxCell, TrazoDedo.Perfil.extremo(), 2, 77);
        addSet("zipfDedo", zipf, null, null, TrazoDedo.Perfil.dedo(), 1, 21);
        addSet("zipfTorpe", zipf, null, null, TrazoDedo.Perfil.torpe(), 1, 22);
        addSet("cola", cola, null, colaCell, TrazoDedo.Perfil.dedo(), 1, 23);
        addSet("duda", idx, null, idxCell, TrazoDedo.Perfil.duda(), 2, 77);
        List<String> dobles = new ArrayList<>();
        Random dr = new Random(31);
        for (int i = 0; i < usable.size() && dobles.size() < 150; i++) {
            String w = usable.get(i), pl = Dictionary.deaccent(w);
            boolean dbl = false;
            for (int k = 1; k < pl.length(); k++) if (pl.charAt(k) == pl.charAt(k - 1)) dbl = true;
            if (dbl && w.length() >= 4 && usableRank.get(i) < 30000 && dr.nextInt(6) == 0) dobles.add(w);
        }
        addSet("dobles", dobles, null, null, TrazoDedo.Perfil.dedo(), 2, 32);
        List<String> mex = new ArrayList<>();
        for (String w : MEX) if (TrazoDedo.trazable(g, w) && !mex.contains(w)) mex.add(w);
        addSet("mexicanismos", mex, null, null, TrazoDedo.Perfil.dedo(), 3, 5);
        List<String> propios = new ArrayList<>();
        BufferedReader br = new BufferedReader(new InputStreamReader(app.getResources().openRawResource(R.raw.propios_es), "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) {
            String w = line.trim();
            if (w.isEmpty() || w.startsWith("#")) continue;
            if (w.startsWith("=")) w = w.substring(1);
            if (w.indexOf(' ') < 0 && TrazoDedo.trazable(g, w)) propios.add(w);
        }
        br.close();
        addSet("propios", propios, null, null, TrazoDedo.Perfil.dedo(), 1, 6);
        List<String> fw = new ArrayList<>(), fp = new ArrayList<>();
        for (String[] f : FRASES) if (TrazoDedo.trazable(g, f[1])) { fw.add(f[1]); fp.add(f[0]); }
        addSet("frasesDedo", fw, fp, null, TrazoDedo.Perfil.dedo(), 10, 7);
        addSet("frasesTorpe", fw, fp, null, TrazoDedo.Perfil.torpe(), 10, 8);
        // contexto que no viene a cuento: las mismas muestras tras una palabra cualquiera (no debe estropear nada)
        String[] prevs = {"la", "de", "que", "muchas", "por", "muy", "el", "no", "<s>", "para", "y", "en", "un", "mi", "es"};
        List<String> ap = new ArrayList<>(), zp = new ArrayList<>();
        for (int i = 0; i < idx.size(); i++) ap.add(prevs[i % prevs.length]);
        for (int i = 0; i < zipf.size(); i++) zp.add(prevs[i % prevs.length]);
        addSet("ctxCeldas", idx, ap, null, TrazoDedo.Perfil.dedo(), 1, 9);
        addSet("ctxZipf", zipf, zp, null, TrazoDedo.Perfil.dedo(), 1, 21);

        String path = System.getenv("GLIDE_OUT") == null ? "target/glide-banco.txt" : System.getenv("GLIDE_OUT");
        File outFile = new File(path);
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
        PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(outFile), "UTF-8"));
        out.println("BANCO DEL DESLIZADO  keyW=" + g.keyW + " keyH=" + g.keyH + " dp=" + dp + "  nucleo=" + d.coreSize()
                + " total=" + d.size() + "  indice=" + build + " ms  N=" + SwipeDecoder.N);
        out.println("Cada fila: top1% top3% vacio% con el reconocedor de la 2.8  ->  con el actual  (mismos trazos)");
        run(ahora, sets.get("dedo"), false, null, null, null);               // calentamiento
        run(antes, sets.get("dedo"), false, null, null, null);
        Map<String, Stat> now = new LinkedHashMap<>(), old = new LinkedHashMap<>(), sin = new LinkedHashMap<>();
        List<Long> times = new ArrayList<>();
        Stat[][] lenOld = new Stat[2][], lenNow = new Stat[2][], frOld = new Stat[2][], frNow = new Stat[2][];
        for (Map.Entry<String, List<Caso>> e : sets.entrySet()) {
            String name = e.getKey();
            int tr = name.equals("dedo") ? 0 : name.equals("torpe") ? 1 : -1;
            if (tr >= 0) { lenOld[tr] = stats(5); lenNow[tr] = stats(5); frOld[tr] = stats(5); frNow[tr] = stats(5); }
            old.put(name, run(antes, e.getValue(), false, null, tr >= 0 ? lenOld[tr] : null, tr >= 0 ? frOld[tr] : null));
            now.put(name, run(ahora, e.getValue(), true, times, tr >= 0 ? lenNow[tr] : null, tr >= 0 ? frNow[tr] : null));
            if (e.getValue().get(0).prev != null) sin.put(name, run(ahora, e.getValue(), false, null, null, null));
            out.println(String.format(Locale.ROOT, "%-14s (%4d)  %s  ->  %s%s", name, e.getValue().size(), old.get(name).row(), now.get(name).row(),
                    sin.containsKey(name) ? "   (actual sin contexto: " + sin.get(name).row() + ")" : ""));
        }
        Stat colaAntes = old.get("cola");
        for (int tr = 0; tr < 2; tr++) {
            out.println();
            out.println("Por tramos, perfil " + (tr == 0 ? "dedo" : "torpe") + " (palabras que la 2.8 ya indexaba):");
            for (int i = 0; i < 5; i++) out.println(String.format(Locale.ROOT, "  %-18s (%3d)  %s  ->  %s", LEN_NAME[i], lenNow[tr][i].n, lenOld[tr][i].row(), lenNow[tr][i].row()));
            for (int i = 0; i < 4; i++) out.println(String.format(Locale.ROOT, "  %-18s (%3d)  %s  ->  %s", FREQ_NAME[i], frNow[tr][i].n, frOld[tr][i].row(), frNow[tr][i].row()));
        }
        long[] ts = new long[times.size()];
        for (int i = 0; i < ts.length; i++) ts[i] = times.get(i);
        Arrays.sort(ts);
        double med = ts[ts.length / 2] / 1000.0, p95 = ts[(int) (ts.length * 0.95)] / 1000.0, max = ts[ts.length - 1] / 1000.0;
        out.println();
        out.println(String.format(Locale.ROOT, "TIEMPO por trazo, reconocedor actual (JVM, %d trazos): mediana=%.2f ms  p95=%.2f ms  max=%.2f ms", ts.length, med, p95, max));
        // fallos que quedan con el dedo normal, para seguir afinando
        StringBuilder fallos = new StringBuilder();
        int listed = 0;
        for (Caso k : sets.get("dedo")) {
            List<String> got = ahora.decode(k.s.x, k.s.y, k.s.t, k.s.n);
            if ((got.isEmpty() || !sameWord(got.get(0), k.w)) && listed++ < 60) {
                fallos.append(' ').append(k.w).append('(').append(d.rankOf(k.w)).append(")->").append(got.isEmpty() ? "-" : got.get(0));
            }
        }
        out.println();
        out.println("Fallos que quedan (dedo):" + fallos);
        out.close();
        System.out.println("BANCO escrito en " + outFile.getAbsolutePath());

        // ---- minimos: todos por encima de lo que daba la 2.8 con estos mismos trazos
        assertTrue("trazo limpio top1 " + now.get("limpio").t1(), now.get("limpio").t1() >= 0.86);
        assertTrue("dedo top1 " + now.get("dedo").t1(), now.get("dedo").t1() >= 0.83);
        assertTrue("dedo top3 " + now.get("dedo").t3(), now.get("dedo").t3() >= 0.94);
        assertTrue("torpe top1 " + now.get("torpe").t1(), now.get("torpe").t1() >= 0.64);
        assertTrue("torpe top3 " + now.get("torpe").t3(), now.get("torpe").t3() >= 0.80);
        assertTrue("extremo en la tecla vecina top3 " + now.get("extremo").t3(), now.get("extremo").t3() >= 0.78);
        assertTrue("uso real (zipf) top1 " + now.get("zipfDedo").t1(), now.get("zipfDedo").t1() >= 0.89);
        assertTrue("uso real torpe top3 " + now.get("zipfTorpe").t3(), now.get("zipfTorpe").t3() >= 0.83);
        assertTrue("titubeos top1 " + now.get("duda").t1(), now.get("duda").t1() >= 0.83);
        assertTrue("cola de la lista top1 " + now.get("cola").t1(), now.get("cola").t1() >= 0.70);
        assertTrue("la 2.8 no deslizaba la cola " + colaAntes.t1(), colaAntes.t1() < 0.10);
        assertTrue("nombres propios top1 " + now.get("propios").t1(), now.get("propios").t1() >= 0.93);
        assertTrue("mexicanismos top1 " + now.get("mexicanismos").t1(), now.get("mexicanismos").t1() >= 0.76);
        assertTrue("letras dobles top1 " + now.get("dobles").t1(), now.get("dobles").t1() >= 0.82);
        for (String s : new String[]{"limpio", "gauss15", "dedo", "torpe", "extremo", "zipfDedo", "zipfTorpe", "duda", "dobles"}) {
            assertTrue(s + ": no peor que la 2.8", now.get(s).t1() >= old.get(s).t1() && now.get(s).t3() >= old.get(s).t3());
        }
        // contexto: ayuda en las frases y no estropea cuando la palabra anterior no viene a cuento
        assertTrue("frases torpe con contexto " + now.get("frasesTorpe").t1(), now.get("frasesTorpe").t1() >= 0.79);
        assertTrue("el contexto ayuda en las frases", now.get("frasesTorpe").top1 > sin.get("frasesTorpe").top1 && now.get("frasesDedo").top1 >= sin.get("frasesDedo").top1);
        assertTrue("contexto ajeno, celdas", now.get("ctxCeldas").top1 >= sin.get("ctxCeldas").top1 - 3);
        assertTrue("contexto ajeno, zipf", now.get("ctxZipf").top1 >= sin.get("ctxZipf").top1 - 3);
        // tiempo de respuesta
        assertTrue("mediana " + med + " ms", med < 5);
        assertTrue("p95 " + p95 + " ms", p95 < 60);
        assertTrue("indice " + build + " ms", build < 2000);
    }
}
