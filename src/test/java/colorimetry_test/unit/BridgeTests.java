package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorAwt;
import colorimetry.bridge.ColorHex;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.rgb.Bt709;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hex and AWT bridges: parse accepts only the documented formats, and the
 * output is always a valid hex string or AWT color, whatever the alpha.
 * NaN and infinity, which neither format represents, throw in every
 * validation mode instead of becoming 0.
 */
class BridgeTests {
    private static final String HEX_FORMAT = "^#[0-9A-F]{6}([0-9A-F]{2})?$";
    private static final double[] BAD = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    @AfterEach
    void restoreMode() {
        ColorValue.setValidationMode(ValidationMode.NONE);
    }

    /**
     * Builds colors with one non-finite value: each channel of an sRGB and a
     * CIE Lab color (converted to sRGB by the bridge), and the alpha. Built in
     * NONE mode, since ERROR rejects them at construction.
     *
     * @param bad non-finite value
     * @return colors carrying the value
     */
    private static ColorValue[] nonFiniteColors(double bad) {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorValue[] colors = new ColorValue[7];

        for (int channel = 0; channel < 3; channel++) {
            double[] rgb = {128, 128, 128};
            double[] lab = {50, 10, 10};
            rgb[channel] = bad;
            lab[channel] = bad;
            colors[channel] = ColorValue.of(srgb, rgb);
            colors[3 + channel] = ColorValue.of(CieLab.INSTANCE, lab);
        }

        colors[6] = ColorValue.of(srgb, new double[] {128, 128, 128}, bad);

        return colors;
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ValidationMode.class)
    void nonFiniteValuesThrow(ValidationMode mode) {
        for (double bad : BAD) {
            ColorValue.setValidationMode(ValidationMode.NONE);
            ColorValue[] colors = nonFiniteColors(bad);
            ColorValue.setValidationMode(mode);

            for (ColorValue color : colors) {
                String label = color.getSpace().displayName() + " " + Arrays.toString(color.get()) + " alpha " + color.alpha();

                assertThrows(IllegalArgumentException.class, () -> ColorHex.toHex(color), () -> "toHex of " + label);
                assertThrows(IllegalArgumentException.class, () -> ColorAwt.toAWT(color), () -> "toAWT of " + label);
            }
        }
    }

    @Test
    void readmeExample() {
        // HSB(210, 80, 90) = RGB(45.9, 137.7, 229.5), rounded to (46, 138, 230)
        assertEquals("#2E8AE6", ColorValue.of(Hsb.INSTANCE, 210, 80, 90).toHex());
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"#FF6600", "FF6600", "#ff6600", " #FF6600 ", "#FF660080", "ff660080"})
    void parseAcceptsDocumentedFormats(String hex) {
        ColorValue color = ColorValue.fromHex(hex);

        assertNotNull(color, () -> "Rejected valid hex \"" + hex + "\"");
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "#", "#F60", "#FF660", "#FF6600A", "#FF660080FF", "#-1-1-1", "+F+F+F", "FF#66#00", "#GG6600", "##FF6600"})
    void parseRejectsEverythingElse(String hex) {
        assertNull(ColorValue.fromHex(hex), () -> "Accepted invalid hex \"" + hex + "\"");
    }

    @Test
    void parseNullReturnsNull() {
        assertNull(ColorValue.fromHex(null));
    }

    @Test
    void parseReadsAlpha() {
        assertEquals(128.0 / 255.0, ColorValue.fromHex("#FF660080").alpha(), 1e-12);
    }

    @ParameterizedTest(name = "alpha = {0}")
    @ValueSource(doubles = {-0.5, -0.04, 0.0, 0.5, 1.0, 1.5})
    void toHexIsAlwaysWellFormed(double alpha) {
        String hex = ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {255, 0, 0}, alpha).toHex();

        assertTrue(hex.matches(HEX_FORMAT), () -> "Malformed hex for alpha " + alpha + ": " + hex);
    }

    @ParameterizedTest(name = "alpha = {0}")
    @ValueSource(doubles = {-0.1, 0.0, 0.5, 1.0, 1.5})
    void toAwtClampsAlpha(double alpha) {
        Color awt = ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {255, 0, 0}, alpha).toAWT();
        int expected = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255.0);

        assertEquals(expected, awt.getAlpha());
    }
}
