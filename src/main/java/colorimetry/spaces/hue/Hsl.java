package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HSL (Hue, Saturation, Lightness) color space descriptor.
 *
 * Source: A. R. Smith, "Color Gamut Transform Pairs", SIGGRAPH 1978.
 *         G. H. Joblove and D. Greenberg, "Color Spaces for Computer
 *         Graphics", SIGGRAPH 1978.
 *
 * Its box lies within the parent's box by construction: for S and L in
 * [0, 1] the chroma is S (1 - |2L - 1|), at most 2 min(L, 1 - L), and each
 * RGB channel lies between L - C/2 and L + C/2, so inside [0, 1].
 *
 * Saturation is 0 on the achromatic axis: Joblove and Greenberg and Smith
 * define it from max - min, and S = 0 when max = min.
 */
public final class Hsl extends RgbHueModel {
    public static final Hsl INSTANCE = new Hsl(Bt709.INSTANCE.gamma());

    private Hsl(RgbLike parent) {
        super("HSL", parent, Bt709.INSTANCE.gamma(), HueModelLayout.ofRgb(new String[] {"Hue", "Saturation", "Lightness"}, ChannelRole.SATURATION, ChannelRole.LIGHTNESS, HueModelLayout.boundedAs(parent)).withBoxWithinParentBounds());
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HSL derives from
     * @return a new HSL descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hsl of(RgbLike parent) {
        return new Hsl(parent);
    }

    // ===== MATH =====

    /**
     * Converts HSL to RGB [0,1].
     *
     * @param hue hue in degrees [0, 360)
     * @param saturation saturation percentage [0, 100]
     * @param lightness lightness percentage [0, 100]
     * @return RGB in [0, 1]
     */
    @Override
    double[] toUnitRgb(double hue, double saturation, double lightness) {
        double s = saturation / 100.0;
        double l = lightness / 100.0;

        // Achromatic: no hue contribution
        if (s == 0.0) {
            return new double[] {l, l, l};
        }

        // upper/lower define the channel value range; formula changes at L=0.5
        // because saturation stretches symmetrically around the lightness midpoint
        double upper = l < 0.5 ? l * (1.0 + s) : l + s - l * s;
        double lower = 2.0 * l - upper;

        return Hexcone.rgbBetween(hue, lower, upper);
    }

    /**
     * Converts RGB [0,1] to HSL.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HSL as [hue 0-360, saturation 0-100, lightness 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));

        // Lightness = midpoint between brightest and darkest channel
        double lightness = (max + min) / 2.0;
        double delta = max - min;
        double saturation;
        double hue;

        if (delta == 0.0) {
            hue = 0.0;
            saturation = 0.0;
        } else {
            // Chroma over the chroma capacity at this lightness (1 - |2L - 1|), 0 at black and white
            saturation = delta / (1.0 - Math.abs(2.0 * lightness - 1.0));

            hue = Hexcone.hue(red, green, blue, max, min);
        }

        return new double[] {hue * 360.0, saturation * 100.0, lightness * 100.0};
    }
}
