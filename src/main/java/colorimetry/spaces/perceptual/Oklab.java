package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.types.LabLike;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;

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
public final class Oklab extends OpponentSpace implements LabLike {
    public static final Oklab INSTANCE = new Oklab();

    // ===== METADATA =====

    // Approximate practical bounds of a and b for sRGB gamut, used for normalization
    static final double A_MAX = 0.2762;
    static final double B_MAX = 0.3118;

    private static final double[] DEFAULTS = {0.5, 0.0, 0.0};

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

    private Oklab() {
        super("OK Lab", XyzD65.INSTANCE, new String[] {"Lightness", "Green-Red", "Blue-Yellow"}, new String[] {"L", "GR", "BY"}, new double[] {0.0, -A_MAX, -B_MAX}, new double[] {1.0, A_MAX, B_MAX});
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    // ===== MATH =====

    /**
     * Converts raw Oklab (L, a, b) to CIE XYZ D65.
     * Pipeline: Lab → LMS (cube roots) → LMS (cubed) → XYZ
     *
     * @param L lightness in [0, 1]
     * @param a green-red axis
     * @param b blue-yellow axis
     * @return CIE XYZ D65 triplet
     */
    static double[] rawOklabToXyz(double L, double a, double b) {
        // Lab to cone response cube roots
        double l_ = ColorMath.dot(LAB_TO_LMS[0], L, a, b);
        double m_ = ColorMath.dot(LAB_TO_LMS[1], L, a, b);
        double s_ = ColorMath.dot(LAB_TO_LMS[2], L, a, b);

        // Undo the cube root (perceptual linearization)
        double l = l_ * l_ * l_;
        double m = m_ * m_ * m_;
        double s = s_ * s_ * s_;

        // LMS to XYZ D65
        return new double[] {
            ColorMath.dot(LMS_TO_XYZ[0], l, m, s),
            ColorMath.dot(LMS_TO_XYZ[1], l, m, s),
            ColorMath.dot(LMS_TO_XYZ[2], l, m, s)
        };
    }

    /**
     * Converts CIE XYZ D65 to raw Oklab (L, a, b).
     * Pipeline: XYZ → LMS → LMS cube roots → Lab
     *
     * @param xyz CIE XYZ D65 triplet
     * @return Oklab [L, a, b]
     */
    static double[] rawXyzToOklab(double[] xyz) {
        // XYZ D65 to LMS cone response
        double l = ColorMath.dot(XYZ_TO_LMS[0], xyz[0], xyz[1], xyz[2]);
        double m = ColorMath.dot(XYZ_TO_LMS[1], xyz[0], xyz[1], xyz[2]);
        double s = ColorMath.dot(XYZ_TO_LMS[2], xyz[0], xyz[1], xyz[2]);

        // Cube root for perceptual linearization
        double l_ = Math.cbrt(l);
        double m_ = Math.cbrt(m);
        double s_ = Math.cbrt(s);

        // LMS cube roots to Lab
        return new double[] {
            ColorMath.dot(LMS_TO_LAB[0], l_, m_, s_),
            ColorMath.dot(LMS_TO_LAB[1], l_, m_, s_),
            ColorMath.dot(LMS_TO_LAB[2], l_, m_, s_)
        };
    }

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
        Bt709 linear = Bt709.INSTANCE;

        return ColorMath.matrixOf(v -> linear.toParent(linear.denormalize(v)));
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
    public double[] toParent(double[] raw) {
        return rawOklabToXyz(raw[0], raw[1], raw[2]);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return rawXyzToOklab(parentRaw);
    }

    // ===== COLORSPACE OVERRIDES =====

}