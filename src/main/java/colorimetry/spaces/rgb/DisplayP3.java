package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;

/**
 * Display P3 color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: DCI-P3 primaries adapted to D65 white point, as used by Apple
 *         Display P3 and CSS color-gamut: p3.
 *         Primaries: R(0.680, 0.320), G(0.265, 0.690), B(0.150, 0.060).
 *         White point: D65.
 *         Gamma: IEC 61966-2-1 (sRGB piecewise curve).
 *
 * Usage:
 *   ColorValue.of(DisplayP3.INSTANCE, linearValues);
 *   ColorValue.of(DisplayP3.INSTANCE.gamma(), gammaValues);
 */
public final class DisplayP3 extends DisplayRgbSpace {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final DisplayP3 INSTANCE = new DisplayP3();
    private static final DisplayP3 GAMMA = new DisplayP3(INSTANCE);

    private DisplayP3() {
        // Display P3 primaries (xy)
        super("Display P3", XyzD65.INSTANCE, new double[][] {{0.680, 0.320}, {0.265, 0.690}, {0.150, 0.060}});
    }

    private DisplayP3(DisplayP3 linear) {
        // Transfer function, sRGB piecewise curve (IEC 61966-2-1)
        super(linear, TransferCurve.SRGB);
    }

    @Override
    public DisplayP3 linear() {
        return INSTANCE;
    }

    @Override
    public DisplayP3 gamma() {
        return GAMMA;
    }
}
