package colorimetry.spaces.cam;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Worked examples of CIECAM02 and CAM16 through {@link ViewingConditions},
 * and of ZCAM through its package-private constructor.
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
 *
 * ZCAM: definition Safdar, Hardeberg and Luo, Optics Express 29(4), 2021,
 * whose worked examples are in its Supplement 1, not saved. The values are
 * the doctests of XYZ_to_ZCAM and ZCAM_to_XYZ in colour-science
 * (colour/appearance/zcam.py, develop), a transcription: XYZ (185, 206, 163)
 * cd/m^2, white (256, 264, 202), La 264, Yb 100, average surround (Fs 0.69,
 * F 1). colour-science takes Yw as the white's absolute Y (264), so
 * Fb = sqrt(100 / 264); it computes Iz,w from the unadapted white, a point
 * the paper does not state. The forward doctest prints 7 truncated
 * decimals; the inverse doctest prints the forward input (185, 206, 163).
 *
 * CAM02-UCS: definition Luo, Cui and Li, Color Research &amp; Application,
 * 2006, not saved. The values are the doctests of JMh_CIECAM02_to_CAM02UCS,
 * CAM02UCS_to_JMh_CIECAM02 and XYZ_to_CAM02UCS in colour-science
 * (colour/appearance/cam02_ucs.py, develop, lines 573-581, 633-635 and
 * 1134-1136), a transcription. The first two use the CIECAM02 example
 * above; the third uses colour-science's sRGB conditions
 * (CAM_KWARGS_CIECAM02_sRGB, ciecam02.py lines 154-159): white D65 at
 * xy (0.3127, 0.3290), La 64 / pi * 0.2, Yb 20, average surround. The
 * transcription has no CAM16-UCS example: CAM16 UCS shares the compression.
 */
class CamReferenceTests {
    private static final double[] XYZ = {0.1901, 0.2000, 0.2178};
    private static final double[] WHITE = {0.9505, 1.0, 1.0888};
    private static final ViewingConditions CONDITIONS = new ViewingConditions(318.31, 20.0, 100.0, 1.0, 0.69, 1.0);

    // ZCAM example: library scale is absolute / Lw, Lw = 264
    private static final double ZCAM_LW = 264.0;
    private static final double[] ZCAM_XYZ = {185.0 / ZCAM_LW, 206.0 / ZCAM_LW, 163.0 / ZCAM_LW};
    private static final double[] ZCAM_WHITE = {256.0 / ZCAM_LW, 1.0, 202.0 / ZCAM_LW};

    // colour-science's sRGB viewing conditions: La = 64 / pi * 0.2 (ciecam02.py line 157)
    private static final ViewingConditions SRGB_CONDITIONS = new ViewingConditions(64.0 / Math.PI * 0.2, 20.0, 100.0, 1.0, 0.69, 1.0);
    private static final double[] D65_WHITE = {0.3127 / 0.3290, 1.0, (1.0 - 0.3127 - 0.3290) / 0.3290};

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

    @Test
    void zcamForward() {
        double[] jmh = zcamExample().fromParent(ZCAM_XYZ.clone());

        assertTruncated(new double[] {92.2504437, 10.5256217, 196.3245737}, jmh, 1e-7, "XYZ_to_ZCAM");
    }

    @Test
    void zcamInverse() {
        Zcam zcam = zcamExample();
        double[] xyz = zcam.toParent(zcam.fromParent(ZCAM_XYZ.clone()));

        for (int i = 0; i < ZCAM_XYZ.length; i++) {
            assertEquals(ZCAM_XYZ[i], xyz[i], INVERSE_TOLERANCE, "ZCAM_to_XYZ channel " + i);
        }
    }

    /**
     * @return ZCAM under the conditions of the colour-science example
     */
    private static Zcam zcamExample() {
        return new Zcam(new FixedWhiteXyz(ZCAM_WHITE), ZCAM_LW, 264.0, 100.0, 264.0, 0.69, 1.0);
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
    @Test
    void cam02UcsForward() {
        Cam02 cam = new Cam02(new FixedWhiteXyz(WHITE), CONDITIONS);
        double[] jab = new ConditionsUcs(cam).fromParent(cam.fromParent(XYZ.clone()));

        assertTruncated(new double[] {54.9043313, -0.0844236, -0.0684831}, jab, 1e-7, "JMh_CIECAM02_to_CAM02UCS");
    }

    @Test
    void cam02UcsInverse() {
        Cam02 cam = new Cam02(new FixedWhiteXyz(WHITE), CONDITIONS);
        double[] jch = new ConditionsUcs(cam).toParent(new double[] {54.90433134, -0.08442362, -0.06848314});
        double colorfulness = jch[1] * Math.pow(cam.luminanceAdaptationFactor(), 0.25);

        // The input is printed to 8 decimals: one unit of the last printed digit of each output
        assertEquals(41.731091, jch[0], 1e-6, "CAM02UCS_to_JMh_CIECAM02 J");
        assertEquals(0.10884217, colorfulness, 1e-8, "CAM02UCS_to_JMh_CIECAM02 M");
        assertEquals(219.04843, jch[2], 1e-5, "CAM02UCS_to_JMh_CIECAM02 h");
    }

    @Test
    void cam02UcsFromXyzInSrgbConditions() {
        Cam02 cam = new Cam02(new FixedWhiteXyz(D65_WHITE), SRGB_CONDITIONS);
        double[] jab = new ConditionsUcs(cam).fromParent(cam.fromParent(new double[] {0.20654008, 0.12197225, 0.05136952}));

        assertTruncated(new double[] {46.6138615, 29.8831001, 12.1235168}, jab, 1e-7, "XYZ_to_CAM02UCS");
    }

    private static void assertTruncated(double[] published, double[] actual, double unit, String label) {
        for (int i = 0; i < published.length; i++) {
            int channel = i;

            // Truncation drops digits toward 0: the magnitude starts with the published digits
            assertTrue(Math.signum(actual[i]) == Math.signum(published[i])
                && Math.abs(actual[i]) >= Math.abs(published[i]) && Math.abs(actual[i]) < Math.abs(published[i]) + unit,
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
