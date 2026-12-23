package colorimetry.grayscale.luma;

import colorimetry.spaces.rgb.Smpte240m;

/**
 * SMPTE 240M Luma grayscale.
 *
 * Source: SMPTE 240M, 1988. Withdrawn 2014.
 *
 * Y = 0.212*R + 0.701*G + 0.087*B
 * Applied to gamma-encoded SMPTE 240M values (SMPTE C primaries with the
 * SMPTE 240M transfer function).
 * Early American HDTV standard, predecessor to BT.709.
 */
public final class Smpte240mLuma extends LumaGrayscale {
    public static final Smpte240mLuma INSTANCE = new Smpte240mLuma();

    private Smpte240mLuma() {
        super(Smpte240m.INSTANCE, Smpte240m.INSTANCE.lumaCoefficients(), "SMPTE 240M Luma");
    }
}
