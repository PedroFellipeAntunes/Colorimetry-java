package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * XYB color space descriptor.
 *
 * Source: JPEG XL Image Coding System (ISO/IEC 18181), as defined by its
 *         reference implementation libjxl (BSD-3-Clause):
 *         lib/jxl/cms/opsin_params.h lines 20-42 (opsin absorbance matrix
 *         and bias 0.0037930732552754493); lib/jxl/enc_xyb.cc lines 50-102
 *         (matrix times linear sRGB plus bias, cube root minus the cube root
 *         of the bias, X = (L' - M') / 2, Y = (L' + M') / 2, B = S') and
 *         lines 214-228 (matrix scaled by intensity target / 255);
 *         lib/jxl/base/common.h line 85 (default intensity target 255);
 *         lib/jxl/dec_xyb-inl.h lines 39-85 (the decoder's inverse).
 *
 * XYB is defined on linear sRGB, nominally [0, 1]: the parent is BT.709
 * Linear, whose raw [0, 255] is divided by 255. With the default intensity
 * target of 255 the matrix scale intensity target / 255 is 1.
 *
 * libjxl's encoder clamps negative absorbances to 0 before the cube root
 * (enc_xyb.cc line 93), which cannot be inverted; this descriptor takes the
 * real cube root, the inverse of the decoder's cube (dec_xyb-inl.h line 65),
 * so out-of-gamut colors round-trip. The inverse matrix is derived from the
 * forward one; libjxl decodes with the inverse listed in opsin_params.h
 * line 44 (opsin_params.cc line 13, INVERSE_OPSIN_FROM_SPEC).
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in XYB (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class Xyb extends LmsOpponentSpace {
    // Extent of the 8-bit sRGB cube: X -0.015386 to 0.028100, Y and B 0 to 0.845309
    private static final double X_MAX = 0.0282;
    private static final double Y_MAX = 0.8454;
    private static final double B_MAX = 0.8454;

    // opsin_params.h line 36
    private static final double BIAS = 0.0037930732552754493;
    private static final double BIAS_CBRT = Math.cbrt(BIAS);

    // Linear sRGB [0, 1] -> opsin absorbance, opsin_params.h lines 20-30; each row sums to 1
    private static final double[][] OPSIN = {
        {0.30, 1.0 - 0.078 - 0.30, 0.078},
        {0.23, 1.0 - 0.078 - 0.23, 0.078},
        {0.24342268924547819, 0.20476744424496821, 1.0 - 0.24342268924547819 - 0.20476744424496821}
    };

    // Opsin absorbance -> linear sRGB [0, 1], derived
    private static final double[][] OPSIN_INV = ColorMath.invert(OPSIN);

    // L'M'S' -> XYB: X = (L' - M') / 2, Y = (L' + M') / 2, B = S'
    private static final double[][] LMS_TO_XYB = {
        {0.5, -0.5, 0.0},
        {0.5,  0.5, 0.0},
        {0.0,  0.0, 1.0}
    };

    // XYB -> L'M'S', derived
    private static final double[][] XYB_TO_LMS = ColorMath.invert(LMS_TO_XYB);

    public static final Xyb INSTANCE = new Xyb();

    private final double parentMax;

    private Xyb() {
        super("XYB", Bt709.INSTANCE, ChannelLayout.of(false, Channel.of("X", -X_MAX, X_MAX).withNominalRange(), Channel.of("Y", 0.0, Y_MAX).withNominalRange(), Channel.of("B", 0.0, B_MAX).withNominalRange()), LMS_TO_XYB, XYB_TO_LMS);
        this.parentMax = parentScale();
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        // BT.709 linear raw [0, parentMax] -> [0, 1] -> opsin absorbance
        double[] rgb = {parentRaw[0] / parentMax, parentRaw[1] / parentMax, parentRaw[2] / parentMax};

        return ColorMath.multiply(OPSIN, rgb);
    }

    @Override
    double[] parentOf(double[] lms) {
        double[] rgb = ColorMath.multiply(OPSIN_INV, lms);

        return new double[] {rgb[0] * parentMax, rgb[1] * parentMax, rgb[2] * parentMax};
    }

    @Override
    double[] compress(double[] lms) {
        // Biased cube root
        return new double[] {
            Math.cbrt(lms[0] + BIAS) - BIAS_CBRT,
            Math.cbrt(lms[1] + BIAS) - BIAS_CBRT,
            Math.cbrt(lms[2] + BIAS) - BIAS_CBRT
        };
    }

    @Override
    double[] expand(double[] lmsP) {
        // Undo cube root and bias
        return new double[] {
            Math.pow(lmsP[0] + BIAS_CBRT, 3.0) - BIAS,
            Math.pow(lmsP[1] + BIAS_CBRT, 3.0) - BIAS,
            Math.pow(lmsP[2] + BIAS_CBRT, 3.0) - BIAS
        };
    }

    // ===== COLORSPACE OVERRIDES =====
}
