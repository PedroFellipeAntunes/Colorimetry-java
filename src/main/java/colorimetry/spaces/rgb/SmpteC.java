package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;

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
public final class SmpteC extends DisplayRgbSpace {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final SmpteC INSTANCE = new SmpteC();
    private static final SmpteC GAMMA = new SmpteC(INSTANCE);

    private SmpteC() {
        // SMPTE C primaries (xy)
        super("SMPTE C", XyzD65.INSTANCE, new double[][] {{0.630, 0.340}, {0.310, 0.595}, {0.155, 0.070}});
    }

    private SmpteC(SmpteC linear) {
        // Transfer function, BT.709 OETF: V = 4.5 * L below 0.018, V = 1.099 * L^0.45 - 0.099 above
        super(linear, TransferCurve.BT709_OETF);
    }

    @Override
    public SmpteC linear() {
        return INSTANCE;
    }

    @Override
    public SmpteC gamma() {
        return GAMMA;
    }
}
