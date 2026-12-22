package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzDci;

/**
 * DCI-P3 color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector
 *         and Environment".
 *         Primaries: R(0.680, 0.320), G(0.265, 0.690), B(0.150, 0.060).
 *         White point: DCI (0.314, 0.351).
 *         Gamma: pure power 2.6 (theatrical projection).
 *
 * Not to be confused with Display P3 (same primaries, D65 white, sRGB gamma).
 *
 * Usage:
 *   ColorValue.of(DciP3.INSTANCE, linearValues);
 *   ColorValue.of(DciP3.INSTANCE.gamma(), gammaValues);
 */
public final class DciP3 extends DisplayRgbSpace {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ DCI). */
    public static final DciP3 INSTANCE = new DciP3();
    private static final DciP3 GAMMA = new DciP3(INSTANCE);

    private DciP3() {
        // DCI-P3 primaries (xy)
        super("DCI-P3", XyzDci.INSTANCE, new double[][] {{0.680, 0.320}, {0.265, 0.690}, {0.150, 0.060}});
    }

    private DciP3(DciP3 linear) {
        // Transfer function, DCI-P3: pure power, gamma 2.6
        super(linear, TransferCurve.power(1.0 / 2.6));
    }

    @Override
    public DciP3 linear() {
        return INSTANCE;
    }

    @Override
    public DciP3 gamma() {
        return GAMMA;
    }
}
