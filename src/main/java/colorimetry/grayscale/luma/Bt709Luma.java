package colorimetry.grayscale.luma;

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
public final class Bt709Luma extends LumaGrayscale {
    public static final Bt709Luma INSTANCE = new Bt709Luma();

    private Bt709Luma() {
        super(Bt709.INSTANCE.gamma(), Bt709.INSTANCE.lumaCoefficients(), "BT.709 Luma");
    }
}
