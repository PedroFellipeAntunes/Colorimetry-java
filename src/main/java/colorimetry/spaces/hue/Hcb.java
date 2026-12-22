package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HCB (Hue, Chroma, Brightness) color space descriptor.
 * Also known as HCV (Hue, Chroma, Value).
 *
 * Source: Derived from HSB/HSV (A. R. Smith, SIGGRAPH 1978) by exposing
 *         the raw chroma instead of the relative saturation.
 */
public final class Hcb extends RgbHueModelSpace {
    public static final Hcb INSTANCE = new Hcb(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 100.0, 100.0};

    private Hcb(RgbLike parent) {
        super("HCB", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Chroma", "Brightness"});
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HCB derives from
     * @return a new HCB descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hcb of(RgbLike parent) {
        return new Hcb(parent);
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    // ===== MATH =====

    /**
     * Converts HCB to RGB [0,1].
     * Internally recovers saturation as chroma/brightness, then applies
     * standard HSB sector logic.
     *
     * @param hue hue in degrees [0, 360)
     * @param chroma raw chroma percentage [0, 100]
     * @param brightness brightness percentage [0, 100]
     * @return RGB in [0, 1]
     */
    private static double[] hcbToRgb(double hue, double chroma, double brightness) {
        double v = brightness / 100.0;

        if (v == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Recover relative saturation from raw chroma; clamp to 1.0 since C can't exceed V
        double c = chroma / 100.0;
        double s = ColorSpace.clamp(c / v, 0.0, 1.0);

        return Hexcone.toRgb(hue, s, v);
    }

    /**
     * Converts RGB [0,1] to HCB.
     * Unlike HSB which outputs relative saturation (chroma/max), HCB outputs
     * raw chroma (max - min) directly.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HCB as [hue 0-360, chroma 0-100, brightness 0-100]
     */
    private static double[] rgbToHcb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        // Raw chroma instead of relative saturation (the key difference from HSB)
        double chroma = max - min;
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, chroma * 100.0, max * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HCB → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hcbToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HCB
        return rgbToHcb(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}