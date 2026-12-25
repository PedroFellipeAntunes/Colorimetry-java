package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.types.RgbLike;

/**
 * HCY (Hue, Chroma, Luma) color space descriptor.
 *
 * Library-defined: the name follows K. Shapran, "HCY Color Space" (2009),
 * a source that was not found, so the formulas are the definition: on unit
 * RGB, the hue of the hexcone, C = max - min and Y = the parent's
 * {@link colorimetry.types.RgbLike#lumaCoefficients()} applied to the
 * encoded channels (BT.601's 0.299, 0.587, 0.114 on the default parent).
 *
 * Chroma is 0 on the achromatic axis: C = max - min, 0 when R = G = B.
 */
public final class Hcy extends RgbHueModel {
    public static final Hcy INSTANCE = new Hcy(Bt601.INSTANCE.gamma());

    // Luma coefficients from parent RGB space
    private final double wr;
    private final double wg;
    private final double wb;

    private Hcy(RgbLike parent) {
        super("HCY", parent, Bt601.INSTANCE.gamma(), new String[] {"Hue", "Chroma", "Luma"}, ChannelRole.RADIAL, ChannelRole.LIGHTNESS);
        double[] luma = parent.lumaCoefficients();
        this.wr = luma[0];
        this.wg = luma[1];
        this.wb = luma[2];
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HCY derives from
     * @return a new HCY descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hcy of(RgbLike parent) {
        return new Hcy(parent);
    }

    // ===== MATH =====

    /**
     * Converts HCY to RGB [0,1].
     * Builds a pure-chroma RGB triplet from hue, then shifts all channels
     * uniformly so the weighted luma matches the target Y.
     *
     * @param hue hue in degrees [0, 360)
     * @param chroma raw chroma percentage [0, 100]
     * @param luma luma percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double chroma, double luma) {
        double c = chroma / 100.0;
        double y = luma / 100.0;
        double h = ColorMath.wrap(hue, 360.0) / 360.0;

        double segment = h * 6.0;
        // Secondary = the non-dominant chromatic channel within the sector
        double secondary = c * (1.0 - Math.abs(segment % 2.0 - 1.0));

        // Build pure-chroma RGB (no lightness yet): dominant = c, secondary = x, third = 0
        double[] rgb = Hexcone.placeInSector((int) segment, c, secondary, 0.0);

        // Shift all channels so weighted luma equals target Y
        double offset = y - (wr * rgb[0] + wg * rgb[1] + wb * rgb[2]);

        return new double[] {
            rgb[0] + offset,
            rgb[1] + offset,
            rgb[2] + offset
        };
    }

    /**
     * Converts RGB [0,1] to HCY.
     * Chroma is raw (max - min), luma is BT.601 weighted sum.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HCY as [hue 0-360, chroma 0-100, luma 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double chroma = max - min;
        // Luma = BT.601 weighted sum (not max like HSB, not midpoint like HSL)
        double luma = wr * red + wg * green + wb * blue;
        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, chroma * 100.0, luma * 100.0};
    }
}
