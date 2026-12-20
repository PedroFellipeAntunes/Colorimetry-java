package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * BT.601 RGB color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: ITU-R BT.601-7 (2011), SMPTE C primaries (525-line variant).
 *         Primaries: R(0.630, 0.340), G(0.310, 0.595), B(0.155, 0.070).
 *         White point: D65.
 *         Gamma: IEC 61966-2-1 (sRGB piecewise curve).
 *
 * Usage:
 *   ColorValue.of(Bt601.INSTANCE, linearValues);
 *   ColorValue.of(Bt601.INSTANCE.gamma(), gammaValues);
 */
public final class Bt601 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final Bt601 INSTANCE = new Bt601(true);
    private static final Bt601 GAMMA = new Bt601(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};

    // Y-row of RGB-to-XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2124132, 0.7010437, 0.0865432};
    private static final double MAX = 255.0, MIN = 0.0;

    // Transfer function, sRGB piecewise curve (IEC 61966-2-1)
    private static final TransferCurve CURVE = TransferCurve.SRGB;

    private Bt601(boolean linear) {
        this.linear = linear;
    }

    @Override
    public Bt601 linear() {
        return INSTANCE;
    }

    @Override
    public Bt601 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "BT.601";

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
            // Linear [0,255] -> normalize to [0,1] -> XYZ D65 via matrix
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        // Gamma [0,255] -> remove sRGB curve -> linear [0,255]
        return CURVE.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            // XYZ D65 -> linear [0,1] -> scale to [0,255]
            double[] lin = xyzToLinear(parentRaw);

            return new double[] {
                lin[0] * MAX,
                lin[1] * MAX,
                lin[2] * MAX
            };
        }

        // Linear [0,255] -> apply sRGB curve -> gamma [0,255]
        return CURVE.encode(parentRaw, MAX);
    }

    // ===== MATRIX (BT.601 / SMPTE C primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using SMPTE C primaries.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.3935891 * r + 0.3652497 * g + 0.1916313 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0187423 * r + 0.1119313 * g + 0.9581563 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using inverse SMPTE C matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             3.5053960 * xyz[0] - 1.7394894 * xyz[1] - 0.5439640 * xyz[2],
            -1.0690722 * xyz[0] + 1.9778245 * xyz[1] + 0.0351722 * xyz[2],
             0.0563200 * xyz[0] - 0.1970226 * xyz[1] + 1.0502026 * xyz[2]
        };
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
        return LUMA.clone();
    }
}