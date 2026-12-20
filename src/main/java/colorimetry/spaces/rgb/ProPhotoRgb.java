package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD50;

/**
 * ProPhoto RGB (ROMM RGB) color space descriptor. Provides both the
 * linear-light and gamma-encoded variants as cached instances.
 *
 * Source: Kodak, "ROMM RGB Color Encoding Specification", 1999.
 *         Primaries: R(0.7347, 0.2653), G(0.1596, 0.8404), B(0.0366, 0.0001).
 *         White point: D50.
 *         Gamma: 1.8 with linear segment.
 *
 * Note: parent is XyzD50 (not XyzD65) because ProPhoto is defined under
 * D50 illuminant. Chromatic adaptation to D65 happens via Bradford in the
 * XyzD50 to Xyz to XyzD65 path.
 *
 * Usage:
 *   ColorValue.of(ProPhotoRgb.INSTANCE, linearValues);
 *   ColorValue.of(ProPhotoRgb.INSTANCE.gamma(), gammaValues);
 */
public final class ProPhotoRgb implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D50). */
    public static final ProPhotoRgb INSTANCE = new ProPhotoRgb(true);
    private static final ProPhotoRgb GAMMA = new ProPhotoRgb(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 255.0, MIN = 0.0;

    // ProPhoto primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.7347, 0.2653}, {0.1596, 0.8404}, {0.0366, 0.0001}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzD50.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, ROMM RGB: V = 16 * L below 1/512, V = L^(1/1.8) above
    private static final TransferCurve CURVE = TransferCurve.piecewise(1.0, 1.0 / 1.8, 1.0 / 512.0, 16.0);

    private ProPhotoRgb(boolean linear) {
        this.linear = linear;
    }

    @Override
    public ProPhotoRgb linear() {
        return INSTANCE;
    }

    @Override
    public ProPhotoRgb gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "ProPhoto RGB";

        return linear ? name + " Linear" : name + " Gamma";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public double componentMin(int i) {
        return MIN;
    }

    @Override
    public double componentMax(int i) {
        return MAX;
    }

    @Override
    public double componentDefault(int i) {
        return MIN;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return linear ? XyzD50.INSTANCE : INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        if (linear) {
            return ColorMath.multiply(RAW_TO_XYZ, raw);
        }

        return CURVE.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            return ColorMath.multiply(XYZ_TO_RAW, parentRaw);
        }

        return CURVE.encode(parentRaw, MAX);
    }

    // ===== MATRIX =====

    @Override
    public double[][] rgbToXyzMatrix() {
        return ColorMath.copy(TO_XYZ);
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double formatRaw(double value) {
        return Math.round(value);
    }

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {raw[0] / MAX, raw[1] / MAX, raw[2] / MAX};
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAX,
            normalized[1] * MAX,
            normalized[2] * MAX
        };
    }

    @Override
    public double[] lumaCoefficients() {
        return TO_XYZ[1].clone();
    }
}