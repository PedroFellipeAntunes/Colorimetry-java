package colorimetry.metric;

import colorimetry.spaces.cie.CieLab;

/**
 * CIEDE2000 color difference, with the parametric factors
 * kL = kC = kH = 1.
 *
 * Source: G. Sharma, W. Wu, E. N. Dalal, "The CIEDE2000 color-difference
 *         formula: Implementation notes, supplementary test data, and
 *         mathematical observations", Color Research and Application 30(1),
 *         21-30, 2005: the equations in three steps (pp. 22-23) and the
 *         test data of Table I (p. 24).
 *
 * Native space: CIE Lab on its default white, D50. Symmetric: the formula
 * uses the two colors' mean chroma, lightness and hue, never one color
 * alone. The mean hue and the hue difference follow the paper's rules for
 * hues more than 180 degrees apart, and a color of chroma 0 has hue 0.
 */
public final class Ciede2000 extends AbstractDistanceMetric {
    public static final Ciede2000 INSTANCE = new Ciede2000();

    // 25^7, in the chroma compensation G and the rotation term
    private static final double POW25_7 = 6103515625.0;

    private Ciede2000() {
        super(CieLab.INSTANCE, "CIEDE2000", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        // Step 1: a' compensates the chroma, then C' and h'
        double meanChroma = (Math.hypot(a[1], a[2]) + Math.hypot(b[1], b[2])) / 2.0;
        double meanChroma7 = Math.pow(meanChroma, 7.0);
        double g = 0.5 * (1.0 - Math.sqrt(meanChroma7 / (meanChroma7 + POW25_7)));
        double a1 = (1.0 + g) * a[1];
        double a2 = (1.0 + g) * b[1];
        double c1 = Math.hypot(a1, a[2]);
        double c2 = Math.hypot(a2, b[2]);
        double h1 = hueDegrees(a1, a[2]);
        double h2 = hueDegrees(a2, b[2]);

        // Step 2: differences of lightness, chroma and hue
        double deltaL = b[0] - a[0];
        double deltaC = c2 - c1;
        double deltah = hueDifference(c1, c2, h1, h2);
        double deltaH = 2.0 * Math.sqrt(c1 * c2) * Math.sin(Math.toRadians(deltah / 2.0));

        // Step 3: weighting functions and the rotation term
        double meanL = (a[0] + b[0]) / 2.0;
        double meanC = (c1 + c2) / 2.0;
        double meanH = meanHue(c1, c2, h1, h2);
        double t = 1.0
            - 0.17 * Math.cos(Math.toRadians(meanH - 30.0))
            + 0.24 * Math.cos(Math.toRadians(2.0 * meanH))
            + 0.32 * Math.cos(Math.toRadians(3.0 * meanH + 6.0))
            - 0.20 * Math.cos(Math.toRadians(4.0 * meanH - 63.0));
        double deltaTheta = 30.0 * Math.exp(-Math.pow((meanH - 275.0) / 25.0, 2.0));
        double meanC7 = Math.pow(meanC, 7.0);
        double rc = 2.0 * Math.sqrt(meanC7 / (meanC7 + POW25_7));
        double lightnessOffset = (meanL - 50.0) * (meanL - 50.0);
        double sl = 1.0 + 0.015 * lightnessOffset / Math.sqrt(20.0 + lightnessOffset);
        double sc = 1.0 + 0.045 * meanC;
        double sh = 1.0 + 0.015 * meanC * t;
        double rt = -Math.sin(Math.toRadians(2.0 * deltaTheta)) * rc;
        double lightness = deltaL / sl;
        double chroma = deltaC / sc;
        double hue = deltaH / sh;

        return Math.sqrt(Math.max(0.0, lightness * lightness + chroma * chroma + hue * hue + rt * chroma * hue));
    }

    /**
     * @param a a' of the color
     * @param b b* of the color
     * @return h' in degrees in [0, 360); 0 when a' and b* are both 0
     */
    private static double hueDegrees(double a, double b) {
        if (a == 0.0 && b == 0.0) {
            return 0.0;
        }

        double h = Math.toDegrees(Math.atan2(b, a));

        return h < 0.0 ? h + 360.0 : h;
    }

    /**
     * @param c1 C' of the first color
     * @param c2 C' of the second color
     * @param h1 h' of the first color, degrees
     * @param h2 h' of the second color, degrees
     * @return delta h', in degrees in [-180, 180]; 0 when either chroma is 0
     */
    private static double hueDifference(double c1, double c2, double h1, double h2) {
        if (c1 * c2 == 0.0) {
            return 0.0;
        }

        double difference = h2 - h1;

        if (difference > 180.0) {
            return difference - 360.0;
        }

        if (difference < -180.0) {
            return difference + 360.0;
        }

        return difference;
    }

    /**
     * @param c1 C' of the first color
     * @param c2 C' of the second color
     * @param h1 h' of the first color, degrees
     * @param h2 h' of the second color, degrees
     * @return mean h', in degrees; the sum of the hues when either chroma is 0
     */
    private static double meanHue(double c1, double c2, double h1, double h2) {
        if (c1 * c2 == 0.0) {
            return h1 + h2;
        }

        if (Math.abs(h1 - h2) <= 180.0) {
            return (h1 + h2) / 2.0;
        }

        return h1 + h2 < 360.0 ? (h1 + h2 + 360.0) / 2.0 : (h1 + h2 - 360.0) / 2.0;
    }
}
