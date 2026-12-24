package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * IgPgTg color space descriptor.
 *
 * Source: L. Hellwig and M. D. Fairchild, "Using Gaussian Spectra to Derive
 *         a Hue-linear Color Space", Journal of Perceptual Imaging 3(2),
 *         2020. DOI: 10.2352/J.Percept.Imaging.2020.3.2.020401
 *         Equations (1) to (5), p. 020401-4: matrices, normalization
 *         constants and exponent, verified against the article.
 *         Worked example: colour-science, colour/models/igpgtg.py
 *         (BSD-3-Clause), a transcription.
 *
 * CIE XYZ D65 to normalized cone responses LMS by a matrix, each divided by
 * its normalization constant and raised to 0.427, then an opponent matrix to
 * Ig (lightness), Pg (red-green) and Tg (yellow-blue). Both inverse matrices
 * are derived from the forward ones.
 *
 * The article states neither the XYZ scale nor a rule for negative cone
 * responses. As in colour-science, XYZ is on the [0, 1] scale and the power
 * keeps the sign of a negative response (spow); the plain power of the
 * article would be NaN there.
 *
 * D65 white maps to Ig 0.974 with small Pg and Tg (0.0014, -0.0040), not to
 * (1, 0, 0): the published matrices have 3 decimals.
 *
 * Nominal ranges come from the extent of the sRGB cube in IgPgTg (8 bits per
 * channel): Ig from 0 to its maximum, Pg and Tg symmetric at their largest
 * magnitude, rounded outward to 4 decimals. No channel is declared bounded.
 */
public final class IgPgTg extends LmsOpponentSpace {
    // ===== METADATA =====

    // Extent of the 8-bit sRGB cube: Ig max 0.97415 (white), Pg -0.35383 to 0.39396,
    // Tg -0.41183 to 0.43674
    private static final double IG_MAX = 0.9742;
    private static final double PG_MAX = 0.3940;
    private static final double TG_MAX = 0.4368;

    // CIE XYZ D65 -> normalized cone responses LMS
    private static final double[][] XYZ_TO_LMS = {
        { 2.968, 2.741, -0.649},
        { 1.237, 5.969, -0.173},
        {-0.318, 0.387,  2.311}
    };

    // LMS -> CIE XYZ D65
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    // Per-cone normalization constants, applied before the power
    private static final double[] LMS_SCALE = {18.36, 21.46, 19435.0};

    private static final double EXPONENT = 0.427;
    private static final double INV_EXPONENT = 1.0 / 0.427;

    // Compressed LMS' -> IgPgTg
    private static final double[][] LMSP_TO_IGPGTG = {
        { 0.117,  1.464,   0.130},
        { 8.285, -8.361,  21.400},
        {-1.208,  2.412, -36.530}
    };

    // IgPgTg -> compressed LMS'
    private static final double[][] IGPGTG_TO_LMSP = ColorMath.invert(LMSP_TO_IGPGTG);

    public static final IgPgTg INSTANCE = new IgPgTg();

    private IgPgTg() {
        super("IgPgTg", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("Ig", 0.0, IG_MAX).withShortName("Ig").withRole(ChannelRole.LIGHTNESS).withNominalRange(),
            Channel.of("Pg", -PG_MAX, PG_MAX).withShortName("Pg").withNominalRange(),
            Channel.of("Tg", -TG_MAX, TG_MAX).withShortName("Tg").withNominalRange()),
            LMSP_TO_IGPGTG, IGPGTG_TO_LMSP);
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
            signedPow(lms[0] / LMS_SCALE[0], EXPONENT),
            signedPow(lms[1] / LMS_SCALE[1], EXPONENT),
            signedPow(lms[2] / LMS_SCALE[2], EXPONENT)
        };
    }

    @Override
    double[] expand(double[] lmsP) {
        return new double[] {
            signedPow(lmsP[0], INV_EXPONENT) * LMS_SCALE[0],
            signedPow(lmsP[1], INV_EXPONENT) * LMS_SCALE[1],
            signedPow(lmsP[2], INV_EXPONENT) * LMS_SCALE[2]
        };
    }

    // ===== COLORSPACE OVERRIDES =====
}
