package colorimetry_test.unit;

import colorimetry.bridge.ColorHex;
import colorimetry.contrast.AbstractContrastMethod;
import colorimetry.contrast.ContrastMethod;
import colorimetry.contrast.Lstar;
import colorimetry.contrast.Michelson;
import colorimetry.contrast.Wcag21;
import colorimetry.contrast.Weber;
import colorimetry.registry.ContrastRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.value.ColorValue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The contrast methods of ContrastRegistry: WCAG 2.1, L* Difference and
 * Michelson are symmetric and Weber is not, each declared symmetric method
 * is, every method is finite on
 * sRGB colors other than black, a color against itself gives no contrast,
 * the reference values of WCAG 2.1 hold, and a negative Y is clamped to 0
 * while a NaN Y gives NaN.
 */
class ContrastTests {
    private static final ColorValue BLACK = ColorHex.parse("#000000");
    private static final ColorValue WHITE = ColorHex.parse("#FFFFFF");

    @Test
    void everyMethodIsSymmetricAndFiniteOffBlack() {
        Random random = new Random(5);
        ColorValue[] colors = new ColorValue[64];

        for (int k = 0; k < colors.length; k++) {
            colors[k] = ColorValue.of(Bt709.INSTANCE.gamma(), 1 + random.nextInt(255), random.nextInt(256), random.nextInt(256));
        }

        for (ContrastMethod method : new ContrastMethod[] {Wcag21.INSTANCE, Lstar.INSTANCE, Michelson.INSTANCE}) {
            assertTrue(method.isSymmetric(), method.displayName());
        }

        assertFalse(Weber.INSTANCE.isSymmetric());

        for (ContrastMethod method : ContrastRegistry.INSTANCE.getEntries()) {
            for (ColorValue a : colors) {
                for (ColorValue b : colors) {
                    double ab = a.contrast(b, method);

                    assertTrue(Double.isFinite(ab), () -> method.displayName() + " " + a + " " + b);

                    if (method.isSymmetric()) {
                        assertEquals(ab, b.contrast(a, method), () -> method.displayName() + " " + a + " " + b);
                    }
                }
            }
        }
    }

    @Test
    void aColorAgainstItselfHasNoContrast() {
        ColorValue gray = ColorHex.parse("#808080");

        for (ContrastMethod method : ContrastRegistry.INSTANCE.getEntries()) {
            double none = method == Wcag21.INSTANCE ? 1.0 : 0.0;

            for (ColorValue color : new ColorValue[] {BLACK, gray, WHITE}) {
                assertEquals(none, color.contrast(color, method), () -> method.displayName() + " " + color);
            }
        }
    }

    @Test
    void referenceValuesHold() {
        assertEquals(21.0, BLACK.contrast(WHITE, Wcag21.INSTANCE), 1e-12);
        assertEquals(100.0, BLACK.contrast(WHITE, Lstar.INSTANCE), 1e-12);
        // Weber: the first color is the target, the second the background
        assertEquals(-1.0, BLACK.contrast(WHITE, Weber.INSTANCE), 1e-12);
        assertEquals(Double.POSITIVE_INFINITY, WHITE.contrast(BLACK, Weber.INSTANCE));
        ColorValue gray = ColorHex.parse("#777777");
        double y = gray.to(XyzD65.INSTANCE).get(1);
        assertEquals((y - 1.0) / 1.0, gray.contrast(WHITE, Weber.INSTANCE), 1e-12);
        assertEquals(1.0, BLACK.contrast(WHITE, Michelson.INSTANCE), 1e-12);
        // The WCAG gray limits for text on white: #777777 below 4.5, #767676 above it
        assertEquals(4.478, ColorHex.parse("#777777").contrast(WHITE, Wcag21.INSTANCE), 5e-4);
        assertEquals(4.542, ColorHex.parse("#767676").contrast(WHITE, Wcag21.INSTANCE), 5e-4);
    }

    @Test
    void negativeLuminanceIsClampedAndNaNPropagates() {
        double[] negative = {0.0, -0.2, 0.0};
        double[] zero = {0.0, 0.0, 0.0};
        double[] gray = {0.2, 0.2, 0.2};
        double[] nan = {0.0, Double.NaN, 0.0};

        for (ContrastMethod entry : ContrastRegistry.INSTANCE.getEntries()) {
            AbstractContrastMethod method = (AbstractContrastMethod) entry;

            assertEquals(method.compute(zero, gray), method.compute(negative, gray), method.displayName());
            assertTrue(Double.isNaN(method.compute(nan, gray)), method.displayName());
        }
    }
}
