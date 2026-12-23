package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cam.Zcam;
import colorimetry.spaces.perceptual.ICtCp;
import colorimetry.spaces.rgb.Bt709;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Spaces whose inverse matrices are derived from their forward matrices
 * return to their parent within 1e-12 relative: for every sample, the
 * largest channel difference divided by the largest channel magnitude of
 * the parent value. Samples are fixed-seed linear sRGB colors in [0, 1],
 * taken to each space's parent.
 */
class DerivedInverseTests {
    private static final int SAMPLES = 20000;
    private static final double RELATIVE = 1e-12;

    @Test
    void ictcpRoundTrip() {
        assertRoundTrip(ICtCp.INSTANCE);
    }

    @Test
    void zcamRoundTrip() {
        assertRoundTrip(Zcam.INSTANCE);
    }

    /**
     * Asserts the relative round-trip error of fromParent then toParent.
     *
     * @param space space under test
     */
    private static void assertRoundTrip(ColorSpace space) {
        SplittableRandom random = new SplittableRandom(2100);
        ColorSpace parent = space.parentSpace();
        double worst = 0.0;
        double[] worstInput = null;

        for (int i = 0; i < SAMPLES; i++) {
            double[] rgb = {random.nextDouble(), random.nextDouble(), random.nextDouble()};
            double[] in = ColorConverter.convertRaw(Bt709.INSTANCE.linear(), parent, rgb);
            double[] back = space.toParent(space.fromParent(in.clone()));
            double magnitude = Math.max(Math.abs(in[0]), Math.max(Math.abs(in[1]), Math.abs(in[2])));
            double difference = Math.max(Math.abs(back[0] - in[0]), Math.max(Math.abs(back[1] - in[1]), Math.abs(back[2] - in[2])));
            double relative = difference / magnitude;

            if (relative > worst) {
                worst = relative;
                worstInput = in;
            }
        }

        double found = worst;
        double[] at = worstInput;

        assertTrue(found < RELATIVE, () -> space.displayName() + " round trip relative error " + found + " at " + java.util.Arrays.toString(at));
    }
}
