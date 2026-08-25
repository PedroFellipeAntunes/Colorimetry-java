package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt601RgbLinear;
import colorimetry.spaces.rgb.SRgb;

/**
 * BT.601 Luma grayscale.
 *
 * Source: ITU-R BT.601, 1982.
 *
 * Y = 0.299*R + 0.587*G + 0.114*B
 * Applied to gamma-encoded sRGB values.
 * The classic SDTV/NTSC/PAL/JPEG luma formula.
 */
public final class Bt601Luma implements Grayscale {
    public static final Bt601Luma INSTANCE = new Bt601Luma();

    private static final ColorSpace NATIVE = SRgb.of(Bt601RgbLinear.INSTANCE);
    private static final double[] LUMA = Bt601RgbLinear.INSTANCE.lumaCoefficients();

    private Bt601Luma() {}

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
        return "BT.601 Luma";
    }
}