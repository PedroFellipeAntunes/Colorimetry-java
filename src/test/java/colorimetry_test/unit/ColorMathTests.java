package colorimetry_test.unit;

import colorimetry.math.ColorMath;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Generic matrix and chromaticity helpers of ColorMath: inversion,
 * the matrix of a linear map, and xy to XYZ.
 */
class ColorMathTests {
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
}
