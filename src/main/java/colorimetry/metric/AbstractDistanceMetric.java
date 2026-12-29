package colorimetry.metric;

import colorimetry.ColorSpace;
import colorimetry.DistanceMetric;
import colorimetry.measure.AbstractColorPairMeasure;

/**
 * Base of the distance metrics. A color-difference metric has a native
 * space, and both colors are converted into it before the formula
 * ({@link AbstractColorPairMeasure}). A generic metric has no native space
 * and computes in the colors' own space.
 */
public abstract class AbstractDistanceMetric extends AbstractColorPairMeasure implements DistanceMetric {
    /**
     * @param nativeSpace space the formula is defined in, or null for a generic metric
     * @param displayName name of the metric
     * @param symmetric whether the distance from a to b equals the distance from b to a
     */
    protected AbstractDistanceMetric(ColorSpace nativeSpace, String displayName, boolean symmetric) {
        super(nativeSpace, displayName, symmetric);
    }

    /**
     * With a native space, converts each color that is not already in it
     * into it, then applies the formula. Without one, applies the formula
     * in the colors' space, which both must share.
     *
     * @param spaceA space of the first color
     * @param a first color's raw values (not modified)
     * @param spaceB space of the second color
     * @param b second color's raw values (not modified)
     * @return non-negative distance
     * @throws IllegalArgumentException if a space or an array is null, an
     *         array does not hold one value per channel of its space, or
     *         the metric has no native space and the colors are in
     *         different spaces
     */
    @Override
    public double distance(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b) {
        if (nativeSpace() == null) {
            return DistanceMetric.super.distance(spaceA, a, spaceB, b);
        }

        return computeInNativeSpace(spaceA, a, spaceB, b);
    }
}
