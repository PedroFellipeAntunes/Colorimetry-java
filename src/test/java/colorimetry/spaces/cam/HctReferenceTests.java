package colorimetry.spaces.cam;

import colorimetry.spaces.rgb.Bt709;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HCT against material-color-utilities, which defines it.
 *
 * Values: material-color-utilities (main), typescript/hct/hct_test.ts and
 * hct_round_trip_test.ts. Their checks are toBeCloseTo(expected, digits),
 * which passes when |expected - actual| < 10^-digits / 2; the same rule is
 * used here. The inputs are 8-bit sRGB, given to HCT as CIE XYZ D65.
 *
 * Not used: hct_test.ts lines 124-129 (Hct.from(282.788, 87.230, 90)),
 * whose expected values are those of the solver's limit to sRGB, which this
 * HCT does not apply; the J, M, s and Q values of lines 32-86, which HCT
 * does not expose; and the rgbD and aw values of lines 142-144 and 137,
 * which depend on the adopted white held by the CAM16 model.
 */
class HctReferenceTests {
    /**
     * @param r 8-bit red
     * @param g 8-bit green
     * @param b 8-bit blue
     * @return hue, chroma, tone
     */
    private static double[] hctOf(int r, int g, int b) {
        return Hct.INSTANCE.fromParent(xyzOf(r, g, b));
    }

    /**
     * @param r 8-bit red
     * @param g 8-bit green
     * @param b 8-bit blue
     * @return CIE XYZ D65 of the sRGB color
     */
    private static double[] xyzOf(double r, double g, double b) {
        return Bt709.INSTANCE.toParent(Bt709.INSTANCE.gamma().toParent(new double[] {r, g, b}));
    }

    /**
     * Asserts toBeCloseTo(expected, digits) of jasmine.
     *
     * @param expected published value
     * @param actual computed value
     * @param digits published digits
     * @param label name of the published check
     */
    private static void assertCloseTo(double expected, double actual, int digits, String label) {
        double limit = Math.pow(10.0, -digits) / 2.0;

        assertTrue(Math.abs(expected - actual) < limit, () -> label + ": " + actual + " is not within " + limit + " of " + expected);
    }

    // hct_test.ts lines 33-75: Cam16.fromInt hue and chroma of red, green, blue and white, 3 digits
    @Test
    void cam16HueAndChromaOfPrimariesAndWhite() {
        int[][] inputs = {{255, 0, 0}, {0, 255, 0}, {0, 0, 255}, {255, 255, 255}};
        double[][] expected = {{27.408, 113.358}, {142.140, 108.410}, {282.788, 87.231}, {209.492, 2.869}};
        String[] names = {"red", "green", "blue", "white"};

        for (int i = 0; i < inputs.length; i++) {
            double[] hct = hctOf(inputs[i][0], inputs[i][1], inputs[i][2]);

            assertCloseTo(expected[i][0], hct[0], 3, names[i] + " hue");
            assertCloseTo(expected[i][1], hct[1], 3, names[i] + " chroma");
        }
    }

    // hct_test.ts lines 77-81: Cam16.fromInt of black, chroma 0, 3 digits
    @Test
    void cam16ChromaOfBlack() {
        assertCloseTo(0.0, hctOf(0, 0, 0)[1], 3, "black chroma");
    }

    // hct_test.ts lines 110-122: Hct.fromInt of green and blue, 2 digits
    @Test
    void hctOfGreenAndBlue() {
        double[] green = hctOf(0, 255, 0);
        double[] blue = hctOf(0, 0, 255);

        assertCloseTo(142.139, green[0], 2, "green hue");
        assertCloseTo(108.410, green[1], 2, "green chroma");
        assertCloseTo(87.737, green[2], 2, "green tone");
        assertCloseTo(282.788, blue[0], 2, "blue hue");
        assertCloseTo(87.230, blue[1], 2, "blue chroma");
        assertCloseTo(32.302, blue[2], 2, "blue tone");
    }

    // hct_test.ts lines 134-148: ViewingConditions.DEFAULT, 3 digits
    @Test
    void defaultViewingConditions() {
        ViewingConditions vc = Hct.CONDITIONS;

        assertCloseTo(0.184, vc.n(), 3, "n");
        assertCloseTo(1.017, vc.nbb(), 3, "nbb");
        assertCloseTo(1.017, vc.ncb(), 3, "ncb");
        assertCloseTo(0.69, vc.c(), 3, "c");
        assertCloseTo(1.0, vc.nc(), 3, "nc");
        assertCloseTo(0.388, vc.fl(), 3, "fl");
        assertCloseTo(0.789, Math.pow(vc.fl(), 0.25), 3, "fLRoot");
        assertCloseTo(1.909, vc.z(), 3, "z");
    }

    // hct_round_trip_test.ts lines 26-49: 512 colors return to themselves (8-bit there, 1e-12 here)
    @Test
    void roundTripOf512Colors() {
        for (int r = 0; r < 296; r += 37) {
            for (int g = 0; g < 296; g += 37) {
                for (int b = 0; b < 296; b += 37) {
                    double[] xyz = xyzOf(Math.min(255, r), Math.min(255, g), Math.min(255, b));
                    double[] back = Hct.INSTANCE.toParent(Hct.INSTANCE.fromParent(xyz.clone()));

                    for (int i = 0; i < 3; i++) {
                        assertEquals(xyz[i], back[i], 1e-12, "(" + r + ", " + g + ", " + b + ") channel " + i);
                    }
                }
            }
        }
    }
}
