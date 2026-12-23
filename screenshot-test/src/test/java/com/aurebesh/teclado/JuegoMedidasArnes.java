package com.aurebesh.teclado;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Random;

/**
 * Utiles para medir lo pintado (no es una clase de pruebas): poner la mesa en un estado concreto escribiendo la
 * partida guardada, localizar una vista en la captura de la actividad y medir, sobre los pixeles pintados, el
 * contraste entre una tinta y lo que tiene debajo.
 */
final class JuegoMedidasArnes {
    private JuegoMedidasArnes() {}

    static final int H = JuegoPartida.HUMANO, R = JuegoPartida.RIVAL;

    /** Un jugador de un estado preparado. {@code mesa}: "9,8,p2,n1,d4-" (numero = del mazo; codigo = carta de mano; d4- = la doble restando). */
    static final class Lado {
        String mano = "p1,p1,p1,p1", usada = "0000", mesa = "";
        boolean plantado;
        int ganadas;
        Lado(String mano, String usada, String mesa, boolean plantado) {
            this.mano = mano; this.usada = usada; this.mesa = mesa; this.plantado = plantado;
        }
    }

    /**
     * Deja guardada una partida con esa apuesta en el estado descrito (fase, turno, si ya se jugo carta este turno,
     * ronda, ganador de la ultima ronda) y la devuelve; null si el motor no la acepta como estado posible.
     */
    static JuegoPartida estado(Application app, int apuesta, int fase, int turno, boolean jugada, int ronda, int ultima, Lado h, Lado r) {
        try {
            JuegoPartida p = JuegoBanco.empezar(app, apuesta, new Random(7));
            if (p == null) throw new AssertionError("no se pudo apostar " + apuesta);
            p.avanzar();
            JSONObject o = new JSONObject(p.guardar());
            o.put("fase", fase);
            o.put("turno", turno);
            o.put("jugada", jugada);
            o.put("ronda", ronda);
            o.put("ultima", ultima);
            Lado[] lados = {h, r};
            for (int j = 0; j < 2; j++) {
                JSONObject jug = o.getJSONArray("jugadores").getJSONObject(j);
                Lado l = lados[j];
                jug.put("mano", l.mano);
                jug.put("usada", l.usada);
                jug.put("plantado", l.plantado);
                jug.put("ganadas", l.ganadas);
                JSONArray valores = new JSONArray(), origen = new JSONArray();
                int[] robos = new int[9];
                int n = 0;
                if (l.mesa.length() > 0) {
                    String[] trozos = l.mesa.split(",");
                    for (int i = 0; i < trozos.length; i++) {
                        String t = trozos[i].trim();
                        if (Character.isDigit(t.charAt(0))) {
                            int v = Integer.parseInt(t);
                            valores.put(v);
                            origen.put("");
                            robos[n++] = v;
                        } else {
                            boolean menos = t.endsWith("-");
                            JuegoCarta c = JuegoCarta.leer(t.substring(0, 2));
                            valores.put(c.efecto(!menos));
                            origen.put(c.codigo());
                        }
                    }
                }
                jug.put("mesa", valores);
                jug.put("origen", origen);
                jug.put("mazo", JuegoArnes.mazoCon(Arrays.copyOf(robos, n)));
            }
            JuegoPartida q = JuegoPartida.recuperar(o.toString());
            if (q == null) return null;
            JuegoBanco.guardarPartida(app, q);
            return q;
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** El rectangulo de una vista en la captura de la actividad (px de pantalla). */
    static Rect enPantalla(View v) {
        int x = 0, y = 0;
        View p = v;
        while (p != null) {
            x += p.getLeft() + Math.round(p.getTranslationX());
            y += p.getTop() + Math.round(p.getTranslationY());
            if (!(p.getParent() instanceof View)) break;
            p = (View) p.getParent();
            x -= p.getScrollX();
            y -= p.getScrollY();
        }
        return new Rect(x, y, x + v.getWidth(), y + v.getHeight());
    }

    /** Un rectangulo de una vista (en sus px) llevado a la captura. */
    static Rect enPantalla(View v, RectF r) {
        Rect o = enPantalla(v);
        return new Rect(o.left + Math.round(r.left), o.top + Math.round(r.top), o.left + Math.round(r.right), o.top + Math.round(r.bottom));
    }

    /** Lo medido en una zona: el color de la tinta, la luminancia media de lo que tiene debajo y su contraste. */
    static final class Medida {
        int tinta, fondo;        // colores opacos (el del fondo, la media en luz lineal)
        double contraste;        // tinta contra la luz media del fondo
        int nTinta, nFondo;
        @Override public String toString() {
            return String.format(java.util.Locale.ROOT, "%.2f:1 (tinta %06X sobre %06X, %d/%d px)", contraste, tinta & 0xFFFFFF, fondo & 0xFFFFFF, nTinta, nFondo);
        }
    }

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    private static int srgb(double l) {
        double s = l <= 0.0031308 ? l * 12.92 : 1.055 * Math.pow(l, 1 / 2.4) - 0.055;
        return Math.max(0, Math.min(255, (int) Math.round(s * 255)));
    }

    /**
     * Mide en esa zona de la captura: el fondo es el color que mas hay; la tinta, lo que mas se aparta de el (el
     * nucleo de los trazos, sin los bordes suavizados). El contraste es el de la tinta contra la luz media del fondo
     * (la media en luz lineal: el grano de un pixel se promedia como lo hace el ojo). Si en la zona manda la tinta
     * (cifras muy gruesas) los papeles se cambian, pero la razon es la misma.
     */
    static Medida medir(Bitmap b, Rect z) {
        int x0 = Math.max(0, z.left), y0 = Math.max(0, z.top), x1 = Math.min(b.getWidth(), z.right), y1 = Math.min(b.getHeight(), z.bottom);
        int w = x1 - x0, h = y1 - y0;
        Medida m = new Medida();
        if (w <= 0 || h <= 0) return m;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, x0, y0, w, h);
        int[] cuenta = new int[4096];
        for (int p : px) cuenta[((p >> 20) & 0xF) << 8 | ((p >> 12) & 0xF) << 4 | ((p >> 4) & 0xF)]++;
        int mejor = 0;
        for (int i = 1; i < cuenta.length; i++) if (cuenta[i] > cuenta[mejor]) mejor = i;
        long sr = 0, sg = 0, sb = 0, n = 0;
        for (int p : px) {
            if ((((p >> 20) & 0xF) << 8 | ((p >> 12) & 0xF) << 4 | ((p >> 4) & 0xF)) != mejor) continue;
            sr += (p >> 16) & 0xFF; sg += (p >> 8) & 0xFF; sb += p & 0xFF; n++;
        }
        double br = sr / (double) n, bg = sg / (double) n, bb = sb / (double) n;
        double[] d = new double[px.length];
        for (int i = 0; i < px.length; i++) {
            double dr = ((px[i] >> 16) & 0xFF) - br, dg = ((px[i] >> 8) & 0xFF) - bg, db = (px[i] & 0xFF) - bb;
            d[i] = Math.sqrt(dr * dr + dg * dg + db * db);
        }
        double[] orden = d.clone();
        Arrays.sort(orden);
        double tope = orden[(int) Math.min(orden.length - 1, Math.round(orden.length * 0.995))];
        if (tope < 6) { m.contraste = 1; return m; }
        int[] tr = new int[px.length], tg = new int[px.length], tb = new int[px.length];
        int nt = 0;
        double lr = 0, lg = 0, lb = 0;
        int nf = 0;
        for (int i = 0; i < px.length; i++) {
            if (d[i] >= 0.85 * tope) {
                tr[nt] = (px[i] >> 16) & 0xFF; tg[nt] = (px[i] >> 8) & 0xFF; tb[nt] = px[i] & 0xFF; nt++;
            } else if (d[i] <= 0.25 * tope) {
                lr += lin((px[i] >> 16) & 0xFF); lg += lin((px[i] >> 8) & 0xFF); lb += lin(px[i] & 0xFF); nf++;
            }
        }
        if (nt == 0 || nf == 0) { m.contraste = 1; return m; }
        tr = Arrays.copyOf(tr, nt); tg = Arrays.copyOf(tg, nt); tb = Arrays.copyOf(tb, nt);
        Arrays.sort(tr); Arrays.sort(tg); Arrays.sort(tb);
        m.tinta = 0xFF000000 | tr[nt / 2] << 16 | tg[nt / 2] << 8 | tb[nt / 2];
        double lumFondo = 0.2126 * lr / nf + 0.7152 * lg / nf + 0.0722 * lb / nf;
        m.fondo = 0xFF000000 | srgb(lr / nf) << 16 | srgb(lg / nf) << 8 | srgb(lb / nf);
        double lt = AppPalette.luminance(m.tinta);
        m.contraste = lt > lumFondo ? (lt + 0.05) / (lumFondo + 0.05) : (lumFondo + 0.05) / (lt + 0.05);
        m.nTinta = nt;
        m.nFondo = nf;
        return m;
    }

    /** La zona de la cifra Aurebesh de una carta pintada en {@code r} (con o sin cifra de ayuda debajo). */
    static RectF zonaCifra(RectF r, boolean conAyuda, float dp) {
        float w = r.width(), h = r.height();
        boolean ayuda = conAyuda && h >= 30f * dp;
        float alto = h * (ayuda ? 0.27f : 0.31f), cy = r.top + h * (ayuda ? 0.42f : 0.5f);
        return new RectF(r.centerX() - w * 0.40f, cy - alto / 2f, r.centerX() + w * 0.40f, cy + alto / 2f);
    }

    /** La zona de la cifra normal de ayuda de una carta pintada en {@code r}. */
    static RectF zonaAyuda(RectF r, float dp) {
        float h = r.height();
        float t = Math.max(8f * dp, Math.min(h * 0.15f, 15f * dp));
        float cy = r.top + h * 0.775f;
        return new RectF(r.centerX() - t * 0.5f, cy - t * 0.42f, r.centerX() + t * 0.5f, cy + t * 0.42f);
    }

    static void recortar(Bitmap b, Rect z, int escala, String nombre) throws Exception {
        int x0 = Math.max(0, z.left), y0 = Math.max(0, z.top), x1 = Math.min(b.getWidth(), z.right), y1 = Math.min(b.getHeight(), z.bottom);
        Bitmap c = Bitmap.createBitmap(b, x0, y0, x1 - x0, y1 - y0);
        Bitmap g = Bitmap.createScaledBitmap(c, c.getWidth() * escala, c.getHeight() * escala, false);
        JuegoVistaArnes.guardar(g, nombre);
    }

    static Activity actividad(View v) { return (Activity) v.getContext(); }

    /** La franja central de la pastilla de la marca del panel (solo su relleno y su texto). */
    static Rect zonaPastilla(JuegoTablero t, float dp, float sp) {
        RectF rc = t.rectContador();
        float hCont = rc.height() / 0.62f;
        float alto = Math.min(30f * dp, hCont * 0.6f);
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        p.setTextSize(Math.min(13f * sp, alto * 0.56f));
        float ancho = p.measureText(t.marca()) + alto * 0.9f;
        float der = t.getWidth() - t.rectHueco(0).left - 2 * dp;
        return enPantalla(t, new RectF(der - ancho + alto * 0.45f, rc.centerY() - alto * 0.22f, der - alto * 0.45f, rc.centerY() + alto * 0.22f));
    }

    /** La zona del nombre del jugador en un panel alto (sobre el contador, a la izquierda). */
    static Rect zonaNombre(JuegoTablero t, float dp) {
        RectF rc = t.rectContador();
        return enPantalla(t, new RectF(rc.left, rc.top - 46 * dp, rc.left + 110 * dp, rc.top - 14 * dp));
    }

    /** Una vista en la captura, metida hacia dentro esos px por cada lado. */
    static Rect dentro(View v, float mx, float my) {
        Rect r = enPantalla(v);
        return new Rect(r.left + Math.round(mx), r.top + Math.round(my), r.right - Math.round(mx), r.bottom - Math.round(my));
    }

    static double lum(int c) {
        return 0.2126 * lin((c >> 16) & 0xFF) + 0.7152 * lin((c >> 8) & 0xFF) + 0.0722 * lin(c & 0xFF);
    }

    static double razon(double a, double b) { return a > b ? (a + 0.05) / (b + 0.05) : (b + 0.05) / (a + 0.05); }

    /**
     * El contraste de lo escrito en una carta contra lo que tiene EXACTAMENTE debajo: la carta se pinta dos veces
     * sobre {@code base}, con su rotulo y sin el; los pixeles que cambian son la tinta, y lo que habia en ellos en
     * la carta sin rotulo es su fondo (con la bruma, el grano, el brillo y el resplandor que le toquen).
     * {@code zonaAyuda}: mide la cifra normal de ayuda en vez de la cifra Aurebesh.
     * Devuelve {contraste contra la luz media del fondo, px de tinta, px entre el fin de la bruma y la cifra}.
     */
    static double[] cifraDeCarta(JuegoCristal k, int base, float wPx, float hPx, int tipo, String signo, String cifras, boolean ayuda, boolean zonaAyuda) {
        int w = Math.round(wPx) + 24, h = Math.round(hPx) + 24;
        RectF r = new RectF(12, 12, 12 + wPx, 12 + hPx);
        Bitmap con = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), sin = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c1 = new android.graphics.Canvas(con), c2 = new android.graphics.Canvas(sin);
        c1.drawColor(base);
        c2.drawColor(base);
        k.carta(c1, r, tipo, signo, cifras, ayuda);
        k.carta(c2, r, tipo, "", "", ayuda);
        int[] a = new int[w * h], b = new int[w * h];
        con.getPixels(a, 0, w, 0, 0, w, h);
        sin.getPixels(b, 0, w, 0, 0, w, h);
        float corte = r.top + hPx * 0.66f;
        java.util.HashMap<Integer, Integer> veces = new java.util.HashMap<>();
        int n = 0, y0 = h;
        double suma = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            if (a[i] == b[i] || (y >= corte) != zonaAyuda) continue;
            veces.merge(a[i], 1, Integer::sum);
            suma += lum(b[i]);
            y0 = Math.min(y0, y);
            n++;
        }
        if (n == 0) return new double[]{0, 0, 0};
        int real = 0, max = 0;
        for (java.util.Map.Entry<Integer, Integer> e : veces.entrySet()) if (e.getValue() > max) { max = e.getValue(); real = e.getKey(); }
        return new double[]{razon(lum(real), suma / n), n, y0 - (r.top + hPx * JuegoCristal.BRUMA_FIN)};
    }
}
