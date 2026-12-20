package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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
    private static final double[] LUMA = {0.2123763607, 0.7010598569, 0.0865637824};
    private static final double MAX = 255.0, MIN = 0.0;

    // BT.709 transfer function constants
    private static final double ALPHA = 1.099;
    private static final double BETA = 0.018;
    private static final double GAMMA_EXP = 0.45;
    private static final double INV_GAMMA_EXP = 1.0 / GAMMA_EXP;
    private static final double LINEAR_SCALE = 4.5;
    private static final double LINEAR_CUTOFF = 0.081;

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
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        return new double[] {
            removeGamma(raw[0] / MAX) * MAX,
            removeGamma(raw[1] / MAX) * MAX,
            removeGamma(raw[2] / MAX) * MAX
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            double[] lin = xyzToLinear(parentRaw);

            return new double[] {
                lin[0] * MAX,
                lin[1] * MAX,
                lin[2] * MAX
            };
        }

        return new double[] {
            applyGamma(parentRaw[0] / MAX) * MAX,
            applyGamma(parentRaw[1] / MAX) * MAX,
            applyGamma(parentRaw[2] / MAX) * MAX
        };
    }

    // ===== TRANSFER FUNCTION (BT.709 piecewise) =====

    /**
     * BT.709 OETF gamma decode. Piecewise: linear below 0.081, power curve
     * above. Converts a [0,1] gamma-encoded value to linear light.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        if (v < LINEAR_CUTOFF) {
            return v / LINEAR_SCALE;
        }

        return Math.pow((v + (ALPHA - 1.0)) / ALPHA, INV_GAMMA_EXP);
    }

    /**
     * BT.709 OETF gamma encode. Piecewise: linear below 0.018, power curve
     * above.
     *
     * @param v linear-light value
     * @return gamma-encoded value
     */
    private static double applyGamma(double v) {
        if (v < BETA) {
            return LINEAR_SCALE * v;
        }

        return ALPHA * Math.pow(v, GAMMA_EXP) - (ALPHA - 1.0);
    }

    // ===== MATRIX (SMPTE C primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the SMPTE C primaries
     * matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.3935209037 * r + 0.3652580767 * g + 0.1916769467 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0187390907 * r + 0.1119339267 * g + 0.9583847334 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse SMPTE C
     * matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             3.5060032827 * xyz[0] - 1.7397907263 * xyz[1] - 0.5440582684 * xyz[2],
            -1.0690475599 * xyz[0] + 1.9777788827 * xyz[1] + 0.0351714193 * xyz[2],
             0.0563065917 * xyz[0] - 0.1969756548 * xyz[1] + 1.0499523282 * xyz[2]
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