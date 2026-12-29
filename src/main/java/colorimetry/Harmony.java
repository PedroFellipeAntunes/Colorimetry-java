package colorimetry;

/**
 * A color harmony: a set of colors built from one color by rotating its hue
 * and moving its lightness. Each implementation defines a native color
 * space, which has a hue channel and a lightness channel, and builds the
 * members there ({@link #harmonyNative}). {@link #harmony} applies it to a
 * color in any space; {@link colorimetry.harmony.AbstractHarmony}
 * implements that conversion to and from the native space.
 *
 * The first member is the color itself. The raw arrays passed to
 * {@link #harmonyNative} and {@link #harmony} may be a color's internal
 * storage, not a copy; implementations must only read them and return new
 * arrays, never modify the input.
 *
 * Usage:
 *   List&lt;ColorValue&gt; triad = myColor.harmony(Triadic.INSTANCE);
 */
public interface Harmony {
    /**
     * The color space the members are built in: it has a hue channel and a
     * lightness channel.
     *
     * @return native color space
     */
    ColorSpace nativeSpace();

    /**
     * Builds the members in the native space. Receives and returns values in
     * the native space's raw units. Must not modify the input array.
     *
     * @param raw a color in native space units (must not be modified)
     * @return the members in native space units, the first built with no
     *         change, each in a new array
     */
    double[][] harmonyNative(double[] raw);

    /**
     * Builds the members of a color in any space. The color is converted to
     * the native space without mapping, the members are built there, and
     * each member but the first is converted back to the color's space with
     * the given mapping mode. The first member is the color itself, not a
     * round trip.
     *
     * @param space color space of the input values
     * @param raw values in the input space's raw units (must not be modified)
     * @param mapping how a member outside the input space's gamut is brought
     *        into it
     * @return the members in the input space's raw units, each in a new array
     * @throws IllegalArgumentException if space, raw or mapping is null, or
     *         raw does not hold one value per channel of space
     */
    double[][] harmony(ColorSpace space, double[] raw, MappingMode mapping);

    /**
     * Display name of this harmony (e.g. "Triadic").
     *
     * @return display name
     */
    String displayName();
}
