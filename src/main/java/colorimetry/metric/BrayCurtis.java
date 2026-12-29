package colorimetry.metric;

import colorimetry.Preconditions;

/**
 * Bray-Curtis dissimilarity.
 *
 * Formula: sum(|ai - bi|) / sum(|ai + bi|)
 *
 * Source: Bray, Curtis, "An Ordination of the Upland Forest Communities
 *         of Southern Wisconsin", Ecological Monographs, 1957.
 *
 * Returns a value between 0 (identical) and 1 (maximally dissimilar).
 * Unlike Canberra, normalizes globally across all channels rather than
 * per channel.
 *
 * Defined for non-negative data (its original ecological use). With signed
 * channels (CIE Lab a* and b*, Oklab), sum(|ai + bi|) can cancel: the value
 * leaves [0, 1] or is 0 for different vectors. Use it in non-negative spaces
 * (RGB, XYZ, CMY).
 */
public final class BrayCurtis extends AbstractDistanceMetric {
    public static final BrayCurtis INSTANCE = new BrayCurtis();

    private BrayCurtis() {
        super(null, "Bray-Curtis", true);
    }

    @Override
    public double compute(double[] a, double[] b) {
        Preconditions.requireSameLength(a, "a", b, "b");

        double num = 0.0;
        double den = 0.0;

        for (int i = 0; i < a.length; i++) {
            num += Math.abs(a[i] - b[i]);
            den += Math.abs(a[i] + b[i]);
        }

        if (den == 0.0) {
            return 0.0;
        }

        return num / den;
    }
}
