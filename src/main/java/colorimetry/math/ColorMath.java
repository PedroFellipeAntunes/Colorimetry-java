package colorimetry.math;

/**
 * Shared numeric helpers used by color space implementations.
 */
public final class ColorMath {
    /** CIE epsilon (6/29)^3: boundary between the linear and cube-root parts of L*. */
    public static final double CIE_EPSILON = 216.0 / 24389.0;

    /** CIE kappa (29/3)^3: slope of the linear part of L*. */
    public static final double CIE_KAPPA = 24389.0 / 27.0;

    /**
     * Tolerance on normalized lightness (value, intensity): within this of 0
     * or 1 a color counts as black or white, where saturation is 0/0.
     */
    public static final double LIGHTNESS_EPSILON = 1e-9;

    /** Bradford cone response matrix (Lam 1985). */
    private static final double[][] BRADFORD = {
        {0.8951, 0.2664, -0.1614},
        {-0.7502, 1.7135, 0.0367},
        {0.0389, -0.0685, 1.0296}
    };

    private static final double[][] BRADFORD_INV = invert(BRADFORD);

    private ColorMath() {
    }

    // ===== POWER =====

    /**
     * Sign-preserving power: returns -(|v|^exponent) for negative v.
     *
     * Fractional exponents of negative numbers are NaN in Math.pow. Transfer
     * and compression curves use this odd extension so out-of-range values
     * stay finite and invert exactly.
     *
     * @param v base, any sign
     * @param exponent exponent
     * @return sign(v) * |v|^exponent
     */
    public static double signedPow(double v, double exponent) {
        if (v < 0.0) {
            return -Math.pow(-v, exponent);
        }

        return Math.pow(v, exponent);
    }

    // ===== SATURATION =====

    /**
     * Saturation-type ratio: chroma over the largest chroma the model allows
     * at the color's lightness (capacity, normalized so 1 is the widest).
     *
     * At black and white the capacity vanishes and the ratio is 0/0, made
     * arbitrary (even infinite or negative) by rounding noise. Convention:
     * saturation is 0 where the capacity is at most {@link #LIGHTNESS_EPSILON}.
     * NaN is not a singularity: a NaN chroma or capacity reaches the result.
     *
     * @param chroma chroma of the color, same units as capacity
     * @param capacity maximum chroma at the color's lightness, in [0, 1]
     * @return chroma / capacity, or 0 at the black and white singularities
     */
    public static double relativeChroma(double chroma, double capacity) {
        if (capacity <= LIGHTNESS_EPSILON) {
            return 0.0;
        }

        return chroma / capacity;
    }

    /**
     * Whether a normalized lightness is at black or white, where saturation
     * is defined as 0.
     *
     * @param lightness lightness normalized to [0, 1]
     * @return true within {@link #LIGHTNESS_EPSILON} of 0 or 1 (or beyond);
     *         false for NaN, so NaN goes through the regular formula
     */
    public static boolean isLightnessExtreme(double lightness) {
        return lightness <= LIGHTNESS_EPSILON || lightness >= 1.0 - LIGHTNESS_EPSILON;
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
     * Deep copy of a 3x3 matrix.
     *
     * @param m matrix to copy
     * @return independent copy
     */
    public static double[][] copy(double[][] m) {
        return new double[][] {m[0].clone(), m[1].clone(), m[2].clone()};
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

    // ===== CHROMATICITY =====

    /**
     * Converts xy chromaticity to XYZ tristimulus with Y = 1.
     *
     * @param x chromaticity x
     * @param y chromaticity y, not zero
     * @return {x / y, 1, (1 - x - y) / y}
     */
    public static double[] xyToXyz(double x, double y) {
        return new double[] {x / y, 1.0, (1.0 - x - y) / y};
    }

    /**
     * Builds the linear RGB to XYZ matrix from primary chromaticities and a
     * white point (SMPTE RP 177). RGB white (1, 1, 1) maps exactly to white.
     *
     * @param primaries {{xr, yr}, {xg, yg}, {xb, yb}}
     * @param white white point XYZ (Y = 1)
     * @return 3x3 matrix, rows X, Y, Z; columns R, G, B
     */
    public static double[][] rgbToXyz(double[][] primaries, double[] white) {
        double[] r = xyToXyz(primaries[0][0], primaries[0][1]);
        double[] g = xyToXyz(primaries[1][0], primaries[1][1]);
        double[] b = xyToXyz(primaries[2][0], primaries[2][1]);
        double[][] p = {
            {r[0], g[0], b[0]},
            {r[1], g[1], b[1]},
            {r[2], g[2], b[2]}
        };
        double[] s = multiply(invert(p), white);

        return new double[][] {
            {p[0][0] * s[0], p[0][1] * s[1], p[0][2] * s[2]},
            {p[1][0] * s[0], p[1][1] * s[1], p[1][2] * s[2]},
            {p[2][0] * s[0], p[2][1] * s[1], p[2][2] * s[2]}
        };
    }

    // ===== CHROMATIC ADAPTATION =====

    /**
     * Builds the Bradford chromatic adaptation matrix from one white point to
     * another: M^-1 * diag(dst / src) * M, with M the Bradford cone matrix.
     *
     * @param srcWhite source white XYZ
     * @param dstWhite destination white XYZ
     * @return 3x3 adaptation matrix mapping srcWhite to dstWhite
     */
    public static double[][] bradford(double[] srcWhite, double[] dstWhite) {
        double[] src = multiply(BRADFORD, srcWhite);
        double[] dst = multiply(BRADFORD, dstWhite);
        double[][] scale = {
            {dst[0] / src[0], 0.0, 0.0},
            {0.0, dst[1] / src[1], 0.0},
            {0.0, 0.0, dst[2] / src[2]}
        };

        return multiply(BRADFORD_INV, multiply(scale, BRADFORD));
    }
}
