package colorimetry;

/**
 * Descriptor for a distance metric between two color values.
 * Each metric is one class in colorimetry/metric/ that implements
 * this interface.
 *
 * A generic metric (Euclidean, Manhattan and the like) has no native
 * space: it operates on the raw values of the colors' own space, and the
 * quality of the result depends on that space. A color-difference formula
 * (CIEDE2000, Delta E OK and the like) has a native space, the space its
 * formula is defined in: {@link #distance(ColorSpace, double[], ColorSpace, double[])}
 * converts both colors into it before the formula, whatever space
 * they are in. The library's metrics extend
 * {@link colorimetry.metric.AbstractDistanceMetric}, which holds the
 * native space (null for a generic metric) and converts.
 *
 * The arrays passed to {@link #compute} and {@link #computeUnchecked} are
 * the colors' internal storage,
 * not copies (copying would allocate on every call of a per-pixel loop).
 * Implementations must only read them, never modify them.
 */
public interface DistanceMetric {
    /**
     * Canonical display name of this metric.
     *
     * @return display name
     */
    String displayName();

    /**
     * Computes the distance between two raw value arrays of equal length:
     * values of the native space for a metric that has one, of the colors'
     * own space otherwise. Must not modify either array. For a metric that
     * is not symmetric, the first color is the reference.
     *
     * @param a first color's raw values
     * @param b second color's raw values
     * @return non-negative distance
     * @throws IllegalArgumentException in the library's metrics, if a or b
     *         is null, or does not hold one value per channel of the native
     *         space, or, for a generic metric, their lengths differ
     */
    double compute(double[] a, double[] b);

    /**
     * {@link #compute} without the checks of its arrays, for code that has
     * already checked them: the library calls it from
     * {@link #distance(ColorSpace, double[], ColorSpace, double[])} and
     * {@link colorimetry.value.ColorValue#distance(colorimetry.value.ColorValue, DistanceMetric)}.
     * The library's metrics hold their formula here
     * ({@link colorimetry.measure.AbstractColorPairMeasure#computeUnchecked}).
     * This default calls compute, for an implementation that writes only
     * compute.
     *
     * @param a first color's raw values, checked
     * @param b second color's raw values, checked
     * @return non-negative distance
     */
    default double computeUnchecked(double[] a, double[] b) {
        return compute(a, b);
    }

    /**
     * The color space the metric's formula is defined in.
     *
     * @return native color space, or null for a generic metric, which
     *         operates in the colors' own space (the default)
     */
    default ColorSpace nativeSpace() {
        return null;
    }

    /**
     * Whether the distance from a to b always equals the distance from b
     * to a. A metric that is not symmetric takes the first color as the
     * reference, against which the second is compared.
     *
     * @return true if the metric declares itself symmetric; false by
     *         default
     */
    default boolean isSymmetric() {
        return false;
    }

    /**
     * Distance between two colors given in their own spaces. A metric with
     * a native space converts both into it and computes there; that
     * conversion is {@link colorimetry.metric.AbstractDistanceMetric}'s.
     * This default, for a generic metric, computes in the colors' space,
     * which both must share.
     *
     * @param spaceA space of the first color
     * @param a first color's raw values (must not be modified)
     * @param spaceB space of the second color
     * @param b second color's raw values (must not be modified)
     * @return non-negative distance
     * @throws IllegalArgumentException if a space or an array is null, an
     *         array does not hold one value per channel of its space, the
     *         colors are in different spaces, or the metric has a native
     *         space and does not override this method
     */
    default double distance(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b) {
        Preconditions.requireNonNull(spaceA, "spaceA");
        Preconditions.requireLength(a, spaceA.componentCount(), "a");
        Preconditions.requireNonNull(spaceB, "spaceB");
        Preconditions.requireLength(b, spaceB.componentCount(), "b");

        if (nativeSpace() != null) {
            throw new IllegalArgumentException(displayName() + " has a native space and must convert to it: extend AbstractDistanceMetric");
        }

        if (spaceA != spaceB) {
            throw new IllegalArgumentException(displayName() + " compares colors of one space, not " + spaceA.displayName() + " and " + spaceB.displayName());
        }

        return computeUnchecked(a, b);
    }
}
