package colorimetry.spaces.cie;

import colorimetry.ChannelRole;
import colorimetry.spaces.xyz.XyzD50;
import colorimetry.spaces.xyz.XyzD60;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.spaces.xyz.XyzDci;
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
 * chroma and magnitude extents are measured the same way. They are
 * measured per white: constants for the whites of the registered XYZ
 * spaces (D50, D65, D60 and DCI), and measured by {@link #of(XyzLike)} for
 * any other white.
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

    // On CIE XYZ D65: a* -86.181597 to 98.237444, b* -107.855466 to 94.483840, chroma 0 to 133.808416, magnitude 0 to 148.474923
    private static final double[] EXTENT_D65 = {98.2375, 107.8555, 133.8085, 148.4750};

    // On CIE XYZ D60: a* -84.214374 to 97.017129, b* -109.096025 to 94.234911, chroma 0 to 133.085811, magnitude 0 to 147.063051
    private static final double[] EXTENT_D60 = {97.0172, 109.0961, 133.0859, 147.0631};

    // On CIE XYZ DCI: a* -88.552945 to 102.536416, b* -109.904709 to 93.508741, chroma 0 to 135.471684, magnitude 0 to 149.788352
    private static final double[] EXTENT_DCI = {102.5365, 109.9048, 135.4717, 149.7884};

    // Largest |a*|, largest |b*|, chroma extent and magnitude extent on the parent's white
    private final double[] extent;

    // Reference white point tristimulus values (from parent)
    private final double Xn;
    private final double Yn;
    private final double Zn;

    private CieLab(XyzLike parent) {
        this(parent, extentOn(parent));
    }

    private CieLab(XyzLike parent, double[] extent) {
        super("CIE Lab", parent, XyzD50.INSTANCE, XyzLike.class, channels(extent));
        this.extent = extent;
        double[] w = parent.referenceWhite();
        this.Xn = w[0];
        this.Yn = w[1];
        this.Zn = w[2];
    }

    /**
     * Creates an instance whose parent is the given adapted XYZ space.
     * The reference white point is taken from the parent. The nominal
     * ranges of a* and b*, and the chroma and magnitude extents, are those
     * of the parent's white: constants for the registered XYZ spaces, and
     * otherwise measured here on the 8-bit sRGB cube's surface and cached
     * per parent space. On JDK 11 with one thread the
     * measurement takes about 190 ms for the first white in a JVM (cold)
     * and about 100 ms for each later one (warm); a parent space already
     * measured adds nothing.
     *
     * @param parent the adapted XYZ space this Lab derives from
     * @return a new CIE Lab descriptor parented to the given XYZ
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLab of(XyzLike parent) {
        return new CieLab(parent);
    }

    /**
     * @param parent the parent XYZ space, may be null (rejected by the super constructor)
     * @return {largest |a*|, largest |b*|, chroma extent, magnitude extent} of the 8-bit sRGB cube on the parent's white
     */
    private static double[] extentOn(XyzLike parent) {
        if (parent == null || parent == XyzD50.INSTANCE) {
            return new double[] {A_MAX, B_MAX, CHROMA_EXTENT, MAGNITUDE_EXTENT};
        }

        if (parent == XyzD65.INSTANCE) {
            return EXTENT_D65.clone();
        }

        if (parent == XyzD60.INSTANCE) {
            return EXTENT_D60.clone();
        }

        if (parent == XyzDci.INSTANCE) {
            return EXTENT_DCI.clone();
        }

        double[] w = parent.referenceWhite();

        return SrgbCubeExtent.of(0, parent, xyz -> fromXyz(xyz, w[0], w[1], w[2]));
    }

    /**
     * @param extent {largest |a*|, largest |b*|, ...}: the nominal ranges of a* and b*
     * @return the channel layout
     */
    private static ChannelLayout channels(double[] extent) {
        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withShortName("L").withRole(ChannelRole.LIGHTNESS).withBound(),
            Channel.of("Green-Red", -extent[0], extent[0]).withShortName("A").withZeroOnAchromaticAxis().withNominalRange(),
            Channel.of("Blue-Yellow", -extent[1], extent[1]).withShortName("B").withZeroOnAchromaticAxis().withNominalRange());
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
        return fromXyz(parentRaw, Xn, Yn, Zn);
    }

    /**
     * @param xyz XYZ in the parent, adapted to its white
     * @param xn X of the white
     * @param yn Y of the white
     * @param zn Z of the white
     * @return L*, a*, b*
     */
    private static double[] fromXyz(double[] xyz, double xn, double yn, double zn) {
        double fx = labForward(xyz[0] / xn);
        double fy = labForward(xyz[1] / yn);
        double fz = labForward(xyz[2] / zn);

        return new double[] {
            lightnessOf(xyz[1] / yn),
            500.0 * (fx - fy),
            200.0 * (fy - fz)
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return the largest chroma of the 8-bit sRGB cube in CIE Lab on the parent's white, rounded outward to 4 decimals: {@value #CHROMA_EXTENT} on CIE XYZ D50
     */
    @Override
    public double chromaExtent() {
        return extent[2];
    }

    /**
     * @return the largest magnitude of the 8-bit sRGB cube in CIE Lab on the parent's white, rounded outward to 4 decimals: {@value #MAGNITUDE_EXTENT} on CIE XYZ D50
     */
    @Override
    public double magnitudeExtent() {
        return extent[3];
    }
}
