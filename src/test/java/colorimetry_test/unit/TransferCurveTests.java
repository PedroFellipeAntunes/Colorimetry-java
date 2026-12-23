package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Transfer curves of every registered RGB space are mirrored for negative
 * values and extend past the maximum, so out-of-gamut values stay finite
 * and round-trip exactly.
 */
class TransferCurveTests {
    private static final double[][] OUT_OF_RANGE = {
        {-127.5, 0.0, 0.0},
        {-1.0, -255.0, 300.0},
        {510.0, 0.5, -0.5}
    };

    /**
     * Registered bounded spaces whose parent is the linear variant of an RGB
     * space: every gamma variant, plus other curves on RGB primaries such as
     * SMPTE 240M.
     *
     * @return named encoded RGB spaces
     */
    static Stream<Named<ColorSpace>> encodedRgbSpaces() {
        return TestSpaces.registered(TestSpaces::isEncodedRgb);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("encodedRgbSpaces")
    void outOfRangeRoundTrip(ColorSpace space) {
        for (double[] raw : OUT_OF_RANGE) {
            double[] linear = space.toParent(raw);
            double[] back = space.fromParent(linear);

            assertTrue(Arrays.stream(linear).allMatch(Double::isFinite), () -> "Non-finite decode of " + Arrays.toString(raw) + ": " + Arrays.toString(linear));
            assertArrayEquals(raw, back, 1e-9, () -> Arrays.toString(raw) + " -> " + Arrays.toString(back));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("encodedRgbSpaces")
    void convertRawStaysFinite(ColorSpace space) {
        // BT.2020 green is outside every narrower gamut: linear values go negative
        double[] out = ColorConverter.convertRaw(Bt2020.INSTANCE, space, new double[] {0, 255, 0});

        assertTrue(Arrays.stream(out).allMatch(Double::isFinite), () -> space.displayName() + " -> " + Arrays.toString(out));
    }
}
