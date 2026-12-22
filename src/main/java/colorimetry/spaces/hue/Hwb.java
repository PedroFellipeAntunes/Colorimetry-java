package colorimetry.spaces.hue;

import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HWB (Hue, Whiteness, Blackness) color space descriptor.
 *
 * Source: A. R. Smith, "HWB - A More Intuitive Hue-Based Color Model",
 *         Journal of Graphics Tools, Vol. 1, No. 1, 1996.
 */
public final class Hwb extends RgbHueModelSpace {
    public static final Hwb INSTANCE = new Hwb(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 0.0, 0.0};

    private Hwb(RgbLike parent) {
        super("HwB", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Whiteness", "Blackness"});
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

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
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
    private static double[] hwbToRgb(double hue, double whiteness, double blackness) {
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
    private static double[] rgbToHwb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double hue = Hexcone.hue(red, green, blue, max, min);

        // Whiteness = min channel, blackness = 1 - max channel
        return new double[] {hue * 360.0, min * 100.0, (1.0 - max) * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HWB → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hwbToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HWB
        return rgbToHwb(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}