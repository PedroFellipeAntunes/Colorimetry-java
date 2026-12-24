package colorimetry.spaces.cie;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;
import colorimetry.types.XyzLike;

/**
 * CIE L*u*v* (CIELUV) color space descriptor.
 *
 * Source: CIE 15:2004. Designed for emissive (self-luminous) colors such as
 *         displays. Uses D65 illuminant directly, no chromatic adaptation
 *         needed since the library's hub is also D65.
 *
 * Unlike CIE Lab (which uses a nonlinear f(t) on each XYZ channel separately),
 * CIELUV projects XYZ through u'v' chromaticity coordinates. This makes additive
 * color mixing linear in the u'v' plane.
 *
 * Domain of the inverse: u* and v* are 13 L* times the distance from the
 * white's u'v', so at L* near 0 a nonzero u* or v* has no defined color.
 * |L*| below 1e-9 of its range (1e-7) gives black, as L* = 0 does. A
 * negative L* beyond that is defined by the formula (negative XYZ, as CIE
 * Lab gives) and stays.
 */
public final class CieLuv extends AbstractColorSpace implements LabLike {
    public static final CieLuv INSTANCE = new CieLuv(XyzD65.INSTANCE);

    // |L*| below this (1e-9 of its range) gives black: u* and v* there have no defined color
    private static final double LIGHTNESS_FLOOR = 1e-9 * 100.0;

    // White point u'v' chromaticity (derived from parent)
    private final double Yn;
    private final double UN;
    private final double VN;

    private CieLuv(XyzLike parent) {
        super("CIE Luv", parent, XyzD65.INSTANCE, XyzLike.class, channels());
        double[] w = parent.referenceWhite();
        this.Yn = w[1];
        double denom = w[0] + 15.0 * w[1] + 3.0 * w[2];
        this.UN = 4.0 * w[0] / denom;
        this.VN = 9.0 * w[1] / denom;
    }

    /**
     * Creates an instance whose parent is the given adapted XYZ space.
     * The white point chromaticity is derived from the parent.
     *
     * @param parent the adapted XYZ space this Luv derives from
     * @return a new CIE Luv descriptor parented to the given XYZ
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLuv of(XyzLike parent) {
        return new CieLuv(parent);
    }

    private static ChannelLayout channels() {
        return ChannelLayout.of(new String[] {"L*", "u*", "v*"}, new double[] {0.0, -200.0, -200.0}, new double[] {100.0, 200.0, 200.0})
            .withBoundedChannels(0);
    }

    // ===== MATH =====

    /**
     * Computes CIE L* from Y/Yn ratio. Piecewise: cube root above epsilon,
     * linear below to avoid infinite slope near zero.
     * Same formula as CIE Lab lightness.
     *
     * @param yRatio Y / Yn
     * @return L* in [0, 100]
     */
    private static double lStar(double yRatio) {
        if (yRatio > CieLightnessConstants.EPSILON) {
            return 116.0 * Math.cbrt(yRatio) - 16.0;
        }

        return CieLightnessConstants.KAPPA * yRatio;
    }

    /**
     * Recovers Y/Yn ratio from L*. Inverse of lStar().
     * Threshold 8.0 corresponds to kappa * epsilon.
     *
     * @param L L* value
     * @return Y / Yn ratio
     */
    private static double yRatio(double L) {
        if (L > 8.0) {
            double t = (L + 16.0) / 116.0;

            return t * t * t;
        }

        return L / CieLightnessConstants.KAPPA;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double L = raw[0];
        double u = raw[1];
        double v = raw[2];

        // L* at or near 0 is black; u', v' would be undefined (division by zero) or arbitrary
        if (Math.abs(L) < LIGHTNESS_FLOOR) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Recover u'v' chromaticity from L*, u*, v*
        double uPrime = u / (13.0 * L) + UN;
        double vPrime = v / (13.0 * L) + VN;

        // Recover Y from L*
        double Y = Yn * yRatio(L);

        // Recover X, Z from Y and u'v' chromaticity
        double X = Y * 9.0 * uPrime / (4.0 * vPrime);
        double Z = Y * (12.0 - 3.0 * uPrime - 20.0 * vPrime) / (4.0 * vPrime);

        return new double[] {X, Y, Z};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double X = parentRaw[0];
        double Y = parentRaw[1];
        double Z = parentRaw[2];

        // Denominator for u'v' projection
        double denom = X + 15.0 * Y + 3.0 * Z;

        // Black: X=Y=Z=0, u'v' undefined
        if (denom == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Project XYZ onto u'v' chromaticity plane; an infinite denominator
        // would give 0 whatever X and Y are, so u' and v' are undefined
        double uPrime = Double.isInfinite(denom) ? Double.NaN : 4.0 * X / denom;
        double vPrime = Double.isInfinite(denom) ? Double.NaN : 9.0 * Y / denom;

        // L* from Y (same formula as CIE Lab)
        double L = lStar(Y / Yn);

        // u*, v* = chromaticity difference from white point, scaled by L*
        double u = 13.0 * L * (uPrime - UN);
        double v = 13.0 * L * (vPrime - VN);

        return new double[] {L, u, v};
    }
}
