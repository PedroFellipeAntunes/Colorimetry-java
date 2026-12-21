package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.ValidationMode;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.hue.Hsb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * ValidationMode: RESOLVE gives the same result as ColorConverter.clip
 * (clamp, hue wrapped), ERROR throws for out-of-range bounded channels.
 */
class ValidationTests {
    @AfterEach
    void resetMode() {
        ColorValue.setValidationMode(ValidationMode.NONE);
    }

    /**
     * Supplies every registered color space, named by its display name.
     *
     * @return registered spaces as named arguments
     */
    static Stream<Named<ColorSpace>> registeredSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream().map(space -> Named.of(space.displayName(), space));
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
        ColorValue.setValidationMode(ValidationMode.RESOLVE);

        for (boolean low : new boolean[] {true, false}) {
            double[] raw = outOfRange(space, low);
            double[] resolved = ColorValue.of(space, raw).get();
            double[] clipped = ColorConverter.clip(space, raw);

            assertArrayEquals(clipped, resolved, 1e-12, () -> Arrays.toString(raw));
        }
    }

    /**
     * Supplies every registered cylindrical space.
     *
     * @return cylindrical spaces as named arguments
     */
    static Stream<Named<ColorSpace>> cylindricalSpaces() {
        return registeredSpaces().filter(named -> named.getPayload().isCylindrical());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cylindricalSpaces")
    void resolveWrapsHue(ColorSpace space) {
        // A hue is an angle whether or not the space declares its channel bounded
        ColorValue.setValidationMode(ValidationMode.RESOLVE);
        int hue = space.hueChannel();
        double turn = space.componentMax(hue);

        // One tenth of a turn below 0 and above a full turn
        double[] raw = space.getMidPoint();
        raw[hue] = -0.1 * turn;
        assertEquals(0.9 * turn, ColorValue.of(space, raw).get(hue), 1e-12 * turn, () -> space.displayName() + " hue below 0");

        raw[hue] = 1.1 * turn;
        assertEquals(0.1 * turn, ColorValue.of(space, raw).get(hue), 1e-12 * turn, () -> space.displayName() + " hue above a turn");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void errorRejectsBoundedChannelsOutOfRange(ColorSpace space) {
        ColorValue.setValidationMode(ValidationMode.ERROR);

        for (int channel = 0; channel < space.componentCount(); channel++) {
            if (!space.isChannelBounded(channel)) {
                continue;
            }

            double span = space.componentMax(channel) - space.componentMin(channel);

            for (double value : new double[] {space.componentMin(channel) - 0.1 * span, space.componentMax(channel) + 0.1 * span}) {
                double[] raw = space.getMidPoint();
                raw[channel] = value;

                assertThrows(IllegalArgumentException.class, () -> ColorValue.of(space, raw), () -> space.displayName() + " " + Arrays.toString(raw));
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void errorMessagesNameChannelAndValue(ColorSpace space) {
        ColorValue.setValidationMode(ValidationMode.ERROR);

        for (int channel = 0; channel < space.componentCount(); channel++) {
            String label = space.displayName() + " " + space.componentName(channel, false);

            for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
                double[] raw = space.getMidPoint();
                raw[channel] = bad;
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(space, raw));

                assertEquals(label + ": " + bad + " is not a finite number", e.getMessage());
            }

            if (space.isChannelBounded(channel)) {
                double min = space.componentMin(channel);
                double max = space.componentMax(channel);
                double[] raw = space.getMidPoint();
                raw[channel] = max + 1.0;
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(space, raw));

                assertEquals(label + ": " + (max + 1.0) + " outside of [" + min + ", " + max + "]", e.getMessage());
            }
        }

        IllegalArgumentException alpha = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(space, space.getMidPoint(), 1.5));

        assertEquals("Alpha: 1.5 outside of [0.0, 1.0]", alpha.getMessage());
    }

    @Test
    void errorRejectsAlphaOutOfRange() {
        // Alpha is checked the same way in every space; HSB carries it
        ColorValue.setValidationMode(ValidationMode.ERROR);

        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(Hsb.INSTANCE, new double[] {10, 50, 50}, 1.5));
        assertThrows(IllegalArgumentException.class, () -> ColorValue.of(Hsb.INSTANCE, new double[] {10, 50, 50}, -0.5));
    }

    @Test
    void resolveClampsAlpha() {
        ColorValue.setValidationMode(ValidationMode.RESOLVE);

        assertEquals(1.0, ColorValue.of(Hsb.INSTANCE, new double[] {10, 50, 50}, 1.5).alpha(), 0.0);
    }
}
