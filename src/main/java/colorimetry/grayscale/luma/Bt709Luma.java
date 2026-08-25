package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709RgbLinear;
import colorimetry.spaces.rgb.SRgb;

/**
 * BT.709 Luma grayscale.
 *
 * Source: ITU-R BT.709, 1990.
 *
 * Y = 0.2126*R + 0.7152*G + 0.0722*B
 * Applied to gamma-encoded sRGB values.
 * The modern HDTV luma formula.
 */
public final class Bt709Luma implements Grayscale {
    public static final Bt709Luma INSTANCE = new Bt709Luma();

    private static final ColorSpace NATIVE = SRgb.of(Bt709RgbLinear.INSTANCE);
    private static final double[] LUMA = Bt709RgbLinear.INSTANCE.lumaCoefficients();

    private Bt709Luma() {}

    @Override
    public ColorSpace nativeSpace() {
        return NATIVE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return Grayscale.applyLuma(raw, LUMA);
    }

    @Override
    public String displayName() {
        return "BT.709 Luma";
    }
}