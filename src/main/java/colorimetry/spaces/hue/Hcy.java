package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.types.RgbLike;

/**
 * HCY (Hue, Chroma, Luma) color space descriptor.
 *
 * Source: K. Shapran, Colour space viewer (Qt/C++ program, GPL-3),
 *         2011-2013, Google Code project colour-space-viewer, file
 *         trunk/mainwindow.cpp: MainWindow::rgb_to_hcy (lines 225-326)
 *         and MainWindow::hcy_to_rgba (lines 328-406). The code is the
 *         only source: no paper on HCY was found.
 *
 * On unit RGB: the hue of the hexcone; Y the weighted sum of the encoded
 * channels; and C = max - min divided by Y / Y_peak when Y is below
 * Y_peak, otherwise by (1 - Y) / (1 - Y_peak), where Y_peak is the luma of
 * the color of largest chroma at that hue (one channel 1, one 0). The
 * chroma is then 1 on the boundary of the RGB cube at every hue and luma.
 * The inverse multiplies the chroma by the same factor, builds the hexcone
 * color of that chroma and shifts every channel to luma Y.
 *
 * Shapran fixes the weights 0.299, 0.587 and 0.114 (BT.601), the luma
 * coefficients of the default parent. Another parent uses its own
 * {@link colorimetry.types.RgbLike#lumaCoefficients()}.
 *
 * Its box lies within the parent's box by construction, for luma weights
 * that are not negative and sum to 1: with the scaled chroma, the largest
 * channel is at most Y / Y_peak below Y_peak and 1 above it, and the
 * smallest at least 0.
 *
 * Chroma is 0 on the achromatic axis: max - min is 0 when R = G = B. It
 * is 0/0 at black and white, where the luma is at an end.
 */
public final class Hcy extends RgbHueModel {
    public static final Hcy INSTANCE = new Hcy(Bt601.INSTANCE.gamma());

    // Luma coefficients from parent RGB space
    private final double wr;
    private final double wg;
    private final double wb;

    private Hcy(RgbLike parent) {
        super("HCY", parent, Bt601.INSTANCE.gamma(), HueModelLayout.ofRgb(new String[] {"Hue", "Chroma", "Luma"}, ChannelRole.SATURATION, ChannelRole.LIGHTNESS, HueModelLayout.boundedAs(parent)).withBoxWithinParentBounds());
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
     * The luma of the color of largest chroma at a hue: one channel 1, the
     * smallest 0, the middle one on the hexcone (Shapran's Y_peak).
     *
     * @param h hue as a fraction of a turn, in [0, 1)
     * @return the luma of that color
     */
    private double peakLuma(double h) {
        double segment = h * 6.0;
        double[] rgb = Hexcone.placeInSector((int) segment, 1.0, 1.0 - Math.abs(segment % 2.0 - 1.0), 0.0);

        return wr * rgb[0] + wg * rgb[1] + wb * rgb[2];
    }

    /**
     * The factor from Shapran's chroma to max - min: Y / Y_peak when the
     * luma is below Y_peak, otherwise (1 - Y) / (1 - Y_peak).
     *
     * @param y luma, in [0, 1] inside the gamut
     * @param peak luma of the color of largest chroma at the hue
     * @return the factor, in [0, 1] inside the gamut
     */
    private static double chromaScale(double y, double peak) {
        return y < peak ? y / peak : (1.0 - y) / (1.0 - peak);
    }

    /**
     * Converts HCY to RGB [0,1].
     * Scales the chroma to max - min at the hue and luma, builds a
     * pure-chroma RGB triplet from hue, then shifts all channels uniformly
     * so the weighted luma matches the target Y.
     *
     * @param hue hue in degrees [0, 360)
     * @param chroma chroma percentage [0, 100]
     * @param luma luma percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double chroma, double luma) {
        double y = luma / 100.0;
        double h = ColorMath.wrap(hue, 360.0) / 360.0;
        double c = chroma / 100.0 * chromaScale(y, peakLuma(h));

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
     * Chroma is max - min divided by the factor at the hue and luma; luma
     * is the weighted sum.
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
        double delta = max - min;
        // Luma = weighted sum (not max like HSB, not midpoint like HSL)
        double luma = wr * red + wg * green + wb * blue;
        double hue = Hexcone.hue(red, green, blue, max, min);
        double chroma = delta == 0.0 ? 0.0 : delta / chromaScale(luma, peakLuma(hue));

        return new double[] {hue * 360.0, chroma * 100.0, luma * 100.0};
    }
}
