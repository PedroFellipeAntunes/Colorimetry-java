package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.ValidationMode;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.BrokenSpace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Non-finite values in the conversion pipeline.
 *
 * Uses {@link BrokenSpace}, whose fromParent produces NaN from valid input,
 * to check that a NaN result from finite input throws instead of being
 * returned silently, and that the message names the failing step and the
 * conversion chain. Non-finite input (NaN, infinity) propagates in NONE and
 * RESOLVE mode and is never mapped to a color, from every space to every
 * space, even where a space ignores the channel; ERROR mode rejects it.
 */
class NaNDetectionTests {
    private static final double[] BAD = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    /**
     * Supplies every registered space.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> spaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .map(space -> Named.of(space.displayName(), space));
    }

    @AfterEach
    void restoreMode() {
        ColorValue.setValidationMode(ValidationMode.NONE);
    }

    /**
     * Converts sRGB colors with one non-finite channel to a space and checks
     * the result still carries a non-finite value.
     *
     * @param target target space
     */
    private static void assertPropagates(ColorSpace target) {
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        for (double bad : BAD) {
            for (int channel = 0; channel < 3; channel++) {
                double[] input = {128, 128, 128};
                input[channel] = bad;

                double[] out = ColorValue.of(srgb, input).to(target).get();
                String label = "sRGB " + Arrays.toString(input) + " -> " + target.displayName() + " " + Arrays.toString(out);

                assertFalse(ColorTestUtil.allFinite(out), () -> label + " became a color");
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesInNone(ColorSpace target) {
        assertPropagates(target);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesInResolve(ColorSpace target) {
        ColorValue.setValidationMode(ValidationMode.RESOLVE);
        assertPropagates(target);
    }

    /**
     * Converts colors of a source space with one non-finite channel to every
     * registered space, through {@link ColorValue#to(ColorSpace)} and
     * {@link ColorConverter#convertRaw}, and checks every result still
     * carries a non-finite value. The base colors are the minimum, middle
     * and maximum of every channel, so black, white and saturation 0 (where
     * spaces drop a channel) are included.
     *
     * @param source source space
     */
    private static void assertPropagatesFrom(ColorSpace source) {
        int n = source.componentCount();

        for (double fraction : new double[] {0.0, 0.5, 1.0}) {
            for (int channel = 0; channel < n; channel++) {
                for (double bad : BAD) {
                    double[] input = new double[n];

                    for (int i = 0; i < n; i++) {
                        input[i] = source.componentMin(i) + fraction * (source.componentMax(i) - source.componentMin(i));
                    }

                    input[channel] = bad;

                    for (ColorSpace target : ColorSpaceRegistry.INSTANCE.getEntries()) {
                        double[] viaTo = ColorValue.of(source, input).to(target).get();
                        double[] viaRaw = ColorConverter.convertRaw(source, target, input);
                        String label = source.displayName() + " " + Arrays.toString(input) + " -> " + target.displayName();

                        assertFalse(ColorTestUtil.allFinite(viaTo), () -> label + " by to() became " + Arrays.toString(viaTo));
                        assertFalse(ColorTestUtil.allFinite(viaRaw), () -> label + " by convertRaw became " + Arrays.toString(viaRaw));
                    }
                }
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesFromEverySpaceInNone(ColorSpace source) {
        assertPropagatesFrom(source);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesFromEverySpaceInResolve(ColorSpace source) {
        ColorValue.setValidationMode(ValidationMode.RESOLVE);
        assertPropagatesFrom(source);
    }

    @Test
    void droppedChannelBecomesNaNInEveryChannel() {
        // HSB hue does not count at saturation 0: the space alone gives black,
        // the converter turns the whole result into NaN
        double[] out = ColorConverter.convert(Hsb.INSTANCE, Bt709.INSTANCE.gamma(), new double[] {Double.NaN, 0, 0});

        for (double v : out) {
            assertTrue(Double.isNaN(v), () -> Arrays.toString(out));
        }
    }

    @Test
    void conversionKeepsAlpha() {
        ColorValue c = ColorValue.of(Hsb.INSTANCE, new double[] {Double.NaN, 0, 0}, 0.25);

        assertEquals(0.25, c.to(Bt709.INSTANCE.gamma()).alpha(), 0.0);
    }

    @Test
    void hslNaNHueIsNotGray() {
        // The hue sector test failed for NaN and fell into the floor zone, giving gray
        for (double bad : BAD) {
            double[] hsl = Hsl.INSTANCE.toParent(new double[] {bad, 50, 50});
            double[] hcl = Hcl.INSTANCE.toParent(new double[] {bad, 50, 50});

            assertFalse(ColorTestUtil.allFinite(hsl), () -> "HSL hue " + bad + " gave " + Arrays.toString(hsl));
            assertFalse(ColorTestUtil.allFinite(hcl), () -> "HCL hue " + bad + " gave " + Arrays.toString(hcl));
        }
    }

    @Test
    void resolveKeepsNonFiniteValues() {
        ColorValue.setValidationMode(ValidationMode.RESOLVE);
        ColorValue c = ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {Double.NaN, Double.POSITIVE_INFINITY, 300}, Double.NaN);

        assertTrue(Double.isNaN(c.get(0)));
        assertEquals(Double.POSITIVE_INFINITY, c.get(1));
        assertEquals(255.0, c.get(2));
        assertTrue(Double.isNaN(c.alpha()));
    }

    @Test
    void errorRejectsNonFiniteInUnboundedChannel() {
        ColorValue.setValidationMode(ValidationMode.ERROR);

        for (double bad : BAD) {
            assertThrows(IllegalArgumentException.class, () -> ColorValue.of(XyzD65.INSTANCE, 0.5, bad, 0.5));
            assertThrows(IllegalArgumentException.class, () -> ColorValue.of(XyzD65.INSTANCE, new double[] {0.5, 0.5, 0.5}, bad));
        }
    }

    @Test
    void nanResultThrows() {
        assertThrows(ArithmeticException.class, () ->
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0}));
    }

    @Test
    void messageNamesStepAndChain() {
        ArithmeticException e = assertThrows(ArithmeticException.class, () ->
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0}));

        String message = e.getMessage();

        assertTrue(message.contains("BrokenSpace.fromParent()"), () -> "Step missing from message: " + message);
        assertTrue(message.contains("BT.709 Gamma -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace"), () -> "Chain missing from message: " + message);
    }

    @Test
    void colorValueConversionThrows() {
        ColorValue red = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0);

        assertThrows(ArithmeticException.class, () -> red.to(BrokenSpace.INSTANCE));
    }
}
