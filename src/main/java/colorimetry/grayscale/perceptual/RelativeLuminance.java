package colorimetry.grayscale.perceptual;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709RgbLinear;

/**
 * Relative Luminance (CIE Y) grayscale.
 *
 * Source: CIE 1931 color matching functions.
 *
 * Y = 0.2126*Rl + 0.7152*Gl + 0.0722*Bl
 * BT.709 weights applied to LINEAR (gamma-removed) RGB.
 * This is the physical luminance, not the gamma-encoded luma.
 */
public final class RelativeLuminance implements Grayscale {
    public static final RelativeLuminance INSTANCE = new RelativeLuminance();

    private static final double WR = 0.2126;
    private static final double WG = 0.7152;
    private static final double WB = 0.0722;

    private RelativeLuminance() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709RgbLinear.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double y = WR * raw[0] + WG * raw[1] + WB * raw[2];

        return new double[] {y, y, y};
    }

    @Override
    public String displayName() {
        return "Relative Luminance (CIE Y)";
    }
}