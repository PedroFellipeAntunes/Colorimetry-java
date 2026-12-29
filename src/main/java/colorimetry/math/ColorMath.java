package colorimetry.math;

import java.util.function.UnaryOperator;

/**
 * Generic numeric helpers shared by color space implementations: clamping,
 * 3x3 matrix arithmetic, the xy chromaticity to XYZ conversion, polar
 * coordinates and the PQ curve. Helpers that belong to one family of spaces
 * live next to it (RGB primaries, Bradford adaptation, CIE lightness
 * constants, saturation singularities).
 */
public final class ColorMath {
    // PQ (SMPTE ST 2084) constants; m2 is the caller's
    private static final double PQ_M1 = 2610.0 / 16384.0;
    private static final double PQ_INVERSE_M1 = 1.0 / PQ_M1;
    private static final double PQ_C1 = 3424.0 / 4096.0;
    private static final double PQ_C2 = 2413.0 / 128.0;
    private static final double PQ_C3 = 2392.0 / 128.0;
    private static final double PQ_LMAX = 10000.0;

    private ColorMath() {
    }

    // ===== SCALAR =====

    /**
     * Clamps a finite value to the given range. Non-finite values (NaN,
     * infinity) are returned unchanged: they have no nearest value in the
     * range, so they propagate instead of becoming a bound.
     *
     * Precondition, not checked: min is not above max. The library's ranges
     * come from channel layouts, which reject a maximum that is not above
     * its minimum when they are built.
     *
     * @param value input value
     * @param min range minimum
     * @param max range maximum
     * @return clamped value in [min, max], or the value itself if it is not
     *         finite
     */
    public static double clamp(double value, double min, double max) {
        // Strictly inside the range: returned as is, with no further checks
        if (value > min && value < max) {
            return value;
        }

        // At or beyond a bound, or NaN: NaN and infinity pass through
        if (!Double.isFinite(value)) {
            return value;
        }

        // Math.min and Math.max also order signed zeros (-0.0 at min 0.0 gives 0.0)
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Wraps a value into [0, max) using modular arithmetic.
     * Handles negative inputs correctly. A value already in (0, max) is
     * returned unchanged: the modular form adds max, which would round it
     * at the magnitude of value + max. Zero of either sign gives +0.0.
     *
     * Precondition, not checked: max is above 0. The library's hue periods
     * are channel maximums, which a channel layout checks when it is built.
     *
     * @param value input value
     * @param max exclusive upper bound
     * @return wrapped value in [0, max)
     */
    public static double wrap(double value, double max) {
        if (value > 0.0 && value < max) {
            return value;
        }

        return ((value % max) + max) % max;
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
     * Inverts a 3x3 matrix (adjugate over determinant). The library inverts
     * only when a space is built, so the check costs nothing per conversion.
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

    // ===== POLAR =====

    /**
     * Chroma of a point in a Lab-like plane: its distance from the neutral
     * axis.
     *
     * @param a first opponent coordinate
     * @param b second opponent coordinate
     * @return sqrt(a^2 + b^2)
     */
    public static double chroma(double a, double b) {
        return Math.sqrt(a * a + b * b);
    }

    /**
     * Hue angle of a point in a Lab-like plane, in degrees.
     *
     * @param a first opponent coordinate
     * @param b second opponent coordinate
     * @return atan2(b, a) in degrees, in [0, 360] (360 when a tiny negative
     *         angle rounds up; -0.0 when b is -0.0 and a is positive); NaN
     *         if a or b is NaN
     */
    public static double hueDegrees(double a, double b) {
        return hueDegreesOfRadians(Math.atan2(b, a));
    }

    /**
     * Converts an angle from atan2, in radians, to a hue in degrees.
     *
     * @param radians angle in [-pi, pi]
     * @return the angle in degrees, plus 360 if it is negative (-0.0 is
     *         not negative and stays -0.0)
     */
    public static double hueDegreesOfRadians(double radians) {
        double degrees = Math.toDegrees(radians);

        if (degrees < 0.0) {
            degrees += 360.0;
        }

        return degrees;
    }

    /**
     * Converts polar coordinates to a Lab-like vector. The hue is used as
     * given: the caller wraps it if needed.
     *
     * @param l lightness, copied to the result
     * @param c chroma
     * @param hueDegrees hue angle in degrees
     * @return {l, c * cos(h), c * sin(h)}
     */
    public static double[] toCartesian(double l, double c, double hueDegrees) {
        double hRad = Math.toRadians(hueDegrees);

        return new double[] {l, c * Math.cos(hRad), c * Math.sin(hRad)};
    }

    // ===== PQ =====

    /**
     * PQ inverse EOTF (SMPTE ST 2084): compresses absolute luminance to a
     * signal in [0, 1]. ST 2084 uses m2 = 2523 / 4096 * 128; JzAzBz and ZCAM
     * use a re-optimized m2 = 1.7 * 2523 / 32.
     *
     * @param luminance absolute luminance in cd/m^2; negative values count
     *        as 0
     * @param m2 exponent m2 of the curve
     * @return PQ-encoded signal, 1 at 10000 cd/m^2; NaN if the luminance is
     *         NaN or infinite
     */
    public static double pqEncode(double luminance, double m2) {
        double xp = Math.pow(clamp(luminance, 0.0, Double.POSITIVE_INFINITY) / PQ_LMAX, PQ_M1);

        return Math.pow((PQ_C1 + PQ_C2 * xp) / (1.0 + PQ_C3 * xp), m2);
    }

    /**
     * PQ EOTF (SMPTE ST 2084): recovers absolute luminance from a PQ signal.
     * The inverse of {@link #pqEncode} with the same m2.
     *
     * @param signal PQ-encoded signal; negative values count as 0
     * @param m2 exponent m2 of the curve
     * @return absolute luminance in cd/m^2, 10000 at a signal of 1; NaN if
     *         the signal is NaN or infinite, or too large for the curve to
     *         invert
     */
    public static double pqDecode(double signal, double m2) {
        double xp = Math.pow(clamp(signal, 0.0, Double.POSITIVE_INFINITY), 1.0 / m2);
        double num = clamp(xp - PQ_C1, 0.0, Double.POSITIVE_INFINITY);
        double den = PQ_C2 - PQ_C3 * xp;

        return PQ_LMAX * Math.pow(num / den, PQ_INVERSE_M1);
    }

    /**
     * {@link #pqEncode(double, double)} of each of three channels.
     *
     * @param luminance three absolute luminances in cd/m^2
     * @param m2 exponent m2 of the curve
     * @return the three PQ-encoded signals, in a new array
     */
    public static double[] pqEncode(double[] luminance, double m2) {
        return new double[] {
            pqEncode(luminance[0], m2),
            pqEncode(luminance[1], m2),
            pqEncode(luminance[2], m2)
        };
    }

    /**
     * {@link #pqDecode(double, double)} of each of three channels.
     *
     * @param signal three PQ-encoded signals
     * @param m2 exponent m2 of the curve
     * @return the three absolute luminances in cd/m^2, in a new array
     */
    public static double[] pqDecode(double[] signal, double m2) {
        return new double[] {
            pqDecode(signal[0], m2),
            pqDecode(signal[1], m2),
            pqDecode(signal[2], m2)
        };
    }
}
