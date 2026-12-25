package colorimetry;

/**
 * What a channel of a color space stands for, as far as the hue and the
 * achromatic axis are concerned. {@link ColorSpace#channelRole(int)} gives
 * the role of each channel; the hue and radial channel queries derive from
 * it.
 *
 * A color is achromatic (gray, black or white) when one of these holds,
 * each within 1e-9 of the channel's range: a radial channel is at 0; a
 * {@link #SATURATION} is paired with a
 * {@link #LIGHTNESS} at or beyond either end, or with a {@link #VALUE} at
 * or below its minimum; a {@link #MAGNITUDE} is at or below its minimum;
 * {@link #WHITENESS} plus {@link #BLACKNESS} reaches the maximum. A space
 * whose layout extends AbstractColorSpace then gives the radial channel 0
 * and the hue 0.
 */
public enum ChannelRole {
    /** None of the roles below. */
    NONE,

    /** The hue angle, from 0 to the channel's maximum (a full turn). */
    HUE,

    /**
     * Distance from the achromatic axis, 0 on it (chroma, colorfulness), or
     * the angle from it (MSH saturation).
     */
    RADIAL,

    /**
     * Radial as chroma over the largest chroma the model allows at the
     * color's lightness: 0 on the achromatic axis, and 0/0 where that
     * largest chroma vanishes, at the ends of the lightness or value it is
     * paired with.
     */
    SATURATION,

    /** Lightness: a saturation is achromatic at both of its ends. */
    LIGHTNESS,

    /** Brightness, value or intensity: a saturation is achromatic at its minimum. */
    VALUE,

    /** Whiteness: achromatic when whiteness plus blackness reaches the maximum. */
    WHITENESS,

    /** Blackness, paired with {@link #WHITENESS}. */
    BLACKNESS,

    /** Distance from black: achromatic at its minimum (MSH magnitude). */
    MAGNITUDE;

    /**
     * @return true for {@link #RADIAL} and {@link #SATURATION}: the
     *         channel is measured from the
     *         achromatic axis, 0 on it
     */
    public boolean isRadial() {
        return this == RADIAL || this == SATURATION;
    }
}
