package colorimetry.grayscale.luma;

import colorimetry.spaces.rgb.Bt601;

/**
 * BT.601 Luma grayscale.
 *
 * Source: ITU-R BT.601, 1982.
 *
 * Y = 0.299*R + 0.587*G + 0.114*B
 * Applied to gamma-encoded BT.601 values (sRGB transfer function).
 * The classic SDTV/NTSC/PAL/JPEG luma formula.
 */
public final class Bt601Luma extends LumaGrayscale {
    public static final Bt601Luma INSTANCE = new Bt601Luma();

    private Bt601Luma() {
        super(Bt601.INSTANCE.gamma(), Bt601.INSTANCE.lumaCoefficients(), "BT.601 Luma");
    }
}
