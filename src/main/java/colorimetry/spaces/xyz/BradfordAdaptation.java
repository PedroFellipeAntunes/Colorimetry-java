package colorimetry.spaces.xyz;

import colorimetry.math.ColorMath;

/**
 * Bradford chromatic adaptation (Lam 1985), used by the adapted XYZ spaces
 * of this package to move between their white and the root's.
 */
final class BradfordAdaptation {
    /** Bradford cone response matrix (Lam 1985). */
    private static final double[][] BRADFORD = {
        {0.8951, 0.2664, -0.1614},
        {-0.7502, 1.7135, 0.0367},
        {0.0389, -0.0685, 1.0296}
    };

    private static final double[][] BRADFORD_INV = ColorMath.invert(BRADFORD);

    private BradfordAdaptation() {
    }

    /**
     * Builds the Bradford chromatic adaptation matrix from one white point to
     * another: M^-1 * diag(dst / src) * M, with M the Bradford cone matrix.
     *
     * @param srcWhite source white XYZ
     * @param dstWhite destination white XYZ
     * @return 3x3 adaptation matrix mapping srcWhite to dstWhite
     */
    static double[][] matrix(double[] srcWhite, double[] dstWhite) {
        double[] src = ColorMath.multiply(BRADFORD, srcWhite);
        double[] dst = ColorMath.multiply(BRADFORD, dstWhite);
        double[][] scale = {
            {dst[0] / src[0], 0.0, 0.0},
            {0.0, dst[1] / src[1], 0.0},
            {0.0, 0.0, dst[2] / src[2]}
        };

        return ColorMath.multiply(BRADFORD_INV, ColorMath.multiply(scale, BRADFORD));
    }
}
