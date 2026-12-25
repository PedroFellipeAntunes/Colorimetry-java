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
 * CIE L*u*v* (CIELUV) color space descriptor.
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition". Designed for emissive
 *         (self-luminous) colors such as displays. Parent CIE XYZ D65; its
 *         white is the reference white.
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
 *
 * Nominal ranges of u* and v* come from the extent of the sRGB cube in
 * CIE Luv (8 bits per channel), symmetric at their largest magnitude and
 * rounded outward to 4 decimals. The chroma and magnitude extents are
 * measured the same way. They are measured per white: constants for the
 * whites of the registered XYZ spaces (D65, D50, D60 and DCI), and
 * measured by {@link #of(XyzLike)} for any other white.
 *
 * u* and v* are 0 on the achromatic axis: CIE 015 defines them as 13 L*
 * times the distance from the white's u'v', which a neutral color shares.
 */
public final class CieLuv extends AbstractColorSpace implements LabLike {
    public static final CieLuv INSTANCE = new CieLuv(XyzD65.INSTANCE);

    // Extent of the 8-bit sRGB cube: u* -83.067120 to 175.009822, v* -134.109866 to 107.418111
    private static final double U_MAX = 175.0099;
    private static final double V_MAX = 134.1099;

    // Extent of the 8-bit sRGB cube: chroma 0 to 179.038097, magnitude 0 to 186.785520
    private static final double CHROMA_EXTENT = 179.0381;
    private static final double MAGNITUDE_EXTENT = 186.7856;

    // On CIE XYZ D50: u* -84.926085 to 175.035820, v* -125.878632 to 87.236204, chroma 0 to 176.949549, magnitude 0 to 185.090804
    private static final double[] EXTENT_D50 = {175.0359, 125.8787, 176.9496, 185.0909};

    // On CIE XYZ D60: u* -83.578005 to 175.173820, v* -132.063776 to 101.514341, chroma 0 to 178.503093, magnitude 0 to 186.355975
    private static final double[] EXTENT_D60 = {175.1739, 132.0638, 178.5031, 186.3560};

    // On CIE XYZ DCI: u* -85.341008 to 175.776412, v* -131.027128 to 98.266648, chroma 0 to 178.419736, magnitude 0 to 186.049758
    private static final double[] EXTENT_DCI = {175.7765, 131.0272, 178.4198, 186.0498};

    // |L*| below this (1e-9 of its range) gives black: u* and v* there have no defined color
    private static final double LIGHTNESS_FLOOR = 1e-9 * 100.0;

    // White point u'v' chromaticity (derived from parent)
    private final double Yn;
    private final double UN;
    private final double VN;

    // Largest |u*|, largest |v*|, chroma extent and magnitude extent on the parent's white
    private final double[] extent;

    private CieLuv(XyzLike parent) {
        this(parent, extentOn(parent));
    }

    private CieLuv(XyzLike parent, double[] extent) {
        super("CIE Luv", parent, XyzD65.INSTANCE, XyzLike.class, channels(extent));
        this.extent = extent;
        double[] w = parent.referenceWhite();
        this.Yn = w[1];
        double denom = w[0] + 15.0 * w[1] + 3.0 * w[2];
        this.UN = 4.0 * w[0] / denom;
        this.VN = 9.0 * w[1] / denom;
    }

    /**
     * Creates an instance whose parent is the given adapted XYZ space.
     * The white point chromaticity is derived from the parent. The
     * nominal ranges of u* and v*, and the chroma and magnitude extents,
     * are those of the parent's white: constants for the registered XYZ
     * spaces, and otherwise measured here on the 8-bit sRGB cube's surface
     * and cached per parent space. On JDK 11 with one thread the
     * measurement takes about 165 ms for the first white in a JVM (cold)
     * and about 75 ms for each later one (warm); a parent space already
     * measured adds nothing.
     *
     * @param parent the adapted XYZ space this Luv derives from
     * @return a new CIE Luv descriptor parented to the given XYZ
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLuv of(XyzLike parent) {
        return new CieLuv(parent);
    }

    /**
     * @param parent the parent XYZ space, may be null (rejected by the super constructor)
     * @return {largest |u*|, largest |v*|, chroma extent, magnitude extent} of the 8-bit sRGB cube on the parent's white
     */
    private static double[] extentOn(XyzLike parent) {
        if (parent == null || parent == XyzD65.INSTANCE) {
            return new double[] {U_MAX, V_MAX, CHROMA_EXTENT, MAGNITUDE_EXTENT};
        }

        if (parent == XyzD50.INSTANCE) {
            return EXTENT_D50.clone();
        }

        if (parent == XyzD60.INSTANCE) {
            return EXTENT_D60.clone();
        }

        if (parent == XyzDci.INSTANCE) {
            return EXTENT_DCI.clone();
        }

        double[] w = parent.referenceWhite();
        double denom = w[0] + 15.0 * w[1] + 3.0 * w[2];

        return SrgbCubeExtent.of(1, parent, xyz -> fromXyz(xyz, w[1], 4.0 * w[0] / denom, 9.0 * w[1] / denom));
    }

    /**
     * @param extent {largest |u*|, largest |v*|, ...}: the nominal ranges of u* and v*
     * @return the channel layout
     */
    private static ChannelLayout channels(double[] extent) {
        return ChannelLayout.of(
            Channel.of("L*", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            Channel.of("u*", -extent[0], extent[0]).withShortName("U").withZeroOnAchromaticAxis().withNominalRange(),
            Channel.of("v*", -extent[1], extent[1]).withShortName("V").withZeroOnAchromaticAxis().withNominalRange());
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

        // Recover Y from L*, the CIE Lab lightness
        double Y = Yn * CieLab.relativeYOf(L);

        // Recover X, Z from Y and u'v' chromaticity
        double X = Y * 9.0 * uPrime / (4.0 * vPrime);
        double Z = Y * (12.0 - 3.0 * uPrime - 20.0 * vPrime) / (4.0 * vPrime);

        return new double[] {X, Y, Z};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return fromXyz(parentRaw, Yn, UN, VN);
    }

    /**
     * @param xyz XYZ in the parent, adapted to its white
     * @param yn Y of the white
     * @param un u' of the white
     * @param vn v' of the white
     * @return L*, u*, v*
     */
    private static double[] fromXyz(double[] xyz, double yn, double un, double vn) {
        double X = xyz[0];
        double Y = xyz[1];
        double Z = xyz[2];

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

        // L* from Y: the CIE Lab lightness
        double L = CieLab.lightnessOf(Y / yn);

        // u*, v* = chromaticity difference from white point, scaled by L*
        double u = 13.0 * L * (uPrime - un);
        double v = 13.0 * L * (vPrime - vn);

        return new double[] {L, u, v};
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return the largest chroma of the 8-bit sRGB cube in CIE Luv on the parent's white, rounded outward to 4 decimals: {@value #CHROMA_EXTENT} on CIE XYZ D65
     */
    @Override
    public double chromaExtent() {
        return extent[2];
    }

    /**
     * @return the largest magnitude of the 8-bit sRGB cube in CIE Luv on the parent's white, rounded outward to 4 decimals: {@value #MAGNITUDE_EXTENT} on CIE XYZ D65
     */
    @Override
    public double magnitudeExtent() {
        return extent[3];
    }
}
