package colorimetry.spaces.cie;

import colorimetry.ChannelRole;
import colorimetry.spaces.xyz.XyzD65;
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
 * measured the same way. On a parent with another white the ranges are the
 * same numbers, not measured for it, and are not flagged nominal: the 8-bit
 * sRGB cube exceeds them on u* by 0.015% on CIE XYZ D50 (175.0358), 0.094%
 * on D60 (175.1738) and 0.44% on DCI (175.7764); v* stays inside.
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

    // |L*| below this (1e-9 of its range) gives black: u* and v* there have no defined color
    private static final double LIGHTNESS_FLOOR = 1e-9 * 100.0;

    // White point u'v' chromaticity (derived from parent)
    private final double Yn;
    private final double UN;
    private final double VN;

    private CieLuv(XyzLike parent) {
        super("CIE Luv", parent, XyzD65.INSTANCE, XyzLike.class, channels(parent == XyzD65.INSTANCE));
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

    /**
     * @param nominal whether u* and v* ranges are the measured sRGB extent (white D65)
     * @return the channel layout
     */
    private static ChannelLayout channels(boolean nominal) {
        Channel u = Channel.of("u*", -U_MAX, U_MAX).withShortName("U").withZeroOnAchromaticAxis();
        Channel v = Channel.of("v*", -V_MAX, V_MAX).withShortName("V").withZeroOnAchromaticAxis();

        return ChannelLayout.of(
            Channel.of("L*", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            nominal ? u.withNominalRange() : u,
            nominal ? v.withNominalRange() : v);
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

        // L* from Y: the CIE Lab lightness
        double L = CieLab.lightnessOf(Y / Yn);

        // u*, v* = chromaticity difference from white point, scaled by L*
        double u = 13.0 * L * (uPrime - UN);
        double v = 13.0 * L * (vPrime - VN);

        return new double[] {L, u, v};
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return {@value #CHROMA_EXTENT}, the largest chroma of the 8-bit sRGB cube in CIE Luv on CIE XYZ D65; on another white, the same values, not measured
     */
    @Override
    public double chromaExtent() {
        return CHROMA_EXTENT;
    }

    /**
     * @return {@value #MAGNITUDE_EXTENT}, the largest magnitude of the 8-bit sRGB cube in CIE Luv on CIE XYZ D65; on another white, the same values, not measured
     */
    @Override
    public double magnitudeExtent() {
        return MAGNITUDE_EXTENT;
    }
}
