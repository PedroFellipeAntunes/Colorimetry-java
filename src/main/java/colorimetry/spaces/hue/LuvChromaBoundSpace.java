package colorimetry.spaces.hue;

import colorimetry.engine.ColorConverter;
import colorimetry.math.ColorMath;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.cie.CieLuv;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.AbstractColorSpace;

/**
 * A hue model over CIE LCHuv whose saturation is the chroma as a percentage
 * of a chroma bound derived from the sRGB gamut (the HSLuv family). The
 * subclass gives the bound for a lightness and hue; the conversion, the
 * gamut boundary lines and the channel layout are shared here.
 *
 * Source: Alexei Boronine, 2012. https://www.hsluv.org/math/
 */
abstract class LuvChromaBoundSpace extends AbstractColorSpace {
    // XYZ D65 to linear sRGB [0, 1], read from the public conversion of BT.709 Linear
    private static final double[][] M_INV = ColorMath.invert(ColorConverter.linearMatrix(Bt709.INSTANCE));

    /**
     * @param displayName name of the space
     */
    LuvChromaBoundSpace(String displayName) {
        super(displayName, CieLchuv.INSTANCE, HueModelLayout.of(new String[] {"Hue", "Saturation", "Lightness"},
            new double[] {360.0, 100.0, CieLchuv.INSTANCE.componentMax(0)}));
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
     * Computes the 6 bounding lines of the sRGB gamut in the chroma-hue
     * plane at a given CIE Luv lightness. Each line is (slope, intercept)
     * in polar coordinates.
     *
     * @param L lightness in [0, 100]
     * @return 6 pairs of (slope, intercept)
     */
    static double[][] getBounds(double L) {
        double[][] result = new double[6][2];
        // Relative luminance Y of lightness L (CIE Luv inverse L*, white Y = 1)
        double sub2 = CieLuv.INSTANCE.toParent(new double[] {L, 0.0, 0.0})[1];

        for (int c = 0; c < 3; c++) {
            double m1 = M_INV[c][0];
            double m2 = M_INV[c][1];
            double m3 = M_INV[c][2];

            for (int t = 0; t < 2; t++) {
                double top1 = (284517.0 * m1 - 94839.0 * m3) * sub2;
                double top2 = (838422.0 * m3 + 769860.0 * m2 + 731718.0 * m1) * L * sub2 - 769860.0 * t * L;
                double bottom = (632260.0 * m3 - 126452.0 * m2) * sub2 + 126452.0 * t;

                result[c * 2 + t][0] = top1 / bottom;
                result[c * 2 + t][1] = top2 / bottom;
            }
        }

        return result;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double H = raw[0];
        double S = raw[1];
        double L = raw[2];

        // Black and white: no chroma available
        if (SaturationSingularity.isLightnessExtreme(L / 100.0)) {
            return new double[] {L < 50.0 ? 0.0 : 100.0, 0.0, H};
        }

        double maxC = maxChroma(L, H);
        double C = maxC / 100.0 * S;

        return new double[] {L, C, H};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double C = parentRaw[1];
        double H = parentRaw[2];

        // Black and white: chroma capacity vanishes, saturation is 0
        if (SaturationSingularity.isLightnessExtreme(L / 100.0)) {
            return new double[] {H, 0.0, L < 50.0 ? 0.0 : 100.0};
        }

        double maxC = maxChroma(L, H);
        double S = C / maxC * 100.0;

        return new double[] {H, S, L};
    }
}
