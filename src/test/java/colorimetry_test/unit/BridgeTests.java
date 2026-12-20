package colorimetry_test.unit;

import colorimetry.ColorValue;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.rgb.Bt709;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hex and AWT bridges: parse accepts only the documented formats, and the
 * output is always a valid hex string or AWT color, whatever the alpha.
 */
class BridgeTests {
    private static final String HEX_FORMAT = "^#[0-9A-F]{6}([0-9A-F]{2})?$";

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
    @ValueSource(strings = {"", "#", "#F60", "#FF660", "#FF6600A", "#FF660080FF", "#-1-1-1", "+F+F+F", "#+F+F+F", "FF#66#00", "#GG6600", "##FF6600"})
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
