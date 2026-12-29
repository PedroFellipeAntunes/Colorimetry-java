package colorimetry.metric;

import colorimetry.Preconditions;

/**
 * Correlation distance.
 *
 * Formula: 1 - Pearson correlation coefficient
 *
 * Similar to Cosine but subtracts the mean of each vector first,
 * measuring whether the patterns of variation are similar regardless
 * of offset. Returns 0 (perfectly correlated) to 2 (anti-correlated).
 */
public final class Correlation extends AbstractDistanceMetric {
    public static final Correlation INSTANCE = new Correlation();

    private Correlation() {
        super(null, "Correlation", true);
    }

    @Override
    public double compute(double[] a, double[] b) {
        Preconditions.requireSameLength(a, "a", b, "b");

        double meanA = 0.0;
        double meanB = 0.0;

        for (int i = 0; i < a.length; i++) {
            meanA += a[i];
            meanB += b[i];
        }

        meanA /= a.length;
        meanB /= b.length;

        double[] centeredA = new double[a.length];
        double[] centeredB = new double[b.length];

        for (int i = 0; i < a.length; i++) {
            centeredA[i] = a[i] - meanA;
            centeredB[i] = b[i] - meanB;
        }

        // Pearson correlation distance is the cosine distance of the centered vectors
        return Cosine.INSTANCE.compute(centeredA, centeredB);
    }
}
