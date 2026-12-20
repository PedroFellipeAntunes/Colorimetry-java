package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * BT.709 RGB color space descriptor. Provides both the linear-light and
 * gamma-encoded (sRGB) variants as cached instances.
 *
 * Source: ITU-R BT.709-6 (2015), same primaries as IEC 61966-2-1 sRGB.
 *         Primaries: R(0.64, 0.33), G(0.30, 0.60), B(0.15, 0.06).
 *         White point: D65.
 *         Gamma: IEC 61966-2-1 (sRGB piecewise curve).
 *
 * Usage:
 *   ColorValue.of(Bt709.INSTANCE, linearValues);
 *   ColorValue.of(Bt709.INSTANCE.gamma(), gammaValues);  // equivalent to sRGB
 */
public final class Bt709 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt709 INSTANCE = new Bt709(true);
    private static final Bt709 GAMMA = new Bt709(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};

    private static final double MAX = 255.0, MIN = 0.0;

    // BT.709 primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.64, 0.33}, {0.30, 0.60}, {0.15, 0.06}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzD65.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, sRGB piecewise curve (IEC 61966-2-1)
    private static final TransferCurve CURVE = TransferCurve.SRGB;

    private Bt709(boolean linear) {
        this.linear = linear;
    }

    @Override
    public Bt709 linear() {
        return INSTANCE;
    }

    @Override
    public Bt709 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "BT.709";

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

        // Gamma [0,255] -> remove sRGB curve -> linear [0,255]
        return CURVE.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            // XYZ D65 -> linear [0,255] via the inverse matrix with the 255 scale folded in
            return ColorMath.multiply(XYZ_TO_RAW, parentRaw);
        }

        // Linear [0,255] -> apply sRGB curve -> gamma [0,255]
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