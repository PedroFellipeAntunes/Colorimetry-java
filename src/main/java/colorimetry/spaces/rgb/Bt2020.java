package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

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
public final class Bt2020 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt2020 INSTANCE = new Bt2020(true);
    private static final Bt2020 GAMMA = new Bt2020(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};

    private static final double MAX = 255.0, MIN = 0.0;

    // BT.2020 primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.708, 0.292}, {0.170, 0.797}, {0.131, 0.046}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzD65.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, BT.709 OETF (10-bit constants): V = 4.5 * L below 0.018, V = 1.099 * L^0.45 - 0.099 above
    private static final TransferCurve CURVE = TransferCurve.BT709_OETF;

    private Bt2020(boolean linear) {
        this.linear = linear;
    }

    @Override
    public Bt2020 linear() {
        return INSTANCE;
    }

    @Override
    public Bt2020 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "BT.2020";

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
            // Linear [0,255] -> XYZ D65 via the matrix with the 1/255 scale folded in
            return ColorMath.multiply(RAW_TO_XYZ, raw);
        }

        // Gamma [0,255] -> remove BT.2020 curve -> linear [0,255]
        return CURVE.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            // XYZ D65 -> linear [0,255] via the inverse matrix with the 255 scale folded in
            return ColorMath.multiply(XYZ_TO_RAW, parentRaw);
        }

        // Linear [0,255] -> apply BT.2020 curve -> gamma [0,255]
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