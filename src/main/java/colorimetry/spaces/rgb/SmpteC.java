package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * SMPTE C color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: SMPTE 170M:2004, "Composite Analog Video Signal -- NTSC for
 *         Studio Applications".
 *         Primaries: R(0.630, 0.340), G(0.310, 0.595), B(0.155, 0.070).
 *         White point: D65.
 *         Gamma: BT.709 piecewise transfer function.
 *
 * Usage:
 *   ColorValue.of(SmpteC.INSTANCE, linearValues);
 *   ColorValue.of(SmpteC.INSTANCE.gamma(), gammaValues);
 */
public final class SmpteC extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    // The linear conversion of the SMPTE C primaries, shared with BT.601 (525-line)
    static final RgbConversion LINEAR = DisplayRgb.linear(new double[][] {{0.630, 0.340}, {0.310, 0.595}, {0.155, 0.070}}, XyzD65.INSTANCE);

    public static final SmpteC INSTANCE = new SmpteC();
    private static final SmpteC GAMMA = new SmpteC(INSTANCE);

    private SmpteC() {
        super("SMPTE C Linear", XyzD65.INSTANCE, LINEAR, DisplayRgb.LAYOUT);
    }

    private SmpteC(SmpteC linear) {
        // Transfer function, BT.709 OETF: BT.2020-2 exact constants, alpha 1.09929682680944, beta 0.018053968510807
        super("SMPTE C Gamma", linear, DisplayRgb.encoded(TransferCurve.BT709_OETF), DisplayRgb.LAYOUT);
    }

    @Override
    public SmpteC linear() {
        return INSTANCE;
    }

    @Override
    public SmpteC gamma() {
        return GAMMA;
    }

    /**
     * Returns the luma weights published by SMPTE 170M-2004, section 6.1,
     * p. 4: Y = 0.587 G + 0.114 B + 0.299 R on the gamma-corrected signals,
     * stated there as precise values. They are not the Y row of the SMPTE C
     * primaries.
     *
     * @return {0.299, 0.587, 0.114}
     */
    @Override
    public double[] lumaCoefficients() {
        return new double[] {0.299, 0.587, 0.114};
    }
}
