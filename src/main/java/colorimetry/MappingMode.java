package colorimetry;

/**
 * How a conversion brings a color into a target space whose gamut it lies
 * outside. Each mode is one class in colorimetry/mapping/ that implements
 * this interface, with a singleton instance.
 *
 * A color inside the target's gamut converts the same in every mode the
 * library provides; the modes differ only in the colors they map.
 *
 * Usage:
 *   ColorValue inSrgb = oklch.to(srgb, HuePreserving.INSTANCE);
 */
public interface MappingMode {
    /**
     * Canonical display name of this mode.
     *
     * @return display name
     */
    String displayName();

    /**
     * Converts raw values from one space to another, mapping a color that
     * lies outside the target's gamut into it. Must not modify the input
     * array; returns a new one. Non-finite input gives NaN in every channel,
     * as {@link colorimetry.engine.ColorConverter#convert(ColorSpace, ColorSpace, double[])}.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in the source's native units (must not be modified)
     * @return values in the target's native units, in a new array
     * @throws IllegalArgumentException if source, target or raw is null, or
     *         raw does not hold one value per channel of source
     */
    double[] map(ColorSpace source, ColorSpace target, double[] raw);
}
