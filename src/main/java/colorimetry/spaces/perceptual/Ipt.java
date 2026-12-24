package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * IPT color space descriptor.
 *
 * Source: F. Ebner, "Derivation and modelling hue uniformity and development
 *         of the IPT color space", MSc thesis, Rochester Institute of
 *         Technology, 1998. Section 3.2.2.3.2, forward model and
 *         coefficients, p. 146: XYZ D65 to LMS matrix, power 0.43 with the
 *         sign kept for negative responses, LMS' to IPT matrix.
 *         Also Ebner and Fairchild, "Development and Testing of a Color Space
 *         (IPT) with Improved Hue Uniformity", IS&amp;T 6th Color Imaging
 *         Conference, 1998.
 *
 * CIE XYZ D65 to LMS by IPT's own matrix (close to, but not, Hunt-Pointer-
 * Estevez), each response raised to 0.43 keeping its sign, then an opponent
 * matrix to I (intensity, lightness), P (protan, red-green) and T (tritan,
 * yellow-blue). Both inverse matrices are derived from the forward ones; the
 * thesis prints them with 4 decimals and the inverse exponent as 2.3256.
 *
 * No channel is bounded: the definition bounds none, and the white has
 * I = 1.0000047, not 1.
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in IPT (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class Ipt extends LmsOpponentSpace {
    // Extent of the 8-bit sRGB cube: I 0 to 1.000005 (the white), P -0.453397 to 0.662387, T -0.748548 to 0.651451
    private static final double I_MAX = 1.0001;
    private static final double P_MAX = 0.6624;
    private static final double T_MAX = 0.7486;

    private static final double GAMMA = 0.43;
    private static final double INV_GAMMA = 1.0 / 0.43;

    // CIE XYZ D65 -> LMS
    private static final double[][] XYZ_TO_LMS = {
        { 0.4002, 0.7075, -0.0807},
        {-0.2280, 1.1500,  0.0612},
        { 0.0,    0.0,     0.9184}
    };

    // LMS -> CIE XYZ D65
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    // LMS' (power-compressed) -> IPT
    private static final double[][] LMS_TO_IPT = {
        { 0.4000,  0.4000,  0.2000},
        { 4.4550, -4.8510,  0.3960},
        { 0.8056,  0.3572, -1.1628}
    };

    // IPT -> LMS'
    private static final double[][] IPT_TO_LMS = ColorMath.invert(LMS_TO_IPT);

    public static final Ipt INSTANCE = new Ipt();

    private Ipt() {
        super("IPT", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("Intensity", 0.0, I_MAX).withRole(ChannelRole.LIGHTNESS).withNominalRange(),
            Channel.of("Protan", -P_MAX, P_MAX).withNominalRange(),
            Channel.of("Tritan", -T_MAX, T_MAX).withNominalRange()),
            LMS_TO_IPT, IPT_TO_LMS);
    }

    // ===== MATH =====

    private static double powerCompress(double x) {
        return signedPow(x, GAMMA);
    }

    private static double powerExpand(double x) {
        return signedPow(x, INV_GAMMA);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        return ColorMath.multiply(XYZ_TO_LMS, parentRaw);
    }

    @Override
    double[] parentOf(double[] lms) {
        return ColorMath.multiply(LMS_TO_XYZ, lms);
    }

    @Override
    double[] compress(double[] lms) {
        return new double[] {
            powerCompress(lms[0]),
            powerCompress(lms[1]),
            powerCompress(lms[2])
        };
    }

    @Override
    double[] expand(double[] lmsP) {
        return new double[] {
            powerExpand(lmsP[0]),
            powerExpand(lmsP[1]),
            powerExpand(lmsP[2])
        };
    }

    // ===== COLORSPACE OVERRIDES =====
}
