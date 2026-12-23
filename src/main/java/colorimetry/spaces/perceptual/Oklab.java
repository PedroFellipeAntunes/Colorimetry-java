package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;

/**
 * OKLAB perceptual color space descriptor.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         https://bottosson.github.io/posts/oklab/
 *
 * Oklab is defined from linear sRGB (Ottosson's M1 for sRGB). The XYZ D65 to
 * LMS matrix is derived from it through this library's sRGB matrix, as CSS
 * Color 4 does, so sRGB white maps exactly to (1, 0, 0) and OkHSL/OkHSV see
 * the same sRGB gamut as the conversion pipeline.
 */
public final class Oklab extends LmsOpponentSpace implements LabLike {
    // ===== METADATA =====

    // Approximate practical bounds of a and b for sRGB gamut, used for normalization
    static final double A_MAX = 0.2762;
    static final double B_MAX = 0.3118;

    // Ottosson (2020): linear sRGB to LMS, the normative definition
    private static final double[][] SRGB_TO_LMS = {
        {0.4122214708, 0.5363325363, 0.0514459929},
        {0.2119034982, 0.6806995451, 0.1073969566},
        {0.0883024619, 0.2817188376, 0.6299787005}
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
    private static final double[][] LMS_TO_SRGB = ColorMath.invert(SRGB_TO_LMS);
    private static final double[][] XYZ_TO_LMS = ColorMath.multiply(SRGB_TO_LMS, ColorMath.invert(linearSrgbToXyz()));
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    public static final Oklab INSTANCE = new Oklab();

    private Oklab() {
        super("OK Lab", XyzD65.INSTANCE, ChannelLayout.of(new String[] {"Lightness", "Green-Red", "Blue-Yellow"}, new double[] {0.0, -A_MAX, -B_MAX}, new double[] {1.0, A_MAX, B_MAX}).withBoundedChannels(0).withBounded(false), LMS_TO_LAB, LAB_TO_LMS);
    }

    // ===== MATH =====

    /**
     * Lab to cube-rooted LMS matrix, for gamut computations (OkHSL, OkHSV).
     *
     * @return copy of the 3x3 matrix
     */
    public static double[][] labToLmsMatrix() {
        return copy(LAB_TO_LMS);
    }

    /**
     * LMS to linear sRGB matrix, for gamut computations (OkHSL, OkHSV).
     *
     * @return copy of the 3x3 matrix
     */
    public static double[][] lmsToLinearSrgbMatrix() {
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
}
