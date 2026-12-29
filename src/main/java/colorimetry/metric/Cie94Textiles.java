package colorimetry.metric;

import colorimetry.spaces.cie.CieLab;

/**
 * CIE94 color difference with the textiles factors: kL = 2, K1 = 0.048, K2 = 0.014,
 * kC = kH = 1.
 *
 * Formula: sqrt((dL / kL)^2 + (dC / SC)^2 + (dH / SH)^2), with
 * SC = 1 + K1 C1 and SH = 1 + K2 C1.
 *
 * Source: CIE 116-1995, "Industrial colour-difference evaluation", as
 *         given by B. Lindbloom, "Delta E (CIE 1994)",
 *         http://www.brucelindbloom.com/Eqn_DeltaE_CIE94.html (the CIE
 *         publication itself was not checked).
 *
 * Native space: CIE Lab on its default white, D50. Not symmetric: SC and
 * SH use the chroma C1 of the first color, which is the reference; the
 * second is the sample compared against it.
 */
public final class Cie94Textiles extends AbstractDistanceMetric {
    public static final Cie94Textiles INSTANCE = new Cie94Textiles();

    private Cie94Textiles() {
        super(CieLab.INSTANCE, "CIE94 (textiles)", false);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        return LabDifference.cie94(a, b, 2.0, 0.048, 0.014);
    }
}
