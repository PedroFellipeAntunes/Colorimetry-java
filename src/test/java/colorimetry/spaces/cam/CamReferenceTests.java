package colorimetry.spaces.cam;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Worked examples of CIECAM02 and CAM16 through {@link ViewingConditions}.
 *
 * Definitions: CIE 159:2004 and N. Moroney, M. D. Fairchild, R. W. G. Hunt,
 * C. Li, M. R. Luo, T. Newman, "The CIECAM02 color appearance model", IS&amp;T/SID
 * 10th Color Imaging Conference, 2002 (CIECAM02); C. Li et al., "Comprehensive
 * color solutions: CAM16, CAT16, and CAM16-UCS", Color Research &amp;
 * Application 42(6), 2017 (CAM16). Neither saved source has a worked example;
 * the values are the doctests of XYZ_to_CIECAM02, CIECAM02_to_XYZ,
 * XYZ_to_CAM16 and CAM16_to_XYZ in colour-science (colour/appearance,
 * develop), a transcription: XYZ (19.01, 20.00, 21.78), white
 * (95.05, 100.00, 108.88), La 318.31, Yb 20, average surround (F 1, c 0.69,
 * Nc 1). The forward doctests print 7 decimals followed by an ellipsis: the
 * digits are truncated. The inverse doctests print the forward input
 * (19.01..., 20..., 21.78...); the inverse is checked against that input.
 */
class CamReferenceTests {
    private static final double[] XYZ = {0.1901, 0.2000, 0.2178};
    private static final double[] WHITE = {0.9505, 1.0, 1.0888};
    private static final ViewingConditions CONDITIONS = new ViewingConditions(318.31, 20.0, 100.0, 1.0, 0.69, 1.0);

    // Inverse result against the forward input, on the [0, 1] scale
    private static final double INVERSE_TOLERANCE = 1e-12;

    @Test
    void cam02Forward() {
        double[] jch = new Cam02(new FixedWhiteXyz(WHITE), CONDITIONS).fromParent(XYZ.clone());

        assertTruncated(new double[] {41.7310911, 0.1047077, 219.0484326}, jch, 1e-7, "XYZ_to_CIECAM02");
    }

    @Test
    void cam02Inverse() {
        double[] xyz = new Cam02(new FixedWhiteXyz(WHITE), CONDITIONS).toParent(new double[] {41.731091132513917, 0.104707757171031, 219.048432658311780});

        assertInput(xyz, "CIECAM02_to_XYZ");
    }

    @Test
    void cam16Forward() {
        double[] jch = new Cam16(new FixedWhiteXyz(WHITE), CONDITIONS).fromParent(XYZ.clone());

        assertTruncated(new double[] {41.7312079, 0.1033557, 217.0679597}, jch, 1e-7, "XYZ_to_CAM16");
    }

    @Test
    void cam16Inverse() {
        double[] xyz = new Cam16(new FixedWhiteXyz(WHITE), CONDITIONS).toParent(new double[] {41.731207905126638, 0.103355738709070, 217.067959767393010});

        assertInput(xyz, "CAM16_to_XYZ");
    }

    /**
     * Asserts that each value starts with the published truncated digits:
     * published <= actual < published + unit, for non-negative values.
     *
     * @param published truncated published values
     * @param actual computed values
     * @param unit value of the last published digit
     * @param label name of the published example
     */
    private static void assertTruncated(double[] published, double[] actual, double unit, String label) {
        for (int i = 0; i < published.length; i++) {
            int channel = i;

            assertTrue(actual[i] >= published[i] && actual[i] < published[i] + unit,
                () -> label + " channel " + channel + ": " + actual[channel] + " does not start with " + published[channel]);
        }
    }

    /**
     * Asserts that an inverse result is the forward input of the example.
     *
     * @param xyz inverse result, [0, 1] scale
     * @param label name of the published example
     */
    private static void assertInput(double[] xyz, String label) {
        for (int i = 0; i < XYZ.length; i++) {
            assertEquals(XYZ[i], xyz[i], INVERSE_TOLERANCE, label + " channel " + i);
        }
    }
}
