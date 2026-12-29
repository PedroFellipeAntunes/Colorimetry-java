package colorimetry.metric;

import colorimetry.Preconditions;

/**
 * Cosine distance.
 *
 * Formula: 1 - (a . b) / (|a| * |b|)
 *
 * Measures difference in direction, ignoring magnitude. Two colors
 * with the same channel proportions but different brightness have
 * distance zero. Returns 0 (identical direction) to 2 (opposite).
 */
public final class Cosine extends AbstractDistanceMetric {
    public static final Cosine INSTANCE = new Cosine();

    private Cosine() {
        super(null, "Cosine", true);
    }

    @Override
    public double compute(double[] a, double[] b) {
        Preconditions.requireSameLength(a, "a", b, "b");

        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        double denom = Math.sqrt(normA) * Math.sqrt(normB);

        if (denom == 0.0) {
            return 0.0;
        }

        return Math.max(0.0, 1.0 - dot / denom);
    }
}
