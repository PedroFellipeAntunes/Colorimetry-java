package colorimetry.spaces.hue;

import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HSB (Hue, Saturation, Brightness) color space descriptor.
 * Also known as HSV (Hue, Saturation, Value).
 *
 * Source: A. R. Smith, "Color Gamut Transform Pairs", SIGGRAPH 1978.
 */
public final class Hsb extends RgbHueModelSpace {
    public static final Hsb INSTANCE = new Hsb(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 100.0, 100.0};

    private Hsb(RgbLike parent) {
        super("HSB", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Saturation", "Brightness"});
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

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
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
    private static double[] hsbToRgb(double hue, double saturation, double brightness) {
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
    private static double[] rgbToHsb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double delta = max - min;

        // Brightness = max channel, saturation = chroma relative to brightness
        double brightness = max;
        double saturation = SaturationSingularity.relativeChroma(delta, max);
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, saturation * 100.0, brightness * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HSB → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hsbToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HSB
        return rgbToHsb(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}