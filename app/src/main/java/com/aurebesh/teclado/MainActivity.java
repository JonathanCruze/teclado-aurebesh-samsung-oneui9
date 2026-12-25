package com.aurebesh.teclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Pantalla de la app, al estilo Ajustes de One UI 9, pensada para llegar en un paso a UNA cosa concreta y no perderse.
 * <p>
 * La principal, con el teclado ya elegido, va de arriba abajo: el nombre, el estado en una linea ("Teclado activado ·
 * Cambiar de teclado"), el buscador, los accesos rapidos a lo que mas se cambia (una REJILLA fija, nunca una tira que
 * se deslice de lado) y la lista de paginas, cada fila con icono, titulo y un resumen con el estado actual. Sin el
 * teclado elegido manda la puesta en marcha (los tres pasos, "Pruebalo", "¿Sabes leer Aurebesh?" y "¿Es seguro?"), que
 * desaparece en cuanto deja de hacer falta. Al desplazar, una barra fina conserva el nombre y una lupa.
 * <p>
 * El buscador ({@link SettingsSearch}) es la entrada principal: compara palabra por palabra, sin tildes ni mayusculas,
 * con singular y plural igualados y una errata de margen, contra el titulo, las palabras clave (strings_nav_kw.xml, en
 * los tres idiomas a la vez; las del idioma de la app pesan mas) y la explicacion de cada ajuste, de cada pagina y de
 * cada texto de Ayuda. Los verbos de las frases corrientes ("desactivar corrector") no se le exigen al ajuste. Cada
 * resultado dice donde esta ("Tema y colores › Estela al deslizar") y como esta ahora; al tocarlo se abre su pagina,
 * se baja hasta el control y se resalta un momento. Sin resultados ofrece palabras para probar y las paginas como
 * botones.
 * <p>
 * Cada pagina se abre dentro de esta misma Activity y se construye al abrirla (o cuando el buscador necesita sus filas).
 * Arriba, siempre a la vista: flecha atras, titulo, lupa y, si la pagina no cabe entera, el indice de sus secciones.
 * Los enlaces entre paginas apilan la de origen: Atras vuelve a ella y al mismo punto. La lupa de una pagina lleva al
 * buscador de la principal y la deja apuntada: Atras, sin busqueda a la vista, vuelve a ella. La pagina abierta, la
 * fila que estaba arriba, la pila, lo desplegado en Ayuda y la busqueda sobreviven al giro y al cambio de tema.
 * <p>
 * Anclado abajo, sobre la barra de navegacion del sistema y presente en la principal y en todas las paginas, va el
 * panel de prueba: una barra fina que, al tocarla, despliega la copia funcional del teclado con un campo de una linea
 * donde se ve lo que se escribe (en Aurebesh si "Todo en Aurebesh" esta activo). Viene recogido (abierto tapaba media
 * pantalla); su estado se recuerda en Prefs.ui y el contenido lleva relleno inferior igual a su alto para que nada
 * quede tapado. Mientras un campo del sistema tiene el foco la copia se retira sola, y mientras se teclea una busqueda
 * el panel entero se quita.
 * <p>
 * En pantallas anchas (plegable desplegado) el contenido usa casi todo el ancho en dos columnas: la lista de paginas
 * y, dentro de cada pagina, sus grupos.
 * <p>
 * Toda la app se viste con el tema efectivo del teclado ({@link AppPalette} deriva de {@link Prefs#theme} fondo,
 * tarjetas, textos, acento, separadores y barras del sistema), no con una paleta fija clara u oscura. Cuando cambia el
 * tema guardado (desde aqui, desde el IME) o el modo oscuro con un automatico, la pantalla se rehace con
 * {@code recreate()}; al volver a la app tambien se comprueba (onResume) y nunca se rehace si el tema efectivo no cambio.
 */
public final class MainActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private float dp;
    private AppPalette pal;                              // paleta derivada del tema efectivo del teclado
    private int surface, card, ink, secondary, divider;   // atajos a la paleta: fondo, tarjeta, texto principal y secundario, separador
    private boolean recreating;                          // ya se pidio recreate() (tema, idioma, importar): no repetirlo
    private Typeface medium;
    private boolean wide;                                // pantalla interior de un plegable o tableta (>= 600 dp)
    private int screenWidthDp;
    private int contentWidth;                            // ancho util de la columna en px (reparto de las muestras de tema)

    private TextView topStatus;                          // bajo "Teclado activado": el aviso de la pantalla externa del Flip (solo ahi)
    private View setupSteps;                             // dentro de la tarjeta de arriba: los tres pasos de la puesta en marcha
    private final TextView[] stepMark = new TextView[3]; // circulo con el numero del paso (o la marca de hecho)
    private final TextView[] stepTitle = new TextView[3];
    private final View[] stepDetail = new View[3];       // explicacion y boton del paso (solo el paso en curso)
    private Boolean homeArranged;                        // orden con el que esta colocada la principal: teclado elegido o no (null = sin colocar)
    private TextView levelSub, hintSub;                  // frase de la opcion elegida en "¿Sabes leer Aurebesh?" y en "Letra normal en cada tecla"
    private View hintResetRow;                           // "Volver a mostrar todas las letras" y el contador (solo en Aprendiendo)
    private TextView hintLearned;                        // "Letras que ya lees sin ayuda: N"

    /** Las dos pantallas: la principal (lista) y la pagina abierta, dentro del contenedor de contenido de la ventana. */
    private FrameLayout rootFrame;
    private JuegoPaginador paginador;                    // dos paginas: esta pantalla y, deslizando a la izquierda, el juego
    private ScrollView scroll;                           // pantalla principal
    private LinearLayout homeColumn;                     // columna de la principal (su relleno inferior deja sitio al panel)
    private View homeBar;                                // barra fina con el titulo, aparece al desplazar la principal
    private View bigHeader;                              // titulo grande de la principal (se funde al desplazar)
    private LinearLayout pageView;                       // barra superior + pageScroll
    private ScrollView pageScroll;
    private LinearLayout pageContent;                    // columna donde se coloca la tarjeta de la pagina abierta
    private TextView pageTitle;
    private View topCard, tryCard, listCard, footCard, compatCard;   // tarjetas de la principal (se ocultan al buscar)
    private View levelCard, safeCard, langCard;          // "¿Sabes leer Aurebesh?", "¿Es seguro?" e idioma: solo durante la puesta en marcha
    private View compactHeader;                          // con el teclado ya elegido: el nombre en una linea, sin lema
    private View statusRow;                              // con el teclado ya elegido: "Teclado activado · Cambiar de teclado" en una linea
    private View quickCard;                              // "Accesos rapidos": rejilla de lo que mas se cambia
    private final java.util.List<View> quickTiles = new java.util.ArrayList<>();
    private LinearLayout pageIndex;                      // indice de secciones de la pagina abierta (bajo su barra)
    private View pageBarLine;                            // linea fina bajo la barra cuando la pagina esta desplazada
    private View pageSearch;                             // lupa de la barra de pagina
    private int pinnedSection = -1;                      // seccion recien tocada en el indice (manda mientras dura el desplazamiento)
    private long pinnedAt;
    private boolean twoColumns;                          // pantalla ancha (plegable desplegado): contenido en dos columnas
    private int columnWidth;                             // ancho en px de la columna de contenido en pantallas anchas
    private View lastHighlighted;                        // ultima fila resaltada al llegar desde el buscador o un acceso (pruebas)
    private String currentGroup;                         // rotulo del grupo en construccion (para la ruta de los resultados)
    private LinearLayout tricksBox;                      // los trucos de Ayuda, plegados tras una fila
    private TextView tricksToggle;
    private View searchBox;                              // caja del buscador (se recoloca con el resto de la principal)
    private LinearLayout searchResults;                  // tarjeta con los resultados del buscador
    private View searchEmpty;                            // tarjeta "Ningun ajuste coincide"

    /** Panel de vista previa anclado abajo: asa (campo o rotulo + chevron) y la copia del teclado. */
    private LinearLayout previewPanel;
    private View panelField;                             // caja del campo de una linea (solo desplegado)
    private View panelLabel;                             // rotulo "Vista previa" con su pista (solo plegado)
    private ImageView panelChevron;
    private View panelClear;                             // aspa que borra lo escrito en el campo
    private View panelHandle;
    private int panelInsetBottom;                        // alto de la barra de navegacion del sistema bajo el panel
    private boolean panelOpen = true;                    // estado elegido por el usuario (Prefs.ui)
    private boolean systemFieldFocused;                  // un campo del sistema tiene el foco: la copia se retira
    private int panelHeight;                             // ultimo alto del panel, aplicado como relleno inferior
    private int basePadBottom;                           // relleno inferior propio de las columnas (sin el panel)
    private static final String UI_PANEL_OPEN = "preview_open";

    /**
     * Categoria de la lista principal: su fila (icono, titulo, resumen) y su pagina, que se construye la primera
     * vez que se abre (o cuando el buscador necesita sus filas).
     */
    private static final class Page {
        final String key;
        final int titleRes;
        final int icon;                                  // icono de UiIcons
        LinearLayout body;                               // columna con las tarjetas de la pagina; null hasta construirse
        View row;                                        // fila de la lista principal
        TextView summary;                                // resumen de una linea bajo el titulo de la fila
        boolean split;                                   // en pantalla ancha, sus grupos van en dos columnas
        final java.util.List<View> sections = new java.util.ArrayList<>();        // primer elemento de cada grupo con rotulo
        final java.util.List<String> sectionNames = new java.util.ArrayList<>();  // su nombre corto en el indice
        Page(String key, int titleRes, int icon) { this.key = key; this.titleRes = titleRes; this.icon = icon; }
    }
    private final java.util.LinkedHashMap<String, Page> pages = new java.util.LinkedHashMap<>();
    private Page openPage;                               // pagina abierta, o null en la lista
    private Page building;                               // pagina en construccion: register apunta sus filas
    private int pendingHomeScroll = -1, pendingPageScroll = -1;   // desplazamientos a restaurar tras el giro
    private String pendingPageRow;                       // fila que estaba arriba antes del giro (manda sobre los pixeles)
    private int pendingPageRowOffset;
    /** Por donde se vino: paginas desde las que se abrio otra con un enlace (pagina y desplazamiento); Atras las recorre. */
    private final java.util.ArrayList<Object[]> backStack = new java.util.ArrayList<>();

    /** Donde se estaba al tocar la lupa de una pagina: la pagina, su desplazamiento y su pila de vuelta. */
    private static final class Origin {
        final Page page;
        final int scrollY;
        final java.util.ArrayList<Object[]> stack;
        Origin(Page page, int scrollY, java.util.List<Object[]> stack) {
            this.page = page; this.scrollY = scrollY; this.stack = new java.util.ArrayList<>(stack);
        }
    }
    private Origin searchOrigin;                         // Atras en la principal, sin busqueda a la vista, vuelve a ella
    /** Lo que estaba desplegado antes de rehacer la pantalla y aun hay que reponer: preguntas ("pagina fila") y los trucos. */
    private final java.util.Set<String> pendingOpen = new java.util.HashSet<>();
    private boolean pendingTricks;

    /** Cualquier cambio de preferencia (desde aqui, desde la copia del teclado o desde el IME) pone al dia la pantalla. */
    private final SharedPreferences.OnSharedPreferenceChangeListener summaryListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                    if (key == null) return;
                    refreshControls();
                    if (Prefs.THEME.equals(key)) checkTheme();   // otro tema efectivo: la app entera se repinta
                    if (Prefs.STRIP.equals(key) || Prefs.DIGRAPHS.equals(key) || Prefs.DIGRAPHS_ES.equals(key)) applyPreviewPrefs();   // el campo del panel pasa a Aurebesh (o vuelve)
                    if (Prefs.LEARNED.equals(key) || Prefs.CUSTOM_SOUND.equals(key) || Prefs.SHORTCUTS.equals(key)
                            || Prefs.EMOJI_RECENT.equals(key) || AiModels.MODEL.equals(key)) refreshDataCard();
                }
            };
    private EditText input;
    private AurebeshTextView translation;
    private AurebeshKeyboardView preview;
    private View aiCard;
    private final java.util.List<View> themeItems = new java.util.ArrayList<>();
    private final java.util.List<String> themeIds = new java.util.ArrayList<>();   // paralelo a themeItems
    private final java.util.List<String> themeNames = new java.util.ArrayList<>(); // paralelo a themeItems: nombre visible
    private final java.util.List<View> autoCards = new java.util.ArrayList<>();    // tarjetas Republica, Imperio y Templos (dentro de themeItems)
    private final java.util.List<ChipGroup> chipGroups = new java.util.ArrayList<>();
    private final java.util.List<View> saberChips = new java.util.ArrayList<>();   // paralelo a Prefs.SABERS
    private View splitWidthRow;                          // "Ancho de las mitades": solo con pantalla ancha o dividido en Siempre
    private Slider heightSlider, volumeSlider;
    private int liveHeightPct;                           // alto que se esta arrastrando en el deslizador (0 = el guardado)
    private TextView learnedTitle, shortcutsTitle;       // "Diccionario personal · N" y "Atajos de texto · N"
    private TextView soundCurrent;                       // "Actual: nombre" del sonido personalizado

    /**
     * Fila registrada para el buscador, los accesos rapidos y los enlaces: su vista, la pagina y el grupo donde vive, su
     * titulo visible, su explicacion y las palabras clave por las que se encuentra (en los tres idiomas).
     */
    static final class Row {
        final View view;
        final Page page;
        final String id, label, group, text;
        int kind = SettingsSearch.KIND_SETTING;
        String keywords = "";                            // en el idioma de la app
        String otherKeywords = "";                       // en los otros dos idiomas: encuentran, pero pesan menos
        Object state;                                    // clave del interruptor, ChipGroup o Slider: de ahi sale el valor actual del resultado
        View alt;                                        // adonde llevar si la vista esta oculta (p. ej. el bloque del servidor)
        View folded;                                     // lo que la fila despliega (la respuesta de una pregunta): a la vista = desplegada
        Runnable reveal;                                 // despliega lo que haga falta antes de bajar hasta la fila
        Runnable action;                                 // resultado que actua en vez de abrir una pagina (cambiar de teclado)
        Row(View view, Page page, String id, String label, String group, String text) {
            this.view = view; this.page = page; this.id = id; this.label = label; this.group = group; this.text = text;
        }
    }
    private final java.util.List<Row> rows = new java.util.ArrayList<>();
    private java.util.List<SettingsSearch.Entry> searchIndex;   // se rehace cuando se registra una fila
    private android.content.Context[] langContexts;             // contextos en es, en y de para leer las palabras clave
    private EditText searchField;
    private View searchClear;
    private TextView searchNone;                         // "Ningun ajuste coincide"
    private String query = "";

    /** Tarjeta "Datos en este telefono": una linea por dato, con su boton; los tamanos se calculan en un hilo corto. */
    private TextView dataClip, dataDict, dataModels, dataSound;
    private View dataClipButton, dataSoundButton;
    private boolean exportIncludeKey;                    // casilla del dialogo de exportar ajustes

    private static final int PICK_SOUND = 41;
    private static final int EXPORT_WORDS = 45;
    private static final int IMPORT_WORDS = 46;
    private static final int EXPORT_SETTINGS = 47;
    private static final int IMPORT_SETTINGS = 48;
    private static final long MAX_SOUND_BYTES = 2L * 1024 * 1024;
    private static final long MAX_IMPORT_BYTES = 4L * 1024 * 1024;
    private static final String EXPORT_APP = "aurebesh";   // marca del JSON de ajustes
    // 2 desde la 2.9: las aprendidas ya van sin lo que esa version trae de fabrica. 3 desde la 2.9.2: la direccion del
    // servidor sin esquema ya no significa siempre http
    private static final int EXPORT_FORMAT = 3;
    private static final String STATE_PAGE = "page";
    private static final String STATE_HOME_SCROLL = "home_scroll";
    private static final String STATE_PAGE_SCROLL = "page_scroll";
    private static final String STATE_TRY_TEXT = "try_text";
    private static final String STATE_QUERY = "query";
    private static final String STATE_PAGE_ROW = "page_row";
    private static final String STATE_PAGE_ROW_OFFSET = "page_row_offset";
    private static final String STATE_STACK = "page_stack";
    private static final String STATE_SEARCH_FROM = "search_from";
    private static final String STATE_OPEN_ROWS = "open_rows";
    private static final String STATE_TRICKS = "tricks_open";

    /** Claves de las paginas (categorias), en el orden de la lista. */
    static final String PAGE_LEARN = "learn", PAGE_KEYS = "keys", PAGE_STYLE = "style", PAGE_SIZE = "size", PAGE_SMART = "smart",
            PAGE_TOUCH = "touch", PAGE_CLIPBOARD = "clipboard", PAGE_AI = "ai", PAGE_PRIVACY = "privacy", PAGE_HELP = "help";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocale.wrap(base));   // idioma de la app elegido en ajustes
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Cursor, asas de seleccion y resaltado salen del colorAccent del tema de la ventana, no de la paleta: con
        // tarjetas claras tinta oscura y con tarjetas oscuras tinta clara, antes de que Material cree nada
        setTheme(AppPalette.of(this).lightCards() ? R.style.AppTheme_Claro : R.style.AppTheme_Oscuro);
        super.onCreate(savedInstanceState);
        Prefs.migrate(this);                 // datos de versiones anteriores (una sola vez; tambien al arrancar el teclado)
        dp = getResources().getDisplayMetrics().density;
        pal = AppPalette.of(this);                       // los colores de la app salen del tema efectivo del teclado
        surface = pal.bg;
        card = pal.card;
        ink = pal.text;
        secondary = pal.secondary;
        divider = pal.divider;
        pal.applyToWindow(getWindow());                  // fondo y barras de estado y navegacion del color del tema
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        wide = DeviceInfo.wideScreen(this);
        screenWidthDp = getResources().getConfiguration().screenWidthDp;
        // Plegable desplegado o tableta: el contenido usa casi todo el ancho, en dos columnas (antes, una sola columna
        // estirada y centrada). contentWidth es el ancho util dentro de una tarjeta
        twoColumns = screenWidthDp >= 700;
        columnWidth = twoColumns ? Math.min(px(960), px(screenWidthDp) - px(48)) : px(screenWidthDp);
        contentWidth = (twoColumns ? (columnWidth - px(32) - px(16)) / 2 : px(screenWidthDp) - px(32)) - px(8);
        cleanSectionState();
        declarePages();

        // El teclado de prueba viene recogido: abierto tapaba media pantalla y no dejaba ver ni una fila de ajustes.
        // Quien lo abre lo conserva abierto (Prefs.ui)
        panelOpen = Prefs.ui(this).getBoolean(UI_PANEL_OPEN, false);
        basePadBottom = px(24);

        // Pantalla principal
        LinearLayout root = column();
        root.setPadding(px(16), px(16), px(16), basePadBottom);
        homeColumn = root;
        scroll = scroller(root);
        // Orden de quien acaba de instalarla; con el teclado ya elegido, updateSetup sube la lista (arrangeHome)
        buildHeader(root);
        topCard = buildSetup(root);
        tryCard = buildTryCard(root);
        levelCard = buildLevel(root);
        safeCard = buildSafe(root);
        buildSearch(root);
        quickCard = buildQuick(root);
        listCard = buildCategoryList(root);
        langCard = buildLanguage(root);
        compatCard = buildCompat(root);
        footCard = buildFooter(root);
        homeArranged = Boolean.FALSE;

        // Pagina abierta: barra superior (atras + titulo) y su propia columna desplazable
        buildPageView();

        // Las dos pantallas cuelgan del contenedor de contenido de la ventana: la principal (ScrollView) como primer
        // hijo, la pagina encima (oculta hasta que se abre una), la barra fina del titulo y, por ultimo, el panel de
        // vista previa anclado abajo
        setContentView(scroll);
        rootFrame = (FrameLayout) findViewById(android.R.id.content);
        // Con el tema de la app la ventana no se dibuja de borde a borde y esto vale 0; si algun sistema la dibujara
        // asi, el contenido baja el alto de la barra de estado (el panel de abajo ya respeta la de navegacion)
        rootFrame.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = Build.VERSION.SDK_INT >= 30
                        ? insets.getInsets(WindowInsets.Type.statusBars()).top : insets.getSystemWindowInsetTop();
                if (v.getPaddingTop() != top) v.setPadding(0, Math.max(0, top), 0, 0);
                return insets;
            }
        });
        pageView.setVisibility(View.GONE);
        rootFrame.addView(pageView, new FrameLayout.LayoutParams(MATCH, MATCH));
        buildHomeBar();
        buildPreviewPanel();
        if (savedInstanceState != null && savedInstanceState.getString(STATE_TRY_TEXT) != null) {
            input.setText(savedInstanceState.getString(STATE_TRY_TEXT));
            input.setSelection(input.length());
        }
        String savedQuery = savedInstanceState == null ? null : savedInstanceState.getString(STATE_QUERY);
        if (savedQuery != null && !savedQuery.isEmpty()) {
            searchField.setText(savedQuery);             // la busqueda sobrevive al giro y al cambio de tema
            searchField.setSelection(searchField.length());
        }

        refreshControls();
        Prefs.get(this).registerOnSharedPreferenceChangeListener(summaryListener);

        // Pagina a abrir: la guardada antes del giro, o la que pide el engrane del teclado ("ai")
        String want = savedInstanceState != null ? savedInstanceState.getString(STATE_PAGE) : null;
        if (want == null && savedInstanceState == null) want = pageKeyFor(getIntent().getStringExtra("section"));   // solo la primera vez
        java.util.ArrayList<Object[]> savedStack = new java.util.ArrayList<>();
        Origin savedOrigin = null;
        if (savedInstanceState != null) {
            pendingHomeScroll = savedInstanceState.getInt(STATE_HOME_SCROLL, -1);
            pendingPageScroll = savedInstanceState.getInt(STATE_PAGE_SCROLL, -1);
            pendingPageRow = savedInstanceState.getString(STATE_PAGE_ROW);
            pendingPageRowOffset = savedInstanceState.getInt(STATE_PAGE_ROW_OFFSET, 0);
            String[] stack = savedInstanceState.getStringArray(STATE_STACK);   // "clave desplazamiento" por pagina
            if (stack != null) {
                for (String e : stack) {
                    Object[] at = pageAt(e);
                    if (at != null) savedStack.add(at);
                }
            }
            String[] open = savedInstanceState.getStringArray(STATE_OPEN_ROWS);
            if (open != null) pendingOpen.addAll(java.util.Arrays.asList(open));   // buildPage las despliega al construir su pagina
            pendingTricks = savedInstanceState.getBoolean(STATE_TRICKS, false);
            Object[] from = pageAt(savedInstanceState.getString(STATE_SEARCH_FROM));
            if (from != null) savedOrigin = new Origin((Page) from[0], (Integer) from[1], savedStack);
        }
        Page p = want == null ? null : pages.get(want);
        if (p != null) {
            openPage(p, false);
            backStack.addAll(savedStack);                // openPage la vacia: se repone despues (antes se perdia al girar)
            restorePagePosition(p);
        } else {
            searchOrigin = savedOrigin;                  // se giro en la principal tras tocar la lupa de una pagina
        }
        // Lo guardado solo vale para la pagina recien repuesta: nunca para la siguiente que se abra (engrane del teclado)
        pendingPageRow = null;
        pendingPageScroll = -1;
        if (pendingHomeScroll > 0) {
            scroll.post(new Runnable() {
                @Override public void run() { scroll.scrollTo(0, pendingHomeScroll); pendingHomeScroll = -1; }
            });
        }
        // El contenido de la ventana pasa a ser la pagina 1 de un paginador; la 2 (el juego) se crea al ir a ella.
        // Con una pagina de ajustes abierta o una busqueda a la vista no se pasa de pagina ni se ve el marcador
        paginador = JuegoPaginador.instalar(this, pal, savedInstanceState, new JuegoPaginador.Dueno() {
            @Override public boolean enPrincipal() { return openPage == null && query.isEmpty(); }
            @Override public View tecladoDePrueba() { return previewPanel; }
            @Override public void enPagina(int cual) { checkWidth(); }
        });
    }

    /** Pagina y desplazamiento guardados como "clave desplazamiento" (pila de vuelta, origen de la lupa), o null. */
    private Object[] pageAt(String saved) {
        int cut = saved == null ? -1 : saved.lastIndexOf(' ');
        Page from = cut > 0 ? pages.get(saved.substring(0, cut)) : null;
        if (from == null) return null;
        int y = 0;
        try { y = Integer.parseInt(saved.substring(cut + 1)); } catch (NumberFormatException ignored) { }
        return new Object[]{from, y};
    }

    private static String[] stackState(java.util.List<Object[]> stack) {
        String[] out = new String[stack.size()];
        for (int i = 0; i < out.length; i++) out[i] = ((Page) stack.get(i)[0]).key + " " + stack.get(i)[1];
        return out;
    }

    /** Clave de pagina para el extra "section" del intent (el engrane del teclado manda "ai"; se aceptan las secciones antiguas). */
    static String pageKeyFor(String section) {
        if (section == null) return null;
        switch (section) {
            case "design": return PAGE_STYLE;
            case "fold": return PAGE_SIZE;
            case "more": return PAGE_PRIVACY;
            case PAGE_LEARN: case PAGE_KEYS: case PAGE_STYLE: case PAGE_SIZE: case PAGE_SMART: case PAGE_TOUCH:
            case PAGE_CLIPBOARD: case PAGE_AI: case PAGE_PRIVACY: case PAGE_HELP:
                return section;
            default: return null;
        }
    }

    /**
     * El engrane del teclado pide una seccion ("ai") con la app ya abierta: con launchMode singleTop llega aqui en vez
     * de apilar una segunda pantalla igual, y se abre esa pagina sobre la que ya esta.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String key = intent == null ? null : pageKeyFor(intent.getStringExtra("section"));
        Page p = key == null ? null : pages.get(key);
        if (p == null) return;
        if (paginador != null && paginador.pagina() != JuegoPaginador.PRINCIPAL) paginador.irA(JuegoPaginador.PRINCIPAL, false);
        if (searchField != null && searchField.length() > 0) searchField.setText("");
        openPage(p, false);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (openPage != null) out.putString(STATE_PAGE, openPage.key);
        if (scroll != null) out.putInt(STATE_HOME_SCROLL, scroll.getScrollY());
        if (openPage != null) {
            // Solo con una pagina abierta: el desplazamiento de una ya cerrada no debe quedar pendiente para otra
            out.putInt(STATE_PAGE_SCROLL, pageScroll.getScrollY());
            // La fila que queda arriba: tras girar o cambiar de tema el alto de las filas cambia y los pixeles ya no valen
            Row top = topRow();
            if (top != null) {
                out.putString(STATE_PAGE_ROW, top.id);
                out.putInt(STATE_PAGE_ROW_OFFSET, pageScroll.getScrollY() - offsetInPage(top.view));
            }
            out.putStringArray(STATE_STACK, stackState(backStack));
        } else if (searchOrigin != null) {
            // En la principal tras la lupa de una pagina: Atras debe seguir volviendo a ella despues del giro
            out.putString(STATE_SEARCH_FROM, searchOrigin.page.key + " " + searchOrigin.scrollY);
            out.putStringArray(STATE_STACK, stackState(searchOrigin.stack));
        }
        // Lo desplegado (respuestas de Ayuda, trucos): lo que se estaba leyendo no se pliega al girar o plegar el telefono
        java.util.ArrayList<String> open = new java.util.ArrayList<>(pendingOpen);
        for (Row r : rows) {
            if (r.folded != null && r.page != null && r.folded.getVisibility() == View.VISIBLE) open.add(r.page.key + " " + r.id);
        }
        if (!open.isEmpty()) out.putStringArray(STATE_OPEN_ROWS, open.toArray(new String[0]));
        if (pendingTricks || (tricksBox != null && tricksBox.getVisibility() == View.VISIBLE)) out.putBoolean(STATE_TRICKS, true);
        if (input != null) out.putString(STATE_TRY_TEXT, input.getText().toString());
        if (searchField != null) out.putString(STATE_QUERY, searchField.getText().toString());
        if (paginador != null) paginador.guardar(out);   // en que pagina se esta (y lo que el juego tenga abierto)
    }

    /**
     * Atras, como en cualquier app: primero se recoge el teclado que haya en pantalla (el modo de ajuste con tiradores
     * y despues la copia del teclado del panel inferior; el del sistema lo cierra Android por su cuenta antes de llegar
     * aqui), luego se vuelve de la pagina abierta a la anterior o a la principal (closePage), despues se borra la
     * busqueda si hay una a la vista, despues se vuelve a la pagina desde la que se toco la lupa (si se llego asi a la
     * principal) y, por ultimo, se sale.
     */
    @Override
    public void onBackPressed() {
        if (paginador != null && paginador.atras()) return;   // en el juego: lo que tenga abierto y, despues, a esta pantalla
        if (preview != null && preview.isResizeMode()) {
            preview.setResizeMode(false);
            // Si la copia no estaba a la vista (panel plegado con el modo de ajuste abierto, o retirada por un campo
            // del sistema), este Atras no ha hecho nada que se vea: sigue su camino
            if (previewPanel != null && isPanelOpen()) return;
        }
        if (previewPanel != null && isPanelOpen()) { setPanelOpen(false); return; }
        if (openPage != null) { closePage(true); return; }
        // Con una busqueda a la vista, Atras la borra y vuelve la principal (antes salia de la app con la busqueda puesta)
        if (searchField != null && searchField.length() > 0) { searchField.setText(""); return; }
        if (backToSearchOrigin()) return;                     // la lupa de una pagina no la pierde: Atras vuelve a ella
        super.onBackPressed();
    }

    /** Atras en la principal tras la lupa de una pagina: reabre esa pagina donde estaba, con su pila de vuelta. */
    private boolean backToSearchOrigin() {
        Origin from = searchOrigin;
        if (from == null) return false;
        searchOrigin = null;
        leaveSearchField();
        backStack.clear();
        backStack.addAll(from.stack);
        showPage(from.page, false, from.scrollY);
        return true;
    }

    @Override
    protected void onDestroy() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(summaryListener);
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] perms, int[] results) {
        super.onRequestPermissionsResult(requestCode, perms, results);
        ScreenshotSettingsRow.onPermissionResult(this, requestCode, perms, results);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateSetup();
        ScreenshotSettingsRow.refresh(this);
        refreshLanguages();  // se vuelve de los ajustes del telefono con otros idiomas encendidos
        refreshDataCard();   // el teclado pudo copiar, aprender o fijar algo mientras tanto
        checkTheme();        // el tema pudo cambiar mientras la app no estaba delante
    }

    /**
     * Si el tema efectivo (Prefs.theme, con los automaticos resueltos) ya no es el de la paleta pintada, la pantalla se
     * rehace: onSaveInstanceState conserva pagina abierta, desplazamientos, texto del panel y busqueda, y el plegado
     * del panel vive en Prefs.ui. Con el mismo tema no se hace nada, para no parpadear.
     */
    private void checkTheme() {
        if (pal == null || Themes.byId(Prefs.theme(this)).id.equals(pal.themeId)) return;   // ids normalizados: nunca un bucle
        requestRecreate();
    }

    /** La ventana puede cambiar de ancho sin que Android rehaga la actividad: al desplegar o al mover el divisor de la pantalla partida. */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        checkWidth();
    }

    /**
     * Las columnas y el reparto de los ajustes se calculan para un ancho: con otro, la pantalla se rehace. Con el juego
     * delante no, que se arregla solo y se le cortaria la partida: se rehace al volver a los ajustes. Y con un dialogo abierto
     * (la ventana de los ajustes no tiene el foco) tampoco: se perderia con lo que se llevara escrito en el; al cerrarlo.
     */
    private void checkWidth() {
        if (sinFoco || paginador == null || paginador.pagina() != JuegoPaginador.PRINCIPAL) return;
        if (getResources().getConfiguration().screenWidthDp != screenWidthDp) requestRecreate();
    }

    /**
     * True en la pantalla externa de un Galaxy Z Flip cerrado: ventana casi cuadrada (alto entre 0,85 y 1,3 veces el
     * ancho) y estrecha (menos de 480 dp) en un Samsung, sin multiventana (una pantalla dividida tambien sale cuadrada).
     * Ahi One UI usa siempre el teclado Samsung, sea cual sea el teclado elegido.
     */
    boolean onCoverScreen() {
        Configuration c = getResources().getConfiguration();
        if (c.screenWidthDp <= 0 || c.screenHeightDp <= 0 || c.screenWidthDp >= 480) return false;
        if (!"samsung".equalsIgnoreCase(Build.MANUFACTURER) || isInMultiWindowMode()) return false;
        float ratio = c.screenHeightDp / (float) c.screenWidthDp;
        return ratio > 0.85f && ratio < 1.3f;
    }

    private boolean sinFoco;                             // el foco lo tiene otra ventana: un dialogo, un desplegable u otra app

    /** recreate() una sola vez por pantalla viva (tema, idioma o ajustes importados). */
    private void requestRecreate() {
        if (recreating || isFinishing() || isDestroyed()) return;
        recreating = true;
        recreate();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        sinFoco = !hasFocus;
        if (!hasFocus) return;
        updateSetup();
        checkWidth();
    }

    /**
     * Las claves sec_* (seccion abierta o cerrada de la pantalla antigua) ya no se usan: se borran de las preferencias
     * del teclado (para no despertar al IME) y de las de la pantalla.
     */
    private void cleanSectionState() {
        for (SharedPreferences p : new SharedPreferences[]{Prefs.get(this), Prefs.ui(this)}) {
            SharedPreferences.Editor clean = null;
            for (String k : p.getAll().keySet()) {
                if (!k.startsWith("sec_")) continue;
                if (clean == null) clean = p.edit();
                clean.remove(k);
            }
            if (clean != null) clean.apply();
        }
    }

    /**
     * ScrollView de pantalla completa, con su barra de desplazamiento a la vista (dice cuanto queda por debajo); en
     * pantallas anchas el contenido va centrado y usa casi todo el ancho (hasta 960 dp), repartido en dos columnas.
     */
    private ScrollView scroller(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(surface);
        sv.setVerticalScrollBarEnabled(true);
        sv.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        if (twoColumns) {
            int w = columnWidth;
            FrameLayout frame = new FrameLayout(this);
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(w, WRAP);
            fp.gravity = Gravity.CENTER_HORIZONTAL;
            frame.addView(content, fp);
            sv.addView(frame, new ViewGroup.LayoutParams(MATCH, WRAP));
        } else {
            sv.addView(content, new ViewGroup.LayoutParams(MATCH, WRAP));
        }
        return sv;
    }

    // ------------------------------------------------------------------ pantalla principal

    /** Titulo grande de la principal (marca en Aurebesh, nombre y lema); al desplazar se funde en la barra fina. */
    private void buildHeader(LinearLayout root) {
        LinearLayout head = column();
        head.setPadding(px(4), px(12), px(4), px(8));
        AurebeshTextView mark = new AurebeshTextView(this, 13, pal.onBgSecondary);   // sobre el fondo, no sobre tarjeta
        mark.setText("aurebesh");
        mark.setContentDescription(getString(R.string.app_name));
        head.addView(mark, block(0));
        TextView title = text(getString(R.string.app_name), 28, pal.onBg, true);
        head.addView(title, block(8));
        head.addView(text(getString(R.string.tagline), 15, pal.onBgSecondary, false), block(6));
        root.addView(head, block(0));
        bigHeader = head;

        // Con el teclado ya elegido la cabecera no explica nada: el nombre en una linea (con la marca en Aurebesh a la
        // derecha) y, debajo, el estado con el enlace para cambiar de teclado. Asi el buscador queda arriba del todo
        LinearLayout compact = new LinearLayout(this);
        compact.setOrientation(LinearLayout.HORIZONTAL);
        compact.setGravity(Gravity.CENTER_VERTICAL);
        // A la derecha flota el marcador de pagina (el juego): la cabecera le deja su sitio
        // (la pastilla mide 48 dp y queda a 18 del borde: con 4 dp de respiro y los 16 del margen de la pagina, 54 dp).
        // Para decidir si cabe ademas la marca en Aurebesh se piden 10 dp mas: es un adorno y no debe rozar el marcador
        int markerRoom = px(JuegoMarcador.RESERVA_DP - 12);
        compact.setPadding(px(4), 0, px(JuegoMarcador.RESERVA_DP - 22), 0);
        compact.setMinimumHeight(px(44));
        TextView name = text(getString(R.string.app_name), 24, pal.onBg, true);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        compact.addView(name, new LinearLayout.LayoutParams(WRAP, WRAP));
        AurebeshTextView small = new AurebeshTextView(this, 11, pal.onBgSecondary);
        small.setText("aurebesh");
        small.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // AurebeshTextView ocupa todo el ancho que le den: aqui se le da justo el de sus ocho letras
        float markW = 0;
        measurePaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        for (Glyphs.Token tok : Glyphs.tokenize("aurebesh", false, false)) markW += Glyphs.tokenWidth(tok, 11 * dp, measurePaint);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams((int) Math.ceil(markW) + px(2), WRAP);
        mp.leftMargin = px(12);
        // La marca es un adorno: en un telefono estrecho o con la letra grande no cabe junto al nombre y el marcador,
        // y entonces no se pone (cortada o debajo del marcador quedaba peor que sin ella)
        float room = Math.min(screenWidthDp, 640) * dp - px(2 * 16) - px(4) - markerRoom;
        if (name.getPaint().measureText(getString(R.string.app_name)) + px(12) + mp.width <= room) compact.addView(small, mp);
        compactHeader = compact;

        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setMinimumHeight(px(48));
        status.setPadding(px(4), px(4), 0, px(4));
        status.setBackground(ripple(0x00000000));
        status.addView(iconView(UiIcons.CHECK, pal.onBgSecondary, 18), new LinearLayout.LayoutParams(px(20), px(20)));
        TextView on = text(getString(R.string.top_status_done), 14, pal.onBgSecondary, false);
        on.setMaxLines(1);
        on.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(0, WRAP, 1f);
        op.leftMargin = px(8);
        status.addView(on, op);
        TextView change = text(getString(R.string.setup_done_change), 14, pal.onBg, true);
        change.setMaxLines(1);
        LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(WRAP, WRAP);
        chp.leftMargin = px(8);
        status.addView(change, chp);
        status.addView(iconView(UiIcons.CHEVRON_RIGHT, pal.onBgSecondary, 22), new LinearLayout.LayoutParams(px(24), px(24)));
        status.setContentDescription(getString(R.string.nav_status_cd));
        a11y(status, Button.class, false, null);
        status.setOnClickListener(showPicker);
        statusRow = status;
        // En la pantalla externa del Flip, donde One UI no deja usar este teclado, el aviso va justo debajo
        topStatus = text("", 14, pal.onBgSecondary, false);
        topStatus.setPadding(px(4), 0, px(4), px(8));
        topStatus.setVisibility(View.GONE);
    }

    /**
     * Barra fina de la principal: el nombre de la app, que aparece (y el titulo grande se funde) conforme se baja
     * por la lista, como el titulo plegable de los Ajustes de One UI. Solo se ve en la lista, no en las paginas.
     */
    private void buildHomeBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(surface);
        bar.setPadding(px(20), 0, px(20), 0);
        bar.setElevation(px(2));
        TextView title = text(getString(R.string.app_name), 19, pal.onBg, true);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // el titulo grande ya se lee
        // El buscador, siempre a mano: con la lista desplazada, la lupa de la barra sube y le da el foco
        ImageView lens = iconView(UiIcons.SEARCH, pal.onBg, 22);
        lens.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        lens.setContentDescription(getString(R.string.nav_page_search));
        lens.setBackground(ripple(0x00000000));
        a11y(lens, Button.class, false, null);
        lens.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { focusSearch(); }
        });
        bar.addView(lens, new LinearLayout.LayoutParams(px(48), px(48)));
        bar.setPadding(px(20), 0, px(JuegoMarcador.RESERVA_DP), 0);   // a la derecha flota el marcador de pagina
        bar.setAlpha(0f);
        bar.setVisibility(View.INVISIBLE);
        homeBar = bar;
        rootFrame.addView(bar, new FrameLayout.LayoutParams(MATCH, px(56), Gravity.TOP));
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int oldX, int oldY) { updateHomeBar(); }
        });
    }

    /** Alfa de la barra fina y del titulo grande segun el desplazamiento de la principal (transicion de 72 dp). */
    private void updateHomeBar() {
        if (homeBar == null || bigHeader == null) return;
        View head = compactHeader != null && compactHeader.getParent() != null ? compactHeader : bigHeader;
        int y = scroll.getScrollY();
        int start = Math.max(0, head.getBottom() - px(56) - px(72));
        float f = head == compactHeader ? Math.max(0f, Math.min(1f, (y - px(8)) / (float) px(40)))
                : Math.max(0f, Math.min(1f, (y - start) / (float) px(72)));
        boolean on = openPage == null && f > 0f && query.isEmpty();
        homeBar.setAlpha(on ? f : 0f);
        homeBar.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        head.setAlpha(1f - f * 0.85f);
    }

    /** Aviso solo fuera de Samsung One UI 9.x: el teclado se probo ahi; en otros telefonos algo puede verse distinto. */
    private View buildCompat(LinearLayout root) {
        if (DeviceInfo.optimized()) return null;
        LinearLayout c = cardColumn();
        c.setPadding(px(20), px(16), px(20), px(18));
        c.addView(text(getString(R.string.compat_title), 16, ink, true), block(0));
        c.addView(text(getString(R.string.compat_body, DeviceInfo.label()), 14, secondary, false), block(4));
        root.addView(c, block(12));
        return c;
    }

    /**
     * Lo primero de la app. Sin el teclado elegido: los tres pasos (encenderlo en los ajustes del telefono, elegirlo y
     * probarlo), con el boton del paso en curso y el aviso de Android explicado antes de que salga. Ya elegido, la
     * tarjeta se queda en "Teclado activado", donde usarlo y el boton para cambiar de teclado.
     */
    private View buildSetup(LinearLayout root) {
        LinearLayout c = cardColumn();
        LinearLayout steps = column();
        steps.addView(text(getString(R.string.setup_title), 18, ink, true), block(0));
        steps.addView(text(getString(R.string.setup_sub), 14, secondary, false), block(2));
        stepRow(steps, 0, R.string.setup_1_title, R.string.setup_1_body, R.string.setup_1_button, R.string.setup_1_note,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                        } catch (android.content.ActivityNotFoundException e) {
                            startActivity(new Intent(Settings.ACTION_SETTINGS));   // sin esa pantalla, los ajustes generales
                        }
                    }
                });
        stepRow(steps, 1, R.string.setup_2_title, R.string.setup_2_body, R.string.setup_2_button, 0, showPicker);
        stepRow(steps, 2, R.string.setup_3_title, R.string.setup_3_body, 0, 0, null);
        steps.addView(text(getString(R.string.setup_back_hint), 13, secondary, false), block(16));
        LinearLayout pad = column();
        pad.setPadding(px(20), px(18), px(20), px(10));
        pad.addView(steps, block(0));
        c.addView(pad, block(0));
        setupSteps = steps;
        // Quien abre la app antes de terminar los pasos tambien quiere ver que hay ajustes: un enlace que baja hasta ellos
        c.addView(dividerLine());
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.HORIZONTAL);
        all.setGravity(Gravity.CENTER_VERTICAL);
        all.setMinimumHeight(px(48));
        all.setPadding(px(20), px(6), px(12), px(8));
        all.setBackground(ripple(0x00000000));
        all.addView(text(getString(R.string.nav_setup_see_all), 14, pal.accentText, true), new LinearLayout.LayoutParams(0, WRAP, 1f));
        all.addView(iconView(UiIcons.CHEVRON_DOWN, secondary, 22), new LinearLayout.LayoutParams(px(24), px(24)));
        all.setContentDescription(getString(R.string.nav_setup_see_all));
        a11y(all, Button.class, false, null);
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (searchBox != null) scroll.smoothScrollTo(0, searchScrollY());
            }
        });
        c.addView(all, block(0));
        root.addView(c, block(16));
        return c;
    }

    /** Un paso de la puesta en marcha: circulo con su numero, titulo y, plegable, la explicacion con su boton y su nota. */
    private void stepRow(LinearLayout parent, int index, int title, int body, int buttonRes, int note, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView mark = text(String.valueOf(index + 1), 14, ink, true);
        mark.setGravity(Gravity.CENTER);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark, new LinearLayout.LayoutParams(px(28), px(28)));
        LinearLayout col = column();
        TextView t = text(getString(title), 16, ink, true);
        col.addView(t, block(3));
        LinearLayout detail = column();
        detail.addView(text(getString(body), 14, secondary, false), block(2));
        if (buttonRes != 0) {
            Button b = button();
            b.setText(buttonRes);
            styleButton(b, true);
            b.setOnClickListener(onClick);
            detail.addView(b, block(12));
        }
        if (note != 0) detail.addView(text(getString(note), 13, secondary, false), block(10));
        col.addView(detail, block(0));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cp.leftMargin = px(12);
        row.addView(col, cp);
        parent.addView(row, block(16));
        stepMark[index] = mark;
        stepTitle[index] = t;
        stepDetail[index] = detail;
    }

    /**
     * Tarjeta "Pruebalo": los campos con el teclado del sistema (un mensaje y un PIN numerico); la copia del teclado
     * vive en el panel de vista previa de abajo. Sin el teclado elegido es el tercer paso y va bajo la tarjeta de arriba.
     */
    private View buildTryCard(LinearLayout root) {
        LinearLayout c = cardColumn();
        LinearLayout head = column();
        head.setPadding(px(18), px(16), px(18), px(12));
        head.addView(text(getString(R.string.try_title), 17, ink, true), block(0));
        head.addView(text(getString(R.string.real_sub), 14, secondary, false), block(2));
        c.addView(head, block(0));
        buildRealFields(c);
        root.addView(c, block(12));
        return c;
    }

    /**
     * "¿Sabes leer Aurebesh?": el mismo ajuste que "Letra normal en cada tecla" (Aprender Aurebesh), preguntado con
     * las palabras de quien llega: No (letra siempre), Aprendiendo o Si (solo Aurebesh). Debajo, la frase de la opcion
     * elegida y el enlace al alfabeto.
     */
    private View buildLevel(LinearLayout root) {
        LinearLayout c = cardColumn();
        levelSub = text("", 14, secondary, false);
        ChipGroup g = new ChipGroup(Prefs.HINT_MODE, "on", HINT_MODES, LEVEL_NAMES) {
            @Override String current() { return Prefs.hintMode(MainActivity.this); }
            @Override void pick(String id) { saveHintMode(id); }
            @Override void refresh() {
                super.refresh();
                levelSub.setText(nameOf(HINT_MODES, HINT_SUBS, current()));
            }
        };
        chipRow(c, R.string.level_title, null, g, levelSub);
        g.refresh();
        homeLink(c, R.string.level_link, PAGE_LEARN);
        root.addView(c, block(12));
        return c;
    }

    /** Guarda el modo de las letras de ayuda (y el booleano antiguo, que se mantiene en paralelo). */
    private void saveHintMode(String id) {
        Prefs.get(this).edit().putString(Prefs.HINT_MODE, id).putBoolean(Prefs.HINTS, !"off".equals(id)).apply();
    }

    /** "¿Es seguro?": lo que escribes se queda en el telefono, dicho arriba y no en el pie; enlaza con Privacidad y datos. */
    private View buildSafe(LinearLayout root) {
        LinearLayout c = cardColumn();
        LinearLayout col = column();
        col.setPadding(px(18), px(16), px(18), px(8));
        col.addView(text(getString(R.string.safe_title), 16, ink, true), block(0));
        col.addView(text(getString(R.string.safe_body), 14, secondary, false), block(4));
        c.addView(col, block(0));
        homeLink(c, R.string.safe_link, PAGE_PRIVACY);
        root.addView(c, block(12));
        return c;
    }

    /** Fila de enlace al pie de una tarjeta de la principal: texto en el color de acento y ›; abre una pagina. */
    private void homeLink(LinearLayout parent, int label, final String pageKey) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(48));
        row.setPadding(px(18), px(6), px(12), px(8));
        row.setBackground(ripple(0x00000000));
        row.addView(text(getString(label), 14, pal.accentText, true), new LinearLayout.LayoutParams(0, WRAP, 1f));
        row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
        row.setContentDescription(getString(label));
        a11y(row, Button.class, false, null);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Page p = pages.get(pageKey);
                if (p != null) openPage(p, true);
            }
        });
        parent.addView(row, block(0));
    }

    /** Idioma de la app y del teclado, al final de la principal (los mismos tres botones estan en Idiomas y teclas). */
    private View buildLanguage(LinearLayout root) {
        LinearLayout c = cardColumn();
        chipRow(c, R.string.top_lang_title, null, langGroup());
        root.addView(c, block(12));
        return c;
    }

    /**
     * Orden de la principal. Sin el teclado elegido manda la puesta en marcha: pasos, prueba, nivel de lectura y
     * seguridad antes de los ajustes. Con el teclado ya elegido, arriba quedan el buscador y los accesos rapidos, y
     * debajo la lista de paginas; la puesta en marcha desaparece.
     */
    private void arrangeHome(boolean done) {
        if (homeColumn == null || (homeArranged != null && homeArranged == done)) return;
        homeArranged = done;
        // Con el teclado elegido: nombre, estado en una linea, buscador, accesos rapidos y la lista. Las tarjetas de
        // bienvenida ("¿Sabes leer Aurebesh?", "¿Es seguro?", idioma) solo ocupan sitio mientras hacen falta: sus
        // ajustes siguen en Aprender Aurebesh, Ayuda e Idiomas y teclas
        View[] order = done
                ? new View[]{compactHeader, statusRow, topStatus, searchBox, searchResults, searchEmpty, quickCard, listCard, tryCard, compatCard, footCard}
                : new View[]{bigHeader, topCard, tryCard, levelCard, safeCard, searchBox, searchResults, searchEmpty, quickCard, listCard, langCard, compatCard, footCard};
        homeColumn.removeAllViews();
        for (View v : order) if (v != null) homeColumn.addView(v);
        if (!query.isEmpty()) search(searchField.getText().toString());   // las tarjetas recien colocadas, ocultas como toca
        updateHomeBar();
    }

    /** Pie de la principal: la version y que es un proyecto de aficionados; licencias y detalles, en Ayuda > Acerca de. */
    private View buildFooter(LinearLayout root) {
        TextView footer = text(getString(R.string.footer, getString(R.string.version)), 13, pal.onBgSecondary, false);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(footer, block(20));
        return footer;
    }

    // ------------------------------------------------------------------ panel de vista previa

    /**
     * Panel anclado abajo (sobre la barra de navegacion, respetando sus insets), presente en la principal y en todas
     * las paginas: un asa con el campo de una linea donde se ve lo que se escribe (o, plegado, el rotulo "Vista
     * previa") y un chevron para plegarlo o desplegarlo, y debajo la copia funcional del teclado. Se construye una
     * sola vez: cambiar de pagina no lo toca. Su alto se aplica como relleno inferior de las columnas.
     */
    private void buildPreviewPanel() {
        LinearLayout panel = column();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        float r = px(20);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        if (pal.cardStroke != 0) bg.setStroke(Math.max(1, px(pal.cardStrokeDp)), pal.cardStroke);   // canto del tema (Datapad, Santuario...)
        panel.setBackground(bg);
        panel.setElevation(px(12));
        panel.setClipToOutline(true);
        panel.setClickable(true);                        // los toques en el panel no llegan al contenido de debajo

        // Asa: campo (desplegado) o rotulo (plegado), borrar y chevron
        final LinearLayout handle = new LinearLayout(this);
        handle.setOrientation(LinearLayout.HORIZONTAL);
        handle.setGravity(Gravity.CENTER_VERTICAL);
        handle.setMinimumHeight(px(56));
        handle.setPadding(px(12), px(6), px(6), px(6));
        handle.setBackground(ripple(0x00000000));

        FrameLayout fieldBox = new FrameLayout(this);
        GradientDrawable fieldBg = new GradientDrawable();
        fieldBg.setColor(pal.surface2);
        fieldBg.setCornerRadius(px(14));
        fieldBox.setBackground(fieldBg);
        fieldBox.setMinimumHeight(px(44));
        input = new EditText(this);
        input.setBackground(null);
        input.setHint(R.string.try_hint);
        input.setTextColor(ink);
        input.setHintTextColor(secondary);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setPadding(px(14), px(10), px(14), px(10));
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setShowSoftInputOnFocus(false);   // se escribe con la copia del teclado de abajo
        fieldBox.addView(input, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_VERTICAL));
        translation = new AurebeshTextView(this, 13, ink);
        translation.setPadding(px(14), 0, px(14), 0);
        translation.setVisibility(View.GONE);
        fieldBox.addView(translation, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_VERTICAL));
        panelField = fieldBox;
        handle.addView(fieldBox, new LinearLayout.LayoutParams(0, WRAP, 1f));

        LinearLayout label = new LinearLayout(this);
        label.setOrientation(LinearLayout.HORIZONTAL);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setPadding(px(4), 0, 0, 0);
        label.addView(iconView(UiIcons.KEYS, ink, 24), new LinearLayout.LayoutParams(px(24), px(24)));
        LinearLayout labelText = column();
        labelText.addView(text(getString(R.string.ux_preview_title), 15, ink, true), block(0));
        TextView hint = text(getString(R.string.ux_preview_hint), 13, secondary, false);
        hint.setMaxLines(1);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labelText.addView(hint, block(1));
        LinearLayout.LayoutParams ltp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        ltp.leftMargin = px(12);
        label.addView(labelText, ltp);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        panelLabel = label;
        handle.addView(label, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final ImageView clear = iconView(UiIcons.CLEAR, secondary, 20);
        clear.setContentDescription(getString(R.string.ux_preview_clear));
        clear.setBackground(ripple(0x00000000));
        a11y(clear, Button.class, false, null);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { input.setText(""); }
        });
        clear.setVisibility(View.GONE);
        panelClear = clear;
        handle.addView(clear, new LinearLayout.LayoutParams(px(44), px(44)));

        panelChevron = iconView(UiIcons.CHEVRON_DOWN, ink, 24);
        panelChevron.setBackground(ripple(0x00000000));
        a11y(panelChevron, Button.class, false, null);
        panelChevron.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePanel(); }
        });
        handle.addView(panelChevron, new LinearLayout.LayoutParams(px(48), px(48)));
        handle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePanel(); }
        });
        handle.setContentDescription(getString(R.string.ux_preview_expand));
        panelHandle = handle;
        panel.addView(handle, block(0));

        // La copia del teclado
        preview = new AurebeshKeyboardView(this);
        preview.setLanguage(AppLocale.current(this));
        preview.setEnterAction(4);
        preview.setListener(new AurebeshKeyboardView.Listener() {
            @Override public void onText(String s) { replaceSelection(s); }
            @Override public void onEnter() { replaceSelection("\n"); }
            @Override public void onSwitchKeyboard() {}
            @Override public void onSwitchLanguage() {}
            @Override public void onHandSide(int mode) { Prefs.setHand(MainActivity.this, mode == 1 ? "left" : "right"); applyPreviewPrefs(); }
            @Override public void onPasteSuggestion() {}
            @Override public void onSuggestion(String word) { replaceSelection(word + " "); }
            @Override public void onCursorMove(int steps, boolean select) {
                int a = selStart(), b = selEnd();
                int pos = Math.max(0, Math.min(input.length(), (steps < 0 ? a : b) + steps));
                if (select) input.setSelection(steps < 0 ? pos : a, steps < 0 ? b : pos); else input.setSelection(pos);
            }
            @Override public void onDeleteWord() {
                Editable e = input.getText();
                int b = selStart(), a = b;
                while (a > 0 && Character.isWhitespace(e.charAt(a - 1))) a--;
                while (a > 0 && !Character.isWhitespace(e.charAt(a - 1))) a--;
                if (a < b) e.delete(a, b);
            }
            @Override public void onHide() {}   // en la app no hay nada que ocultar: la copia se queda
            @Override public void onResize(int heightPct, int bottomDp) {
                // Fin del modo de ajuste con tiradores: se guarda por pantalla y el oyente pone al dia deslizador y chips
                liveHeightPct = 0;
                Prefs.setHeightPct(MainActivity.this, heightPct);
                Prefs.setBottomDp(MainActivity.this, bottomDp);
                applyPreviewPrefs();
            }
            @Override public void onGlide(String best, java.util.List<String> alternatives) { replaceSelection(best + " "); }
            @Override public void onToolbar(int tool) {
                // En la copia del teclado: un emoji de muestra, pegar el portapapeles, una mano o el modo de ajuste
                if (tool == AurebeshKeyboardView.TOOL_EMOJI) {
                    replaceSelection("😊");
                } else if (tool == AurebeshKeyboardView.TOOL_CLIPBOARD) {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                        CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this);
                        if (t != null) replaceSelection(t.toString());
                    }
                } else if (tool == AurebeshKeyboardView.TOOL_HAND) {
                    Prefs.toggleHand(MainActivity.this);
                    applyPreviewPrefs();
                } else if (tool == AurebeshKeyboardView.TOOL_RESIZE) {
                    preview.setResizeMode(!preview.isResizeMode());
                } else if (tool == AurebeshKeyboardView.TOOL_SETTINGS) {
                    // ya estamos en los ajustes
                }
            }
            @Override public void onDelete() {
                Editable e = input.getText();
                int a = selStart(), b = selEnd();
                if (a != b) {
                    e.delete(a, b);
                } else if (a > 0) {
                    int n = a >= 2 && Character.isSurrogatePair(e.charAt(a - 2), e.charAt(a - 1)) ? 2 : 1;
                    e.delete(a - n, a);
                }
            }
        });
        panel.addView(preview, block(0));

        previewPanel = panel;
        FrameLayout.LayoutParams lp;
        if (twoColumns) {
            // Del ancho del contenido, para que el asa no corte las tarjetas por la mitad
            lp = new FrameLayout.LayoutParams(columnWidth - px(32), WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        } else {
            lp = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM);
        }
        rootFrame.addView(panel, lp);

        // Barra de navegacion del sistema: el panel la respeta con su relleno inferior
        panel.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int bottom = Build.VERSION.SDK_INT >= 30
                        ? insets.getInsets(WindowInsets.Type.systemBars()).bottom : insets.getSystemWindowInsetBottom();
                if (bottom != panelInsetBottom) { panelInsetBottom = bottom; refreshPanel(); }
                return insets;
            }
        });
        // Cada cambio de alto del panel se traslada al relleno inferior de las columnas
        panel.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int rr, int b, int ol, int ot, int orr, int ob) {
                int h = b - t;
                if (h != panelHeight) { panelHeight = h; applyPanelPadding(); }
            }
        });
        // Con el foco en un campo del sistema (su teclado sale en pantalla) la copia se retira; al tocar el asa vuelve
        rootFrame.getViewTreeObserver().addOnGlobalFocusChangeListener(new ViewTreeObserver.OnGlobalFocusChangeListener() {
            @Override public void onGlobalFocusChanged(View old, View now) {
                boolean sys = now instanceof EditText && now != input && ((EditText) now).getShowSoftInputOnFocus();
                if (sys != systemFieldFocused) { systemFieldFocused = sys; refreshPanel(); }
                updatePanelVisibility();
            }
        });

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) { syncPreview(); }
        });
        translation.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int rr, int b, int ol, int ot, int orr, int ob) {
                if (rr - l != orr - ol) syncPreview();   // otro ancho: otra cola del texto cabe
            }
        });
        applyPreviewPrefs();
        syncPreview();
        refreshPanel();
        input.requestFocus();
    }

    /** Pliega o despliega el panel (si un campo del sistema tenia el foco, se lo quita y esconde su teclado). */
    void togglePanel() {
        if (systemFieldFocused) {
            View f = getCurrentFocus();
            if (f != null) f.clearFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && rootFrame.getWindowToken() != null) imm.hideSoftInputFromWindow(rootFrame.getWindowToken(), 0);
            systemFieldFocused = false;
            panelOpen = true;
            input.requestFocus();
        } else {
            panelOpen = !panelOpen;
        }
        Prefs.ui(this).edit().putBoolean(UI_PANEL_OPEN, panelOpen).apply();
        refreshPanel();
    }

    /** Despliega o pliega el panel desde fuera (pruebas y capturas). */
    void setPanelOpen(boolean open) {
        if (panelOpen == open) return;
        panelOpen = open;
        Prefs.ui(this).edit().putBoolean(UI_PANEL_OPEN, panelOpen).apply();
        refreshPanel();
    }

    /** True si la copia del teclado esta a la vista en el panel. */
    boolean isPanelOpen() { return panelOpen && !systemFieldFocused; }

    /** Pone el panel en su estado: desplegado (campo + teclado) o plegado (rotulo), con el chevron y el relleno de los insets. */
    private void refreshPanel() {
        if (previewPanel == null) return;
        boolean open = panelOpen && !systemFieldFocused;
        preview.setVisibility(open ? View.VISIBLE : View.GONE);
        panelField.setVisibility(open ? View.VISIBLE : View.GONE);
        panelLabel.setVisibility(open ? View.GONE : View.VISIBLE);
        panelClear.setVisibility(open && input.length() > 0 ? View.VISIBLE : View.GONE);
        panelChevron.setImageDrawable(UiIcons.drawable(open ? UiIcons.CHEVRON_DOWN : UiIcons.CHEVRON_UP, ink, px(24)));
        panelChevron.setContentDescription(getString(open ? R.string.ux_preview_collapse : R.string.ux_preview_expand));
        panelHandle.setClickable(!open);                 // plegado, toda el asa despliega; desplegado solo el chevron
        panelHandle.setImportantForAccessibility(open ? View.IMPORTANT_FOR_ACCESSIBILITY_NO : View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        previewPanel.setPadding(0, 0, 0, panelInsetBottom);
    }

    /**
     * Mientras se teclea una busqueda el panel de prueba se quita del todo (su barra ocupaba 60 dp sobre el teclado
     * del sistema, justo donde van los resultados); vuelve al soltar el buscador o al borrar la busqueda.
     */
    private void updatePanelVisibility() {
        if (previewPanel == null || searchField == null) return;
        boolean hide = searchField.hasFocus() && !query.isEmpty();
        if (hide == (previewPanel.getVisibility() != View.VISIBLE)) return;
        previewPanel.setVisibility(hide ? View.GONE : View.VISIBLE);
        if (hide) { panelHeight = 0; applyPanelPadding(); }
    }

    /** Relleno inferior de las columnas = el propio + el alto del panel, para que nada quede tapado. */
    private void applyPanelPadding() {
        int pad = basePadBottom + panelHeight;
        if (homeColumn != null) homeColumn.setPadding(homeColumn.getPaddingLeft(), homeColumn.getPaddingTop(), homeColumn.getPaddingRight(), pad);
        if (pageContent != null) pageContent.setPadding(pageContent.getPaddingLeft(), pageContent.getPaddingTop(), pageContent.getPaddingRight(), pad);
    }

    /** Campos que usan el teclado del sistema (el elegido en Ajustes): texto normal y PIN numerico (campo privado). */
    private void buildRealFields(LinearLayout root) {
        root.addView(dividerLine());
        LinearLayout c = column();
        c.setPadding(0, 0, 0, px(4));
        EditText plain = realField(R.string.real_text_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        plain.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        c.addView(plain, block(0));
        c.addView(dividerLine());
        EditText pin = realField(R.string.real_pin_hint,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);   // teclado numerico, tratado como contrasena
        pin.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        c.addView(pin, block(0));
        root.addView(c, block(0));
    }

    private EditText realField(int hint, int inputType) {
        EditText e = new EditText(this);
        e.setBackground(null);
        e.setHint(hint);
        e.setTextColor(ink);
        e.setHintTextColor(secondary);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setPadding(px(18), px(14), px(18), px(14));
        e.setSingleLine(true);
        e.setInputType(inputType);   // despues de setSingleLine para conservar el enmascarado del PIN
        return e;
    }

    // ------------------------------------------------------------------ categorias y paginas

    /**
     * Las paginas, en el orden de la lista: primero lo que mas se cambia (aspecto, tamano, idiomas, correccion, sonido)
     * y al final lo que se consulta de vez en cuando. Tres llevan un nombre que dice lo que hay dentro: "Tema y colores"
     * (antes Estilo), "Sonido, vibracion y gestos" (antes Deslizar, tocar y respuesta) y "Respaldo y privacidad" (antes
     * Privacidad y datos); las claves no cambian. Cada icono es un dibujo de UiIcons (decorativo).
     */
    private void declarePages() {
        pages.put(PAGE_STYLE, new Page(PAGE_STYLE, R.string.nav_cat_style, UiIcons.STYLE));
        pages.put(PAGE_SIZE, new Page(PAGE_SIZE, R.string.cat_size, UiIcons.SIZE));
        pages.put(PAGE_KEYS, new Page(PAGE_KEYS, R.string.cat_keys, UiIcons.KEYS));
        pages.put(PAGE_SMART, new Page(PAGE_SMART, R.string.aj_sec_smart, UiIcons.SMART));
        pages.put(PAGE_TOUCH, new Page(PAGE_TOUCH, R.string.nav_cat_touch, UiIcons.SOUND));
        pages.put(PAGE_LEARN, new Page(PAGE_LEARN, R.string.cat_learn, UiIcons.LEARN));
        pages.put(PAGE_CLIPBOARD, new Page(PAGE_CLIPBOARD, R.string.aj_sec_clipboard, UiIcons.CLIPBOARD));
        pages.put(PAGE_AI, new Page(PAGE_AI, R.string.ai_section, UiIcons.AI));
        pages.put(PAGE_PRIVACY, new Page(PAGE_PRIVACY, R.string.nav_cat_privacy, UiIcons.PRIVACY));
        pages.put(PAGE_HELP, new Page(PAGE_HELP, R.string.aj_sec_help, UiIcons.HELP));
    }

    /** Nombre anterior de las paginas renombradas: el buscador las sigue encontrando por el. */
    private static int oldTitle(String key) {
        switch (key) {
            case PAGE_STYLE: return R.string.cat_style;
            case PAGE_TOUCH: return R.string.cat_touch;
            case PAGE_PRIVACY: return R.string.cat_privacy;
            default: return 0;
        }
    }

    /** Accesos rapidos de la principal: rotulo, icono, pagina y fila exacta (por el nombre de su titulo) a la que llevan. */
    static final Object[][] QUICK = {
            {R.string.nav_q_theme, UiIcons.STYLE, PAGE_STYLE, "opt_theme"},
            {R.string.nav_q_size, UiIcons.SIZE, PAGE_SIZE, "aj_height"},
            {R.string.nav_q_lang, UiIcons.GLOBE, PAGE_KEYS, "top_lang_title"},
            {R.string.nav_q_correct, UiIcons.SMART, PAGE_SMART, "aj_auto_replace"},
            {R.string.nav_q_sound, UiIcons.SOUND, PAGE_TOUCH, "opt_sound"},
            {R.string.nav_q_glide, UiIcons.SWIPE, PAGE_TOUCH, "opt_glide"},
            {R.string.nav_q_clip, UiIcons.CLIPBOARD, PAGE_CLIPBOARD, "shots_title"},
            {R.string.nav_q_ai, UiIcons.AI, PAGE_AI, "ai_engine"}};


    /**
     * "Accesos rapidos": lo que mas se cambia, a un toque y sin pasar por la lista. Es una REJILLA fija (cuatro por
     * fila en un telefono, las ocho en una fila en pantalla ancha), nunca una tira que se deslice de lado: la principal
     * es una pagina de un paginador horizontal. Cada acceso abre su pagina ya colocada en el control y lo resalta.
     */
    private View buildQuick(LinearLayout root) {
        LinearLayout wrap = column();
        TextView title = text(getString(R.string.nav_quick_title), 13, pal.onBgSecondary, true);
        title.setPadding(px(16), px(8), px(16), px(8));
        wrap.addView(title, block(0));
        int perRow = twoColumns ? QUICK.length : 4;
        LinearLayout line = null;
        for (int i = 0; i < QUICK.length; i++) {
            if (i % perRow == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                wrap.addView(line, block(i == 0 ? 0 : 8));
            }
            final Object[] q = QUICK[i];
            LinearLayout tile = column();
            tile.setGravity(Gravity.CENTER);
            tile.setMinimumHeight(px(72));
            tile.setPadding(px(4), px(10), px(4), px(8));
            tile.setBackground(new RippleDrawable(ColorStateList.valueOf(pal.ripple), pal.cardDrawable(px(14), dp), null));
            tile.addView(iconView((Integer) q[1], pal.accentInk, 24), new LinearLayout.LayoutParams(px(28), px(28)));
            // El rotulo solo se parte por sus espacios y guiones opcionales: si una palabra no cabe en la casilla
            // ("Portapapeles" a 360 dp, o con la letra grande) encoge la letra en vez de partirse por donde caiga
            TextView label = styled(new FitText.Label(this, 12, false, 1f), getString((Integer) q[0]), ink, true);
            label.setGravity(Gravity.CENTER_HORIZONTAL);
            label.setMaxLines(2);
            label.setLineSpacing(0, 1.05f);
            // Una palabra larga (Zwischenablage) se parte por su guion opcional, no por donde caiga
            label.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL);
            label.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
            tile.addView(label, block(4));
            Page target = pages.get((String) q[2]);
            tile.setContentDescription(getString(R.string.nav_q_open, SettingsSearch.plain(getString((Integer) q[0])),
                    target == null ? "" : getString(target.titleRes)));
            a11y(tile, Button.class, false, null);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { goTo((String) q[2], (String) q[3]); }
            });
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, MATCH, 1f);
            if (i % perRow > 0) tp.leftMargin = px(8);
            line.addView(tile, tp);
            quickTiles.add(tile);
        }
        root.addView(wrap, block(4));
        return wrap;
    }

    /**
     * Tarjeta con una fila por pagina: icono, titulo, resumen con el estado actual y ›; tocarla abre su pagina. En
     * pantalla ancha las filas van en dos columnas (dos tarjetas lado a lado) para que quepan todas sin desplazar.
     */
    private View buildCategoryList(LinearLayout root) {
        LinearLayout wrap = column();
        TextView title = text(getString(R.string.cat_list_title), 13, pal.onBgSecondary, true);
        title.setPadding(px(16), px(8), px(16), px(8));
        wrap.addView(title, block(0));
        if (twoColumns) {
            LinearLayout both = new LinearLayout(this);
            both.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout left = cardColumn(), right = cardColumn();
            int half = (pages.size() + 1) / 2, i = 0;
            for (Page p : pages.values()) categoryRow(i++ < half ? left : right, p);
            both.addView(left, new LinearLayout.LayoutParams(0, WRAP, 1f));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            rp.leftMargin = px(16);
            both.addView(right, rp);
            wrap.addView(both, block(0));
        } else {
            LinearLayout c = cardColumn();
            for (Page p : pages.values()) categoryRow(c, p);
            wrap.addView(c, block(0));
        }
        root.addView(wrap, block(4));
        return wrap;
    }

    private void categoryRow(LinearLayout parent, final Page p) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(64));
        row.setPadding(px(16), px(10), px(12), px(10));
        row.setBackground(ripple(0x00000000));
        ImageView icon = iconView(p.icon, pal.accentInk, 22);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.accentTile);
        bg.setCornerRadius(px(12));
        icon.setBackground(bg);
        row.addView(icon, new LinearLayout.LayoutParams(px(40), px(40)));
        LinearLayout col = column();
        col.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        col.addView(text(getString(p.titleRes), 16, ink, false), block(0));
        TextView summary = text("", 14, secondary, false);
        summary.setMaxLines(2);                          // nunca cortado con puntos suspensivos en un telefono
        summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(summary, block(2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cp.leftMargin = px(14);
        row.addView(col, cp);
        row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPage(p, true); }
        });
        a11y(row, Button.class, false, null);
        p.row = row;
        p.summary = summary;
        describeRow(p);
        parent.addView(row, block(0));
    }

    /** Descripcion accesible de la fila de categoria: "Estilo. Republica (Noche) · sable azul · barra de herramientas". */
    private void describeRow(Page p) {
        if (p.row == null) return;
        String summary = p.summary.getText().toString();
        p.row.setContentDescription(getString(p.titleRes) + (summary.isEmpty() ? "" : ". " + summary));
    }

    /**
     * Pantalla de pagina. Arriba, siempre a la vista: la barra con la flecha atras, el titulo y la lupa (el buscador a
     * mano desde cualquier pagina) y, en las paginas con varios grupos, el indice de secciones, que salta a cada grupo
     * y marca en cual se esta. Debajo, la columna desplazable de la pagina.
     */
    private void buildPageView() {
        pageView = column();
        pageView.setBackgroundColor(surface);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(px(twoColumns ? 12 : 4), px(4), px(twoColumns ? 12 : 4), px(4));
        bar.setMinimumHeight(px(56));
        ImageView back = iconView(UiIcons.BACK, pal.onBg, 24);
        back.setContentDescription(getString(R.string.aj_back));
        back.setBackground(ripple(0x00000000));
        a11y(back, Button.class, false, null);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePage(true); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(px(48), px(48)));
        // Un titulo largo con la letra grande ("Sonido, vibracion y gestos") encoge antes que acabar en puntos suspensivos
        pageTitle = styled(new FitText.Label(this, 20, true, 0.62f), "", pal.onBg, true);
        pageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        tp.leftMargin = px(8);
        bar.addView(pageTitle, tp);
        ImageView lens = iconView(UiIcons.SEARCH, pal.onBg, 22);
        lens.setContentDescription(getString(R.string.nav_page_search));
        lens.setBackground(ripple(0x00000000));
        a11y(lens, Button.class, false, null);
        lens.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchFromPage(); }
        });
        bar.addView(lens, new LinearLayout.LayoutParams(px(48), px(48)));
        pageSearch = lens;
        pageView.addView(bar, block(0));

        pageIndex = new FitText.Row(this, 13, true);
        pageIndex.setPadding(px(16), 0, px(16), px(2));
        pageIndex.setVisibility(View.GONE);
        if (twoColumns) {
            FrameLayout holder = new FrameLayout(this);
            holder.addView(pageIndex, new FrameLayout.LayoutParams(columnWidth, WRAP, Gravity.CENTER_HORIZONTAL));
            pageView.addView(holder, block(0));
        } else {
            pageView.addView(pageIndex, block(0));
        }
        View line = new View(this);
        line.setBackgroundColor(AppPalette.alpha(pal.onBgSecondary, 0x55));
        line.setVisibility(View.INVISIBLE);
        pageBarLine = line;
        pageView.addView(line, new LinearLayout.LayoutParams(MATCH, Math.max(1, px(1))));

        pageContent = column();
        pageContent.setPadding(px(16), px(4), px(16), basePadBottom);
        pageContent.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { updatePageChrome(); }
        });
        pageScroll = scroller(pageContent);
        pageScroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int oldX, int oldY) { updatePageChrome(); }
        });
        pageView.addView(pageScroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));
    }

    /**
     * Indice de la pagina abierta: un boton por grupo con rotulo, todos en una fila (sin desplazamiento lateral). Cada
     * boton toma el ancho de su rotulo y lo que sobra se reparte; si aun asi no caben (cuatro secciones con la letra
     * grande, o en aleman) encoge la letra de todos en vez de cortarlos ("Vibrac…"). Solo sale si la pagina tiene al
     * menos dos grupos.
     */
    private void fillPageIndex(final Page p) {
        pageIndex.removeAllViews();
        int n = p.sections.size();
        pageIndex.setVisibility(n >= 2 ? View.VISIBLE : View.GONE);   // updatePageChrome lo quita si la pagina cabe entera
        if (n < 2) return;
        for (int i = 0; i < n; i++) {
            final View target = p.sections.get(i);
            String name = p.sectionNames.get(i);
            // 48 dp de alto para el dedo; la pastilla que se ve mide 34 (el resto es margen dentro del propio boton)
            TextView chip = text(name, 13, pal.onBg, true);
            chip.setGravity(Gravity.CENTER);
            chip.setMaxLines(1);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chip.setMinHeight(px(48));
            chip.setPadding(px(6), 0, px(6), 0);
            chip.setContentDescription(getString(R.string.nav_index_cd, name));
            // La seccion en la que se esta no se distingue solo por el color: el lector de pantalla la da por seleccionada
            chip.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(Button.class.getName());
                    info.setSelected(Boolean.TRUE.equals(host.getTag()));
                }
            });
            final int position = i;
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // La seccion tocada queda marcada aunque la pagina sea corta y su rotulo no llegue arriba del todo
                    pinnedSection = position;
                    pinnedAt = android.os.SystemClock.uptimeMillis();
                    pageScroll.smoothScrollTo(0, Math.max(0, offsetInPage(target) - px(4)));
                    updatePageChrome();
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(WRAP, WRAP, 1f);
            if (i > 0) cp.leftMargin = px(8);
            pageIndex.addView(chip, cp);
        }
        updatePageChrome();
    }

    /** Linea bajo la barra cuando la pagina esta desplazada y, en el indice, la seccion en la que se esta. */
    private void updatePageChrome() {
        if (pageScroll == null || pageBarLine == null) return;
        int y = pageScroll.getScrollY();
        pageBarLine.setVisibility(y > 0 ? View.VISIBLE : View.INVISIBLE);
        if (openPage == null || pageIndex.getChildCount() == 0) return;
        // Si toda la pagina se ve sin desplazar (p. ej. en el plegable, a dos columnas) el indice sobra
        if (pageScroll.getHeight() > 0 && pageContent.getHeight() > 0) {
            boolean indexShown = pageIndex.getVisibility() == View.VISIBLE;
            int room = pageScroll.getHeight() + (indexShown ? pageIndex.getHeight() : 0);
            final int want = pageContent.getHeight() > room ? View.VISIBLE : View.GONE;
            if (want != pageIndex.getVisibility()) {
                pageIndex.post(new Runnable() {          // fuera de la pasada de medidas en curso
                    @Override public void run() { if (pageIndex.getChildCount() > 0) pageIndex.setVisibility(want); }
                });
            }
        }
        int current = 0;
        boolean bottom = pageScroll.getChildCount() > 0 && y > 0
                && y + pageScroll.getHeight() >= pageScroll.getChildAt(0).getHeight() - px(2);
        for (int i = 0; i < openPage.sections.size(); i++) {
            if (offsetInPage(openPage.sections.get(i)) - px(24) <= y) current = i;
        }
        if (bottom) current = openPage.sections.size() - 1;   // el ultimo grupo puede no llegar arriba del todo
        if (pinnedSection >= 0 && android.os.SystemClock.uptimeMillis() - pinnedAt < 700) current = pinnedSection;
        else pinnedSection = -1;
        if (openPage.split) current = -1;                // con los grupos lado a lado no hay "el de arriba": el indice solo salta
        for (int i = 0; i < pageIndex.getChildCount(); i++) {
            TextView chip = (TextView) pageIndex.getChildAt(i);
            boolean sel = i == current;
            if (chip.getTag() != null && ((Boolean) chip.getTag()) == sel) continue;
            chip.setTag(sel);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(sel ? pal.accent : pal.surface2);
            pill.setCornerRadius(px(17));
            chip.setBackground(new android.graphics.drawable.InsetDrawable(pill, 0, px(7), 0, px(7)));
            chip.setPadding(px(6), 0, px(6), 0);         // despues del fondo: el InsetDrawable trae su propio relleno
            chip.setTextColor(sel ? pal.onAccent : pal.text);
        }
    }

    /** Distancia en px desde lo alto del contenido de la pagina hasta la vista (sumando los margenes de sus padres). */
    private int offsetInPage(View v) {
        int y = 0;
        for (View p = v; p != null && p != pageScroll; p = p.getParent() instanceof View ? (View) p.getParent() : null) y += p.getTop();
        return y;
    }

    /** Fila registrada de la pagina abierta que queda arriba del todo (la primera que no ha salido por arriba). */
    private Row topRow() {
        if (openPage == null || pageScroll == null) return null;
        int y = pageScroll.getScrollY();
        Row best = null;
        int bestTop = Integer.MAX_VALUE;
        for (Row r : rows) {
            if (r.page != openPage || r.view == null || !r.view.isShown()) continue;
            int top = offsetInPage(r.view);
            if (top + r.view.getHeight() > y + px(24) && top < bestTop) { best = r; bestTop = top; }
        }
        return best;
    }

    /** Construye la pagina si hace falta (sus filas quedan registradas para el buscador y sus controles al dia). */
    private void buildPage(Page p) {
        if (p.body != null) return;
        building = p;
        LinearLayout body = column();
        p.body = body;
        switch (p.key) {
            case PAGE_LEARN: buildLearn(body); break;
            case PAGE_KEYS: buildKeys(body); break;
            case PAGE_STYLE: buildStyle(body); break;
            case PAGE_SIZE: buildSize(body); break;
            case PAGE_SMART: buildSmart(body); break;
            case PAGE_TOUCH: buildTouch(body); break;
            case PAGE_CLIPBOARD: buildClipboard(body); break;
            case PAGE_AI: buildAi(body); break;
            case PAGE_PRIVACY: buildPrivacy(body); break;
            case PAGE_HELP: buildHelp(body); break;
            default: break;
        }
        building = null;
        currentGroup = null;
        if (twoColumns) p.split = splitColumns(body);
        refreshControls();
        if (p.key.equals(PAGE_PRIVACY) || p.key.equals(PAGE_CLIPBOARD)) refreshDataCard();
        // Tras rehacer la pantalla: lo que estaba desplegado en esta pagina vuelve a estarlo
        if (!pendingOpen.isEmpty()) {
            for (Row r : rows) {
                if (r.page == p && r.folded != null && r.reveal != null && pendingOpen.remove(p.key + " " + r.id)) r.reveal.run();
            }
        }
        if (pendingTricks && p.key.equals(PAGE_HELP)) {
            pendingTricks = false;
            setTricksOpen(true);
        }
    }

    /**
     * Abre una pagina desde la principal: la construye si es la primera vez, la coloca en la columna y entra con un
     * deslizamiento corto. Empieza arriba y con la pila de vuelta vacia.
     */
    void openPage(final Page p, boolean animate) {
        backStack.clear();
        searchOrigin = null;                             // se eligio otro sitio: ya no se vuelve a la pagina de la lupa
        showPage(p, animate, 0);
    }

    /**
     * Solo al rehacer la pantalla (onCreate): devuelve la pagina recien repuesta a la fila que estaba arriba o, si ya no
     * existe, a los pixeles guardados. Antes lo hacia openPage, y un desplazamiento viejo se aplicaba a la pagina que
     * abria despues el engrane del teclado.
     */
    private void restorePagePosition(final Page p) {
        final String rowId = pendingPageRow;
        final int rowOffset = pendingPageRowOffset, px = pendingPageScroll;
        if (rowId == null && px <= 0) return;
        afterPageLayout(new Runnable() {
            @Override public void run() {
                if (openPage != p) return;
                Row r = rowId == null ? null : findRow(p.key, rowId);
                if (r != null && r.view.isShown()) pageScroll.scrollTo(0, Math.max(0, offsetInPage(r.view) + rowOffset));
                else if (px > 0) pageScroll.scrollTo(0, px);
                updatePageChrome();
            }
        });
    }

    /**
     * Abre una pagina desde otra (un enlace): la de origen se apunta con su desplazamiento, y Atras vuelve a ella y
     * al mismo sitio en vez de saltar a la principal.
     */
    void openLinked(Page p, boolean animate) {
        if (openPage != null && openPage != p) backStack.add(new Object[]{openPage, pageScroll.getScrollY()});
        showPage(p, animate, 0);
    }

    /** Pone la pagina en pantalla en ese desplazamiento (no toca la pila de vuelta). */
    private void showPage(final Page p, boolean animate, final int scrollY) {
        buildPage(p);
        if (pageContent.getChildCount() != 1 || pageContent.getChildAt(0) != p.body) {
            pageContent.removeAllViews();
            pageContent.addView(p.body, block(4));
        }
        pageTitle.setText(p.titleRes);
        openPage = p;
        pinnedSection = -1;
        fillPageIndex(p);
        pageView.animate().cancel();
        pageView.setVisibility(View.VISIBLE);
        scroll.setVisibility(View.GONE);
        updateHomeBar();
        if (Build.VERSION.SDK_INT >= 28) pageView.setAccessibilityPaneTitle(getString(p.titleRes));
        if (animate) {
            pageView.setAlpha(0.5f);
            pageView.setTranslationX(px(40));
            pageView.animate().alpha(1f).translationX(0f).setDuration(180).start();
        } else {
            pageView.setAlpha(1f);
            pageView.setTranslationX(0f);
        }
        pageScroll.scrollTo(0, scrollY);
        if (scrollY > 0) {
            afterPageLayout(new Runnable() {             // la pagina recien colocada aun no tiene medidas
                @Override public void run() { if (openPage == p) pageScroll.scrollTo(0, scrollY); }
            });
        }
        updatePageChrome();
        pageTitle.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
    }

    /**
     * Atras (boton o gesto, flecha de la barra): si se llego por un enlace desde otra pagina, vuelve a ella y al punto
     * donde se estaba; si no, a la principal, que reaparece en su sitio con un fundido corto.
     */
    void closePage(boolean animate) {
        if (openPage == null) return;
        if (!backStack.isEmpty()) {
            Object[] prev = backStack.remove(backStack.size() - 1);
            showPage((Page) prev[0], false, (Integer) prev[1]);
            return;
        }
        openPage = null;
        pageView.animate().cancel();
        pageView.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        updateHomeBar();
        if (Build.VERSION.SDK_INT >= 28) pageView.setAccessibilityPaneTitle(null);
        if (animate) {
            scroll.setAlpha(0.6f);
            scroll.animate().alpha(1f).setDuration(160).start();
        } else {
            scroll.setAlpha(1f);
        }
    }

    /** Fila registrada con ese identificador (el nombre del recurso de su titulo) en esa pagina, o null. */
    Row findRow(String pageKey, String id) {
        Page p = pages.get(pageKey);
        if (p == null) return null;
        buildPage(p);
        for (Row r : rows) if (r.page == p && r.id.equals(id)) return r;
        return null;
    }

    /**
     * Lleva al control exacto: abre su pagina, baja hasta el y lo resalta (accesos rapidos, enlaces entre paginas y
     * resultados del buscador usan este mismo camino). Si la fila no existe, abre la pagina arriba.
     */
    void goTo(String pageKey, String rowId) {
        Row r = findRow(pageKey, rowId);
        if (r != null) { showRow(r); return; }
        Page p = pages.get(pageKey);
        if (p == null) return;
        if (openPage == null) openPage(p, true); else openLinked(p, true);
    }

    /**
     * La lupa de una pagina: va a la principal con el buscador listo para escribir. La pagina queda apuntada (con su
     * desplazamiento y su pila): si no era eso lo que se queria, Atras vuelve a ella en vez de salir de la app.
     */
    void searchFromPage() {
        Origin from = openPage == null ? null : new Origin(openPage, pageScroll.getScrollY(), backStack);
        backStack.clear();
        closePage(false);
        searchOrigin = from;
        focusSearch();
    }

    /**
     * Desplazamiento de la principal que deja el buscador a la vista. Si ya se ve sin desplazar (con el teclado elegido
     * va arriba del todo), 0: asi no aparece la barra fina. Si no, lo justo para dejarlo DEBAJO de esa barra, que con
     * la lista desplazada esta a la vista y es opaca: antes se dejaba a 12 px del borde, justo donde ella lo tapaba.
     */
    private int searchScrollY() {
        int viewport = scroll.getHeight() > 0 ? scroll.getHeight() : px(getResources().getConfiguration().screenHeightDp);
        if (searchBox.getBottom() <= viewport / 2) return 0;
        int bar = homeBar != null && homeBar.getHeight() > 0 ? homeBar.getHeight() : px(56);
        return Math.max(0, searchBox.getTop() - bar - px(8));
    }

    /** Lleva la principal hasta el buscador (a la vista, nunca bajo la barra fina), le da el foco y pide el teclado. */
    void focusSearch() {
        if (searchField == null) return;
        if (searchBox.getParent() == homeColumn) scroll.scrollTo(0, searchScrollY());
        searchField.requestFocus();
        searchField.setSelection(searchField.length());
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchField, InputMethodManager.SHOW_IMPLICIT);
    }

    /** Quita el foco del buscador y esconde el teclado del sistema (al tocar un resultado no deben quedarse en medio). */
    private void leaveSearchField() {
        if (searchField != null && searchField.hasFocus()) {
            searchField.clearFocus();
            if (input != null && isPanelOpen()) input.requestFocus();
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && rootFrame != null && rootFrame.getWindowToken() != null) imm.hideSoftInputFromWindow(rootFrame.getWindowToken(), 0);
    }

    /** Pagina abierta, o null en la lista (para pruebas). */
    String openPageKey() { return openPage == null ? null : openPage.key; }

    // ------------------------------------------------------------------ paginas

    /**
     * Aprender Aurebesh: la letra normal en cada tecla (siempre, mientras se aprende o nunca), ver en Aurebesh lo que
     * se escribe y la tabla del alfabeto, con las letras que ya se leen sin ayuda marcadas.
     */
    private void buildLearn(LinearLayout body) {
        LinearLayout g = group(body, R.string.ux_group_alphabet, R.string.nav_ix_help);
        hintSub = text("", 14, secondary, false);
        hintLearned = text("", 13, secondary, false);
        TextView reset = chipButton(R.string.aj_hint_reset, new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Vuelven a verse todas las letras: contadores fuera de las preferencias y de la copia del teclado
                Prefs.get(MainActivity.this).edit().remove(Prefs.HINT_COUNTS).apply();
                if (preview != null) preview.resetHintCounts();
                refreshHintRow();
                Toast.makeText(MainActivity.this, R.string.aj_hint_reset_done, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout resetRow = column();
        resetRow.addView(hintLearned, block(0));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(WRAP, WRAP);
        rp.topMargin = px(8);
        resetRow.addView(reset, rp);
        hintResetRow = resetRow;
        LinearLayout extra = column();
        extra.addView(hintSub, block(0));
        extra.addView(resetRow, block(10));
        chipRow(g, R.string.opt_hints, getString(R.string.aj_hint_mode_sub), hintGroup(), extra);
        refreshHintRow();
        optionRow(g, R.string.immersive_title, R.string.nav_s_immersive, Prefs.STRIP, Prefs.strip(this));
        alphabetCard(group(body, R.string.alphabet_title, R.string.nav_ix_alphabet));
    }

    /** Bajo los chips de la letra normal: la frase de la opcion elegida y, en Aprendiendo, el contador y el boton de volver a verlas. */
    private void refreshHintRow() {
        if (hintSub == null) return;
        String mode = Prefs.hintMode(this);
        hintSub.setText(nameOf(HINT_MODES, HINT_SUBS, mode));
        boolean learning = "learning".equals(mode);
        hintResetRow.setVisibility(learning ? View.VISIBLE : View.GONE);
        java.util.Set<String> letters = learnedHintLetters();
        int done = letters.size();
        hintLearned.setText(getString(R.string.hint_learned_count, done));
        hintLearned.setVisibility(done > 0 ? View.VISIBLE : View.GONE);
        for (AlphabetView v : alphabetMarked) v.setKnown(learning ? letters : null);   // la tabla, al dia con el modo y el reinicio
    }

    /** Tablas del alfabeto que marcan las letras ya aprendidas (las letras y las propias del idioma). */
    private final java.util.List<AlphabetView> alphabetMarked = new java.util.ArrayList<>();

    /**
     * Tabla del alfabeto: las letras en orden alfabetico (con la del idioma del teclado), las letras dobles del
     * Aurebesh, las creadas para el teclado espanol y los numeros; cada grupo con su rotulo.
     */
    private void alphabetCard(LinearLayout parent) {
        LinearLayout col = column();
        col.setPadding(px(12), px(14), px(12), px(14));
        TextView sub = text(getString(R.string.alphabet_sub), 14, secondary, false);
        sub.setPadding(px(6), 0, px(6), 0);
        col.addView(sub, block(0));
        String lang = AppLocale.current(this);
        java.util.Set<String> known = "learning".equals(Prefs.hintMode(this)) ? learnedHintLetters() : null;
        String letters = "abcdefghijklmnopqrstuvwxyz";
        alphabetGroup(col, R.string.alphabet_letters, letters.split(""), known);
        alphabetGroup(col, R.string.alphabet_doubles, Glyphs.DIGRAPHS, null);
        if ("es".equals(lang)) {
            java.util.List<String> extra = new java.util.ArrayList<>();
            extra.add("\u00f1");
            extra.addAll(java.util.Arrays.asList(Glyphs.DIGRAPHS_ES));
            alphabetGroup(col, R.string.alphabet_extra, extra.toArray(new String[0]), known);
        } else if ("de".equals(lang)) {
            alphabetGroup(col, R.string.alphabet_extra, new String[]{"\u00e4", "\u00f6", "\u00fc", "\u00df"}, known);
        }
        alphabetGroup(col, R.string.alphabet_numbers, "1234567890".split(""), null);
        parent.addView(col, block(0));
        register(col, R.string.alphabet_title, getString(R.string.alphabet_title), getString(R.string.alphabet_title) + " " + getString(R.string.alphabet_sub));
    }

    private void alphabetGroup(LinearLayout col, int label, String[] items, java.util.Set<String> known) {
        java.util.List<String> shown = new java.util.ArrayList<>();
        for (String it : items) if (it != null && !it.isEmpty() && Glyphs.glyphKey(it) != null) shown.add(it);
        if (shown.isEmpty()) return;
        TextView t = text(getString(label), 13, secondary, true);
        t.setPadding(px(6), 0, px(6), px(4));
        col.addView(t, block(14));
        AlphabetView v = new AlphabetView(this, shown.toArray(new String[0]), known, ink, secondary, pal.surface2, pal.accentTile);
        if (label == R.string.alphabet_letters || label == R.string.alphabet_extra) alphabetMarked.add(v);
        col.addView(v, block(0));
    }

    /**
     * Idiomas y teclas: idioma (y como escribir en varios a la vez), fila de arriba y simbolos en las teclas, letras
     * dobles y la barra de herramientas (que antes vivia en Estilo, aunque no es un color sino una fila de botones).
     */
    private void buildKeys(LinearLayout body) {
        LinearLayout g = group(body, R.string.nav_group_lang);
        chipRow(g, R.string.top_lang_title, getString(R.string.nav_s_lang), langGroup());
        languagesRow(g);
        g = group(body, R.string.nav_group_keys);
        chipRow(g, R.string.top_row_title, getString(R.string.top_row_sub), topRowGroup());
        optionRow(g, R.string.alt_chars_title, R.string.alt_chars_sub, R.string.alt_chars_hint, Prefs.ALT_CHARS, Prefs.altChars(this));
        g = group(body, R.string.alphabet_doubles, R.string.nav_ix_doubles);
        optionRow(g, R.string.opt_digraphs, R.string.nav_s_digraphs, Prefs.DIGRAPHS, Prefs.digraphs(this));
        optionRow(g, R.string.es_digraphs_title, R.string.es_digraphs_sub, Prefs.DIGRAPHS_ES, Prefs.digraphsEs(this));
        g = group(body, R.string.nav_group_toolbar, R.string.nav_ix_toolbar);
        optionRow(g, R.string.opt_toolbar, R.string.nav_s_toolbar, Prefs.TOOLBAR, Prefs.toolbar(this));
        noteRow(g, R.string.aj_toolbar_icons_note);
    }

    private TextView languagesActive;                    // "Activos ahora: Espanol, English"

    /**
     * "Escribir en varios idiomas": los tres botones de arriba eligen UN idioma para la app y el teclado; tener dos a
     * la vez (y la tecla del globo para pasar de uno a otro) se activa en la pantalla de idiomas de este teclado en los
     * ajustes del telefono, a la que antes no habia forma de llegar desde la app. La fila dice cuales estan activos.
     */
    private void languagesRow(LinearLayout parent) {
        View row = actionRow(parent, R.string.nav_add_lang_title, R.string.nav_add_lang_sub, new View.OnClickListener() {
            @Override public void onClick(View v) { openLanguageSettings(); }
        });
        languagesActive = text("", 14, secondary, true);
        ((LinearLayout) ((ViewGroup) row).getChildAt(0)).addView(languagesActive, block(2));
        refreshLanguages();
    }

    /** Identificador de este teclado para el sistema ("paquete/.AurebeshIME"), o null si aun no esta instalado como tal. */
    private InputMethodInfo ownInputMethod() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return null;
        try {
            for (InputMethodInfo info : imm.getInputMethodList()) if (info.getPackageName().equals(getPackageName())) return info;
        } catch (RuntimeException ignored) {
            // sin lista: no se enseña que idiomas hay activos
        }
        return null;
    }

    /** Pone al dia la linea "Activos ahora" con los idiomas de este teclado encendidos en los ajustes del telefono. */
    private void refreshLanguages() {
        if (languagesActive == null) return;
        StringBuilder names = new StringBuilder();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        InputMethodInfo own = ownInputMethod();
        try {
            if (imm != null && own != null) {
                for (android.view.inputmethod.InputMethodSubtype st : imm.getEnabledInputMethodSubtypeList(own, true)) {
                    String loc = st.getLocale() == null ? "" : st.getLocale();
                    int name = loc.startsWith("en") ? R.string.app_lang_en : loc.startsWith("de") ? R.string.app_lang_de
                            : loc.startsWith("es") ? R.string.app_lang_es : 0;
                    if (name == 0) continue;
                    if (names.length() > 0) names.append(", ");
                    names.append(getString(name));
                }
            }
        } catch (RuntimeException ignored) {
            // el sistema no lo dice: la fila se queda sin esa linea
        }
        languagesActive.setText(getString(R.string.nav_add_lang_active, names.toString()));
        languagesActive.setVisibility(names.length() > 0 ? View.VISIBLE : View.GONE);
    }

    /** Abre la pantalla del sistema donde se encienden los idiomas de este teclado. */
    private void openLanguageSettings() {
        Intent i = new Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS);
        InputMethodInfo own = ownInputMethod();
        if (own != null) i.putExtra(Settings.EXTRA_INPUT_METHOD_ID, own.getId());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (RuntimeException e2) {
                Toast.makeText(this, R.string.nav_add_lang_error, Toast.LENGTH_LONG).show();
            }
        }
    }

    /** Letras que ya se leen sin ayuda en Aprendiendo (40 pulsaciones), segun Prefs.HINT_COUNTS ("letra n" por linea). */
    private java.util.Set<String> learnedHintLetters() {
        java.util.Set<String> out = new java.util.HashSet<>();
        String raw = Prefs.get(this).getString(Prefs.HINT_COUNTS, null);
        if (raw == null) return out;
        for (String line : raw.split("\n")) {
            int cut = line.indexOf(' ');
            if (cut <= 0) continue;
            try {
                if (Integer.parseInt(line.substring(cut + 1).trim()) >= AurebeshKeyboardView.HINT_FADE_TAPS) out.add(line.substring(0, cut));
            } catch (NumberFormatException ignored) {
                // linea corrupta: no cuenta
            }
        }
        return out;
    }

    /** Tema y colores: los temas (automaticos y fijos) y el color de la estela que deja el dedo al deslizar. */
    private void buildStyle(LinearLayout body) {
        themeRow(group(body, R.string.opt_theme, R.string.nav_ix_theme));
        depend(saberRow(group(body, R.string.nav_group_trail, R.string.nav_ix_trail)), Prefs.GLIDE, true, R.string.opt_glide);
    }

    /** Tamano y distribucion: alto, margen inferior, modo (una mano), dividido (con Plegables en pantallas anchas) y la nota del modo de ajuste. */
    private void buildSize(LinearLayout body) {
        LinearLayout g = group(body, R.string.aj_sec_size, R.string.nav_ix_size);
        heightSlider = sliderRow(g, R.string.aj_height, R.string.aj_height_sub, 70, 140, Prefs.heightPct(this), PCT,
                new SliderListener() {
                    @Override public void onLive(int value) { liveHeightPct = value; applyPreviewPrefs(); }
                    @Override public void onSave(int value) {
                        liveHeightPct = 0;
                        Prefs.setHeightPct(MainActivity.this, value);
                        applyPreviewPrefs();
                    }
                });
        chipRow(g, R.string.aj_bottom, getString(R.string.nav_s_bottom), bottomGroup());
        chipRow(g, R.string.nav_hand_title, getString(R.string.nav_s_hand), handGroup());
        g = group(body, R.string.ux_group_split, R.string.nav_ix_split);
        // Antes, en pantalla ancha, un bloque "Plegables" repetia aqui lo mismo que dice la fila de abajo
        splitRows(g);
        g = group(body, 0);
        LinearLayout notes = column();
        notes.setPadding(px(18), px(14), px(18), px(16));
        notes.addView(text(getString(R.string.aj_size_from_keyboard), 14, secondary, false), block(0));
        String which = null;
        if (wide || DeviceInfo.family().startsWith("Galaxy Z Fold")) {
            // En plegables alto, margen y una mano se guardan por pantalla: decir cual se esta ajustando
            which = wide ? getString(R.string.aj_size_screen_inner, DeviceInfo.smallestWidthDp(this))
                    : getString(R.string.aj_size_screen_cover);
            notes.addView(text(which, 14, secondary, true), block(6));
        }
        g.addView(notes, block(0));
        register(notes, R.string.aj_size_from_keyboard, getString(R.string.aj_size_from_keyboard), getString(R.string.aj_size_from_keyboard) + (which == null ? "" : " " + which));
    }

    /** Filas del teclado dividido: modo (con la linea de deteccion de la pantalla) y ancho de las mitades. */
    private void splitRows(LinearLayout parent) {
        int sw = DeviceInfo.smallestWidthDp(this);
        String detected = getString(wide ? R.string.fold_detected_wide : R.string.fold_detected_phone, sw);
        chipRow(parent, R.string.opt_split, getString(R.string.nav_s_split) + "\n" + detected,
                prefGroup(Prefs.SPLIT, "auto", SPLITS, SPLIT_NAMES));
        splitWidthRow = chipRow(parent, R.string.aj_split_width, getString(R.string.aj_split_width_sub),
                prefGroup(Prefs.SPLIT_WIDTH, "normal", SPLIT_WIDTHS, SPLIT_WIDTH_NAMES));
        refreshSplitWidth();
    }

    /** "Ancho de las mitades" solo tiene sentido donde el teclado se divide: pantalla ancha o dividido en Siempre. */
    private void refreshSplitWidth() {
        if (splitWidthRow == null) return;
        boolean show = wide || "on".equals(Prefs.splitPref(this));
        splitWidthRow.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** Escritura inteligente: predictivo, sustitucion, mayusculas, doble espacio, aprendizaje, Star Wars, diccionario y atajos. */
    private void buildSmart(LinearLayout body) {
        LinearLayout g = group(body, R.string.ux_group_correction, R.string.nav_ix_correction);
        optionRow(g, R.string.opt_autocorrect, R.string.nav_s_autocorrect, Prefs.AUTOCORRECT, Prefs.autocorrect(this));
        // Sin sugerencias el teclado no calcula ninguna correccion: la fila lo dice en vez de quedarse encendida sin efecto
        depend(optionRow(g, R.string.aj_auto_replace, R.string.nav_s_auto_replace, Prefs.AUTO_REPLACE, Prefs.autoReplace(this)),
                Prefs.AUTOCORRECT, true, R.string.opt_autocorrect);
        optionRow(g, R.string.aj_auto_caps, R.string.aj_auto_caps_sub, Prefs.AUTO_CAPS, Prefs.autoCaps(this));
        optionRow(g, R.string.opt_double_space, R.string.opt_double_space_sub, Prefs.DOUBLE_SPACE, Prefs.doubleSpace(this));
        g = group(body, R.string.ux_group_dictionary, R.string.nav_ix_dictionary);
        // Lo que se abre (tus palabras, tus atajos), antes que los interruptores: estaba al fondo de la pagina
        learnedTitle = linkRow(g, R.string.aj_learned_title, R.string.nav_s_learned, new View.OnClickListener() {
            @Override public void onClick(View v) { showLearnedDialog(); }
        });
        shortcutsTitle = linkRow(g, R.string.aj_shortcuts_title, R.string.aj_shortcuts_sub, new View.OnClickListener() {
            @Override public void onClick(View v) { showShortcutsDialog(); }
        });
        optionRow(g, R.string.aj_starwars, R.string.nav_s_starwars, Prefs.STARWARS, Prefs.starWars(this));
        optionRow(g, R.string.opt_learn, R.string.nav_s_learn, Prefs.LEARN, Prefs.learn(this));
        depend(chipRow(g, R.string.learn_uses_title, getString(R.string.learn_uses_sub), learnUsesGroup()), Prefs.LEARN, true, R.string.opt_learn);
        refreshCounts();
    }

    /**
     * Sonido, vibracion y gestos. Arriba lo que mas se pide (sonido con su volumen y vibracion con su intensidad, que
     * antes quedaban al fondo), despues deslizar para escribir y el espacio, y al final lo que pasa al pulsar una tecla.
     */
    private void buildTouch(LinearLayout body) {
        LinearLayout g = group(body, R.string.nav_group_sound);
        optionRow(g, R.string.opt_sound, R.string.aj_sound_sub, Prefs.SOUND, Prefs.sound(this));
        depend(customSoundRow(g), Prefs.SOUND, true, R.string.opt_sound);
        volumeSlider = sliderRow(g, R.string.aj_volume, R.string.aj_volume_sub, 0, 100, Prefs.soundVolume(this), PCT,
                new SliderListener() {
                    @Override public void onLive(int value) {
                        KeySound.get(MainActivity.this).setVolume(value);   // se oye una muestra al nivel elegido
                        KeySound.get(MainActivity.this).play(0);
                    }
                    @Override public void onSave(int value) {
                        KeySound.get(MainActivity.this).setVolume(value);
                        Prefs.get(MainActivity.this).edit().putInt(Prefs.SOUND_VOLUME, value).apply();
                    }
                });
        depend((View) volumeSlider.bar.getParent(), Prefs.SOUND, true, R.string.opt_sound);
        g = group(body, R.string.nav_group_vibration);
        optionRow(g, R.string.opt_vibrate, R.string.aj_vibrate_sub, Prefs.VIBRATE, Prefs.vibrate(this));
        depend(chipRow(g, R.string.aj_vibration, getString(R.string.aj_vibration_sub),
                prefGroup(Prefs.VIBRATION, "system", VIBRATIONS, VIBRATION_NAMES)), Prefs.VIBRATE, true, R.string.opt_vibrate);
        g = group(body, R.string.nav_group_glide);
        optionRow(g, R.string.opt_glide, R.string.nav_s_glide, Prefs.GLIDE, Prefs.glide(this));
        chipRow(g, R.string.aj_space_slide, getString(R.string.aj_space_slide_sub),
                prefGroup(Prefs.SPACE_SLIDE, "auto", SPACE_SLIDES, SPACE_SLIDE_NAMES));
        // El color de la estela vive con los temas: el enlace lleva hasta el control en vez de dejarlo por descubrir
        linkTo(g, R.string.nav_trail_link, R.string.nav_trail_link_sub, PAGE_STYLE, "aj_saber");
        g = group(body, R.string.ux_group_press, R.string.nav_ix_press);
        optionRow(g, R.string.aj_preview, R.string.nav_s_preview, Prefs.PREVIEW, Prefs.preview(this));
        chipRow(g, R.string.aj_longpress, getString(R.string.aj_longpress_sub),
                prefGroup(Prefs.LONGPRESS, "medium", LONGPRESSES, LONGPRESS_NAMES));
    }

    /** Portapapeles: que se guarda, el boton para vaciarlo (antes solo estaba en otra pagina) y la fila de capturas de pantalla. */
    private void buildClipboard(LinearLayout body) {
        LinearLayout g = group(body, R.string.nav_group_clip, -1);
        TextView text = text(getString(R.string.nav_s_clip_body), 14, secondary, false);
        text.setPadding(px(18), px(14), px(18), px(14));
        g.addView(text, block(0));
        register(text, R.string.aj_sec_clipboard, getString(R.string.aj_sec_clipboard), getString(R.string.nav_s_clip_body));
        actionRow(g, R.string.nav_clip_clear, R.string.nav_clip_clear_sub, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmClearClipboard(); }
        });
        g = group(body, R.string.nav_group_shots, -1);
        View shots = ScreenshotSettingsRow.build(this, pal);
        g.addView(shots, block(0));
        register(shots, R.string.shots_title, getString(R.string.shots_title), getString(R.string.shots_title) + " " + getString(R.string.nav_s_shots));
    }

    /** Vacia el portapapeles del teclado (con lo fijado) tras confirmar; si ya no hay nada, lo dice. */
    private void confirmClearClipboard() {
        boolean any = false;
        try {
            any = !ClipHistory.items(this).isEmpty();
        } catch (RuntimeException ignored) {
            // sin lista: se pregunta igualmente
            any = true;
        }
        if (!any) {
            Toast.makeText(this, R.string.nav_clip_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        pal.dialog(this)
                .setMessage(R.string.aj_clip_confirm)
                .setPositiveButton(R.string.aj_empty, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        ClipHistory.clear(MainActivity.this, true);
                        refreshDataCard();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Asistente de IA: que hace (y que es opcional) y, debajo, donde se ejecuta con solo el bloque de la opcion
     * elegida (los modelos para el telefono, o los campos del servidor y, plegados tras una fila, los modelos que
     * sigan descargados). Cada bloque se apunta por separado en el buscador; si el del servidor esta oculto, el
     * resultado lleva al boton que lo enseña, y el de los modelos se despliega al llegar.
     */
    private void buildAi(LinearLayout body) {
        LinearLayout intro = column();
        intro.setPadding(px(18), px(16), px(18), px(16));
        intro.addView(text(getString(R.string.ai_intro_title), 16, ink, true), block(0));
        intro.addView(text(getString(R.string.ai_intro_body), 14, secondary, false), block(4));
        group(body, 0).addView(intro, block(0));
        register(intro, R.string.ai_intro_title, getString(R.string.ai_intro_title), getString(R.string.ai_intro_title) + " " + getString(R.string.ai_intro_body));
        aiCard = AiSettingsCard.build(this, pal);
        group(body, 0).addView(aiCard, block(0));
        accessibleRadios(aiCard);
        register(AiSettingsCard.part(aiCard, AiSettingsCard.PART_MODE), R.string.ai_engine, getString(R.string.ai_engine),
                getString(R.string.ai_engine) + " " + getString(R.string.ai_engine_local) + " " + getString(R.string.ai_engine_local_sub)
                        + " " + getString(R.string.ai_engine_remote) + " " + getString(R.string.nav_ai_remote_sub));
        StringBuilder names = new StringBuilder();       // los modelos de la lista, por su nombre
        for (AiModels.Entry e : AiModels.entries(this)) names.append(' ').append(e.name);
        Row models = register(AiSettingsCard.part(aiCard, AiSettingsCard.PART_MODELS), R.string.ai_models_title, getString(R.string.ai_models_title),
                getString(R.string.ai_models_title) + " " + getString(R.string.ai_models_sub) + " " + getString(R.string.ai_download)
                        + " " + getString(R.string.ai_import) + " " + getString(R.string.sum_ai_none) + names);
        if (models != null) {
            // Con servidor propio la lista va plegada tras "Modelos en este telefono": llegar a ella la despliega
            models.alt = AiSettingsCard.part(aiCard, AiSettingsCard.PART_MODELS_TOGGLE);
            models.reveal = new Runnable() {
                @Override public void run() { AiSettingsCard.showModels(aiCard); }
            };
        }
        Row server = register(AiSettingsCard.part(aiCard, AiSettingsCard.PART_SERVER), R.string.ai_server_title, getString(R.string.ai_server_title),
                getString(R.string.ai_server_title) + " " + getString(R.string.ai_server_sub) + " " + getString(R.string.nav_ai_url_label)
                        + " " + getString(R.string.nav_ai_key_label) + " " + getString(R.string.nav_ai_model_label) + " " + getString(R.string.ai_test));
        if (server != null) server.alt = AiSettingsCard.part(aiCard, AiSettingsCard.PART_REMOTE_ROW);
    }

    /**
     * Ayuda, en una pantalla: las preguntas de quien llega, plegadas (solo se ve la pregunta; al tocarla, la
     * respuesta), los trucos del teclado tras una fila que los despliega y, al final, "Acerca de" con la version, la
     * compatibilidad y las licencias. Antes todo iba abierto y media seis pantallas y media.
     */
    private void buildHelp(LinearLayout body) {
        LinearLayout g = group(body, R.string.faq_group, R.string.nav_ix_faq);
        faqRow(g, R.string.faq_what_q, R.string.faq_what_a, R.string.faq_what_keys);
        LinearLayout back = faqRow(g, R.string.faq_back_q, R.string.faq_back_a, R.string.faq_back_keys);
        TextView switchNow = chipButton(R.string.faq_back_button, showPicker);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(WRAP, WRAP);
        sp.topMargin = px(10);
        back.addView(switchNow, sp);
        faqRow(g, R.string.faq_remove_q, R.string.faq_remove_a, R.string.faq_remove_keys);
        faqRow(g, R.string.safe_title, R.string.safe_body, R.string.faq_safe_keys);
        faqRow(g, R.string.faq_warn_q, R.string.faq_warn_a, R.string.faq_warn_keys);
        faqRow(g, R.string.faq_flip_q, R.string.top_status_cover, R.string.kw_flip);
        g = group(body, R.string.help_tricks_group, R.string.nav_ix_tricks);
        linkTo(g, R.string.alphabet_title, R.string.alphabet_sub, PAGE_LEARN, "alphabet_title");
        tricksRow(g);
        g = group(body, R.string.about_group, R.string.nav_ix_about);
        aboutRow(g, getString(R.string.about_version, getString(R.string.version)),
                getString(DeviceInfo.optimized() ? R.string.footer_compat_ok : R.string.footer_compat_other, DeviceInfo.label()));
        aboutRow(g, getString(R.string.cat_privacy), getString(R.string.about_privacy));
        aboutRow(g, null, getString(R.string.credits));
    }

    /** Despliega los trucos (el buscador lo pide antes de bajar hasta uno). */
    private final Runnable showTricks = new Runnable() {
        @Override public void run() { setTricksOpen(true); }
    };

    /** Fila "Ver los N trucos" y, debajo y plegados, los trucos: gesto arriba, resultado debajo. */
    private void tricksRow(LinearLayout parent) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(56));
        row.setPadding(px(18), px(12), px(14), px(12));
        row.setBackground(ripple(0x00000000));
        LinearLayout col = column();
        tricksToggle = text("", 16, ink, false);
        col.addView(tricksToggle, block(0));
        col.addView(text(getString(R.string.nav_tricks_row_sub), 14, secondary, false), block(2));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        final ImageView chevron = iconView(UiIcons.CHEVRON_DOWN, secondary, 22);
        row.addView(chevron, new LinearLayout.LayoutParams(px(24), px(24)));
        row.setTag(chevron);
        a11y(row, Button.class, false, null);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTricksOpen(tricksBox.getVisibility() != View.VISIBLE); }
        });
        parent.addView(row, block(0));
        register(row, R.string.nav_tricks_row, getString(R.string.help_tricks_group), getString(R.string.help_tricks_group) + " " + getString(R.string.nav_tricks_row_sub));
        tricksBox = column();
        tricksBox.setVisibility(View.GONE);
        parent.addView(tricksBox, block(0));
        tricksBox.addView(dividerLine());
        for (int i = 0; i < GESTURES.length; i += 2) gestureRow(tricksBox, GESTURES[i], GESTURES[i + 1]);
        setTricksOpen(false);
    }

    private void setTricksOpen(boolean open) {
        if (tricksBox == null) return;
        tricksBox.setVisibility(open ? View.VISIBLE : View.GONE);
        tricksToggle.setText(open ? getString(R.string.nav_tricks_hide) : getString(R.string.nav_tricks_row, GESTURES.length / 2));
        View row = (View) tricksToggle.getParent().getParent();
        ((ImageView) row.getTag()).setImageDrawable(UiIcons.drawable(open ? UiIcons.CHEVRON_UP : UiIcons.CHEVRON_DOWN, secondary, px(22)));
        row.setContentDescription(tricksToggle.getText());
    }

    /** Fila de enlace a un control de otra pagina: lo abre, baja hasta el y lo resalta. No se apunta en el buscador (ya esta el control). */
    private View linkTo(LinearLayout parent, int title, int sub, final String pageKey, final String rowId) {
        Page was = building;
        building = null;                                 // actionRow no la registra
        View row = actionRow(parent, title, sub, new View.OnClickListener() {
            @Override public void onClick(View v) { goTo(pageKey, rowId); }
        });
        building = was;
        return row;
    }

    /** Fila que depende de un interruptor: su vista, la clave del interruptor y la nota "Primero activa…". */
    private static final class Dependent {
        final View view;
        final TextView title, note;                      // el titulo de la fila (se queda legible) y la nota de debajo
        final String key;
        Dependent(View view, TextView title, TextView note, String key) { this.view = view; this.title = title; this.note = note; this.key = key; }
    }
    private final java.util.List<Dependent> dependents = new java.util.ArrayList<>();

    /**
     * Marca una fila como dependiente de un interruptor: con el apagado, la fila se atenua, deja de responder y debajo
     * dice que hay que activar antes (p. ej. el volumen sin sonido, o la correccion automatica sin sugerencias). Antes
     * seguian pareciendo activas aunque no hicieran nada. El titulo no se atenua con el resto (pasa al color de los
     * textos secundarios): es lo que dice QUE ajuste no responde, y al 42 % no se leia en cinco de los ocho temas. Y
     * cada control de la fila añade el motivo a lo que dice el lector de pantalla, que lo lee antes que la nota.
     */
    private View depend(View row, String parentKey, boolean unused, int parentTitle) {
        if (row == null || !(row.getParent() instanceof LinearLayout)) return row;
        LinearLayout parent = (LinearLayout) row.getParent();
        TextView note = text(getString(R.string.nav_needs, getString(parentTitle)), 13, secondary, false);
        note.setPadding(px(18), 0, px(18), px(12));
        note.setVisibility(View.GONE);
        parent.addView(note, parent.indexOfChild(row) + 1, block(0));
        dependents.add(new Dependent(row, firstTitle(row), note, parentKey));
        return row;
    }

    /** El titulo de una fila: su primer texto que no es un boton ni un interruptor. */
    private static TextView firstTitle(View v) {
        if (v instanceof TextView) return v instanceof Button || v.hasOnClickListeners() ? null : (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = firstTitle(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }

    /** Opacidad para todo lo de una fila menos {@code keep} (su titulo): va a cada pieza que no lo contiene. */
    private static void dim(View v, View keep, float alpha) {
        boolean holds = false;
        for (View p = keep; p != null && !holds; p = p.getParent() instanceof View ? (View) p.getParent() : null) holds = p == v;
        v.setAlpha(holds ? 1f : alpha);
        if (holds && v != keep && v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dim(g.getChildAt(i), keep, alpha);
        }
    }

    /**
     * Lo que oye quien usa un lector de pantalla en una fila que no responde: cada control suyo (interruptor, botones,
     * deslizador) añade el motivo a su descripcion; con {@code reason} null vuelve a decir lo de siempre.
     */
    private static void explain(View v, CharSequence reason) {
        boolean control = v instanceof CompoundButton || v instanceof SeekBar
                || (v.hasOnClickListeners() && (v instanceof TextView || v.getContentDescription() != null));
        if (control) {
            Object saved = v.getTag(R.string.nav_needs);       // la descripcion de siempre, mientras lleva el motivo
            if (reason != null) {
                CharSequence base = saved instanceof CharSequence[] ? ((CharSequence[]) saved)[0] : v.getContentDescription();
                if (!(saved instanceof CharSequence[])) v.setTag(R.string.nav_needs, new CharSequence[]{base});
                String said = base != null ? base.toString() : v instanceof TextView ? ((TextView) v).getText().toString() : "";
                v.setContentDescription(said + (said.isEmpty() ? "" : said.endsWith(".") ? " " : ". ") + reason);
            } else if (saved instanceof CharSequence[]) {
                v.setContentDescription(((CharSequence[]) saved)[0]);
                v.setTag(R.string.nav_needs, null);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) explain(g.getChildAt(i), reason);
        }
    }

    private boolean prefOn(String key) {
        switch (key) {
            case Prefs.SOUND: return Prefs.sound(this);
            case Prefs.VIBRATE: return Prefs.vibrate(this);
            case Prefs.GLIDE: return Prefs.glide(this);
            case Prefs.LEARN: return Prefs.learn(this);
            case Prefs.AUTOCORRECT: return Prefs.autocorrect(this);
            case Prefs.AUTO_REPLACE: return Prefs.autoReplace(this);
            case Prefs.AUTO_CAPS: return Prefs.autoCaps(this);
            case Prefs.DOUBLE_SPACE: return Prefs.doubleSpace(this);
            case Prefs.STARWARS: return Prefs.starWars(this);
            case Prefs.PREVIEW: return Prefs.preview(this);
            case Prefs.TOOLBAR: return Prefs.toolbar(this);
            case Prefs.STRIP: return Prefs.strip(this);
            case Prefs.DIGRAPHS: return Prefs.digraphs(this);
            case Prefs.DIGRAPHS_ES: return Prefs.digraphsEs(this);
            case Prefs.ALT_CHARS: return Prefs.altChars(this);
            default: return Prefs.get(this).getBoolean(key, true);
        }
    }

    /** Atenua y bloquea (o reactiva) cada fila dependiente segun su interruptor. */
    private void refreshDependents() {
        for (Dependent d : dependents) {
            boolean on = prefOn(d.key);
            dim(d.view, d.title, on ? 1f : 0.42f);
            if (d.title != null) d.title.setTextColor(on ? ink : secondary);
            setEnabledDeep(d.view, on);
            d.note.setVisibility(on ? View.GONE : View.VISIBLE);
            explain(d.view, on ? null : d.note.getText());
        }
    }

    private static void setEnabledDeep(View v, boolean enabled) {
        v.setEnabled(enabled);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setEnabledDeep(g.getChildAt(i), enabled);
        }
    }

    /** Bloque de "Acerca de": titulo opcional y texto pequeno. */
    private void aboutRow(LinearLayout parent, String title, String body) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(12), px(18), px(14));
        if (title != null) col.addView(text(title, 15, ink, false), block(0));
        col.addView(text(body, 13, secondary, false), block(title != null ? 2 : 0));
        parent.addView(col, block(0));
        register(col, title != null ? title : getString(R.string.about_group), (title != null ? title + " " : "") + body);
    }

    /** Parejas gesto / resultado de "Trucos del teclado", en Ayuda. */
    private static final int[] GESTURES = {
            R.string.gesture_accent, R.string.gesture_accent_result,
            R.string.gesture_enye, R.string.gesture_enye_result,
            R.string.gesture_marks, R.string.gesture_marks_result,              // mantener el punto
            R.string.aj_gesture_comma, R.string.aj_gesture_comma_result,
            R.string.gesture_caps, R.string.gesture_caps_result,
            R.string.aj_gesture_shift_hold, R.string.aj_gesture_shift_hold_result,
            R.string.aj_gesture_delete_hold, R.string.aj_gesture_delete_hold_result,
            R.string.gesture_symbols, R.string.gesture_symbols_result,
            R.string.aj_gesture_space, R.string.aj_gesture_space_result,
            R.string.gesture_picker, R.string.gesture_picker_result,
            R.string.gesture_switch, R.string.gesture_switch_result,
            R.string.gesture_glide, R.string.gesture_glide_result,
            R.string.gesture_emoji, R.string.gesture_emoji_result,
            R.string.gesture_clipboard, R.string.gesture_clipboard_result,
            R.string.gesture_ai, R.string.gesture_ai_result,
            R.string.gesture_gear, R.string.gesture_gear_result,
            R.string.aj_gesture_resize, R.string.aj_gesture_resize_result,
            R.string.aj_gesture_hide, R.string.aj_gesture_hide_result};

    /**
     * Fila "Sable de luz": un chip por color (circulo del color + nombre), solo el color. La copia del teclado
     * cambia la estela al instante. En telefonos, dos filas de tres.
     */
    private View saberRow(LinearLayout parent) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(14), px(18), px(16));
        col.addView(text(getString(R.string.aj_saber), 16, ink, false), block(0));
        col.addView(text(getString(R.string.aj_saber_sub), 14, secondary, false), block(2));
        int n = Prefs.SABERS.length;
        int perRow = contentWidth - px(36) >= px(104) * n ? n : (n + 1) / 2;
        StringBuilder searchable = new StringBuilder(getString(R.string.aj_saber)).append(' ').append(getString(R.string.aj_saber_sub));
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                col.addView(row, block(i == 0 ? 10 : 8));
            }
            final String id = Prefs.SABERS[i];
            String name = getString(SABER_NAMES[i]);
            searchable.append(' ').append(name);
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(px(48));
            chip.setPadding(px(8), px(9), px(10), px(9));
            View dot = new View(this);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(Prefs.SABER_ARGB[i]);
            circle.setStroke(Math.max(1, px(1)), 0x33000000);
            dot.setBackground(circle);
            chip.addView(dot, new LinearLayout.LayoutParams(px(14), px(14)));
            TextView label = text(name, 13, ink, true);
            label.setMaxLines(1);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            lp.leftMargin = px(6);
            chip.addView(label, lp);
            chip.setTag(label);
            chip.setContentDescription(name);
            a11y(chip, RadioButton.class, true, null);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.get(MainActivity.this).edit().putString(Prefs.SABER, id).apply();
                    refreshSaber();
                    applyPreviewPrefs();
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            if (i % perRow > 0) cp.leftMargin = px(8);
            row.addView(chip, cp);
            saberChips.add(chip);
        }
        for (int i = n; i % perRow != 0; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1f));
        refreshSaber();
        parent.addView(col, block(0));
        register(col, R.string.aj_saber, getString(R.string.aj_saber), searchable.toString());
        return col;
    }

    /** Marca el chip del sable guardado (tambien si lo cambio el IME). */
    private void refreshSaber() {
        if (saberChips.isEmpty()) return;
        String cur = Prefs.saber(this);
        for (int i = 0; i < saberChips.size(); i++) {
            View chip = saberChips.get(i);
            boolean sel = Prefs.SABERS[i].equals(cur);
            chip.setSelected(sel);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(sel ? pal.accent : pal.surface2);
            bg.setCornerRadius(px(12));
            chip.setBackground(bg);
            ((TextView) chip.getTag()).setTextColor(sel ? pal.onAccent : ink);
        }
    }

    // ------------------------------------------------------------------ Privacidad y datos

    /**
     * Claves que "Restablecer ajustes" devuelve a fabrica (y las que viajan en "Exportar ajustes"). Lista blanca
     * explicita: nunca el diccionario personal, las candidatas, los atajos, los pares, el portapapeles, los emojis
     * recientes, las claves ai_* ni el sonido personalizado. "dark_theme" es el tema oscuro antiguo (Prefs lo migra);
     * NUMBERS es el interruptor antiguo de la fila de numeros, que TOP_ROW sustituye (se mantiene en paralelo).
     */
    static final String[] RESET_KEYS = {Prefs.HINTS, Prefs.HINT_MODE, Prefs.VIBRATE, Prefs.DIGRAPHS, Prefs.STRIP,
            Prefs.THEME, "dark_theme", Prefs.NUMBERS, Prefs.TOP_ROW, Prefs.SOUND, Prefs.HEIGHT, Prefs.HEIGHT_PCT, Prefs.HEIGHT_PCT + "_wide",
            Prefs.BOTTOM_DP, Prefs.BOTTOM_DP + "_wide", Prefs.AUTOCORRECT, Prefs.AUTO_REPLACE, Prefs.AUTO_CAPS, Prefs.PREVIEW,
            Prefs.HAND, Prefs.HAND + "_wide", Prefs.HAND_LAST, Prefs.TOOLBAR, Prefs.TOOLBAR_ITEMS, Prefs.LEARN,
            Prefs.DOUBLE_SPACE, Prefs.GLIDE, Prefs.SCREENSHOTS, Prefs.APP_LANG, Prefs.KEYBOARD_LANG, Prefs.SPACE_SLIDE,
            Prefs.LONGPRESS, Prefs.VIBRATION, Prefs.SOUND_VOLUME, Prefs.SPLIT, Prefs.SPLIT_WIDTH, Prefs.SABER, Prefs.STARWARS,
            Prefs.ALT_CHARS, Prefs.LEARN_USES, Prefs.DIGRAPHS_ES};

    /** Claves del servidor propio: solo se exportan con la casilla marcada (la clave nunca sin ella). */
    private static final String[] REMOTE_KEYS = {AiModels.MODE, AiModels.REMOTE_URL, AiModels.REMOTE_MODEL, AiModels.REMOTE_KEY};

    static final int TYPE_NONE = 0, TYPE_BOOL = 1, TYPE_INT = 2, TYPE_STRING = 3;

    /** Tipo que debe tener cada clave al importar (lo que no esta en la lista blanca no se importa). */
    static int keyType(String key) {
        if (key == null) return TYPE_NONE;
        switch (key) {
            case Prefs.HINTS: case Prefs.VIBRATE: case Prefs.DIGRAPHS: case Prefs.STRIP: case "dark_theme": case Prefs.NUMBERS:
            case Prefs.SOUND: case Prefs.AUTOCORRECT: case Prefs.AUTO_REPLACE: case Prefs.AUTO_CAPS: case Prefs.PREVIEW:
            case Prefs.TOOLBAR: case Prefs.LEARN: case Prefs.DOUBLE_SPACE: case Prefs.GLIDE: case Prefs.SCREENSHOTS:
            case Prefs.STARWARS: case Prefs.ALT_CHARS: case Prefs.DIGRAPHS_ES:
                return TYPE_BOOL;
            case Prefs.SOUND_VOLUME: case Prefs.LEARN_USES:
                return TYPE_INT;
            case Prefs.HINT_MODE: case Prefs.THEME: case Prefs.HEIGHT: case Prefs.HAND: case Prefs.HAND_LAST:
            case Prefs.TOOLBAR_ITEMS: case Prefs.APP_LANG: case Prefs.KEYBOARD_LANG: case Prefs.SPACE_SLIDE:
            case Prefs.LONGPRESS: case Prefs.VIBRATION: case Prefs.SPLIT: case Prefs.SPLIT_WIDTH: case Prefs.SABER: case Prefs.TOP_ROW:
            case AiModels.MODE: case AiModels.REMOTE_URL: case AiModels.REMOTE_MODEL: case AiModels.REMOTE_KEY:
                return TYPE_STRING;
            default:
                if (key.equals(Prefs.HEIGHT_PCT) || key.equals(Prefs.HEIGHT_PCT + "_wide")
                        || key.equals(Prefs.BOTTOM_DP) || key.equals(Prefs.BOTTOM_DP + "_wide")) return TYPE_INT;
                if (key.equals(Prefs.HAND + "_wide")) return TYPE_STRING;
                return TYPE_NONE;
        }
    }

    private static boolean inList(String[] list, String key) {
        for (String k : list) if (k.equals(key)) return true;
        return false;
    }

    /**
     * Respaldo y privacidad. Arriba, la nota de que nada sale del telefono y el respaldo (exportar e importar: lo que se
     * viene a buscar y antes quedaba al fondo); despues lo que hay guardado en el telefono con su boton y, al final,
     * borrar y restablecer en su propia tarjeta.
     */
    private void buildPrivacy(LinearLayout body) {
        // Lo primero, lo que tranquiliza: nada sale del telefono (en una tarjeta corta); debajo, el respaldo
        LinearLayout g = group(body, 0);
        LinearLayout safe = column();
        safe.setPadding(px(18), px(16), px(18), px(16));
        safe.addView(text(getString(R.string.privacy_safe_title), 16, ink, true), block(0));
        safe.addView(text(getString(R.string.privacy_safe_body), 14, secondary, false), block(4));
        g.addView(safe, block(0));
        register(safe, R.string.privacy_safe_title, getString(R.string.privacy_safe_title), getString(R.string.privacy_safe_title) + " " + getString(R.string.privacy_safe_body));
        g = group(body, R.string.nav_group_backup, R.string.nav_ix_backup);
        actionRow(g, R.string.aj_export_settings, R.string.nav_s_export, new View.OnClickListener() {
            @Override public void onClick(View v) { askExportSettings(); }
        });
        actionRow(g, R.string.aj_import_settings, R.string.nav_s_import, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
                startPicker(i, IMPORT_SETTINGS);
            }
        });
        dataCard(group(body, R.string.aj_data_title, R.string.nav_ix_data));
        g = group(body, R.string.nav_group_delete, R.string.nav_ix_delete);
        actionRow(g, R.string.aj_wipe, R.string.aj_wipe_sub, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmWipe(); }
        });
        actionRow(g, R.string.aj_reset, R.string.aj_reset_sub, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmReset(); }
        });
    }

    /** Fila pulsable con titulo, subtitulo y ›. */
    private View actionRow(LinearLayout parent, int title, int sub, View.OnClickListener onClick) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(56));
        row.setPadding(px(18), px(12), px(14), px(12));
        row.setBackground(ripple(0x00000000));
        LinearLayout col = column();
        col.addView(text(getString(title), 16, ink, false), block(0));
        col.addView(text(getString(sub), 14, secondary, false), block(2));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
        row.setOnClickListener(onClick);
        a11y(row, Button.class, false, null);
        parent.addView(row, block(0));
        register(row, title, getString(title), getString(title) + " " + getString(sub));
        return row;
    }

    private void confirmReset() {
        pal.dialog(this)
                .setTitle(R.string.aj_reset)
                .setMessage(R.string.aj_reset_confirm)
                .setPositiveButton(R.string.aj_reset, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        resetSettings();
                        Toast.makeText(MainActivity.this, R.string.aj_reset_done, Toast.LENGTH_SHORT).show();
                        requestRecreate();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Quita de las preferencias solo las claves de la lista blanca; devuelve cuantas habia. */
    int resetSettings() {
        SharedPreferences p = Prefs.get(this);
        SharedPreferences.Editor e = p.edit();
        int n = 0;
        for (String k : RESET_KEYS) {
            if (p.contains(k)) { e.remove(k); n++; }
        }
        e.apply();
        return n;
    }

    private void confirmWipe() {
        pal.dialog(this)
                .setTitle(R.string.aj_wipe)
                .setMessage(R.string.aj_wipe_confirm)
                .setPositiveButton(R.string.aj_wipe_action, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        wipePersonalData();
                        Toast.makeText(MainActivity.this, R.string.aj_wipe_done, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Borra lo personal: diccionario y candidatas, pares, portapapeles (con fijados), emojis recientes y atajos. Los ajustes se quedan. */
    void wipePersonalData() {
        Prefs.clearLearnedWords(this);
        Prefs.clearCandidates(this);
        Learning.clear(this);                       // tambien los candidatos pendientes del diccionario personal
        Bigrams.forget(this);
        ClipHistory.clear(this, true);
        Prefs.get(this).edit().remove(Prefs.EMOJI_RECENT).remove(Prefs.SHORTCUTS).apply();
        refreshCounts();
        refreshDataCard();
    }

    /**
     * Tarjeta "Datos en este telefono": portapapeles (Vaciar), diccionario personal (Ver), modelos (Ver) y sonido
     * personalizado (Quitar), con la linea "Nada de esto sale del telefono". Los tamanos los calcula refreshDataCard.
     */
    private void dataCard(LinearLayout parent) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(4), px(18), px(16));
        dataClip = text("", 14, ink, false);
        dataClipButton = dataLine(col, dataClip, R.string.aj_empty, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pal.dialog(MainActivity.this)
                        .setMessage(R.string.aj_clip_confirm)
                        .setPositiveButton(R.string.aj_empty, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                ClipHistory.clear(MainActivity.this, true);
                                refreshDataCard();
                            }
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        dataDict = text("", 14, ink, false);
        dataLine(col, dataDict, R.string.aj_view, new View.OnClickListener() {
            @Override public void onClick(View v) { showLearnedDialog(); }
        });
        dataModels = text("", 14, ink, false);
        dataLine(col, dataModels, R.string.aj_view, new View.OnClickListener() {
            // Hasta la lista de modelos, desplegada aunque el motor sea el servidor propio; Atras vuelve a esta pagina
            @Override public void onClick(View v) { goTo(PAGE_AI, "ai_models_title"); }
        });
        dataSound = text("", 14, ink, false);
        dataSoundButton = dataLine(col, dataSound, R.string.aj_remove_sound, new View.OnClickListener() {
            @Override public void onClick(View v) { removeCustomSound(); }
        });
        TextView local = text(getString(R.string.aj_data_local), 14, secondary, true);
        col.addView(local, block(10));
        parent.addView(col, block(0));
        register(col, R.string.aj_data_title, getString(R.string.aj_data_title), getString(R.string.aj_data_title) + " " + getString(R.string.aj_data_clip, 0, "")
                + " " + getString(R.string.aj_data_dict, 0, 0) + " " + getString(R.string.aj_data_models, 0, "")
                + " " + getString(R.string.aj_data_sound, "") + " " + getString(R.string.aj_data_local));
    }

    /** Una linea de la tarjeta de datos: texto a la izquierda y un boton de chip a la derecha. Devuelve el boton. */
    private View dataLine(LinearLayout col, TextView label, int action, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView button = chipButton(action, onClick);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(WRAP, WRAP);
        bp.leftMargin = px(10);
        row.addView(button, bp);
        col.addView(row, block(10));
        return button;
    }

    /** "1,2 KB", "352 MB"... (0 = nada). */
    static String sizeText(long bytes) {
        if (bytes <= 0) return "0 KB";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0);
        return AiModels.sizeLabel(bytes);
    }

    /** Cuenta y mide en un hilo corto lo guardado en el telefono y lo pinta al volver al principal. */
    private void refreshDataCard() {
        if (dataClip == null) return;
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                int clips = 0;
                long clipBytes = 0;
                try {
                    for (ClipHistory.Entry e : ClipHistory.items(app)) {
                        clips++;
                        if (e.isImage()) { java.io.File f = e.file(); if (f != null) clipBytes += f.length(); }
                        else if (e.text != null) clipBytes += e.text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                    }
                } catch (RuntimeException ignored) { }
                int words = Prefs.learnedWords(app).size();
                int pairs = Bigrams.userPairCount(app);
                int models = 0;
                long modelBytes = 0;
                for (AiModels.Entry e : AiModels.entries(app)) {
                    if (e.installed) { models++; modelBytes += e.size; }
                }
                java.io.File soundFile = new java.io.File(app.getFilesDir(), KeySound.FILE);
                String sound = Prefs.customSound(app);
                final String clipText = getString(R.string.aj_data_clip, clips, sizeText(clipBytes));
                final String dictText = getString(R.string.aj_data_dict, words, pairs);
                final String modelText = getString(R.string.aj_data_models, models, sizeText(modelBytes));
                final String soundText = getString(R.string.aj_data_sound, sound == null ? getString(R.string.aj_data_sound_none)
                        : sound + " · " + sizeText(soundFile.length()));
                final boolean hasClips = clips > 0, hasSound = sound != null;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed() || dataClip == null) return;
                        dataClip.setText(clipText);
                        dataDict.setText(dictText);
                        dataModels.setText(modelText);
                        dataSound.setText(soundText);
                        dataClipButton.setVisibility(hasClips ? View.VISIBLE : View.INVISIBLE);
                        dataSoundButton.setVisibility(hasSound ? View.VISIBLE : View.INVISIBLE);
                    }
                });
            }
        }, "aurebesh-datos").start();
    }

    private void removeCustomSound() {
        new java.io.File(getFilesDir(), KeySound.FILE).delete();
        Prefs.get(this).edit().remove(Prefs.CUSTOM_SOUND).apply();
        KeySound.get(this).reload(this);
        refreshSoundRow();
        refreshDataCard();
    }

    /** Pregunta si incluir el servidor propio (URL, modelo y clave) y abre el selector para guardar el JSON. */
    private void askExportSettings() {
        final CheckBox include = new CheckBox(this);
        include.setText(R.string.aj_export_include_key);
        include.setTextColor(ink);
        include.setChecked(false);
        include.setButtonTintList(pal.accentTint());
        LinearLayout box = column();
        box.setPadding(px(20), px(8), px(20), 0);
        box.addView(text(getString(R.string.aj_export_settings_sub), 14, secondary, false), block(0));
        box.addView(include, block(10));
        pal.dialog(this)
                .setTitle(R.string.aj_export_settings)
                .setView(box)
                .setPositiveButton(R.string.aj_export, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        exportIncludeKey = include.isChecked();
                        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.setType("application/json");
                        i.putExtra(Intent.EXTRA_TITLE, "aurebesh-ajustes.json");
                        startPicker(i, EXPORT_SETTINGS);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void startPicker(Intent i, int code) {
        try {
            startActivityForResult(i, code);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, R.string.aj_file_error, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * JSON con los ajustes de la lista blanca (con su tipo), los atajos, el diccionario personal y los pares
     * aprendidos. El servidor propio (URL, modelo y clave) solo con {@code includeRemote}.
     */
    String exportJson(boolean includeRemote) {
        JSONObject out = new JSONObject();
        try {
            out.put("app", EXPORT_APP);
            out.put("format", EXPORT_FORMAT);
            out.put("exported", System.currentTimeMillis());
            JSONObject settings = new JSONObject();
            for (java.util.Map.Entry<String, ?> e : Prefs.get(this).getAll().entrySet()) {
                String k = e.getKey();
                Object v = e.getValue();
                boolean allowed = inList(RESET_KEYS, k) || (includeRemote && inList(REMOTE_KEYS, k));
                if (!allowed || v == null) continue;
                if (v instanceof Boolean || v instanceof Integer || v instanceof String) settings.put(k, v);
            }
            out.put("settings", settings);
            JSONObject shortcuts = new JSONObject();
            for (java.util.Map.Entry<String, String> e : Prefs.shortcuts(this).entrySet()) shortcuts.put(e.getKey(), e.getValue());
            out.put("shortcuts", shortcuts);
            JSONArray learned = new JSONArray();
            for (String w : learnedList()) learned.put(w);
            out.put("learned", learned);
            JSONArray pairs = new JSONArray();
            Bigrams.flush(this);
            for (String line : Bigrams.store(this).getString(Bigrams.PREF_KEY, "").split("\n")) {
                if (!line.isEmpty()) pairs.put(line);
            }
            out.put("pairs", pairs);
            return out.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }

    /**
     * Aplica un JSON exportado por esta app: solo claves de la lista blanca con el tipo esperado (enteros dentro de
     * su rango), atajos validos, palabras del diccionario y pares "previa palabra n". Devuelve cuantos ajustes
     * entraron, o -1 si el archivo no es una exportacion de este teclado.
     */
    int importJson(String raw) {
        JSONObject in;
        try {
            in = new JSONObject(raw);
        } catch (JSONException e) {
            return -1;
        }
        if (!EXPORT_APP.equals(in.optString("app")) || !in.has("settings")) return -1;
        JSONObject settings = in.optJSONObject("settings");
        if (settings == null) return -1;
        SharedPreferences.Editor e = Prefs.get(this).edit();
        int n = 0;
        java.util.Iterator<String> keys = settings.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = settings.opt(k);
            switch (keyType(k)) {
                case TYPE_BOOL:
                    if (v instanceof Boolean) { e.putBoolean(k, (Boolean) v); n++; }
                    break;
                case TYPE_INT:
                    if (v instanceof Integer) {
                        int i = (Integer) v;
                        if (k.startsWith(Prefs.HEIGHT_PCT)) i = Prefs.clamp(i, 70, 140);
                        else if (k.startsWith(Prefs.BOTTOM_DP)) i = Prefs.clamp(i, 0, 40);
                        else if (k.equals(Prefs.LEARN_USES)) i = i == 2 || i == 5 ? i : 3;
                        else i = Prefs.clamp(i, 0, 100);
                        e.putInt(k, i);
                        n++;
                    }
                    break;
                case TYPE_STRING:
                    if (v instanceof String && ((String) v).length() <= 500) {
                        String sv = (String) v;
                        // El tema solo si es uno de los fijos o un automatico: un id desconocido no se importa
                        if (k.equals(Prefs.THEME) && !Themes.isAuto(sv) && !Themes.byId(sv).id.equals(sv)) break;
                        e.putString(k, sv);
                        n++;
                    }
                    break;
                default:
                    break;   // clave desconocida: no se importa
            }
        }
        e.apply();
        // Archivo anterior a la 2.9.2: su direccion de servidor sin esquema se hablaba por http y asi se queda
        if (in.optInt("format", 1) < 3 && settings.has(AiModels.REMOTE_URL)) Prefs.keepHttp(this);
        JSONObject shortcuts = in.optJSONObject("shortcuts");
        if (shortcuts != null) {
            java.util.Iterator<String> sk = shortcuts.keys();
            while (sk.hasNext()) {
                String k = sk.next();
                String x = shortcuts.optString(k, null);
                if (validShortcutKey(k) && x != null && !x.isEmpty()) Prefs.addShortcut(this, k, x);
            }
        }
        JSONArray learned = in.optJSONArray("learned");
        if (learned != null) {
            for (int i = learned.length() - 1; i >= 0; i--) {   // de atras adelante: la primera del archivo queda la mas reciente
                String w = learned.optString(i, null);
                if (w != null) Prefs.addLearnedWord(this, w);
            }
            // Archivo de una version anterior: fuera las palabras juntas y los apodos que la 2.9 trae de fabrica (alli se
            // aprendian porque el corrector las cambiaba; aprendidas, ni se separan ni toman su mayuscula)
            if (in.optInt("format", 1) < 2) Prefs.dropNewIn29(this);
        }
        JSONArray pairs = in.optJSONArray("pairs");
        if (pairs != null && pairs.length() > 0) mergePairs(pairs);
        return n;
    }

    /** Suma pares "previa palabra n" a los aprendidos (se queda el mayor contador) y hace que Bigrams los relea. */
    private void mergePairs(JSONArray pairs) {
        Bigrams.flush(this);
        java.util.LinkedHashMap<String, Integer> all = new java.util.LinkedHashMap<>();
        for (String line : Bigrams.store(this).getString(Bigrams.PREF_KEY, "").split("\n")) {
            int sp = line.lastIndexOf(' ');
            if (sp <= 0) continue;
            try { all.put(line.substring(0, sp), Integer.parseInt(line.substring(sp + 1))); } catch (NumberFormatException ignored) { }
        }
        for (int i = 0; i < pairs.length(); i++) {
            String line = pairs.optString(i, "");
            String[] parts = line.split(" ");
            if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[0].length() > 30 || parts[1].length() > 30) continue;
            int count;
            try { count = Integer.parseInt(parts[2]); } catch (NumberFormatException ex) { continue; }
            if (count <= 0) continue;
            String key = parts[0] + ' ' + parts[1];
            Integer old = all.get(key);
            if (old == null || old < count) all.put(key, count);
        }
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> en : all.entrySet()) {
            if (b.length() > 0) b.append('\n');
            b.append(en.getKey()).append(' ').append(en.getValue());
        }
        Bigrams.store(this).edit().putString(Bigrams.PREF_KEY, b.toString()).apply();
        Bigrams.unload();
    }

    // ------------------------------------------------------------------ estado

    /**
     * Pone la tarjeta de arriba en su estado: el paso en curso con su boton (encender el teclado en los ajustes o
     * elegirlo), los ya hechos con su marca, o "Teclado activado" cuando Aurebesh es el teclado actual; y coloca la
     * principal segun ese estado.
     */
    private void updateSetup() {
        if (setupSteps == null) return;
        boolean enabled = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
            if (info.getPackageName().equals(getPackageName())) enabled = true;
        }
        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean selected = current != null && current.startsWith(getPackageName() + "/");

        // En la pantalla externa del Z Flip, One UI usa siempre el teclado Samsung: decirlo evita que parezca un fallo
        boolean cover = onCoverScreen();
        topStatus.setText(cover ? getString(R.string.top_status_cover) : "");
        topStatus.setVisibility(cover ? View.VISIBLE : View.GONE);
        int now = enabled ? 1 : 0;                       // paso en curso: encenderlo (0) o elegirlo (1)
        for (int i = 0; i < stepMark.length; i++) {
            boolean past = i < now, here = i == now;
            stepMark[i].setText(past ? "\u2713" : String.valueOf(i + 1));
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(here ? pal.accent : past ? pal.accentTile : pal.surface2);
            stepMark[i].setBackground(bg);
            stepMark[i].setTextColor(here ? pal.onAccent : past ? pal.accentInk : secondary);
            stepTitle[i].setTextColor(i <= now ? ink : secondary);
            stepTitle[i].setContentDescription((i + 1) + ". " + stepTitle[i].getText() + (past ? " \u2713" : ""));
            stepDetail[i].setVisibility(here || i == 2 ? View.VISIBLE : View.GONE);   // el tercero solo es una frase
        }
        arrangeHome(selected);
    }

    private final View.OnClickListener showPicker = new View.OnClickListener() {
        @Override public void onClick(View v) {
            ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker();
        }
    };

    /** La copia del teclado recibe todo lo que recibe el IME (mas el alto que se este arrastrando en el deslizador). */
    private void applyPreviewPrefs() {
        if (preview == null) return;
        float scale = liveHeightPct > 0 ? liveHeightPct / 100f : Prefs.heightScale(this);
        preview.applyPrefs(Prefs.hints(this), Prefs.vibrate(this), Prefs.strip(this), Prefs.digraphs(this),
                Prefs.theme(this), Prefs.numbers(this), Prefs.sound(this), scale);   // Prefs.theme resuelve los automaticos
        preview.setTopRow(Prefs.topRow(this));              // numeros / digrafos / nada (manda sobre el booleano antiguo)
        preview.setSpanishDigraphs(Prefs.digraphsEs(this)); // ll, rr, qu y gu en el teclado espanol
        preview.setHintMode(Prefs.hintModeInt(this));      // nunca / siempre / aprendiendo (manda sobre el booleano antiguo)
        preview.setSaber(Prefs.saberArgb(this));
        preview.setHandMode(Prefs.handMode(this));
        preview.setSplitMode(Prefs.splitMode(this));
        preview.setSplitBox(Prefs.splitBox(this));
        preview.setToolbar(Prefs.toolbar(this));
        preview.setToolbarItems(Prefs.toolbarItems(this));
        preview.setAltChars(Prefs.altChars(this));           // simbolo de cada letra arriba a la derecha, como en el IME
        preview.setSuggestionBar(Prefs.autocorrect(this));   // como el IME: con predictivo la cinta se reserva aunque no haya barra
        preview.setGlideEnabled(Prefs.glide(this));
        preview.setPreviewEnabled(Prefs.preview(this));
        preview.setSpaceSlide(spaceSlideMode());
        preview.setLongPressMs(Prefs.longPressMs(this));
        preview.setHaptics(Prefs.vibrationLevel(this));
        preview.setBottomPad(Prefs.bottomDp(this) * dp);
        if (translation != null) {
            translation.setDigraphs(Prefs.digraphs(this));
            translation.setSpanishDigraphs(spanishDigraphs());
        }
        syncPreview();   // el campo del panel pasa a Aurebesh (o vuelve a latino) con "Todo en Aurebesh"
    }

    /** Los digrafos del espanol cuentan en lo que la app dibuja en Aurebesh: opcion encendida y app (y teclado) en espanol. */
    private boolean spanishDigraphs() {
        return Prefs.digraphsEs(this) && "es".equals(AppLocale.current(this));
    }

    /** Deslizar sobre el espacio en la copia: con un solo idioma, "auto" mueve el cursor (como en el IME). */
    private int spaceSlideMode() {
        String mode = Prefs.spaceSlide(this);
        if ("lang".equals(mode)) return AurebeshKeyboardView.SPACE_LANG;
        if ("none".equals(mode)) return AurebeshKeyboardView.SPACE_NONE;
        return AurebeshKeyboardView.SPACE_CURSOR;
    }

    /**
     * Campo del panel, cinta y mayuscula automatica de la copia del teclado. Con "Todo en Aurebesh" el campo latino
     * se oculta (sigue guardando el texto y la seleccion) y en su lugar se ve, en Aurebesh, la cola del texto que
     * cabe en una linea; sin texto, la pista "Escribe algo" atenuada.
     */
    private void syncPreview() {
        if (input == null || translation == null) return;
        String t = input.getText().toString();
        boolean aurebesh = Prefs.strip(this);
        translation.setVisibility(aurebesh ? View.VISIBLE : View.GONE);
        input.setVisibility(aurebesh ? View.INVISIBLE : View.VISIBLE);
        if (aurebesh) {
            if (t.isEmpty()) {
                translation.setText(getString(R.string.try_hint));
                translation.setAlpha(0.35f);
            } else {
                translation.setText(tailThatFits(t.replace('\n', ' ')));
                translation.setAlpha(1f);
            }
            translation.setContentDescription(t.isEmpty() ? getString(R.string.try_hint) : t);
        }
        if (panelClear != null) panelClear.setVisibility(isPanelOpen() && !t.isEmpty() ? View.VISIBLE : View.GONE);
        preview.setStripText(t);
        String before = t.substring(0, Math.min(selStart(), t.length())).trim();
        preview.setAutoShift(before.isEmpty() || before.endsWith(".") || before.endsWith("!")
                || before.endsWith("?") || before.endsWith("¿") || before.endsWith("¡"));
    }

    private final android.graphics.Paint measurePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

    /** Ultimos caracteres de {@code t} que caben en una linea del campo en Aurebesh (misma metrica que AurebeshTextView). */
    private String tailThatFits(String t) {
        float letterH = 13 * dp;
        float avail = translation.getWidth() > 0 ? translation.getWidth() - translation.getPaddingLeft() - translation.getPaddingRight()
                : contentWidth - px(120);
        if (measurePaint.getTypeface() == null) measurePaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        boolean digraphs = Prefs.digraphs(this);
        boolean spanish = digraphs && spanishDigraphs();
        int from = 0;
        int len = t.length();
        if (len > 160) from = len - 160;   // una linea nunca lleva mas
        while (from < len) {
            float w = 0;
            for (Glyphs.Token tok : Glyphs.tokenize(t.substring(from), digraphs, spanish)) w += Glyphs.tokenWidth(tok, letterH, measurePaint);
            if (w <= avail) break;
            from += Character.charCount(t.codePointAt(from));
        }
        return t.substring(from);
    }

    private int selStart() {
        int a = input.getSelectionStart(), b = input.getSelectionEnd();
        if (a < 0 || b < 0) return input.length();
        return Math.min(a, b);
    }

    private int selEnd() {
        int a = input.getSelectionStart(), b = input.getSelectionEnd();
        if (a < 0 || b < 0) return input.length();
        return Math.max(a, b);
    }

    private void replaceSelection(String s) {
        input.getText().replace(selStart(), selEnd(), s);
    }

    /** Pone al dia resumenes, chips, contadores, muestras de tema, sable y deslizadores con los valores guardados. */
    private void refreshControls() {
        updateSummaries();
        for (ChipGroup g : chipGroups) g.refresh();
        refreshThemeItems();
        refreshSaber();
        refreshCounts();
        refreshSplitWidth();
        refreshDependents();
        if (heightSlider != null) heightSlider.set(Prefs.heightPct(this));
        if (volumeSlider != null) volumeSlider.set(Prefs.soundVolume(this));
    }

    // ------------------------------------------------------------------ filas

    private static final String PCT = " %";   // "100 %" con espacio fino
    private static final String[] HANDS = {"none", "left", "right"};
    private static final int[] HAND_NAMES = {R.string.hand_none, R.string.hand_left, R.string.hand_right};
    private static final int[] MODE_NAMES = {R.string.nav_hand_off, R.string.hand_left, R.string.hand_right};   // bajo el titulo "Modo a una mano": Desactivado / Izquierda / Derecha
    private static final String[] SPLITS = {"auto", "on", "off"};
    private static final int[] SPLIT_NAMES = {R.string.split_auto, R.string.split_on, R.string.split_off};
    private static final String[] SPLIT_WIDTHS = {"narrow", "normal", "wide"};
    private static final int[] SPLIT_WIDTH_NAMES = {R.string.aj_split_narrow, R.string.aj_split_normal, R.string.aj_split_wide};
    private static final String[] BOTTOMS = {"0", "12", "24", "36"};
    private static final String[] SPACE_SLIDES = {"auto", "cursor", "lang", "none"};
    private static final int[] SPACE_SLIDE_NAMES = {R.string.aj_space_auto, R.string.aj_space_cursor, R.string.aj_space_lang, R.string.aj_space_none};
    private static final String[] LONGPRESSES = {"short", "medium", "long"};
    private static final int[] LONGPRESS_NAMES = {R.string.aj_lp_short, R.string.aj_lp_medium, R.string.aj_lp_long};
    private static final String[] VIBRATIONS = {"system", "soft", "medium", "strong"};
    private static final int[] VIBRATION_NAMES = {R.string.aj_vib_system, R.string.aj_vib_soft, R.string.aj_vib_medium, R.string.aj_vib_strong};
    private static final String[] TOP_LANGS = {"es", "en", "de"};
    private static final int[] TOP_LANG_NAMES = {R.string.app_lang_es, R.string.app_lang_en, R.string.app_lang_de};
    private static final String[] HINT_MODES = {"on", "learning", "off"};
    private static final int[] HINT_MODE_NAMES = {R.string.aj_hint_on, R.string.aj_hint_learning, R.string.aj_hint_off};
    /** Las mismas tres opciones como respuesta a "¿Sabes leer Aurebesh?" en la principal, y la frase de cada una. */
    private static final int[] LEVEL_NAMES = {R.string.level_no, R.string.level_learning, R.string.level_yes};
    private static final int[] HINT_SUBS = {R.string.level_no_sub, R.string.level_learning_sub, R.string.level_yes_sub};
    private static final int[] BOTTOM_NAMES = {R.string.margin_0, R.string.margin_12, R.string.margin_24, R.string.margin_36};
    private static final int[] BOTTOM_SUMS = {R.string.sum_margin_0, R.string.sum_margin_12, R.string.sum_margin_24, R.string.sum_margin_36};
    static final String[] TOP_ROWS = {"numbers", "digraphs", "none"};
    private static final int[] TOP_ROW_NAMES = {R.string.top_row_numbers, R.string.top_row_digraphs, R.string.top_row_none};
    /** Paralelo a Prefs.SABERS: nombre del color (solo el color, sin personajes). */
    private static final int[] SABER_NAMES = {R.string.saber_blue, R.string.saber_green, R.string.saber_yellow,
            R.string.saber_orange, R.string.saber_purple, R.string.saber_red};
    /** Usos antes de aprender una palabra (Prefs.LEARN_USES, entero). */
    private static final String[] LEARN_USES = {"2", "3", "5"};
    private static final int[] LEARN_USES_NAMES = {R.string.learn_uses_2, R.string.learn_uses_3, R.string.learn_uses_5};

    /**
     * Grupo de chips excluyentes ligado a una preferencia: current() lee el valor guardado y pick() lo guarda.
     * Las subclases cambian uno u otro cuando la preferencia no es una cadena simple (margen, una mano por pantalla).
     */
    private class ChipGroup {
        final String key, def;
        final String[] ids, labels;
        final java.util.List<TextView> chips = new java.util.ArrayList<>();

        ChipGroup(String key, String def, String[] ids, String[] labels) {
            this.key = key; this.def = def; this.ids = ids; this.labels = labels;
        }

        ChipGroup(String key, String def, String[] ids, int[] names) {
            this(key, def, ids, labels(names));
        }

        String current() { return Prefs.get(MainActivity.this).getString(key, def); }

        void pick(String id) { Prefs.get(MainActivity.this).edit().putString(key, id).apply(); }

        /** Marca el chip del valor guardado (tambien cuando lo cambio la copia del teclado o el IME). */
        void refresh() {
            String cur = current();
            for (int i = 0; i < chips.size(); i++) {
                TextView chip = chips.get(i);
                boolean sel = ids[i].equals(cur);
                if (chip.isSelected() != sel) {
                    chip.setSelected(sel);
                    styleChip(chip);
                }
            }
        }
    }

    private String[] labels(int[] names) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = getString(names[i]);
        return out;
    }

    private ChipGroup prefGroup(String key, String def, String[] ids, int[] names) {
        return new ChipGroup(key, def, ids, names);
    }

    /** Modo del teclado: una mano se guarda por pantalla y, con un lado, tambien como ultimo lado del boton de la barra. */
    private ChipGroup handGroup() {
        return new ChipGroup(Prefs.perScreen(this, Prefs.HAND), "none", HANDS, MODE_NAMES) {
            @Override void pick(String id) {
                if ("none".equals(id)) super.pick(id); else Prefs.setHand(MainActivity.this, id);
            }
        };
    }

    /** Margen inferior: entero por pantalla; con un valor fuera de los chips (tiradores) no hay ninguno marcado. */
    private ChipGroup bottomGroup() {
        return new ChipGroup(Prefs.perScreen(this, Prefs.BOTTOM_DP), "0", BOTTOMS, BOTTOM_NAMES) {
            @Override String current() { return String.valueOf(Prefs.bottomDp(MainActivity.this)); }
            @Override void pick(String id) { Prefs.setBottomDp(MainActivity.this, Integer.parseInt(id)); }
        };
    }

    /**
     * Letras latinas: Nunca / Siempre / Aprendiendo en Prefs.HINT_MODE (migra el booleano HINTS antiguo, que se
     * mantiene en paralelo para el codigo que aun lo lee).
     */
    private ChipGroup hintGroup() {
        return new ChipGroup(Prefs.HINT_MODE, "on", HINT_MODES, HINT_MODE_NAMES) {
            @Override String current() { return Prefs.hintMode(MainActivity.this); }
            @Override void pick(String id) { saveHintMode(id); }
            @Override void refresh() {
                super.refresh();
                refreshHintRow();
            }
        };
    }

    /**
     * Fila superior: Numeros / Digrafos / Nada en Prefs.TOP_ROW (sin ella Prefs.topRow deriva del interruptor NUMBERS
     * antiguo, que se mantiene en paralelo: true solo con los numeros).
     */
    private ChipGroup topRowGroup() {
        return new ChipGroup(Prefs.TOP_ROW, "numbers", TOP_ROWS, TOP_ROW_NAMES) {
            @Override String current() { return Prefs.topRow(MainActivity.this); }
            @Override void pick(String id) {
                Prefs.get(MainActivity.this).edit().putString(Prefs.TOP_ROW, id).putBoolean(Prefs.NUMBERS, "numbers".equals(id)).apply();
            }
        };
    }

    /** Usos distintos que necesita una palabra desconocida para aprenderse: 2, 3 o 5, guardados como entero. */
    private ChipGroup learnUsesGroup() {
        return new ChipGroup(Prefs.LEARN_USES, "3", LEARN_USES, LEARN_USES_NAMES) {
            @Override String current() { return String.valueOf(Prefs.learnUses(MainActivity.this)); }
            @Override void pick(String id) { Prefs.get(MainActivity.this).edit().putInt(Prefs.LEARN_USES, Integer.parseInt(id)).apply(); }
        };
    }

    /** Idioma del teclado (y de la app): los mismos tres de la tarjeta de arriba; cambiarlo rehace la pantalla. */
    private ChipGroup langGroup() {
        return new ChipGroup(Prefs.APP_LANG, "es", TOP_LANGS, TOP_LANG_NAMES) {
            @Override String current() { return AppLocale.current(MainActivity.this); }
            @Override void pick(String id) {
                if (id.equals(current())) return;
                Prefs.setLanguage(MainActivity.this, id);   // app y teclado a la vez
                requestRecreate();
            }
        };
    }

    private View chipRow(LinearLayout parent, int title, String sub, final ChipGroup g) {
        return chipRow(parent, title, sub, g, null);
    }

    /**
     * Fila de opciones excluyentes (chips) con titulo, subtitulo opcional y, si se da, una vista mas bajo los chips
     * (p. ej. "Reiniciar progreso"); la copia del teclado cambia al instante. La linea divisoria va dentro de la
     * fila devuelta, para que ocultarla no deje dos lineas juntas.
     */
    private View chipRow(LinearLayout parent, int title, String sub, final ChipGroup g, View extra) {
        LinearLayout outer = column();
        int n = parent.getChildCount();
        if (n > 0 && !"divider".equals(parent.getChildAt(n - 1).getTag())) outer.addView(dividerLine());
        LinearLayout col = column();
        col.setPadding(px(18), px(14), px(18), px(16));
        col.addView(text(getString(title), 16, ink, false), block(0));
        if (sub != null && !sub.isEmpty()) col.addView(text(sub, 14, secondary, false), block(2));
        String current = g.current();
        boolean many = g.ids.length >= 4;       // cuatro chips en un telefono: letra algo menor y menos relleno
        int sp = many ? 12 : 14;
        // Si un rotulo no cabe en su boton (letra del sistema grande, aleman), encoge la letra de toda la fila en vez
        // de cortarse: "Desactivado" al 130 % se quedaba en "Desactivad"
        LinearLayout row = new FitText.Row(this, sp, false);
        for (int i = 0; i < g.ids.length; i++) {
            final String id = g.ids[i];
            final TextView chip = text(g.labels[i], sp, ink, true);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(px(48));                   // 48 dp para el dedo (antes 40)
            chip.setPadding(px(many ? 2 : 4), px(9), px(many ? 2 : 4), px(9));
            chip.setMaxLines(1);
            chip.setSelected(id.equals(current));
            styleChip(chip);
            a11y(chip, RadioButton.class, true, null);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    g.pick(id);
                    g.refresh();
                    applyPreviewPrefs();
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            if (i > 0) cp.leftMargin = px(8);
            row.addView(chip, cp);
            g.chips.add(chip);
        }
        col.addView(row, block(10));
        if (extra != null) col.addView(extra, block(10));
        outer.addView(col, block(0));
        parent.addView(outer, block(0));
        chipGroups.add(g);
        StringBuilder searchable = new StringBuilder(getString(title));
        if (sub != null) searchable.append(' ').append(sub);
        for (String l : g.labels) searchable.append(' ').append(l);
        Row r = register(outer, title, getString(title), searchable.toString());
        if (r != null) r.state = g;
        return outer;
    }

    private void styleChip(TextView chip) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(chip.isSelected() ? pal.accent : pal.surface2);
        bg.setCornerRadius(px(12));
        chip.setBackground(bg);
        chip.setTextColor(chip.isSelected() ? pal.onAccent : ink);
    }

    /** Oyente del deslizador: en vivo mientras se arrastra (solo la copia del teclado) y al soltar (se guarda). */
    private interface SliderListener {
        void onLive(int value);
        void onSave(int value);
    }

    /** Deslizador con su etiqueta de valor; set() lo mueve desde fuera (otro origen cambio la preferencia). */
    private static final class Slider {
        final SeekBar bar;
        final TextView value;
        final int min;
        boolean tracking;
        Slider(SeekBar bar, TextView value, int min) { this.bar = bar; this.value = value; this.min = min; }
        void set(int v) { if (!tracking) bar.setProgress(v - min); }   // onProgressChanged actualiza la etiqueta
    }

    /**
     * Fila con un SeekBar entre min y max: titulo a la izquierda, valor actual (con su unidad) a la derecha.
     * Mientras se arrastra avisa en vivo; al soltar (o al cambiarlo con el teclado o accesibilidad) guarda.
     */
    private Slider sliderRow(LinearLayout parent, int title, int sub, final int min, int max, int current,
                             final String unitSuffix, final SliderListener l) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(14), px(18), px(10));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(getString(title), 16, ink, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
        final TextView value = text(current + unitSuffix, 14, ink, true);
        value.setMinWidth(px(52));
        value.setGravity(Gravity.END);
        head.addView(value, new LinearLayout.LayoutParams(WRAP, WRAP));
        col.addView(head, block(0));
        if (sub != 0) col.addView(text(getString(sub), 14, secondary, false), block(2));

        final SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(current - min);
        bar.setContentDescription(getString(title));
        bar.setProgressTintList(pal.accentTint());
        bar.setThumbTintList(pal.accentTint());
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(pal.trackSolid));
        final Slider s = new Slider(bar, value, min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int v = min + progress;
                value.setText(v + unitSuffix);
                if (!fromUser) return;
                if (s.tracking) l.onLive(v); else l.onSave(v);   // sin arrastre (teclado, accesibilidad): se guarda ya
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { s.tracking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                s.tracking = false;
                l.onSave(min + sb.getProgress());
            }
        });
        col.addView(bar, block(6));
        parent.addView(col, block(0));
        Row r = register(col, title, getString(title), getString(title) + (sub != 0 ? " " + getString(sub) : ""));
        if (r != null) r.state = s;
        return s;
    }

    /**
     * Fila "Tema" (dentro de la tarjeta del grupo Tema). Arriba, el grupo "Automaticos · siguen el modo oscuro del
     * telefono" con tres tarjetas de igual ancho en una fila (apiladas si la pantalla es muy estrecha): Republica
     * (Nucleo de dia, Borde Exterior de noche; valor "auto"), Imperio (Arena / Imperial; "auto_imperio") y Templos
     * (Santuario Jedi / Templo Sith; "auto_templos"), cada una con su muestra doble y el distintivo de automatico; la
     * seleccionada lleva un borde de acento. Debajo, "Siempre el mismo" con los ocho fijos en filas de cuatro. La
     * copia del teclado cambia al instante al tema efectivo (Prefs.theme).
     */
    private void themeRow(LinearLayout parent) {
        LinearLayout col = column();
        col.setPadding(px(10), px(14), px(10), px(14));
        StringBuilder searchable = new StringBuilder(getString(R.string.opt_theme));
        String current = Prefs.themePref(this);

        // Automaticos
        TextView autoGroup = text(getString(R.string.theme_auto_group), 14, secondary, true);
        autoGroup.setPadding(px(8), 0, px(8), 0);
        col.addView(autoGroup, block(0));
        searchable.append(' ').append(getString(R.string.theme_auto_group));
        boolean sideBySide = contentWidth - px(20) >= px(300);
        LinearLayout autoRow = new LinearLayout(this);
        autoRow.setOrientation(sideBySide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < Themes.AUTOS.length; i++) {
            final String id = Themes.AUTOS[i];
            String name = getString(Themes.autoName(id)), sub = getString(Themes.autoSub(id));
            searchable.append(' ').append(name).append(' ').append(sub);
            View cardView = autoCard(id, name, sub, id.equals(current), sideBySide);
            LinearLayout.LayoutParams cp = sideBySide ? new LinearLayout.LayoutParams(0, MATCH, 1f) : new LinearLayout.LayoutParams(MATCH, WRAP);
            if (i > 0) { if (sideBySide) cp.leftMargin = px(8); else cp.topMargin = px(8); }
            autoRow.addView(cardView, cp);
            themeItems.add(cardView);
            themeIds.add(id);
            themeNames.add(name);
            autoCards.add(cardView);
        }
        col.addView(autoRow, block(10));

        // Fijos: filas de cuatro
        TextView fixedGroup = text(getString(R.string.theme_fixed_group), 14, secondary, true);
        fixedGroup.setPadding(px(8), 0, px(8), 0);
        col.addView(fixedGroup, block(18));
        searchable.append(' ').append(getString(R.string.theme_fixed_group));
        int n = Themes.ALL.length;
        int perRow = 4;
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                col.addView(row, block(i == 0 ? 8 : 6));
            }
            Themes.Theme t = Themes.ALL[i];
            final String id = t.id;
            String label = getString(t.name);
            searchable.append(' ').append(label);
            final LinearLayout item = column();
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(px(2), px(6), px(2), px(6));
            item.setBackground(ripple(0x00000000));
            item.setContentDescription(label);
            a11y(item, RadioButton.class, true, null);
            item.addView(new ThemeSwatchView(this, t, pal.accentInk), new LinearLayout.LayoutParams(px(56), px(56)));
            TextView name = text(label, 12, secondary, false);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            name.setMaxLines(2);
            item.addView(name, block(4));
            item.setSelected(id.equals(current));
            item.setOnClickListener(themePicker(id));
            row.addView(item, new LinearLayout.LayoutParams(0, WRAP, 1f));
            themeItems.add(item);
            themeIds.add(id);
            themeNames.add(label);
        }
        for (int i = n; i % perRow != 0; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1f));   // huecos de la ultima fila
        parent.addView(col, block(0));
        Row main = register(col, R.string.opt_theme, getString(R.string.opt_theme), getString(R.string.opt_theme) + " "
                + getString(R.string.theme_auto_group) + " " + getString(R.string.theme_fixed_group));
        if (main != null) main.state = new Object() {
            @Override public String toString() { return themeLabel(); }
        };
        // Cada tema por su nombre: buscar "datapad" o "imperio" lleva a su muestra, no al principio del bloque
        String group = currentGroup;
        currentGroup = getString(R.string.opt_theme);
        for (int i = 0; i < themeItems.size(); i++) {
            CharSequence name = themeItems.get(i).getContentDescription();
            if (name != null) register(themeItems.get(i), 0, themeNames.get(i), name.toString());
        }
        currentGroup = group;
    }

    /** Guarda el tema (fijo o automatico) y lo refleja en las muestras y en la copia del teclado. */
    private View.OnClickListener themePicker(final String id) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.get(MainActivity.this).edit().putString(Prefs.THEME, id).apply();
                refreshThemeItems();
                applyPreviewPrefs();
            }
        };
    }

    /**
     * Tarjeta de un automatico: muestra doble (dia arriba a la izquierda, noche abajo a la derecha, con el distintivo),
     * nombre y "Nucleo de dia, Borde Exterior de noche". En una fila de tres va en vertical (muestra arriba, textos
     * centrados); apilada, en horizontal. Se lee como un boton de opcion con los tres textos.
     */
    private View autoCard(String id, String name, String sub, boolean selected, boolean vertical) {
        LinearLayout cardView = new LinearLayout(this);
        cardView.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        cardView.setGravity(vertical ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        cardView.setPadding(px(8), px(10), px(8), px(10));
        cardView.addView(new ThemeSwatchView(this, Themes.autoDay(id), Themes.autoNight(id), pal.accentInk), new LinearLayout.LayoutParams(px(56), px(56)));
        LinearLayout textCol = column();
        TextView title = text(name, 14, ink, true);
        title.setMaxLines(1);
        if (vertical) title.setGravity(Gravity.CENTER_HORIZONTAL);
        textCol.addView(title, block(0));
        TextView subtitle = text(sub, 12, secondary, false);
        subtitle.setMaxLines(3);
        if (vertical) subtitle.setGravity(Gravity.CENTER_HORIZONTAL);
        textCol.addView(subtitle, block(2));
        LinearLayout.LayoutParams tp = vertical ? new LinearLayout.LayoutParams(MATCH, WRAP) : new LinearLayout.LayoutParams(0, WRAP, 1f);
        if (vertical) tp.topMargin = px(8); else tp.leftMargin = px(10);
        cardView.addView(textCol, tp);
        cardView.setContentDescription(name + ". " + sub + ". " + getString(R.string.aj_theme_auto_badge));
        a11y(cardView, RadioButton.class, true, null);
        cardView.setSelected(selected);
        styleAutoCard(cardView);
        cardView.setOnClickListener(themePicker(id));
        return cardView;
    }

    /** Fondo de la tarjeta de automatico: superficie secundaria y, seleccionada, anillo de acento de 2 dp. */
    private void styleAutoCard(View cardView) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.surface2);
        bg.setCornerRadius(px(14));
        if (cardView.isSelected()) bg.setStroke(px(2), pal.accentInk);
        cardView.setBackground(new RippleDrawable(ColorStateList.valueOf(pal.ripple), bg, null));
    }

    private void refreshThemeItems() {
        String cur = Prefs.themePref(this);
        for (int i = 0; i < themeItems.size(); i++) {
            View item = themeItems.get(i);
            boolean sel = themeIds.get(i).equals(cur);
            if (item.isSelected() == sel) continue;
            item.setSelected(sel);
            if (autoCards.contains(item)) styleAutoCard(item);
            // La muestra (hija) pinta el anillo segun el estado seleccionado de su tarjeta
            if (item instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) item;
                for (int j = 0; j < g.getChildCount(); j++) if (g.getChildAt(j) instanceof ThemeSwatchView) g.getChildAt(j).setSelected(sel);
            }
        }
    }

    private View optionRow(LinearLayout parent, int label, int sub, final String key, boolean value) {
        return optionRow(parent, label, sub, 0, key, value);
    }

    /**
     * Fila con interruptor: titulo, subtitulo y, si se da, una nota mas pequena debajo (p. ej. "Como en Samsung
     * Keyboard"). El interruptor es el unico elemento accesible y su descripcion lleva los tres textos; el buscador
     * tambien encuentra la fila por la nota.
     */
    private View optionRow(LinearLayout parent, int label, int sub, int hint, final String key, boolean value) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(56));
        row.setPadding(px(18), px(12), px(14), px(12));
        row.setBackground(ripple(0x00000000));

        // El interruptor es el elemento accesible; el texto solo lo describe.
        LinearLayout col = column();
        col.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        col.addView(text(getString(label), 16, ink, false), block(0));
        if (sub != 0) col.addView(text(getString(sub), 14, secondary, false), block(2));
        if (hint != 0) col.addView(text(getString(hint), 13, secondary, false), block(4));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final Switch sw = new Switch(this);
        StringBuilder spoken = new StringBuilder(getString(label));
        if (sub != 0) spoken.append(". ").append(getString(sub));
        if (hint != 0) spoken.append(". ").append(getString(hint));
        sw.setContentDescription(spoken.toString());
        sw.setThumbTintList(pal.switchThumb());          // acento encendido, nunca el morado de Material
        sw.setTrackTintList(pal.switchTrack());
        sw.setChecked(value);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.get(MainActivity.this).edit().putBoolean(key, checked).apply();
                applyPreviewPrefs();
                if (Prefs.DIGRAPHS.equals(key) && translation != null) translation.setDigraphs(checked);
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(WRAP, WRAP);
        sp.leftMargin = px(12);
        row.addView(sw, sp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sw.toggle(); }
        });
        parent.addView(row, block(0));
        Row r = register(row, label, getString(label), getString(label) + (sub != 0 ? " " + getString(sub) : "") + (hint != 0 ? " " + getString(hint) : ""));
        if (r != null) r.state = key;                    // el valor del resultado sale de la preferencia (el teclado tambien la cambia)
        return row;
    }

    /**
     * Fila que abre un dialogo: titulo (con contador, se rellena en refreshCounts), subtitulo y ›. Devuelve el
     * titulo; {@code titleRes} es el nombre sin contador, para el buscador.
     */
    private TextView linkRow(LinearLayout parent, int titleRes, int sub, View.OnClickListener onClick) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(56));
        row.setPadding(px(18), px(12), px(14), px(12));
        row.setBackground(ripple(0x00000000));
        LinearLayout col = column();
        TextView title = text("", 16, ink, false);
        col.addView(title, block(0));
        col.addView(text(getString(sub), 14, secondary, false), block(2));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
        row.setOnClickListener(onClick);
        a11y(row, Button.class, false, null);
        parent.addView(row, block(0));
        register(row, titleRes, getString(titleRes), getString(titleRes) + " " + getString(sub));
        return title;
    }

    private void refreshCounts() {
        if (learnedTitle != null) learnedTitle.setText(getString(R.string.aj_learned_row, learnedList().size()));
        if (shortcutsTitle != null) shortcutsTitle.setText(getString(R.string.aj_shortcuts_row, Prefs.shortcuts(this).size()));
    }

    /**
     * Pregunta de la Ayuda, plegada: se ve la pregunta con su chevron y, al tocarla, la respuesta debajo. Lleva
     * palabras extra para el buscador, que la despliega al llegar. Devuelve la caja de la respuesta, por si lleva un boton.
     */
    private LinearLayout faqRow(LinearLayout parent, int question, int answer, int keys) {
        separator(parent);
        final LinearLayout col = column();
        final LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(px(56));
        head.setPadding(px(18), px(10), px(14), px(10));
        head.setBackground(ripple(0x00000000));
        head.addView(text(getString(question), 16, ink, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
        final ImageView chevron = iconView(UiIcons.CHEVRON_DOWN, secondary, 22);
        head.addView(chevron, new LinearLayout.LayoutParams(px(24), px(24)));
        col.addView(head, block(0));
        final LinearLayout body = column();
        body.setPadding(px(18), 0, px(18), px(14));
        body.addView(text(getString(answer), 14, secondary, false), block(0));
        body.setVisibility(View.GONE);
        col.addView(body, block(0));
        final String q = getString(question);
        head.setContentDescription(q + ". " + getString(R.string.nav_faq_open));
        a11y(head, Button.class, false, null);
        final Runnable open = new Runnable() {
            @Override public void run() {
                body.setVisibility(View.VISIBLE);
                chevron.setImageDrawable(UiIcons.drawable(UiIcons.CHEVRON_UP, secondary, px(22)));
                head.setContentDescription(q);
            }
        };
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (body.getVisibility() != View.VISIBLE) { open.run(); return; }
                body.setVisibility(View.GONE);
                chevron.setImageDrawable(UiIcons.drawable(UiIcons.CHEVRON_DOWN, secondary, px(22)));
                head.setContentDescription(q + ". " + getString(R.string.nav_faq_open));
            }
        });
        parent.addView(col, block(0));
        Row r = register(col, question, q, q + " " + getString(answer));
        if (r != null) {
            r.reveal = open;
            r.folded = body;
            if (keys != 0) {                             // las palabras de quien pregunta, en los tres idiomas
                r.keywords = getString(keys);
                r.otherKeywords = otherLanguages(keys);
            }
        }
        return body;
    }

    private void gestureRow(LinearLayout parent, int gesture, int result) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(12), px(18), px(12));
        col.setMinimumHeight(px(56));
        col.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(text(getString(gesture), 16, ink, false), block(0));
        col.addView(text(getString(result), 14, secondary, false), block(2));
        parent.addView(col, block(0));
        Row r = register(col, gesture, getString(gesture), getString(gesture) + " " + getString(result));
        if (r != null && parent == tricksBox) r.reveal = showTricks;
    }

    /** Nota explicativa de una linea o dos (letra pequena), registrada para el buscador. */
    private void noteRow(LinearLayout parent, int textRes) {
        separator(parent);
        TextView note = text(getString(textRes), 14, secondary, false);
        note.setPadding(px(18), px(12), px(18), px(14));
        parent.addView(note, block(0));
        register(note, textRes, getString(textRes), getString(textRes));
    }

    /** Boton de texto con el estilo de los chips. */
    private TextView chipButton(int label, View.OnClickListener onClick) {
        TextView chip = text(getString(label), 14, ink, true);
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(px(48));                       // 48 dp para el dedo (antes 40)
        chip.setPadding(px(14), px(9), px(14), px(9));
        chip.setSelected(false);
        styleChip(chip);
        chip.setOnClickListener(onClick);
        a11y(chip, Button.class, false, null);
        return chip;
    }

    /** Fila "Sonido personalizado": elegir un audio corto del telefono o volver al clic del sistema. */
    private View customSoundRow(LinearLayout parent) {
        separator(parent);
        LinearLayout col = column();
        col.setPadding(px(18), px(14), px(18), px(16));
        col.addView(text(getString(R.string.opt_custom_sound), 16, ink, false), block(0));
        col.addView(text(getString(R.string.opt_custom_sound_sub), 14, secondary, false), block(2));
        soundCurrent = text("", 14, secondary, true);
        col.addView(soundCurrent, block(2));
        refreshSoundRow();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView choose = chipButton(R.string.sound_choose, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("audio/*");
                try {
                    startActivityForResult(i, PICK_SOUND);
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, R.string.sound_error, Toast.LENGTH_SHORT).show();
                }
            }
        });
        TextView reset = chipButton(R.string.sound_default, new View.OnClickListener() {
            @Override public void onClick(View v) { removeCustomSound(); }
        });
        row.addView(choose, new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(WRAP, WRAP);
        rp.leftMargin = px(8);
        row.addView(reset, rp);
        col.addView(row, block(10));
        parent.addView(col, block(0));
        register(col, R.string.opt_custom_sound, getString(R.string.opt_custom_sound), getString(R.string.opt_custom_sound) + " " + getString(R.string.opt_custom_sound_sub)
                + " " + getString(R.string.sound_choose) + " " + getString(R.string.sound_default));
        return col;
    }

    private void refreshSoundRow() {
        if (soundCurrent == null) return;
        String name = Prefs.customSound(this);
        if (name == null) {
            soundCurrent.setVisibility(View.GONE);
        } else {
            soundCurrent.setText(getString(R.string.sound_current, name));
            soundCurrent.setVisibility(View.VISIBLE);
        }
    }

    /** Despacha por codigo: sonido (41), diccionario (45 exportar, 46 importar), ajustes (47 exportar, 48 importar); 42 es de la IA. */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        AiSettingsCard.onActivityResult(this, requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        switch (requestCode) {
            case PICK_SOUND: importSound(uri); break;
            case EXPORT_WORDS: exportWords(uri); break;
            case IMPORT_WORDS: importWords(uri); break;
            case EXPORT_SETTINGS: exportSettings(uri); break;
            case IMPORT_SETTINGS: importSettings(uri); break;
            default: break;
        }
    }

    private void importSound(Uri uri) {
        java.io.File target = new java.io.File(getFilesDir(), KeySound.FILE);
        boolean ok = false;
        java.io.InputStream in = null;
        java.io.FileOutputStream out = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in != null) {
                out = new java.io.FileOutputStream(target);
                byte[] buf = new byte[8192];
                long total = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_SOUND_BYTES) throw new java.io.IOException("demasiado grande");
                    out.write(buf, 0, n);
                }
                ok = total > 0;
            }
        } catch (java.io.IOException | SecurityException e) {
            ok = false;
        } finally {
            try { if (in != null) in.close(); } catch (java.io.IOException ignored) {}
            try { if (out != null) out.close(); } catch (java.io.IOException ignored) {}
        }
        if (!ok) {
            target.delete();
            Toast.makeText(this, R.string.sound_error, Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.get(this).edit().putString(Prefs.CUSTOM_SOUND, displayName(uri)).apply();
        KeySound.get(this).reload(this);
        refreshSoundRow();
        refreshDataCard();
    }

    /** Escribe texto UTF-8 en el documento elegido; false si no se pudo. */
    private boolean writeText(Uri uri, String text) {
        java.io.OutputStream out = null;
        try {
            out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) return false;
            out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
            return true;
        } catch (java.io.IOException | SecurityException | IllegalArgumentException e) {
            return false;
        } finally {
            try { if (out != null) out.close(); } catch (java.io.IOException ignored) {}
        }
    }

    /** Lee el documento elegido como texto UTF-8 (hasta MAX_IMPORT_BYTES), o null si no se pudo. */
    private String readText(Uri uri) {
        java.io.InputStream in = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_IMPORT_BYTES) return null;
                bytes.write(buf, 0, n);
            }
            return new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException | SecurityException e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (java.io.IOException ignored) {}
        }
    }

    /** Diccionario personal a un archivo de texto: una palabra por linea, la mas reciente primero. */
    private void exportWords(Uri uri) {
        java.util.List<String> words = learnedList();
        StringBuilder b = new StringBuilder();
        for (String w : words) b.append(w).append('\n');
        if (writeText(uri, b.toString())) Toast.makeText(this, getString(R.string.aj_words_exported, words.size()), Toast.LENGTH_SHORT).show();
        else Toast.makeText(this, R.string.aj_file_error, Toast.LENGTH_SHORT).show();
    }

    /** Diccionario personal desde un archivo de texto: una palabra por linea (se ignoran las vacias y las largas). */
    private void importWords(Uri uri) {
        String raw = readText(uri);
        if (raw == null) {
            Toast.makeText(this, R.string.aj_file_error, Toast.LENGTH_SHORT).show();
            return;
        }
        int n = importWordList(raw);
        Toast.makeText(this, getString(R.string.aj_words_imported, n), Toast.LENGTH_SHORT).show();
        refreshCounts();
        refreshDataCard();
    }

    /** Anade las palabras de un texto (una por linea) al diccionario personal y devuelve cuantas entraron. */
    int importWordList(String raw) {
        String[] lines = raw.split("\n");
        int n = 0;
        for (int i = lines.length - 1; i >= 0; i--) {   // de atras adelante: la primera del archivo queda la mas reciente
            String w = lines[i].trim();
            if (w.isEmpty() || w.length() > 30 || w.indexOf(' ') >= 0) continue;
            Prefs.addLearnedWord(this, w);
            n++;
        }
        return n;
    }

    private void exportSettings(Uri uri) {
        if (writeText(uri, exportJson(exportIncludeKey))) Toast.makeText(this, R.string.aj_settings_exported, Toast.LENGTH_SHORT).show();
        else Toast.makeText(this, R.string.aj_file_error, Toast.LENGTH_SHORT).show();
        exportIncludeKey = false;
    }

    private void importSettings(Uri uri) {
        String raw = readText(uri);
        if (raw == null) {
            Toast.makeText(this, R.string.aj_file_error, Toast.LENGTH_SHORT).show();
            return;
        }
        int n = importJson(raw);
        if (n < 0) {
            Toast.makeText(this, R.string.aj_import_invalid, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, getString(R.string.aj_settings_imported, n), Toast.LENGTH_SHORT).show();
        requestRecreate();   // idioma, tema y demas se vuelven a leer
    }

    /** Nombre visible del archivo elegido (o el ultimo tramo de la URI). */
    private String displayName(Uri uri) {
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) {
                    String n = c.getString(i);
                    if (n != null && !n.isEmpty()) return n;
                }
            }
        } catch (RuntimeException ignored) {
            // sin nombre: se usa el tramo final de la URI
        } finally {
            if (c != null) c.close();
        }
        String last = uri.getLastPathSegment();
        return last == null || last.isEmpty() ? "audio" : last;
    }

    // ------------------------------------------------------------------ dialogos: diccionario personal y atajos

    /** Palabras aprendidas tal como se guardan, la mas reciente primero (Prefs.learnedWords devuelve un conjunto sin orden). */
    private java.util.List<String> learnedList() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String w : Prefs.get(this).getString(Prefs.LEARNED, "").split("\n")) {
            if (!w.isEmpty()) out.add(w);
        }
        return out;
    }

    /**
     * Dialogo "Diccionario personal": las reglas de lo que se aprende, lista con × por fila, campo para anadir,
     * Exportar / Importar (un archivo de texto, una palabra por linea) y "Olvidar todo" (con confirmacion).
     */
    private void showLearnedDialog() {
        final java.util.List<String> words = learnedList();
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return words.size(); }
            @Override public Object getItem(int i) { return words.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                final String w = words.get(i);
                return removableRow(w, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.removeLearnedWord(MainActivity.this, w);
                        words.remove(w);
                        notifyDataSetChanged();
                    }
                });
            }
        };
        final EditText field = dialogField(R.string.aj_learned_add_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        TextView add = chipButton(R.string.aj_add, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String w = field.getText().toString().trim();
                if (w.isEmpty()) return;
                Prefs.addLearnedWord(MainActivity.this, w);
                field.setText("");
                words.clear();
                words.addAll(learnedList());
                adapter.notifyDataSetChanged();
            }
        });
        LinearLayout form = column();
        TextView rules = text(getString(R.string.aj_personal_rules), 13, secondary, false);
        form.addView(rules, block(0));
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(field, new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(WRAP, WRAP);
        ap.leftMargin = px(8);
        line.addView(add, ap);
        form.addView(line, block(8));
        LinearLayout files = new LinearLayout(this);
        files.setOrientation(LinearLayout.HORIZONTAL);
        files.addView(chipButton(R.string.aj_export, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TITLE, "aurebesh-diccionario.txt");
                startPicker(i, EXPORT_WORDS);
            }
        }), new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(WRAP, WRAP);
        ip.leftMargin = px(8);
        files.addView(chipButton(R.string.aj_import, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("text/plain");
                startPicker(i, IMPORT_WORDS);
            }
        }), ip);
        form.addView(files, block(8));

        pal.dialog(this)
                .setTitle(R.string.aj_learned_title)
                .setView(listDialogContent(form, adapter, R.string.aj_learned_empty))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.aj_forget_all, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { confirmForgetAll(); }
                })
                .show();
    }

    /** "Olvidar todo": palabras aprendidas y pares (bigramas) de este telefono, tras confirmar. */
    private void confirmForgetAll() {
        pal.dialog(this)
                .setTitle(R.string.learn_clear)
                .setMessage(R.string.aj_forget_confirm)
                .setPositiveButton(R.string.aj_forget_all, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.clearLearnedWords(MainActivity.this);
                        Bigrams.forget(MainActivity.this);
                        refreshDataCard();
                        Toast.makeText(MainActivity.this, R.string.learn_cleared, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Atajos guardados como pares {clave, expansion}, en el orden de Prefs.shortcuts. */
    private java.util.List<String[]> shortcutList() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, String> e : Prefs.shortcuts(this).entrySet()) {
            out.add(new String[]{e.getKey(), e.getValue()});
        }
        return out;
    }

    /** La clave de un atajo: solo letras (de cualquier alfabeto), de 1 a 20. */
    static boolean validShortcutKey(String k) {
        if (k == null || k.isEmpty() || k.length() > 20) return false;
        for (int i = 0; i < k.length(); i++) {
            if (!Character.isLetter(k.charAt(i))) return false;
        }
        return true;
    }

    /** Dialogo "Atajos de texto": lista clave → expansion con × por fila y un formulario de dos campos para anadir. */
    private void showShortcutsDialog() {
        final java.util.List<String[]> entries = shortcutList();
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return entries.size(); }
            @Override public Object getItem(int i) { return entries.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                final String[] e = entries.get(i);
                return removableRow(e[0] + " → " + e[1], new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Prefs.removeShortcut(MainActivity.this, e[0]);
                        entries.remove(e);
                        notifyDataSetChanged();
                    }
                });
            }
        };
        final EditText key = dialogField(R.string.aj_shortcut_key_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        final EditText expansion = dialogField(R.string.aj_shortcut_text_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextView add = chipButton(R.string.aj_add, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String k = key.getText().toString().trim();
                String x = expansion.getText().toString().trim();
                if (!validShortcutKey(k)) {
                    Toast.makeText(MainActivity.this, R.string.aj_shortcut_key_invalid, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (x.isEmpty()) {
                    Toast.makeText(MainActivity.this, R.string.aj_shortcut_text_missing, Toast.LENGTH_SHORT).show();
                    return;
                }
                Prefs.addShortcut(MainActivity.this, k, x);
                key.setText("");
                expansion.setText("");
                entries.clear();
                entries.addAll(shortcutList());
                adapter.notifyDataSetChanged();
            }
        });
        LinearLayout form = column();
        form.addView(key, block(0));
        LinearLayout second = new LinearLayout(this);
        second.setOrientation(LinearLayout.HORIZONTAL);
        second.setGravity(Gravity.CENTER_VERTICAL);
        second.addView(expansion, new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(WRAP, WRAP);
        ap.leftMargin = px(8);
        second.addView(add, ap);
        form.addView(second, block(0));

        pal.dialog(this)
                .setTitle(R.string.aj_shortcuts_title)
                .setView(listDialogContent(form, adapter, R.string.aj_shortcuts_empty))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /** Cuerpo de un dialogo con lista: formulario arriba y lista (con texto de vacio) de alto fijo para que se desplace. */
    private View listDialogContent(View form, BaseAdapter adapter, int emptyRes) {
        LinearLayout box = column();
        box.setPadding(px(20), px(8), px(20), 0);
        box.addView(form, block(0));
        TextView empty = text(getString(emptyRes), 14, secondary, false);
        empty.setPadding(0, px(16), 0, px(16));
        box.addView(empty, block(0));
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(adapter);
        list.setEmptyView(empty);
        box.addView(list, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        int h = Math.round(getResources().getDisplayMetrics().heightPixels * 0.5f);
        FrameLayout holder = new FrameLayout(this);
        holder.addView(box, new FrameLayout.LayoutParams(MATCH, h));
        return holder;
    }

    /** Fila de lista con un texto y un × a la derecha. */
    private View removableRow(String label, View.OnClickListener onRemove) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(48));
        row.addView(text(label, 15, ink, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView x = text("×", 20, secondary, false);
        x.setGravity(Gravity.CENTER);
        x.setMinWidth(px(48));                           // el aspa de quitar, con sitio para el dedo
        x.setMinHeight(px(48));
        x.setContentDescription(getString(R.string.aj_remove, label));
        x.setBackground(ripple(0x00000000));
        x.setOnClickListener(onRemove);
        a11y(x, Button.class, false, null);
        row.addView(x, new LinearLayout.LayoutParams(WRAP, WRAP));
        return row;
    }

    private EditText dialogField(int hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTextColor(ink);
        e.setHintTextColor(secondary);
        e.setBackgroundTintList(pal.fieldTint());        // subrayado con el acento, no el de Material
        e.setSingleLine(true);
        e.setInputType(inputType);
        return e;
    }

    // ------------------------------------------------------------------ piezas

    private int px(float dps) { return Math.round(dps * dp); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout cardColumn() {
        LinearLayout l = column();
        l.setBackground(pal.cardDrawable(px(16), dp));   // tarjeta del color de la tecla, con el canto del tema si lo tiene
        return l;
    }

    private LinearLayout.LayoutParams block(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = px(topDp);
        return p;
    }

    /** ImageView decorativo con un icono de UiIcons de {@code sizeDp} de lado en ese color (centrado en su caja). */
    private ImageView iconView(int kind, int color, int sizeDp) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(UiIcons.drawable(kind, color, px(sizeDp)));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    /** Chevron › de las filas que abren algo (decorativo). */
    private ImageView chevronView() {
        ImageView v = iconView(UiIcons.CHEVRON_RIGHT, secondary, 22);
        return v;
    }

    /**
     * Grupo de una pagina: una tarjeta redondeada mas (12 dp bajo la anterior) y, con {@code headerRes}, un rotulo
     * pequeno encima, al estilo de las secciones de los Ajustes de One UI. Devuelve la tarjeta donde van las filas.
     */
    private LinearLayout group(LinearLayout body, int headerRes) {
        return group(body, headerRes, 0);
    }

    /**
     * Lo mismo, apuntando el grupo en el indice de secciones de la pagina con un nombre corto ({@code indexRes}; con 0,
     * el propio rotulo). El rotulo tambien es la segunda parte de la ruta de los resultados del buscador.
     */
    private LinearLayout group(LinearLayout body, int headerRes, int indexRes) {
        boolean first = body.getChildCount() == 0;
        currentGroup = headerRes != 0 ? getString(headerRes) : null;
        if (headerRes != 0) {
            TextView header = text(getString(headerRes), 13, pal.onBgSecondary, true);
            header.setPadding(px(16), px(first ? 6 : 14), px(16), px(8));
            header.setTag("group-header");
            body.addView(header, block(first ? 0 : 4));
            if (building != null && indexRes != -1) {    // -1: grupo con rotulo que no hace falta en el indice
                building.sections.add(header);
                building.sectionNames.add(getString(indexRes != 0 ? indexRes : headerRes));
            }
        }
        LinearLayout c = cardColumn();
        body.addView(c, block(headerRes != 0 || first ? 0 : 12));
        return c;
    }

    /**
     * Pantalla ancha: reparte los grupos de una pagina recien construida en dos columnas de alto parecido, en orden
     * de lectura (la izquierda primero). Cada rotulo viaja con su tarjeta. Si el mejor reparto deja una columna con
     * menos de un tercio de la otra (Asistente de IA y Aprender Aurebesh son una tarjeta corta y otra muy larga), la
     * pagina se queda en una sola columna centrada: media pantalla vacia junto a otra que se desplaza era peor.
     */
    private boolean splitColumns(LinearLayout body) {
        java.util.List<View[]> units = new java.util.ArrayList<>();
        for (int i = 0; i < body.getChildCount(); i++) {
            View c = body.getChildAt(i);
            if ("group-header".equals(c.getTag()) && i + 1 < body.getChildCount()) units.add(new View[]{c, body.getChildAt(++i)});
            else units.add(new View[]{c});
        }
        if (units.size() < 2) return false;
        int colW = (columnWidth - px(32) - px(16)) / 2;
        int[] h = new int[units.size()];
        int total = 0;
        for (int i = 0; i < h.length; i++) {
            for (View v : units.get(i)) {
                v.measure(View.MeasureSpec.makeMeasureSpec(colW, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                h[i] += v.getMeasuredHeight() + px(12);
            }
            total += h[i];
        }
        // Corte que deja las dos columnas mas parejas (al menos un grupo en cada una)
        int cut = 1, best = Integer.MAX_VALUE, left = 0;
        for (int i = 0; i < h.length - 1; i++) {
            left += h[i];
            int worst = Math.max(left, total - left);
            if (worst < best) { best = worst; cut = i + 1; }
        }
        if ((total - best) * 3 < best) {
            // Descompensadas: una sola columna, centrada y no mas ancha de lo que se lee bien
            int side = (columnWidth - px(32) - px(640)) / 2;
            if (side > 0) body.setPadding(side, 0, side, 0);
            return false;
        }
        body.removeAllViews();
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout[] cols = {column(), column()};
        for (int i = 0; i < units.size(); i++) {
            LinearLayout col = cols[i < cut ? 0 : 1];
            for (View v : units.get(i)) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
                if (col.getChildCount() == 0) {
                    lp.topMargin = 0;                    // lo primero de cada columna arranca a la misma altura
                    if ("group-header".equals(v.getTag())) v.setPadding(v.getPaddingLeft(), px(6), v.getPaddingRight(), v.getPaddingBottom());
                }
                col.addView(v, lp);
            }
        }
        body.addView(cols[0], new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        rp.leftMargin = px(16);
        body.addView(cols[1], rp);
        return true;
    }

    // ------------------------------------------------------------------ buscador

    /**
     * El buscador, la entrada principal de la app: campo con × para borrar y, debajo, la tarjeta de resultados o, si no
     * hay ninguno, la de sugerencias (palabras para probar y las paginas como botones).
     */
    private void buildSearch(LinearLayout root) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.surface2);
        bg.setCornerRadius(px(14));
        box.setBackground(bg);
        box.setPadding(px(14), 0, px(4), 0);
        box.setMinimumHeight(px(48));
        box.addView(iconView(UiIcons.SEARCH, secondary, 20), new LinearLayout.LayoutParams(px(20), px(20)));
        searchField = new EditText(this);
        searchField.setBackground(null);
        // Sin contentDescription: en un campo editable el lector de pantalla la diria EN LUGAR de lo escrito. Su nombre
        // es la pista ("Buscar: tema, vibracion…"), que se lee con el campo vacio
        searchField.setHint(R.string.nav_search_hint);
        searchField.setTextColor(ink);
        searchField.setHintTextColor(secondary);
        searchField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchField.setPadding(px(10), px(13), px(10), px(13));
        searchField.setSingleLine(true);
        searchField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        box.addView(searchField, new LinearLayout.LayoutParams(0, WRAP, 1f));
        ImageView clear = iconView(UiIcons.CLEAR, secondary, 20);
        clear.setContentDescription(getString(R.string.aj_search_clear));
        clear.setBackground(ripple(0x00000000));
        clear.setVisibility(View.GONE);
        a11y(clear, Button.class, false, null);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchField.setText(""); }
        });
        searchClear = clear;
        box.addView(clear, new LinearLayout.LayoutParams(px(48), px(48)));
        root.addView(box, block(4));
        searchBox = box;
        searchResults = column();
        searchResults.setVisibility(View.GONE);
        root.addView(searchResults, block(12));
        LinearLayout empty = column();
        empty.setVisibility(View.GONE);
        searchEmpty = empty;
        root.addView(empty, block(12));
        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) { search(s.toString()); }
        });
    }

    /** Minusculas sin acentos ni otras marcas (NFD) y con los espacios reducidos, para comparar textos. */
    static String normalize(String s) {
        if (s == null) return "";
        String d = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(d.length());
        boolean space = false;
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK) continue;
            if (Character.isWhitespace(c)) { space = true; continue; }
            if (space && b.length() > 0) b.append(' ');
            space = false;
            b.append(Character.toLowerCase(c));
        }
        return b.toString();
    }

    /**
     * Palabras clave de cada fila, por el recurso de su titulo: lo que la gente teclea de verdad para llegar a ella
     * (sinonimos, verbos, el nombre que le dan otros teclados). Viven en strings_nav_kw.xml, en los tres idiomas.
     */
    private static final int[] KEYWORDS = {
            R.string.opt_theme, R.string.kw_theme, R.string.aj_saber, R.string.kw_saber, R.string.nav_trail_link, R.string.kw_saber,
            R.string.opt_toolbar, R.string.kw_toolbar, R.string.aj_toolbar_icons_note, R.string.kw_toolbar,
            R.string.aj_height, R.string.kw_height, R.string.aj_bottom, R.string.kw_bottom, R.string.nav_hand_title, R.string.kw_hand,
            R.string.opt_split, R.string.kw_split, R.string.fold_section, R.string.kw_split, R.string.aj_split_width, R.string.kw_split_width,
            R.string.top_lang_title, R.string.kw_lang, R.string.nav_add_lang_title, R.string.kw_add_lang,
            R.string.top_row_title, R.string.kw_top_row, R.string.alt_chars_title, R.string.kw_alt_chars,
            R.string.opt_digraphs, R.string.kw_digraphs, R.string.es_digraphs_title, R.string.kw_digraphs_es,
            R.string.opt_hints, R.string.kw_hints, R.string.immersive_title, R.string.kw_strip, R.string.alphabet_title, R.string.kw_alphabet,
            R.string.opt_autocorrect, R.string.kw_suggest, R.string.aj_auto_replace, R.string.kw_correct,
            R.string.aj_auto_caps, R.string.kw_caps, R.string.opt_double_space, R.string.kw_double_space,
            R.string.opt_learn, R.string.kw_learn, R.string.learn_uses_title, R.string.kw_learn_uses, R.string.aj_starwars, R.string.kw_starwars,
            R.string.aj_learned_title, R.string.kw_learned, R.string.aj_shortcuts_title, R.string.kw_shortcuts,
            R.string.opt_glide, R.string.kw_glide, R.string.aj_space_slide, R.string.kw_space_slide,
            R.string.aj_preview, R.string.kw_preview, R.string.aj_longpress, R.string.kw_longpress,
            R.string.opt_sound, R.string.kw_sound, R.string.opt_custom_sound, R.string.kw_custom_sound, R.string.aj_volume, R.string.kw_volume,
            R.string.opt_vibrate, R.string.kw_vibrate, R.string.aj_vibration, R.string.kw_vibration,
            R.string.aj_sec_clipboard, R.string.kw_clipboard, R.string.shots_title, R.string.kw_shots, R.string.nav_clip_clear, R.string.kw_clip_clear,
            R.string.ai_intro_title, R.string.kw_ai, R.string.ai_engine, R.string.kw_ai_mode, R.string.ai_models_title, R.string.kw_ai_models,
            R.string.ai_server_title, R.string.kw_ai_server,
            R.string.aj_export_settings, R.string.kw_export, R.string.aj_import_settings, R.string.kw_import,
            R.string.aj_wipe, R.string.kw_wipe, R.string.aj_reset, R.string.kw_reset, R.string.aj_data_title, R.string.kw_data,
            R.string.privacy_safe_title, R.string.kw_privacy, R.string.setup_done_change, R.string.kw_switch,
            R.string.about_group, R.string.kw_about, R.string.nav_tricks_row, R.string.kw_tricks,
            R.string.gesture_accent, R.string.kw_accent, R.string.gesture_enye, R.string.kw_enye};

    /**
     * Filas cuya explicacion visible se acorto a una idea: la larga de antes (por el recurso del titulo) se sigue
     * dando al buscador, para que sus palabras ("erratas", "acentos", "Coruscant") sigan llevando a la fila.
     */
    private static final int[] LONG_TEXT = {
            R.string.opt_autocorrect, R.string.opt_autocorrect_sub, R.string.aj_auto_replace, R.string.aj_auto_replace_sub,
            R.string.aj_learned_title, R.string.aj_learned_sub, R.string.aj_starwars, R.string.aj_starwars_sub,
            R.string.opt_learn, R.string.opt_learn_sub, R.string.aj_export_settings, R.string.aj_export_settings_sub,
            R.string.aj_import_settings, R.string.aj_import_settings_sub, R.string.aj_sec_clipboard, R.string.aj_clipboard_body,
            R.string.shots_title, R.string.shots_sub, R.string.opt_toolbar, R.string.opt_toolbar_sub,
            R.string.top_lang_title, R.string.top_lang_hint, R.string.aj_bottom, R.string.aj_bottom_sub,
            R.string.opt_glide, R.string.opt_glide_sub, R.string.aj_preview, R.string.aj_preview_sub,
            R.string.nav_hand_title, R.string.aj_mode_sub, R.string.opt_split, R.string.aj_split_sub,
            R.string.immersive_title, R.string.immersive_sub, R.string.opt_digraphs, R.string.opt_digraphs_sub};

    private static int longTextFor(int titleRes) {
        for (int i = 0; i < LONG_TEXT.length; i += 2) if (LONG_TEXT[i] == titleRes) return LONG_TEXT[i + 1];
        return 0;
    }

    private static int keywordsFor(int titleRes) {
        for (int i = 0; i < KEYWORDS.length; i += 2) if (KEYWORDS[i] == titleRes) return KEYWORDS[i + 1];
        return 0;
    }

    private static final String[] LANGS = {"es", "en", "de"};

    /** El texto de un recurso en espanol, ingles y aleman a la vez: quien busca "swipe" con la app en espanol tambien llega. */
    private String allLanguages(int res) {
        return languages(res, null);
    }

    /**
     * El texto de un recurso en los dos idiomas que no son el de la app. El buscador los cuenta aparte: encuentran,
     * pero pesan menos que las palabras del idioma en que se esta leyendo y no toleran erratas.
     */
    private String otherLanguages(int res) {
        return languages(res, AppLocale.current(this));
    }

    private String languages(int res, String except) {
        if (res == 0) return "";
        if (langContexts == null) {
            langContexts = new Context[LANGS.length];
            for (int i = 0; i < LANGS.length; i++) {
                Configuration conf = new Configuration();
                conf.fontScale = 0f;
                conf.setLocale(new java.util.Locale(LANGS[i]));
                langContexts[i] = createConfigurationContext(conf);
            }
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < LANGS.length; i++) if (!LANGS[i].equals(except)) b.append(langContexts[i].getString(res)).append(' ');
        return b.toString();
    }

    /**
     * Apunta una fila para el buscador y los enlaces: su vista, la pagina y el grupo en construccion, el titulo que
     * se mostrara en los resultados y el texto por el que se encuentra. {@code titleRes} le da un identificador estable
     * (el nombre del recurso) y sus palabras clave; con 0 el identificador sale del titulo.
     */
    private Row register(View view, int titleRes, String label, String text) {
        if (building == null) return null;
        String id = titleRes != 0 ? getResources().getResourceEntryName(titleRes) : SettingsSearch.normalize(label);
        int extra = longTextFor(titleRes);
        Row r = new Row(view, building, id, label, currentGroup, extra == 0 ? text : text + " " + getString(extra));
        int kw = keywordsFor(titleRes);
        if (kw != 0) {
            r.keywords = getString(kw);
            r.otherKeywords = otherLanguages(kw);
        }
        if (PAGE_HELP.equals(building.key)) r.kind = SettingsSearch.KIND_HELP;
        rows.add(r);
        searchIndex = null;
        return r;
    }

    private Row register(View view, String label, String text) {
        return register(view, 0, label, text);
    }

    /** Todas las paginas construidas (el buscador necesita sus filas; cada una se construye una sola vez). */
    private void ensureAllBuilt() {
        for (Page p : pages.values()) buildPage(p);
    }

    /**
     * Indice del buscador: cada fila de ajuste, cada pagina por su nombre (el de ahora y el de antes) y la accion
     * "Cambiar de teclado" de la principal, que no vive en ninguna pagina.
     */
    private java.util.List<SettingsSearch.Entry> index() {
        if (searchIndex != null) return searchIndex;
        ensureAllBuilt();
        java.util.List<SettingsSearch.Entry> out = new java.util.ArrayList<>();
        Row change = new Row(null, null, "setup_done_change", getString(R.string.setup_done_change), null, getString(R.string.setup_done_change));
        change.keywords = getString(R.string.kw_switch);
        change.otherKeywords = otherLanguages(R.string.kw_switch);
        change.action = new Runnable() {
            @Override public void run() { showPicker.onClick(null); }
        };
        out.add(new SettingsSearch.Entry(change.id, SettingsSearch.KIND_SETTING, change, change.label, change.keywords, change.otherKeywords, ""));
        // El juego de la segunda pantalla tampoco vive en una pagina: su resultado lleva a ella
        Row game = new Row(null, null, "juego_nombre", getString(R.string.juego_nombre), null, getString(R.string.juego_buscar));
        game.keywords = allLanguages(R.string.juego_kw);
        game.action = new Runnable() {
            @Override public void run() {
                if (searchField != null && searchField.length() > 0) searchField.setText("");
                if (paginador != null) paginador.irA(JuegoPaginador.JUEGO, true);
            }
        };
        out.add(new SettingsSearch.Entry(game.id, SettingsSearch.KIND_SETTING, game, game.label, game.keywords, game.text));
        String about = SettingsSearch.normalize(getString(R.string.about_group));
        for (Row r : rows) {
            String kw = r.keywords, other = r.otherKeywords;
            if (r.kind == SettingsSearch.KIND_HELP && about.equals(r.id)) {   // licencias y creditos
                kw = getString(R.string.kw_about);
                other = otherLanguages(R.string.kw_about);
            }
            out.add(new SettingsSearch.Entry(r.id, r.kind, r, r.label, kw, other, r.text));
        }
        for (Page p : pages.values()) {
            String title = getString(p.titleRes);
            // Una pagina se encuentra por su nombre (el de ahora y el de antes) y por los rotulos de sus grupos, que
            // cuentan como palabras clave: "trucos" o "acerca de" llevan a Ayuda antes que a una fila que solo los mencione
            StringBuilder own = new StringBuilder();
            int old = oldTitle(p.key);
            if (old != 0) own.append(getString(old)).append(' ');
            for (View header : p.sections) if (header instanceof TextView) own.append(((TextView) header).getText()).append(' ');
            out.add(new SettingsSearch.Entry("page_" + p.key, SettingsSearch.KIND_PAGE, p, title, own.toString(),
                    otherLanguages(p.titleRes) + " " + otherLanguages(old), ""));
        }
        searchIndex = out;
        return out;
    }

    /** Resultados de una busqueda, en el orden en que se muestran (para pruebas): filas de ajuste, paginas y Ayuda. */
    java.util.List<SettingsSearch.Hit> find(String raw) {
        java.util.List<SettingsSearch.Hit> out = new java.util.ArrayList<>();
        for (SettingsSearch.Hit h : SettingsSearch.search(index(), raw, 0).hits) if (reachable(h.entry)) out.add(h);
        return out;
    }

    /** Una fila oculta sin sitio alternativo adonde llevar no se ofrece (p. ej. "Ancho de las mitades" donde no se divide). */
    private static boolean reachable(SettingsSearch.Entry e) {
        if (!(e.target instanceof Row)) return true;
        Row r = (Row) e.target;
        return r.view == null || r.alt != null || r.reveal != null || r.view.getVisibility() != View.GONE;
    }

    private static final int MAX_RESULTS = 8, MAX_HELP_RESULTS = 3;

    /**
     * Busca: con texto, la principal deja solo el buscador y los resultados, ordenados de mas a menos certeros (titulo,
     * palabras clave, explicacion) y con lo de Ayuda al final bajo su rotulo; cada uno dice donde esta ("Tema y colores ›
     * Estela") y como esta ahora. Al tocar uno se abre su pagina, se baja hasta el control y se resalta. Sin
     * resultados salen sugerencias: palabras para probar y las paginas. Vacio, vuelve la pantalla normal.
     */
    void search(String raw) {
        query = normalize(raw);
        boolean on = !query.isEmpty();
        if (searchClear != null) searchClear.setVisibility(on ? View.VISIBLE : View.GONE);
        int shown = on ? View.GONE : View.VISIBLE;
        for (View v : new View[]{topCard, tryCard, levelCard, safeCard, quickCard, listCard, langCard, footCard, compatCard,
                bigHeader, compactHeader, statusRow}) {
            if (v != null) v.setVisibility(shown);
        }
        if (topStatus != null) topStatus.setVisibility(!on && onCoverScreen() ? View.VISIBLE : View.GONE);
        searchResults.removeAllViews();
        ((LinearLayout) searchEmpty).removeAllViews();
        int n = 0;
        if (on) {
            SettingsSearch.Result res = SettingsSearch.search(index(), raw, 0);
            LinearLayout cardView = null;
            int help = 0, main = 0;
            boolean helpHeader = false, mainHeader = false;
            for (SettingsSearch.Hit h : res.hits) {
                if (!reachable(h.entry)) continue;
                boolean isHelp = h.entry.kind == SettingsSearch.KIND_HELP;
                if (isHelp ? help >= MAX_HELP_RESULTS : main >= MAX_RESULTS) continue;
                if (n == 0 && res.fuzzy) {
                    TextView similar = text(getString(R.string.nav_results_similar), 14, pal.onBgSecondary, false);
                    similar.setPadding(px(16), 0, px(16), px(10));
                    searchResults.addView(similar, block(0));
                }
                if (isHelp && !helpHeader) {
                    helpHeader = true;
                    TextView header = text(getString(R.string.nav_results_help), 13, pal.onBgSecondary, true);
                    header.setPadding(px(16), px(n == 0 ? 0 : 14), px(16), px(8));
                    searchResults.addView(header, block(0));
                    cardView = null;
                }
                if (!isHelp && helpHeader && !mainHeader) {
                    // Lo de Ayuda fue delante (era lo que se buscaba): los ajustes que solo lo mencionan, bajo su rotulo
                    mainHeader = true;
                    TextView header = text(getString(R.string.nav_results_settings), 13, pal.onBgSecondary, true);
                    header.setPadding(px(16), px(14), px(16), px(8));
                    searchResults.addView(header, block(0));
                    cardView = null;
                }
                if (cardView == null) {
                    cardView = cardColumn();
                    searchResults.addView(cardView, block(0));
                }
                resultRow(cardView, h.entry);
                if (isHelp) help++; else main++;
                n++;
            }
            if (n == 0) fillSuggestions(raw.trim());
        }
        searchResults.setVisibility(on && n > 0 ? View.VISIBLE : View.GONE);
        searchEmpty.setVisibility(on && n == 0 ? View.VISIBLE : View.GONE);
        updatePanelVisibility();
        updateHomeBar();
    }

    /** Sin resultados: que se busco, seis palabras que si llevan a algun sitio (en rejilla) y las paginas como botones. */
    private void fillSuggestions(String typed) {
        LinearLayout empty = (LinearLayout) searchEmpty;
        LinearLayout c = cardColumn();
        c.setPadding(px(18), px(18), px(18), px(18));
        String shown = typed.length() > 24 ? typed.substring(0, 24) + "…" : typed;
        searchNone = text(getString(R.string.nav_none_title, shown), 16, ink, true);
        c.addView(searchNone, block(0));
        c.addView(text(getString(R.string.nav_none_try), 14, secondary, false), block(4));
        int[] words = {R.string.nav_sug_1, R.string.nav_sug_2, R.string.nav_sug_3, R.string.nav_sug_4, R.string.nav_sug_5, R.string.nav_sug_6};
        LinearLayout line = null;
        for (int i = 0; i < words.length; i++) {
            if (i % 3 == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                c.addView(line, block(i == 0 ? 12 : 8));
            }
            final String w = getString(words[i]);
            TextView chip = text(w, 14, ink, true);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(px(48));
            chip.setMaxLines(1);
            chip.setPadding(px(4), 0, px(4), 0);
            chip.setSelected(false);
            styleChip(chip);
            chip.setContentDescription(getString(R.string.nav_sug_cd, w));
            a11y(chip, Button.class, false, null);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    searchField.setText(w);
                    searchField.setSelection(searchField.length());
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            if (i % 3 > 0) cp.leftMargin = px(8);
            line.addView(chip, cp);
        }
        empty.addView(c, block(0));
        TextView header = text(getString(R.string.nav_none_pages), 13, pal.onBgSecondary, true);
        header.setPadding(px(16), px(14), px(16), px(8));
        empty.addView(header, block(0));
        LinearLayout list = cardColumn();
        for (final Page p : pages.values()) {
            separator(list);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(px(52));
            row.setPadding(px(16), px(6), px(12), px(6));
            row.setBackground(ripple(0x00000000));
            row.addView(iconView(p.icon, pal.accentInk, 22), new LinearLayout.LayoutParams(px(28), px(28)));
            TextView t = text(getString(p.titleRes), 16, ink, false);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            tp.leftMargin = px(14);
            row.addView(t, tp);
            row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
            row.setContentDescription(getString(R.string.aj_open_page, getString(p.titleRes)));
            a11y(row, Button.class, false, null);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { leaveSearchField(); openPage(p, true); }
            });
            list.addView(row, block(0));
        }
        empty.addView(list, block(0));
    }

    /** Donde esta una fila, para la segunda linea del resultado: "Tema y colores › Estela al deslizar". */
    private String pathOf(Row r) {
        // Sin pagina: "Cambiar de teclado" dice lo que hace; el juego, lo que es
        if (r.page == null) return r.text != null && !r.text.equals(r.label) ? r.text : getString(R.string.nav_result_action);
        String page = getString(r.page.titleRes);
        return r.group == null || r.group.isEmpty() || r.group.equals(r.label) ? page : getString(R.string.nav_path, page, r.group);
    }

    /** Como esta ahora el ajuste de una fila ("Activado", "Izquierda", "110 %"), o null si no tiene un valor que enseñar. */
    private String valueOf(Row r) {
        if (r.state instanceof String) return getString(prefOn((String) r.state) ? R.string.nav_value_on : R.string.nav_value_off);
        if (r.state instanceof ChipGroup) {
            ChipGroup g = (ChipGroup) r.state;
            String cur = g.current();
            for (int i = 0; i < g.ids.length; i++) if (g.ids[i].equals(cur)) return g.labels[i];
            return null;
        }
        if (r.state instanceof Slider) return ((Slider) r.state).value.getText().toString();
        return r.state == null ? null : r.state.toString();
    }

    /** Fila de resultado: el titulo de lo encontrado y, debajo, donde esta y como esta ahora; tocarla lleva al control. */
    private void resultRow(LinearLayout parent, final SettingsSearch.Entry e) {
        separator(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(60));
        row.setPadding(px(18), px(10), px(14), px(10));
        row.setBackground(ripple(0x00000000));
        final String title, where;
        if (e.target instanceof Page) {
            Page p = (Page) e.target;
            title = getString(p.titleRes);
            where = getString(R.string.nav_result_section) + (p.summary == null || p.summary.length() == 0 ? "" : " · " + p.summary.getText());
            row.addView(iconView(p.icon, pal.accentInk, 22), new LinearLayout.LayoutParams(px(28), px(28)));
        } else {
            Row r = (Row) e.target;
            String value = valueOf(r);
            title = SettingsSearch.plain(r.label);
            where = pathOf(r) + (value == null ? "" : " · " + value);
        }
        LinearLayout col = column();
        TextView t = text(title, 16, ink, false);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t, block(0));
        TextView w = text(where, 14, secondary, false);
        w.setMaxLines(2);
        w.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(w, block(2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        if (e.target instanceof Page) cp.leftMargin = px(14);
        row.addView(col, cp);
        row.addView(chevronView(), new LinearLayout.LayoutParams(px(24), px(24)));
        row.setContentDescription(title + ". " + where);
        row.setTag(e);
        a11y(row, Button.class, false, null);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openResult(e); }
        });
        parent.addView(row, block(0));
    }

    /** Lo que pasa al tocar un resultado: una pagina se abre arriba; una fila, en su control; una accion, se ejecuta. */
    void openResult(SettingsSearch.Entry e) {
        if (e.target instanceof Page) {
            leaveSearchField();
            openPage((Page) e.target, true);
            return;
        }
        Row r = (Row) e.target;
        if (r.action != null) {
            leaveSearchField();
            r.action.run();
            return;
        }
        showRow(r);
    }

    /**
     * Abre la pagina de la fila, baja hasta ella y la resalta un momento. Si se viene de otra pagina, esa queda
     * apuntada para Atras. Antes se despliega lo que la tape (trucos plegados) y se suelta el buscador: su teclado se
     * esconde y el de prueba no se abre solo.
     */
    void showRow(final Row r) {
        if (r.page == null) return;
        boolean samePage = openPage == r.page;
        if (openPage == null) openPage(r.page, true); else if (!samePage) openLinked(r.page, true);
        leaveSearchField();
        if (r.reveal != null) r.reveal.run();
        final View target = r.view.isShown() || r.alt == null ? r.view : r.alt;
        lastHighlighted = target;
        final boolean smooth = samePage;                 // en una pagina recien abierta se llega ya colocado, sin recorrerla
        final Runnable go = new Runnable() {
            @Override public void run() {
                if (openPage != r.page) return;
                // Lo justo para dejar el control arriba, bajo la barra: con el indice a la vista se sabe en que grupo cae
                int y = Math.max(0, offsetInPage(target) - px(12));
                if (smooth) pageScroll.smoothScrollTo(0, y); else pageScroll.scrollTo(0, y);
                flash(target);
            }
        };
        afterPageLayout(go);
    }

    /**
     * Ejecuta algo cuando la pagina ya tiene medidas. Recien colocada (o con algo recien desplegado) aun no se sabe
     * donde cae cada fila ni cuanto se puede desplazar: se espera a que se mida; si no hay nada pendiente, al momento.
     */
    private void afterPageLayout(final Runnable r) {
        if (!pageContent.isLayoutRequested()) {
            pageScroll.post(r);
            return;
        }
        pageContent.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int rr, int bb, int ol, int ot, int orr, int ob) {
                v.removeOnLayoutChangeListener(this);
                pageScroll.post(r);
            }
        });
    }

    /** Ultima fila a la que se llevo desde el buscador, un acceso rapido o un enlace (para pruebas). */
    View lastHighlighted() { return lastHighlighted; }

    /**
     * Resalta una fila: su fondo pasa al color de pulsacion del tema, se queda asi un momento (lo justo para verla al
     * llegar) y despues se desvanece hasta dejar el fondo que tenia. Si se la resalta otra vez antes de acabar, no se
     * pierde su fondo de verdad.
     */
    private void flash(final View v) {
        final Drawable old;
        Object pending = v.getTag(R.string.nav_page_search);
        if (pending instanceof Object[]) {
            Object[] was = (Object[]) pending;
            old = (Drawable) was[0];
            if (was[1] instanceof Runnable) v.removeCallbacks((Runnable) was[1]);
            if (was[2] instanceof ValueAnimator) {
                ((ValueAnimator) was[2]).removeAllListeners();
                ((ValueAnimator) was[2]).cancel();
            }
        } else {
            old = v.getBackground();
        }
        final Object[] state = {old, null, null};
        final android.graphics.drawable.ColorDrawable light = new android.graphics.drawable.ColorDrawable(pal.pressed);
        v.setBackground(light);
        Runnable fade = new Runnable() {
            @Override public void run() {
                ValueAnimator a = ValueAnimator.ofObject(new ArgbEvaluator(), pal.pressed, AppPalette.alpha(pal.pressed, 0));
                a.setDuration(1100);
                a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override public void onAnimationUpdate(ValueAnimator anim) { light.setColor((Integer) anim.getAnimatedValue()); }
                });
                a.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator anim) {
                        v.setBackground(old);
                        v.setTag(R.string.nav_page_search, null);
                    }
                });
                state[1] = null;
                state[2] = a;
                a.start();
            }
        };
        state[1] = fade;
        v.setTag(R.string.nav_page_search, state);
        v.postDelayed(fade, 450);
    }

    // ------------------------------------------------------------------ accesibilidad

    /**
     * Da a una vista un rol para los lectores de pantalla (chips y temas como RadioButton con su estado, botones
     * de texto como Button). Con {@code checkable}, el estado marcado sale de {@code source} si se da y, si no,
     * de isSelected().
     */
    static void a11y(View v, final Class<?> role, final boolean checkable, final CompoundButton source) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(role.getName());
                if (checkable) {
                    info.setCheckable(true);
                    info.setChecked(source != null ? source.isChecked() : host.isSelected());
                }
            }
        });
    }

    /**
     * Radios de la tarjeta de inteligencia: el boton redondo deja de ser un elemento accesible y la fila que lo
     * contiene (la pulsable) se lee como RadioButton con su estado.
     */
    private static void accessibleRadios(View root) {
        if (root instanceof RadioButton) {
            RadioButton radio = (RadioButton) root;
            radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (radio.getParent() instanceof View) {
                View row = (View) radio.getParent();
                if (row.hasOnClickListeners()) a11y(row, RadioButton.class, true, radio);
            }
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) accessibleRadios(g.getChildAt(i));
        }
    }

    // ------------------------------------------------------------------ resumenes

    /**
     * Resumen bajo el titulo de cada categoria (y la descripcion accesible): una frase corta que dice que hay dentro;
     * lleva un valor solo cuando es el dato que importa (idioma, tema, altura, estado del asistente).
     */
    private void updateSummaries() {
        Page p;
        String yes = getString(R.string.nav_yes), no = getString(R.string.nav_no);
        if ((p = pages.get(PAGE_LEARN)) != null) {
            int known = "learning".equals(Prefs.hintMode(this)) ? learnedHintLetters().size() : 0;
            if (known > 0) p.summary.setText(getString(R.string.hint_learned_count, known));
            else p.summary.setText(getString(R.string.nav_sum_learn, lower(nameOf(HINT_MODES, HINT_MODE_NAMES, Prefs.hintMode(this)))));
        }
        if ((p = pages.get(PAGE_KEYS)) != null) {
            java.util.List<String> parts = new java.util.ArrayList<>();
            parts.add(getString(nameOf(TOP_LANGS, TOP_LANG_NAMES, AppLocale.current(this))));
            String top = Prefs.topRow(this);
            parts.add("none".equals(top) ? getString(R.string.sum_top_row_none)
                    : getString(R.string.sum_top_row, lower(nameOf(TOP_ROWS, TOP_ROW_NAMES, top))));
            p.summary.setText(join(parts));
        }
        if ((p = pages.get(PAGE_STYLE)) != null) {
            java.util.List<String> parts = new java.util.ArrayList<>();
            parts.add(themeLabel());
            parts.add(getString(R.string.aj_sum_saber, lower(SABER_NAMES[saberIndex()])));
            p.summary.setText(join(parts));
        }
        if ((p = pages.get(PAGE_SIZE)) != null) {
            java.util.List<String> parts = new java.util.ArrayList<>();
            parts.add(getString(R.string.sum_size_height, Prefs.heightPct(this)));
            int margin = BOTTOMS.length;                 // fuera de los cuatro botones (tiradores): "a medida"
            for (int i = 0; i < BOTTOMS.length; i++) if (BOTTOMS[i].equals(String.valueOf(Prefs.bottomDp(this)))) margin = i;
            parts.add(getString(margin < BOTTOM_SUMS.length ? BOTTOM_SUMS[margin] : R.string.sum_margin_custom));
            String hand = Prefs.hand(this);
            if (!"none".equals(hand)) parts.add(getString(R.string.sum_hand, getString(nameOf(HANDS, HAND_NAMES, hand))));
            String split = Prefs.splitPref(this);
            if (wide || !"auto".equals(split)) parts.add(getString(R.string.aj_sum_split, getString(nameOf(SPLITS, SPLIT_NAMES, split))));
            p.summary.setText(join(parts));
        }
        // Estado real en vez de una frase fija: desde la lista se ve si el corrector, el sonido o la vibracion estan puestos
        if ((p = pages.get(PAGE_SMART)) != null) {
            boolean suggest = Prefs.autocorrect(this);
            p.summary.setText(getString(R.string.nav_sum_smart, suggest && Prefs.autoReplace(this) ? yes : no, suggest ? yes : no));
        }
        if ((p = pages.get(PAGE_TOUCH)) != null) {
            p.summary.setText(getString(R.string.nav_sum_touch, Prefs.sound(this) ? yes : no, Prefs.vibrate(this) ? yes : no));
        }
        if ((p = pages.get(PAGE_CLIPBOARD)) != null) {
            p.summary.setText(Prefs.screenshots(this) ? R.string.nav_sum_clip_shots : R.string.nav_sum_clip);
        }
        if ((p = pages.get(PAGE_AI)) != null) {
            String name = AiModels.engineShortName(this);
            if (AiModels.remote(this)) p.summary.setText(getString(R.string.sum_ai_remote, name == null ? "—" : name));
            else if (name != null) p.summary.setText(getString(R.string.sum_ai_ready, name));
            else p.summary.setText(R.string.sum_ai_none);
        }
        if ((p = pages.get(PAGE_PRIVACY)) != null) p.summary.setText(R.string.nav_sum_privacy);
        if ((p = pages.get(PAGE_HELP)) != null) p.summary.setText(R.string.nav_sum_help);
        for (Page page : pages.values()) describeRow(page);
    }

    /** Indice en Prefs.SABERS del color guardado (0 si no se reconoce). */
    private int saberIndex() {
        String id = Prefs.saber(this);
        for (int i = 0; i < Prefs.SABERS.length; i++) if (Prefs.SABERS[i].equals(id)) return i;
        return 0;
    }

    /** Nombre del tema para el resumen; con un automatico, tambien el que esta en uso: "Republica (Noche)". */
    private String themeLabel() {
        String name = getString(Themes.byId(Prefs.theme(this)).name);
        String pref = Prefs.themePref(this);
        return Themes.isAuto(pref) ? getString(Themes.autoName(pref)) + " (" + name + ")" : name;
    }

    private String lower(int res) { return getString(res).toLowerCase(java.util.Locale.getDefault()); }

    private static int nameOf(String[] ids, int[] names, String id) {
        for (int i = 0; i < ids.length; i++) if (ids[i].equals(id)) return names[i];
        return names[0];
    }

    private static String join(java.util.List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (b.length() > 0) b.append(" · ");
            b.append(p);
        }
        return b.toString();
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return styled(t, s, color, bold);
    }

    /** El aspecto de los textos de la app para un TextView que ya trae su tamaño (los que encogen para caber). */
    private TextView styled(TextView t, String s, int color, boolean bold) {
        t.setText(s);
        t.setTextColor(color);
        if (bold) t.setTypeface(medium);
        t.setLineSpacing(0, 1.2f);
        return t;
    }

    /** Linea entre filas, salvo si la fila anterior ya es una linea (o la tarjeta esta vacia). */
    private void separator(LinearLayout parent) {
        int n = parent.getChildCount();
        if (n > 0 && !"divider".equals(parent.getChildAt(n - 1).getTag())) parent.addView(dividerLine());
    }

    private View dividerLine() {
        View v = new View(this);
        v.setTag("divider");
        v.setBackgroundColor(divider);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, Math.max(1, px(1)));
        p.leftMargin = px(18);
        p.rightMargin = px(18);
        v.setLayoutParams(p);
        return v;
    }

    private Button button() {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(medium);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(px(48));
        b.setPadding(px(16), 0, px(16), 0);
        return b;
    }

    private void styleButton(Button b, boolean primary) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? pal.accent : pal.surface2);
        bg.setCornerRadius(px(12));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? AppPalette.alpha(pal.onAccent, 0x33) : pal.ripple), bg, null));
        b.setTextColor(primary ? pal.onAccent : ink);
    }

    private RippleDrawable ripple(int base) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(base);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(pal.ripple), content, mask);
    }
}
