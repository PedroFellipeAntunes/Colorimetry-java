package colorimetry.metric;

import colorimetry.spaces.cie.CieLab;

/**
 * CMC(1:1) color difference: the CMC(l:c) formula with l = 1 and
 * c = 1, the values commonly used for perceptibility.
 *
 * Formula: sqrt((dL / (l SL))^2 + (dC / (c SC))^2 + (dH / SH)^2), with
 * SL, SC and SH from the lightness, chroma and hue of the first color.
 *
 * Source: F. J. J. Clarke, R. McDonald, B. Rigg, "Modification to the
 *         JPC79 colour-difference formula", Journal of the Society of Dyers
 *         and Colourists 100, 128-132, 1984, as given by B. Lindbloom,
 *         "Delta E (CMC)", http://www.brucelindbloom.com/Eqn_DeltaE_CMC.html
 *         (the paper itself was not checked).
 *
 * Native space: CIE Lab on its default white, D50. Not symmetric: SL, SC
 * and SH use the first color, which is the reference; the second is the
 * sample compared against it.
 */
public final class Cmc1To1 extends AbstractDistanceMetric {
    public static final Cmc1To1 INSTANCE = new Cmc1To1();

    private Cmc1To1() {
        super(CieLab.INSTANCE, "CMC(1:1)", false);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        return LabDifference.cmc(a, b, 1.0, 1.0);
    }
}
