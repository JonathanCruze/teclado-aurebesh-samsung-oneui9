package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.os.SystemClock;
import android.os.PowerManager;
import android.content.Context;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * El panel de un jugador en la mesa: una lamina de cristal con su nombre, las tres marcas de rondas ganadas, su
 * CONTADOR grande (el total, en cifras Aurebesh: el protagonista de la mesa) y una sola fila con los nueve huecos
 * donde van llegando sus cartas. El del rival ensena ademas su mano boca abajo. La mesa pone dos, el rival arriba
 * y el jugador abajo.
 *
 * <p>No hay texto que narre la partida: lo que pasa se ve. La carta que llega cae en su hueco (desde arriba si se
 * robo, desde abajo si salio de la mano) y el contador cuenta hasta el total nuevo con un pulso, mas marcado al
 * clavar 20 o al pasarse. De quien es el turno se ve por el anillo de acento del panel; quien esta plantado, quien
 * tiene 20 y quien se ha pasado llevan ademas una marca breve escrita junto al contador (no solo un color).
 *
 * <p>Con poco alto (apaisado, la tapa de un plegable) el contador sube a la linea del nombre y el panel queda en
 * dos filas; con sitio, el contador tiene su propia fila y crece.
 */
final class JuegoTablero extends View {

    /** Marcas junto al contador. */
    static final int SIN_MARCA = 0, PLANTADO = 1, VEINTE = 2, PASADO = 3;

    private final JuegoUi ui;
    private final JuegoCristal k;
    private final int jugador;
    private final JuegoCristal.Vidrio vidrio;
    private final Paint lleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final RectF rContador = new RectF();
    private final float sp;

    private JuegoPartida p;
    private String nombre = "";
    private boolean activo, ganador;
    private String marca = "";
    private int marcaTipo = SIN_MARCA;

    // Geometria de la ultima medida, en px
    private boolean compacto;
    private float pad, sep, sw, sh, xHuecos, yHuecos, yCab, hCab, yCont, hCont, altoCifra;

    // Lo que se esta animando: la carta que llega y el contador
    private int llega = -1;
    private float t = 1f;
    private boolean deMano;
    private int desde;               // total antes de la carta que llega
    private int ultimo;              // ultimo total ensenado (para saber desde donde contar)
    private boolean fuerte;          // pulso marcado: 20 justos o pasado
    private ValueAnimator anim;
    private final JuegoCristal.Liquido liquido;
    private boolean moviendo, pedido;
    private int pasos;
    /**
     * El contenido del panel ya pintado (contador, nombre, marcas, fila de cartas y velo), para no repetir ese
     * trabajo en cada paso del liquido: mientras el liquido se mueve, el panel se repinta veinte veces por segundo
     * y lo unico que cambia es el liquido, que va en el fondo. Se rehace cuando cambia algo del panel.
     */
    private Bitmap fijo;
    private Canvas lienzoFijo;
    private boolean fijoAlDia;
    /** Cada cuanto avanza el liquido, en ms: se mueve despacio y veinte pasos por segundo sobran. */
    static final long PASO_MS = 50;

    JuegoTablero(JuegoUi ui, int jugador) {
        super(ui.c);
        this.ui = ui;
        this.k = ui.k;
        this.jugador = jugador;
        sp = ui.c.getResources().getDisplayMetrics().scaledDensity;
        trazo.setStyle(Paint.Style.STROKE);
        vidrio = k.vidrio(ui.px(20), k.panel, true);
        liquido = k.liquido(jugador);
        vidrio.liquido(liquido);
        setBackground(vidrio);
        setFocusable(true);
    }

    /** La partida que pinta y el nombre del jugador de este panel. */
    void partida(JuegoPartida partida, String nombre) {
        p = partida;
        this.nombre = nombre;
        ultimo = p.total(jugador);
        invalidate();
    }

    /** Si tiene el turno, si acaba de ganar la ronda y la marca breve junto al contador (texto y tipo). */
    void estado(boolean activo, boolean ganador, String marca, int marcaTipo) {
        this.activo = activo;
        this.ganador = ganador;
        this.marca = marca == null ? "" : marca;
        this.marcaTipo = this.marca.length() == 0 ? SIN_MARCA : marcaTipo;
        vidrio.capa(activo || ganador ? k.panelVivo : k.panel);
        vidrio.anillo(activo || ganador ? k.acentoTrazo : 0, (ganador ? 3f : 2f) * ui.dp);
        if (anim == null && p != null) ultimo = p.total(jugador);
        invalidate();
    }

    /** La ultima carta de este jugador acaba de llegar a la mesa: cae en su hueco y el contador cuenta hasta el total. */
    void llegada(boolean deLaMano) {
        if (anim != null) anim.cancel();
        if (p == null) return;
        int total = p.total(jugador);
        if (p.enMesa(jugador) == 0 || !JuegoUi.animaciones() || !isAttachedToWindow()) {
            llega = -1;
            t = 1f;
            ultimo = total;
            invalidate();
            return;
        }
        llega = p.enMesa(jugador) - 1;
        deMano = deLaMano;
        desde = ultimo;
        ultimo = total;
        fuerte = total >= JuegoPartida.OBJETIVO;
        t = 0f;
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(fuerte ? 460 : 340);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                t = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (anim == a) {
                    anim = null;
                    llega = -1;
                    t = 1f;
                    invalidate();
                }
            }
        });
        anim = a;
        a.start();
    }

    // ------------------------------------------------------------------ lo que miran la mesa y las pruebas

    /** El total que ensena el contador (acabada la animacion). */
    int total() { return p == null ? 0 : p.total(jugador); }

    /** La marca escrita junto al contador ("" si no hay) y su tipo. */
    String marca() { return marca; }
    int marcaTipo() { return marcaTipo; }
    boolean activo() { return activo; }
    boolean ganador() { return ganador; }

    /**
     * True si el panel se pinta oscurecido: no tiene el turno ni acaba de ganar la ronda. Con el turno de uno, el
     * panel del otro se oscurece; al acabar la ronda, el de quien no la gano.
     */
    boolean oscurecido() { return !activo && !ganador; }

    /** True si este jugador ya no puede hacer nada en la ronda (plantado o pasado): sus cartas tambien se oscurecen. */
    boolean cerrado() {
        if (p == null) return false;
        if (p.plantado(jugador)) return true;                                    // tambien quien clavo 20: el motor lo planta
        boolean decide = p.fase() == JuegoPartida.FASE_DECIDIR && p.turno() == jugador;
        return p.total(jugador) > JuegoPartida.OBJETIVO && !decide;              // pasado sin remedio; "mas de 20" con el turno aun puede salvarse
    }

    // ------------------------------------------------------------------ el liquido del cristal

    /**
     * La mesa esta a la vista ({@code si}) o deja de estarlo: el liquido del panel se mueve solo mientras se ve, y
     * solo si el sistema deja animar y el telefono no esta en ahorro de bateria. Parado se queda como estaba.
     */
    void mover(boolean si) {
        pedido = si;                                     // si aun no esta en la ventana, arranca al unirse a ella
        boolean ahora = si && liquido != null && isAttachedToWindow() && JuegoUi.animaciones() && !enAhorro();
        if (ahora == moviendo) return;
        moviendo = ahora;
        removeCallbacks(gotear);
        if (ahora) {
            pasos = 0;
            liquido.avanzar(SystemClock.uptimeMillis(), 0f);
            postDelayed(gotear, PASO_MS);
        } else {
            if (liquido != null) liquido.parar();
            fijo = null;                                 // el contenido guardado solo hace falta mientras el liquido se mueve
            lienzoFijo = null;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (pedido) mover(true);                         // la mesa se enseno antes de que la ventana uniera sus vistas
    }

    /**
     * Cualquier cambio de lo que pinta el panel pasa por aqui y deja caducado el contenido guardado. El paso del
     * liquido no: ese repinta sin tocarlo (ver {@link #gotear}).
     */
    @Override
    public void invalidate() {
        fijoAlDia = false;
        super.invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        fijo = null;
        lienzoFijo = null;
        fijoAlDia = false;
    }

    /** True mientras el liquido se esta moviendo. */
    boolean moviendo() { return moviendo; }

    /** El liquido de este panel, o null si el tema no lo lleva (alto contraste). */
    JuegoCristal.Liquido liquido() { return liquido; }

    private boolean enAhorro() {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isPowerSaveMode();
    }

    /** Un paso del liquido: mas vivo en el panel con el turno, casi quieto en el de quien ya se planto. */
    private final Runnable gotear = new Runnable() {
        @Override public void run() {
            if (!moviendo) return;
            // Cada dos segundos se vuelve a mirar si el telefono ha entrado en ahorro de bateria o se han quitado las animaciones
            if (++pasos % 40 == 0 && (enAhorro() || !JuegoUi.animaciones())) {
                boolean queria = pedido;
                mover(false);
                pedido = queria;
                return;
            }
            liquido.avanzar(SystemClock.uptimeMillis(), activo ? 1.7f : cerrado() ? 0.35f : 0.8f);
            JuegoTablero.super.invalidate();             // solo se mueve el liquido: el contenido guardado sigue valiendo
            postDelayed(this, PASO_MS);
        }
    };

    /** True mientras una carta esta llegando y el contador cuenta (nunca, con las animaciones del sistema apagadas). */
    boolean animando() { return anim != null; }

    /** Cuantos huecos tiene la fila de cartas. */
    int huecos() { return JuegoPartida.MESA_MAX; }

    /** El rectangulo del hueco i de la fila con la ultima medida, en px de la vista. */
    RectF rectHueco(int i) {
        RectF out = new RectF();
        float x = xHuecos + i * (sw + sep);
        out.set(x, yHuecos, x + sw, yHuecos + sh);
        return out;
    }

    /** El rectangulo donde se dibuja el contador con la ultima medida. */
    RectF rectContador() {
        colocarContador();
        return new RectF(rContador);
    }

    /** Deja en {@code rContador} el sitio del contador para el total actual. Devuelve el ancho de su letra de ayuda. */
    private float colocarContador() {
        float d = ui.dp;
        float w = getWidth() > 0 ? getWidth() : getMeasuredWidth();
        float izq = Math.max(pad, xHuecos) + 2 * d, der = w - Math.max(pad, xHuecos) - 2 * d;
        String total = String.valueOf(p == null ? 0 : p.total(jugador));
        float anchoCifra = k.anchoNumero(total, altoCifra);
        float anchoAyuda = 0f;
        if (ui.ayuda()) {
            texto.setTypeface(ui.medio);
            texto.setTextSize(Math.max(11f * d, altoCifra * 0.36f));
            anchoAyuda = altoCifra * 0.2f + texto.measureText(total);
        }
        float x = compacto ? der - anchoCifra - anchoAyuda : izq;
        float cy = compacto ? yCab + hCab / 2f : yCont + hCont / 2f;
        rContador.set(x, cy - altoCifra / 2f, x + anchoCifra, cy + altoCifra / 2f);
        return anchoAyuda;
    }

    /** True si el contador comparte linea con el nombre (panel bajo). */
    boolean compacto() { return compacto; }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        mover(false);
        super.onDetachedFromWindow();
    }

    // ------------------------------------------------------------------ medida

    private float anchoHueco(float w, float relleno, float hueco) {
        return Math.min((w - 2 * relleno - (JuegoPartida.MESA_MAX - 1) * hueco) / JuegoPartida.MESA_MAX, 76f * ui.dp);
    }

    /** El alto que le gusta con ese ancho: contador con su fila y huecos altos. */
    int altoPreferido(int w) {
        float d = ui.dp;
        return Math.round(24 * d + 22 * d + 54 * d + 16 * d + anchoHueco(w, 12 * d, 4 * d) * 1.42f) + ui.sombraPx;
    }

    /** El alto hasta el que sabe crecer con gusto. */
    int altoMaximo(int w) {
        float d = ui.dp;
        return Math.round(32 * d + 24 * d + 70 * d + 28 * d + anchoHueco(w, 12 * d, 4 * d) * 1.5f) + ui.sombraPx;
    }

    /** El alto minimo en el que aun cabe todo (contador en la linea del nombre). */
    int altoMinimo(int w) {
        float d = ui.dp;
        return Math.round(16 * d + 32 * d + 4 * d + anchoHueco(w, 8 * d, 3 * d) * 1.12f) + ui.sombraPx;
    }

    private void calcular(float w, float alto) {
        float d = ui.dp;
        float h = alto - ui.sombraPx;
        float swA = anchoHueco(w, 12 * d, 4 * d);
        float minimoA = 24 * d + 22 * d + 36 * d + 16 * d + swA * 1.15f;
        compacto = h < minimoA;
        if (!compacto) {
            pad = 12 * d;
            sep = 4 * d;
            sw = swA;
            hCab = 22 * d;
            float libre = h - 2 * pad - hCab;                // contador, huecos y dos respiros
            float g = 8 * d;
            sh = Math.max(sw * 1.15f, Math.min(sw * 1.42f, libre - 2 * g - 54 * d));
            hCont = Math.max(36 * d, Math.min(70 * d, libre - 2 * g - sh));
            float sobra = libre - 2 * g - sh - hCont;
            if (sobra > 0) {
                float mas = Math.min(sobra, sw * 1.5f - sh);
                sh += mas;
                sobra -= mas;
            }
            g += Math.max(0f, sobra) / 3f;
            yCab = pad + Math.max(0f, sobra) / 6f;
            yCont = yCab + hCab + g;
            yHuecos = yCont + hCont + g;
            altoCifra = hCont * 0.62f;
        } else {
            pad = 8 * d;
            sep = 3 * d;
            sw = anchoHueco(w, pad, sep);
            float g = 4 * d;
            sh = Math.max(sw, Math.min(sw * 1.42f, h - 2 * pad - g - 32 * d));
            hCab = Math.max(20 * d, h - 2 * pad - g - sh);
            hCont = hCab;
            yCab = pad;
            yCont = pad;
            yHuecos = yCab + hCab + g;
            altoCifra = Math.min(hCab * 0.72f, 30 * d);
        }
        xHuecos = (w - (JuegoPartida.MESA_MAX * sw + (JuegoPartida.MESA_MAX - 1) * sep)) / 2f;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int modo = MeasureSpec.getMode(hSpec);
        int h = modo == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hSpec)
                : modo == MeasureSpec.AT_MOST ? Math.min(altoPreferido(w), MeasureSpec.getSize(hSpec)) : altoPreferido(w);
        calcular(w, h);
        setMeasuredDimension(w, h);
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas cv) {
        if (p == null || sw <= 0) return;
        // Con el liquido parado, o mientras una carta esta llegando, se pinta directamente
        if (!moviendo || anim != null || getWidth() <= 0 || getHeight() <= 0) {
            contenido(cv);
            return;
        }
        if (fijo == null || fijo.getWidth() != getWidth() || fijo.getHeight() != getHeight()) {
            fijo = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            lienzoFijo = new Canvas(fijo);
            fijoAlDia = false;
        }
        if (!fijoAlDia) {
            fijo.eraseColor(0);
            contenido(lienzoFijo);
            fijoAlDia = true;
        }
        cv.drawBitmap(fijo, 0f, 0f, null);
    }

    /** Cuantas veces se ha pintado el contenido del panel (para las pruebas: los pasos del liquido no lo repintan). */
    int pintadas() { return pintadas; }
    private int pintadas;

    /** Todo lo que el panel pinta encima de su cristal. */
    private void contenido(Canvas cv) {
        pintadas++;
        float d = ui.dp;
        float w = getWidth();
        float izq = Math.max(pad, xHuecos) + 2 * d, der = w - Math.max(pad, xHuecos) - 2 * d;
        int total = p.total(jugador);
        boolean llegando = llega >= 0 && t < 1f;

        // --- El velo de quien no tiene el turno: oscurece el cristal del panel; lo escrito encima se sigue leyendo
        if (oscurecido()) {
            r.set(0f, 0f, w, getHeight() - vidrio.sombraPx());
            k.velar(cv, r, ui.px(20), k.veloPanel);
        }

        // --- Contador: cuenta desde el total anterior y da un pulso
        float e = llegando ? suave(Math.min(1f, t * 1.5f)) : 1f;
        int ensenado = llegando ? Math.round(desde + (total - desde) * e) : total;
        String cifras = String.valueOf(ensenado);
        float pulso = llegando ? 1f + (fuerte ? 0.26f : 0.14f) * (float) Math.sin(Math.PI * t) : 1f;
        // Sobre el panel con velo, las tintas corregidas contra el (las normales solo dan 4,5:1 sin velo)
        boolean velado = oscurecido();
        int tMal = velado ? k.malVelo : k.mal, tAcento = velado ? k.acentoVelo : k.acento, tTinta = velado ? k.tintaVelo : k.tinta;
        int tTenue = velado ? k.tenueVelo : k.tenue, tTrazo = velado ? k.trazoVelo : k.acentoTrazo;
        int colorCifra = total > JuegoPartida.OBJETIVO && !llegando ? tMal
                : total > JuegoPartida.OBJETIVO && e >= 1f ? tMal
                : (p.plantado(jugador) || total == JuegoPartida.OBJETIVO) && !llegando ? tAcento : tTinta;
        float anchoAyuda = colocarContador();
        float anchoCifra = rContador.width();
        float xCont = rContador.left, cyCont = rContador.centerY();

        // --- Cabecera: nombre, marcas de rondas y, en el rival, su mano boca abajo
        float cyCab = yCab + hCab / 2f;
        float fin = compacto ? xCont - 10 * d : der;

        // Alto de la marca en la linea del nombre (panel compacto) y sitio que pide
        float altoPastilla = Math.min(26f * d, hCab);
        float sitioMarca = compacto && marcaTipo != SIN_MARCA ? anchoPastilla(altoPastilla) + 8 * d : 0f;
        float dm = 9f * d, hm = 5f * d;
        float marcasW = JuegoPartida.RONDAS_PARA_GANAR * dm + (JuegoPartida.RONDAS_PARA_GANAR - 1) * hm;
        texto.setTypeface(ui.medio);
        texto.setTextSize(Math.min(15f * sp, hCab * 0.72f));
        float nombreW = texto.measureText(nombre);

        float mw = (compacto ? 11f : 14f) * d, mh = mw / JuegoUi.PROPORCION, mg = 3.5f * d;
        float manoW = JuegoPartida.MANO * mw + (JuegoPartida.MANO - 1) * mg;
        // La mano boca abajo del rival; en un panel compacto solo si deja sitio al nombre entero (lo dice la descripcion)
        boolean conMano = jugador == JuegoPartida.RIVAL
                && (!compacto || fin - izq - marcasW - 10 * d - sitioMarca - manoW - 10 * d >= nombreW);
        if (conMano) {
            for (int i = 0; i < JuegoPartida.MANO; i++) {
                float mx = fin - manoW + i * (mw + mg);
                r.set(mx, cyCab - mh / 2f, mx + mw, cyCab + mh / 2f);
                if (p.usada(jugador, i)) k.hueco(cv, r);
                else k.dorso(cv, r);
            }
            fin -= manoW + 10 * d;
        }

        texto.setTypeface(ui.medio);
        texto.setTextAlign(Paint.Align.LEFT);
        texto.setTextSize(Math.min(15f * sp, hCab * 0.72f));
        texto.setColor(activo || ganador ? k.tinta : tTenue);
        CharSequence n = TextUtils.ellipsize(nombre, texto, Math.max(0f, fin - izq - marcasW - 10 * d - sitioMarca), TextUtils.TruncateAt.END);
        cv.drawText(n, 0, n.length(), izq, lineaBase(cyCab), texto);
        float mx0 = izq + texto.measureText(n, 0, n.length()) + 10 * d;
        for (int i = 0; i < JuegoPartida.RONDAS_PARA_GANAR; i++) {
            float cx = mx0 + dm / 2f + i * (dm + hm);
            if (i < p.rondasGanadas(jugador)) {
                lleno.setColor(tTrazo);
                cv.drawCircle(cx, cyCab, dm / 2f, lleno);
            } else {
                trazo.setColor(tTenue);
                trazo.setStrokeWidth(Math.max(1f, 1.3f * d));
                cv.drawCircle(cx, cyCab, dm / 2f - 0.65f * d, trazo);
            }
        }

        // --- La marca breve: en su fila a la derecha del contador o, en compacto, tras las marcas de rondas
        if (marcaTipo != SIN_MARCA) {
            if (compacto) {
                float px0 = mx0 + marcasW + 8 * d;
                if (px0 + anchoPastilla(altoPastilla) <= fin + 0.5f) pastilla(cv, px0, cyCab, altoPastilla);
            } else {
                float alto = Math.min(30f * d, hCont * 0.6f);
                pastilla(cv, der - anchoPastilla(alto), cyCont, alto);
            }
        }

        // --- El contador
        int guardado = cv.save();
        if (pulso != 1f) cv.scale(pulso, pulso, xCont + anchoCifra / 2f, cyCont);
        k.numero(cv, cifras, xCont, cyCont, altoCifra, colorCifra);
        cv.restoreToCount(guardado);
        if (anchoAyuda > 0f) {
            texto.setTypeface(ui.medio);
            texto.setTextAlign(Paint.Align.LEFT);
            texto.setTextSize(Math.max(11f * d, altoCifra * 0.36f));
            texto.setColor(tTenue);
            cv.drawText(cifras, xCont + anchoCifra + altoCifra * 0.2f, cyCont + altoCifra / 2f, texto);
        }

        // --- La fila de nueve huecos
        int enMesa = p.enMesa(jugador);
        boolean ayuda = ui.ayuda();
        for (int i = 0; i < JuegoPartida.MESA_MAX; i++) {
            float x = xHuecos + i * (sw + sep);
            r.set(x, yHuecos, x + sw, yHuecos + sh);
            if (i < enMesa && !(i == llega && llegando)) cartaMesa(cv, i, ayuda);
            else k.hueco(cv, r);
        }
        if (llegando && llega < enMesa) {
            float x = xHuecos + llega * (sw + sep);
            r.set(x, yHuecos, x + sw, yHuecos + sh);
            float s = suave(t);
            float recorrido = deMano ? sh * 0.9f : -sh * 0.8f;
            float tam = 0.78f + 0.22f * s;
            int capa = cv.saveLayerAlpha(r.left - sw, r.top - sh, r.right + sw, r.bottom + sh, Math.round(255 * Math.min(1f, t * 3f)));
            cv.translate(0, (1f - s) * recorrido);
            cv.scale(tam, tam, r.centerX(), r.centerY());
            cartaMesa(cv, llega, ayuda);
            cv.restoreToCount(capa);
        }
    }

    /** Pinta en {@code r} la carta i de la mesa: neutra si vino del mazo principal, azul si suma y roja si resta. */
    private void cartaMesa(Canvas cv, int i, boolean ayuda) {
        JuegoCarta carta = p.cartaMesa(jugador, i);
        int valor = p.valorMesa(jugador, i);
        // Plantado o pasado: sus cartas ya no cuentan mas, y se oscurecen; el velo va BAJO la cifra, que se tiene que leer
        k.carta(cv, r, JuegoUi.tipoMesa(valor, carta), JuegoUi.signoMesa(valor, carta), String.valueOf(Math.abs(valor)), ayuda, false,
                cerrado() && !ganador ? k.veloCarta : 0);
    }

    private float anchoPastilla(float alto) {
        texto.setTypeface(ui.medio);
        texto.setTextSize(Math.min(13f * sp, alto * 0.56f));
        return texto.measureText(marca) + alto * 0.9f;
    }

    /** La marca en una pastilla: cristal neutro si esta plantado, rellena de acento con 20 y solo un aro de aviso si se paso. */
    private void pastilla(Canvas cv, float x, float cy, float alto) {
        float ancho = anchoPastilla(alto);
        r.set(x, cy - alto / 2f, x + ancho, cy + alto / 2f);
        int encima;
        if (marcaTipo == VEINTE) {
            k.lamina(cv, r, alto / 2f, k.relleno, false);
            encima = k.sobreRelleno;
        } else if (marcaTipo == PASADO) {
            // Sin relleno: el aviso va escrito directamente sobre el panel, dentro de un aro de su color
            int aviso = oscurecido() ? k.malVelo : k.mal;
            k.anillo(cv, r, alto / 2f, aviso, Math.max(1.5f, 1.5f * ui.dp));
            encima = aviso;
        } else {
            k.lamina(cv, r, alto / 2f, k.cartaNeutra, false);
            encima = k.tintaCarta(JuegoCristal.NEUTRA);
        }
        texto.setTextAlign(Paint.Align.CENTER);
        texto.setColor(encima);
        cv.drawText(marca, r.centerX(), lineaBase(cy), texto);
        texto.setTextAlign(Paint.Align.LEFT);
    }

    /** Linea base para que el texto del pincel quede centrado en vertical en cy. */
    private float lineaBase(float cy) {
        Paint.FontMetrics fm = texto.getFontMetrics();
        return cy - (fm.ascent + fm.descent) / 2f;
    }

    /** Frenado suave: rapido al principio y lento al llegar. */
    private static float suave(float x) {
        float inv = 1f - x;
        return 1f - inv * inv * inv;
    }
}
