package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * Adobe RGB (1998) color space descriptor. Provides both the linear-light
 * and gamma-encoded variants as cached instances.
 *
 * Source: Adobe Systems, "Adobe RGB (1998) Color Image Encoding", 2005.
 *         Primaries: R(0.64, 0.33), G(0.21, 0.71), B(0.15, 0.06).
 *         White point: D65.
 *         Gamma: pure power 563/256 (approx 2.19921875).
 *
 * Usage:
 *   ColorValue.of(AdobeRgb.INSTANCE, linearValues);
 *   ColorValue.of(AdobeRgb.INSTANCE.gamma(), gammaValues);
 */
public final class AdobeRgb extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final AdobeRgb INSTANCE = new AdobeRgb();
    private static final AdobeRgb GAMMA = new AdobeRgb(INSTANCE);

    private AdobeRgb() {
        // Adobe RGB primaries (xy)
        super("Adobe RGB (1998) Linear", XyzD65.INSTANCE, DisplayRgb.linear(new double[][] {{0.64, 0.33}, {0.21, 0.71}, {0.15, 0.06}}, XyzD65.INSTANCE), DisplayRgb.LAYOUT);
    }

    private AdobeRgb(AdobeRgb linear) {
        // Transfer function, Adobe RGB (1998): pure power, gamma 563/256 (about 2.2)
        super("Adobe RGB (1998) Gamma", linear, DisplayRgb.encoded(TransferCurve.power(256.0 / 563.0)), DisplayRgb.LAYOUT);
    }

    @Override
    public AdobeRgb linear() {
        return INSTANCE;
    }

    @Override
    public AdobeRgb gamma() {
        return GAMMA;
    }
}
