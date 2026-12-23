package colorimetry.grayscale.perceptual;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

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

    // Published CIE Y weights of linear BT.709, rounded to 4 digits; Bt709.lumaCoefficients()
    // derives them from the primaries, with other bits, so they are kept literal
    private static final double[] LUMA = {0.2126, 0.7152, 0.0722};

    private RelativeLuminance() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE; // Linear
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return Grayscale.applyLuma(raw, LUMA);
    }

    @Override
    public String displayName() {
        return "Relative Luminance (CIE Y)";
    }
}
