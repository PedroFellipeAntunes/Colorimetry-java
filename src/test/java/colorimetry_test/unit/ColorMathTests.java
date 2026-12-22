package colorimetry_test.unit;

import colorimetry.math.ColorMath;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Generic matrix and chromaticity helpers of ColorMath: inversion,
 * the matrix of a linear map, xy to XYZ, the PQ curve, and clamping.
 */
class ColorMathTests {
    // m2 of SMPTE ST 2084 and the re-optimized m2 of JzAzBz and ZCAM
    private static final double[] PQ_M2 = {2523.0 / 4096.0 * 128.0, 1.7 * 2523.0 / 32.0};

    private static final double[][] M = {
        {0.4124, 0.3576, 0.1805},
        {0.2126, 0.7152, 0.0722},
        {0.0193, 0.1192, 0.9505}
    };

    @Test
    void inverseTimesMatrixIsIdentity() {
        double[][] product = ColorMath.multiply(ColorMath.invert(M), M);

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                assertEquals(i == j ? 1.0 : 0.0, product[i][j], 1e-15, "[" + i + "][" + j + "]");
            }
        }
    }

    @Test
    void singularMatrixThrows() {
        double[][] singular = {
            {1, 2, 3},
            {2, 4, 6},
            {0, 1, 1}
        };

        assertThrows(ArithmeticException.class, () -> ColorMath.invert(singular));
    }

    @Test
    void matrixOfReproducesMatrix() {
        double[][] m = ColorMath.matrixOf(v -> ColorMath.multiply(M, v));

        for (int i = 0; i < 3; i++) {
            assertArrayEquals(M[i], m[i], 0.0, "row " + i);
        }
    }

    @Test
    void xyToXyzOfD65() {
        // D65 (x, y) = (0.3127, 0.3290) with Y = 1
        double[] xyz = ColorMath.xyToXyz(0.3127, 0.3290, 1.0);

        assertArrayEquals(new double[] {0.3127 / 0.3290, 1.0, (1.0 - 0.3127 - 0.3290) / 0.3290}, xyz, 0.0);
        assertEquals(0.95046, xyz[0], 1e-5);
        assertEquals(1.08906, xyz[2], 1e-5);
    }

    @Test
    void xyToXyzScalesWithLuminance() {
        double[] one = ColorMath.xyToXyz(0.3127, 0.3290, 1.0);
        double[] half = ColorMath.xyToXyz(0.3127, 0.3290, 0.5);

        for (int i = 0; i < 3; i++) {
            assertEquals(one[i] * 0.5, half[i], 1e-16, "channel " + i);
        }
    }

    @Test
    void xyToXyzIsBlackWhenYIsZero() {
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, ColorMath.xyToXyz(0.3, 0.0, 0.5), 0.0);
    }

    @Test
    void pqCurveEndpoints() {
        for (double m2 : PQ_M2) {
            assertEquals(1.0, ColorMath.pqEncode(10000.0, m2), 0.0, "m2 " + m2);
            assertEquals(10000.0, ColorMath.pqDecode(1.0, m2), 0.0, "m2 " + m2);
            // Black encodes to c1^m2
            assertEquals(Math.pow(3424.0 / 4096.0, m2), ColorMath.pqEncode(0.0, m2), 0.0, "m2 " + m2);
            assertEquals(0.0, ColorMath.pqDecode(0.0, m2), 0.0, "m2 " + m2);
        }
    }

    @Test
    void pqDecodeInvertsPqEncode() {
        for (double m2 : PQ_M2) {
            for (int e = -40; e <= 40; e++) {
                double luminance = Math.pow(10.0, e / 10.0);
                double decoded = ColorMath.pqDecode(ColorMath.pqEncode(luminance, m2), m2);

                assertEquals(luminance, decoded, luminance * 1e-12, "m2 " + m2 + ", luminance " + luminance);
            }
        }
    }

    @Test
    void pqCurveDomain() {
        for (double m2 : PQ_M2) {
            // Negative values and -0.0 count as 0
            assertEquals(ColorMath.pqEncode(0.0, m2), ColorMath.pqEncode(-5.0, m2), 0.0, "m2 " + m2);
            assertEquals(ColorMath.pqEncode(0.0, m2), ColorMath.pqEncode(-0.0, m2), 0.0, "m2 " + m2);
            assertEquals(0.0, ColorMath.pqDecode(-0.5, m2), 0.0, "m2 " + m2);

            for (double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
                assertTrue(Double.isNaN(ColorMath.pqEncode(value, m2)), "encode " + value + ", m2 " + m2);
                assertTrue(Double.isNaN(ColorMath.pqDecode(value, m2)), "decode " + value + ", m2 " + m2);
            }
        }
    }

    @Test
    void clampLimitsFiniteValuesAndKeepsNonFinite() {
        // In range unchanged, below and above to the bound
        assertEquals(0.5, ColorMath.clamp(0.5, 0.0, 1.0));
        assertEquals(0.0, ColorMath.clamp(-0.5, 0.0, 1.0));
        assertEquals(1.0, ColorMath.clamp(1.5, 0.0, 1.0));

        // -0.0 at min 0.0 gives 0.0; below min -0.0 gives -0.0
        assertBits(0.0, ColorMath.clamp(-0.0, 0.0, 1.0));
        assertBits(-0.0, ColorMath.clamp(-0.5, -0.0, 1.0));

        // Max +infinity: finite values above min unchanged, below min to min
        assertEquals(1e300, ColorMath.clamp(1e300, 0.0, Double.POSITIVE_INFINITY));
        assertBits(0.0, ColorMath.clamp(-5.0, 0.0, Double.POSITIVE_INFINITY));

        // NaN and infinity unchanged
        assertTrue(Double.isNaN(ColorMath.clamp(Double.NaN, 0.0, 1.0)));
        assertEquals(Double.POSITIVE_INFINITY, ColorMath.clamp(Double.POSITIVE_INFINITY, 0.0, 1.0));
        assertEquals(Double.NEGATIVE_INFINITY, ColorMath.clamp(Double.NEGATIVE_INFINITY, 0.0, 1.0));
        assertEquals(Double.NEGATIVE_INFINITY, ColorMath.clamp(Double.NEGATIVE_INFINITY, 0.0, Double.POSITIVE_INFINITY));
    }

    /**
     * Asserts that two doubles have the same bits, so 0.0 and -0.0 differ.
     *
     * @param expected expected value
     * @param actual actual value
     */
    private static void assertBits(double expected, double actual) {
        assertEquals(Double.doubleToRawLongBits(expected), Double.doubleToRawLongBits(actual), expected + " vs " + actual);
    }
}
