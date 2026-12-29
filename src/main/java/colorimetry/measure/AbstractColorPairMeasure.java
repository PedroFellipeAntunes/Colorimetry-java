package colorimetry.measure;

import colorimetry.ColorSpace;
import colorimetry.Preconditions;
import colorimetry.engine.ColorConverter;

/**
 * Base of a measure of a pair of colors computed in a native space: the
 * distance metrics (AbstractDistanceMetric) and the contrast methods
 * (AbstractContrastMethod).
 * It holds the native space, the display name and the symmetry, so a
 * subclass writes only the formula, {@link #computeUnchecked}, which
 * {@link #compute} calls after checking its arrays. Both colors are
 * converted into the native space before the formula with
 * {@link ColorConverter#convertRaw(ColorSpace, ColorSpace, double[])}: the
 * converted values are never returned, so they are the true values,
 * without gamut mapping or the clamp of a bounded channel (two colors
 * above white keep their different CIE Lab L*).
 */
public abstract class AbstractColorPairMeasure {
    private final ColorSpace nativeSpace;
    private final String displayName;
    private final boolean symmetric;

    /**
     * @param nativeSpace space the formula is defined in, or null for a
     *        measure computed in the colors' own space
     * @param displayName name of the measure
     * @param symmetric whether the measure of a and b equals the measure of
     *        b and a
     */
    protected AbstractColorPairMeasure(ColorSpace nativeSpace, String displayName, boolean symmetric) {
        this.nativeSpace = nativeSpace;
        this.displayName = displayName;
        this.symmetric = symmetric;
    }

    /**
     * Space the formula is defined in.
     *
     * @return native space, or null for a measure computed in the colors'
     *         own space
     */
    public ColorSpace nativeSpace() {
        return nativeSpace;
    }

    /**
     * Canonical display name of this measure.
     *
     * @return display name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * Whether the measure of a and b equals the measure of b and a.
     *
     * @return true if the measure is symmetric
     */
    public boolean isSymmetric() {
        return symmetric;
    }

    /**
     * The formula, on two colors in the native space, once their arrays are
     * checked: with a native space, each must hold one value per channel of
     * it; without one, the two must have the same length.
     *
     * @param a first color's raw values in the native space (not modified)
     * @param b second color's raw values in the native space (not modified)
     * @return the measure
     * @throws IllegalArgumentException if a or b is null, or does not hold
     *         one value per channel of the native space, or, without a
     *         native space, their lengths differ
     */
    public final double compute(double[] a, double[] b) {
        if (nativeSpace == null) {
            Preconditions.requireSameLength(a, "a", b, "b");
        } else {
            Preconditions.requireLength(a, nativeSpace.componentCount(), "a");
            Preconditions.requireLength(b, nativeSpace.componentCount(), "b");
        }

        return computeUnchecked(a, b);
    }

    /**
     * The formula, for arrays already checked as {@link #compute} checks
     * them. The library calls it after its own checks, so a color pair is
     * checked once; a subclass writes its formula here.
     *
     * @param a first color's raw values in the native space (not modified)
     * @param b second color's raw values in the native space (not modified)
     * @return the measure
     */
    public abstract double computeUnchecked(double[] a, double[] b);

    /**
     * Converts each color that is not already in the native space into it,
     * then applies {@link #computeUnchecked}. The measure must have a
     * native space.
     *
     * @param spaceA space of the first color
     * @param a first color's raw values (not modified)
     * @param spaceB space of the second color
     * @param b second color's raw values (not modified)
     * @return the measure
     * @throws IllegalArgumentException if a space or an array is null, or
     *         an array does not hold one value per channel of its space
     */
    protected final double computeInNativeSpace(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b) {
        Preconditions.requireNonNull(spaceA, "spaceA");
        Preconditions.requireLength(a, spaceA.componentCount(), "a");
        Preconditions.requireNonNull(spaceB, "spaceB");
        Preconditions.requireLength(b, spaceB.componentCount(), "b");

        double[] nativeA = spaceA == nativeSpace ? a : ColorConverter.convertRawUnchecked(spaceA, nativeSpace, a);
        double[] nativeB = spaceB == nativeSpace ? b : ColorConverter.convertRawUnchecked(spaceB, nativeSpace, b);

        return computeUnchecked(nativeA, nativeB);
    }
}
