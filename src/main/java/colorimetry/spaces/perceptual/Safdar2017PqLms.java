package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;

/**
 * The PQ-encoded cone stage of Safdar et al. (2017), shared by JzAzBz and
 * ZCAM: absolute CIE XYZ D65 (cd/m^2) pre-adapted with b and g, the XYZ to
 * LMS matrix, the PQ curve with its re-optimized m2, and the az and bz rows
 * of the opponent matrix. Each model gives its own achromatic row.
 *
 * Source: Safdar, Cui, Kim and Luo (2017), "Perceptually uniform color space
 *         for image signals including high dynamic range and wide gamut",
 *         Optics Express 25(13), 15131-15151, Eqs. (8)-(11) and the
 *         constants below them. DOI: 10.1364/OE.25.015131
 *         Safdar, Hardeberg and Luo (2021), "ZCAM, a colour appearance model
 *         based on a high dynamic range uniform colour space", Optics
 *         Express 29(4), 6036-6052, Eqs. (4)-(7), which use the same stage
 *         ("az and bz are computed in exactly same way as in [7]", p. 6042).
 *         DOI: 10.1364/OE.413659
 *
 * The PQ constants c1, c2, c3 and n are those of SMPTE ST 2084, in
 * {@link ColorMath#pqEncode(double[], double)}; only m2 differs.
 */
public final class Safdar2017PqLms {
    private static final double B = 1.15;
    private static final double G = 0.66;

    // PQ exponent m2 = 1.7 * 2523 / 2^5, re-optimized
    private static final double PQ_M2 = 1.7 * 2523.0 / 32.0;

    // Pre-adapted XYZ' -> LMS
    private static final double[][] XYZ_TO_LMS = {
        { 0.41478972,  0.579999,  0.0146480},
        {-0.2015100,   1.120649,  0.0531008},
        {-0.0166008,   0.264800,  0.6684799}
    };

    // LMS -> pre-adapted XYZ', derived
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    // Opponent rows of PQ-encoded L'M'S'
    private static final double[] AZ_ROW = {3.524000, -4.066708, 0.542708};
    private static final double[] BZ_ROW = {0.199076, 1.096799, -1.295875};

    private Safdar2017PqLms() {}

    /**
     * Cone responses of absolute XYZ: X' = bX - (b - 1)Z and
     * Y' = gY - (g - 1)X, then the XYZ to LMS matrix.
     *
     * @param xyz absolute CIE XYZ D65 in cd/m^2
     * @return LMS, in a new array
     */
    public static double[] lmsOf(double[] xyz) {
        double xp = B * xyz[0] - (B - 1.0) * xyz[2];
        double yp = G * xyz[1] - (G - 1.0) * xyz[0];

        return ColorMath.multiply(XYZ_TO_LMS, new double[] {xp, yp, xyz[2]});
    }

    /**
     * Absolute XYZ of cone responses; the inverse of {@link #lmsOf}.
     *
     * @param lms LMS
     * @return absolute CIE XYZ D65 in cd/m^2, in a new array
     */
    public static double[] xyzOf(double[] lms) {
        double[] xyzP = ColorMath.multiply(LMS_TO_XYZ, lms);
        double x = (xyzP[0] + (B - 1.0) * xyzP[2]) / B;
        double y = (xyzP[1] + (G - 1.0) * x) / G;

        return new double[] {x, y, xyzP[2]};
    }

    /**
     * PQ encoding of cone responses with the re-optimized m2.
     *
     * @param lms LMS in cd/m^2
     * @return L'M'S', in a new array
     */
    public static double[] encode(double[] lms) {
        return ColorMath.pqEncode(lms, PQ_M2);
    }

    /**
     * Inverse of {@link #encode}. The PQ EOTF has a value only below a
     * signal limit (about 1.0726 with the standard m2): past it there is no
     * luminance, and so no color.
     *
     * @param lmsP L'M'S'
     * @return LMS in cd/m^2, in a new array; NaN in every channel if any
     *         signal is past the PQ limit
     */
    public static double[] decode(double[] lmsP) {
        double[] lms = ColorMath.pqDecode(lmsP, PQ_M2);

        if (!Double.isFinite(lms[0]) || !Double.isFinite(lms[1]) || !Double.isFinite(lms[2])) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        return lms;
    }

    /**
     * Opponent matrix of L'M'S': the given achromatic row, then the az and
     * bz rows.
     *
     * @param achromaticRow the model's achromatic row
     * @return a new 3x3 matrix
     */
    public static double[][] opponentMatrix(double[] achromaticRow) {
        return new double[][] {achromaticRow.clone(), AZ_ROW.clone(), BZ_ROW.clone()};
    }
}
