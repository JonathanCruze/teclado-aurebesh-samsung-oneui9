package com.aurebesh.teclado;

import android.content.Context;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Textos de la app de ajustes que, antes que cortarse, encogen la letra: con la letra del sistema grande, en aleman o
 * en un telefono estrecho, un rotulo de una linea ya no pierde el final ("Desactivad", "Vibrac…") ni se parte por
 * donde caiga ("Portapape-les"). Todo se decide al medir, con el ancho real de cada pieza, y la letra solo se toca
 * cuando el tamaño que hace falta cambia (medir dos veces lo mismo no pide otra pasada).
 */
final class FitText {
    private FitText() {}

    /** Suelo de la letra encogida: 10 dp reales, o el tamaño normal si ya es menor. */
    private static float floorPx(float basePx, DisplayMetrics m) {
        return Math.min(basePx, 10f * m.density);
    }

    private static float basePx(Context c, float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, c.getResources().getDisplayMetrics());
    }

    /**
     * Fila de botones de texto de una linea. Si algun rotulo no cabe en su boton, encoge la letra de TODOS a la vez (la
     * fila sigue pareja). Con {@code shared} los botones no miden lo mismo: cada uno toma el ancho de su rotulo y lo que
     * sobra se reparte (el indice de secciones); la letra solo encoge si la suma no cabe. Sin {@code shared} los botones
     * son iguales (las opciones de un ajuste) y manda el rotulo mas largo.
     */
    static final class Row extends LinearLayout {
        private final float base, floor;
        private final boolean shared;
        private final TextPaint probe = new TextPaint();

        Row(Context c, float baseSp, boolean shared) {
            super(c);
            setOrientation(HORIZONTAL);
            this.base = basePx(c, baseSp);
            this.floor = floorPx(base, c.getResources().getDisplayMetrics());
            this.shared = shared;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED) return;
            float want = fitted();
            boolean changed = false;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (!(v instanceof TextView) || Math.abs(((TextView) v).getTextSize() - want) < 0.01f) continue;
                ((TextView) v).setTextSize(TypedValue.COMPLEX_UNIT_PX, want);
                changed = true;
            }
            if (changed) super.onMeasure(widthSpec, heightSpec);
        }

        /**
         * Tamaño de letra (px) con el que todos los rotulos caben: el normal, o el mayor por debajo que quepa. Se
         * comprueba midiendo a cada tamaño que se prueba: el ancho de un texto no crece en proporcion exacta a su letra.
         */
        private float fitted() {
            float size = base;
            for (int guard = 0; guard < 48; guard++) {
                float ratio = ratioAt(size);
                if (ratio >= 1f || size <= floor) break;
                size = Math.max(floor, Math.min(size - 1f, (float) Math.floor(size * ratio)));
            }
            return size;
        }

        /** Con esa letra: 1 si todos los rotulos caben; si no, por cuanto habria que multiplicarla (menos de 1). */
        private float ratioAt(float size) {
            float text = 0, room = 0, worst = 1f;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (!(v instanceof TextView) || v.getVisibility() == GONE) continue;
                TextView t = (TextView) v;
                probe.set(t.getPaint());
                probe.setTextSize(size);
                CharSequence s = t.getText();
                float need = probe.measureText(s, 0, s.length());
                float slot = t.getMeasuredWidth() - t.getPaddingLeft() - t.getPaddingRight() - 2;   // 2 px de holgura por el redondeo
                text += need;
                room += slot;
                if (slot > 0 && need > slot) worst = Math.min(worst, slot / need);
            }
            if (shared) return text > room && room > 0 ? room / text : 1f;
            return worst;
        }
    }

    /**
     * Rotulo que no se parte dentro de una palabra. En varias lineas ({@code oneLine} false) parte solo por los
     * espacios y los guiones opcionales del texto: si una palabra no cabe en el ancho, encoge la letra hasta que quepa.
     * En una linea ({@code oneLine}) encoge hasta {@code minScale} del tamaño normal y, si ni asi cabe, pasa a dos
     * lineas en vez de acabar en puntos suspensivos (el titulo de una pagina).
     */
    static final class Label extends TextView {
        private final float base, floor, minScale;
        private final boolean oneLine;
        private final TextPaint probe = new TextPaint();

        Label(Context c, float baseSp, boolean oneLine, float minScale) {
            super(c);
            this.base = basePx(c, baseSp);
            this.floor = floorPx(base, c.getResources().getDisplayMetrics());
            this.oneLine = oneLine;
            this.minScale = minScale;
            setTextSize(TypedValue.COMPLEX_UNIT_PX, base);
            if (oneLine) setMaxLines(1);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            float room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight() - 2;
            if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && room > 0) {
                probe.set(getPaint());
                // El mayor tamaño al que cabe, midiendo a cada tamaño que se prueba (el ancho no crece en proporcion exacta)
                float lowest = oneLine ? Math.max(floor, base * minScale) : floor;
                float want = base;
                boolean fits = false;
                for (int guard = 0; guard < 48; guard++) {
                    float need = need(want);
                    fits = need <= room;
                    if (fits || want <= lowest) break;
                    want = Math.max(lowest, Math.min(want - 1f, (float) Math.floor(want * room / need)));
                }
                if (oneLine) {
                    // Ni encogida cabe en una linea: dos lineas a un tamaño legible, nunca puntos suspensivos
                    int lines = fits ? 1 : 2;
                    if (!fits) want = Math.max(lowest, (float) Math.floor(base * 0.75f));
                    if (lines != getMaxLines()) setMaxLines(lines);
                }
                if (Math.abs(getTextSize() - want) >= 0.01f) setTextSize(TypedValue.COMPLEX_UNIT_PX, want);
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        /** Ancho (px) que hace falta con esa letra: el texto entero en una linea o, en varias, su trozo mas largo que no se parte. */
        private float need(float size) {
            probe.setTextSize(size);
            return oneLine ? probe.measureText(getText(), 0, length()) : widestPiece();
        }

        /** Ancho del trozo mas largo que no se puede partir: entre espacios o guiones (escritos u opcionales). */
        private float widestPiece() {
            CharSequence s = getText();
            float widest = 0, hyphen = probe.measureText("-");
            int start = 0;
            for (int i = 0; i <= s.length(); i++) {
                boolean end = i == s.length();
                char c = end ? ' ' : s.charAt(i);
                boolean soft = c == '\u00AD';
                if (!end && !soft && !Character.isWhitespace(c) && c != '-') continue;
                int stop = !end && c == '-' ? i + 1 : i;     // el guion escrito se queda con su trozo
                if (stop > start) widest = Math.max(widest, probe.measureText(s, start, stop) + (soft ? hyphen : 0));
                start = i + 1;
            }
            return widest;
        }
    }
}
