package com.aurebesh.teclado;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Una carta del mazo lateral del juego de cartas: positiva (+1 a +6), negativa (-1 a -6) o doble (±1 a ±6, el signo se
 * elige al jugarla). Es inmutable y solo hay una instancia por carta distinta ({@link #de}), asi que dos cartas
 * iguales son el mismo objeto.
 *
 * <p>Se guarda en texto con un codigo de dos caracteres ({@link #codigo}: tipo y valor, "p3", "n2", "d4") y una
 * lista de cartas como codigos separados por comas ({@link #codigoLista}). Leer un texto que no es una carta
 * devuelve null en vez de lanzar: lo que viene del disco no es de fiar.
 */
final class JuegoCarta implements Comparable<JuegoCarta> {

    static final int POSITIVA = 0;
    static final int NEGATIVA = 1;
    static final int DOBLE = 2;

    static final int VALOR_MIN = 1;
    static final int VALOR_MAX = 6;

    private static final String LETRAS = "pnd";   // una por tipo, en el orden de las constantes
    private static final JuegoCarta[][] TODAS = new JuegoCarta[3][VALOR_MAX + 1];
    static {
        for (int t = 0; t < 3; t++) {
            for (int v = VALOR_MIN; v <= VALOR_MAX; v++) TODAS[t][v] = new JuegoCarta(t, v);
        }
    }

    final int tipo;    // POSITIVA, NEGATIVA o DOBLE
    final int valor;   // 1 a 6, sin signo

    private JuegoCarta(int tipo, int valor) {
        this.tipo = tipo;
        this.valor = valor;
    }

    /** La carta de ese tipo y valor. Un tipo o un valor que no existen son un error de quien llama. */
    static JuegoCarta de(int tipo, int valor) {
        if (tipo < POSITIVA || tipo > DOBLE || valor < VALOR_MIN || valor > VALOR_MAX) {
            throw new IllegalArgumentException("carta inexistente: tipo " + tipo + ", valor " + valor);
        }
        return TODAS[tipo][valor];
    }

    static JuegoCarta positiva(int valor) { return de(POSITIVA, valor); }
    static JuegoCarta negativa(int valor) { return de(NEGATIVA, valor); }
    static JuegoCarta doble(int valor) { return de(DOBLE, valor); }

    /** Si al jugarla hay que elegir el signo. */
    boolean eligeSigno() { return tipo == DOBLE; }

    /** Si hay que comprarla en la tienda (las positivas vienen de fabrica y no se venden). */
    boolean seCompra() { return tipo != POSITIVA; }

    /**
     * Lo que suma al total al jugarla. {@code positivo} solo cuenta en las dobles; las positivas siempre suman
     * y las negativas siempre restan.
     */
    int efecto(boolean positivo) {
        if (tipo == POSITIVA) return valor;
        if (tipo == NEGATIVA) return -valor;
        return positivo ? valor : -valor;
    }

    /** Como se rotula: "+3", "-2", "±4". */
    String texto() {
        return (tipo == POSITIVA ? "+" : tipo == NEGATIVA ? "-" : "\u00b1") + valor;
    }

    /** Forma compacta para guardar: letra del tipo (p, n, d) y valor. */
    String codigo() {
        return String.valueOf(LETRAS.charAt(tipo)) + valor;
    }

    /** La carta de ese codigo, o null si el texto no es el codigo de ninguna. */
    static JuegoCarta leer(String codigo) {
        if (codigo == null || codigo.length() != 2) return null;
        int t = LETRAS.indexOf(codigo.charAt(0));
        int v = codigo.charAt(1) - '0';
        if (t < 0 || v < VALOR_MIN || v > VALOR_MAX) return null;
        return TODAS[t][v];
    }

    /** Los codigos de la lista separados por comas ("" si esta vacia). */
    static String codigoLista(List<JuegoCarta> cartas) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cartas.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(cartas.get(i).codigo());
        }
        return sb.toString();
    }

    /**
     * La lista que guardo {@link #codigoLista}, en el mismo orden. Devuelve null si el texto es null o si
     * cualquiera de sus trozos no es una carta (no se arregla a medias una lista estropeada).
     */
    static List<JuegoCarta> leerLista(String texto) {
        if (texto == null) return null;
        List<JuegoCarta> out = new ArrayList<>();
        if (texto.length() == 0) return out;
        String[] trozos = texto.split(",", -1);
        for (int i = 0; i < trozos.length; i++) {
            JuegoCarta c = leer(trozos[i]);
            if (c == null) return null;
            out.add(c);
        }
        return out;
    }

    /** Las diez positivas que el jugador tiene gratis: +1, +1, +2, +2, +3, +3, +4, +4, +5, +6. */
    static List<JuegoCarta> deFabrica() {
        int[] valores = {1, 1, 2, 2, 3, 3, 4, 4, 5, 6};
        List<JuegoCarta> out = new ArrayList<>();
        for (int i = 0; i < valores.length; i++) out.add(positiva(valores[i]));
        return out;
    }

    /** Copia ordenada (positivas, negativas, dobles; dentro de cada tipo por valor) para ensenar una coleccion. */
    static List<JuegoCarta> ordenadas(List<JuegoCarta> cartas) {
        List<JuegoCarta> out = new ArrayList<>(cartas);
        Collections.sort(out);
        return out;
    }

    /** Cuantas veces aparece la carta en la lista. */
    static int copias(List<JuegoCarta> cartas, JuegoCarta carta) {
        int n = 0;
        for (int i = 0; i < cartas.size(); i++) if (cartas.get(i) == carta) n++;
        return n;
    }

    @Override public int compareTo(JuegoCarta o) {
        return (tipo * 10 + valor) - (o.tipo * 10 + o.valor);
    }

    // equals y hashCode son los de Object: solo existe una instancia de cada carta

    @Override public String toString() { return texto(); }
}
