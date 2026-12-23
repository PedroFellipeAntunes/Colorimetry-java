package colorimetry.spaces.cam;

import colorimetry.spaces.xyz.XyzD65;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Viewing conditions as a value of CIECAM02 and CAM16. A model built with
 * D65 and {@link ViewingConditions#DEFAULT} gives the public instance's
 * results bit for bit. The published worked examples (CIE 159:2004 for
 * CIECAM02, a CAM16 example) are added here once read from their sources.
 */
class ViewingConditionsTests {
    private static final int SAMPLES = 2000;

    @Test
    void defaultConditionsReproduceTheCam02Instance() {
        assertSameBits(new Cam02(XyzD65.INSTANCE, ViewingConditions.DEFAULT), Cam02.INSTANCE);
    }

    @Test
    void defaultConditionsReproduceTheCam16Instance() {
        assertSameBits(new Cam16(XyzD65.INSTANCE, ViewingConditions.DEFAULT), Cam16.INSTANCE);
    }

    /**
     * Compares fromParent and toParent of two models on fixed-seed XYZ
     * values in [0, 1.1] and on the appearance values they give.
     *
     * @param built model built from the conditions
     * @param instance public instance
     */
    private static void assertSameBits(CieCamSpace built, CieCamSpace instance) {
        SplittableRandom random = new SplittableRandom(159);

        for (int i = 0; i < SAMPLES; i++) {
            double[] xyz = {random.nextDouble() * 1.1, random.nextDouble() * 1.1, random.nextDouble() * 1.1};
            double[] jch = instance.fromParent(xyz);

            assertBits(instance.fromParent(xyz), built.fromParent(xyz), "fromParent");
            assertBits(instance.toParent(jch), built.toParent(jch), "toParent");
        }
    }

    /**
     * @param expected values of the public instance
     * @param actual values of the built model
     * @param step name of the compared step
     */
    private static void assertBits(double[] expected, double[] actual, String step) {
        for (int k = 0; k < expected.length; k++) {
            assertEquals(Double.doubleToLongBits(expected[k]), Double.doubleToLongBits(actual[k]), step + " channel " + k);
        }
    }
}
