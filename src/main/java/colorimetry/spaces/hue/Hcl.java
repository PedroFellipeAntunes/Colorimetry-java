package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HCL (Hue, Chroma, Lightness) color space descriptor.
 *
 * Library-defined: derived from HSL (Joblove and Greenberg, SIGGRAPH 1978)
 * by exposing the raw chroma instead of the relative saturation, and its
 * formulas are the definition: on unit RGB, the hue of the hexcone,
 * C = max - min and L = (max + min) / 2. It is not the HCL of Sarifuddin
 * and Missaoui (2005), nor the polar CIE Luv that some tools call HCL.
 *
 * Chroma is 0 on the achromatic axis: C = max - min, 0 when R = G = B.
 */
public final class Hcl extends RgbHueModel {
    public static final Hcl INSTANCE = new Hcl(Bt709.INSTANCE.gamma());

    private Hcl(RgbLike parent) {
        super("HCL", parent, Bt709.INSTANCE.gamma(), new String[] {"Hue", "Chroma", "Lightness"}, ChannelRole.RADIAL, ChannelRole.LIGHTNESS);
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HCL derives from
     * @return a new HCL descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hcl of(RgbLike parent) {
        return new Hcl(parent);
    }

    // ===== MATH =====

    /**
     * Converts HCL to RGB [0,1].
     * From chroma and lightness: upper = L + C/2, lower = L - C/2,
     * then piecewise hue interpolation identical to HSL. Channels outside
     * [0, 1] mean the input is outside the gamut, which the engine maps.
     *
     * @param hue hue in degrees [0, 360)
     * @param chroma raw chroma percentage [0, 100]
     * @param lightness lightness percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double chroma, double lightness) {
        double c = chroma / 100.0;
        double l = lightness / 100.0;

        if (c == 0.0) {
            return new double[] {l, l, l};
        }

        return Hexcone.rgbBetween(hue, l - c / 2.0, l + c / 2.0);
    }

    /**
     * Converts RGB [0,1] to HCL.
     * Unlike HSL which outputs relative saturation, HCL outputs
     * raw chroma (max - min) directly alongside lightness (max + min) / 2.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HCL as [hue 0-360, chroma 0-100, lightness 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double chroma = max - min;
        double lightness = (max + min) / 2.0;
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, chroma * 100.0, lightness * 100.0};
    }
}
