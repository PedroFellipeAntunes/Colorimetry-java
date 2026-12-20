package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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
    private static final double[] LUMA = {0.2094916779, 0.7215952542, 0.0689130679};
    private static final double MAX = 255.0, MIN = 0.0;

    private static final double POWER = 2.6;
    private static final double INV_POWER = 1.0 / POWER;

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
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        return new double[] {
            Math.pow(raw[0] / MAX, POWER) * MAX,
            Math.pow(raw[1] / MAX, POWER) * MAX,
            Math.pow(raw[2] / MAX, POWER) * MAX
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
            Math.pow(parentRaw[0] / MAX, INV_POWER) * MAX,
            Math.pow(parentRaw[1] / MAX, INV_POWER) * MAX,
            Math.pow(parentRaw[2] / MAX, INV_POWER) * MAX
        };
    }

    // ===== MATRIX (DCI-P3 primaries, DCI white) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ DCI using the DCI-P3 primaries
     * matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ DCI triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.4451698156 * r + 0.2771344092 * g + 0.1722826698 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0000000000 * r + 0.0470605601 * g + 0.9073553944 * b
        };
    }

    /**
     * Converts CIE XYZ DCI to linear [0,1] RGB using the inverse DCI-P3 matrix.
     *
     * @param xyz CIE XYZ DCI triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             2.7253940305 * xyz[0] - 1.0180030062 * xyz[1] - 0.4401631952 * xyz[2],
            -0.7951680258 * xyz[0] + 1.6897320548 * xyz[1] + 0.0226471906 * xyz[2],
             0.0412418914 * xyz[0] - 0.0876390192 * xyz[1] + 1.1009293786 * xyz[2]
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