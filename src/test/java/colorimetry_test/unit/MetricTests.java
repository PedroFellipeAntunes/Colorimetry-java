package colorimetry_test.unit;

import colorimetry.DistanceMetric;
import colorimetry.registry.MetricRegistry;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Basic properties every distance metric must satisfy: zero distance from a
 * vector to itself and no negative distances; symmetry for the metrics that
 * declare it ({@link DistanceMetric#isSymmetric()}), and a pair whose two
 * orders differ for those that do not.
 *
 * Vectors include zeros, constant (gray) vectors, negative channels and large
 * values, covering the edge cases of normalizing metrics such as Cosine,
 * Correlation, Canberra and Bray-Curtis.
 *
 * New metrics are covered automatically once registered.
 */
class MetricTests {
    /** Tolerance for floating point noise. */
    private static final double EPS = 1e-9;

    private static final double[][] VECTORS = {
        {0.0, 0.0, 0.0},
        {255.0, 255.0, 255.0},
        {128.0, 128.0, 128.0},
        {255.0, 0.0, 0.0},
        {12.5, 200.0, 87.25},
        {50.0, -20.0, 35.0},
        {100.0, 127.0, -128.0},
        {0.95047, 1.0, 1.08883},
        {-0.5, 0.25, -0.125},
        {0.7, 0.1, 0.3},
        {33.0, 66.0, 99.0}
    };

    /**
     * Supplies every registered distance metric, named by its display name.
     *
     * @return registered metrics as named arguments
     */
    static Stream<Named<DistanceMetric>> registeredMetrics() {
        return MetricRegistry.INSTANCE.getEntries().stream().map(metric -> Named.of(metric.displayName(), metric));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredMetrics")
    void distanceToSelfIsZero(DistanceMetric metric) {
        for (double[] v : VECTORS) {
            double d = metric.compute(v, v.clone());

            assertEquals(0.0, d, EPS, () -> metric.displayName() + " d(v, v) != 0 for " + format(v));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredMetrics")
    void distanceIsNonNegative(DistanceMetric metric) {
        for (double[] a : VECTORS) {
            for (double[] b : VECTORS) {
                double d = metric.compute(a, b);

                // DistanceMetric contract: never negative, not even by rounding
                assertTrue(d >= 0.0, () -> metric.displayName() + " negative distance " + d + " for " + format(a) + ", " + format(b));
            }
        }
    }

    /**
     * @param symmetric the declaration to select
     * @return the registered metrics that declare that symmetry, named by their display names
     */
    static Stream<Named<DistanceMetric>> metricsDeclaring(boolean symmetric) {
        return registeredMetrics().filter(metric -> metric.getPayload().isSymmetric() == symmetric);
    }

    static Stream<Named<DistanceMetric>> symmetricMetrics() {
        return metricsDeclaring(true);
    }

    static Stream<Named<DistanceMetric>> asymmetricMetrics() {
        return metricsDeclaring(false);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("symmetricMetrics")
    void distanceIsSymmetric(DistanceMetric metric) {
        for (double[] a : VECTORS) {
            for (double[] b : VECTORS) {
                double ab = metric.compute(a, b);
                double ba = metric.compute(b, a);

                assertEquals(ab, ba, EPS * Math.max(1.0, Math.abs(ab)), () -> metric.displayName() + " not symmetric for " + format(a) + ", " + format(b));
            }
        }
    }

    // An asymmetric metric weights by the first color, the reference: some pair differs with the order
    @ParameterizedTest(name = "{0}")
    @MethodSource("asymmetricMetrics")
    void asymmetricMetricDependsOnTheOrder(DistanceMetric metric) {
        boolean differs = false;

        for (double[] a : VECTORS) {
            for (double[] b : VECTORS) {
                double ab = metric.compute(a, b);
                double ba = metric.compute(b, a);

                differs |= Math.abs(ab - ba) > EPS * Math.max(1.0, Math.abs(ab));
            }
        }

        assertTrue(differs, metric.displayName() + " declares itself not symmetric, yet every pair gives the same distance both ways");
    }

    /**
     * Formats a vector for assertion messages.
     *
     * @param v vector
     * @return string such as "[1.0, 2.0, 3.0]"
     */
    private static String format(double[] v) {
        return Arrays.toString(v);
    }
}
