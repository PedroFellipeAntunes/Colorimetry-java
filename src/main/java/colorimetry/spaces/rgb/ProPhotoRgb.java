package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD50;
import colorimetry.types.RgbLike;

/**
 * ProPhoto RGB (ROMM RGB) color space descriptor. Provides both the
 * linear-light and gamma-encoded variants as cached instances.
 *
 * Source: Kodak, "ROMM RGB Color Encoding Specification", 1999; values as
 *         printed in ICC's ROMM RGB characterization data sheet, p. 1.
 *         Primaries: R(0.7347, 0.2653), G(0.1596, 0.8404), B(0.0366, 0.0001).
 *         White point: D50.
 *         Gamma: 1.8 with a linear segment, 16 x below the threshold 1/512.
 *         The data sheet prints the threshold as 0.001953, which is
 *         1/512 = 0.001953125 rounded; the library uses 1/512.
 *
 * Note: parent is XyzD50 (not XyzD65) because ProPhoto is defined under
 * D50 illuminant. Chromatic adaptation to D65 happens via Bradford in the
 * XyzD50 to XyzE to XyzD65 path.
 *
 * Usage:
 *   ColorValue.of(ProPhotoRgb.INSTANCE, linearValues);
 *   ColorValue.of(ProPhotoRgb.INSTANCE.gamma(), gammaValues);
 */
public final class ProPhotoRgb extends RgbConversionSpace implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D50). */
    public static final ProPhotoRgb INSTANCE = new ProPhotoRgb();
    private static final ProPhotoRgb GAMMA = new ProPhotoRgb(INSTANCE);

    private ProPhotoRgb() {
        // ProPhoto primaries (xy)
        super("ROMM RGB Linear", XyzD50.INSTANCE, DisplayRgb.linear(new double[][] {{0.7347, 0.2653}, {0.1596, 0.8404}, {0.0366, 0.0001}}, XyzD50.INSTANCE), DisplayRgb.LAYOUT);
    }

    private ProPhotoRgb(ProPhotoRgb linear) {
        // Transfer function, ROMM RGB: V = 16 * L below 1/512, V = L^(1/1.8) above
        super("ROMM RGB Gamma", linear, DisplayRgb.encoded(TransferCurve.piecewise(1.0, 1.0 / 1.8, 1.0 / 512.0, 16.0)), DisplayRgb.LAYOUT);
    }

    @Override
    public ProPhotoRgb linear() {
        return INSTANCE;
    }

    @Override
    public ProPhotoRgb gamma() {
        return GAMMA;
    }
}
