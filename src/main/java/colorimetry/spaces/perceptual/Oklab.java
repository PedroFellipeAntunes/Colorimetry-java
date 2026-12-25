package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;

/**
 * OKLAB perceptual color space descriptor.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         https://bottosson.github.io/posts/oklab/
 *
 * XYZ D65 to LMS is CSS Color 4's matrix (W3C Candidate Recommendation
 * Draft, section 19, sample code XYZ_to_OKLab, "recalculated for 64bit
 * precision"; references/w3c-css-color-4.html), with which D65 white maps to
 * LMS (1, 1, 1) and so to (1, 0, 0) within rounding (a and b below 1e-15).
 * Ottosson's 10-digit M1 (linear sRGB to LMS) leaves white at LMS
 * (1, 0.9999999999, 1), chroma 8.5e-11. The linear sRGB to LMS matrix that
 * OkHSL and OkHSV use for their gamut is the product of this library's
 * linear sRGB to XYZ matrix and CSS's XYZ to LMS, so they see the same sRGB
 * gamut as the conversion pipeline.
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in Oklab (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 *
 * a and b are 0 on the achromatic axis: Ottosson fits the model so that
 * D65 white, and so every color neutral to it, gives a = b = 0.
 */
public final class Oklab extends LmsOpponentSpace implements LabLike {
    // Extent of the 8-bit sRGB cube: a -0.233888 to 0.276216, b -0.311528 to 0.198570
    private static final double A_MAX = 0.2763;
    private static final double B_MAX = 0.3116;

    // Extent of the 8-bit sRGB cube: chroma 0 to 0.322491, magnitude 0 to 1 (white)
    private static final double CHROMA_EXTENT = 0.3225;
    private static final double MAGNITUDE_EXTENT = 1.0;

    // CSS Color 4 section 19 (XYZ_to_OKLab): XYZ D65 to LMS in double precision
    private static final double[][] XYZ_TO_LMS = {
        {0.8190224379967030, 0.3619062600528904, -0.1288737815209879},
        {0.0329836539323885, 0.9292868615863434, 0.0361446663506424},
        {0.0481771893596242, 0.2642395317527308, 0.6335478284694309}
    };

    // Cube-rooted LMS to Lab: Ottosson (2020) in the double precision of CSS
    // Color 4. The 10-decimal published values leave white at L = 0.9999999935,
    // b = 3.7e-8; these map LMS (1, 1, 1) exactly to (1, 0, 0)
    private static final double[][] LMS_TO_LAB = {
        {0.2104542683093140, 0.7936177747023054, -0.0040720430116193},
        {1.9779985324311684, -2.4285922420485799, 0.4505937096174110},
        {0.0259040424655478, 0.7827717124575296, -0.8086757549230774}
    };

    private static final double[][] LAB_TO_LMS = ColorMath.invert(LMS_TO_LAB);
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    // Linear sRGB to LMS through the library's sRGB matrix, for the OkHSL/OkHSV gamut
    private static final double[][] SRGB_TO_LMS = ColorMath.multiply(XYZ_TO_LMS, linearSrgbToXyz());
    private static final double[][] LMS_TO_SRGB = ColorMath.invert(SRGB_TO_LMS);

    public static final Oklab INSTANCE = new Oklab();

    private Oklab() {
        super("Oklab", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("Lightness", 0.0, 1.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            Channel.of("Green-Red", -A_MAX, A_MAX).withNominalRange().withZeroOnAchromaticAxis(),
            Channel.of("Blue-Yellow", -B_MAX, B_MAX).withNominalRange().withZeroOnAchromaticAxis()),
            LMS_TO_LAB, LAB_TO_LMS);
    }

    // ===== MATH =====

    /**
     * Lab to cube-rooted LMS matrix, for gamut computations (OkHSL, OkHSV).
     *
     * @return copy of the 3x3 matrix
     */
    static double[][] labToLmsMatrix() {
        return copy(LAB_TO_LMS);
    }

    /**
     * LMS to linear sRGB matrix, for gamut computations (OkHSL, OkHSV).
     *
     * @return copy of the 3x3 matrix
     */
    static double[][] lmsToLinearSrgbMatrix() {
        return copy(LMS_TO_SRGB);
    }

    /**
     * Linear sRGB [0, 1] to XYZ D65 matrix, read from the public conversion
     * of BT.709 Linear, so the matrix has one source.
     *
     * @return 3x3 matrix, rows X, Y, Z; columns R, G, B
     */
    private static double[][] linearSrgbToXyz() {
        return Bt709.INSTANCE.linearMatrix();
    }

    /**
     * Deep copy of a 3x3 matrix, so callers cannot change the constants.
     *
     * @param m matrix to copy
     * @return independent copy
     */
    private static double[][] copy(double[][] m) {
        return new double[][] {m[0].clone(), m[1].clone(), m[2].clone()};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        // XYZ D65 to LMS cone response
        return ColorMath.multiply(XYZ_TO_LMS, parentRaw);
    }

    @Override
    double[] parentOf(double[] lms) {
        // LMS to XYZ D65
        return ColorMath.multiply(LMS_TO_XYZ, lms);
    }

    @Override
    double[] compress(double[] lms) {
        // Cube root for perceptual linearization
        return new double[] {Math.cbrt(lms[0]), Math.cbrt(lms[1]), Math.cbrt(lms[2])};
    }

    @Override
    double[] expand(double[] lmsP) {
        // Undo the cube root (perceptual linearization)
        return new double[] {lmsP[0] * lmsP[0] * lmsP[0], lmsP[1] * lmsP[1] * lmsP[1], lmsP[2] * lmsP[2] * lmsP[2]};
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return {@value #CHROMA_EXTENT}, the largest chroma of the 8-bit sRGB cube in Oklab
     */
    @Override
    public double chromaExtent() {
        return CHROMA_EXTENT;
    }

    /**
     * @return {@value #MAGNITUDE_EXTENT}, the largest magnitude of the 8-bit sRGB cube in Oklab
     */
    @Override
    public double magnitudeExtent() {
        return MAGNITUDE_EXTENT;
    }
}
