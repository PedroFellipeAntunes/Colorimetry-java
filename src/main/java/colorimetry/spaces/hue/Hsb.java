package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HSB (Hue, Saturation, Brightness) color space descriptor.
 * Also known as HSV (Hue, Saturation, Value).
 *
 * Source: A. R. Smith, "Color Gamut Transform Pairs", SIGGRAPH 1978.
 *
 * Its box lies within the parent's box by construction: for S and B in
 * [0, 1] the hexcone gives each RGB channel between B (1 - S) and B, so
 * inside [0, 1].
 *
 * Saturation is 0 on the achromatic axis: Smith defines S = (max - min) / max,
 * and S = 0 when max = min.
 */
public final class Hsb extends RgbHueModel {
    public static final Hsb INSTANCE = new Hsb(Bt709.INSTANCE.gamma());

    private Hsb(RgbLike parent) {
        super("HSB", parent, Bt709.INSTANCE.gamma(), HueModelLayout.ofRgb(new String[] {"Hue", "Saturation", "Brightness"}, ChannelRole.SATURATION, ChannelRole.VALUE, HueModelLayout.boundedAs(parent)).withBoxWithinParentBounds());
    }

    /**
     * Creates an HSB instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HSB derives from
     * @return a new HSB descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hsb of(RgbLike parent) {
        return new Hsb(parent);
    }

    // ===== MATH =====

    /**
     * Converts HSB to RGB [0,1].
     *
     * @param hue hue in degrees [0, 360)
     * @param saturation saturation percentage [0, 100]
     * @param brightness brightness percentage [0, 100]
     * @return RGB in [0, 1]
     */
    @Override
    double[] toUnitRgb(double hue, double saturation, double brightness) {
        double s = saturation / 100.0;
        double v = brightness / 100.0;

        // Achromatic: no hue contribution
        if (s == 0.0) {
            return new double[] {v, v, v};
        }

        return Hexcone.toRgb(hue, s, v);
    }

    /**
     * Converts RGB [0,1] to HSB.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HSB as [hue 0-360, saturation 0-100, brightness 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double delta = max - min;

        // Brightness = max channel, saturation = chroma relative to brightness
        double brightness = max;
        double saturation = delta / max;
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, saturation * 100.0, brightness * 100.0};
    }
}
