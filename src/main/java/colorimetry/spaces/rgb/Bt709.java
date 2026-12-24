package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * BT.709 RGB color space descriptor. Provides both the linear-light and
 * gamma-encoded (sRGB) variants as cached instances.
 *
 * Source: ITU-R BT.709-6 (2015), same primaries as IEC 61966-2-1 sRGB.
 *         Primaries: R(0.64, 0.33), G(0.30, 0.60), B(0.15, 0.06).
 *         White point: D65.
 *         Gamma: IEC 61966-2-1 (sRGB piecewise curve).
 *
 * Usage:
 *   ColorValue.of(Bt709.INSTANCE, linearValues);
 *   ColorValue.of(Bt709.INSTANCE.gamma(), gammaValues);  // equivalent to sRGB
 */
public final class Bt709 extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt709 INSTANCE = new Bt709();
    private static final Bt709 GAMMA = new Bt709(INSTANCE);

    private Bt709() {
        // BT.709 primaries (xy)
        super("BT.709 Linear", XyzD65.INSTANCE, DisplayRgb.linear(new double[][] {{0.64, 0.33}, {0.30, 0.60}, {0.15, 0.06}}, XyzD65.INSTANCE), DisplayRgb.LAYOUT);
    }

    private Bt709(Bt709 linear) {
        // Transfer function, sRGB piecewise curve (IEC 61966-2-1)
        super("BT.709 Gamma", linear, DisplayRgb.encoded(TransferCurve.SRGB), DisplayRgb.LAYOUT);
    }

    @Override
    public Bt709 linear() {
        return INSTANCE;
    }

    @Override
    public Bt709 gamma() {
        return GAMMA;
    }

    /**
     * Returns the luma weights published by ITU-R BT.709-6, item 3.2:
     * E_Y = 0.2126 E_R + 0.7152 E_G + 0.0722 E_B, the Y row of the
     * primaries rounded to 4 decimals.
     *
     * @return {0.2126, 0.7152, 0.0722}
     */
    @Override
    public double[] lumaCoefficients() {
        return new double[] {0.2126, 0.7152, 0.0722};
    }
}
