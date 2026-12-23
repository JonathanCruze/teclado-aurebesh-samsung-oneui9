package com.aurebesh.teclado;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Motor del buscador de ajustes, sin vistas: compara lo que teclea la persona con el titulo, las palabras clave y el
 * texto de ayuda de cada ajuste.
 * <ul>
 * <li>Sin tildes ni mayusculas; guiones y signos cuentan como espacios ("auto-correct" = "auto correct").</li>
 * <li>Palabra por palabra: cada palabra buscada tiene que ser el principio de alguna palabra del ajuste. Asi "ia" no
 * encuentra "copias" ni "tema" encuentra "sistema", y "fila de numeros" encuentra "Fila de arriba · Numeros". En la
 * explicacion, las palabras de menos de cuatro letras tienen que estar enteras ("sol" no encuentra "solo").</li>
 * <li>Singular y plural valen lo mismo ("temas" = "tema", "colores" = "color", "doble" = "dobles").</li>
 * <li>Las frases corrientes llevan un verbo o un "teclado" que no dicen que ajuste se busca ("desactivar corrector",
 * "cambiar tema", "color del teclado"): esas palabras no se exigen; solo suben a quien ademas las lleva en el titulo
 * o en sus palabras clave. Si la frase solo tiene palabras de esas ("cambiar teclado"), se exigen todas.</li>
 * <li>Las palabras clave del idioma de la app pesan como tales; las de los otros dos idiomas encuentran ("swipe" con la
 * app en español) pero puntuan poco y no toleran erratas, para que no pongan arriba un ajuste que no viene a cuento.</li>
 * <li>Orden: primero lo que coincide en el titulo, luego en las palabras clave y al final en la explicacion. Lo de
 * Ayuda (preguntas y trucos) va detras de los ajustes, salvo cuando es lo unico que coincide por titulo o palabra
 * clave y los ajustes solo lo mencionan: entonces va delante.</li>
 * <li>Si no hay nada, se reintenta tolerando una errata por palabra ("vibracon", "corector") y, si tampoco, sin las
 * palabras que no estan en ningun ajuste.</li>
 * </ul>
 */
final class SettingsSearch {
    private SettingsSearch() {}

    /** Tipo de entrada: un ajuste, una pagina entera o un texto de Ayuda (se listan en ese orden). */
    static final int KIND_SETTING = 0, KIND_PAGE = 1, KIND_HELP = 2;

    /** Un ajuste (o pagina, o texto de Ayuda) tal como lo ve el buscador. */
    static final class Entry {
        final String id;
        final int kind;
        final Object target;             // lo que el llamador quiera recuperar (la fila)
        final String titleNorm;
        final String[] title, keys, other, body;         // other: palabras clave en los idiomas que no son el de la app

        Entry(String id, int kind, Object target, String title, String keywords, String body) {
            this(id, kind, target, title, keywords, "", body);
        }

        Entry(String id, int kind, Object target, String title, String keywords, String otherKeywords, String body) {
            this.id = id;
            this.kind = kind;
            this.target = target;
            this.titleNorm = normalize(title);
            this.title = words(this.titleNorm);
            this.keys = words(normalize(keywords));
            this.other = words(normalize(otherKeywords));
            this.body = words(normalize(body));
        }
    }

    /** Resultado: la entrada, su puntuacion (mas alta, mejor) y si coincide por titulo o palabra clave (no solo de pasada). */
    static final class Hit {
        final Entry entry;
        final int score;
        final boolean strong;
        Hit(Entry entry, int score, boolean strong) { this.entry = entry; this.score = score; this.strong = strong; }
    }

    /**
     * Lo que devuelve una busqueda: los resultados en orden, si salieron tolerando erratas o dejando palabras fuera
     * ({@code fuzzy}) y si lo de Ayuda va delante de los ajustes ({@code helpFirst}).
     */
    static final class Result {
        final List<Hit> hits;
        final boolean fuzzy, helpFirst;
        Result(List<Hit> hits, boolean fuzzy, boolean helpFirst) { this.hits = hits; this.fuzzy = fuzzy; this.helpFirst = helpFirst; }
    }

    /** Palabras que no dicen nada: se quitan de la busqueda (salvo que no quede otra cosa). */
    private static final String[] STOP = {"de", "del", "la", "el", "los", "las", "un", "una", "y", "o", "a", "al", "en", "para", "con",
            "por", "mi", "mis", "que", "como", "se", "me", "lo", "le", "es", "quiero", "puedo", "hay", "donde",
            "the", "of", "to", "an", "and", "or", "my", "in", "on", "for", "how", "is", "it", "i", "do", "does", "can", "want", "where",
            "der", "die", "das", "und", "oder", "zu", "mit", "den", "dem", "ein", "eine", "wie", "ich", "ist", "kann", "man", "wo"};

    /**
     * Palabras de accion o de relleno de las frases corrientes: no se exigen (el ajuste no las lleva), pero suben a quien
     * las tiene en el titulo o en sus palabras clave ("cambiar de teclado", "quitar sonido"). Enteras, sin tildes.
     */
    private static final String[] WEAK = {
            "poner", "pon", "ponle", "pongo", "usar", "usa", "hacer", "haz", "hago", "elegir", "escoger", "ajustar", "sin", "no", "mas",
            "menos", "muy", "teclado", "teclados",
            "turn", "off", "enable", "disable", "activate", "deactivate", "change", "set", "configure", "use", "make", "switch", "remove",
            "delete", "add", "stop", "get", "put", "without", "not", "more", "less", "keyboard", "keyboards",
            "ausschalten", "einschalten", "abschalten", "anschalten", "ausmachen", "anmachen", "aktivieren", "deaktivieren", "andern",
            "wechseln", "einstellen", "stellen", "machen", "verwenden", "benutzen", "nutzen", "entfernen", "loschen", "aus", "ohne",
            "nicht", "kein", "keine", "mehr", "weniger", "tastatur"};

    /** Lo mismo por su raiz, para las formas de los verbos en español (desactivar, desactiva, desactivo, desactivado…). */
    private static final String[] WEAK_STEMS = {"activ", "desactiv", "apag", "encend", "enciend", "prend", "quit", "cambi", "configur",
            "habilit", "deshabilit", "inhabilit", "elimin", "borr"};

    /** Minusculas sin tildes ni marcas; todo lo que no es letra o cifra pasa a ser un espacio. */
    static String normalize(String s) {
        if (s == null) return "";
        String d = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(d.length());
        boolean space = false;
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK) continue;
            if (c == '\u00AD') continue;                 // guion opcional de los rotulos partidos
            if (!Character.isLetterOrDigit(c)) { space = true; continue; }
            if (space && b.length() > 0) b.append(' ');
            space = false;
            b.append(c == '\u00DF' ? "ss" : String.valueOf(Character.toLowerCase(c)));
        }
        return b.toString();
    }

    /** El texto sin el guion opcional con que algunos rotulos largos se parten en dos lineas. */
    static String plain(String s) {
        return s == null ? "" : s.replace("\u00AD", "");
    }

    /** Palabras de un texto ya normalizado, cada una reducida a su singular. */
    static String[] words(String normalized) {
        if (normalized.isEmpty()) return new String[0];
        String[] w = normalized.split(" ");
        for (int i = 0; i < w.length; i++) w[i] = stem(w[i]);
        return w;
    }

    /** Singular aproximado: sin la "es" o la "s" final (colores, temas, shortcuts). Vale igual para buscar y para indexar. */
    static String stem(String w) {
        int n = w.length();
        if (n >= 5 && w.endsWith("es")) return w.substring(0, n - 2);
        if (n >= 4 && w.endsWith("s")) return w.substring(0, n - 1);
        return w;
    }

    private static boolean in(String[] list, String w) {
        for (String s : list) if (s.equals(w)) return true;
        return false;
    }

    /** True si la palabra (normalizada, sin reducir) es de las que no se exigen: un verbo de accion, "sin", "teclado"… */
    static boolean weak(String w) {
        if (in(WEAK, w)) return true;
        for (String s : WEAK_STEMS) if (w.length() > s.length() && w.startsWith(s)) return true;
        return false;
    }

    /**
     * Palabras de la busqueda, ya reducidas: en [0] las que el ajuste tiene que llevar y en [1] las que solo suman.
     * Fuera articulos y preposiciones; las de accion pasan a [1] salvo que no haya otras (entonces se exigen todas).
     */
    static String[][] queryWords(String raw) {
        String[] all = normalize(raw).split(" ");
        List<String> must = new ArrayList<>(), bonus = new ArrayList<>();
        for (String w : all) {
            if (w.isEmpty() || in(STOP, w)) continue;
            (weak(w) ? bonus : must).add(stem(w));
        }
        if (must.isEmpty()) {
            must = bonus;
            bonus = new ArrayList<>();
        }
        if (must.isEmpty()) for (String w : all) if (!w.isEmpty()) must.add(stem(w));
        return new String[][]{must.toArray(new String[0]), bonus.toArray(new String[0])};
    }

    /** Busca en las entradas; con {@code limit} > 0 se queda con las mejores. */
    static Result search(List<Entry> entries, String raw, int limit) {
        String[][] words = queryWords(raw);
        String[] q = words[0];
        if (q.length == 0) return new Result(new ArrayList<Hit>(), false, false);
        String phrase = normalize(raw);
        List<Hit> hits = collect(entries, q, words[1], phrase, false);
        boolean fuzzy = false;
        if (hits.isEmpty()) {
            hits = collect(entries, q, words[1], phrase, true);
            fuzzy = !hits.isEmpty();
        }
        if (hits.isEmpty() && q.length > 1) {
            // Una palabra que no esta en ningun ajuste (un verbo raro, un nombre) no deja la busqueda en blanco: se
            // busca con las demas y se avisa de que el resultado es solo parecido
            List<String> known = new ArrayList<>();
            for (String w : q) if (anywhere(entries, w)) known.add(w);
            if (!known.isEmpty() && known.size() < q.length) {
                hits = collect(entries, known.toArray(new String[0]), words[1], phrase, false);
                fuzzy = !hits.isEmpty();
            }
        }
        // Lo de Ayuda va detras de los ajustes y las paginas, salvo cuando es lo unico que coincide por titulo o palabra
        // clave: una pregunta tecleada tal cual no se queda debajo de un ajuste que solo la menciona
        boolean strongHelp = false, strongMain = false;
        for (Hit h : hits) {
            if (!h.strong) continue;
            if (h.entry.kind == KIND_HELP) strongHelp = true; else strongMain = true;
        }
        final boolean helpFirst = strongHelp && !strongMain;
        Collections.sort(hits, new Comparator<Hit>() {
            @Override public int compare(Hit a, Hit b) {
                int ka = (a.entry.kind == KIND_HELP) == helpFirst ? 0 : 1, kb = (b.entry.kind == KIND_HELP) == helpFirst ? 0 : 1;
                if (ka != kb) return ka - kb;
                return b.score - a.score;                // Collections.sort es estable: a igualdad, el orden de las paginas
            }
        });
        if (limit > 0 && hits.size() > limit) hits = new ArrayList<>(hits.subList(0, limit));
        return new Result(hits, fuzzy, helpFirst);
    }

    private static boolean anywhere(List<Entry> entries, String w) {
        for (Entry e : entries) if (score(e, w) > 0) return true;
        return false;
    }

    /**
     * Entradas que llevan TODAS las palabras de {@code q}. Las de {@code bonus} no se exigen: suman solo si estan en el
     * titulo o en las palabras clave.
     */
    private static List<Hit> collect(List<Entry> entries, String[] q, String[] bonus, String phrase, boolean fuzzy) {
        List<Hit> hits = new ArrayList<>();
        for (Entry e : entries) {
            int total = 0;
            boolean all = true, strong = false;
            for (String w : q) {
                int s = fuzzy ? fuzzyScore(e, w) : score(e, w);
                if (s == 0) { all = false; break; }
                if (s >= 6) strong = true;
                total += s;
            }
            if (!all) continue;
            for (String w : bonus) {
                int s = score(e, w);
                if (s >= 6) total += s;
            }
            if (!fuzzy) {
                if (e.titleNorm.equals(phrase)) total += 30;
                else if (e.titleNorm.startsWith(phrase)) total += 20;
                else if ((" " + e.titleNorm + " ").contains(" " + phrase + " ")) total += 10;
            }
            if (strong) total += 100;                    // algo coincide en titulo o palabras clave: por delante de lo que solo lo menciona
            hits.add(new Hit(e, total, strong));
        }
        return hits;
    }

    /**
     * La misma palabra, tambien cuando una es el singular en -e de la otra: el indice guarda "dobles" como "dobl" y
     * "ajustes" como "ajust", y quien teclea "doble" o "ajuste" (o va por "ingle" camino de "ingles") busca lo mismo.
     */
    static boolean same(String t, String w) {
        if (t.equals(w)) return true;
        String longer = t.length() > w.length() ? t : w, shorter = longer == t ? w : t;
        return longer.length() >= 5 && longer.length() == shorter.length() + 1 && longer.charAt(longer.length() - 1) == 'e'
                && longer.startsWith(shorter);
    }

    /**
     * Puntos de una palabra buscada en una entrada (igual / empieza por): titulo 12/10, palabra clave en el idioma de
     * la app 8/6, palabra clave en otro idioma 5/4, explicacion 3/2. Con menos de cuatro letras no vale el "empieza por"
     * ni en la explicacion ni en las palabras clave de otro idioma ("sol" no es "solo"; "tip" no es "Tippfehler").
     */
    private static int score(Entry e, String w) {
        int best = 0;
        for (String t : e.title) {
            if (same(t, w)) return 12;
            if (t.startsWith(w)) best = Math.max(best, 10);
        }
        if (best > 0) return best;
        for (String t : e.keys) {
            if (same(t, w)) return 8;
            if (t.startsWith(w)) best = Math.max(best, 6);
        }
        if (best > 0) return best;
        boolean prefix = w.length() >= 4;
        for (String t : e.other) {
            if (same(t, w)) return 5;
            if (prefix && t.startsWith(w)) best = Math.max(best, 4);
        }
        if (best > 0) return best;
        if (w.length() < 3) return 0;                    // dos letras sueltas en una explicacion no dicen nada
        for (String t : e.body) {
            if (same(t, w)) return 3;
            if (prefix && t.startsWith(w)) best = Math.max(best, 2);
        }
        return best;
    }

    /**
     * Lo mismo con una errata de margen, solo en el titulo y en las palabras clave del idioma de la app (contra las de
     * otros idiomas, "gemma" se parecia a "german" e "ingle" a "single") y con palabras de cinco letras o mas.
     */
    private static int fuzzyScore(Entry e, String w) {
        int exact = score(e, w);
        if (exact > 0) return exact;
        if (w.length() < 5) return 0;
        for (String t : e.title) if (near(w, t)) return 7;
        for (String t : e.keys) if (near(w, t)) return 6;
        return 0;
    }

    /** True si {@code w} es, con una letra de diferencia como mucho, el principio de {@code word}. */
    static boolean near(String w, String word) {
        int n = w.length();
        if (word.length() < n - 1) return false;
        for (int len = n - 1; len <= n + 1; len++) {
            if (len > word.length() || len < 1) continue;
            if (distance(w, word.substring(0, len)) <= 1) return true;
        }
        return false;
    }

    /** Distancia de edicion (insertar, quitar, cambiar o intercambiar dos letras vecinas), con tope en 2. */
    static int distance(String a, String b) {
        int n = a.length(), m = b.length();
        if (Math.abs(n - m) > 1) return 2;
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    v = Math.min(v, d[i - 2][j - 2] + 1);
                }
                d[i][j] = v;
            }
        }
        return Math.min(2, d[n][m]);
    }
}
