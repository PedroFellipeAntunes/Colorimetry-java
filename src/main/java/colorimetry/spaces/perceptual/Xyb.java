package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.ChannelLayout;

/**
 * XYB color space descriptor.
 *
 * Source: JPEG XL Image Coding System (ISO/IEC 18181).
 *         White paper: "JPEG XL White Paper", v2.0, 2023.
 *
 * An LMS-based color model for perceptually uniform quantization.
 * Uses a cube root (gamma 3) for computationally efficient decoding.
 * Y functions as lightness, X and B as opponent channels.
 */
public final class Xyb extends LmsOpponentSpace {
    private static final double BIAS = 0.00379307;
    private static final double BIAS_CBRT = Math.cbrt(BIAS);

    // XYZ D65 -> LMS
    private static final double[][] XYZ_TO_LMS = {
        { 0.3739,  0.6896, -0.0413},
        { 0.0792,  0.9286, -0.0035},
        { 0.6212, -0.1027,  0.4704}
    };

    // LMS -> XYZ D65
    private static final double[][] LMS_TO_XYZ = {
        { 2.7251296427, -1.9989283496,  0.2243869154},
        {-0.2461921239,  1.2583628917, -0.0122522632},
        {-3.6524967372,  2.9144731287,  1.8268548909}
    };

    // LMS' -> XYB
    private static final double[][] LMS_TO_XYB = {
        { 0.5, -0.5, 0.0},
        { 0.5,  0.5, 0.0},
        { 0.0,  0.0, 1.0}
    };

    // XYB -> LMS'
    private static final double[][] XYB_TO_LMS = {
        { 1.0,  1.0, 0.0},
        {-1.0,  1.0, 0.0},
        { 0.0,  0.0, 1.0}
    };

    public static final Xyb INSTANCE = new Xyb();

    private Xyb() {
        super("XYB", XyzD65.INSTANCE, ChannelLayout.of(new String[] {"X", "Y", "B"}, new double[] {-0.04, 0.0, -0.4}, new double[] {0.04, 0.85, 0.4}), LMS_TO_XYB, XYB_TO_LMS);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        // XYZ -> LMS
        return ColorMath.multiply(XYZ_TO_LMS, parentRaw);
    }

    @Override
    double[] parentOf(double[] lms) {
        return ColorMath.multiply(LMS_TO_XYZ, lms);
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

    @Override
    double[] opponentOf(double[] lmsP) {
        // Subtract Y from B for achromatic alignment
        double[] xyb = super.opponentOf(lmsP);
        xyb[2] -= xyb[1];

        return xyb;
    }

    @Override
    double[] compressedOf(double[] raw) {
        // Undo B -= Y
        return super.compressedOf(new double[] {raw[0], raw[1], raw[2] + raw[1]});
    }
}
