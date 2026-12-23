package colorimetry;

import colorimetry.engine.ColorConverter;

/**
 * A grayscale conversion method. Each implementation converts a color
 * to its achromatic equivalent using a specific luminance/brightness model.
 *
 * Implementations define a native color space and a core operation
 * ({@link #toGrayNative}) that zeroes chromatic channels in that space.
 * The default {@link #toGray} handles conversion to/from the native space
 * automatically, so implementations never need to manage conversions.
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
     * Applies luma coefficients to RGB channels to produce a uniform gray. Used
     * by luma-based grayscale methods, which take their weights from
     * {@link colorimetry.types.RgbLike#lumaCoefficients()}: the Y-row of the
     * RGB-to-XYZ matrix, or the standard's own constants where it defines them.
     *
     * @param raw RGB channel values
     * @param luma luma coefficients {Wr, Wg, Wb}
     * @return uniform gray {Y, Y, Y} where Y = Wr*R + Wg*G + Wb*B
     */
    static double[] applyLuma(double[] raw, double[] luma) {
        double y = luma[0] * raw[0] + luma[1] * raw[1] + luma[2] * raw[2];

        return new double[] {y, y, y};
    }

    /**
     * Display name of this grayscale method (e.g. "CIE L* Lightness").
     *
     * @return display name
     */
    String displayName();

    /**
     * Converts a color to its achromatic equivalent.
     * If the input is already in the native space, applies the core operation
     * directly. Otherwise, converts to the native space, applies, and converts back.
     *
     * @param space color space of the input values
     * @param raw values in the input space's raw units
     * @return achromatic values in the input space's raw units
     */
    default double[] toGray(ColorSpace space, double[] raw) {
        if (space == nativeSpace()) {
            return toGrayNative(raw);
        }

        double[] converted = ColorConverter.convert(space, nativeSpace(), raw);
        double[] gray = toGrayNative(converted);

        return ColorConverter.convert(nativeSpace(), space, gray);
    }
}
