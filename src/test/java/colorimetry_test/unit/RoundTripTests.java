package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.CubeSampler;
import colorimetry_test.utils.RoundTrip;
import colorimetry_test.utils.RoundTripResult;
import colorimetry_test.utils.RoundTripTag;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Round-trip accuracy for every registered color space.
 *
 * Samples the BT.709 Gamma cube, converts each sample to the target space
 * and back, and fails if any sample throws or if the space gets a FAIL
 * result (large errors not explained by gamut clipping). Uses the same
 * measurement and thresholds as RoundTripTest via {@link RoundTrip}.
 *
 * New spaces are covered automatically once registered.
 */
class RoundTripTests {
    /** BT.709 Gamma cube step (17 = 4096 samples), same as RoundTripTest. */
    private static final int STEP = 17;

    private static final CubeSampler SAMPLER = new CubeSampler(STEP);

    /**
     * Supplies every registered color space, named by its display name.
     *
     * @return registered spaces as named arguments
     */
    static Stream<Named<ColorSpace>> registeredSpaces() {
        return TestSpaces.registered();
    }

    @ParameterizedTest(name = "BT.709 Gamma <-> {0}")
    @MethodSource("registeredSpaces")
    void roundTripDoesNotFail(ColorSpace target) {
        RoundTripResult result = RoundTrip.run(Bt709.INSTANCE.gamma(), target, SAMPLER, false);

        String stats = String.format("max=%.1f mean=%.3f clipped=%d errors=%d exceptions=%d",
            result.maxError, result.meanError, result.clips, result.errors(), result.exceptions);

        assertEquals(0, result.exceptions, () -> target.displayName() + " threw during conversion: " + stats);
        assertNotEquals(RoundTripTag.FAIL, result.tag(), () -> target.displayName() + " round-trip FAIL: " + stats);
    }
}
