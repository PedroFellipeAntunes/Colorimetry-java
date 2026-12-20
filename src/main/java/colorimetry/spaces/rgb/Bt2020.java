package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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

    // Y-row of RGB-to-XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2627002, 0.6779981, 0.0593017};
    private static final double MAX = 255.0, MIN = 0.0;

    // BT.2020 transfer function constants (10-bit precision)
    private static final double ALPHA = 1.099;
    private static final double BETA = 0.018;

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
            // Linear [0,255] -> normalize to [0,1] -> XYZ D65 via matrix
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        // Gamma [0,255] -> remove BT.2020 curve -> linear [0,255]
        return new double[] {
            removeGamma(raw[0] / MAX) * MAX,
            removeGamma(raw[1] / MAX) * MAX,
            removeGamma(raw[2] / MAX) * MAX
        };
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

        // Linear [0,255] -> apply BT.2020 curve -> gamma [0,255]
        return new double[] {
            applyGamma(parentRaw[0] / MAX) * MAX,
            applyGamma(parentRaw[1] / MAX) * MAX,
            applyGamma(parentRaw[2] / MAX) * MAX
        };
    }

    // ===== TRANSFER FUNCTION (BT.2020 OETF) =====

    /**
     * BT.2020 OETF inverse (gamma decode). Piecewise: linear below
     * 4.5 * beta, power curve above. Mirrors negative inputs so
     * out-of-gamut values round-trip without NaN.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        if (v < 0.0) {
            return -removeGamma(-v);
        }

        return v < BETA * 4.5
            ? v / 4.5
            : Math.pow((v + (ALPHA - 1.0)) / ALPHA, 1.0 / 0.45);
    }

    /**
     * BT.2020 OETF (gamma encode). Piecewise: linear below beta,
     * power curve above. Mirrors negative inputs so out-of-gamut values
     * round-trip without NaN.
     *
     * @param v linear-light value
     * @return gamma-encoded value
     */
    private static double applyGamma(double v) {
        if (v < 0.0) {
            return -applyGamma(-v);
        }

        return v < BETA
            ? 4.5 * v
            : ALPHA * Math.pow(v, 0.45) - (ALPHA - 1.0);
    }

    // ===== MATRIX (BT.2020 primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using BT.2020 primaries.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.6369580 * r + 0.1446169 * g + 0.1688810 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0000000 * r + 0.0280727 * g + 1.0609851 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using inverse BT.2020 matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             1.7166512 * xyz[0] - 0.3556708 * xyz[1] - 0.2533663 * xyz[2],
            -0.6666844 * xyz[0] + 1.6164812 * xyz[1] + 0.0157685 * xyz[2],
             0.0176399 * xyz[0] - 0.0427706 * xyz[1] + 0.9421031 * xyz[2]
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