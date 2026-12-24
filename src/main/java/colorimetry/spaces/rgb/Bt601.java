package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * BT.601 RGB color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: ITU-R BT.601-7 (2011), SMPTE C primaries (525-line variant).
 *         Primaries: R(0.630, 0.340), G(0.310, 0.595), B(0.155, 0.070).
 *         White point: D65.
 *         Gamma: the overall opto-electronic transfer characteristic of
 *         BT.601-7 item 2.6.4 (p. 6): E = 1.099 L^0.45 - 0.099 for
 *         L at or above 0.018, E = 4.500 L below, the curve of BT.709.
 *
 * BT.601 Linear and BT.601 Gamma (the 525-line variant) are the same
 * conversions as SMPTE C Linear and SMPTE C Gamma: same primaries, white
 * and curve.
 *
 * Usage:
 *   ColorValue.of(Bt601.INSTANCE, linearValues);
 *   ColorValue.of(Bt601.INSTANCE.gamma(), gammaValues);
 */
public final class Bt601 extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt601 INSTANCE = new Bt601();
    private static final Bt601 GAMMA = new Bt601(INSTANCE);

    private Bt601() {
        // BT.601 (525-line) primaries are the SMPTE C ones
        super("BT.601 Linear", XyzD65.INSTANCE, SmpteC.LINEAR, DisplayRgb.LAYOUT);
    }

    private Bt601(Bt601 linear) {
        // Transfer function, BT.601-7 item 2.6.4 (the BT.709 OETF)
        super("BT.601 Gamma", linear, DisplayRgb.encoded(TransferCurve.BT709_OETF), DisplayRgb.LAYOUT);
    }

    @Override
    public Bt601 linear() {
        return INSTANCE;
    }

    @Override
    public Bt601 gamma() {
        return GAMMA;
    }

    /**
     * Returns the luma weights published by ITU-R BT.601-7, section 2.5.1:
     * E_Y = 0.299 E_R + 0.587 E_G + 0.114 E_B. They are not the Y row of the
     * primaries' matrix.
     *
     * @return {0.299, 0.587, 0.114}
     */
    @Override
    public double[] lumaCoefficients() {
        return new double[] {0.299, 0.587, 0.114};
    }
}
