package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.CubeSampler;
import colorimetry_test.utils.RoundTrip;
import colorimetry_test.utils.RoundTripResult;
import colorimetry_test.utils.RoundTripTag;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Round-trip accuracy for every registered color space.
 *
 * Samples the sRGB cube, converts each sample to the target space
 * and back, and fails if any sample throws or if the space gets a FAIL
 * result (large errors not explained by gamut clipping), measured by
 * {@link RoundTrip}. A failure names the space, gives the statistics and
 * lists the first samples whose error clipping does not explain, with
 * their result and error, and the first exceptions.
 *
 * New spaces are covered automatically once registered.
 */
class RoundTripTests {
    /** sRGB cube step (17 = 4096 samples). */
    private static final int STEP = 17;

    private static final CubeSampler SAMPLER = new CubeSampler(STEP);

    @ParameterizedTest(name = "sRGB <-> {0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void roundTripDoesNotFail(ColorSpace target) {
        RoundTripResult result = RoundTrip.run(Bt709.INSTANCE.gamma(), target, SAMPLER);
        String report = String.format(Locale.ROOT, "max=%.1f mean=%.3f clipped=%d errors=%d exceptions=%d",
            result.maxError, result.meanError, result.clips, result.errors(), result.exceptions)
            + samples(result) + result.log.describe();

        assertEquals(0, result.exceptions, () -> target.displayName() + " threw during conversion: " + report);
        assertNotEquals(RoundTripTag.FAIL, result.tag(), () -> target.displayName() + " round-trip FAIL: " + report);
    }

    /**
     * @param result a measured round trip
     * @return the first samples whose error clipping does not explain, one
     *     per line, after a heading; empty if there are none
     */
    private static String samples(RoundTripResult result) {
        if (result.unexplainedSamples.isEmpty()) {
            return "";
        }

        return "\nFirst samples whose error clipping does not explain (sRGB in, sRGB after the round trip):\n  " + String.join("\n  ", result.unexplainedSamples);
    }
}
