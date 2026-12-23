package com.aurebesh.teclado;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * El fondo de la pagina del juego: una malla de degradados con los colores del tema, debajo de todo el cristal.
 *
 * <ul>
 * <li>REGLA: la malla da color, no claridad. La luz de cada punto de la pagina queda entre la del fondo del tema y la
 * de sus tres manchas, que es contra lo que estan corregidas todas las tintas: lo escrito encima no pierde contraste.</li>
 * <li>Tiene color de verdad (varios tintes vecinos del acento) y no tiene costuras ni escalones.</li>
 * <li>Se calcula una vez por tamano, en pequeno. En alto contraste es un color liso.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "es-rES-w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class JuegoFondoTest {

    private static final float DP = 2.625f;
    private static final int W = 1080, H = 2400;

    private static JuegoCristal.Fondo fondo(JuegoCristal k, int w, int h) {
        JuegoCristal.Fondo f = (JuegoCristal.Fondo) k.fondoPagina();
        f.setBounds(0, 0, w, h);
        return f;
    }

    private static Bitmap pintar(JuegoCristal.Fondo f, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        f.draw(new Canvas(b));
        return b;
    }

    private static double[] luces(JuegoCristal k) {
        double baja = 1, alta = 0;
        for (int i = 0; i < 4; i++) {
            double l = AppPalette.luminance(k.malla[i]);
            baja = Math.min(baja, l);
            alta = Math.max(alta, l);
        }
        return new double[]{baja, alta};
    }

    private static float distanciaDeTinte(float a, float b) {
        float d = Math.abs(a - b) % 360f;
        return d > 180f ? 360f - d : d;
    }

    @Test
    public void losColoresDeLaMallaSalenDelTemaYNoCambianSuClaridad() {
        StringBuilder informe = new StringBuilder();
        for (Themes.Theme tema : Themes.ALL) {
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), DP);
            if (tema.id.equals(Themes.CONTRASTE.id)) {
                assertEquals("alto contraste: solo el fondo", 1, k.malla.length);
                assertEquals(k.fondo | 0xFF000000, k.malla[0]);
                continue;
            }
            assertEquals(tema.id, 7, k.malla.length);
            assertEquals("el primero es el fondo del tema", k.fondo | 0xFF000000, k.malla[0]);
            for (int i = 0; i < 3; i++) assertEquals("y los tres siguientes, sus manchas", JuegoCristal.sobre(k.manchas[i], k.fondo), k.malla[i + 1]);
            double[] luz = luces(k);
            float[] acento = new float[3];
            Color.colorToHSV(tema.accent, acento);
            informe.append(String.format(Locale.ROOT, "MEDIDA malla %-10s luz de %.4f a %.4f;", tema.id, luz[0], luz[1]));
            for (int i = 4; i < 7; i++) {
                int c = k.malla[i];
                assertEquals("opaco", 0xFF, c >>> 24);
                double l = AppPalette.luminance(c);
                informe.append(String.format(Locale.ROOT, " %06X (%.4f)", c & 0xFFFFFF, l));
                assertTrue(tema.id + ": el color " + i + " no es mas claro que la mancha mas clara: " + l, l <= luz[1] + 1e-9);
                assertTrue(tema.id + ": ni mas oscuro que lo mas oscuro de la pagina: " + l, l >= luz[0] - 0.004);
                // Vecino del acento: su tinte, o girado lo que dice MALLA_GIRO a un lado o a otro
                float[] hsv = new float[3];
                Color.colorToHSV(c, hsv);
                float giro = distanciaDeTinte(hsv[0], acento[0]);
                float esperado = i == 6 ? 0f : JuegoCristal.MALLA_GIRO;
                assertTrue(tema.id + ": el color " + i + " se aparta " + giro + " grados del acento", Math.abs(giro - esperado) <= 6f);
                assertTrue(tema.id + ": y tiene cuerpo de color: viveza " + hsv[1], hsv[1] >= 0.10f);
            }
            informe.append('\n');
        }
        System.out.print(informe);
    }

    /** La regla, sobre los pixeles: ningun punto de la pagina es mas claro ni mas oscuro que las bases del tema. */
    @Test
    public void laLuzDeCadaPuntoDeLaPaginaQuedaEntreLaDelFondoYLaDeSusManchas() {
        for (Themes.Theme tema : Themes.ALL) {
            if (tema.id.equals(Themes.CONTRASTE.id)) continue;
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), DP);
            double[] luz = luces(k);
            for (int[] t : new int[][]{{W, H}, {2400, 1080}, {945, 1050}, {1968, 2184}}) {
                JuegoCristal.Fondo f = fondo(k, t[0], t[1]);
                Bitmap grande = pintar(f, t[0], t[1]);
                // La malla tal como se calcula (sin el grano): punto a punto, con un redondeo de margen
                Bitmap malla = f.guardado();
                assertNotNull(malla);
                double min = 1, max = 0;
                for (int y = 0; y < malla.getHeight(); y++) {
                    for (int x = 0; x < malla.getWidth(); x++) {
                        double l = JuegoMedidasArnes.lum(malla.getPixel(x, y));
                        min = Math.min(min, l);
                        max = Math.max(max, l);
                    }
                }
                String d = tema.id + " " + t[0] + "x" + t[1];
                assertTrue(d + ": la malla llega a " + max + " y la base mas clara es " + luz[1], max <= luz[1] * 1.03 + 0.0015);
                assertTrue(d + ": la malla baja a " + min + " y la base mas oscura es " + luz[0], min >= luz[0] * 0.97 - 0.0015);
                // Y la pagina pintada de verdad (ampliada y con su grano): la media de cada bloque de 12 x 12
                for (int by = 0; by + 12 <= t[1]; by += 96) {
                    for (int bx = 0; bx + 12 <= t[0]; bx += 96) {
                        double s = 0;
                        for (int y = by; y < by + 12; y++) for (int x = bx; x < bx + 12; x++) s += JuegoMedidasArnes.lum(grande.getPixel(x, y));
                        double l = s / 144;
                        assertTrue(d + ": en " + bx + "," + by + " la pagina tiene luz " + l + " (bases de " + luz[0] + " a " + luz[1] + ")",
                                l <= luz[1] * 1.05 + 0.003 && l >= luz[0] * 0.95 - 0.003);
                    }
                }
            }
        }
    }

    @Test
    public void tieneColorDeVerdadYNoTieneCosturas() {
        for (Themes.Theme tema : Themes.ALL) {
            if (tema.id.equals(Themes.CONTRASTE.id)) continue;
            JuegoCristal k = new JuegoCristal(new AppPalette(tema), DP);
            JuegoCristal.Fondo f = fondo(k, W, H);
            pintar(f, W, H);
            Bitmap m = f.guardado();
            assertEquals("a un octavo de tamano", W / 8, m.getWidth());
            assertEquals(H / 8, m.getHeight());
            // Color: entre nueve puntos repartidos por la pagina hay tintes bien distintos
            int[] muestras = new int[9];
            for (int i = 0; i < 9; i++) muestras[i] = m.getPixel((int) ((0.08 + 0.42 * (i % 3)) * m.getWidth()), (int) ((0.06 + 0.44 * (i / 3)) * m.getHeight()));
            double mayor = 0;
            for (int i = 0; i < 9; i++) {
                for (int j = 0; j < i; j++) {
                    int dr = Color.red(muestras[i]) - Color.red(muestras[j]), dg = Color.green(muestras[i]) - Color.green(muestras[j]), db = Color.blue(muestras[i]) - Color.blue(muestras[j]);
                    mayor = Math.max(mayor, Math.sqrt(dr * dr + dg * dg + db * db));
                }
            }
            assertTrue(tema.id + ": la pagina es casi de un solo color (diferencia mayor " + mayor + ")", mayor >= 14);
            // Sin costuras: entre dos puntos vecinos de la malla el color cambia muy poco
            int salto = 0;
            for (int y = 0; y < m.getHeight(); y++) {
                for (int x = 0; x < m.getWidth(); x++) {
                    int p = m.getPixel(x, y);
                    if (x + 1 < m.getWidth()) salto = Math.max(salto, dif(p, m.getPixel(x + 1, y)));
                    if (y + 1 < m.getHeight()) salto = Math.max(salto, dif(p, m.getPixel(x, y + 1)));
                }
            }
            assertTrue(tema.id + ": un escalon de " + salto + " niveles entre vecinos", salto <= 4);
        }
    }

    private static int dif(int a, int b) {
        return Math.max(Math.abs(Color.red(a) - Color.red(b)), Math.max(Math.abs(Color.green(a) - Color.green(b)), Math.abs(Color.blue(a) - Color.blue(b))));
    }

    @Test
    public void seCalculaUnaVezPorTamanoYEnAltoContrasteEsLisa() {
        JuegoCristal k = new JuegoCristal(new AppPalette(Themes.NOCHE), DP);
        JuegoCristal.Fondo f = fondo(k, W, H);
        Bitmap uno = pintar(f, W, H);
        Bitmap malla = f.guardado();
        Bitmap dos = pintar(f, W, H);
        assertSame("pintar otra vez no la recalcula", malla, f.guardado());
        assertTrue("y sale igual", uno.sameAs(dos));
        f.setBounds(0, 0, H, W);
        pintar(f, H, W);
        assertNotSame("con otro tamano, si", malla, f.guardado());
        assertEquals(H / 8, f.guardado().getWidth());
        // Dos fondos del mismo tema pintan lo mismo: no hay azar suelto
        assertTrue(pintar(fondo(new JuegoCristal(new AppPalette(Themes.NOCHE), DP), W, H), W, H).sameAs(uno));

        JuegoCristal c = new JuegoCristal(new AppPalette(Themes.CONTRASTE), DP);
        Bitmap liso = pintar(fondo(c, 300, 500), 300, 500);
        int[] px = new int[300 * 500];
        liso.getPixels(px, 0, 300, 0, 0, 300, 500);
        for (int p : px) assertEquals("alto contraste: el fondo del tema y nada mas", c.fondo | 0xFF000000, p);
    }
}
