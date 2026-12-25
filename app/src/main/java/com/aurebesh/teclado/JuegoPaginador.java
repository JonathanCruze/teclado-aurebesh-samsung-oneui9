package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsSeekBar;
import android.widget.HorizontalScrollView;

/**
 * Paginador horizontal de dos paginas de la app: la 1 es la pantalla de siempre (el contenido entero de la ventana,
 * con la lista de ajustes, sus paginas y el panel del teclado de prueba) y la 2 es el juego. No hay ViewPager en el
 * proyecto, asi que es un ViewGroup propio.
 *
 * <p><b>Como se engancha.</b> {@link #instalar} se cuela entre el contenedor de contenido de la ventana
 * ({@code android.R.id.content}) y su padre: el contenedor pasa a ser la pagina 1 tal cual, con todos sus hijos en
 * su sitio, de modo que la actividad no cambia nada de como arma su pantalla. El juego ({@link JuegoPantalla}) se
 * crea la primera vez que hace falta (al empezar a arrastrar, al tocar el marcador o al recuperar el estado), no al
 * arrancar la app.
 *
 * <p><b>El gesto.</b> Arrastrar hacia la izquierda desde la principal lleva al juego y hacia la derecha desde el
 * juego devuelve a la principal; el contenido sigue al dedo y al soltar se asienta con una animacion corta, en la
 * pagina a la que apunta la velocidad o, sin velocidad, en la otra si se paso de un tercio del ancho. Solo se
 * intercepta cuando el gesto es claramente horizontal (mas del doble de horizontal que de vertical), asi que el
 * desplazamiento vertical de la lista no cambia. Desde la principal no se arrastra con una pagina de ajustes
 * abierta, ni si el toque empieza sobre el teclado de prueba (ahi los deslizamientos son del teclado), ni sobre un
 * control horizontal (deslizadores, listas horizontales, un campo con el texto desplazado).
 *
 * <p><b>El marcador.</b> {@link JuegoMarcador} flota arriba a la derecha, sobre las dos paginas; tocarlo cambia de
 * pagina. Se esconde mientras hay una pagina de ajustes abierta (ahi no se puede pasar al juego).
 */
final class JuegoPaginador extends ViewGroup {

    /** Lo que el paginador necesita saber de la actividad que lo aloja. */
    interface Dueno {
        /** True si la pantalla principal esta a la vista sin ninguna pagina de ajustes abierta. */
        boolean enPrincipal();
        /** El panel del teclado de prueba: un toque que empieza sobre el no arrastra la pagina. Puede ser null. */
        View tecladoDePrueba();
        /** Una pagina acaba de quedarse quieta a la vista: {@link #PRINCIPAL} o {@link #JUEGO}. */
        void enPagina(int cual);
    }

    static final int PRINCIPAL = 0, JUEGO = 1;
    /** Clave del estado guardado: en que pagina se estaba. */
    static final String ESTADO_PAGINA = "juego_pagina";
    /** ... y lo que el juego tuviera abierto ({@link JuegoPantalla#guardar}), aunque la pagina a la vista fuera la principal. */
    static final String ESTADO_JUEGO = "juego_estado";
    /** Prefs.ui: el juego ya se visito alguna vez (el marcador deja de llamar la atencion). */
    static final String UI_VISTO = "juego_visto";
    /** Prefs.ui: cuantas veces se ha abierto la app con el aviso del marcador. */
    static final String UI_AVISOS = "juego_avisos";
    /** Aperturas de la app en las que el marcador se anima si el juego sigue sin visitarse. */
    static final int AVISOS_MAX = 5;

    private final Activity actividad;
    private final AppPalette pal;
    private final JuegoUi ui;
    private final Dueno dueno;
    private final View principal;
    private final JuegoMarcador marcador;
    private JuegoPantalla juego;
    private Bundle estadoJuego;          // estado a recuperar cuando se cree el juego

    private int pagina = PRINCIPAL;      // pagina asentada
    private int destino = PRINCIPAL;     // a donde va la animacion en curso (igual a pagina si no hay)
    private float pos;                   // 0 = principal, 1 = juego
    private ValueAnimator asiento;
    private boolean reanudada;           // la actividad esta en primer plano (el juego solo corre entonces)

    private final int holgura;
    private final int velocidadMin;
    private float x0, y0, xBase, posBase;
    private boolean candidato, arrastrando;
    private VelocityTracker velocidad;
    private int bordeArriba, bordeDerecha;

    private final Application.ActivityLifecycleCallbacks vida = new Application.ActivityLifecycleCallbacks() {
        @Override public void onActivityCreated(Activity a, Bundle b) {}
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityResumed(Activity a) {
            if (a != actividad) return;
            reanudada = true;
            marcador.enSegundoPlano(false);
            if (juego != null && pagina == JUEGO) juego.alMostrar();
        }
        @Override public void onActivityPaused(Activity a) {
            if (a != actividad) return;
            reanudada = false;
            marcador.enSegundoPlano(true);          // el aviso del marcador no late sin nadie mirando
            if (juego != null) juego.alOcultar();   // la partida ya esta guardada paso a paso: solo se paran los relojes
        }
        @Override public void onActivityStopped(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        @Override public void onActivityDestroyed(Activity a) {
            if (a != actividad) return;
            a.getApplication().unregisterActivityLifecycleCallbacks(this);
            JuegoSonido.liberar(a);                 // los efectos del juego se sueltan con la actividad
        }
    };

    /**
     * Mete el paginador entre el contenido de la ventana y su padre y devuelve el paginador. Hay que llamarlo cuando
     * la actividad ya ha puesto su vista ({@code setContentView}); {@code estado} es el de {@code onCreate}.
     */
    static JuegoPaginador instalar(Activity a, AppPalette pal, Bundle estado, Dueno dueno) {
        View contenido = a.findViewById(android.R.id.content);
        ViewGroup padre = (ViewGroup) contenido.getParent();
        View foco = contenido.findFocus();
        int indice = padre.indexOfChild(contenido);
        ViewGroup.LayoutParams lp = contenido.getLayoutParams();
        JuegoPaginador pg = new JuegoPaginador(a, pal, dueno, contenido);
        padre.removeView(contenido);
        pg.addView(contenido, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        pg.addView(pg.marcador, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        padre.addView(pg, indice, lp);
        if (foco != null) foco.requestFocus();   // al cambiar de padre se pierde el foco: vuelve a donde estaba
        a.getApplication().registerActivityLifecycleCallbacks(pg.vida);
        pg.arrancar(estado);
        return pg;
    }

    private JuegoPaginador(Activity a, AppPalette pal, Dueno dueno, View principal) {
        super(a);
        this.actividad = a;
        this.pal = pal;
        this.dueno = dueno;
        this.principal = principal;
        ui = new JuegoUi(a, pal);
        ViewConfiguration vc = ViewConfiguration.get(a);
        holgura = vc.getScaledTouchSlop();
        velocidadMin = Math.max(vc.getScaledMinimumFlingVelocity() * 6, ui.px(320));
        setMotionEventSplittingEnabled(false);
        marcador = new JuegoMarcador(ui);
        marcador.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                // A oscuras no se ve: activarlo (con el dedo, una tecla o un interruptor) despierta la mesa, no cambia de pagina
                if (pagina == JUEGO && juego != null && juego.soloDespierta()) return;
                irA(destino == JUEGO ? PRINCIPAL : JUEGO, true);
            }
        });
        // Abrir o cerrar una pagina de ajustes cambia la disposicion: el marcador se esconde o vuelve
        principal.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() { ponerMarcador(); }
        });
    }

    /** Estado inicial: la pagina guardada antes del giro y el aviso del marcador. */
    private void arrancar(Bundle estado) {
        SharedPreferences sp = Prefs.ui(actividad);
        boolean visto = sp.getBoolean(UI_VISTO, false);
        int avisos = sp.getInt(UI_AVISOS, 0);
        boolean animar = !visto && (estado != null ? avisos <= AVISOS_MAX : avisos < AVISOS_MAX);
        if (!visto && estado == null && avisos < AVISOS_MAX) sp.edit().putInt(UI_AVISOS, avisos + 1).apply();
        marcador.avisar(!visto, animar);
        if (estado != null) estadoJuego = estado.getBundle(ESTADO_JUEGO);
        if (estado != null && estado.getInt(ESTADO_PAGINA, PRINCIPAL) == JUEGO) {
            crearJuego();
            pos = 1f;
            asentado(JUEGO);
        }
        ponerMarcador();
    }

    // ------------------------------------------------------------------ lo que usa la actividad

    /** Guarda en que pagina se esta (y lo que el juego tenga abierto) para recuperarlo tras un giro o un cambio de tema. */
    void guardar(Bundle out) {
        out.putInt(ESTADO_PAGINA, destino);
        Bundle suyo = estadoJuego;                       // sin crear aun: lo que ya estaba por recuperar
        if (juego != null) juego.guardar(suyo = new Bundle());
        out.putBundle(ESTADO_JUEGO, suyo);
    }

    /**
     * Atras. En el juego, primero lo que el juego tenga abierto (la eleccion de signo, la tienda, el mazo...) y
     * despues se vuelve a la pagina principal; devuelve true si lo ha gastado. En la principal devuelve false y la
     * actividad sigue con su orden de siempre.
     */
    boolean atras() {
        if (pagina == PRINCIPAL && destino == PRINCIPAL && !arrastrando) return false;
        if (juego != null && pagina == JUEGO && juego.atras()) return true;
        irA(PRINCIPAL, true);
        return true;
    }

    /** Pagina asentada: {@link #PRINCIPAL} o {@link #JUEGO}. */
    int pagina() { return pagina; }

    /** Posicion del contenido, de 0 (principal) a 1 (juego). */
    float posicion() { return pos; }

    JuegoMarcador marcador() { return marcador; }

    /** El juego, o null si aun no se ha creado. */
    JuegoPantalla juego() { return juego; }

    /** Va a esa pagina, con la animacion de asiento o de golpe. */
    void irA(int cual, boolean animar) {
        if (cual == JUEGO) crearJuego();
        arrastrando = false;
        candidato = false;
        asentar(cual, animar);
    }

    // ------------------------------------------------------------------ paginas

    private void crearJuego() {
        if (juego != null) return;
        juego = new JuegoPantalla(actividad, pal, estadoJuego);
        estadoJuego = null;
        juego.alCambiarAspecto = new Runnable() {
            @Override public void run() { aspecto(); }
        };
        juego.alDormirse = new Runnable() {
            @Override public void run() { velarMarcador(); }
        };
        addView(juego, 1, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        if (Build.VERSION.SDK_INT >= 20) juego.requestApplyInsets();
        colocar();
    }

    /**
     * El marcador y las barras del sistema van con la pagina que se ve: con el modo chill, el juego lleva su propia
     * paleta (oscura y calida) sea cual sea el tema de la app, y al volver a la principal vuelven los de la app.
     */
    private void aspecto() {
        // (y con la mesa del Vintage puesta, que trae sus colores, lo mismo)
        JuegoUi suya = pagina == JUEGO && juego != null ? juego.uiDeLaPagina() : ui;
        boolean propia = suya != ui && (juego.chill() || suya != juego.ui);
        marcador.tema(propia ? suya : ui);
        (propia ? suya.pal : pal).applyBarsToWindow(actividad.getWindow());
    }

    /** El marcador se apaga con la mesa del modo chill (y vuelve con ella): a oscuras no queda nada encendido. */
    private void velarMarcador() {
        float f = pagina == JUEGO && juego != null ? juego.sueno() : 0f;
        if (marcador.getAlpha() != 1f - f) marcador.setAlpha(1f - f);
    }

    /** Traslada las dos paginas segun la posicion y pone al dia el marcador. */
    private void colocar() {
        int w = getWidth();
        principal.setTranslationX(-pos * w);
        if (juego != null) {
            juego.setTranslationX((1f - pos) * w);
            juego.setVisibility(pos > 0f ? VISIBLE : INVISIBLE);
        }
        marcador.posicion(pos);
    }

    private void asentar(final int cual, boolean animar) {
        if (asiento != null) asiento.cancel();
        destino = cual;
        ponerMarcador();
        float fin = cual == JUEGO ? 1f : 0f;
        if (!animar || !JuegoUi.animaciones() || getWidth() == 0 || pos == fin) {
            pos = fin;
            colocar();
            asentado(cual);
            return;
        }
        asiento = ValueAnimator.ofFloat(pos, fin);
        asiento.setDuration(Math.round(130 + 170 * Math.abs(fin - pos)));
        asiento.setInterpolator(new DecelerateInterpolator(1.6f));
        asiento.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                pos = (Float) a.getAnimatedValue();
                colocar();
            }
        });
        asiento.addListener(new AnimatorListenerAdapter() {
            private boolean cancelada;
            @Override public void onAnimationCancel(Animator a) { cancelada = true; }
            @Override public void onAnimationEnd(Animator a) {
                if (asiento == a) asiento = null;
                if (!cancelada) asentado(cual);
            }
        });
        asiento.start();
    }

    /** La pagina ha quedado quieta en {@code cual}. */
    private void asentado(int cual) {
        boolean cambia = pagina != cual;
        pagina = cual;
        destino = cual;
        colocar();
        if (cual == JUEGO) {
            if (!Prefs.ui(actividad).getBoolean(UI_VISTO, false)) Prefs.ui(actividad).edit().putBoolean(UI_VISTO, true).apply();
            marcador.avisar(false, false);                     // primera visita hecha: el marcador se queda quieto
            // Si el teclado del sistema estaba en pantalla por un campo de la principal, no se queda sobre el juego
            InputMethodManager imm = (InputMethodManager) actividad.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && getWindowToken() != null) imm.hideSoftInputFromWindow(getWindowToken(), 0);
            principal.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            if (juego != null) {
                juego.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                if (reanudada) juego.alMostrar();
                if (cambia) juego.announceForAccessibility(actividad.getString(R.string.juego_nombre));
            }
        } else {
            principal.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            if (juego != null) {
                juego.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                juego.alOcultar();
            }
            if (cambia) announceForAccessibility(actividad.getString(R.string.app_name));
        }
        aspecto();
        velarMarcador();
        ponerMarcador();
        dueno.enPagina(cual);
    }

    /**
     * True si la hoja de compra de la tienda llega hasta la pastilla del marcador (la tapa de un plegable con la letra
     * grande). El marcador se pinta por encima de todo y caia sobre la hoja: mientras ella esta abierta, se quita.
     */
    private boolean hojaEncima() {
        View hoja = juego == null ? null : juego.hojaDeCompra();
        if (hoja == null || hoja.getWidth() == 0) return false;
        Rect r = new Rect(0, 0, hoja.getWidth(), hoja.getHeight());
        juego.offsetDescendantRectToMyCoords(hoja, r);
        android.graphics.RectF p = marcador.rectPastilla();
        p.offset(marcador.getLeft(), marcador.getTop());
        return p.intersects(r.left, r.top, r.right, r.bottom);
    }

    /** El marcador se ve en el juego y en la principal sin pagina de ajustes abierta; su descripcion dice a donde lleva. */
    private void ponerMarcador() {
        boolean ver = destino == JUEGO || pos > 0f || dueno.enPrincipal();
        if (ver && pagina == JUEGO && pos == 1f && hojaEncima()) ver = false;
        if ((marcador.getVisibility() == VISIBLE) != ver) marcador.setVisibility(ver ? VISIBLE : GONE);
        String d = destino == JUEGO
                ? actividad.getString(R.string.juego_marcador_volver)
                : actividad.getString(R.string.juego_marcador_ir, actividad.getString(R.string.juego_nombre));
        if (!d.contentEquals(marcador.getContentDescription() == null ? "" : marcador.getContentDescription())) marcador.setContentDescription(d);
    }

    // ------------------------------------------------------------------ medida y disposicion

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        // Solo si la ventana se dibujara de borde a borde: el marcador baja lo que mida la barra de estado
        int arriba, derecha;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            arriba = b.top;
            derecha = b.right;
        } else {
            arriba = insets.getSystemWindowInsetTop();
            derecha = insets.getSystemWindowInsetRight();
        }
        if (arriba != bordeArriba || derecha != bordeDerecha) {
            bordeArriba = arriba;
            bordeDerecha = derecha;
            requestLayout();
        }
        return super.onApplyWindowInsets(insets);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        int ws = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), hs = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        principal.measure(ws, hs);
        if (juego != null) juego.measure(ws, hs);
        marcador.subirZona(h < ui.px(480) ? ui.px(10) : 0);                 // su pastilla acaba a 51 dp y la mano empieza a 52
        marcador.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        principal.layout(0, 0, w, h);
        if (juego != null) juego.layout(0, 0, w, h);
        int mw = marcador.getMeasuredWidth(), mh = marcador.getMeasuredHeight();
        int derecha = w - bordeDerecha - ui.px(10);
        int arriba = bordeArriba + ui.px(14) - marcador.zonaSubida();
        marcador.layout(derecha - mw, arriba, derecha, arriba + mh);
        colocar();
    }

    // ------------------------------------------------------------------ gesto

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int accion = e.getActionMasked();
        if (accion == MotionEvent.ACTION_DOWN) {
            empezar(e);
            return asiento != null;              // a mitad del asiento el toque no llega a las paginas
        }
        if (accion == MotionEvent.ACTION_MOVE) {
            seguir(e);
            return decidir(e);
        }
        if (accion == MotionEvent.ACTION_UP || accion == MotionEvent.ACTION_CANCEL) {
            candidato = false;
            soltarRastro();
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return candidato || asiento != null;
            case MotionEvent.ACTION_MOVE:
                seguir(e);
                if (!arrastrando) decidir(e);
                if (arrastrando) {
                    int w = getWidth();
                    if (w > 0) {
                        pos = Math.max(0f, Math.min(1f, posBase - (e.getX() - xBase) / w));
                        colocar();
                        ponerMarcador();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (arrastrando) soltar(e.getActionMasked() == MotionEvent.ACTION_CANCEL);
                candidato = false;
                soltarRastro();
                return true;
            default:
                return true;
        }
    }

    private void empezar(MotionEvent e) {
        x0 = e.getX();
        y0 = e.getY();
        arrastrando = false;
        soltarRastro();
        velocidad = VelocityTracker.obtain();
        velocidad.addMovement(e);
        if (asiento != null) {
            candidato = false;
            return;
        }
        candidato = pagina == PRINCIPAL ? libreEnPrincipal(x0, y0) : libreEnJuego(x0, y0);
    }

    private void seguir(MotionEvent e) {
        if (velocidad != null) velocidad.addMovement(e);
    }

    private void soltarRastro() {
        if (velocidad != null) {
            velocidad.recycle();
            velocidad = null;
        }
    }

    /** Decide si el gesto ya es un arrastre de pagina: claramente horizontal y hacia la otra pagina. */
    private boolean decidir(MotionEvent e) {
        if (arrastrando) return true;
        if (!candidato) return false;
        float dx = e.getX() - x0, dy = e.getY() - y0;
        if (Math.abs(dy) > holgura && Math.abs(dy) * 2f >= Math.abs(dx)) {   // vertical o en diagonal: es de la lista
            candidato = false;
            return false;
        }
        if (Math.abs(dx) <= holgura || Math.abs(dx) <= 2f * Math.abs(dy)) return false;
        if ((pagina == PRINCIPAL) != (dx < 0)) {                             // hacia donde no hay pagina
            candidato = false;
            return false;
        }
        crearJuego();
        arrastrando = true;
        xBase = e.getX();
        posBase = pos;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    private void soltar(boolean cancelado) {
        arrastrando = false;
        float vx = 0f;
        if (velocidad != null && !cancelado) {
            velocidad.computeCurrentVelocity(1000);
            vx = velocidad.getXVelocity();
        }
        int a;
        if (cancelado) a = pagina;
        else if (Math.abs(vx) >= velocidadMin) a = vx < 0 ? JUEGO : PRINCIPAL;
        else if (Math.abs(pos - posBase) > 1f / 3f) a = pagina == PRINCIPAL ? JUEGO : PRINCIPAL;
        else a = pagina;
        asentar(a, true);
    }

    private boolean libreEnPrincipal(float x, float y) {
        if (!dueno.enPrincipal()) return false;
        if (dentro(dueno.tecladoDePrueba(), x, y)) return false;
        return !horizontal(principal, x - principal.getLeft() - principal.getTranslationX(), y - principal.getTop());
    }

    private boolean libreEnJuego(float x, float y) {
        return juego != null && !horizontal(juego, x - juego.getLeft() - juego.getTranslationX(), y - juego.getTop());
    }

    /** True si el punto (en coordenadas del paginador) cae sobre esa vista, visible. */
    private boolean dentro(View v, float x, float y) {
        if (v == null || !v.isShown() || v.getWidth() == 0) return false;
        int[] suya = new int[2], mia = new int[2];
        v.getLocationInWindow(suya);
        getLocationInWindow(mia);
        float vx = x + mia[0] - suya[0], vy = y + mia[1] - suya[1];
        return vx >= 0 && vy >= 0 && vx < v.getWidth() && vy < v.getHeight();
    }

    /** True si bajo el punto (en coordenadas de {@code v}) hay un control que se mueve en horizontal. */
    private static boolean horizontal(View v, float x, float y) {
        if (v.getVisibility() != VISIBLE) return false;
        if (x < 0 || y < 0 || x >= v.getWidth() || y >= v.getHeight()) return false;
        if (v instanceof AbsSeekBar || v instanceof HorizontalScrollView || v.canScrollHorizontally(1) || v.canScrollHorizontally(-1)) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View h = g.getChildAt(i);
                if (horizontal(h, x + g.getScrollX() - h.getLeft() - h.getTranslationX(), y + g.getScrollY() - h.getTop() - h.getTranslationY())) return true;
            }
        }
        return false;
    }
}
