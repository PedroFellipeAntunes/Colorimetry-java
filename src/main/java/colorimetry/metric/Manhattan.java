package colorimetry.metric;

/**
 * Manhattan distance (L1 norm, city block distance).
 *
 * Formula: sum(|ai - bi|)
 *
 * Sum of absolute differences per channel. Less sensitive to outliers
 * in a single channel compared to Euclidean.
 */
public final class Manhattan extends AbstractDistanceMetric {
    public static final Manhattan INSTANCE = new Manhattan();

    private Manhattan() {
        super(null, "Manhattan", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        double sum = 0.0;

        for (int i = 0; i < a.length; i++) {
            sum += Math.abs(a[i] - b[i]);
        }

        return sum;
    }
}
