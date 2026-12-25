package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HCB (Hue, Chroma, Brightness) color space descriptor.
 * Also known as HCV (Hue, Chroma, Value).
 *
 * Library-defined: no source defines HCB. It is derived from HSB/HSV
 * (A. R. Smith, SIGGRAPH 1978) by exposing the raw chroma instead of the
 * relative saturation, and its formulas are the definition: on unit RGB,
 * the hue of the hexcone, C = max - min and B = max.
 *
 * Chroma is 0 on the achromatic axis: C = max - min, 0 when R = G = B.
 */
public final class Hcb extends RgbHueModel {
    public static final Hcb INSTANCE = new Hcb(Bt709.INSTANCE.gamma());

    private Hcb(RgbLike parent) {
        super("HCB", parent, Bt709.INSTANCE.gamma(), new String[] {"Hue", "Chroma", "Brightness"}, ChannelRole.RADIAL, ChannelRole.VALUE);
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

    // ===== MATH =====

    /**
     * Converts HCB to RGB [0,1]: the largest channel is the brightness and
     * the smallest is brightness minus chroma, the inverse of
     * {@link #fromUnitRgb}. Internally recovers saturation as
     * chroma/brightness, then applies standard HSB sector logic. A chroma
     * above the brightness gives a negative channel: the input is outside
     * the gamut, which the engine maps.
     *
     * @param hue hue in degrees [0, 360)
     * @param chroma raw chroma percentage [0, 100]
     * @param brightness brightness percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double chroma, double brightness) {
        double v = brightness / 100.0;
        double c = chroma / 100.0;

        if (v == 0.0) {
            // No saturation at brightness 0: the channels lie from -chroma to 0
            return c == 0.0 ? new double[] {0.0, 0.0, 0.0} : Hexcone.rgbBetween(hue, -c, 0.0);
        }

        return Hexcone.toRgb(hue, c / v, v);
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
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        // Raw chroma instead of relative saturation (the key difference from HSB)
        double chroma = max - min;
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, chroma * 100.0, max * 100.0};
    }
}
