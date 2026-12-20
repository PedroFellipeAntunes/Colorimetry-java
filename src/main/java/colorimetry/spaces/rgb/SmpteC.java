package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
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
public final class SmpteC implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final SmpteC INSTANCE = new SmpteC(true);
    private static final SmpteC GAMMA = new SmpteC(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 255.0, MIN = 0.0;

    // SMPTE C primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.630, 0.340}, {0.310, 0.595}, {0.155, 0.070}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzD65.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, BT.709 OETF: V = 4.5 * L below 0.018, V = 1.099 * L^0.45 - 0.099 above
    private static final TransferCurve CURVE = TransferCurve.BT709_OETF;

    private SmpteC(boolean linear) {
        this.linear = linear;
    }

    @Override
    public SmpteC linear() {
        return INSTANCE;
    }

    @Override
    public SmpteC gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "SMPTE C";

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
        return linear ? XyzD65.INSTANCE : INSTANCE;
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