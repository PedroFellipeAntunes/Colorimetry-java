package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.grayscale.luma.Bt709Luma;
import colorimetry.metric.Euclidean;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hsb;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ValidationMode: RESOLVE gives the same result as ColorSpace.clipToBounds
 * (clamp, hue wrapped) when the clipped values are in the space's gamut, and
 * a result in the gamut otherwise; ERROR throws for out-of-range bounded
 * channels.
 */
class ValidationTests {
    private static final double GAMUT_TOLERANCE = 1e-6;

    /**
     * Supplies every registered color space, named by its display name.
     *
     * @return registered spaces as named arguments
     */
    static Stream<Named<ColorSpace>> registeredSpaces() {
        return TestSpaces.registered();
    }

    /**
     * Raw values below the minimum (low = true) or above the maximum of
     * every channel.
     *
     * @param space color space
     * @param low true for below the minimum
     * @return out-of-range raw values
     */
    private static double[] outOfRange(ColorSpace space, boolean low) {
        double[] raw = new double[space.componentCount()];

        for (int i = 0; i < raw.length; i++) {
            double span = space.componentMax(i) - space.componentMin(i);

            raw[i] = low ? space.componentMin(i) - 0.1 * span : space.componentMax(i) + 0.1 * span;
        }

        return raw;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void resolveMatchesClip(ColorSpace space) {
        for (boolean low : new boolean[] {true, false}) {
            double[] raw = outOfRange(space, low);
            double[] resolved = ColorValue.of(ValidationMode.RESOLVE, space, raw).get();
            double[] clipped = space.clipToBounds(raw);

            if (space.isWithinGamut(clipped, GAMUT_TOLERANCE, 0.0)) {
                assertArrayEquals(clipped, resolved, 1e-12, () -> Arrays.toString(raw));
            } else {
                assertTrue(space.isWithinGamut(resolved, GAMUT_TOLERANCE, 0.0), () -> Arrays.toString(raw) + " resolved to " + Arrays.toString(resolved));
            }
        }
    }

    /**
     * Supplies every registered cylindrical space.
     *
     * @return cylindrical spaces as named arguments
     */
    static Stream<Named<ColorSpace>> cylindricalSpaces() {
        return TestSpaces.registered(ColorSpace::isCylindrical);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cylindricalSpaces")
    void resolveWrapsHue(ColorSpace space) {
        // A hue is an angle whether or not the space declares its channel bounded
        int hue = space.hueChannel();
        double turn = space.componentMax(hue);

        // One tenth of a turn below 0 and above a full turn
        double[] raw = space.getMidPoint();
        raw[hue] = -0.1 * turn;
        assertEquals(0.9 * turn, ColorValue.of(ValidationMode.RESOLVE, space, raw).get(hue), 1e-12 * turn, () -> space.displayName() + " hue below 0");

        raw[hue] = 1.1 * turn;
        assertEquals(0.1 * turn, ColorValue.of(ValidationMode.RESOLVE, space, raw).get(hue), 1e-12 * turn, () -> space.displayName() + " hue above a turn");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void errorRejectsBoundedChannelsOutOfRange(ColorSpace space) {
        for (int channel = 0; channel < space.componentCount(); channel++) {
            if (!space.isChannelBounded(channel)) {
                continue;
            }

            double span = space.componentMax(channel) - space.componentMin(channel);

            for (double value : new double[] {space.componentMin(channel) - 0.1 * span, space.componentMax(channel) + 0.1 * span}) {
                double[] raw = space.getMidPoint();
                raw[channel] = value;

                assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, raw), () -> space.displayName() + " " + Arrays.toString(raw));
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void errorMessagesNameChannelAndValue(ColorSpace space) {
        for (int channel = 0; channel < space.componentCount(); channel++) {
            String label = space.displayName() + " " + space.componentName(channel, false);

            for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
                double[] raw = space.getMidPoint();
                raw[channel] = bad;
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, raw));

                assertEquals(label + ": " + bad + " is not a finite number", e.getMessage());
            }

            if (space.isChannelBounded(channel)) {
                double min = space.componentMin(channel);
                double max = space.componentMax(channel);
                double[] raw = space.getMidPoint();
                raw[channel] = max + 1.0;
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, raw));

                assertEquals(label + ": " + (max + 1.0) + " outside of [" + min + ", " + max + "]", e.getMessage());
            }
        }

        IllegalArgumentException alpha = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, space.getMidPoint(), 1.5));

        assertEquals("Alpha: 1.5 outside of [0.0, 1.0]", alpha.getMessage());
    }

    @Test
    void errorRejectsAlphaOutOfRange() {
        // Alpha is checked the same way in every space; HSB carries it
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, new double[] {10, 50, 50}, 1.5));
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, new double[] {10, 50, 50}, -0.5));
    }

    @Test
    void resolveClampsAlpha() {
        assertEquals(1.0, ColorValue.of(ValidationMode.RESOLVE, Hsb.INSTANCE, new double[] {10, 50, 50}, 1.5).alpha(), 0.0);
    }

    @Test
    void factoriesWithoutModeUseNone() {
        assertEquals(ValidationMode.NONE, ColorValue.of(Hsb.INSTANCE, 10, 50, 50).mode());
        assertEquals(ValidationMode.NONE, ColorValue.of(Hsb.INSTANCE, new double[] {10, 50, 50}, 0.5).mode());
        assertEquals(ValidationMode.NONE, ColorValue.ofNormalized(Hsb.INSTANCE, 0.1, 0.5, 0.5).mode());
        assertEquals(ValidationMode.NONE, ColorValue.ofNormalized(Hsb.INSTANCE, new double[] {0.1, 0.5, 0.5}, 0.5).mode());
        // NONE keeps an out-of-range value
        assertEquals(150.0, ColorValue.of(Hsb.INSTANCE, 10, 150, 50).get(1), 0.0);
    }

    @Test
    void resultsKeepTheReceiversMode() {
        for (ValidationMode mode : ValidationMode.values()) {
            ColorValue color = ColorValue.of(mode, Hsb.INSTANCE, 10, 50, 50);
            ColorValue other = ColorValue.of(Hsb.INSTANCE, 200, 20, 80);

            assertEquals(mode, color.mode());
            assertEquals(mode, color.to(CieLab.INSTANCE).mode(), () -> mode + " to");
            assertEquals(mode, color.to(Hsb.INSTANCE).mode(), () -> mode + " to the same space");
            assertEquals(mode, color.toGrayscale(Bt709Luma.INSTANCE).mode(), () -> mode + " toGrayscale");
            assertEquals(mode, color.lerp(other, 0.5).mode(), () -> mode + " lerp");
            assertEquals(mode, ColorValue.ofNormalized(mode, Hsb.INSTANCE, 0.1, 0.5, 0.5).mode());
        }
    }

    @Test
    void anotherSpaceIsResolvedWithTheReceiversMode() {
        ColorValue lab = ColorValue.of(CieLab.INSTANCE, 50, 20, -30);

        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, 10, 50, 50).lerp(lab, 0.5));
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, 10, 50, 50).distance(lab, Euclidean.INSTANCE));

        ColorValue resolve = ColorValue.of(ValidationMode.RESOLVE, Hsb.INSTANCE, 10, 50, 50);
        double[] labInHsb = lab.to(Hsb.INSTANCE).get();

        assertEquals(Euclidean.INSTANCE.compute(resolve.get(), labInHsb), resolve.distance(lab, Euclidean.INSTANCE), 1e-12);
    }

    @Test
    void withModeValidatesWithTheNewMode() {
        ColorValue loose = ColorValue.of(Hsb.INSTANCE, new double[] {10, 150, 50}, 1.5);
        ColorValue resolved = loose.withMode(ValidationMode.RESOLVE);

        assertEquals(ValidationMode.RESOLVE, resolved.mode());
        assertEquals(100.0, resolved.get(1), 0.0);
        assertEquals(1.0, resolved.alpha(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> loose.withMode(ValidationMode.ERROR));
        assertEquals(ValidationMode.NONE, resolved.withMode(ValidationMode.NONE).mode());
    }

    @Test
    void nullModeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of((ValidationMode) null, Hsb.INSTANCE, 10, 50, 50));
        assertThrows(IllegalArgumentException.class, () -> ColorValue.ofNormalized((ValidationMode) null, Hsb.INSTANCE, 0.1, 0.5, 0.5));
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(Hsb.INSTANCE, 10, 50, 50).withMode(null));
    }
}
