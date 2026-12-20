package colorimetry.math;

import java.util.function.UnaryOperator;

/**
 * Generic numeric helpers shared by color space implementations: 3x3
 * matrix arithmetic and the xy chromaticity to XYZ conversion. Helpers
 * that belong to one family of spaces live next to it (RGB primaries,
 * Bradford adaptation, CIE lightness constants, saturation singularities).
 */
public final class ColorMath {
    private ColorMath() {
    }

    // ===== MATRIX =====

    /**
     * Multiplies a 3x3 matrix by a 3-vector.
     *
     * @param m 3x3 matrix
     * @param v 3-vector
     * @return m * v
     */
    public static double[] multiply(double[][] m, double[] v) {
        return new double[] {
            m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
            m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
            m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2]
        };
    }

    /**
     * Dot product of a matrix row (or any 3-vector) with (x, y, z). Same
     * order of operations as one component of {@link #multiply(double[][], double[])},
     * for callers that build the result without an intermediate array.
     *
     * @param row 3-vector
     * @param x first component
     * @param y second component
     * @param z third component
     * @return row[0] * x + row[1] * y + row[2] * z
     */
    public static double dot(double[] row, double x, double y, double z) {
        return row[0] * x + row[1] * y + row[2] * z;
    }

    /**
     * Multiplies two 3x3 matrices.
     *
     * @param a left matrix
     * @param b right matrix
     * @return a * b
     */
    public static double[][] multiply(double[][] a, double[][] b) {
        double[][] r = new double[3][3];

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
            }
        }

        return r;
    }

    /**
     * Inverts a 3x3 matrix (adjugate over determinant).
     *
     * @param m invertible 3x3 matrix
     * @return inverse of m
     * @throws ArithmeticException if m is singular
     */
    public static double[][] invert(double[][] m) {
        double c00 = m[1][1] * m[2][2] - m[1][2] * m[2][1];
        double c01 = m[1][2] * m[2][0] - m[1][0] * m[2][2];
        double c02 = m[1][0] * m[2][1] - m[1][1] * m[2][0];
        double det = m[0][0] * c00 + m[0][1] * c01 + m[0][2] * c02;

        if (det == 0.0 || !Double.isFinite(det)) {
            throw new ArithmeticException("Singular 3x3 matrix");
        }

        return new double[][] {
            {c00 / det, (m[0][2] * m[2][1] - m[0][1] * m[2][2]) / det, (m[0][1] * m[1][2] - m[0][2] * m[1][1]) / det},
            {c01 / det, (m[0][0] * m[2][2] - m[0][2] * m[2][0]) / det, (m[0][2] * m[1][0] - m[0][0] * m[1][2]) / det},
            {c02 / det, (m[0][1] * m[2][0] - m[0][0] * m[2][1]) / det, (m[0][0] * m[1][1] - m[0][1] * m[1][0]) / det}
        };
    }

    /**
     * Multiplies every element of a 3x3 matrix by a factor.
     *
     * @param m 3x3 matrix
     * @param factor scale factor
     * @return new matrix, factor * m
     */
    public static double[][] scale(double[][] m, double factor) {
        double[][] r = new double[3][3];

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r[i][j] = m[i][j] * factor;
            }
        }

        return r;
    }

    /**
     * Matrix of a linear transformation, built by applying it to the unit
     * vectors: column j is f(e_j). For a function that multiplies by a
     * matrix, the result is that matrix.
     *
     * @param f linear map of 3-vectors (must not modify its argument)
     * @return 3x3 matrix, m[i][j] = f(e_j)[i]
     */
    public static double[][] matrixOf(UnaryOperator<double[]> f) {
        double[][] m = new double[3][3];

        for (int j = 0; j < 3; j++) {
            double[] unit = new double[3];
            unit[j] = 1.0;

            double[] column = f.apply(unit);

            for (int i = 0; i < 3; i++) {
                m[i][j] = column[i];
            }
        }

        return m;
    }

    // ===== CHROMATICITY =====

    /**
     * Converts xy chromaticity and luminance Y to XYZ tristimulus values.
     * Used for white points and primaries (Y = 1) and by xyY.
     *
     * @param x chromaticity x
     * @param y chromaticity y
     * @param luminance tristimulus Y
     * @return {x * Y / y, Y, (1 - x - y) * Y / y}; {0, 0, 0} when y is 0,
     *         where X and Z are undefined (black in xyY)
     */
    public static double[] xyToXyz(double x, double y, double luminance) {
        if (y == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        return new double[] {x * luminance / y, luminance, (1.0 - x - y) * luminance / y};
    }
}
