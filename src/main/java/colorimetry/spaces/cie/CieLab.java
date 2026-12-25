package colorimetry.spaces.cie;

import colorimetry.ChannelRole;
import colorimetry.spaces.xyz.XyzD50;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;
import colorimetry.types.XyzLike;

/**
 * CIE L*a*b* (1976) color space descriptor.
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         Originally defined in CIE 1976 (L*, a*, b*) recommendation.
 *
 * Nominal ranges of a* and b* come from the extent of the sRGB cube in
 * CIE Lab (8 bits per channel), symmetric at their largest magnitude and
 * rounded outward to 4 decimals. They follow the library's rule for
 * perceptual spaces, not the 8-bit encoding convention (-128 to 127). The
 * chroma and magnitude extents are measured the same way. On a parent with
 * another white the ranges are the same numbers, not measured for it, and
 * are not flagged nominal: the 8-bit sRGB cube exceeds them on a* by 5.02%
 * on CIE XYZ D65 (98.2374), 3.72% on D60 (97.0171) and 9.62% on DCI
 * (102.5364); b* stays inside.
 *
 * a* and b* are 0 on the achromatic axis: CIE 015 gives a* = b* = 0 for a
 * color neutral to the reference white, the parent's white.
 */
public final class CieLab extends AbstractColorSpace implements LabLike {
    public static final CieLab INSTANCE = new CieLab(XyzD50.INSTANCE);

    // Extent of the 8-bit sRGB cube: a* -79.271061 to 93.539586, b* -112.029710 to 93.393591
    private static final double A_MAX = 93.5396;
    private static final double B_MAX = 112.0298;

    // Extent of the 8-bit sRGB cube: chroma 0 to 131.201448, magnitude 0 to 143.374050
    private static final double CHROMA_EXTENT = 131.2015;
    private static final double MAGNITUDE_EXTENT = 143.3741;

    // Reference white point tristimulus values (from parent)
    private final double Xn;
    private final double Yn;
    private final double Zn;

    private CieLab(XyzLike parent) {
        super("CIE Lab", parent, XyzD50.INSTANCE, XyzLike.class, channels(parent == XyzD50.INSTANCE));
        double[] w = parent.referenceWhite();
        this.Xn = w[0];
        this.Yn = w[1];
        this.Zn = w[2];
    }

    /**
     * Creates an instance whose parent is the given adapted XYZ space.
     * The reference white point is taken from the parent.
     *
     * @param parent the adapted XYZ space this Lab derives from
     * @return a new CIE Lab descriptor parented to the given XYZ
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLab of(XyzLike parent) {
        return new CieLab(parent);
    }

    /**
     * @param nominal whether a* and b* ranges are the measured sRGB extent (white D50)
     * @return the channel layout
     */
    private static ChannelLayout channels(boolean nominal) {
        Channel a = Channel.of("Green-Red", -A_MAX, A_MAX).withShortName("A").withZeroOnAchromaticAxis();
        Channel b = Channel.of("Blue-Yellow", -B_MAX, B_MAX).withShortName("B").withZeroOnAchromaticAxis();

        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withShortName("L").withRole(ChannelRole.LIGHTNESS).withBound(),
            nominal ? a.withNominalRange() : a,
            nominal ? b.withNominalRange() : b);
    }

    // ===== MATH =====

    // L* at Y/Yn = epsilon: kappa * epsilon = 116 * cbrt(epsilon) - 16 = 8
    private static final double LIGHTNESS_AT_EPSILON = 8.0;

    /**
     * CIE lightness L* of a relative luminance t = Y/Yn: 116 cbrt(t) - 16
     * above epsilon (216/24389), kappa t (kappa = 24389/27) at or below it.
     * The linear branch is computed as kappa t, not through 116 f(t) - 16,
     * which would cancel the 16 and lose the digits of a small t.
     *
     * @param relativeY luminance relative to the white, Y/Yn (1 at the white)
     * @return L* in [0, 100] for relativeY in [0, 1]; NaN for NaN
     */
    public static double lightnessOf(double relativeY) {
        if (relativeY > CieLightnessConstants.EPSILON) {
            return 116.0 * Math.cbrt(relativeY) - 16.0;
        }

        return CieLightnessConstants.KAPPA * relativeY;
    }

    /**
     * Relative luminance of a CIE lightness L*, the inverse of
     * {@link #lightnessOf(double)}: ((L* + 16) / 116)^3 above 8, L* / kappa
     * at or below it.
     *
     * @param lightness L*, 100 at the white
     * @return Y/Yn, 1 at the white; NaN for NaN
     */
    public static double relativeYOf(double lightness) {
        if (lightness > LIGHTNESS_AT_EPSILON) {
            return labInverse(fOfLightness(lightness));
        }

        return lightness / CieLightnessConstants.KAPPA;
    }

    /**
     * f(Y/Yn) from L*: (L* + 16) / 116.
     *
     * @param lightness L*
     * @return f(Y/Yn)
     */
    private static double fOfLightness(double lightness) {
        return (lightness + 16.0) / 116.0;
    }

    /**
     * CIE f(t) forward function. Piecewise: cube root above epsilon (216/24389),
     * linear segment below (slope kappa/116) to avoid infinite slope near zero.
     * Exact constants from CIE 015:2018 keep the two parts continuous.
     *
     * @param value t/tn ratio (e.g. X/Xn)
     * @return f(t) used to compute L*, a*, b*
     */
    private static double labForward(double value) {
        if (value > CieLightnessConstants.EPSILON) {
            return Math.cbrt(value);
        }

        return (CieLightnessConstants.KAPPA * value + 16.0) / 116.0;
    }

    /**
     * CIE f(t) inverse function. Recovers t/tn ratio from f(t).
     * Threshold 6/29 is cbrt(216/24389).
     *
     * @param value f(t) value
     * @return t/tn ratio
     */
    private static double labInverse(double value) {
        if (value > 6.0 / 29.0) {
            return value * value * value;
        }

        return (116.0 * value - 16.0) / CieLightnessConstants.KAPPA;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // Recover f(x), f(y), f(z) from L*, a*, b*
        double fy = fOfLightness(raw[0]);
        double fx = raw[1] / 500.0 + fy;
        double fz = fy - raw[2] / 200.0;

        // Invert f(t) and scale by D50 white point to get D50 XYZ; Y straight from L*
        return new double[] {
            Xn * labInverse(fx),
            Yn * relativeYOf(raw[0]),
            Zn * labInverse(fz)
        };
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // Parent is XyzD50: values are already D50-adapted
        double fx = labForward(parentRaw[0] / Xn);
        double fy = labForward(parentRaw[1] / Yn);
        double fz = labForward(parentRaw[2] / Zn);

        return new double[] {
            lightnessOf(parentRaw[1] / Yn),
            500.0 * (fx - fy),
            200.0 * (fy - fz)
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return {@value #CHROMA_EXTENT}, the largest chroma of the 8-bit sRGB cube in CIE Lab on CIE XYZ D50; on another white, the same values, not measured
     */
    @Override
    public double chromaExtent() {
        return CHROMA_EXTENT;
    }

    /**
     * @return {@value #MAGNITUDE_EXTENT}, the largest magnitude of the 8-bit sRGB cube in CIE Lab on CIE XYZ D50; on another white, the same values, not measured
     */
    @Override
    public double magnitudeExtent() {
        return MAGNITUDE_EXTENT;
    }
}
