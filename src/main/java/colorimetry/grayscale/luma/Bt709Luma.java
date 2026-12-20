package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * BT.709 Luma grayscale.
 *
 * Source: ITU-R BT.709, 1990.
 *
 * Y = 0.2126*R + 0.7152*G + 0.0722*B
 * Applied to gamma-encoded BT.709 values (sRGB transfer function).
 * The modern HDTV luma formula.
 */
public final class Bt709Luma implements Grayscale {
    public static final Bt709Luma INSTANCE = new Bt709Luma();

    private static final ColorSpace NATIVE = Bt709.INSTANCE.gamma();
    private static final double[] LUMA = Bt709.INSTANCE.lumaCoefficients();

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