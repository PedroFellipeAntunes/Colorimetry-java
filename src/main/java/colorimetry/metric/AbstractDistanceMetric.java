package colorimetry.metric;

import colorimetry.ColorSpace;
import colorimetry.DistanceMetric;
import colorimetry.engine.ColorConverter;

/**
 * Base of the distance metrics: holds the native space, the display name
 * and the symmetry, so a subclass writes only {@link #compute}. A
 * color-difference metric has a native space, and both colors are
 * converted into it before the formula with
 * {@link ColorConverter#convertRaw(ColorSpace, ColorSpace, double[])}: the
 * converted values are never returned, so they are the true values,
 * without gamut mapping or the clamp of a bounded channel (two colors
 * above white keep their different CIE Lab L*). A generic metric has no
 * native space and computes in the colors' own space.
 */
public abstract class AbstractDistanceMetric implements DistanceMetric {
    private final ColorSpace nativeSpace;
    private final String displayName;
    private final boolean symmetric;

    /**
     * @param nativeSpace space the formula is defined in, or null for a generic metric
     * @param displayName name of the metric
     * @param symmetric whether the distance from a to b equals the distance from b to a
     */
    protected AbstractDistanceMetric(ColorSpace nativeSpace, String displayName, boolean symmetric) {
        this.nativeSpace = nativeSpace;
        this.displayName = displayName;
        this.symmetric = symmetric;
    }

    @Override
    public ColorSpace nativeSpace() {
        return nativeSpace;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public boolean isSymmetric() {
        return symmetric;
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
     * @throws IllegalArgumentException if the metric has no native space
     *         and the colors are in different spaces
     */
    @Override
    public double distance(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b) {
        if (nativeSpace == null) {
            return DistanceMetric.super.distance(spaceA, a, spaceB, b);
        }

        double[] nativeA = spaceA == nativeSpace ? a : ColorConverter.convertRaw(spaceA, nativeSpace, a);
        double[] nativeB = spaceB == nativeSpace ? b : ColorConverter.convertRaw(spaceB, nativeSpace, b);

        return compute(nativeA, nativeB);
    }
}
