package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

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
public final class AdobeRgb implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final AdobeRgb INSTANCE = new AdobeRgb(true);
    private static final AdobeRgb GAMMA = new AdobeRgb(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 255.0, MIN = 0.0;

    // Adobe RGB primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.64, 0.33}, {0.21, 0.71}, {0.15, 0.06}};
    private static final double[][] TO_XYZ = ColorMath.rgbToXyz(PRIMARIES, XyzD65.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    // Same matrices with the [0, MAX] channel scale folded in, for the conversion path
    private static final double[][] RAW_TO_XYZ = ColorMath.scale(TO_XYZ, 1.0 / MAX);
    private static final double[][] XYZ_TO_RAW = ColorMath.scale(FROM_XYZ, MAX);

    // Transfer function, Adobe RGB (1998): pure power, gamma 563/256 (about 2.2)
    private static final TransferCurve CURVE = TransferCurve.power(256.0 / 563.0);

    private AdobeRgb(boolean linear) {
        this.linear = linear;
    }

    @Override
    public AdobeRgb linear() {
        return INSTANCE;
    }

    @Override
    public AdobeRgb gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "Adobe RGB";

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