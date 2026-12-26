package colorimetry.metric;

/**
 * The parts of a CIE Lab difference that CIE94 and CMC weight: the
 * differences of lightness and chroma, and the square of the hue
 * difference, delta a^2 + delta b^2 - delta C^2, which is 0 or more in
 * theory and is kept at 0 when rounding makes it negative (Lindbloom's
 * implementation note).
 */
final class LabDifference {
    private LabDifference() {}

    /**
     * @param reference reference color L*, a*, b*
     * @param sample sample color L*, a*, b*
     * @return {delta L, delta C, delta H squared, C of the reference}: L1 - L2, C1 - C2, the squared hue difference, C1
     */
    static double[] of(double[] reference, double[] sample) {
        double c1 = Math.hypot(reference[1], reference[2]);
        double c2 = Math.hypot(sample[1], sample[2]);
        double deltaA = reference[1] - sample[1];
        double deltaB = reference[2] - sample[2];
        double deltaC = c1 - c2;
        double deltaH2 = Math.max(0.0, deltaA * deltaA + deltaB * deltaB - deltaC * deltaC);

        return new double[] {reference[0] - sample[0], deltaC, deltaH2, c1};
    }

    /**
     * CIE94 with kC = kH = 1.
     *
     * @param reference reference color L*, a*, b*
     * @param sample sample color L*, a*, b*
     * @param kL lightness factor
     * @param k1 chroma weight K1
     * @param k2 hue weight K2
     * @return the CIE94 difference
     */
    static double cie94(double[] reference, double[] sample, double kL, double k1, double k2) {
        double[] d = of(reference, sample);
        double sc = 1.0 + k1 * d[3];
        double sh = 1.0 + k2 * d[3];
        double lightness = d[0] / kL;
        double chroma = d[1] / sc;

        return Math.sqrt(lightness * lightness + chroma * chroma + d[2] / (sh * sh));
    }

    /**
     * CMC(l:c).
     *
     * @param reference reference color L*, a*, b*
     * @param sample sample color L*, a*, b*
     * @param l lightness factor
     * @param c chroma factor
     * @return the CMC difference
     */
    static double cmc(double[] reference, double[] sample, double l, double c) {
        double[] d = of(reference, sample);
        double l1 = reference[0];
        double c1 = d[3];
        double h1 = Math.toDegrees(Math.atan2(reference[2], reference[1]));
        h1 = h1 < 0.0 ? h1 + 360.0 : h1;
        double sl = l1 < 16.0 ? 0.511 : 0.040975 * l1 / (1.0 + 0.01765 * l1);
        double sc = 0.0638 * c1 / (1.0 + 0.0131 * c1) + 0.638;
        double t = h1 >= 164.0 && h1 <= 345.0
            ? 0.56 + Math.abs(0.2 * Math.cos(Math.toRadians(h1 + 168.0)))
            : 0.36 + Math.abs(0.4 * Math.cos(Math.toRadians(h1 + 35.0)));
        double c4 = c1 * c1 * c1 * c1;
        double f = Math.sqrt(c4 / (c4 + 1900.0));
        double sh = sc * (f * t + 1.0 - f);
        double lightness = d[0] / (l * sl);
        double chroma = d[1] / (c * sc);

        return Math.sqrt(lightness * lightness + chroma * chroma + d[2] / (sh * sh));
    }
}
