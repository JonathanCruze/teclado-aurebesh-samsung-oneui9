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
 * La tienda del juego: las cartas que restan y las dobles, del 1 al 6, cada una a su precio
 * ({@link JuegoBanco#precio}: las dobles cuestan mas que las que restan).
 *
 * <p><b>La pagina.</b> Una cabecera de cristal con el saldo en grande (cifras Aurebesh) y, pequeno, lo que cuestan
 * las cartas; debajo, dos secciones claras, "Restan" y "Dobles", cada una con sus seis cartas en rejilla (nunca en
 * una lista horizontal: deslizar de lado cambia de pagina). Cada carta lleva su precio en una pastilla y, si ya se
 * tiene, una insignia "×2" con cuantas. Lo que no alcanza se ve apagado, carta a carta (con saldo para una que
 * resta y no para una doble, las dobles se apagan y las otras no). Sin saldo para ninguna, la cabecera dice cuanto
 * falta para la mas barata e invita a jugar; tocar una carta que no alcanza dice cuanto falta para esa.
 *
 * <p><b>Los tableros.</b> Justo debajo de la cabecera, los tres tableros de la mesa ({@link JuegoBanco#precioTablero}), cada
 * uno con su miniatura ({@link JuegoMiniatura}), su nombre, una linea que dice como es y su estado: el precio, "Usar" si
 * ya se tiene o "En uso", con una palomita, el que esta puesto. En una pantalla ancha van en tres columnas; en un
 * telefono, uno debajo de otro. Se toca la fila entera: comprar pasa por la misma hoja que las cartas y deja el tablero
 * puesto; usar otro lo cambia en el acto. Con el modo zen encendido, una linea recuerda que ese modo lleva su propia mesa.
 *
 * <p><b>La compra.</b> Tocar una carta abre una hoja inferior de cristal con la carta en grande, lo que hace en
 * una linea, el precio, el saldo que quedaria y los botones Comprar y Cancelar (Atras tambien la cierra). Al
 * comprar, la hoja se cierra, el saldo baja contando, la insignia de la carta sube y aparece el acceso a "Mi
 * mazo": la carta comprada entra en la coleccion y hay que ponerla en el mazo para usarla.
 *
 * <p><b>El sonido</b> ({@link JuegoSonido}): un toque al abrir la hoja de una carta, dos notas agudas al comprarla
 * y un golpe sordo, con el temblor de la carta, cuando no se puede.
 */
final class JuegoTienda {

    private final JuegoPantalla casa;
    private final JuegoUi ui;
    private final JuegoCristal k;
    private final Context c;
    /** La pantalla entera: la pagina desplazable y, encima, el velo con la hoja de compra. */
    final FrameLayout vista;
    private final View pagina;
    /** La columna desplazable de la pagina: sube al principio cuando la cabecera dice algo ({@link #decir}). */
    private final android.widget.ScrollView desplazable;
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

    /** Los tableros, por su numero: la fila que se toca, su miniatura y las tres formas de su estado (solo se ve una). */
    final View[] filaTablero = new View[JuegoBanco.TABLEROS];
    final JuegoMiniatura[] miniTablero = new JuegoMiniatura[JuegoBanco.TABLEROS];
    final JuegoCifra[] precioTablero = new JuegoCifra[JuegoBanco.TABLEROS];
    final TextView[] usarTablero = new TextView[JuegoBanco.TABLEROS], enUsoTablero = new TextView[JuegoBanco.TABLEROS];
    static final int[] NOMBRE_TABLERO = {R.string.juego_tablero_clasico, R.string.juego_tablero_vintage, R.string.juego_tablero_zen};
    static final int[] QUE_TABLERO = {R.string.juego_tablero_clasico_que, R.string.juego_tablero_vintage_que, R.string.juego_tablero_zen_que};

    // La hoja inferior de compra
    final FrameLayout velo;
    final LinearLayout hoja;
    private final android.widget.ScrollView hojaOferta;
    final JuegoCartaView hojaCarta;
    final JuegoMiniatura hojaMini;
    final TextView hojaTitulo, hojaHace;
    final JuegoCifra hojaPrecio, hojaQueda, hojaTienes;
    final Button hojaComprar;
    final Button hojaCancelar;
    private JuegoCarta hojaDe;                           // lo que vende la hoja: una carta o, si es null, un tablero
    private int hojaTablero = -1;
    /** Que cuenta ahora el aviso de la cabecera. */
    private static final int NOTA_NADA = 0, NOTA_FALTAN = 1, NOTA_COMPRADA = 2, NOTA_TOPE = 3, NOTA_TABLERO = 4;
    private int notaTipo = NOTA_NADA;
    /** La carta que se toco sin saldo para ella: el aviso de "te faltan" habla de esa; null = de la mas barata. */
    private JuegoCarta faltaDe;
    /** Lo mismo con el tablero que se toco sin saldo (-1 = ninguno). */
    private int faltaTablero = -1;
    private int saldoPintado = -1;
    /** De que habla el aviso de algo hecho: la carta comprada, o el tablero y si se compro ahora (si no, solo se puso). */
    private JuegoCarta notaCarta;
    private int notaTablero = -1;
    private boolean notaTableroComprado;

    JuegoTienda(JuegoPantalla casa) {
        this.casa = casa;
        this.ui = casa.ui;
        this.k = ui.k;
        this.c = casa.getContext();
        LinearLayout[] col = new LinearLayout[1];
        pagina = casa.pagina(c.getString(R.string.juego_tienda), col);
        desplazable = (android.widget.ScrollView) col[0].getParent().getParent();

        // Cabecera: el saldo en grande y lo que cuestan las cartas
        LinearLayout cabecera = ui.panel();
        ui.dentro(cabecera, 20, 16, 20, 16);
        saldo = ui.cifra(28, k.tinta);
        saldo.creditos(true);
        LinearLayout dato = ui.dato(c.getString(R.string.juego_creditos), saldo, Gravity.LEFT);
        cabecera.addView(dato, ui.bloque(0));
        TextView linea = ui.texto(c.getString(R.string.juego_tienda_precio_linea, JuegoBanco.PRECIO_RESTA, JuegoBanco.PRECIO_DOBLE), 13.5f, k.tenue, false);
        cabecera.addView(linea, ui.bloque(10));
        nota = ui.texto("", 14.5f, k.tinta, true);
        nota.setVisibility(View.GONE);
        cabecera.addView(nota, ui.bloque(10));
        invitacion = ui.texto(c.getString(R.string.juego_tienda_sin_saldo), 14, k.tenue, false);
        invitacion.setVisibility(View.GONE);
        cabecera.addView(invitacion, ui.bloque(2));
        aJugar = ui.boton(c.getString(R.string.juego_jugar), true);
        aJugar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                JuegoTienda.this.casa.mostrar(JuegoPantalla.VESTIBULO);
            }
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
            @Override public void onClick(View v) {
                JuegoSonido.tocar(c, JuegoSonido.TOQUE);
                JuegoTienda.this.casa.mostrar(JuegoPantalla.MAZO);
            }
        });
        irMazo.setVisibility(View.GONE);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
        mp.topMargin = ui.px(12);
        cabecera.addView(irMazo, mp);
        col[0].addView(cabecera, ui.bloque(4));

        int columnas = casa.anchoColumna() >= ui.px(520) ? 6 : 3;
        col[0].addView(tableros(columnas == 6), ui.bloque(12));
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
        int anchoHoja = Math.min(casa.anchoPx() - ui.px(20), ui.px(520));
        // Con la letra muy grande el dibujo no deja sitio a su lado: va encima del texto o, si la ventana es baja, no va
        apilada = c.getResources().getConfiguration().fontScale >= 1.5f && anchoHoja < ui.px(440);
        sinDibujo = apilada && c.getResources().getConfiguration().screenHeightDp < 480;
        if (apilada) {
            arriba.setOrientation(LinearLayout.VERTICAL);
            arriba.setGravity(Gravity.LEFT);
        }
        hojaCarta = new JuegoCartaView(ui);
        hojaCarta.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arriba.addView(hojaCarta, new LinearLayout.LayoutParams(ui.px(104), JuegoUi.WRAP));
        hojaMini = new JuegoMiniatura(ui, JuegoBanco.TABLERO_VINTAGE);
        hojaMini.setVisibility(View.GONE);
        arriba.addView(hojaMini, new LinearLayout.LayoutParams(ui.px(132), JuegoUi.WRAP));
        LinearLayout textos = ui.columna();
        hojaTitulo = ui.texto("", 20, k.tinta, true);
        textos.addView(hojaTitulo, ui.bloque(0));
        hojaHace = ui.texto("", 14.5f, k.tenue, false);
        textos.addView(hojaHace, ui.bloque(4));
        LinearLayout.LayoutParams tp = apilada ? ui.bloque(sinDibujo ? 0 : 12) : new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
        if (!apilada) tp.leftMargin = ui.px(16);
        arriba.addView(textos, tp);
        LinearLayout oferta = ui.columna();
        oferta.addView(arriba, ui.bloque(0));

        LinearLayout datos = new LinearLayout(c);
        datos.setOrientation(LinearLayout.HORIZONTAL);
        hojaPrecio = ui.cifra(16, k.tinta);
        hojaPrecio.creditos(true);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_precio), hojaPrecio, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hojaQueda = ui.cifra(16, k.tinta);
        hojaQueda.creditos(true);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_te_queda), hojaQueda, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        hojaTienes = ui.cifra(16, k.tinta);
        datos.addView(ui.dato(c.getString(R.string.juego_tienda_tienes_t), hojaTienes, Gravity.LEFT), new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f));
        // Lo que se vende se desplaza si no cabe (la tapa de un plegable con la letra muy grande): lo que cuesta y lo que queda,
        // "Cancelar" y "Comprar" van fuera, siempre a la vista y a su tamano. Donde cabe todo, mide lo mismo que sin desplazamiento
        hojaOferta = new android.widget.ScrollView(c);
        hojaOferta.addView(oferta, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.WRAP));
        hoja.addView(hojaOferta, new LinearLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.WRAP, 1f));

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

        // Los dos rotulos, en una linea y del mismo tamano: con la letra muy grande encogen lo justo para caber en su boton
        float reparto = anchoHoja - 2 * ui.px(20) - ui.px(10), letra = 1f;
        Button[] dos = {hojaCancelar, hojaComprar};
        for (int i = 0; i < dos.length; i++) {
            float sitio = reparto * (i == 0 ? 1f : 1.4f) / 2.4f - 2 * ui.px(10);
            letra = Math.min(letra, sitio / dos[i].getPaint().measureText(dos[i].getText().toString()));
        }
        if (letra < 1f) for (int i = 0; i < dos.length; i++) dos[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dos[i].getTextSize() * letra);

        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(anchoHoja, JuegoUi.WRAP);
        hp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = ui.px(12);
        if (apilada) hp.topMargin = ui.px(BAJO_MARCADOR_DP);     // el marcador de pagina se pinta por encima de todo: que no caiga sobre el nombre
        velo.addView(hoja, hp);
        velo.setVisibility(View.GONE);

        vista = new FrameLayout(c);
        vista.addView(pagina, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        vista.addView(velo, new FrameLayout.LayoutParams(JuegoUi.MATCH, JuegoUi.MATCH));
        pintar(false);
    }

    /** Lo que el marcador de pagina ocupa arriba (acaba a 51 dp) y un respiro, en dp. */
    private static final int BAJO_MARCADOR_DP = 56;
    /** La hoja de compra lleva el dibujo encima del texto, y no al lado; y no lo lleva, si ademas la ventana es baja. */
    private final boolean apilada, sinDibujo;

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

    // ------------------------------------------------------------------ los tableros

    /** Lo que mide de ancho la miniatura de una fila, en dp. */
    private static final int MINI_DP = 84;

    /** La seccion de los tableros: en tres columnas en una pantalla ancha o, en un telefono, uno debajo de otro. */
    private View tableros(boolean ancha) {
        LinearLayout panel = ui.panel();
        ui.dentro(panel, 12, 14, 12, ancha ? 14 : 8);
        TextView t = ui.etiqueta(c.getString(R.string.juego_tableros));
        t.setPadding(ui.px(6), 0, ui.px(6), 0);
        panel.addView(t, ui.bloque(0));
        TextView e = ui.texto(c.getString(casa.chill() ? R.string.juego_tableros_zen : R.string.juego_tableros_sub), 13.5f, k.tenue, false);
        e.setPadding(ui.px(6), 0, ui.px(6), 0);
        panel.addView(e, ui.bloque(3));
        List<View> celdas = new ArrayList<>();
        for (int i = 0; i < JuegoBanco.TABLEROS; i++) celdas.add(tablero(i, ancha));
        panel.addView(casa.rejilla(celdas, ancha ? JuegoBanco.TABLEROS : 1, ancha ? 8 : 0), ui.bloque(ancha ? 8 : 4));
        if (ancha) for (int i = 0; i < celdas.size(); i++) celdas.get(i).getLayoutParams().height = JuegoUi.MATCH;     // las tres, igual de altas
        return panel;
    }

    /** Un tablero en venta: se toca entero. */
    private View tablero(final int cual, boolean columna) {
        LinearLayout l = columna ? ui.columna() : ui.fila();
        l.setPadding(ui.px(6), ui.px(8), ui.px(6), ui.px(8));
        l.setMinimumHeight(ui.px(48));
        l.setBackground(ui.onda(0x00000000, ui.px(14)));
        JuegoMiniatura mini = new JuegoMiniatura(ui, cual);
        l.addView(mini, new LinearLayout.LayoutParams(columna ? JuegoUi.MATCH : ui.px(MINI_DP), JuegoUi.WRAP));

        LinearLayout textos = ui.columna();
        TextView nombre = ui.texto(c.getString(NOMBRE_TABLERO[cual]), 16, k.tinta, true);
        textos.addView(nombre, ui.bloque(0));
        textos.addView(ui.texto(c.getString(QUE_TABLERO[cual]), 13.5f, k.tenue, false), ui.bloque(1));

        // Su estado: el precio en su pastilla, "Usar" tenido del acento o "En uso", sin pastilla y con una palomita
        FrameLayout estado = new FrameLayout(c);
        JuegoCifra precio = ui.cifra(12, k.tintaCarta(JuegoCristal.NEUTRA));
        precio.creditos(true);
        precio.poner(JuegoBanco.precioTablero(cual));
        precio.apagadaDe(k.tintaApagada(k.cartaNeutra, k.tintaCarta(JuegoCristal.NEUTRA), 3.3));
        precio.setBackground(ui.pastilla(k.cartaNeutra));
        precio.alinear(Gravity.CENTER_HORIZONTAL);
        precio.setPadding(ui.px(12), 0, ui.px(12), 0);
        precio.setMinimumHeight(ui.px(30));
        TextView usar = ui.texto(c.getString(R.string.juego_tablero_usar), 14, k.sobreRelleno, true);
        usar.setBackground(ui.pastilla(k.relleno));
        usar.setPadding(ui.px(16), 0, ui.px(16), 0);
        TextView enUso = ui.texto(c.getString(R.string.juego_tablero_en_uso), 14, k.tinta, true);
        int lado = Math.round(enUso.getTextSize() * 1.2f);
        android.graphics.drawable.Drawable palomita = UiIcons.drawable(UiIcons.CHECK, k.tinta, lado);
        palomita.setBounds(0, 0, lado, lado);
        enUso.setCompoundDrawables(palomita, null, null, null);
        enUso.setCompoundDrawablePadding(ui.px(4));
        View[] formas = {precio, usar, enUso};
        for (int i = 0; i < formas.length; i++) {
            if (formas[i] instanceof TextView) {
                TextView tv = (TextView) formas[i];
                tv.setGravity(Gravity.CENTER);
                tv.setMinHeight(ui.px(30));
                tv.setMaxLines(1);
            }
            estado.addView(formas[i], new FrameLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP, Gravity.CENTER_VERTICAL | (columna ? Gravity.LEFT : Gravity.RIGHT)));
        }

        if (columna) {
            // Las tres columnas, con el nombre y la linea del mismo alto: los estados quedan a la misma altura
            l.addView(textos, new LinearLayout.LayoutParams(JuegoUi.MATCH, 0, 1f));
            ((LinearLayout.LayoutParams) textos.getLayoutParams()).topMargin = ui.px(10);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(JuegoUi.WRAP, JuegoUi.WRAP);
            ep.topMargin = ui.px(8);
            l.addView(estado, ep);
        } else {
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, JuegoUi.WRAP, 1f);
            tp.leftMargin = ui.px(12);
            l.addView(textos, tp);
            // El estado va a la derecha si el nombre mas largo cabe a su lado en una linea; si no (360 dp o la letra grande), debajo del texto
            int estadoW = 0, libre = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            for (int i = 0; i < formas.length; i++) {
                formas[i].measure(libre, libre);
                estadoW = Math.max(estadoW, formas[i].getMeasuredWidth());
            }
            float largo = 0f;
            for (int i = 0; i < NOMBRE_TABLERO.length; i++) largo = Math.max(largo, nombre.getPaint().measureText(c.getString(NOMBRE_TABLERO[i])));
            int sitio = casa.anchoColumna() - ui.px(2 * 12 + 2 * 6 + MINI_DP + 12 + 8) - estadoW;
            if (largo <= sitio) {
                LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(estadoW, JuegoUi.WRAP);
                ep.leftMargin = ui.px(8);
                l.addView(estado, ep);
            } else {
                for (int i = 0; i < formas.length; i++) ((FrameLayout.LayoutParams) formas[i].getLayoutParams()).gravity = Gravity.CENTER_VERTICAL | Gravity.LEFT;
                textos.addView(estado, ui.bloque(6));
            }
        }
        JuegoUi.nadaDentro(l);                           // un lector de pantalla lee la fila entera, no sus piezas
        l.setClickable(true);
        l.setFocusable(true);
        JuegoUi.comoBoton(l);
        l.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { tocarTablero(cual); }
        });
        filaTablero[cual] = l;
        miniTablero[cual] = mini;
        precioTablero[cual] = precio;
        usarTablero[cual] = usar;
        enUsoTablero[cual] = enUso;
        return l;
    }

    /** Pone al dia el estado de los tres tableros con ese saldo. */
    private void pintarTableros(int creditos) {
        int puesto = JuegoBanco.tablero(c);
        for (int i = 0; i < JuegoBanco.TABLEROS; i++) {
            boolean tiene = JuegoBanco.tieneTablero(c, i), alcanza = creditos >= JuegoBanco.precioTablero(i);
            precioTablero[i].setVisibility(tiene ? View.GONE : View.VISIBLE);
            precioTablero[i].setEnabled(alcanza);
            miniTablero[i].apagar(!tiene && !alcanza);
            usarTablero[i].setVisibility(tiene && i != puesto ? View.VISIBLE : View.GONE);
            enUsoTablero[i].setVisibility(i == puesto ? View.VISIBLE : View.GONE);
            filaTablero[i].setSelected(i == puesto);
            String nombre = c.getString(NOMBRE_TABLERO[i]), que = c.getString(QUE_TABLERO[i]);
            filaTablero[i].setContentDescription(i == puesto ? c.getString(R.string.juego_tablero_a11y_en_uso, nombre, que)
                    : tiene ? c.getString(R.string.juego_tablero_a11y_usar, nombre, que)
                    : c.getString(R.string.juego_tablero_a11y_precio, nombre, que, JuegoBanco.precioTablero(i)));
        }
    }

    /** Toque en un tablero: usarlo, si se tiene; si no, la hoja de compra o cuanto falta. */
    private void tocarTablero(int cual) {
        String nombre = c.getString(NOMBRE_TABLERO[cual]);
        if (JuegoBanco.tieneTablero(c, cual)) {
            if (JuegoBanco.tablero(c) == cual || !JuegoBanco.ponerTablero(c, cual)) return;
            JuegoSonido.tocar(c, JuegoSonido.TOQUE);
            String dice = c.getString(R.string.juego_tablero_puesto, nombre);
            // Lo que dijera la cabecera de otro tablero (comprado, no alcanza) ya no viene a cuento: ahora confirma este, sin
            // cambiar de alto, para que la lista no se mueva bajo el dedo
            if (notaTipo == NOTA_TABLERO || (faltaTablero >= 0 && JuegoBanco.creditos(c) >= JuegoBanco.precioMinimo())) {
                int lineas = Math.max(nota.getLineCount(), nota.getMinLines());
                nota.setText(dice);
                nota.setTextColor(k.tinta);
                nota.setMinLines(lineas);
                notaTipo = NOTA_TABLERO;
                notaTablero = cual;
                notaTableroComprado = false;
            }
            faltaTablero = -1;
            pintar(false);
            casa.cambiaBajoElDedo();
            filaTablero[cual].announceForAccessibility(dice);
            return;
        }
        faltaDe = null;
        faltaTablero = -1;
        if (!JuegoBanco.puedeComprarTablero(c, cual)) {
            JuegoSonido.tocar(c, JuegoSonido.NO);
            faltaTablero = cual;
            decir(faltan(JuegoBanco.creditos(c)), false, true);
            notaTipo = NOTA_FALTAN;
            pintar(false);
            casa.cambiaBajoElDedo();                     // la pagina sube a decirlo: bajo el dedo queda otra cosa
            return;
        }
        JuegoSonido.tocar(c, JuegoSonido.TOQUE);
        ofrecerTablero(cual);
    }

    /** Abre la hoja de compra de ese tablero. */
    private void ofrecerTablero(int cual) {
        String nombre = c.getString(NOMBRE_TABLERO[cual]);
        hojaDe = null;
        hojaTablero = cual;
        hojaMini.poner(cual);
        abrirHoja(nombre, c.getString(QUE_TABLERO[cual]), nombre, JuegoBanco.precioTablero(cual), JuegoBanco.creditos(c), 0);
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
            precio.creditos(true);
            precio.poner(JuegoBanco.precio(carta));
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
        boolean alcanza = creditos >= JuegoBanco.precioMinimo();                      // hay saldo para alguna carta
        boolean llena = JuegoBanco.compradas(c).size() >= JuegoBanco.COMPRADAS_MAX;   // el tope de la coleccion
        for (int i = 0; i < enVenta.size(); i++) {
            JuegoCarta carta = enVenta.get(i);
            int n = JuegoBanco.copias(c, carta);
            JuegoCifra insignia = insignias.get(i);
            insignia.poner("\u00d7" + n);
            insignia.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
            boolean sePuede = !llena && creditos >= JuegoBanco.precio(carta);         // cada carta, segun su precio
            cartas.get(i).apagar(!sePuede);
            precios.get(i).setEnabled(sePuede);
            cartas.get(i).setContentDescription(c.getString(R.string.juego_tienda_carta_a11y, JuegoPantalla.nombre(c, carta), JuegoBanco.precio(carta), n));
        }
        pintarTableros(creditos);
        if (faltaTablero >= 0 && creditos >= JuegoBanco.precioTablero(faltaTablero)) faltaTablero = -1;
        if (faltaDe != null && creditos >= JuegoBanco.precio(faltaDe)) faltaDe = null;   // ya alcanza para la que se toco
        // El aviso de por que no se puede comprar sigue al saldo; el de la carta recien comprada no se pisa
        boolean libre = notaTipo == NOTA_NADA || notaTipo == NOTA_FALTAN || notaTipo == NOTA_TOPE;
        if (libre && (!alcanza || faltaDe != null || faltaTablero >= 0)) {
            avisar(faltan(creditos), NOTA_FALTAN);
        } else if (libre && llena) {
            avisar(c.getString(R.string.juego_tienda_tope, JuegoBanco.COMPRADAS_MAX), NOTA_TOPE);
        } else if (notaTipo != NOTA_COMPRADA && notaTipo != NOTA_TABLERO) {
            nota.setVisibility(View.GONE);
            notaTipo = NOTA_NADA;
        }
        // Sin saldo para ninguna (y sin una compra recien hecha que contar): la invitacion a jugar. En modo zen no: se
        // juega sin apuesta y no se gana ningun credito
        boolean invitar = !casa.chill() && !alcanza && irMazo.getVisibility() != View.VISIBLE && notaTipo != NOTA_TABLERO;
        invitacion.setVisibility(invitar ? View.VISIBLE : View.GONE);
        aJugar.setVisibility(invitar ? View.VISIBLE : View.GONE);
    }

    /**
     * Cuanto falta con ese saldo: para el tablero que se toco ({@link #faltaTablero}), para la carta doble que se toco sin que alcanzara ({@link #faltaDe}) o, si no,
     * para la carta mas barata de la tienda (una de las que restan).
     */
    private String faltan(int creditos) {
        if (faltaTablero >= 0) return c.getString(R.string.juego_tablero_faltan, JuegoBanco.precioTablero(faltaTablero) - creditos, c.getString(NOMBRE_TABLERO[faltaTablero]));
        if (faltaDe != null && faltaDe.eligeSigno() && creditos < JuegoBanco.precio(faltaDe)) {
            return c.getString(R.string.juego_tienda_faltan_doble, JuegoBanco.precio(faltaDe) - creditos);
        }
        return c.getString(R.string.juego_tienda_faltan, JuegoBanco.precioMinimo() - creditos);
    }

    // ------------------------------------------------------------------ la hoja de compra

    /** True si la hoja de compra esta abierta. */
    boolean hojaAbierta() { return velo.getVisibility() == View.VISIBLE; }

    /** La carta que ofrece la hoja abierta, o null. */
    JuegoCarta hojaDe() { return hojaAbierta() ? hojaDe : null; }

    /** El tablero que ofrece la hoja abierta, o -1. */
    int hojaTablero() { return hojaAbierta() && hojaDe == null ? hojaTablero : -1; }

    /** Lo que ofrece la hoja abierta, para guardarlo: el codigo de la carta o el numero del tablero; null si esta cerrada. */
    String hoja() { return !hojaAbierta() ? null : hojaDe != null ? hojaDe.codigo() : String.valueOf(hojaTablero); }

    /** Vuelve a abrir la hoja que devolvio {@link #hoja} (null = ninguna), sin sonido, si lo que ofrecia aun se puede comprar. */
    void reabrir(String que) {
        if (que == null) return;
        JuegoCarta carta = JuegoCarta.leer(que);
        if (carta != null) {
            if (enVenta.contains(carta) && JuegoBanco.puedeComprar(c, carta)) ofrecer(carta);
            return;
        }
        for (int i = 0; i < JuegoBanco.TABLEROS; i++) {
            if (que.equals(String.valueOf(i)) && JuegoBanco.puedeComprarTablero(c, i)) ofrecerTablero(i);
        }
    }

    // Lo que dice la cabecera, para guardarlo: que es y de que carta o de que tablero habla
    private static final String AVISO_COMPRADA = "compra:", AVISO_TABLERO = "tablero:", AVISO_PUESTO = "puesto:", AVISO_FALTA = "falta:", AVISO_FALTA_TABLERO = "faltan:";

    /** Lo que dice ahora la cabecera (algo comprado, el tablero puesto o lo que falta para lo que se toco), para guardarlo; null si nada de eso. */
    String aviso() {
        if (notaTipo == NOTA_COMPRADA && notaCarta != null) return AVISO_COMPRADA + notaCarta.codigo();
        if (notaTipo == NOTA_TABLERO && notaTablero >= 0) return (notaTableroComprado ? AVISO_TABLERO : AVISO_PUESTO) + notaTablero;
        if (notaTipo == NOTA_FALTAN && faltaDe != null) return AVISO_FALTA + faltaDe.codigo();
        if (notaTipo == NOTA_FALTAN && faltaTablero >= 0) return AVISO_FALTA_TABLERO + faltaTablero;
        return null;
    }

    /** Vuelve a decir en la cabecera lo que devolvio {@link #aviso} (null = nada), si sigue siendo verdad: sin anunciarlo ni mover la lista. */
    void reponerAviso(String que) {
        int corte = que == null ? -1 : que.indexOf(':');
        if (corte < 0) return;
        String clase = que.substring(0, corte + 1), cual = que.substring(corte + 1);
        JuegoCarta carta = JuegoCarta.leer(cual);
        int tablero = -1;
        for (int i = 0; i < JuegoBanco.TABLEROS; i++) if (cual.equals(String.valueOf(i))) tablero = i;
        String dice = null;
        if (clase.equals(AVISO_COMPRADA) && carta != null && JuegoBanco.copias(c, carta) > 0) {
            dice = c.getString(R.string.juego_tienda_comprada, JuegoUi.rotulo(carta));
            notaTipo = NOTA_COMPRADA;
            notaCarta = carta;
            irMazo.setVisibility(View.VISIBLE);
        } else if ((clase.equals(AVISO_TABLERO) || clase.equals(AVISO_PUESTO)) && tablero >= 0 && JuegoBanco.tablero(c) == tablero) {
            notaTableroComprado = clase.equals(AVISO_TABLERO);
            dice = c.getString(notaTableroComprado ? R.string.juego_tablero_comprado : R.string.juego_tablero_puesto, c.getString(NOMBRE_TABLERO[tablero]));
            notaTipo = NOTA_TABLERO;
            notaTablero = tablero;
        } else if (clase.equals(AVISO_FALTA) && carta != null && enVenta.contains(carta)) {
            faltaDe = carta;                             // (lo que falta lo escribe pintar, con el saldo de ahora)
        } else if (clase.equals(AVISO_FALTA_TABLERO) && tablero >= 0 && !JuegoBanco.tieneTablero(c, tablero)) {
            faltaTablero = tablero;
        }
        if (dice != null) {
            nota.setText(dice);
            nota.setTextColor(k.tinta);
            nota.setVisibility(View.VISIBLE);
        }
        pintar(false);
    }

    /** Atras en la tienda: cierra la hoja si esta abierta. Devuelve si habia algo que cerrar. */
    boolean atras() {
        if (!hojaAbierta()) return false;
        cerrarHoja();
        return true;
    }

    /** El aviso de la cabecera, en el color de aviso (sin anunciarlo: lo anuncia quien lo provoca). */
    private void avisar(String s, int tipo) {
        nota.setMinLines(0);
        nota.setText(s);
        nota.setTextColor(k.aviso);
        nota.setVisibility(View.VISIBLE);
        notaTipo = tipo;
    }

    /**
     * La pagina del juego vuelve a verse con la tienda abierta: si el saldo ha cambiado mientras no se veia, la tienda
     * se pone al dia; la hoja de compra, que llevaba las cuentas del saldo viejo, se cierra.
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
            JuegoSonido.tocar(c, JuegoSonido.NO);
            boolean falta = creditos < JuegoBanco.precio(carta);
            faltaTablero = -1;
            faltaDe = falta ? carta : null;
            decir(falta ? faltan(creditos) : c.getString(R.string.juego_tienda_tope, JuegoBanco.COMPRADAS_MAX), false, true);
            notaTipo = falta ? NOTA_FALTAN : NOTA_TOPE;
            pintar(false);
            return;
        }
        JuegoSonido.tocar(c, JuegoSonido.TOQUE);
        faltaDe = null;
        faltaTablero = -1;
        ofrecer(carta);
    }

    /** Abre la hoja de compra de esa carta. */
    private void ofrecer(JuegoCarta carta) {
        hojaDe = carta;
        hojaCarta.poner(carta, false);
        abrirHoja(c.getString(carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_tienda_titulo_resta : R.string.juego_tienda_titulo_doble, carta.valor),
                c.getString(carta.tipo == JuegoCarta.NEGATIVA ? R.string.juego_tienda_hace_resta : R.string.juego_tienda_hace_doble, carta.valor),
                JuegoPantalla.nombre(c, carta), JuegoBanco.precio(carta), JuegoBanco.creditos(c), JuegoBanco.copias(c, carta));
    }

    /**
     * Abre la hoja de compra de lo que se acaba de tocar ({@link #hojaDe} o, si es null, {@link #hojaTablero}): su titulo, lo
     * que hace, como lo nombra un lector de pantalla, lo que cuesta y, de una carta, cuantas se tienen ya.
     */
    private void abrirHoja(String titulo, String hace, String dicho, int cuesta, int creditos, int n) {
        if (notaTipo == NOTA_FALTAN) {                   // el aviso de lo que no alcanzaba ya no viene a cuento
            nota.setVisibility(View.GONE);
            notaTipo = NOTA_NADA;
        }
        boolean esCarta = hojaDe != null;
        hojaCarta.setVisibility(esCarta && !sinDibujo ? View.VISIBLE : View.GONE);
        hojaMini.setVisibility(esCarta || sinDibujo ? View.GONE : View.VISIBLE);
        ((View) hojaTienes.getParent()).setVisibility(esCarta ? View.VISIBLE : View.GONE);     // un tablero se compra una vez
        hojaOferta.scrollTo(0, 0);
        hojaTitulo.setText(titulo);
        hojaHace.setText(hace);
        hojaPrecio.poner(cuesta);
        ((View) hojaPrecio.getParent()).setContentDescription(c.getString(R.string.juego_tienda_precio) + ": " + cuesta);
        hojaQueda.poner(creditos - cuesta);
        ((View) hojaQueda.getParent()).setContentDescription(c.getString(R.string.juego_tienda_te_queda) + ": " + (creditos - cuesta));
        hojaTienes.poner("\u00d7" + n);
        ((View) hojaTienes.getParent()).setContentDescription(c.getString(R.string.juego_tienda_tienes, n));
        String todo = c.getString(R.string.juego_tienda_hoja_a11y, dicho, cuesta, creditos - cuesta);
        hojaComprar.setContentDescription(todo);
        velo.setVisibility(View.VISIBLE);
        casa.cambiaBajoElDedo();                         // "Comprar" sale donde estaba la carta: el segundo toque de un toque doble no la compra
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
        casa.cambiaBajoElDedo();                         // y al quitarse vuelven debajo las cartas de la pagina
        pagina.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    /** El boton Comprar de la hoja: compra, cierra y lo cuenta (el saldo baja contando y la insignia sube). */
    private void comprar() {
        JuegoCarta carta = hojaDe;
        if (!hojaAbierta()) return;
        if (carta == null) {
            comprarTablero();
            return;
        }
        boolean hecha = JuegoBanco.comprar(c, carta);
        cerrarHoja();
        if (hecha) {
            JuegoSonido.tocar(c, JuegoSonido.COMPRA);
            decir(c.getString(R.string.juego_tienda_comprada, JuegoUi.rotulo(carta)), true, false);
            notaTipo = NOTA_COMPRADA;
            notaCarta = carta;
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

    /** Lo mismo con un tablero: se compra, queda puesto y la cabecera lo dice. */
    private void comprarTablero() {
        int cual = hojaTablero;
        boolean hecha = JuegoBanco.comprarTablero(c, cual);
        cerrarHoja();
        if (!hecha) {
            pintar(false);
            return;
        }
        JuegoSonido.tocar(c, JuegoSonido.COMPRA);
        decir(c.getString(R.string.juego_tablero_comprado, c.getString(NOMBRE_TABLERO[cual])), false, false);
        notaTipo = NOTA_TABLERO;
        notaTablero = cual;
        notaTableroComprado = true;
        pintar(true);
    }

    private void decir(String s, boolean conMazo, boolean aviso) {
        nota.setMinLines(0);
        nota.setText(s);
        nota.setTextColor(aviso ? k.aviso : k.tinta);
        nota.setVisibility(View.VISIBLE);
        irMazo.setVisibility(conMazo ? View.VISIBLE : View.GONE);
        nota.announceForAccessibility(s);
        // En una pantalla pequena la cabecera queda fuera de la vista al tocar las cartas de abajo: la pagina sube a ensenarlo
        if (JuegoUi.animaciones()) desplazable.smoothScrollTo(0, 0);
        else desplazable.scrollTo(0, 0);
    }

    /** Para las pruebas: la pagina de debajo de la hoja. */
    ViewGroup pagina() { return (ViewGroup) pagina; }
}
