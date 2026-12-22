package colorimetry.spaces.hue;

import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HSL (Hue, Saturation, Lightness) color space descriptor.
 *
 * Source: A. R. Smith, "Color Gamut Transform Pairs", SIGGRAPH 1978.
 *         G. H. Joblove and D. Greenberg, "Color Spaces for Computer
 *         Graphics", SIGGRAPH 1978.
 */
public final class Hsl extends RgbHueModelSpace {
    public static final Hsl INSTANCE = new Hsl(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 100.0, 50.0};

    private Hsl(RgbLike parent) {
        super("HSL", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Saturation", "Lightness"});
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

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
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
    private static double[] hslToRgb(double hue, double saturation, double lightness) {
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
    private static double[] rgbToHsl(double red, double green, double blue) {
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
            saturation = SaturationSingularity.relativeChroma(delta, 1.0 - Math.abs(2.0 * lightness - 1.0));

            hue = Hexcone.hue(red, green, blue, max, min);
        }

        return new double[] {hue * 360.0, saturation * 100.0, lightness * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HSL → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hslToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HSL
        return rgbToHsl(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}