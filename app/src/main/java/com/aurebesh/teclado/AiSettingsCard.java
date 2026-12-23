package com.aurebesh.teclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.List;

/**
 * Tarjeta "Inteligencia" para la pantalla de ajustes: motor (modelo local / servidor propio), lista
 * de modelos con tamano y estado (no descargado, descargando x %, listo) y botones Descargar /
 * Cancelar / Usar / Borrar, importacion de un GGUF propio, campos del servidor (URL, clave, modelo)
 * con "Probar conexion", y la nota de privacidad.
 *
 * <p>Uso desde MainActivity: {@code root.addView(AiSettingsCard.build(this, paleta))} (los colores salen de la
 * {@link AppPalette} del tema efectivo del teclado: texto, texto secundario, tarjeta, separadores y acento)
 * y, en {@code onActivityResult}, {@code AiSettingsCard.onActivityResult(this, requestCode, resultCode, data)}.
 * La importacion usa el codigo de peticion {@link #REQUEST_IMPORT} (42).
 */
final class AiSettingsCard {
    private AiSettingsCard() {}

    static final int REQUEST_IMPORT = 42;

    /** Partes de la tarjeta a las que la pantalla de ajustes puede llevar (buscador y accesos rapidos). */
    static final String PART_MODE = "mode", PART_MODELS = "models", PART_SERVER = "server",
            PART_LOCAL_ROW = "local_row", PART_REMOTE_ROW = "remote_row", PART_MODELS_TOGGLE = "models_toggle";

    /** La vista de una parte de la tarjeta: donde se elige el motor, el bloque de modelos, el del servidor o cada opcion. */
    static View part(View card, String name) {
        if (!(card instanceof Card)) return card;
        Card c = (Card) card;
        switch (name) {
            case PART_MODE: return c.mode;
            case PART_MODELS: return c.local;
            case PART_SERVER: return c.server;
            case PART_LOCAL_ROW: return c.localRow;
            case PART_REMOTE_ROW: return c.remoteRow;
            case PART_MODELS_TOGGLE: return c.localToggle;
            default: return card;
        }
    }

    /**
     * Deja a la vista los modelos del telefono aunque el motor elegido sea el servidor propio (ahi van plegados tras
     * la fila "Modelos en este telefono"): para verlos y borrarlos sin tener que cambiar de motor.
     */
    static void showModels(View card) {
        if (card instanceof Card) ((Card) card).setLocalOpen(true);
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static WeakReference<Card> current = new WeakReference<>(null);

    /** Construye la tarjeta con la paleta de la pantalla de ajustes (derivada del tema del teclado). */
    static View build(final Activity a, AppPalette palette) {
        Card c = new Card(a, palette);
        current = new WeakReference<>(c);
        return c;
    }

    /** Resultado del selector de documentos: copia el GGUF elegido a la carpeta de modelos. */
    static void onActivityResult(final Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_IMPORT || resultCode != Activity.RESULT_OK || data == null) return;
        final Uri uri = data.getData();
        if (uri == null) return;
        final Card card = current.get();
        if (card != null) card.importing(true, 0, -1);
        AiModels.importGguf(a, uri, new AiModels.Listener() {
            @Override public void onProgress(long done, long total) {
                Card c = current.get();
                if (c != null) c.importing(true, done, total);
            }
            @Override public void onFinished(File file) {
                Toast.makeText(a, R.string.ai_imported, Toast.LENGTH_SHORT).show();
                Card c = current.get();
                if (c != null) { c.importing(false, 0, -1); c.refresh(); }
            }
            @Override public void onFailed(int messageRes, String detail) {
                Toast.makeText(a, a.getString(messageRes) + (detail == null ? "" : " · " + detail), Toast.LENGTH_LONG).show();
                Card c = current.get();
                if (c != null) { c.importing(false, 0, -1); c.refresh(); }
            }
        });
    }

    /** La tarjeta en si. */
    private static final class Card extends LinearLayout {
        private final Activity a;
        private final AppPalette pal;
        private final int ink, secondary, card, divider;
        private final float dp;
        private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        private final Handler main = new Handler(Looper.getMainLooper());

        private final android.widget.RadioButton localRadio, remoteRadio;
        private final TextView stepLine;                 // "Toca Descargar..." / "Listo: pulsa ✦"
        private final LinearLayout models;
        private final TextView importRow;
        private final ProgressBar importBar;
        private final LinearLayout mode;                 // "Donde se ejecuta la IA" con sus dos opciones
        private final View localRow, remoteRow;
        private final LinearLayout local;                // todo lo del modelo en el telefono: con esa opcion, o desplegado desde localToggle
        private final LinearLayout localToggle;          // con servidor propio: "Modelos en este telefono", que despliega ese bloque
        private final TextView localToggleSub;
        private final android.widget.ImageView localChevron;
        private boolean localOpen;                       // con servidor propio: el bloque de modelos esta desplegado
        private final LinearLayout server;               // los campos del servidor: solo se ven con esa opcion
        private final EditText url, key, model;
        private final TextView testResult;
        private boolean filling;

        Card(Activity a, AppPalette pal) {
            super(a);
            this.a = a; this.pal = pal;
            this.ink = pal.text; this.secondary = pal.secondary; this.card = pal.card; this.divider = pal.divider;
            dp = getResources().getDisplayMetrics().density;
            setOrientation(VERTICAL);
            setBackground(pal.cardDrawable(px(16), dp));

            // Donde se ejecuta la IA: dos filas con boton de radio, titulo y explicacion (antes eran dos
            // chips que parecian el nombre de un modelo)
            mode = new LinearLayout(a);
            mode.setOrientation(VERTICAL);
            mode.setPadding(px(18), px(14), px(18), px(8));
            mode.addView(text(a.getString(R.string.ai_engine), 15, ink, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            localRadio = new android.widget.RadioButton(a);
            remoteRadio = new android.widget.RadioButton(a);
            localRow = radioRow(localRadio, R.string.ai_engine_local, R.string.ai_engine_local_sub, new OnClickListener() {
                @Override public void onClick(View v) { AiModels.setMode(a, AiModels.MODE_LOCAL); refresh(); }
            });
            mode.addView(localRow, new LinearLayout.LayoutParams(MATCH, WRAP));
            // La explicacion nombra tambien el servicio en la nube con clave: antes solo decia "en tu computadora"
            remoteRow = radioRow(remoteRadio, R.string.ai_engine_remote, R.string.nav_ai_remote_sub, new OnClickListener() {
                @Override public void onClick(View v) { switchToRemote(); }
            });
            mode.addView(remoteRow, new LinearLayout.LayoutParams(MATCH, WRAP));
            addView(mode, new LinearLayout.LayoutParams(MATCH, WRAP));
            addView(dividerLine(), new LinearLayout.LayoutParams(MATCH, Math.max(1, px(1))));

            // Debajo va SOLO el bloque de la opcion elegida. Antes iban los dos seguidos y los campos del servidor
            // quedaban dos pantallas mas abajo del boton que los activa
            local = new LinearLayout(a);
            local.setOrientation(VERTICAL);

            // Modelos locales
            LinearLayout head = new LinearLayout(a);
            head.setOrientation(VERTICAL);
            head.setPadding(px(18), px(12), px(18), px(4));
            head.addView(text(a.getString(R.string.ai_models_title), 15, ink, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            head.addView(text(a.getString(R.string.ai_models_sub), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            stepLine = text("", 13, ink, true);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(MATCH, WRAP);
            sp.topMargin = px(6);
            head.addView(stepLine, sp);
            // Recomendacion para este telefono (familia Galaxy y RAM) y guia por modelos de Galaxy
            AiModels.Preset reco = AiModels.recommended(a);
            int ram = DeviceInfo.ramGbLabel(a);
            String recoText = ram > 0
                    ? a.getString(R.string.ai_reco_device, DeviceInfo.family(), ram, reco.name)
                    : a.getString(R.string.ai_reco_device_noram, DeviceInfo.family(), reco.name);
            LinearLayout.LayoutParams rp0 = new LinearLayout.LayoutParams(MATCH, WRAP);
            rp0.topMargin = px(8);
            head.addView(text(recoText, 13, ink, false), rp0);
            AiModels.Preset quality = AiModels.qualityOption(a);
            if (quality != null) {
                head.addView(text(a.getString(R.string.ai_reco_quality, quality.name), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            } else if (AiModels.tier(a) == 2) {
                head.addView(text(a.getString(R.string.ai_reco_low), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(MATCH, WRAP);
            gp.topMargin = px(10);
            // La guia por modelos de Galaxy va plegada: la recomendacion para este telefono ya esta arriba
            final String guideTitle = a.getString(R.string.ai_guide_title);
            final TextView guideToggle = text(guideTitle + "  \u25be", 13, ink, true);
            guideToggle.setPadding(0, px(6), 0, px(6));
            final LinearLayout guide = new LinearLayout(a);
            guide.setOrientation(VERTICAL);
            guide.setVisibility(GONE);
            for (int res : new int[]{R.string.ai_guide_high, R.string.ai_guide_mid, R.string.ai_guide_low}) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
                lp.topMargin = px(2);
                guide.addView(text("\u2022 " + a.getString(res), 12, secondary, false), lp);
            }
            guideToggle.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    boolean open = guide.getVisibility() != VISIBLE;
                    guide.setVisibility(open ? VISIBLE : GONE);
                    guideToggle.setText(guideTitle + (open ? "  \u25b4" : "  \u25be"));
                }
            });
            MainActivity.a11y(guideToggle, Button.class, false, null);
            head.addView(guideToggle, gp);
            head.addView(guide, new LinearLayout.LayoutParams(MATCH, WRAP));
            local.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
            models = new LinearLayout(a);
            models.setOrientation(VERTICAL);
            local.addView(models, new LinearLayout.LayoutParams(MATCH, WRAP));

            importRow = text(a.getString(R.string.ai_import), 15, ink, true);
            importRow.setMinHeight(px(48));
            importRow.setGravity(Gravity.CENTER_VERTICAL);
            importRow.setPadding(px(18), px(14), px(18), px(14));
            importRow.setBackground(ripple(0));
            importRow.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    try {
                        Card.this.a.startActivityForResult(i, REQUEST_IMPORT);
                    } catch (Exception e) {
                        Toast.makeText(Card.this.a, R.string.ai_import_failed, Toast.LENGTH_SHORT).show();
                    }
                }
            });
            local.addView(importRow, new LinearLayout.LayoutParams(MATCH, WRAP));
            importBar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            importBar.setMax(100);
            importBar.setProgressTintList(pal.accentTint());
            importBar.setProgressBackgroundTintList(ColorStateList.valueOf(pal.trackSolid));
            importBar.setIndeterminateTintList(pal.accentTint());   // sin tamano conocido la barra es indeterminada
            importBar.setVisibility(GONE);
            LinearLayout.LayoutParams ib = new LinearLayout.LayoutParams(MATCH, px(4));
            ib.leftMargin = px(18); ib.rightMargin = px(18); ib.bottomMargin = px(10);
            local.addView(importBar, ib);

            // Servidor propio
            server = new LinearLayout(a);
            server.setOrientation(VERTICAL);
            server.setPadding(px(18), px(12), px(18), px(14));
            server.addView(text(a.getString(R.string.ai_server_title), 15, ink, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            server.addView(text(a.getString(R.string.ai_server_sub), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            // Cada campo con su etiqueta fija encima (el ejemplo de dentro desaparece al escribir) y, bajo la
            // direccion, que poner segun sea tu computadora o un servicio en la nube
            url = field(a.getString(R.string.ai_url_hint), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            key = field(a.getString(R.string.ai_key_optional), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            model = field(a.getString(R.string.ai_remote_model), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            server.addView(label(R.string.nav_ai_url_label, url), labelParams());
            server.addView(url, fieldParams());
            server.addView(text(a.getString(R.string.nav_ai_url_help), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            server.addView(label(R.string.nav_ai_key_label, key), labelParams());
            server.addView(key, fieldParams());
            server.addView(label(R.string.nav_ai_model_label, model), labelParams());
            server.addView(model, fieldParams());
            TextWatcher save = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int n) {}
                @Override public void onTextChanged(CharSequence s, int st, int b, int n) {}
                @Override public void afterTextChanged(Editable s) {
                    if (filling) return;
                    AiModels.setRemote(Card.this.a, url.getText().toString(), key.getText().toString(), model.getText().toString());
                }
            };
            url.addTextChangedListener(save);
            key.addTextChangedListener(save);
            model.addTextChangedListener(save);
            LinearLayout testRow = new LinearLayout(a);
            testRow.setOrientation(HORIZONTAL);
            testRow.setGravity(Gravity.CENTER_VERTICAL);
            Button test = button(R.string.ai_test, false);
            test.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { testConnection(); }
            });
            testRow.addView(test, new LinearLayout.LayoutParams(WRAP, px(48)));
            testResult = text("", 13, secondary, false);
            testResult.setPadding(px(12), 0, 0, 0);
            testRow.addView(testResult, new LinearLayout.LayoutParams(0, WRAP, 1f));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(MATCH, WRAP);
            tp.topMargin = px(10);
            server.addView(testRow, tp);
            addView(server, new LinearLayout.LayoutParams(MATCH, WRAP));

            // Con servidor propio los modelos ya descargados siguen en el telefono (cientos de MB): una fila los cuenta
            // y despliega su bloque, para verlos y borrarlos sin cambiar de motor. Antes no habia forma de llegar a ellos
            localToggle = new LinearLayout(a);
            localToggle.setOrientation(VERTICAL);
            localToggle.addView(dividerLine(), new LinearLayout.LayoutParams(MATCH, Math.max(1, px(1))));
            LinearLayout toggleRow = new LinearLayout(a);
            toggleRow.setOrientation(HORIZONTAL);
            toggleRow.setGravity(Gravity.CENTER_VERTICAL);
            toggleRow.setMinimumHeight(px(56));
            toggleRow.setPadding(px(18), px(10), px(14), px(10));
            toggleRow.setBackground(ripple(0));
            LinearLayout toggleCol = new LinearLayout(a);
            toggleCol.setOrientation(VERTICAL);
            toggleCol.addView(text(a.getString(R.string.nav_ai_local_models), 15, ink, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            localToggleSub = text("", 13, secondary, false);
            toggleCol.addView(localToggleSub, new LinearLayout.LayoutParams(MATCH, WRAP));
            toggleRow.addView(toggleCol, new LinearLayout.LayoutParams(0, WRAP, 1f));
            localChevron = new android.widget.ImageView(a);
            localChevron.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            toggleRow.addView(localChevron, new LinearLayout.LayoutParams(px(24), px(24)));
            MainActivity.a11y(toggleRow, Button.class, false, null);
            toggleRow.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { setLocalOpen(!localOpen); }
            });
            localToggle.addView(toggleRow, new LinearLayout.LayoutParams(MATCH, WRAP));
            addView(localToggle, new LinearLayout.LayoutParams(MATCH, WRAP));
            addView(local, new LinearLayout.LayoutParams(MATCH, WRAP));
            addView(dividerLine(), new LinearLayout.LayoutParams(MATCH, Math.max(1, px(1))));

            // Privacidad
            TextView privacy = text(a.getString(R.string.ai_privacy_footer), 13, secondary, false);
            privacy.setPadding(px(18), px(12), px(18), px(6));
            addView(privacy, new LinearLayout.LayoutParams(MATCH, WRAP));
            TextView credits = text(a.getString(R.string.ai_credits), 12, secondary, false);
            credits.setPadding(px(18), 0, px(18), px(16));
            addView(credits, new LinearLayout.LayoutParams(MATCH, WRAP));

            refresh();
        }

        /** Vuelve a leer preferencias y archivos y reconstruye la lista de modelos. */
        void refresh() {
            boolean remote = AiModels.remote(a);
            localRadio.setChecked(!remote);
            remoteRadio.setChecked(remote);
            // El bloque de la otra opcion se quita de la vista (antes el del servidor solo se atenuaba, y seguia editable).
            // Con servidor propio, el de los modelos queda plegado tras su fila: lo descargado se puede ver y borrar
            if (!remote) localOpen = false;
            local.setVisibility(!remote || localOpen ? VISIBLE : GONE);
            server.setVisibility(remote ? VISIBLE : GONE);
            localToggle.setVisibility(remote ? VISIBLE : GONE);
            stepLine.setText(AiModels.localAvailable(a) ? R.string.ai_models_ready : R.string.ai_models_step);
            stepLine.setVisibility(remote ? GONE : VISIBLE);   // "pulsa ✦" y "toca Descargar" hablan del motor del telefono
            filling = true;
            setIfDifferent(url, AiModels.remoteUrl(a));
            setIfDifferent(key, AiModels.remoteKey(a));
            setIfDifferent(model, AiModels.remoteModel(a));
            filling = false;
            models.removeAllViews();
            List<AiModels.Entry> entries = AiModels.entries(a);
            int installed = 0;
            long bytes = 0;
            for (int i = 0; i < entries.size(); i++) {
                models.addView(new ModelRow(entries.get(i)), new LinearLayout.LayoutParams(MATCH, WRAP));
                if (entries.get(i).installed) { installed++; bytes += entries.get(i).size; }
            }
            String sub = installed == 0 ? a.getString(R.string.nav_ai_local_models_none)
                    : a.getString(R.string.nav_ai_local_models_some, installed, AiModels.sizeLabel(bytes))
                    + " " + a.getString(R.string.nav_ai_local_models_hint);
            localToggleSub.setText(sub);
            localChevron.setImageDrawable(UiIcons.drawable(localOpen ? UiIcons.CHEVRON_UP : UiIcons.CHEVRON_DOWN, secondary, px(22)));
            localToggle.getChildAt(1).setContentDescription(a.getString(R.string.nav_ai_local_models) + ". " + sub + ". "
                    + a.getString(localOpen ? R.string.nav_ai_local_models_hide : R.string.nav_ai_local_models_show));
        }

        /** Con servidor propio: despliega o pliega el bloque de los modelos del telefono. */
        void setLocalOpen(boolean open) {
            if (!AiModels.remote(a) || localOpen == open) return;
            localOpen = open;
            refresh();
        }

        void importing(boolean on, long done, long total) {
            importBar.setVisibility(on ? VISIBLE : GONE);
            importBar.setIndeterminate(on && total <= 0);
            if (total > 0) importBar.setProgress((int) (done * 100 / total));
            importRow.setEnabled(!on);
            importRow.setAlpha(on ? 0.5f : 1f);
        }

        private void switchToRemote() {
            if (!Prefs.get(a).getBoolean(AiModels.REMOTE_WARNED, false)) {
                pal.dialog(a)
                        .setTitle(R.string.ai_engine_remote)
                        .setMessage(R.string.ai_remote_warning)
                        .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                Prefs.get(a).edit().putBoolean(AiModels.REMOTE_WARNED, true).apply();
                                AiModels.setMode(a, AiModels.MODE_REMOTE);
                                refresh();
                            }
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
                return;
            }
            AiModels.setMode(a, AiModels.MODE_REMOTE);
            refresh();
        }

        private void testConnection() {
            final String u = url.getText().toString().trim();
            final String k = key.getText().toString();
            final String named = model.getText().toString().trim();
            if (u.isEmpty()) { testResult.setText(a.getString(R.string.ai_test_fail, "URL")); return; }
            final boolean local = AiRemote.localHost(u.contains("://") ? u.substring(u.indexOf("://") + 3) : u);
            testResult.setText(R.string.ai_connecting);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    String msg;
                    try {
                        List<String> list = null;
                        AiRemote.HttpStatus noList = null;
                        try {
                            list = AiRemote.models(u, k);
                        } catch (AiRemote.HttpStatus e) {
                            noList = e;                 // el servidor contesto: puede que no publique su lista de modelos
                        }
                        if (!named.isEmpty() && (list == null || !list.contains(named))) {
                            // No hay lista, o el nombre escrito no esta en ella (puede venir por paginas): se prueba de
                            // verdad con una peticion minuscula; si falla sale el error del servidor (modelo, clave, saldo)
                            AiRemote.ping(u, k, named);
                            msg = a.getString(R.string.ai_test_ok_chat);
                        } else if (list == null) {
                            msg = a.getString(R.string.ai_test_fail, noList.getMessage()) + "\n" + a.getString(R.string.ai_test_need_model);
                        } else {
                            msg = a.getString(R.string.ai_test_ok, list.size());
                            if (named.isEmpty() && !list.isEmpty() && (local || list.size() == 1)) {
                                final String only = list.get(0);
                                main.post(new Runnable() {
                                    @Override public void run() {
                                        if (model.getText().toString().trim().isEmpty()) model.setText(only);
                                    }
                                });
                            } else if (named.isEmpty() && !list.isEmpty()) {
                                // Fuera de la red local los modelos son de pago y de precios muy distintos: no se elige por el usuario
                                msg += "\n" + android.text.TextUtils.join(", ", list.subList(0, Math.min(8, list.size())));
                            }
                        }
                    } catch (IOException e) {
                        msg = a.getString(R.string.ai_test_fail, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                        // Se probo por https (hay clave y la direccion no parece local) y el servidor no lo habla
                        if (e instanceof javax.net.ssl.SSLException && !u.contains("://")) msg += "\n" + a.getString(R.string.ai_test_try_http);
                    } catch (RuntimeException e) {
                        msg = a.getString(R.string.ai_test_fail, e.getClass().getSimpleName());
                    }
                    final String m = AiRemote.keyInClear(u, k) ? msg + "\n" + a.getString(R.string.ai_key_in_clear) : msg;
                    main.post(new Runnable() {
                        @Override public void run() { testResult.setText(m); }
                    });
                }
            }, "ai-test");
            t.setDaemon(true);
            t.start();
        }

        // -------------------------------------------------------------- fila de modelo

        /** Fila de un modelo: nombre, detalle, estado y botones segun este descargado o no. */
        private final class ModelRow extends LinearLayout implements AiModels.Listener {
            private final AiModels.Entry entry;
            private final TextView state;
            private final ProgressBar bar;
            private final LinearLayout buttons;

            ModelRow(final AiModels.Entry e) {
                super(a);
                entry = e;
                setOrientation(VERTICAL);
                setPadding(px(18), px(10), px(18), px(10));
                LinearLayout top = new LinearLayout(a);
                top.setOrientation(HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout names = new LinearLayout(a);
                names.setOrientation(VERTICAL);
                String name = e.name + (e.selected ? "  ✓" : "");
                names.addView(text(name, 15, ink, e.selected), new LinearLayout.LayoutParams(MATCH, WRAP));
                StringBuilder sub = new StringBuilder(AiModels.sizeLabel(e.size));
                if (e.preset != null) {
                    sub.append(" · ").append(a.getString(e.preset.note));
                    if (e.preset.recommended) sub.append(" · ").append(a.getString(R.string.ai_recommended));
                    sub.append(" · ").append(e.preset.license);
                } else {
                    sub.append(" · ").append(a.getString(R.string.ai_imported_file));
                }
                names.addView(text(sub.toString(), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
                state = text("", 13, secondary, false);
                names.addView(state, new LinearLayout.LayoutParams(MATCH, WRAP));
                top.addView(names, new LinearLayout.LayoutParams(0, WRAP, 1f));
                buttons = new LinearLayout(a);
                buttons.setOrientation(HORIZONTAL);
                buttons.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(buttons, new LinearLayout.LayoutParams(WRAP, WRAP));
                addView(top, new LinearLayout.LayoutParams(MATCH, WRAP));
                bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
                bar.setMax(100);
                bar.setProgressTintList(pal.accentTint());
                bar.setProgressBackgroundTintList(ColorStateList.valueOf(pal.trackSolid));
                bar.setIndeterminateTintList(pal.accentTint());   // descarga sin Content-Length
                bar.setVisibility(GONE);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(MATCH, px(4));
                bp.topMargin = px(8);
                addView(bar, bp);
                AiModels.Download d = AiModels.active(e.file);
                if (d != null) {
                    d.listener = this;
                    showDownloading(d.done, d.total);
                } else {
                    showIdle();
                }
            }

            private void showIdle() {
                buttons.removeAllViews();
                bar.setVisibility(GONE);
                if (entry.installed) {
                    // "En uso" solo si el asistente va de verdad por el telefono (con servidor propio el modelo esta, pero no se usa)
                    state.setText(entry.selected && !AiModels.remote(a) ? R.string.ai_in_use : R.string.ai_ready);
                    if (!entry.selected) {
                        Button use = button(R.string.ai_use, true);
                        use.setOnClickListener(new OnClickListener() {
                            @Override public void onClick(View v) { AiModels.select(a, entry.file); refresh(); }
                        });
                        buttons.addView(use, buttonParams());
                    }
                    Button test = button(R.string.ai_test_model, false);
                    test.setOnClickListener(new OnClickListener() {
                        @Override public void onClick(View v) { testModel(); }
                    });
                    buttons.addView(test, buttonParams());
                    Button del = button(R.string.ai_delete, false);
                    del.setOnClickListener(new OnClickListener() {
                        @Override public void onClick(View v) { confirmDelete(); }
                    });
                    buttons.addView(del, buttonParams());
                } else {
                    state.setText(R.string.ai_not_downloaded);
                    if (entry.preset != null) {
                        Button dl = button(R.string.ai_download, true);
                        dl.setOnClickListener(new OnClickListener() {
                            @Override public void onClick(View v) {
                                AiModels.Download d = AiModels.download(a, entry.preset, ModelRow.this);
                                showDownloading(d.done, d.total);
                            }
                        });
                        buttons.addView(dl, buttonParams());
                    }
                }
            }

            private void showDownloading(long done, long total) {
                if (buttons.getChildCount() != 1 || !(buttons.getChildAt(0).getTag() instanceof String)) {
                    buttons.removeAllViews();
                    Button cancel = button(R.string.ai_cancel_download, false);
                    cancel.setTag("cancel");
                    cancel.setOnClickListener(new OnClickListener() {
                        @Override public void onClick(View v) {
                            AiModels.Download d = AiModels.active(entry.file);
                            if (d != null) d.cancel();
                            showIdle();
                            state.setText(R.string.ai_download_paused);
                        }
                    });
                    buttons.addView(cancel, buttonParams());
                }
                bar.setVisibility(VISIBLE);
                int pct = total > 0 ? (int) Math.min(100, done * 100 / total) : 0;
                bar.setIndeterminate(total <= 0);
                bar.setProgress(pct);
                state.setText(a.getString(R.string.ai_downloading, pct));
            }

            /**
             * Carga el modelo en un hilo y escribe una frase corta: muestra tokens/s y el tiempo de carga,
             * o el motivo exacto del fallo (lo mismo que veria el panel ✦ del teclado).
             */
            private void testModel() {
                final File f = new File(AiModels.dir(a), entry.file);
                state.setText(R.string.ai_testing_model);
                for (int i = 0; i < buttons.getChildCount(); i++) buttons.getChildAt(i).setEnabled(false);
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        String msg;
                        com.aurebesh.teclado.llm.LlmEngine e = null;
                        try {
                            long t0 = System.currentTimeMillis();
                            int cpus = Runtime.getRuntime().availableProcessors();
                            e = com.aurebesh.teclado.llm.LlmEngine.load(f, Math.max(1, Math.min(6, cpus - 2)));
                            long loadMs = System.currentTimeMillis() - t0;
                            List<com.aurebesh.teclado.llm.ChatMessage> msgs = new java.util.ArrayList<>();
                            msgs.add(new com.aurebesh.teclado.llm.ChatMessage("user", "Di hola en una frase corta."));
                            com.aurebesh.teclado.llm.LlmEngine.Options o = new com.aurebesh.teclado.llm.LlmEngine.Options();
                            o.maxTokens = 12;
                            o.temperature = 0f;
                            final int[] count = {0};
                            long t1 = System.currentTimeMillis();
                            e.generate(msgs, o, new com.aurebesh.teclado.llm.LlmEngine.TokenListener() {
                                @Override public boolean onToken(String piece) { count[0]++; return true; }
                            });
                            double secs = Math.max(0.001, (System.currentTimeMillis() - t1) / 1000.0);
                            msg = a.getString(R.string.ai_test_model_ok, count[0] / secs, Math.round(loadMs / 1000.0));
                        } catch (IOException ex) {
                            msg = a.getString(R.string.ai_test_model_fail, AiRunner.describe(ex));
                        } catch (OutOfMemoryError oom) {
                            msg = a.getString(R.string.ai_test_model_fail, a.getString(R.string.ai_err_memory));
                        } catch (RuntimeException ex) {
                            msg = a.getString(R.string.ai_test_model_fail, AiRunner.describe(ex));
                        } finally {
                            if (e != null) try { e.close(); } catch (RuntimeException ignored) { }
                        }
                        final String m = msg;
                        main.post(new Runnable() {
                            @Override public void run() {
                                state.setText(m);
                                for (int i = 0; i < buttons.getChildCount(); i++) buttons.getChildAt(i).setEnabled(true);
                            }
                        });
                    }
                }, "ai-model-test");
                t.setDaemon(true);
                t.start();
            }

            private void confirmDelete() {
                pal.dialog(a)
                        .setMessage(a.getString(R.string.ai_delete_confirm, entry.name, AiModels.sizeLabel(entry.size)))
                        .setPositiveButton(R.string.ai_delete, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                AiModels.delete(a, entry.file);
                                refresh();
                            }
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }

            @Override public void onProgress(long done, long total) { showDownloading(done, total); }

            @Override public void onFinished(File file) {
                Toast.makeText(a, R.string.ai_download_done, Toast.LENGTH_SHORT).show();
                refresh();
            }

            @Override public void onFailed(int messageRes, String detail) {
                Toast.makeText(a, a.getString(messageRes) + (detail == null ? "" : " · " + detail), Toast.LENGTH_LONG).show();
                refresh();
            }
        }

        // -------------------------------------------------------------- piezas

        private TextView text(String s, int sp, int color, boolean bold) {
            TextView t = new TextView(a);
            t.setText(s);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
            t.setTextColor(color);
            if (bold) t.setTypeface(medium);
            t.setLineSpacing(0, 1.2f);
            return t;
        }

        /** Fila con boton de radio + titulo + explicacion; toda la fila es pulsable. */
        private LinearLayout radioRow(final android.widget.RadioButton radio, int title, int sub, final OnClickListener l) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(px(56));
            row.setPadding(0, px(8), 0, px(8));
            row.setBackground(ripple(0));
            radio.setClickable(false);
            radio.setFocusable(false);
            radio.setButtonTintList(pal.accentTint());
            row.addView(radio, new LinearLayout.LayoutParams(WRAP, WRAP));
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(VERTICAL);
            col.addView(text(a.getString(title), 15, ink, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(text(a.getString(sub), 13, secondary, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            cp.leftMargin = px(6);
            row.addView(col, cp);
            row.setOnClickListener(l);
            return row;
        }

        private EditText field(String hint, int inputType) {
            EditText e = new EditText(a);
            e.setHint(hint);
            e.setInputType(inputType);
            e.setSingleLine(true);
            e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            e.setTextColor(ink);
            e.setHintTextColor(secondary);
            e.setMinHeight(px(48));
            e.setBackgroundTintList(pal.fieldTint());   // subrayado con el acento del tema, no el de Material
            return e;
        }

        /**
         * Etiqueta fija de un campo: los lectores de pantalla la leen como su nombre (labelFor). No se le pone
         * contentDescription al campo: en uno editable se diria EN LUGAR de lo escrito (la direccion guardada no se oia).
         */
        private TextView label(int res, EditText forField) {
            TextView t = text(a.getString(res), 13, ink, true);
            if (forField.getId() == View.NO_ID) forField.setId(View.generateViewId());
            forField.setSaveEnabled(false);              // su texto sale de las preferencias, no del estado guardado por id
            t.setLabelFor(forField.getId());
            return t;
        }

        private LinearLayout.LayoutParams labelParams() {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
            p.topMargin = px(12);
            return p;
        }

        private LinearLayout.LayoutParams fieldParams() {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
            p.topMargin = px(2);
            return p;
        }

        private LinearLayout.LayoutParams buttonParams() {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, px(48));   // 48 dp para el dedo (antes 36)
            p.leftMargin = px(6);
            return p;
        }

        private Button button(int label, boolean primary) {
            Button b = new Button(a);
            b.setText(label);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setTypeface(medium);
            b.setStateListAnimator(null);
            b.setMinHeight(0);
            b.setMinimumHeight(px(48));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(px(14), 0, px(14), 0);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(primary ? pal.accent : pal.surface2);
            bg.setCornerRadius(px(12));
            // La pastilla que se ve sigue midiendo 36 dp: los 6 de arriba y de abajo son solo zona de toque
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? AppPalette.alpha(pal.onAccent, 0x33) : pal.ripple),
                    new android.graphics.drawable.InsetDrawable(bg, 0, px(6), 0, px(6)), null));
            b.setPadding(px(14), 0, px(14), 0);         // despues del fondo: el InsetDrawable trae su propio relleno
            b.setTextColor(primary ? pal.onAccent : ink);
            return b;
        }

        private View dividerLine() {
            View v = new View(a);
            v.setBackgroundColor(divider);
            return v;
        }

        private RippleDrawable ripple(int base) {
            GradientDrawable content = new GradientDrawable();
            content.setColor(base);
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(0xFFFFFFFF);
            return new RippleDrawable(ColorStateList.valueOf(pal.ripple), content, mask);
        }

        private static void setIfDifferent(EditText e, String s) {
            if (!e.getText().toString().equals(s)) e.setText(s);
        }

        private int px(float dps) { return Math.round(dps * dp); }
    }
}
