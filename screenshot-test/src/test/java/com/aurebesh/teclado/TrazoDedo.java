package com.aurebesh.teclado;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Generador de trazos sinteticos con ruido de dedo creible para las pruebas del deslizado. A diferencia del de
 * {@code SwipeTest} (centros de tecla mas ruido gaussiano), aqui el pulgar cae con un sesgo sistematico (bajo y hacia
 * un lado), recorta las esquinas (no llega al centro de cada tecla), a veces se pasa de largo, va mas despacio en los
 * giros, las muestras llegan a intervalos irregulares (8, 16 o 24 ms) y el trazo puede empezar o acabar en la tecla
 * vecina. Las letras dobles no llevan bucle (casi nadie lo hace): a veces una pausa. Todo sale de un {@link Random}
 * con semilla, asi que cada prueba es reproducible.
 */
final class TrazoDedo {

    private TrazoDedo() {}

    static final class Trazo {
        float[] x, y;
        long[] t;
        int n;
    }

    /** Parametros del ruido, en anchos/altos de tecla salvo que se diga otra cosa. */
    static final class Perfil {
        final String nombre;
        float biasX, biasY, biasJit;      // sesgo sistematico del pulgar y su variacion de un trazo a otro
        float sigma;                      // ruido gaussiano por vertice
        float rMin, rMax;                 // radio con el que se recorta cada esquina
        float overP, overMax;             // probabilidad y tamano maximo de pasarse de largo en un giro
        float slipP;                      // probabilidad de que un extremo caiga hacia la tecla vecina
        boolean slipUno;                  // siempre exactamente un extremo desplazado (para medir esa tolerancia)
        float slipMin = 0.5f, slipMax = 0.8f;
        float vMin = 10f, vMax = 30f;     // velocidad de crucero, teclas por segundo
        float dwellP;                     // probabilidad de pausa sobre una letra doble
        boolean irregular = true;         // muestreo irregular; si no, una muestra cada 8 ms
        float pausaP;                     // probabilidad de titubear (pausa de 180-450 ms) sobre cada letra intermedia

        Perfil(String nombre) { this.nombre = nombre; }

        /** Polilinea ideal por los centros, sin ruido. */
        static Perfil limpio() {
            Perfil p = new Perfil("limpio");
            p.irregular = false;
            return p;
        }

        /** Equivalente al ruido de SwipeTest: gaussiano de 0.15 por vertice, esquinas vivas. */
        static Perfil gauss15() {
            Perfil p = new Perfil("gauss15");
            p.sigma = 0.15f;
            p.irregular = false;
            return p;
        }

        /** Pulgar normal: sesgo abajo a la derecha, esquinas recortadas, alguna pasada de largo. */
        static Perfil dedo() {
            Perfil p = new Perfil("dedo");
            p.biasX = 0.10f; p.biasY = 0.15f; p.biasJit = 0.06f;
            p.sigma = 0.16f;
            p.rMin = 0.15f; p.rMax = 0.40f;
            p.overP = 0.25f; p.overMax = 0.30f;
            p.dwellP = 0.3f;
            return p;
        }

        /** Pulgar con prisa: mas sesgo, mas ruido, esquinas muy recortadas y extremos que a veces caen en la vecina. */
        static Perfil torpe() {
            Perfil p = new Perfil("torpe");
            p.biasX = 0.15f; p.biasY = 0.22f; p.biasJit = 0.10f;
            p.sigma = 0.24f;
            p.rMin = 0.25f; p.rMax = 0.55f;
            p.overP = 0.35f; p.overMax = 0.45f;
            p.slipP = 0.15f;
            p.dwellP = 0.3f;
            return p;
        }

        /** Pulgar normal que siempre empieza o acaba (uno de los dos) hacia la tecla vecina. */
        static Perfil extremo() {
            Perfil p = dedo2("extremo");
            p.slipUno = true;
            p.slipMin = 0.55f; p.slipMax = 0.95f;
            return p;
        }

        /** Pulgar normal que titubea: se para un momento sobre alguna letra mientras busca la siguiente. */
        static Perfil duda() {
            Perfil p = dedo2("duda");
            p.pausaP = 0.3f;
            return p;
        }

        private static Perfil dedo2(String nombre) {
            Perfil d = dedo(), p = new Perfil(nombre);
            p.biasX = d.biasX; p.biasY = d.biasY; p.biasJit = d.biasJit; p.sigma = d.sigma;
            p.rMin = d.rMin; p.rMax = d.rMax; p.overP = d.overP; p.overMax = d.overMax; p.dwellP = d.dwellP;
            return p;
        }
    }

    /** La palabra se puede trazar en esta geometria: todas sus letras tienen tecla y pasa por dos teclas distintas al menos. */
    static boolean trazable(SwipeDecoder.Geometry g, String word) {
        String plain = Dictionary.deaccent(word.toLowerCase(Locale.ROOT));
        if (plain.length() < 2) return false;
        boolean distinct = false;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (c == 'ü' && g.indexOf(c) < 0) c = 'u';
            if (g.indexOf(c) < 0) return false;
            if (i > 0 && plain.charAt(i) != plain.charAt(i - 1)) distinct = true;
        }
        return distinct;
    }

    private static float u(Random r, float a, float b) { return a + r.nextFloat() * (b - a); }

    static Trazo trazo(SwipeDecoder.Geometry g, float dp, String word, Perfil p, Random rnd) {
        String plain = Dictionary.deaccent(word.toLowerCase(Locale.ROOT));
        float bx = (p.biasX + (float) rnd.nextGaussian() * p.biasJit) * g.keyW;
        float by = (p.biasY + (float) rnd.nextGaussian() * p.biasJit) * g.keyH;
        List<float[]> v = new ArrayList<>();
        List<Boolean> dbl = new ArrayList<>();
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (c == 'ü' && g.indexOf(c) < 0) c = 'u';
            int k = g.indexOf(c);
            if (k < 0) throw new IllegalArgumentException("sin tecla: " + c);
            if (i > 0 && plain.charAt(i) == plain.charAt(i - 1)) { dbl.set(dbl.size() - 1, Boolean.TRUE); continue; }
            v.add(new float[]{g.cx[k] + bx + (float) rnd.nextGaussian() * p.sigma * g.keyW,
                    g.cy[k] + by + (float) rnd.nextGaussian() * p.sigma * g.keyH});
            dbl.add(Boolean.FALSE);
        }
        int nv = v.size();
        if (nv < 2) throw new IllegalArgumentException("una sola tecla: " + word);
        if (p.slipUno) {
            slip(g, v.get(rnd.nextBoolean() ? 0 : nv - 1), p, rnd);
        } else if (p.slipP > 0) {
            if (rnd.nextFloat() < p.slipP) slip(g, v.get(0), p, rnd);
            if (rnd.nextFloat() < p.slipP) slip(g, v.get(nv - 1), p, rnd);
        }
        // Polilinea densa con las esquinas recortadas; apex = punto mas cercano a cada tecla intermedia
        List<float[]> poly = new ArrayList<>();
        List<Integer> apex = new ArrayList<>();
        List<Boolean> apexDbl = new ArrayList<>();
        poly.add(v.get(0));
        for (int i = 1; i < nv - 1; i++) {
            float[] a = v.get(i - 1), b = v.get(i), c = v.get(i + 1);
            float la = (float) Math.hypot(b[0] - a[0], b[1] - a[1]), lc = (float) Math.hypot(c[0] - b[0], c[1] - b[1]);
            float r = Math.min(u(rnd, p.rMin, p.rMax) * g.keyW, 0.45f * Math.min(la, lc));
            if (r < 1f || la < 1f || lc < 1f) {
                apex.add(poly.size()); apexDbl.add(dbl.get(i));
                poly.add(b);
                continue;
            }
            float[] p1 = {b[0] + (a[0] - b[0]) * r / la, b[1] + (a[1] - b[1]) * r / la};
            float[] p2 = {b[0] + (c[0] - b[0]) * r / lc, b[1] + (c[1] - b[1]) * r / lc};
            float[] ctrl = {b[0], b[1]};
            if (rnd.nextFloat() < p.overP) {                    // se pasa de largo: la curva sobresale mas alla de la tecla
                float o = 2f * u(rnd, 0, p.overMax) * g.keyW;
                ctrl[0] += (b[0] - a[0]) / la * o;
                ctrl[1] += (b[1] - a[1]) / la * o;
            }
            poly.add(p1);
            for (int s = 1; s <= 3; s++) {
                float f = s / 4f, q = 1 - f;
                if (s == 2) { apex.add(poly.size()); apexDbl.add(dbl.get(i)); }
                poly.add(new float[]{q * q * p1[0] + 2 * q * f * ctrl[0] + f * f * p2[0], q * q * p1[1] + 2 * q * f * ctrl[1] + f * f * p2[1]});
            }
            poly.add(p2);
        }
        poly.add(v.get(nv - 1));
        int m = poly.size();
        float[] arc = new float[m];
        for (int i = 1; i < m; i++) {
            arc[i] = arc[i - 1] + (float) Math.hypot(poly.get(i)[0] - poly.get(i - 1)[0], poly.get(i)[1] - poly.get(i - 1)[1]);
        }
        float total = arc[m - 1];
        // Muestreo en el tiempo: mas despacio cerca de cada giro y de los extremos
        float cruise = u(rnd, p.vMin, p.vMax) * g.keyW / 1000f;      // px por ms
        float slowR = 0.8f * g.keyW, jitter = p.irregular ? 1.0f * dp : 0f, minDist = 2f * dp;
        List<float[]> out = new ArrayList<>();
        List<Long> times = new ArrayList<>();
        long t = 1000;
        out.add(poly.get(0)); times.add(t);
        float s = 0;
        int seg = 1, nextApex = 0;
        while (true) {
            float d = Math.min(s, total - s);
            for (int i = 0; i < apex.size(); i++) d = Math.min(d, Math.abs(arc[apex.get(i)] - s));
            float f = 0.3f + 0.7f * Math.min(1f, d / slowR);
            int dt = 8;
            if (p.irregular) { float q = rnd.nextFloat(); dt = q < 0.80f ? 8 : q < 0.95f ? 16 : 24; }
            float ns = s + cruise * f * dt;
            t += dt;
            // pausa sobre una letra doble al cruzar su apex
            while (nextApex < apex.size() && arc[apex.get(nextApex)] <= ns) {
                boolean pausa = apexDbl.get(nextApex) && rnd.nextFloat() < p.dwellP;
                boolean duda = !pausa && p.pausaP > 0 && rnd.nextFloat() < p.pausaP;
                if (pausa || duda) {
                    float[] q = poly.get(apex.get(nextApex));
                    add(out, times, q[0], q[1], t, minDist);
                    t += duda ? 180 + rnd.nextInt(270) : 170 + rnd.nextInt(90);
                    ns = arc[apex.get(nextApex)] + 0.02f * g.keyW;
                }
                nextApex++;
            }
            s = ns;
            if (s >= total) break;
            while (seg < m - 1 && arc[seg] < s) seg++;
            float segLen = arc[seg] - arc[seg - 1];
            float ff = segLen <= 0 ? 0 : (s - arc[seg - 1]) / segLen;
            float[] a = poly.get(seg - 1), b = poly.get(seg);
            add(out, times, a[0] + ff * (b[0] - a[0]) + (float) rnd.nextGaussian() * jitter,
                    a[1] + ff * (b[1] - a[1]) + (float) rnd.nextGaussian() * jitter, t, minDist);
        }
        float[] last = poly.get(m - 1);
        out.add(new float[]{last[0], last[1]}); times.add(t + 8);
        Trazo st = new Trazo();
        st.n = out.size();
        st.x = new float[st.n]; st.y = new float[st.n]; st.t = new long[st.n];
        for (int i = 0; i < st.n; i++) { st.x[i] = out.get(i)[0]; st.y[i] = out.get(i)[1]; st.t[i] = times.get(i); }
        return st;
    }

    /** Centros de las teclas de una palabra (sin tildes; las letras dobles, una sola vez). */
    static float[][] centros(SwipeDecoder.Geometry g, String word) {
        String plain = Dictionary.deaccent(word.toLowerCase(Locale.ROOT));
        List<float[]> v = new ArrayList<>();
        for (int i = 0; i < plain.length(); i++) {
            if (i > 0 && plain.charAt(i) == plain.charAt(i - 1)) continue;
            int k = g.indexOf(plain.charAt(i));
            if (k < 0) throw new IllegalArgumentException("sin tecla: " + plain.charAt(i));
            v.add(new float[]{g.cx[k], g.cy[k]});
        }
        return v.toArray(new float[0][]);
    }

    /** Trazo recto de vertice a vertice, un punto cada 4 dp y una muestra cada 8 ms: para casos hechos a mano. */
    static Trazo porVertices(float[][] v, float dp) {
        List<float[]> pts = new ArrayList<>();
        pts.add(v[0]);
        for (int i = 1; i < v.length; i++) {
            float d = (float) Math.hypot(v[i][0] - v[i - 1][0], v[i][1] - v[i - 1][1]);
            int steps = Math.max(1, Math.round(d / (4 * dp)));
            for (int s = 1; s <= steps; s++) {
                float f = s / (float) steps;
                pts.add(new float[]{v[i - 1][0] + f * (v[i][0] - v[i - 1][0]), v[i - 1][1] + f * (v[i][1] - v[i - 1][1])});
            }
        }
        Trazo st = new Trazo();
        st.n = pts.size();
        st.x = new float[st.n]; st.y = new float[st.n]; st.t = new long[st.n];
        for (int i = 0; i < st.n; i++) { st.x[i] = pts.get(i)[0]; st.y[i] = pts.get(i)[1]; st.t[i] = 1000 + 8L * i; }
        return st;
    }

    /** El dedo se queda parado {@code ms} en el punto del trazo mas cercano a (x, y): titubeo. */
    static void pausa(Trazo s, float x, float y, long ms) {
        int best = 0;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < s.n; i++) {
            float d = (s.x[i] - x) * (s.x[i] - x) + (s.y[i] - y) * (s.y[i] - y);
            if (d < bd) { bd = d; best = i; }
        }
        for (int i = best + 1; i < s.n; i++) s.t[i] += ms;
    }

    /** Como la vista: no guarda los puntos a menos de 2 dp del anterior. */
    private static void add(List<float[]> out, List<Long> times, float x, float y, long t, float minDist) {
        float[] l = out.get(out.size() - 1);
        float dx = x - l[0], dy = y - l[1];
        if (dx * dx + dy * dy < minDist * minDist) return;
        out.add(new float[]{x, y});
        times.add(t);
    }

    private static void slip(SwipeDecoder.Geometry g, float[] pt, Perfil p, Random rnd) {
        float dir = rnd.nextBoolean() ? 1f : -1f, mag = u(rnd, p.slipMin, p.slipMax);
        if (rnd.nextFloat() < 0.75f) pt[0] += dir * mag * g.keyW;
        else pt[1] += dir * mag * 0.8f * g.keyH;
    }
}
