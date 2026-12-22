package com.aurebesh.teclado;

import android.content.Context;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * La tienda del juego: las cartas que restan y las dobles, del 1 al 6, a {@link JuegoBanco#PRECIO_CARTA} creditos
 * cada una. Arriba, el saldo siempre a la vista y lo que cuesta una carta; debajo de cada carta, cuantas se tienen
 * ya. Tocar una carta la compra, tras una confirmacion breve que dice cuanto queda despues. Sin saldo para una
 * carta, todas se ven apagadas, la cabecera dice cuanto falta y tocarlas lo repite. La carta comprada entra en la
 * coleccion: para usarla hay que ponerla en el mazo, y la tienda lo recuerda con un enlace.
 */
final class JuegoTienda {

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final Context c;
    final View vista;
    final TextView saldo;
    final TextView nota;
    final TextView irMazo;
    /** Una entrada por carta en venta, en orden: negativas del 1 al 6 y dobles del 1 al 6. */
    final List<JuegoCarta> enVenta = new ArrayList<>();
    final List<JuegoCartaView> cartas = new ArrayList<>();
    final List<TextView> tienes = new ArrayList<>();

    JuegoTienda(JuegoPantalla casa) {
        this.casa = casa;
        this.ui = casa.ui;
        this.c = casa.getContext();
        LinearLayout[] col = new LinearLayout[1];
        vista = casa.pagina(c.getString(R.string.juego_tienda), col);

        LinearLayout cabecera = ui.tarjeta();
        cabecera.setPadding(ui.px(20), ui.px(14), ui.px(20), ui.px(16));
        saldo = ui.texto("", 20, ui.pal.text, true);
        cabecera.addView(saldo, ui.bloque(0));
        cabecera.addView(ui.texto(c.getString(R.string.juego_tienda_intro, JuegoBanco.PRECIO_CARTA), 14, ui.pal.secondary, false), ui.bloque(4));
        nota = ui.texto("", 14, ui.pal.text, true);
        nota.setVisibility(View.GONE);
        cabecera.addView(nota, ui.bloque(10));
        irMazo = ui.texto(c.getString(R.string.juego_tienda_ir_mazo), 14, ui.pal.accentText, true);
        irMazo.setGravity(Gravity.CENTER_VERTICAL);
        irMazo.setMinHeight(ui.px(48));
        irMazo.setMinWidth(ui.px(48));
        irMazo.setBackground(ui.onda(0x00000000, ui.px(12)));
        JuegoUi.comoBoton(irMazo);
        irMazo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { JuegoTienda.this.casa.mostrar(JuegoPantalla.MAZO); }
        });
        irMazo.setVisibility(View.GONE);
        cabecera.addView(irMazo, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        col[0].addView(cabecera, ui.bloque(4));

        int columnas = casa.anchoColumna() >= ui.px(520) ? 6 : 3;
        col[0].addView(casa.rotuloGrupo(c.getString(R.string.juego_tienda_negativas)), ui.bloque(4));
        col[0].addView(casa.rejilla(celdas(JuegoCarta.NEGATIVA), columnas, 8), ui.bloque(0));
        col[0].addView(casa.rotuloGrupo(c.getString(R.string.juego_tienda_dobles)), ui.bloque(6));
        col[0].addView(casa.rejilla(celdas(JuegoCarta.DOBLE), columnas, 8), ui.bloque(0));
        pintar();
    }

    private List<View> celdas(int tipo) {
        List<View> out = new ArrayList<>();
        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) {
            final JuegoCarta carta = JuegoCarta.de(tipo, v);
            LinearLayout celda = ui.columna();
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            JuegoCartaView dibujo = new JuegoCartaView(ui);
            dibujo.poner(carta, false);
            dibujo.anchoMaximo(84);
            dibujo.setMinimumHeight(ui.px(48));
            dibujo.setClickable(true);
            dibujo.setFocusable(true);
            JuegoUi.comoBoton(dibujo);
            dibujo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) { pedir(carta); }
            });
            celda.addView(dibujo, ui.bloque(0));
            TextView cuantas = ui.texto("", 13, ui.tenue, false);
            cuantas.setGravity(Gravity.CENTER);
            cuantas.setMaxLines(1);
            cuantas.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // ya lo dice la carta
            celda.addView(cuantas, ui.bloque(0));
            enVenta.add(carta);
            cartas.add(dibujo);
            tienes.add(cuantas);
            out.add(celda);
        }
        return out;
    }

    /** Pone al dia el saldo, cuantas se tienen de cada carta y si las cartas se ven apagadas por falta de saldo. */
    private void pintar() {
        int creditos = JuegoBanco.creditos(c);
        saldo.setText(c.getString(R.string.juego_tienda_saldo, creditos));
        boolean alcanza = creditos >= JuegoBanco.PRECIO_CARTA;
        for (int i = 0; i < enVenta.size(); i++) {
            JuegoCarta carta = enVenta.get(i);
            int n = JuegoBanco.copias(c, carta);
            tienes.get(i).setText(c.getString(R.string.juego_tienda_tienes, n));
            tienes.get(i).setTextColor(n > 0 ? ui.tinta : ui.tenue);
            cartas.get(i).apagar(!alcanza);
            cartas.get(i).setContentDescription(c.getString(R.string.juego_tienda_comprar_a11y, JuegoPantalla.dicho(c, carta), JuegoBanco.PRECIO_CARTA, n));
        }
        if (!alcanza && nota.getVisibility() != View.VISIBLE) {
            nota.setText(c.getString(R.string.juego_tienda_faltan, JuegoBanco.PRECIO_CARTA - creditos));
            nota.setVisibility(View.VISIBLE);
        }
    }

    /** Toque en una carta: confirmacion breve, o cuanto falta si no hay saldo. */
    private void pedir(final JuegoCarta carta) {
        int creditos = JuegoBanco.creditos(c);
        if (!JuegoBanco.puedeComprar(c, carta)) {
            decir(c.getString(R.string.juego_tienda_faltan, Math.max(0, JuegoBanco.PRECIO_CARTA - creditos)), false);
            return;
        }
        ui.pal.dialog(c)
                .setTitle(c.getString(R.string.juego_tienda_confirmar_titulo, JuegoUi.rotulo(carta)))
                .setMessage(c.getString(R.string.juego_tienda_confirmar, JuegoBanco.PRECIO_CARTA, creditos - JuegoBanco.PRECIO_CARTA))
                .setNegativeButton(R.string.juego_cancelar, null)
                .setPositiveButton(R.string.juego_tienda_comprar, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (JuegoBanco.comprar(c, carta)) decir(c.getString(R.string.juego_tienda_comprada, JuegoUi.rotulo(carta)), true);
                        pintar();
                    }
                })
                .show();
    }

    private void decir(String s, boolean conMazo) {
        nota.setText(s);
        nota.setVisibility(View.VISIBLE);
        irMazo.setVisibility(conMazo ? View.VISIBLE : View.GONE);
        nota.announceForAccessibility(s);
    }
}
