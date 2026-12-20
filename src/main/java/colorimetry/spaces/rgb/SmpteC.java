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
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        return CURVE.decode(raw, MAX);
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

        return CURVE.encode(parentRaw, MAX);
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