package colorimetry.metric;

/**
 * Euclidean distance (L2 norm).
 *
 * Formula: sqrt(sum((ai - bi)^2))
 *
 * The straight-line distance between two points. The most common
 * distance metric, sensitive to large differences in any single channel.
 */
public final class Euclidean extends AbstractDistanceMetric {
    public static final Euclidean INSTANCE = new Euclidean();

    private Euclidean() {
        super(null, "Euclidean", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        return Math.sqrt(SquaredEuclidean.INSTANCE.computeUnchecked(a, b));
    }
}
