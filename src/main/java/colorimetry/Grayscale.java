package colorimetry;

/**
 * A grayscale conversion method. Each implementation converts a color
 * to its achromatic equivalent using a specific luminance/brightness model.
 *
 * Implementations define a native color space and a core operation
 * ({@link #toGrayNative}) that zeroes chromatic channels in that space.
 * {@link #toGray} applies it to a color in any space;
 * {@link colorimetry.grayscale.AbstractGrayscale} implements that conversion to
 * and from the native space.
 *
 * The raw arrays passed to {@link #toGrayNative} and {@link #toGray} may be
 * a color's internal storage, not a copy (copying would allocate on every
 * call of a per-pixel loop). Implementations must only read them and return
 * a new array, never modify the input.
 *
 * Usage:
 *   ColorValue gray = myColor.toGrayscale(CieLightness.INSTANCE);
 */
public interface Grayscale {
    /**
     * The color space this method operates in natively.
     * If the input is already in this space, no conversion is needed.
     *
     * @return native color space
     */
    ColorSpace nativeSpace();

    /**
     * Core grayscale operation in the native space.
     * Receives and returns values in the native space's raw units.
     * Must not modify the input array; return a new one.
     *
     * @param raw values in native space units (must not be modified)
     * @return achromatic values in native space units, in a new array
     */
    double[] toGrayNative(double[] raw);

    /**
     * Display name of this grayscale method (e.g. "CIE L* Lightness").
     *
     * @return display name
     */
    String displayName();

    /**
     * Converts a color to its achromatic equivalent, through the native
     * space when the input is in another space.
     *
     * @param space color space of the input values
     * @param raw values in the input space's raw units (must not be modified)
     * @return achromatic values in the input space's raw units
     * @throws IllegalArgumentException if space or raw is null, or raw does
     *         not hold one value per channel of space
     */
    double[] toGray(ColorSpace space, double[] raw);
}
