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
 * encuentra "copias" ni "tema" encuentra "sistema", y "fila de numeros" encuentra "Fila de arriba · Numeros".</li>
 * <li>Singular y plural valen lo mismo ("temas" = "tema", "colores" = "color").</li>
 * <li>Orden: primero lo que coincide en el titulo, luego en las palabras clave y al final en la explicacion; lo de
 * Ayuda (preguntas y trucos) siempre detras de los ajustes.</li>
 * <li>Si no hay nada, se reintenta tolerando una errata por palabra ("vibracon", "corector").</li>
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
        final String[] title, keys, body;

        Entry(String id, int kind, Object target, String title, String keywords, String body) {
            this.id = id;
            this.kind = kind;
            this.target = target;
            this.titleNorm = normalize(title);
            this.title = words(this.titleNorm);
            this.keys = words(normalize(keywords));
            this.body = words(normalize(body));
        }
    }

    /** Resultado: la entrada y su puntuacion (mas alta, mejor). */
    static final class Hit {
        final Entry entry;
        final int score;
        Hit(Entry entry, int score) { this.entry = entry; this.score = score; }
    }

    /** Lo que devuelve una busqueda: los resultados en orden y si salieron tolerando erratas. */
    static final class Result {
        final List<Hit> hits;
        final boolean fuzzy;
        Result(List<Hit> hits, boolean fuzzy) { this.hits = hits; this.fuzzy = fuzzy; }
    }

    private static final String[] STOP = {"de", "del", "la", "el", "los", "las", "un", "una", "y", "a", "al", "en", "para", "con",
            "mi", "mis", "que", "como", "the", "of", "to", "an", "and", "my", "in", "on", "for", "how", "der", "die", "das", "und",
            "zu", "mit", "den", "dem", "ein", "eine", "wie"};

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

    private static boolean stop(String w) {
        for (String s : STOP) if (s.equals(w)) return true;
        return false;
    }

    /** Palabras utiles de la busqueda: sin articulos ni preposiciones, salvo que no quede otra cosa. */
    static String[] queryWords(String raw) {
        String[] all = normalize(raw).split(" ");
        List<String> out = new ArrayList<>();
        for (String w : all) if (!w.isEmpty() && !stop(w)) out.add(stem(w));
        if (out.isEmpty()) for (String w : all) if (!w.isEmpty()) out.add(stem(w));
        return out.toArray(new String[0]);
    }

    /** Busca en las entradas; con {@code limit} > 0 se queda con las mejores. */
    static Result search(List<Entry> entries, String raw, int limit) {
        String[] q = queryWords(raw);
        if (q.length == 0) return new Result(new ArrayList<Hit>(), false);
        String phrase = normalize(raw);
        List<Hit> hits = collect(entries, q, phrase, false);
        boolean fuzzy = false;
        if (hits.isEmpty()) {
            hits = collect(entries, q, phrase, true);
            fuzzy = !hits.isEmpty();
        }
        Collections.sort(hits, new Comparator<Hit>() {
            @Override public int compare(Hit a, Hit b) {
                int ka = a.entry.kind == KIND_HELP ? 1 : 0, kb = b.entry.kind == KIND_HELP ? 1 : 0;
                if (ka != kb) return ka - kb;            // lo de Ayuda, siempre detras de los ajustes y las paginas
                return b.score - a.score;                // Collections.sort es estable: a igualdad, el orden de las paginas
            }
        });
        if (limit > 0 && hits.size() > limit) hits = new ArrayList<>(hits.subList(0, limit));
        return new Result(hits, fuzzy);
    }

    private static List<Hit> collect(List<Entry> entries, String[] q, String phrase, boolean fuzzy) {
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
            if (!fuzzy) {
                if (e.titleNorm.equals(phrase)) total += 30;
                else if (e.titleNorm.startsWith(phrase)) total += 20;
                else if ((" " + e.titleNorm + " ").contains(" " + phrase + " ")) total += 10;
            }
            if (strong) total += 100;                    // algo coincide en titulo o palabras clave: por delante de lo que solo lo menciona
            hits.add(new Hit(e, total));
        }
        return hits;
    }

    /** Puntos de una palabra buscada en una entrada: titulo 12/10, palabra clave 8/6, explicacion 3/2 (igual / empieza por). */
    private static int score(Entry e, String w) {
        int best = 0;
        for (String t : e.title) {
            if (t.equals(w)) return 12;
            if (t.startsWith(w)) best = Math.max(best, 10);
        }
        if (best > 0) return best;
        for (String t : e.keys) {
            if (t.equals(w)) return 8;
            if (t.startsWith(w)) best = Math.max(best, 6);
        }
        if (best > 0) return best;
        if (w.length() < 3) return 0;                    // dos letras sueltas en una explicacion no dicen nada
        for (String t : e.body) {
            if (t.equals(w)) return 3;
            if (t.startsWith(w)) best = Math.max(best, 2);
        }
        return best;
    }

    /** Lo mismo con una errata de margen, solo en titulo y palabras clave y con palabras de cinco letras o mas. */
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
