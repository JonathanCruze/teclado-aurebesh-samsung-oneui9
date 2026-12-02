package com.aurebesh.teclado;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Reconocedor de escritura deslizando el dedo (estilo SHARK2): compara el trazo del usuario con la
 * polilinea ideal de cada palabra del diccionario (los centros de sus teclas) en posicion y forma, y suma la
 * frecuencia de la palabra en la misma escala que {@code Dictionary} (ln del rango). Tolera que el trazo empiece o
 * acabe en la tecla vecina ({@link #END_RADIUS}, {@link #END_SIGMA}), da mas peso a la geometria en los trazos largos
 * ({@link #LEN_GAIN_KEYS}) y, si se le dice la palabra anterior, prefiere la que suele seguirla ({@link #CTX_WEIGHT}).
 * <p>
 * El indice se construye una vez por (diccionario, geometria de teclas): secuencias de teclas empaquetadas
 * en un {@code byte[]}, longitud ideal de cada palabra y cubos por (primera letra, ultima letra). Una vez
 * construido es inmutable; {@link #decode} esta sincronizado porque reutiliza sus buffers de trabajo y no
 * reserva memoria en el bucle caliente. Java puro, sin clases de Android: se prueba sin Robolectric.
 * Todo ocurre en el telefono.
 */
final class SwipeDecoder {

    // ------------------------------------------------------------------ constantes de ajuste (un solo sitio)

    /** Puntos a los que se remuestrean el trazo y cada plantilla. */
    static final int N = 32;
    /** Tunel sin coste alrededor de la plantilla, en anchos de tecla. */
    static final float TUNNEL = 0.25f;
    /** Desviacion del canal de posicion, en anchos de tecla. */
    static final float SIGMA_LOC = 0.35f;
    /** Desviacion del canal de forma (polilineas normalizadas, adimensional). */
    static final float SIGMA_SHAPE = 0.10f;
    /**
     * Desviacion del canal de excursion: la mayor distancia puntual (en anchos de tecla, fuera del tunel) entre el
     * trazo y la plantilla. Castiga a la palabra que no pasa por donde si paso el dedo (o al reves), aunque el resto
     * coincida: con solo el error medio, "tenido" le ganaba por frecuencia a un "teclado" trazado perfecto.
     */
    static final float SIGMA_FAR = 1.0f;
    /** Peso de los dos primeros y los dos ultimos puntos en el canal de posicion. */
    static final float END_WEIGHT = 3f;
    /**
     * Radio, en anchos de tecla, para elegir las posibles primera y ultima tecla del trazo. Con 0.8 (hasta la 2.8) la
     * palabra ni se consideraba si el dedo empezaba o acababa en la mitad lejana de la tecla vecina: era la primera
     * causa de fallo con ruido de dedo creible. 1.5 cubre la vecina entera; lo que cuesta alejarse lo pone END_SIGMA.
     */
    static final float END_RADIUS = 1.5f;
    /**
     * En los trazos cortos el radio sigue siendo el de siempre: hasta END_SHORT_KEYS teclas de largo vale END_RADIUS_SHORT
     * y crece hasta END_RADIUS a las END_LONG_KEYS. En una palabra de dos letras los extremos son toda la informacion
     * (y un toque que resbala no debe encontrar mas palabras que antes).
     */
    static final float END_RADIUS_SHORT = 0.8f, END_SHORT_KEYS = 2.5f, END_LONG_KEYS = 3.5f;
    /** Tolerancia de longitud: max(LEN_TOL_KEYS * keyW, LEN_TOL_FRAC * longitud del trazo). */
    static final float LEN_TOL_KEYS = 1.5f;
    static final float LEN_TOL_FRAC = 0.30f;
    /** Se descarta el gesto (no se escribe nada) si la mejor puntuacion o su error de posicion superan esto. */
    static final float REJECT_SCORE = 24f;
    static final float REJECT_LOC = 1.2f;
    /** Pausa minima (ms) y desplazamiento maximo (anchos de tecla) que insinuan una letra doble. */
    static final long DWELL_MS = 150;
    static final float DWELL_MOVE = 0.25f;
    /** Las pausas a menos de esto (anchos de tecla) del principio o del final del trazo no cuentan. */
    static final float DWELL_END = 0.8f;
    /** La pausa se atribuye a la tecla cuyo centro queda a menos de esto (anchos de tecla). */
    static final float DWELL_RADIUS = 0.6f;
    /**
     * Ajuste de puntuacion por pausa: a favor de la palabra que lleva esa letra doble. A la que la lleva simple ya no
     * se le resta nada: pararse a buscar la letra siguiente es lo normal en una palabra dificil, y ese castigo hacia
     * ganar a palabras que ni pasaban por la tecla.
     */
    static final float DWELL_BONUS = 2.0f;
    /** Lado del bucle con el que se dibuja una letra doble en la plantilla (fraccion de la tecla). */
    static final float LOOP = 0.25f;
    /** Resultados devueltos (el primero se escribe; el resto van a la barra). */
    static final int MAX_RESULTS = 4;
    /** Longitud maxima de palabra indexada. */
    static final int MAX_WORD = 24;
    /** Rango ficticio de las palabras aprendidas por el usuario. */
    static final int PERSONAL_RANK = 2000;
    /** Rango ficticio de una entrada larga del lexico Star Wars (mas de cinco letras), como SW_LONG_SCORE del diccionario. */
    static final int SAGA_RANK = 800;
    /**
     * Desviacion (anchos de tecla, fuera del tunel) de un termino propio para la distancia entre los extremos del trazo
     * y la primera y ultima tecla de la palabra; 0 lo apaga. Con el radio de {@link #END_RADIUS} ampliado, es lo que hace
     * que empezar en la tecla vecina cueste, pero no impida, la palabra.
     */
    static final float END_SIGMA = 0.3f;
    /**
     * Los trazos de mas de estas teclas de largo multiplican su puntuacion geometrica por longitud / LEN_GAIN_KEYS
     * (hasta {@link #LEN_GAIN_MAX}); 0 lo apaga. El error de posicion es una media sobre todo el trazo: en una palabra
     * larga, una letra de mas o de menos se diluia y ganaba la forma mas frecuente ("interrumpida" -> "interrumpa").
     */
    static final float LEN_GAIN_KEYS = 6f;
    static final float LEN_GAIN_MAX = 3f;
    /** Peso de la bonificacion de {@link Bigrams#bonus} (contexto de la palabra anterior) en la puntuacion; 0 lo apaga. */
    static final float CTX_WEIGHT = 2f;
    /** Seguidoras de la palabra anterior que se consultan como mucho. */
    static final int CTX_MAX = 24;
    /** Rango ficticio de un nombre propio de la lista del idioma que no esta en el diccionario (o esta mas abajo). */
    static final int PROPER_RANK = 3000;

    private static final int TOP = MAX_RESULTS + 8;     // candidatos conservados antes de filtrar
    private static final int MAX_DWELLS = 4;
    private static final int TEMPLATE_CAP = MAX_WORD * 4 + 4;

    // ------------------------------------------------------------------ tipos

    /** Instantanea de las teclas de letras de la vista: letra, centro en px, y ancho y alto de una tecla. */
    static final class Geometry {
        final char[] letter;
        final float[] cx, cy;
        final float keyW, keyH;
        final float keyY;        // unidad vertical: la menor de las dos (en vertical, igual que el ancho; en apaisado, el alto)
        private final int[] index = new int[512];

        Geometry(char[] letter, float[] cx, float[] cy, float keyW, float keyH) {
            this.letter = letter; this.cx = cx; this.cy = cy; this.keyW = keyW; this.keyH = keyH;
            this.keyY = Math.min(keyW, keyH);
            java.util.Arrays.fill(index, -1);
            for (int i = 0; i < letter.length; i++) if (letter[i] < index.length) index[letter[i]] = i;
        }

        /** Posicion de la letra en los arrays, o -1 si no tiene tecla. */
        int indexOf(char c) { return c < index.length ? index[c] : -1; }

        /** Tecla mas cercana a un punto (indice), o -1 si no hay teclas. */
        int nearest(float x, float y) {
            int best = -1;
            float bd = Float.MAX_VALUE;
            for (int i = 0; i < letter.length; i++) {
                float dx = (cx[i] - x) / keyW, dy = (cy[i] - y) / keyY, d = dx * dx + dy * dy;   // en teclas
                if (d < bd) { bd = d; best = i; }
            }
            return best;
        }

        boolean sameAs(Geometry o) {
            if (o == null || o.letter.length != letter.length || o.keyW != keyW || o.keyH != keyH) return false;
            for (int i = 0; i < letter.length; i++) {
                if (o.letter[i] != letter[i] || o.cx[i] != cx[i] || o.cy[i] != cy[i]) return false;
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ indice

    private final Dictionary dict;
    private final Geometry geo;
    private final int keys;                  // numero de teclas de la geometria
    private final byte[] seq;                // secuencias de teclas de todas las palabras, una tras otra
    private final int[] offset;              // offset[r]..offset[r+1]: secuencia de la palabra de rango r (vacia si no se indexa)
    private final float[] idealLen;          // longitud de la polilinea ideal, en px
    private final byte[] doubles;            // numero de letras dobles de cada palabra
    private final int[][] bucket;            // [primera * keys + ultima] -> rangos, de mas a menos frecuente
    private final String[] properWord;       // nombres propios fuera del indice (minusculas, con tildes)
    private final byte[][] properSeq;        // sus secuencias de teclas
    private final float[] properLen;         // y la longitud ideal de cada una
    private final byte[] properDbl;
    private final float[] properLog;         // ln(rango ficticio + 1) de cada una
    private final boolean[] properRegional;  // es de la lista de Mexico, no un nombre propio
    private final java.util.BitSet dailyRank = new java.util.BitSet();      // rangos del indice que deslizan con Dictionary.GLIDE_DAILY

    // Ajustes por instancia: valen las constantes; el banco de pruebas los cambia en su propio reconocedor para comparar
    float endRadius = END_RADIUS, endSigma = END_SIGMA, lenGainKeys = LEN_GAIN_KEYS, ctxWeight = CTX_WEIGHT;
    private boolean v28;                     // reproduce el reconocedor de la 2.8 (solo para el banco de pruebas)

    // Buffers de trabajo (reutilizados; de ahi que decode este sincronizado)
    private final float[] ux = new float[N], uy = new float[N], nux = new float[N], nuy = new float[N];
    private final float[] tx = new float[TEMPLATE_CAP], ty = new float[TEMPLATE_CAP];
    private final float[] rx = new float[N], ry = new float[N], ntx = new float[N], nty = new float[N];
    private final int[] topRank = new int[TOP];
    private final float[] topScore = new float[TOP], topLoc = new float[TOP];
    private final String[] topWord = new String[TOP];      // solo para palabras aprendidas (sin rango)
    private final float[] topGeo = new float[TOP];         // coste geometrico de cada una (sin frecuencia ni contexto)
    private final boolean[] topLent = new boolean[TOP];    // su nota de frecuencia es prestada (rango ficticio)
    private float insGeo;                                  // lo mismo, para la candidata que se va a insertar
    private boolean insLent;
    /** Nota de frecuencia de un extra: propia (aprendida, o avalada por el contexto), prestada, o prestada que ademas cede en el empate. */
    private static final int OWN = 0, LENT = 1, LENT_TIES = 2;
    private final int[] dwellKeys = new int[MAX_DWELLS];
    private final int[] startKeys = new int[12], endKeys = new int[12];   // con el radio de 1.5 caben hasta nueve teclas
    private final byte[] tmpSeq = new byte[MAX_WORD];
    private final int[] ctxRank = new int[2 * CTX_MAX];        // hasta CTX_MAX aprendidas y CTX_MAX de la tabla
    private float lastLoc;                                   // error de posicion del ultimo candidato puntuado
    private float gain = 1f;                                 // factor de longitud del trazo en curso

    /**
     * Construye el indice para un diccionario y una geometria (unas decenas de ms; hacerlo fuera del hilo principal).
     * Entran las palabras de {@link Dictionary#glideSize} (toda la lista) y, aparte, los nombres propios del idioma
     * que la lista no trae ({@link Dictionary#glideProper}).
     */
    SwipeDecoder(Dictionary dict, Geometry geo) { this(dict, geo, dict.glideSize()); }

    /** Como el anterior, indexando solo las {@code count} palabras mas frecuentes (para pruebas). */
    SwipeDecoder(Dictionary dict, Geometry geo, int count) {
        this.dict = dict;
        this.geo = geo;
        keys = geo.letter.length;
        count = Math.max(0, Math.min(count, dict.size()));
        offset = new int[count + 1];
        idealLen = new float[count];
        doubles = new byte[count];
        byte[] buf = new byte[count * 8];
        int[] bucketSize = new int[keys * keys];
        int pos = 0;
        for (int r = 0; r < count; r++) {
            offset[r] = pos;
            String plain = Dictionary.deaccent(dict.word(r));
            int len = plain.length();
            if (len < 2 || len > MAX_WORD) continue;
            boolean ok = true;
            int dbl = 0, m = 0;
            for (int i = 0; i < len && ok; i++) {
                char ch = plain.charAt(i);
                if (ch == '\u00df') {                             // eszett sin tecla propia: se desliza como "ss"
                    int k = geo.indexOf('s');
                    if (k < 0 || m + 2 > MAX_WORD) { ok = false; break; }
                    tmpSeq[m++] = (byte) k;
                    tmpSeq[m++] = (byte) k;
                    dbl++;
                    continue;
                }
                if (ch == '\u00fc' && geo.indexOf('\u00fc') < 0) ch = 'u';
                int k = geo.indexOf(ch);
                if (k < 0 || m >= MAX_WORD) ok = false;
                else {
                    tmpSeq[m] = (byte) k;
                    if (m > 0 && tmpSeq[m - 1] == k) dbl++;
                    m++;
                }
            }
            if (!ok) continue;
            len = m;
            if (pos + len > buf.length) buf = java.util.Arrays.copyOf(buf, buf.length * 2);
            System.arraycopy(tmpSeq, 0, buf, pos, len);
            pos += len;
            idealLen[r] = polylineLength(tmpSeq, len);
            doubles[r] = (byte) dbl;
            bucketSize[tmpSeq[0] * keys + tmpSeq[len - 1]]++;
        }
        offset[count] = pos;
        seq = java.util.Arrays.copyOf(buf, pos);
        bucket = new int[keys * keys][];
        for (int b = 0; b < bucket.length; b++) bucket[b] = new int[bucketSize[b]];
        int[] fill = new int[keys * keys];
        for (int r = 0; r < count; r++) {
            int len = offset[r + 1] - offset[r];
            if (len == 0) continue;
            int b = seq[offset[r]] * keys + seq[offset[r + 1] - 1];
            bucket[b][fill[b]++] = r;
        }
        // Nombres propios y marcas del idioma que la lista no trae (o trae muy abajo): pocos, se recorren enteros
        String[] props = dict.glideProper();
        ArrayList<String> pw = new ArrayList<>();
        ArrayList<byte[]> ps = new ArrayList<>();
        for (int i = 0; i < props.length; i++) {
            String p = props[i];
            int own = dict.rankOf(p), twin = dict.rankOf(Dictionary.deaccent(p));
            if ((own >= 0 && own < count && own <= PROPER_RANK) || (twin >= 0 && twin < count && twin <= PROPER_RANK)) continue;
            int m = keySeq(p, tmpSeq);
            if (m < 2) continue;
            pw.add(p);
            ps.add(java.util.Arrays.copyOf(tmpSeq, m));
        }
        int properCount = pw.size();
        // Palabras de la lista de Mexico: las que la lista general no trae van con los propios; las de su cola, con mejor nota
        String[] regional = dict.glideRegional();
        for (int i = 0; i < regional.length; i++) {
            String p = regional[i];
            int own = dict.rankOf(p);
            if (own >= 0) {                              // de la cola de la lista: solo las de uso diario mejoran su nota
                if (own > Dictionary.GLIDE_DAILY && own < count && dict.regionalDaily(p)) dailyRank.set(own);
                continue;
            }
            int m = keySeq(p, tmpSeq);
            if (m < 2) continue;
            pw.add(p);
            ps.add(java.util.Arrays.copyOf(tmpSeq, m));
        }
        properWord = pw.toArray(new String[0]);
        properSeq = ps.toArray(new byte[0][]);
        properLen = new float[properWord.length];
        properDbl = new byte[properWord.length];
        properLog = new float[properWord.length];
        properRegional = new boolean[properWord.length];
        for (int i = 0; i < properWord.length; i++) {
            properRegional[i] = i >= properCount;
            properLog[i] = (float) Math.log((properRegional[i] ? dict.glideRegionalRank(properWord[i]) : PROPER_RANK) + 1);
            byte[] s = properSeq[i];
            properLen[i] = polylineLength(s, s.length);
            int dbl = 0;
            for (int k = 1; k < s.length; k++) if (s[k] == s[k - 1]) dbl++;
            properDbl[i] = (byte) dbl;
        }
    }

    /** Secuencia de teclas de una palabra en {@code out}; devuelve su longitud, o -1 si alguna letra no tiene tecla. */
    private int keySeq(String word, byte[] out) {
        String plain = Dictionary.deaccent(word);
        int m = 0;
        for (int i = 0; i < plain.length(); i++) {
            char ch = plain.charAt(i);
            if (ch == '\u00df') {
                int k = geo.indexOf('s');
                if (k < 0 || m + 2 > out.length) return -1;
                out[m++] = (byte) k;
                out[m++] = (byte) k;
                continue;
            }
            if (ch == '\u00fc' && geo.indexOf('\u00fc') < 0) ch = 'u';
            int k = geo.indexOf(ch);
            if (k < 0 || m >= out.length) return -1;
            out[m++] = (byte) k;
        }
        return m;
    }

    /**
     * Deja este reconocedor como el de la version 2.8: extremos a 0.8 teclas, sin ganancia por longitud, sin contexto,
     * sin nombres propios aparte y con el castigo por pausa. Solo para que el banco de pruebas compare antes y despues
     * con los mismos trazos (construyase ademas con las palabras que indexaba la 2.8: nucleo + 40 000).
     */
    void comoLa28() {
        endRadius = 0.8f;
        endSigma = 0f;
        lenGainKeys = 0f;
        ctxWeight = 0f;
        v28 = true;
    }

    /** El indice sirve para este diccionario y esta geometria tal cual. */
    boolean matches(Dictionary d, Geometry g) { return d == dict && geo.sameAs(g); }

    Geometry geometry() { return geo; }

    String language() { return dict.lang; }

    private float polylineLength(byte[] s, int len) {
        float l = 0;
        for (int i = 1; i < len; i++) {
            float dx = geo.cx[s[i]] - geo.cx[s[i - 1]], dy = geo.cy[s[i]] - geo.cy[s[i - 1]];
            l += (float) Math.sqrt(dx * dx + dy * dy);
        }
        return l;
    }

    // ------------------------------------------------------------------ reconocimiento

    /**
     * Reconoce un trazo (puntos en px de la vista, tiempos en ms) y devuelve hasta {@link #MAX_RESULTS}
     * palabras, la mejor primero, en la forma del diccionario (con tildes; las contracciones inglesas con
     * apostrofo). Lista vacia si el gesto no se parece a ninguna palabra. Sin reservas en el bucle caliente.
     */
    synchronized List<String> decode(float[] x, float[] y, long[] t, int n) { return decode(x, y, t, n, null, null); }

    /**
     * Como {@link #decode(float[], float[], long[], int)}, con contexto: {@code prev} es la palabra anterior ("&lt;s&gt;" al
     * inicio de frase; null si no se sabe) y {@code bigrams} la tabla del idioma (null = sin contexto). Las seguidoras
     * habituales de {@code prev} que casan con el trazo ganan {@link #CTX_WEIGHT} x {@link Bigrams#bonus}: tras "muchas",
     * un trazo dudoso es "gracias".
     */
    synchronized List<String> decode(float[] x, float[] y, long[] t, int n, String prev, Bigrams bigrams) {
        List<String> out = new ArrayList<>(MAX_RESULTS + 1);
        if (n < 2 || keys == 0) return out;
        float keyW = geo.keyW;
        float len = 0;
        for (int i = 1; i < n; i++) {
            float dx = x[i] - x[i - 1], dy = y[i] - y[i - 1];
            len += (float) Math.sqrt(dx * dx + dy * dy);
        }
        if (len <= 0) return out;
        resample(x, y, n, ux, uy);
        normalize(ux, uy, nux, nuy, keyW);
        float radius = endRadius;
        if (radius > END_RADIUS_SHORT) {                    // los trazos cortos, con el radio corto
            float f = (len / keyW - END_SHORT_KEYS) / (END_LONG_KEYS - END_SHORT_KEYS);
            radius = END_RADIUS_SHORT + Math.max(0f, Math.min(1f, f)) * (radius - END_RADIUS_SHORT);
        }
        int ns = keysNear(x[0], y[0], radius * keyW, startKeys);
        int ne = keysNear(x[n - 1], y[n - 1], radius * keyW, endKeys);
        int dwells = findDwells(x, y, t, n, keyW, dwellKeys);
        float lenTol = Math.max(LEN_TOL_KEYS * keyW, LEN_TOL_FRAC * len);
        float loopLen = 2 * LOOP * (geo.keyW + geo.keyH) * 2;     // perimetro aproximado de un bucle
        int maxLetters = (int) (len / keyW) + 3;
        gain = lenGainKeys > 0 ? Math.max(1f, Math.min(LEN_GAIN_MAX, len / (lenGainKeys * keyW))) : 1f;
        int found = 0;
        // Contexto: las seguidoras habituales de la palabra anterior se puntuan primero, con su bonificacion
        int ctxN = 0;
        if (prev != null && bigrams != null && ctxWeight > 0) {
            List<String> next = bigrams.context(prev, CTX_MAX, CTX_MAX);
            for (int i = 0; i < next.size() && ctxN < ctxRank.length; i++) {
                String w = next.get(i);
                float bonus = (float) bigrams.glideBonus(prev, w);
                if (bonus <= 0) continue;
                int r = dict.rankOf(w);
                if (r >= 0 && r < idealLen.length && offset[r + 1] > offset[r]) {
                    ctxRank[ctxN++] = r;
                    if (!eligible(r, ns, ne, len, lenTol, loopLen, maxLetters)) continue;
                    boolean learned = r >= dict.coreSize() && r > PERSONAL_RANK && dict.personal().contains(w);
                    float g = score(offset[r], offset[r + 1] - offset[r], doubles[r], dwells);
                    insGeo = g;
                    insLent = false;                     // el contexto la avala
                    float s = g + (learned ? (float) Math.log(PERSONAL_RANK + 1) : prior(r)) - ctxWeight * bonus;
                    found = insert(found, r, null, s, lastLoc);
                } else if (r < 0 && (dict.personal().contains(w) || dict.properForm(w) != null)) {
                    found = extra(w, (float) Math.log(PERSONAL_RANK + 1) - ctxWeight * bonus, OWN, found, maxLetters, ns, ne, len, lenTol, loopLen, dwells);
                } else if (r < 0 && !v28 && dict.regionalGlide(w)) {       // nueva de la lista de Mexico: con su rango de siempre
                    found = extra(w, (float) Math.log(dict.glideRegionalRank(w) + 1) - ctxWeight * bonus, OWN, found, maxLetters, ns, ne, len, lenTol, loopLen, dwells);
                }
            }
        }
        for (int a = 0; a < ns; a++) {
            for (int b = 0; b < ne; b++) {
                int[] ranks = bucket[startKeys[a] * keys + endKeys[b]];
                for (int ri = 0; ri < ranks.length; ri++) {
                    int r = ranks[ri];
                    int off = offset[r], wl = offset[r + 1] - off;
                    if (wl > maxLetters) continue;
                    float il = idealLen[r];
                    boolean lenOk = Math.abs(il - len) <= lenTol
                            || (doubles[r] > 0 && Math.abs(il + doubles[r] * loopLen - len) <= lenTol);
                    if (!lenOk) continue;
                    float prior = prior(r);
                    if (found >= TOP && prior - DWELL_BONUS * dwells >= topScore[TOP - 1]) continue;             // ni perfecto entraria
                    if (ctxN > 0 && contains(ctxRank, ctxN, r)) continue;                                       // ya puntuada con su contexto
                    float s = score(off, wl, doubles[r], dwells);
                    insGeo = s;
                    insLent = !v28 && dailyRank.get(r);
                    s += prior;
                    found = insert(found, r, null, s, lastLoc);
                }
            }
        }
        // Palabras aprendidas y lexico Star Wars: pocas, se recorren enteras con un rango ficticio
        Set<String> personal = dict.personal();
        if (!personal.isEmpty()) {
            float pLog = (float) Math.log(PERSONAL_RANK + 1);
            for (String p : personal) {
                int own = dict.rankOf(p);
                if (own >= 0 && own < dict.coreSize()) continue;         // del nucleo: ya esta en el indice con su rango
                // una aprendida de la cola de la lista puntua como aprendida, no con su rango real (aunque este indexada)
                found = extra(p, pLog, OWN, found, maxLetters, ns, ne, len, lenTol, loopLen, dwells);
            }
        }
        String[] lexicon = dict.glideLexicon();
        for (int li = 0; li < lexicon.length; li++) {
            String w = lexicon[li];
            int rank = w.length() > 5 ? SAGA_RANK : PERSONAL_RANK;       // como en Dictionary: las largas pesan algo mas
            int own = dict.rankOf(w);
            if (own >= 0 && own <= rank) continue;                       // ya indexada con mejor rango
            found = extra(w, (float) Math.log(rank + 1), LENT_TIES, found, maxLetters, ns, ne, len, lenTol, loopLen, dwells);
        }
        if (!v28 && properWord.length > 0) {
            for (int i = 0; i < properWord.length; i++) {
                byte[] s = properSeq[i];
                int wl = s.length, dbl = properDbl[i];
                if (wl > maxLetters || !contains(startKeys, ns, s[0]) || !contains(endKeys, ne, s[wl - 1])) continue;
                float il = properLen[i];
                if (Math.abs(il - len) > lenTol && !(dbl > 0 && Math.abs(il + dbl * loopLen - len) <= lenTol)) continue;
                // la que el usuario guardo por su cuenta va con las aprendidas
                if (properRegional[i] ? !dict.regionalGlide(properWord[i]) : dict.properForm(properWord[i]) == null) continue;
                float g = scoreSeq(s, 0, wl, dbl, dwells);
                insGeo = g;
                insLent = true;
                found = insert(found, -1, properWord[i], g + properLog[i], lastLoc);
            }
        }
        if (found == 0) return out;
        // Filtro de palabras vetadas y rechazo del gesto
        int first = -1;
        for (int i = 0; i < found; i++) {
            String w = topWord[i] != null ? topWord[i] : dict.word(topRank[i]);
            if (dict.vetoed(w)) continue;
            first = i;
            break;
        }
        if (first < 0 || topScore[first] > REJECT_SCORE * gain || topLoc[first] > REJECT_LOC) return out;
        if (!v28 && topLent[first]) yieldToCore(first, found);
        for (int i = first; i < found && out.size() < MAX_RESULTS; i++) {
            String w = topWord[i] != null ? topWord[i] : dict.word(topRank[i]);
            if (dict.vetoed(w) || out.contains(w)) continue;
            out.add(w);
        }
        // La hermana con o sin tilde de la mejor (misma secuencia de teclas) siempre va justo despues
        if (topWord[first] == null) {
            String sibling = sibling(topRank[first]);
            if (sibling != null && !out.contains(sibling)) {
                if (out.size() >= MAX_RESULTS) out.remove(out.size() - 1);
                out.add(Math.min(1, out.size()), sibling);
            }
        }
        for (int i = 0; i < out.size(); i++) {
            String c = dict.contraction(out.get(i));
            if (c != null) out.set(i, c);
        }
        return out;
    }

    /** Palabra mas frecuente distinta de {@code r} con exactamente la misma secuencia de teclas, o null. */
    private String sibling(int r) {
        int off = offset[r], wl = offset[r + 1] - off;
        int[] ranks = bucket[seq[off] * keys + seq[off + wl - 1]];
        for (int i = 0; i < ranks.length; i++) {
            int o = ranks[i];
            if (o == r || offset[o + 1] - offset[o] != wl) continue;
            int oo = offset[o];
            boolean same = true;
            for (int k = 0; k < wl && same; k++) same = seq[oo + k] == seq[off + k];
            if (same) {
                String w = dict.word(o);
                if (!dict.vetoed(w)) return w;
            }
        }
        return null;
    }

    private static boolean contains(int[] arr, int n, int v) {
        for (int i = 0; i < n; i++) if (arr[i] == v) return true;
        return false;
    }

    /** Teclas cuyo centro queda a menos de {@code radius} del punto; si ninguna, la mas cercana. */
    private int keysNear(float x, float y, float radius, int[] out) {
        int n = 0;
        float rk = radius / geo.keyW;                       // radio en teclas: anisotropo (ancho y alto distintos)
        float r2 = rk * rk;
        for (int i = 0; i < keys && n < out.length; i++) {
            float dx = (geo.cx[i] - x) / geo.keyW, dy = (geo.cy[i] - y) / geo.keyY;
            if (dx * dx + dy * dy <= r2) out[n++] = i;
        }
        if (n == 0) { out[0] = geo.nearest(x, y); n = 1; }
        return n;
    }

    /**
     * Pausas del dedo (DWELL_MS sin moverse mas de DWELL_MOVE teclas) lejos de los extremos del trazo,
     * atribuidas a la tecla mas cercana. Devuelve cuantas teclas distintas anoto en {@code out}.
     */
    private int findDwells(float[] x, float[] y, long[] t, int n, float keyW, int[] out) {
        int count = 0;
        float maxMove2 = DWELL_MOVE * DWELL_MOVE;            // distancias al cuadrado en teclas
        float end2 = DWELL_END * DWELL_END;
        int i = 0;
        while (i < n - 1 && count < out.length) {
            int j = i + 1;
            boolean still = true;
            while (j < n && t[j] - t[i] < DWELL_MS) {
                if (keyDist2(x[i], y[i], x[j], y[j]) > maxMove2) { still = false; break; }
                j++;
            }
            if (!still || j >= n || keyDist2(x[i], y[i], x[j], y[j]) > maxMove2) { i++; continue; }
            while (j + 1 < n && keyDist2(x[i], y[i], x[j + 1], y[j + 1]) <= maxMove2) j++;
            float mx = (x[i] + x[j]) / 2f, my = (y[i] + y[j]) / 2f;
            if (keyDist2(mx, my, x[0], y[0]) > end2 && keyDist2(mx, my, x[n - 1], y[n - 1]) > end2) {
                int k = geo.nearest(mx, my);
                if (k >= 0 && keyDist2(mx, my, geo.cx[k], geo.cy[k]) <= DWELL_RADIUS * DWELL_RADIUS
                        && !contains(out, count, k)) out[count++] = k;
            }
            i = j + 1;
        }
        return count;
    }

    /** Distancia al cuadrado en unidades de tecla (ancho y alto por separado). */
    private float keyDist2(float ax, float ay, float bx, float by) {
        float dx = (ax - bx) / geo.keyW, dy = (ay - by) / geo.keyY;
        return dx * dx + dy * dy;
    }

    private static float dist2(float ax, float ay, float bx, float by) {
        float dx = ax - bx, dy = ay - by;
        return dx * dx + dy * dy;
    }

    /** Puntuacion geometrica de la palabra de secuencia seq[off..off+wl) (sin el termino de frecuencia). */
    private float score(int off, int wl, int dbl, int dwells) { return scoreSeq(seq, off, wl, dbl, dwells); }

    private float scoreSeq(byte[] s, int off, int wl, int dbl, int dwells) {
        int m = 0;
        for (int i = 0; i < wl; i++) { int k = s[off + i]; tx[m] = geo.cx[k]; ty[m] = geo.cy[k]; m++; }
        float best = channels(m);
        float bestLoc = lastLoc;
        if (dbl > 0) {                                   // variante con un bucle en cada letra doble
            m = 0;
            float lx = LOOP * geo.keyW, ly = LOOP * geo.keyH;
            for (int i = 0; i < wl; i++) {
                int k = s[off + i];
                float cx = geo.cx[k], cy = geo.cy[k];
                if (i > 0 && s[off + i - 1] == k) {
                    tx[m] = cx + lx; ty[m] = cy + ly; m++;
                    tx[m] = cx + lx; ty[m] = cy - ly; m++;
                    tx[m] = cx - lx; ty[m] = cy - ly; m++;
                    tx[m] = cx - lx; ty[m] = cy + ly; m++;
                } else { tx[m] = cx; ty[m] = cy; m++; }
            }
            float alt = channels(m);
            if (alt < best) { best = alt; bestLoc = lastLoc; }
        }
        lastLoc = bestLoc;
        for (int d = 0; d < dwells; d++) {               // una pausa insinua una letra doble en esa tecla
            int k = dwellKeys[d];
            boolean has = false, twice = false;
            for (int i = 0; i < wl; i++) {
                if (s[off + i] == k) { has = true; if (i > 0 && s[off + i - 1] == k) twice = true; }
            }
            if (twice) best -= DWELL_BONUS;
            else if (has && v28) best += DWELL_BONUS;
        }
        return best;
    }

    /** Nota de frecuencia de la palabra de rango {@code r}: ln(rango + 1), o la de una corriente si es de uso diario en Mexico. */
    private float prior(int r) {
        return (float) Math.log((!v28 && dailyRank.get(r) ? Dictionary.GLIDE_DAILY : r) + 1);
    }

    /** La palabra de rango {@code r} puede ser este trazo: empieza y acaba cerca de sus extremos y su longitud cabe. */
    private boolean eligible(int r, int ns, int ne, float len, float lenTol, float loopLen, int maxLetters) {
        int off = offset[r], wl = offset[r + 1] - off;
        if (wl == 0 || wl > maxLetters) return false;
        if (!contains(startKeys, ns, seq[off]) || !contains(endKeys, ne, seq[off + wl - 1])) return false;
        float il = idealLen[r];
        return Math.abs(il - len) <= lenTol || (doubles[r] > 0 && Math.abs(il + doubles[r] * loopLen - len) <= lenTol);
    }

    /** Canales gaussianos sobre la plantilla tx,ty[0..m); deja el error de posicion en lastLoc. */
    private float channels(int m) {
        resample(tx, ty, m, rx, ry);
        normalize(rx, ry, ntx, nty, geo.keyW);
        float keyW = geo.keyW;
        float loc = 0, wsum = 0, shape = 0, far = 0, ends = 0;
        for (int i = 0; i < N; i++) {
            float w = (i < 2 || i >= N - 2) ? END_WEIGHT : 1f;
            float ex = (ux[i] - rx[i]) / keyW, ey = (uy[i] - ry[i]) / geo.keyY;   // en teclas, cada eje con su tamano
            float d = (float) Math.sqrt(ex * ex + ey * ey) - TUNNEL;
            if (d > 0 && (i == 0 || i == N - 1)) ends += d * d;
            if (d > 0) { loc += w * d; if (d > far) far = d; }
            wsum += w;
            float sx = nux[i] - ntx[i], sy = nuy[i] - nty[i];
            shape += (float) Math.sqrt(sx * sx + sy * sy);
        }
        loc /= wsum;
        shape /= N;
        lastLoc = loc;
        float a = loc / SIGMA_LOC, b = shape / SIGMA_SHAPE, f = far / SIGMA_FAR;
        float cost = 0.5f * (a * a + b * b + f * f);
        if (endSigma > 0) cost += 0.5f * ends / (endSigma * endSigma);
        return cost * gain;
    }

    /**
     * Puntua una palabra que no esta en el indice (aprendida o del lexico Star Wars) con un ln(rango) dado, si su
     * secuencia de teclas cabe en el gesto y empieza y acaba cerca de sus extremos; devuelve el nuevo numero de mejores.
     */
    private int extra(String p, float pLog, int lent, int found, int maxLetters, int ns, int ne, float len, float lenTol, float loopLen, int dwells) {
        String plain = Dictionary.deaccent(p);
        int wl = plain.length();
        if (wl < 2 || wl > MAX_WORD || wl > maxLetters) return found;
        int dbl = 0, m = 0;
        for (int i = 0; i < wl; i++) {
            char ch = plain.charAt(i);
            if (ch == '\u00df') {
                int k = geo.indexOf('s');
                if (k < 0 || m + 2 > MAX_WORD) return found;
                tmpSeq[m++] = (byte) k; tmpSeq[m++] = (byte) k; dbl++;
                continue;
            }
            if (ch == '\u00fc' && geo.indexOf('\u00fc') < 0) ch = 'u';
            int k = geo.indexOf(ch);
            if (k < 0 || m >= MAX_WORD || m >= maxLetters) return found;
            tmpSeq[m] = (byte) k;
            if (m > 0 && tmpSeq[m - 1] == k) dbl++;
            m++;
        }
        wl = m;
        if (wl < 2 || !contains(startKeys, ns, tmpSeq[0]) || !contains(endKeys, ne, tmpSeq[wl - 1])) return found;
        float il = polylineLength(tmpSeq, wl);
        if (Math.abs(il - len) > lenTol && !(dbl > 0 && Math.abs(il + dbl * loopLen - len) <= lenTol)) return found;
        float g = scoreSeq(tmpSeq, 0, wl, dbl, dwells);
        insGeo = lent == LENT_TIES ? g + 1e-3f : g;      // la entrada del lexico cede tambien en el empate
        insLent = lent != OWN;
        return insert(found, -1, p, g + pLog, lastLoc);
    }

    /**
     * La mejor candidata lleva una nota de frecuencia prestada (un nombre propio, una entrada del lexico, una palabra de
     * la lista de Mexico: rangos ficticios, no medidos). Si entre las demas hay una palabra del nucleo del idioma que
     * encaja MEJOR con el trazo, pasa delante: la prestada solo gana cuando ademas es la que mejor se parece a lo
     * dibujado. Sin esto, "taco" escribia siempre "Tavo" y "nachos", "nacos": la vecina con rango ficticio ganaba aunque
     * el dedo pasara por el centro exacto de las teclas de la otra. Las que avala el contexto o guardo el usuario no ceden.
     * Con el mismo trazo exacto (letras en linea: "metida" y "Mérida", "dana" y "Danna") decide la frecuencia, como
     * siempre; salvo las entradas del lexico Star Wars, que ceden tambien en el empate ("aro" no es "Artoo", ni "rota"
     * "Rotta", ni "rebelión" "rebellion").
     */
    private void yieldToCore(int first, int found) {
        int core = dict.coreSize();
        for (int i = first + 1; i < found; i++) {
            if (topLent[i] || topRank[i] < 0 || topRank[i] >= core || topGeo[i] >= topGeo[first]) continue;
            if (dict.vetoed(dict.word(topRank[i]))) continue;
            float sc = topScore[i], loc = topLoc[i], geoI = topGeo[i];
            int rank = topRank[i];
            for (int k = i; k > first; k--) {
                topScore[k] = topScore[k - 1]; topRank[k] = topRank[k - 1]; topLoc[k] = topLoc[k - 1]; topWord[k] = topWord[k - 1];
                topGeo[k] = topGeo[k - 1]; topLent[k] = topLent[k - 1];
            }
            topScore[first] = sc; topRank[first] = rank; topLoc[first] = loc; topWord[first] = null;
            topGeo[first] = geoI; topLent[first] = false;
            return;
        }
    }

    /** Inserta en la lista ordenada de mejores (por puntuacion); devuelve el nuevo tamano. */
    private int insert(int found, int rank, String word, float score, float loc) {
        if (found >= TOP && score >= topScore[TOP - 1]) return found;
        int i = Math.min(found, TOP - 1);
        while (i > 0 && topScore[i - 1] > score) {
            topScore[i] = topScore[i - 1]; topRank[i] = topRank[i - 1]; topLoc[i] = topLoc[i - 1]; topWord[i] = topWord[i - 1];
            topGeo[i] = topGeo[i - 1]; topLent[i] = topLent[i - 1];
            i--;
        }
        topScore[i] = score; topRank[i] = rank; topLoc[i] = loc; topWord[i] = word;
        topGeo[i] = insGeo; topLent[i] = insLent;
        return Math.min(found + 1, TOP);
    }

    // ------------------------------------------------------------------ geometria

    /** Remuestrea la polilinea (px,py)[0..m) a N puntos equidistantes en ox,oy. */
    static void resample(float[] px, float[] py, int m, float[] ox, float[] oy) {
        if (m <= 0) return;
        float total = 0;
        for (int i = 1; i < m; i++) {
            float dx = px[i] - px[i - 1], dy = py[i] - py[i - 1];
            total += (float) Math.sqrt(dx * dx + dy * dy);
        }
        ox[0] = px[0]; oy[0] = py[0];
        int k = 1;
        if (total > 0) {
            float step = total / (N - 1), acc = 0;
            float ax = px[0], ay = py[0];
            for (int i = 1; i < m && k < N; i++) {
                float bx = px[i], by = py[i];
                float dx = bx - ax, dy = by - ay;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                while (acc + d >= step && k < N && d > 0) {
                    float f = (step - acc) / d;
                    float qx = ax + f * dx, qy = ay + f * dy;
                    ox[k] = qx; oy[k] = qy; k++;
                    d -= step - acc;
                    acc = 0;
                    ax = qx; ay = qy;
                    dx = bx - ax; dy = by - ay;
                }
                acc += d;
                ax = bx; ay = by;
            }
        }
        while (k < N) { ox[k] = px[m - 1]; oy[k] = py[m - 1]; k++; }
    }

    /** Traslada al centroide y divide por max(ancho, alto, minScale): forma sin posicion ni tamano. */
    static void normalize(float[] x, float[] y, float[] ox, float[] oy, float minScale) {
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        float sx = 0, sy = 0;
        for (int i = 0; i < N; i++) {
            float px = x[i], py = y[i];
            if (px < minX) minX = px; if (px > maxX) maxX = px;
            if (py < minY) minY = py; if (py > maxY) maxY = py;
            sx += px; sy += py;
        }
        float mx = sx / N, my = sy / N;
        float s = Math.max(Math.max(maxX - minX, maxY - minY), minScale);
        for (int i = 0; i < N; i++) { ox[i] = (x[i] - mx) / s; oy[i] = (y[i] - my) / s; }
    }
}
