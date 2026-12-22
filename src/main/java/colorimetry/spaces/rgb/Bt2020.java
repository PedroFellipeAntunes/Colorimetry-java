package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * BT.2020 RGB color space descriptor. Provides both the linear-light and
 * gamma-encoded (Rec. 2020) variants as cached instances.
 *
 * Source: ITU-R BT.2020-2 (2015), ultra-wide gamut for UHDTV.
 *         Primaries: R(0.708, 0.292), G(0.170, 0.797), B(0.131, 0.046).
 *         White point: D65.
 *         Gamma: BT.2020 OETF (10-bit precision constants).
 *
 * Usage:
 *   ColorValue.of(Bt2020.INSTANCE, linearValues);
 *   ColorValue.of(Bt2020.INSTANCE.gamma(), gammaValues);  // equivalent to Rec. 2020
 */
public final class Bt2020 extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt2020 INSTANCE = new Bt2020();
    private static final Bt2020 GAMMA = new Bt2020(INSTANCE);

    private Bt2020() {
        // BT.2020 primaries (xy)
        super("BT.2020 Linear", XyzD65.INSTANCE, DisplayRgb.linear(new double[][] {{0.708, 0.292}, {0.170, 0.797}, {0.131, 0.046}}, XyzD65.INSTANCE), DisplayRgb.LAYOUT);
    }

    private Bt2020(Bt2020 linear) {
        // Transfer function, BT.709 OETF (10-bit constants): V = 4.5 * L below 0.018, V = 1.099 * L^0.45 - 0.099 above
        super("BT.2020 Gamma", linear, DisplayRgb.encoded(TransferCurve.BT709_OETF), DisplayRgb.LAYOUT);
    }

    @Override
    public Bt2020 linear() {
        return INSTANCE;
    }

    @Override
    public Bt2020 gamma() {
        return GAMMA;
    }
}
