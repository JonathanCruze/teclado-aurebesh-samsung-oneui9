package com.aurebesh.teclado;

import android.content.Context;

import java.util.List;

/**
 * Los sonidos del juego: efectos cortos (sin musica) para lo que pasa en la mesa y en la tienda.
 *
 * <p>La mesa y la tienda solo llaman aqui; que suena, cuando y si esta apagado se decide en esta clase.
 */
final class JuegoSonido {

    private JuegoSonido() {}

    /** Cada sonido: una carta del mazo que llega, una carta de mano jugada, plantarse, clavar 20, pasarse... */
    static final int CARTA = 0, MANO = 1, PLANTARSE = 2, VEINTE = 3, PASADO = 4, RONDA_GANADA = 5, RONDA_PERDIDA = 6,
            EMPATE = 7, PARTIDA_GANADA = 8, PARTIDA_PERDIDA = 9, TOQUE = 10, COMPRA = 11, NO = 12;
    static final int CUANTOS = 13;

    /** Hace sonar ese efecto (si el sonido del juego esta encendido). */
    static void tocar(Context c, int cual) {
    }

    /** Lo que acaba de pasar en la mesa, en orden: suena lo que corresponda a cada cosa, sin pisarse. */
    static void eventos(Context c, List<JuegoPartida.Evento> ev) {
    }
}
