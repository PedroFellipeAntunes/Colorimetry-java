package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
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
public final class DciP3 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ DCI). */
    public static final DciP3 INSTANCE = new DciP3(true);
    private static final DciP3 GAMMA = new DciP3(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 255.0, MIN = 0.0;

    // DCI-P3 primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.680, 0.320}, {0.265, 0.690}, {0.150, 0.060}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzDci.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, DCI-P3: pure power, gamma 2.6
    private static final TransferCurve CURVE = TransferCurve.power(1.0 / 2.6);

    private DciP3(boolean linear) {
        this.linear = linear;
    }

    @Override
    public DciP3 linear() {
        return INSTANCE;
    }

    @Override
    public DciP3 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "DCI-P3";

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
        return linear ? XyzDci.INSTANCE : INSTANCE;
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