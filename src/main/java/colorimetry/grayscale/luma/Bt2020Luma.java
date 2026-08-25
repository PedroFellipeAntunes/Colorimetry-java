package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt2020RgbLinear;
import colorimetry.spaces.rgb.SRgb;

/**
 * BT.2020 Luma grayscale.
 *
 * Source: ITU-R BT.2020, 2012.
 *
 * Y = 0.2627*R + 0.6780*G + 0.0593*B
 * Applied to gamma-encoded sRGB values.
 * UHDTV 4K/8K luma formula. BT.2100 (HDR) uses the same weights.
 */
public final class Bt2020Luma implements Grayscale {
    public static final Bt2020Luma INSTANCE = new Bt2020Luma();

    private static final ColorSpace NATIVE = SRgb.of(Bt2020RgbLinear.INSTANCE);
    private static final double[] LUMA = Bt2020RgbLinear.INSTANCE.lumaCoefficients();

    private Bt2020Luma() {}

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
        return "BT.2020 Luma";
    }
}