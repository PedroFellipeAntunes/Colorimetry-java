package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * EBU Tech 3213 color space descriptor. Provides both the linear-light
 * and gamma-encoded variants as cached instances.
 *
 * Source: EBU Tech 3213-E:1975, "E.B.U. Standard for Chromaticity
 *         Tolerances for Studio Monitors".
 *         Primaries: R(0.640, 0.330), G(0.290, 0.600), B(0.150, 0.060).
 *         White point: D65. The document prints x = 0.313, y = 0.329 (p. 5),
 *         D65 rounded to 3 decimals; the library uses D65 0.3127, 0.3290.
 *         Gamma: pure power 2.8, the assumed gamma of the display for the
 *         625-line systems in ITU-R BT.470-6 (11/1998), Table 1 item 5,
 *         p. 2, and Table 2 item 2.3, p. 9; EBU Tech 3213 defines only the
 *         primaries and the white.
 *
 * Usage:
 *   ColorValue.of(EbuTech3213.INSTANCE, linearValues);
 *   ColorValue.of(EbuTech3213.INSTANCE.gamma(), gammaValues);
 */
public final class EbuTech3213 extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final EbuTech3213 INSTANCE = new EbuTech3213();
    private static final EbuTech3213 GAMMA = new EbuTech3213(INSTANCE);

    private EbuTech3213() {
        // EBU Tech 3213 primaries (xy)
        super("EBU Tech. 3213 Linear", XyzD65.INSTANCE, DisplayRgb.linear(new double[][] {{0.640, 0.330}, {0.290, 0.600}, {0.150, 0.060}}, XyzD65.INSTANCE), DisplayRgb.LAYOUT);
    }

    private EbuTech3213(EbuTech3213 linear) {
        // Transfer function, EBU Tech 3213: pure power, gamma 2.8
        super("EBU Tech. 3213 Gamma", linear, DisplayRgb.encoded(TransferCurve.power(1.0 / 2.8)), DisplayRgb.LAYOUT);
    }

    @Override
    public EbuTech3213 linear() {
        return INSTANCE;
    }

    @Override
    public EbuTech3213 gamma() {
        return GAMMA;
    }
}
