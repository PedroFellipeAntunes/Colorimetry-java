package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorAwt;
import colorimetry.bridge.ColorHex;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hex and AWT bridges: parse accepts only the documented formats, #RRGGBB,
 * #RRGGBBAA and the CSS Color 4 shorthands #RGB and #RGBA (each digit
 * doubled), with or without the #, digits in either case, surrounding
 * whitespace ignored; and the output is always a valid hex string or AWT
 * color, whatever the alpha.
 *
 * parse with a validation mode reads the same text and gives a color that
 * carries the mode; for unreadable text and null, NONE returns null while
 * RESOLVE and ERROR throw.
 *
 * toHex gives the same text as String.format with the v3.0.1 formats, for
 * every byte value in each position and a fixed-seed random set, under the
 * original default locale and under tr-TR, ar-SA, th-TH (Thai digits) and
 * fa-IR.
 *
 * NaN and infinity, which neither format represents, throw in every
 * validation mode instead of becoming 0, in any channel of every registered
 * space and in the alpha.
 */
class BridgeTests {
    private static final String HEX_FORMAT = "^#[0-9A-F]{6}([0-9A-F]{2})?$";
    private static final double[] BAD = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    /**
     * Builds colors of a space with one non-finite value: in each channel of
     * the midpoint, and in the alpha. Only NONE and RESOLVE can hold them:
     * ERROR rejects them at construction.
     *
     * @param mode validation mode of the colors
     * @param space color space
     * @param bad non-finite value
     * @return colors carrying the value
     */
    private static List<ColorValue> nonFiniteColors(ValidationMode mode, ColorSpace space, double bad) {
        List<ColorValue> colors = new ArrayList<>();

        for (int channel = 0; channel < space.componentCount(); channel++) {
            double[] raw = space.getMidPoint();
            raw[channel] = bad;
            colors.add(ColorValue.of(mode, space, raw));
        }

        colors.add(ColorValue.of(mode, space, space.getMidPoint(), bad));

        return colors;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void nonFiniteValuesThrow(ColorSpace space) {
        for (ValidationMode mode : new ValidationMode[] {ValidationMode.NONE, ValidationMode.RESOLVE}) {
            for (double bad : BAD) {
                List<ColorValue> colors = nonFiniteColors(mode, space, bad);

                for (ColorValue color : colors) {
                    String label = mode + ": " + space.displayName() + " " + Arrays.toString(color.get()) + " alpha " + color.alpha();

                    assertThrows(IllegalArgumentException.class, () -> ColorHex.toHex(color), () -> "toHex of " + label);
                    assertThrows(IllegalArgumentException.class, () -> ColorAwt.toAWT(color), () -> "toAWT of " + label);
                }
            }
        }
    }

    @Test
    void readmeExample() {
        // HSB(210, 80, 90) = RGB(45.9, 137.7, 229.5), rounded to (46, 138, 230)
        assertEquals("#2E8AE6", ColorHex.toHex(ColorValue.of(Hsb.INSTANCE, 210, 80, 90)));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"#FF6600", "FF6600", "#ff6600", " #FF6600 ", "#FF660080", "ff660080"})
    void parseAcceptsDocumentedFormats(String hex) {
        ColorValue color = ColorHex.parse(hex);

        assertNotNull(color, () -> "Rejected valid hex \"" + hex + "\"");
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
    }

    // 3 digits: each doubled, #F60 is #FF6600
    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"#F60", "F60", "#f60", "f60", " #F60 ", "\t#f60\n", "#F608", "f608", " #f608 "})
    void parseAcceptsShorthands(String hex) {
        ColorValue color = ColorHex.parse(hex);

        assertNotNull(color, () -> "Rejected valid hex \"" + hex + "\"");
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
    }

    // The 4-digit shorthand doubles the alpha digit too: 8 is 0x88; 3 digits and 6 digits are opaque
    @Test
    void parseReadsShorthandAlpha() {
        assertEquals(0x88 / 255.0, ColorHex.parse("#F608").alpha(), 1e-12);
        assertEquals(0x88 / 255.0, ColorHex.parse("#ff660088").alpha(), 1e-12);
        assertEquals(1.0, ColorHex.parse("#F60").alpha());
        assertEquals(1.0, ColorHex.parse("#FF6600").alpha());
        assertArrayEquals(new double[] {0x11, 0x22, 0x33}, ColorHex.parse("#123").get(), 0.0);
        assertEquals(ColorHex.parse("#AbCd"), ColorHex.parse("aabbccdd"));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "#", "F", "#F", "#F6", "#FF660", "#FF6600A", "#FF660080F", "#FF660080FF", "#-1-1-1", "+F+F+F", "FF#66#00", "#GG6600", "##FF6600", "##F60", "#G60", "#F6G", "#F 60", "# F60", "#F60 8", "0xF60"})
    void parseRejectsEverythingElse(String hex) {
        assertNull(ColorHex.parse(hex), () -> "Accepted invalid hex \"" + hex + "\"");
    }

    @Test
    void parseNullReturnsNull() {
        assertNull(ColorHex.parse(null));
    }

    @Test
    void parseReadsAlpha() {
        assertEquals(128.0 / 255.0, ColorHex.parse("#FF660080").alpha(), 1e-12);
    }

    @Test
    void parseNoneReturnsNullForUnreadableText() {
        ColorValue color = ColorHex.parse(ValidationMode.NONE, " #f60 ");

        assertEquals(ValidationMode.NONE, color.mode());
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
        assertNull(ColorHex.parse(ValidationMode.NONE, "#GG6600"));
        assertNull(ColorHex.parse(ValidationMode.NONE, null));
    }

    @Test
    void parseResolveThrowsForUnreadableText() {
        ColorValue color = ColorHex.parse(ValidationMode.RESOLVE, " #f60 ");

        assertEquals(ValidationMode.RESOLVE, color.mode());
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> ColorHex.parse(ValidationMode.RESOLVE, "#GG6600"));
        assertThrows(IllegalArgumentException.class, () -> ColorHex.parse(ValidationMode.RESOLVE, null));
    }

    @Test
    void parseErrorThrowsForUnreadableText() {
        ColorValue color = ColorHex.parse(ValidationMode.ERROR, "FF660080");

        assertEquals(ValidationMode.ERROR, color.mode());
        assertArrayEquals(new double[] {255, 102, 0}, color.get(), 0.0);
        assertEquals(128.0 / 255.0, color.alpha(), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> ColorHex.parse(ValidationMode.ERROR, "#GG6600"));
        assertThrows(IllegalArgumentException.class, () -> ColorHex.parse(ValidationMode.ERROR, null));
    }

    @Test
    void parseRequiresAMode() {
        assertThrows(IllegalArgumentException.class, () -> ColorHex.parse(null, "#FF6600"));
    }

    @ParameterizedTest(name = "alpha = {0}")
    @ValueSource(doubles = {-0.5, -0.04, 0.0, 0.5, 1.0, 1.5})
    void toHexIsAlwaysWellFormed(double alpha) {
        String hex = ColorHex.toHex(ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {255, 0, 0}, alpha));

        assertTrue(hex.matches(HEX_FORMAT), () -> "Malformed hex for alpha " + alpha + ": " + hex);
    }

    /**
     * Byte values for the hex comparison: every value from 0 to 255 in each
     * position (red, green and blue with alpha opaque and with alpha 128,
     * and alpha itself), with fixed values elsewhere that hold both digits
     * and letters, then a fixed-seed random set.
     *
     * @return red, green, blue and alpha bytes
     */
    private static List<int[]> hexCases() {
        int[] fixed = {0x1F, 0xA0, 0x7E};
        List<int[]> cases = new ArrayList<>();

        for (int alpha : new int[] {255, 128}) {
            for (int position = 0; position < 3; position++) {
                for (int value = 0; value <= 255; value++) {
                    int[] rgba = {fixed[0], fixed[1], fixed[2], alpha};
                    rgba[position] = value;
                    cases.add(rgba);
                }
            }
        }

        for (int value = 0; value <= 255; value++) {
            cases.add(new int[] {fixed[0], fixed[1], fixed[2], value});
        }

        Random random = new Random(20261221L);

        for (int k = 0; k < 4096; k++) {
            int alpha = random.nextBoolean() ? 255 : random.nextInt(256);
            cases.add(new int[] {random.nextInt(256), random.nextInt(256), random.nextInt(256), alpha});
        }

        return cases;
    }

    /**
     * toHex gives the same text as String.format with the formats of
     * v3.0.1, which use the default locale, for every case of
     * {@link #hexCases()}. Runs with the original default locale and with
     * defaults whose formatting differs from English (Turkish casing,
     * Arabic, Thai and Persian digits); every default is restored
     * afterwards.
     *
     * @param tag language tag of the default locale, or "original"
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"original", "tr-TR", "ar-SA", "th-TH-u-nu-thai", "fa-IR"})
    void toHexMatchesStringFormat(String tag) {
        Locale original = Locale.getDefault();
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        try {
            if (!tag.equals("original")) {
                Locale.setDefault(Locale.forLanguageTag(tag));
            }

            for (int[] rgba : hexCases()) {
                String expected = rgba[3] < 255
                    ? String.format("#%02X%02X%02X%02X", rgba[0], rgba[1], rgba[2], rgba[3])
                    : String.format("#%02X%02X%02X", rgba[0], rgba[1], rgba[2]);
                String actual = ColorHex.toHex(ColorValue.of(srgb, new double[] {rgba[0], rgba[1], rgba[2]}, rgba[3] / 255.0));

                assertEquals(expected, actual, () -> "Bytes " + Arrays.toString(rgba) + " under " + tag);
            }
        } finally {
            Locale.setDefault(original);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
        }
    }

    @ParameterizedTest(name = "alpha = {0}")
    @ValueSource(doubles = {-0.1, 0.0, 0.5, 1.0, 1.5})
    void toAwtClampsAlpha(double alpha) {
        Color awt = ColorAwt.toAWT(ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {255, 0, 0}, alpha));
        int expected = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255.0);

        assertEquals(expected, awt.getAlpha());
    }
}
