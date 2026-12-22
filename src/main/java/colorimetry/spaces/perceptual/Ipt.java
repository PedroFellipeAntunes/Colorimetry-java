package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;

/**
 * IPT color space descriptor.
 *
 * Source: Ebner and Fairchild, "Development and Testing of a Color Space
 *         (IPT) with Improved Hue Uniformity", IS&amp;T 6th Color Imaging
 *         Conference, 1998.
 *
 * Applies power 0.43 compression to LMS, then an opponent transform.
 * I is intensity (lightness), P is protan (red-green), T is tritan (yellow-blue).
 */
public final class Ipt extends OpponentSpace {
    public static final Ipt INSTANCE = new Ipt();

    private static final double[] DEFAULTS = {0.5, 0.0, 0.0};

    private static final double GAMMA = 0.43;
    private static final double INV_GAMMA = 1.0 / 0.43;

    // LMS' (power-compressed) -> IPT
    private static final double[][] LMS_TO_IPT = {
        { 0.4000,  0.4000,  0.2000},
        { 4.4550, -4.8510,  0.3960},
        { 0.8056,  0.3572, -1.1628}
    };

    // IPT -> LMS'
    private static final double[][] IPT_TO_LMS = {
        { 1.0000000000,  0.0975689305,  0.2052264332},
        { 1.0000000000, -0.1138764855,  0.1332171584},
        { 1.0000000000,  0.0326151099, -0.6768871831}
    };

    private Ipt() {
        super("IPT", LmsHpe.INSTANCE, new String[] {"Intensity", "Protan", "Tritan"}, new String[] {"I", "P", "T"}, new double[] {0.0, -1.0, -1.0}, new double[] {1.0, 1.0, 1.0});
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    // ===== MATH =====

    private static double powerCompress(double x) {
        return signedPow(x, GAMMA);
    }

    private static double powerExpand(double x) {
        return signedPow(x, INV_GAMMA);
    }

    /**
     * Sign-preserving power: returns -(|v|^exponent) for negative v.
     *
     * Fractional exponents of negative numbers are NaN in Math.pow. The IPT
     * compression uses this odd extension so out-of-range values stay finite
     * and invert exactly.
     *
     * @param v base, any sign
     * @param exponent exponent
     * @return sign(v) * |v|^exponent
     */
    private static double signedPow(double v, double exponent) {
        if (v < 0.0) {
            return -Math.pow(-v, exponent);
        }

        return Math.pow(v, exponent);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double[] lmsP = ColorMath.multiply(IPT_TO_LMS, raw);

        return new double[] {
            powerExpand(lmsP[0]),
            powerExpand(lmsP[1]),
            powerExpand(lmsP[2])
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] lmsP = new double[] {
            powerCompress(parentRaw[0]),
            powerCompress(parentRaw[1]),
            powerCompress(parentRaw[2])
        };

        return ColorMath.multiply(LMS_TO_IPT, lmsP);
    }

    // ===== COLORSPACE OVERRIDES =====

}