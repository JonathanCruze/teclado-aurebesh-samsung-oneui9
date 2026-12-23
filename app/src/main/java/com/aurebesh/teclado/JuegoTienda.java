package com.aurebesh.teclado;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * La tienda del juego: las cartas que restan y las dobles, del 1 al 6, a {@link JuegoBanco#PRECIO_CARTA} creditos
 * cada una.
 *
 * <p><b>La pagina.</b> Una cabecera de cristal con el saldo en grande (cifras Aurebesh) y, pequeno, lo que cuesta
 * una carta; debajo, dos secciones claras, "Restan" y "Dobles", cada una con sus seis cartas en rejilla (nunca en
 * una lista horizontal: deslizar de lado cambia de pagina). Cada carta lleva su precio en una pastilla y, si ya se
 * tiene, una insignia "×2" con cuantas. Lo que no alcanza se ve apagado y la cabecera dice cuanto falta; sin saldo
 * para ninguna, ademas, invita a jugar.
 *
 * <p><b>La compra.</b> Tocar una carta abre una hoja inferior de cristal con la carta en grande, lo que hace en
 * una linea, el precio, el saldo que quedaria y los botones Comprar y Cancelar (Atras tambien la cierra). Al
 * comprar, la hoja se cierra, el saldo baja contando, la insignia de la carta sube y aparece el acceso a "Mi
 * mazo": la carta comprada entra en la coleccion y hay que ponerla en el mazo para usarla.
 */
final class JuegoTienda {

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Context c;
    /** La pantalla entera: la pagina desplazable y, encima, el velo con la hoja de compra. */
    final FrameLayout vista;
    private final View pagina;
    /** El saldo, en cifras Aurebesh. */
    final JuegoCifra saldo;
    /** Aviso de la cabecera: cuanto falta, o la carta recien comprada. */
    final TextView nota;
    /** Acceso al mazo tras comprar. */
    final TextView irMazo;
    /** Sin saldo para ninguna carta: la invitacion a jugar y su boton. */
    final TextView invitacion;
    final Button aJugar;
    /** Una entrada por carta en venta, en orden: negativas del 1 al 6 y dobles del 1 al 6. */
    final List<JuegoCarta> enVenta = new ArrayList<>();
    final List<JuegoCartaView> cartas = new ArrayList<>();
    /** El precio de cada carta (pastilla bajo ella) y su insignia "×n" (oculta si no se tiene ninguna). */
    final List<JuegoCifra> precios = new ArrayList<>();
    final List<JuegoCifra> insignias = new ArrayList<>();

    // La hoja inferior de compra
    final FrameLayout velo;
    final LinearLayout hoja;
    final JuegoCartaView hojaCarta;
    final TextView hojaTitulo, hojaHace;
    final JuegoCifra hojaPrecio, hojaQueda, hojaTienes;
    final Button hojaComprar;
    final Button hojaCancelar;
    private JuegoCarta hojaDe;
    /** Que cuenta ahora el aviso de la cabecera. */
    private static final int NOTA_NADA = 0, NOTA_FALTAN = 1, NOTA_COMPRADA = 2, NOTA_TOPE = 3;
    private int notaTipo = NOTA_NADA;
    private int saldoPintado = -1;

    JuegoTienda(JuegoPantalla casa) {
        this.casa = casa;
        this.ui = casa.ui;
        this.k = ui.k;
        this.c = casa.getContext();
        LinearLayout[] col = new LinearLayout[1];
        pagina = casa.pagina(c.getString(R.string.juego_tienda), col);

        // Cabecera: el saldo en grande y lo que cuesta una carta
        LinearLayout cabecera = ui.panel();
        ui.dentro(cabecera, 20, 16, 20, 16);
        saldo = ui.cifra(28, k.tinta);
        LinearLayout dato = ui.dato(c.getString(R.string.juego_creditos), saldo, Gravity.LEFT);
        cabecera.addView(dato, ui.bloque(0));
        TextView linea = ui.texto(c.getString(R.string.juego_tienda_precio_linea, JuegoBanco.PRECIO_CARTA), 13.5f, k.tenue, false);
        cabecera.addView(linea, ui.bloque(10));
        nota = ui.texto("", 14.5f, k.tinta, true);
        nota.setVisibility(View.GONE);
        cabecera.addView(nota, ui.bloque(10));
        invitacion = ui.texto(c.getString(R.string.juego_tienda_sin_saldo), 14, k.tenue, false);
        invitacion.setVisibility(View.GONE);
        cabecera.addView(invitacion, ui.bloque(2));
        aJugar = ui.boton(c.getString(R.string.juego_jugar), true);
        aJugar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { JuegoTienda.this.casa.mostrar(JuegoPantalla.VESTIBULO); }
        });
        aJugar.setVisibility(View.GONE);
        cabecera.addView(aJugar, ui.bloque(12));
        irMazo = ui.boton(c.getString(R.string.juego_tienda_mi_mazo), false);
        android.graphics.drawable.Drawable flecha = UiIcons.drawable(UiIcons.CHEVRON_RIGHT, k.tintaCarta(JuegoCristal.NEUTRA), ui.px(20));
        flecha.setBounds(0, 0, ui.px(20), ui.px(20));
        irMazo.setCompoundDrawables(null, null, flecha, null);
        irMazo.setCompoundDrawablePadding(ui.px(6));
        irMazo.setPadding(ui.px(20), 0, ui.px(12), ui.sombraPx);
        irMazo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { JuegoTienda.this.casa.mostrar(JuegoPantalla.MAZO); }
        });
        irMazo.setVisibility(View.GONE);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        mp.topMargin = ui.px(12);
        cabecera.addView(irMazo, mp);
        col[0].addView(cabecera, ui.bloque(4));

        int columnas = casa.anchoColumna() >= ui.px(520) ? 6 : 3;
        col[0].addView(seccion(R.string.juego_tienda_restan, R.string.juego_tienda_restan_sub, JuegoCarta.NEGATIVA, columnas), ui.bloque(12));
        col[0].addView(seccion(R.string.juego_tienda_dobles_t, R.string.juego_tienda_dobles_sub, JuegoCarta.DOBLE, columnas), ui.bloque(12));

        // La hoja de compra, sobre un velo que apaga la pagina
        velo = new FrameLayout(c);
        velo.setBackgroundColor(k.contraste ? 0xB3000000 : k.oscuro ? 0x8C000000 : 0x52000000);
        velo.setClickable(true);
        velo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cerrarHoja(); }
        });
        // Tocar fuera cierra la hoja, pero el velo no es un boton: para un lector de pantalla estan Cancelar y Atras
        velo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hoja = ui.columna();
        hoja.setBackground(k.vidrio(ui.px(26), k.hoja, false));
        hoja.setPadding(ui.px(20), ui.px(20), ui.px(20), ui.px(16));
        JuegoUi.pararToques(hoja);                        // los toques en la hoja no la cierran
        LinearLayout arriba = new LinearLayout(c);
        arriba.setOrientation(LinearLayout.HORIZONTAL);
        arriba.setGravity(Gravity.CENTER_VERTICAL);
        hojaCarta = new JuegoCartaView(ui);
        hojaCarta.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arriba.addView(hojaCarta, new LinearLayout.LayoutParams(ui.px(104), JuegoUi.WRAP));
        LinearLayout textos = ui.columna();
        hojaTitulo = ui.texto("", 20, k.tinta, true);
        textos.addView(hojaTitulo, ui.bloque(0));
        hojaHace = ui.texto("", 14.5f, k.tenue, false);
        textos.addView(hojaHace, ui.bloque(4));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        tp.leftMargin = ui.px(16);
        arriba.addView(textos, tp);
        hoja.addView(arriba, ui.bloque(0));

        LinearLayout datos = new LinearLayout(c);
        datos.setOrientation(LinearLayout.HORIZONTAL);
        hojaPrecio = ui.cifra(16, k.tinta);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_precio), hojaPrecio, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hojaQueda = ui.cifra(16, k.tinta);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_te_queda), hojaQueda, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hojaTienes = ui.cifra(16, k.tinta);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_tienes_t), hojaTienes, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hoja.addView(datos, ui.bloque(18));

        LinearLayout botones = new LinearLayout(c);
        botones.setOrientation(LinearLayout.HORIZONTAL);
        hojaCancelar = ui.boton(c.getString(R.string.juego_cancelar), false);
        hojaCancelar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cerrarHoja(); }
        });
        botones.addView(hojaCancelar, new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hojaComprar = ui.boton(c.getString(R.string.juego_tienda_comprar), true);
        hojaComprar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { comprar(); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1.4f);
        cp.leftMargin = ui.px(10);
        botones.addView(hojaComprar, cp);
        hoja.addView(botones, ui.bloque(20));

        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Math.min(casa.anchoPx() - ui.px(20), ui.px(520)), JuegoUi.WRAP);
        hp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = ui.px(12);
        velo.addView(hoja, hp);
        velo.setVisibility(View.GONE);

        vista = new FrameLayout(c);
        vista.addView(pagina, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        vista.addView(velo, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        pintar(false);
    }

    /** Una seccion: panel de cristal con su titulo, una linea que la explica y la rejilla de sus seis cartas. */
    private View seccion(int titulo, int explicacion, int tipo, int columnas) {
        LinearLayout panel = ui.panel();
        ui.dentro(panel, 12, 14, 12, 14);
        TextView t = ui.etiqueta(c.getString(titulo));
        t.setPadding(ui.px(6), 0, ui.px(6), 0);
        panel.addView(t, ui.bloque(0));
        TextView e = ui.texto(c.getString(explicacion), 13.5f, k.tenue, false);
        e.setPadding(ui.px(6), 0, ui.px(6), 0);
        panel.addView(e, ui.bloque(3));
        panel.addView(casa.rejilla(celdas(tipo), columnas, 8), ui.bloque(12));
        return panel;
    }

    private List<View> celdas(int tipo) {
        List<View> out = new ArrayList<>();
        for (int v = JuegoCarta.VALOR_MIN; v <= JuegoCarta.VALOR_MAX; v++) {
            final JuegoCarta carta = JuegoCarta.de(tipo, v);
            LinearLayout celda = ui.columna();
            celda.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout marco = new FrameLayout(c);
            final JuegoCartaView dibujo = new JuegoCartaView(ui);
            dibujo.poner(carta, false);
            dibujo.anchoMaximo(72);
            dibujo.setMinimumHeight(ui.px(48));
            dibujo.setClickable(true);
            dibujo.setFocusable(true);
            JuegoUi.comoBoton(dibujo);
            dibujo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) { pedir(carta, dibujo); }
            });
            marco.addView(dibujo, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.WRAP));
            // Insignia "×n" en la esquina de la carta: cuantas se tienen ya
            JuegoCifra insignia = ui.cifra(9, k.sobreRelleno);
            insignia.setBackground(ui.pastilla(k.relleno));
            insignia.alinear(Gravity.CENTER_HORIZONTAL);
            insignia.setPadding(ui.px(7), ui.px(3), ui.px(7), ui.px(3));
            insignia.setMinimumWidth(ui.px(34));
            insignia.setMinimumHeight(ui.px(22));
            insignia.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // ya lo dice la carta
            insignia.setVisibility(View.GONE);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
            ip.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            ip.leftMargin = ui.px(30);
            marco.addView(insignia, ip);
            celda.addView(marco, ui.bloque(0));
            // Precio en una pastilla
            JuegoCifra precio = ui.cifra(10, k.tintaCarta(JuegoCristal.NEUTRA));
            precio.poner(JuegoBanco.PRECIO_CARTA);
            precio.setBackground(ui.pastilla(k.cartaNeutra));
            precio.alinear(Gravity.CENTER_HORIZONTAL);
            precio.setPadding(ui.px(11), ui.px(4), ui.px(11), ui.px(4));
            precio.setMinimumHeight(ui.px(24));
            precio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
            pp.topMargin = ui.px(2);
            celda.addView(precio, pp);
            enVenta.add(carta);
            cartas.add(dibujo);
            precios.add(precio);
            insignias.add(insignia);
            out.add(celda);
        }
        return out;
    }

    /** Pone al dia el saldo, las insignias y lo que se ve apagado por falta de saldo. {@code contando}: el saldo baja contando. */
    private void pintar(boolean contando) {
        int creditos = JuegoBanco.creditos(c);
        saldoPintado = creditos;
        if (contando) saldo.contarHasta(creditos);
        else saldo.poner(creditos);
        ((View) saldo.getParent()).setContentDescription(c.getResources().getQuantityString(R.plurals.juego_a11y_creditos, creditos, creditos));
        boolean alcanza = creditos >= JuegoBanco.PRECIO_CARTA;
        boolean llena = JuegoBanco.compradas(c).size() >= JuegoBanco.COMPRADAS_MAX;   // el tope de la coleccion
        boolean sePuede = alcanza && !llena;
        for (int i = 0; i < enVenta.size(); i++) {
            JuegoCarta carta = enVenta.get(i);
            int n = JuegoBanco.copias(c, carta);
            JuegoCifra insignia = insignias.get(i);
            insignia.poner("\u00d7" + n);
            insignia.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
            cartas.get(i).apagar(!sePuede);
            precios.get(i).setEnabled(sePuede);
            cartas.get(i).setContentDescription(c.getString(R.string.juego_tienda_carta_a11y, JuegoPantalla.nombre(c, carta), JuegoBanco.PRECIO_CARTA, n));
        }
        // El aviso de por que no se puede comprar sigue al saldo; el de la carta recien comprada no se pisa
        boolean libre = notaTipo == NOTA_NADA || notaTipo == NOTA_FALTAN || notaTipo == NOTA_TOPE;
        if (!alcanza && libre) {
            avisar(c.getString(R.string.juego_tienda_faltan, JuegoBanco.PRECIO_CARTA - creditos), NOTA_FALTAN);
        } else if (alcanza && llena && libre) {
            avisar(c.getString(R.string.juego_tienda_tope, JuegoBanco.COMPRADAS_MAX), NOTA_TOPE);
        } else if (sePuede && notaTipo != NOTA_COMPRADA) {
            nota.setVisibility(View.GONE);
            notaTipo = NOTA_NADA;
        }
        // Sin saldo para ninguna (y sin una compra recien hecha que contar): la invitacion a jugar
        boolean invitar = !alcanza && irMazo.getVisibility() != View.VISIBLE;
        invitacion.setVisibility(invitar ? View.VISIBLE : View.GONE);
        aJugar.setVisibility(invitar ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ la hoja de compra

    /** True si la hoja de compra esta abierta. */
    boolean hojaAbierta() { return velo.getVisibility() == View.VISIBLE; }

    /** La carta que ofrece la hoja abierta, o null. */
    JuegoCarta hojaDe() { return hojaAbierta() ? hojaDe : null; }

    /** Atras en la tienda: cierra la hoja si esta abierta. Devuelve si habia algo que cerrar. */
    boolean atras() {
        if (!hojaAbierta()) return false;
        cerrarHoja();
        return true;
    }

    /** El aviso de la cabecera, en el color de aviso (sin anunciarlo: lo anuncia quien lo provoca). */
    private void avisar(String s, int tipo) {
        nota.setText(s);
        nota.setTextColor(k.mal);
        nota.setVisibility(View.VISIBLE);
        notaTipo = tipo;
    }

    /**
     * La pagina del juego vuelve a verse con la tienda abierta: si el saldo ha cambiado fuera (el boton escondido
     * de los ajustes), la tienda se pone al dia; la hoja de compra, que llevaba las cuentas del saldo viejo, se cierra.
     */
    void alVolver() {
        if (JuegoBanco.creditos(c) == saldoPintado) return;
        cerrarHoja();
        pintar(false);
    }

    /** Toque en una carta: la hoja de compra, o por que no se puede (cuanto falta, o que la coleccion esta llena). */
    private void pedir(JuegoCarta carta, JuegoCartaView dibujo) {
        int creditos = JuegoBanco.creditos(c);
        if (!JuegoBanco.puedeComprar(c, carta)) {
            dibujo.temblar();
            boolean falta = creditos < JuegoBanco.PRECIO_CARTA;
            decir(falta ? c.getString(R.string.juego_tienda_faltan, JuegoBanco.PRECIO_CARTA - creditos)
                    : c.getString(R.string.juego_tienda_tope, JuegoBanco.COMPRADAS_MAX), false, true);
            notaTipo = falta ? NOTA_FALTAN : NOTA_TOPE;
            pintar(false);
            return;
        }
        hojaDe = carta;
        int n = JuegoBanco.copias(c, carta);
        hojaCarta.poner(carta, false);
        hojaTitulo.setText(c.getString(carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_tienda_titulo_resta : R.string.juego_tienda_titulo_doble, carta.valor));
        hojaHace.setText(c.getString(carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_tienda_hace_resta : R.string.juego_tienda_hace_doble, carta.valor));
        hojaPrecio.poner(JuegoBanco.PRECIO_CARTA);
        ((View) hojaPrecio.getParent()).setContentDescription(c.getString(R.string.juego_tienda_precio) + ": " + JuegoBanco.PRECIO_CARTA);
        hojaQueda.poner(creditos - JuegoBanco.PRECIO_CARTA);
        ((View) hojaQueda.getParent()).setContentDescription(c.getString(R.string.juego_tienda_te_queda) + ": " + (creditos - JuegoBanco.PRECIO_CARTA));
        hojaTienes.poner("\u00d7" + n);
        ((View) hojaTienes.getParent()).setContentDescription(c.getString(R.string.juego_tienda_tienes, n));
        String todo = c.getString(R.string.juego_tienda_hoja_a11y, JuegoPantalla.nombre(c, carta), JuegoBanco.PRECIO_CARTA, creditos - JuegoBanco.PRECIO_CARTA);
        hojaComprar.setContentDescription(todo);
        velo.setVisibility(View.VISIBLE);
        pagina.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (JuegoUi.animaciones() && velo.isAttachedToWindow()) {
            velo.setAlpha(0f);
            velo.animate().alpha(1f).setDuration(140).start();
            hoja.setTranslationY(ui.px(48));
            hoja.animate().translationY(0f).setDuration(200).start();
        }
        velo.announceForAccessibility(todo);
    }

    private void cerrarHoja() {
        if (!hojaAbierta()) return;
        hoja.animate().cancel();
        velo.animate().cancel();
        hoja.setTranslationY(0f);
        velo.setAlpha(1f);
        velo.setVisibility(View.GONE);
        pagina.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    /** El boton Comprar de la hoja: compra, cierra y lo cuenta (el saldo baja contando y la insignia sube). */
    private void comprar() {
        JuegoCarta carta = hojaDe;
        if (!hojaAbierta() || carta == null) return;
        boolean hecha = JuegoBanco.comprar(c, carta);
        cerrarHoja();
        if (hecha) {
            decir(c.getString(R.string.juego_tienda_comprada, JuegoUi.rotulo(carta)), true, false);
            notaTipo = NOTA_COMPRADA;
            pintar(true);
            int i = enVenta.indexOf(carta);
            if (i >= 0 && JuegoUi.animaciones() && insignias.get(i).isAttachedToWindow()) {
                View insignia = insignias.get(i);
                insignia.setScaleX(1.5f);
                insignia.setScaleY(1.5f);
                insignia.animate().scaleX(1f).scaleY(1f).setDuration(260).start();
            }
        } else {
            pintar(false);
        }
    }

    private void decir(String s, boolean conMazo, boolean aviso) {
        nota.setText(s);
        nota.setTextColor(aviso ? k.mal : k.tinta);
        nota.setVisibility(View.VISIBLE);
        irMazo.setVisibility(conMazo ? View.VISIBLE : View.GONE);
        nota.announceForAccessibility(s);
    }

    /** Para las pruebas: la pagina de debajo de la hoja. */
    ViewGroup pagina() { return (ViewGroup) pagina; }
}
