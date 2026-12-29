package colorimetry.contrast;

import colorimetry.ColorSpace;

/**
 * A contrast between two colors: how far apart their luminances are, by
 * one formula. Each method is one class in colorimetry/contrast/ with a
 * singleton instance, usually extending {@link AbstractContrastMethod}.
 *
 * Usage:
 *   double ratio = text.contrast(background, Wcag21.INSTANCE);
 */
public interface ContrastMethod {
    /**
     * Canonical display name of this method.
     *
     * @return display name
     */
    String displayName();

    /**
     * Space the formula is defined in, which both colors are converted
     * into.
     *
     * @return native space
     */
    ColorSpace nativeSpace();

    /**
     * Whether the contrast of a and b equals the contrast of b and a.
     *
     * @return true if the method is symmetric
     */
    boolean isSymmetric();

    /**
     * The contrast of two colors, each in its own space.
     *
     * @param spaceA space of the first color
     * @param a first color's raw values (not modified)
     * @param spaceB space of the second color
     * @param b second color's raw values (not modified)
     * @return the contrast; NaN if a color has a NaN channel
     * @throws IllegalArgumentException if a space or an array is null, or
     *         an array does not hold one value per channel of its space
     */
    double contrast(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b);
}
