package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.cie.CieLuv;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * A hue model over CIE LCHuv whose saturation is the chroma as a percentage
 * of a chroma bound derived from the sRGB gamut (the HSLuv family). The
 * subclass gives the bound for a lightness and hue; the conversion, the
 * gamut boundary lines and the channel layout are shared here.
 *
 * Source: Alexei Boronine, 2012. https://www.hsluv.org/math/ describes the
 *         bounds as the 6 lines where one linear sRGB channel reaches 0 or
 *         1; the page gives no constants. Each line is derived here from
 *         the library's CIE Luv (its L* and white point) and the BT.709
 *         matrix, in place of the reference implementation's literals.
 *
 * Saturation is 0 on the achromatic axis: Boronine scales it as a
 * percentage of the chroma bound, so it is 0 where the CIE LCHuv chroma
 * is, for every color neutral to the white.
 */
abstract class LuvChromaBoundSpace extends AbstractColorSpace {
    // XYZ D65 to linear sRGB [0, 1], read from the public conversion of BT.709 Linear
    private static final double[][] M_INV = ColorMath.invert(Bt709.INSTANCE.linearMatrix());

    // u'v' chromaticity of the CIE Luv white, read from the public conversion of CIE Luv
    private static final double[] WHITE_UV = whiteChromaticity();

    /**
     * Hue bounded to a full turn and lightness to the L* range of CIE Luv,
     * in both models. When saturation 100 is the sRGB gamut boundary at
     * every lightness and hue (HSLuv), the space is the sRGB gamut and
     * saturation is bounded; when it is a smaller bound (HPLuv), sRGB colors
     * reach saturations above 100 and neither is bounded.
     *
     * @param displayName name of the space
     * @param gamutBound whether saturation 100 is the sRGB gamut boundary
     */
    LuvChromaBoundSpace(String displayName, boolean gamutBound) {
        super(displayName, CieLchuv.INSTANCE, layoutOf(gamutBound));
    }

    /**
     * @param gamutBound whether saturation 100 is the sRGB gamut boundary
     * @return the layout: hue, saturation, lightness
     */
    private static ChannelLayout layoutOf(boolean gamutBound) {
        Channel saturation = Channel.of("Saturation", 0.0, 100.0).withRole(ChannelRole.SATURATION).withZeroOnAchromaticAxis();

        return ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound(),
            gamutBound ? saturation.withBound() : saturation,
            Channel.of("Lightness", 0.0, CieLchuv.INSTANCE.componentMax(0)).withRole(ChannelRole.LIGHTNESS).withBound());
    }

    /**
     * Chroma bound at a lightness and hue: the chroma that saturation 100
     * stands for.
     *
     * @param L lightness in [0, 100]
     * @param H hue in degrees [0, 360)
     * @return maximum chroma
     */
    abstract double maxChroma(double L, double H);

    /**
     * @return u' and v' of the white of {@link CieLuv#INSTANCE}
     */
    private static double[] whiteChromaticity() {
        double[] white = CieLuv.INSTANCE.toParent(new double[] {100.0, 0.0, 0.0});
        double denom = white[0] + 15.0 * white[1] + 3.0 * white[2];

        return new double[] {4.0 * white[0] / denom, 9.0 * white[1] / denom};
    }

    /**
     * Computes the 6 bounding lines of the sRGB gamut in the u*v* plane at
     * a given CIE Luv lightness, as v* = slope u* + intercept.
     *
     * Derivation: with Y the luminance of L*, u' = u* / (13 L*) + u'n and
     * v' = v* / (13 L*) + v'n, CIE Luv gives X = 9 u' Y / (4 v') and
     * Z = (12 - 3 u' - 20 v') Y / (4 v'). A linear channel m1 X + m2 Y +
     * m3 Z equal to t (0 or 1), times 4 v', is linear in u* and v*:
     * slope = 3 Y (3 m1 - m3) / d and intercept = 13 L* (Y (9 u'n m1 +
     * 4 v'n m2 + (12 - 3 u'n - 20 v'n) m3) - 4 t v'n) / d, with
     * d = 4 (Y (5 m3 - m2) + t).
     *
     * @param L lightness in [0, 100]
     * @return 6 pairs of (slope, intercept)
     */
    static double[][] getBounds(double L) {
        double[][] result = new double[6][2];
        double un = WHITE_UV[0];
        double vn = WHITE_UV[1];

        // Relative luminance Y of lightness L (CIE Luv inverse L*, white Y = 1)
        double y = CieLuv.INSTANCE.toParent(new double[] {L, 0.0, 0.0})[1];

        for (int c = 0; c < 3; c++) {
            double m1 = M_INV[c][0];
            double m2 = M_INV[c][1];
            double m3 = M_INV[c][2];

            for (int t = 0; t < 2; t++) {
                double d = 4.0 * (y * (5.0 * m3 - m2) + t);
                double slope = 3.0 * y * (3.0 * m1 - m3);
                double intercept = 13.0 * L * (y * (9.0 * un * m1 + 4.0 * vn * m2 + (12.0 - 3.0 * un - 20.0 * vn) * m3) - 4.0 * t * vn);

                result[c * 2 + t][0] = slope / d;
                result[c * 2 + t][1] = intercept / d;
            }
        }

        return result;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double H = raw[0];
        double S = raw[1];
        double L = raw[2];

        // Black and white: no chroma available
        if (isLightnessExtreme(L / 100.0)) {
            return new double[] {L < 50.0 ? 0.0 : 100.0, 0.0, H};
        }

        double maxC = maxChroma(L, H);
        double C = maxC / 100.0 * S;

        return new double[] {L, C, H};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double C = parentRaw[1];
        double H = parentRaw[2];

        // Black and white: chroma capacity vanishes, saturation is 0
        if (isLightnessExtreme(L / 100.0)) {
            return new double[] {H, 0.0, L < 50.0 ? 0.0 : 100.0};
        }

        double maxC = maxChroma(L, H);
        double S = C / maxC * 100.0;

        return new double[] {H, S, L};
    }
}
