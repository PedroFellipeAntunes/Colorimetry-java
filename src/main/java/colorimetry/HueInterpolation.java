package colorimetry;

import colorimetry.math.ColorMath;

/**
 * Which way around the hue circle an interpolation travels from one hue to
 * another, after the hue interpolation methods of CSS Color 4 (shorter,
 * longer, increasing and decreasing). Each mode is one class in
 * colorimetry/interpolation/ that implements this interface, with a
 * singleton instance.
 *
 * Usage:
 *   ColorValue mid = a.lerp(b, 0.5, Longer.INSTANCE);
 */
public interface HueInterpolation {
    /**
     * Canonical display name of this mode.
     *
     * @return display name
     */
    String displayName();

    /**
     * The signed arc from h1 to h2 that this mode travels, for hues in
     * [0, period): h2 - h1, with period added or taken away as the mode's
     * rule says.
     *
     * Precondition, not checked: period is above 0. The library passes the
     * hue channel's maximum, which its channel layout checks when it is
     * built.
     *
     * @param h1 start hue, in [0, period)
     * @param h2 end hue, in [0, period)
     * @param period length of the hue circle (360 for degrees)
     * @return the arc d; the hue at factor t is h1 + d * t
     */
    double arc(double h1, double h2, double period);

    /**
     * Interpolates two hues by factor t: both are wrapped into
     * [0, period), and the result is h1 + d * t with d from
     * {@link #arc(double, double, double)}, wrapped into [0, period).
     *
     * @param h1 start hue
     * @param h2 end hue
     * @param t interpolation factor
     * @param period length of the hue circle (360 for degrees)
     * @return the hue at factor t, in [0, period); NaN if a hue or t is NaN
     */
    default double interpolate(double h1, double h2, double t, double period) {
        double start = wrapHue(h1, period);
        double end = wrapHue(h2, period);

        return wrapHue(start + arc(start, end, period) * t, period);
    }

    /**
     * @param hue a hue
     * @param period length of the hue circle
     * @return the hue wrapped into [0, period)
     */
    private static double wrapHue(double hue, double period) {
        double wrapped = ColorMath.wrap(hue, period);

        // Wrapping a tiny negative hue can round to the period itself
        return wrapped >= period ? 0.0 : wrapped;
    }
}
