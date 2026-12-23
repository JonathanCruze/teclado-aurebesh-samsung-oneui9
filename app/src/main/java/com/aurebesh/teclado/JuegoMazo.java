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
 * El editor del mazo lateral, en dos paneles de cristal: arriba las cartas elegidas (diez huecos, con el contador
 * "n/10" en cifras Aurebesh) y debajo el resto de la coleccion. Las cartas son las mismas fichas de la mesa. Tocar una carta del mazo la saca; tocar una de fuera la mete, si queda hueco. Cada vez que el mazo
 * vuelve a tener diez cartas se guarda solo ({@link JuegoBanco#ponerMazo}); mientras le falten, el contador y un
 * aviso lo dicen, y al intentar salir se pregunta: si se sale asi, se queda el ultimo mazo completo. Quitar o meter
 * una carta suena con un toque; intentar meter una con el mazo lleno, con el golpe sordo de "no se puede"
 * ({@link JuegoSonido}).
 */
final class JuegoMazo {

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final Context c;
    final View vista;
    final JuegoCifra contador;
    final TextView nota;
    private final LinearLayout zonaDentro, zonaFuera;
    private final List<JuegoCarta> coleccion;
    private final List<JuegoCarta> dentro;
    private boolean tocado;              // el jugador ha quitado o anadido alguna carta desde que abrio el editor
    /** Las vistas de las cartas pintadas ahora mismo: las del mazo y las de fuera (para las pruebas). */
    final List<JuegoCartaView> vistasDentro = new ArrayList<>();
    final List<JuegoCartaView> vistasFuera = new ArrayList<>();

    /** {@code edicion}: las cartas elegidas antes de un giro, o null para partir del mazo guardado. */
    JuegoMazo(JuegoPantalla casa, List<JuegoCarta> edicion) {
        this.casa = casa;
        this.ui = casa.ui;
        this.c = casa.getContext();
        coleccion = JuegoBanco.coleccion(c);
        List<JuegoCarta> inicial = JuegoBanco.mazo(c);
        if (edicion != null && cabe(edicion)) inicial = edicion;
        dentro = JuegoCarta.ordenadas(inicial);

        LinearLayout[] col = new LinearLayout[1];
        vista = casa.pagina(c.getString(R.string.juego_mazo), col);
        TextView intro = ui.texto(c.getString(R.string.juego_mazo_intro, JuegoPartida.MANO, JuegoPartida.MAZO_LATERAL), 14, ui.k.tenue, false);
        intro.setPadding(ui.px(4), 0, ui.px(4), 0);
        col[0].addView(intro, ui.bloque(4));

        // Las elegidas: titulo, contador y los diez huecos
        LinearLayout elegidas = ui.panel();
        ui.dentro(elegidas, 12, 14, 12, 12);
        LinearLayout cabecera = ui.fila();
        cabecera.setPadding(ui.px(4), 0, ui.px(4), 0);
        cabecera.addView(ui.etiqueta(c.getString(R.string.juego_mazo_dentro)), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        contador = ui.cifra(13, ui.k.tinta);
        cabecera.addView(contador, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        elegidas.addView(cabecera, ui.bloque(0));
        zonaDentro = ui.columna();
        elegidas.addView(zonaDentro, ui.bloque(8));
        nota = ui.texto("", 14, ui.k.tinta, true);
        nota.setMinHeight(ui.px(24));
        nota.setPadding(ui.px(4), 0, ui.px(4), 0);
        elegidas.addView(nota, ui.bloque(8));
        col[0].addView(elegidas, ui.bloque(12));

        // La coleccion: lo que queda fuera del mazo
        LinearLayout resto = ui.panel();
        ui.dentro(resto, 12, 14, 12, 12);
        TextView fuera = ui.etiqueta(c.getString(R.string.juego_mazo_fuera));
        fuera.setPadding(ui.px(4), 0, ui.px(4), 0);
        resto.addView(fuera, ui.bloque(0));
        zonaFuera = ui.columna();
        resto.addView(zonaFuera, ui.bloque(8));
        col[0].addView(resto, ui.bloque(12));
        pintar(null);
    }

    /** Las cartas que hay ahora en el mazo que se esta editando. */
    List<JuegoCarta> dentro() { return new ArrayList<>(dentro); }

    /** True si esas cartas salen todas de la coleccion (sin mas copias de las que hay) y no pasan de diez. */
    private boolean cabe(List<JuegoCarta> cartas) {
        if (cartas.size() > JuegoPartida.MAZO_LATERAL) return false;
        for (int i = 0; i < cartas.size(); i++) {
            if (JuegoCarta.copias(cartas, cartas.get(i)) > JuegoCarta.copias(coleccion, cartas.get(i))) return false;
        }
        return true;
    }

    /** Lo que queda de la coleccion fuera del mazo. */
    private List<JuegoCarta> fuera() {
        List<JuegoCarta> resto = new ArrayList<>(coleccion);
        for (int i = 0; i < dentro.size(); i++) resto.remove(dentro.get(i));
        return JuegoCarta.ordenadas(resto);
    }

    /**
     * Atras en el editor: con el mazo completo se puede salir (ya esta guardado); incompleto, sale el aviso y
     * devuelve false.
     */
    boolean puedeSalir() {
        if (dentro.size() == JuegoPartida.MAZO_LATERAL) return true;
        ui.pal.dialog(c)
                .setTitle(R.string.juego_mazo_salir_titulo)
                .setMessage(c.getString(R.string.juego_mazo_salir_texto, dentro.size(), JuegoPartida.MAZO_LATERAL))
                .setNegativeButton(R.string.juego_mazo_salir_no, null)
                .setPositiveButton(R.string.juego_mazo_salir_si, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { casa.mostrar(JuegoPantalla.VESTIBULO); }
                })
                .setOnDismissListener(casa.guardaAlQuitarse())
                .show();
        return false;
    }

    private void quitar(JuegoCarta carta) {
        if (!dentro.remove(carta)) return;
        JuegoSonido.tocar(c, JuegoSonido.TOQUE);
        tocado = true;
        pintar(null);
    }

    private void meter(JuegoCarta carta) {
        if (dentro.size() >= JuegoPartida.MAZO_LATERAL) {
            JuegoSonido.tocar(c, JuegoSonido.NO);         // no cabe: el mismo golpe sordo que en la mesa
            pintar(c.getString(R.string.juego_mazo_lleno, JuegoPartida.MAZO_LATERAL));
            return;
        }
        JuegoSonido.tocar(c, JuegoSonido.TOQUE);
        tocado = true;
        dentro.add(carta);
        List<JuegoCarta> orden = JuegoCarta.ordenadas(dentro);
        dentro.clear();
        dentro.addAll(orden);
        pintar(null);
    }

    /** Repinta las dos rejillas, el contador y el aviso; con diez cartas, guarda el mazo. */
    private void pintar(String aviso) {
        int n = dentro.size();
        boolean completo = n == JuegoPartida.MAZO_LATERAL;
        boolean guardado = completo && tocado && JuegoBanco.ponerMazo(c, dentro);   // al abrir no hay nada nuevo que guardar
        contador.poner(c.getString(R.string.juego_mazo_contador, n, JuegoPartida.MAZO_LATERAL));
        contador.color(completo ? ui.k.acento : ui.k.mal);
        contador.describir(c.getString(R.string.juego_mazo_contador_a11y, n, JuegoPartida.MAZO_LATERAL));
        int columnas = casa.anchoColumna() >= ui.px(520) ? 10 : 5;

        vistasDentro.clear();
        List<View> celdas = new ArrayList<>();
        for (int i = 0; i < JuegoPartida.MAZO_LATERAL; i++) {
            final JuegoCarta carta = i < n ? dentro.get(i) : null;
            JuegoCartaView v = new JuegoCartaView(ui);
            v.poner(carta, false);
            v.setMinimumHeight(ui.px(48));
            if (carta != null) {
                v.setClickable(true);
                v.setFocusable(true);
                JuegoUi.comoBoton(v);
                v.setContentDescription(c.getString(R.string.juego_mazo_quitar_a11y, JuegoPantalla.nombre(c, carta)));
                v.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View x) { quitar(carta); }
                });
                vistasDentro.add(v);
            } else {
                v.setContentDescription(c.getString(R.string.juego_mazo_hueco_a11y));
            }
            celdas.add(v);
        }
        zonaDentro.removeAllViews();
        zonaDentro.addView(casa.rejilla(celdas, columnas, 4), ui.bloque(0));

        vistasFuera.clear();
        zonaFuera.removeAllViews();
        List<JuegoCarta> resto = fuera();
        if (resto.isEmpty()) {
            TextView vacio = ui.texto(c.getString(R.string.juego_mazo_fuera_vacio), 14, ui.k.tenue, false);
            vacio.setPadding(ui.px(4), 0, ui.px(4), 0);
            zonaFuera.addView(vacio, ui.bloque(0));
            TextView tienda = ui.enlace(c.getString(R.string.juego_mazo_ir_tienda));
            tienda.setGravity(Gravity.CENTER_VERTICAL);
            tienda.setPadding(ui.px(4), 0, ui.px(12), 0);
            tienda.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    if (!puedeSalir()) return;
                    JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                    casa.mostrar(JuegoPantalla.TIENDA);
                }
            });
            zonaFuera.addView(tienda, new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP));
        } else {
            celdas = new ArrayList<>();
            for (int i = 0; i < resto.size(); i++) {
                final JuegoCarta carta = resto.get(i);
                JuegoCartaView v = new JuegoCartaView(ui);
                v.poner(carta, false);
                v.setMinimumHeight(ui.px(48));
                v.setClickable(true);
                v.setFocusable(true);
                JuegoUi.comoBoton(v);
                v.setContentDescription(c.getString(R.string.juego_mazo_anadir_a11y, JuegoPantalla.nombre(c, carta)));
                v.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View x) { meter(carta); }
                });
                vistasFuera.add(v);
                celdas.add(v);
            }
            zonaFuera.addView(casa.rejilla(celdas, columnas, 4), ui.bloque(0));
        }

        String texto = aviso != null ? aviso
                : completo ? (guardado ? c.getString(R.string.juego_mazo_guardado) : resto.isEmpty() ? "" : c.getString(R.string.juego_mazo_cambiar))
                : c.getResources().getQuantityString(R.plurals.juego_mazo_faltan, JuegoPartida.MAZO_LATERAL - n, JuegoPartida.MAZO_LATERAL - n);
        nota.setText(texto);
        nota.setTextColor(completo && aviso == null ? ui.k.tenue : ui.k.mal);
        if (texto.length() > 0) nota.announceForAccessibility(texto);
    }
}
