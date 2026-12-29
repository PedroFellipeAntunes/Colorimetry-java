package colorimetry.metric;

/**
 * Squared Euclidean distance.
 *
 * Formula: sum((ai - bi)^2)
 *
 * Same as Euclidean but without the square root. Faster when only
 * relative ordering matters (which color is closer), not the absolute
 * distance value.
 */
public final class SquaredEuclidean extends AbstractDistanceMetric {
    public static final SquaredEuclidean INSTANCE = new SquaredEuclidean();

    private SquaredEuclidean() {
        super(null, "Squared Euclidean", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        double sum = 0.0;

        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            sum += d * d;
        }

        return sum;
    }
}
