package colorimetry_test.unit;

import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.xyz.XyzD50;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * CIE lightness L* and its inverse, CieLab.lightnessOf and
 * CieLab.relativeYOf, at fixed values: black for both signs of zero, both
 * sides of the boundary between the linear segment and the cube root
 * (216/24389 and the next double; L* = 8, the next double, and 2 ulps above
 * 8), the white, a luminance above the white, NaN and both infinities.
 * Values are compared bit for bit, and a tiny luminance of 1e-30 keeps its
 * digits through the linear segment both ways. The L* channel of CIE Lab is
 * lightnessOf(Y / Yn), and its Y is relativeYOf(L*) times Yn.
 */
class CieLightnessTests {
    // 216/24389, the relative luminance where the linear segment ends
    private static final double Y_BOUNDARY = 216.0 / 24389.0;

    // kappa (29/3)^3, the slope of the linear segment
    private static final double KAPPA = 24389.0 / 27.0;

    // Last L* whose (L + 16) / 116 is not above 6/29, and the first that is
    private static final double L_LAST_LINEAR = 8.000000000000002;
    private static final double L_FIRST_CUBE = 8.000000000000004;

    @Test
    void lightnessOfFixedValues() {
        // Black, both signs of zero: the linear segment kappa t keeps the sign
        assertBits(0.0, CieLab.lightnessOf(0.0));
        assertBits(-0.0, CieLab.lightnessOf(-0.0));

        // Boundary: 216/24389 itself is on the linear segment, the next double on the cube root
        assertBits(8.0, CieLab.lightnessOf(Y_BOUNDARY));
        assertBits(L_FIRST_CUBE, CieLab.lightnessOf(Math.nextUp(Y_BOUNDARY)));

        // White, and a luminance above the white
        assertBits(100.0, CieLab.lightnessOf(1.0));
        assertBits(522.4243046990824, CieLab.lightnessOf(100.0));

        // Non-finite input passes through
        assertBits(Double.NaN, CieLab.lightnessOf(Double.NaN));
        assertBits(Double.POSITIVE_INFINITY, CieLab.lightnessOf(Double.POSITIVE_INFINITY));
        assertBits(Double.NEGATIVE_INFINITY, CieLab.lightnessOf(Double.NEGATIVE_INFINITY));
    }

    @Test
    void relativeYOfFixedValues() {
        // Black, both signs of zero: the linear segment L* / kappa keeps the sign
        assertBits(0.0, CieLab.relativeYOf(0.0));
        assertBits(-0.0, CieLab.relativeYOf(-0.0));

        // Boundary: L* = 8 and the next double stay linear, 2 ulps above 8 is the cube
        assertBits(Y_BOUNDARY, CieLab.relativeYOf(8.0));
        assertBits(Y_BOUNDARY, CieLab.relativeYOf(L_LAST_LINEAR));
        assertBits(0.008856451679035635, CieLab.relativeYOf(L_FIRST_CUBE));

        // L* = 1 on the linear segment, and the white
        assertBits(0.0011070564598794539, CieLab.relativeYOf(1.0));
        assertBits(1.0, CieLab.relativeYOf(100.0));

        // Non-finite input passes through
        assertBits(Double.NaN, CieLab.relativeYOf(Double.NaN));
        assertBits(Double.POSITIVE_INFINITY, CieLab.relativeYOf(Double.POSITIVE_INFINITY));
        assertBits(Double.NEGATIVE_INFINITY, CieLab.relativeYOf(Double.NEGATIVE_INFINITY));
    }

    // The linear branch is kappa t itself: a tiny luminance keeps its digits both ways
    @Test
    void lightnessKeepsTinyLuminance() {
        double t = 1e-30;
        double lightness = KAPPA * t;

        assertEquals(lightness, CieLab.lightnessOf(t), Math.ulp(lightness));
        assertEquals(t, CieLab.relativeYOf(lightness), Math.ulp(t));
    }

    @Test
    void cieLabLightnessChannelIsLightnessOf() {
        double[] white = XyzD50.INSTANCE.referenceWhite();
        double y = 0.25 * white[1];

        assertBits(CieLab.lightnessOf(y / white[1]), CieLab.INSTANCE.fromParent(new double[] {0.2, y, 0.3})[0]);
        assertBits(CieLab.relativeYOf(42.0) * white[1], CieLab.INSTANCE.toParent(new double[] {42.0, 10.0, -20.0})[1]);
    }

    /**
     * Asserts two doubles have the same bits (NaN compared as canonical NaN).
     *
     * @param expected expected value
     * @param actual actual value
     */
    private static void assertBits(double expected, double actual) {
        assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual), "expected " + expected + " but was " + actual);
    }
}
