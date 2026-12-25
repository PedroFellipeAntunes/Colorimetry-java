package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HWB (Hue, Whiteness, Blackness) color space descriptor.
 *
 * Source: A. R. Smith, "HWB - A More Intuitive Hue-Based Color Model",
 *         Journal of Graphics Tools, Vol. 1, No. 1, 1996.
 *
 * Its box lies within the parent's box by construction: HWB is HSB with
 * B = 1 - blackness and S = 1 - whiteness / B, both in [0, 1] while
 * whiteness and blackness sum below 1, and a sum of 1 or more gives the
 * gray W / (W + B), also in [0, 1].
 */
public final class Hwb extends RgbHueModel {
    public static final Hwb INSTANCE = new Hwb(Bt709.INSTANCE.gamma());

    private Hwb(RgbLike parent) {
        // Whiteness and blackness are not the distance from the achromatic axis: no radial channel
        super("HWB", parent, Bt709.INSTANCE.gamma(), HueModelLayout.ofRgb(new String[] {"Hue", "Whiteness", "Blackness"}, ChannelRole.WHITENESS, ChannelRole.BLACKNESS, HueModelLayout.boundedAs(parent)).withBoxWithinParentBounds());
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HWB derives from
     * @return a new HWB descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hwb of(RgbLike parent) {
        return new Hwb(parent);
    }

    // ===== MATH =====

    /**
     * Converts HWB to RGB [0,1].
     * Derives HSB saturation and brightness from whiteness/blackness,
     * then applies standard sector logic.
     *
     * @param hue hue in degrees [0, 360)
     * @param whiteness whiteness percentage [0, 100]
     * @param blackness blackness percentage [0, 100]
     * @return RGB in [0, 1]
     */
    @Override
    double[] toUnitRgb(double hue, double whiteness, double blackness) {
        double w = whiteness / 100.0;
        double k = blackness / 100.0;
        double sum = w + k;

        // A NaN whiteness or blackness leaves open whether the color is a gray
        if (Double.isNaN(sum)) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        // When W + B >= 1 the color is fully desaturated; normalize to a gray
        if (sum >= 1.0) {
            // An infinite sum would give 0 whatever the whiteness is
            double gray = Double.isInfinite(sum) ? Double.NaN : w / sum;

            return new double[] {gray, gray, gray};
        }

        // Recover HSB brightness and saturation from whiteness/blackness
        double brightness = 1.0 - k;
        double saturation = brightness > 0.0 ? 1.0 - w / brightness : 0.0;

        return Hexcone.toRgb(hue, saturation, brightness);
    }

    /**
     * Converts RGB [0,1] to HWB.
     * Whiteness = min channel, blackness = 1 - max channel.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HWB as [hue 0-360, whiteness 0-100, blackness 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double hue = Hexcone.hue(red, green, blue, max, min);

        // Whiteness = min channel, blackness = 1 - max channel
        return new double[] {hue * 360.0, min * 100.0, (1.0 - max) * 100.0};
    }
}
