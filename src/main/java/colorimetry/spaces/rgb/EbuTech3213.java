package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * EBU Tech 3213 color space descriptor. Provides both the linear-light
 * and gamma-encoded variants as cached instances.
 *
 * Source: EBU Tech 3213-E:1975, "E.B.U. Standard for Chromaticity
 *         Tolerances for Studio Monitors".
 *         Primaries: R(0.640, 0.330), G(0.290, 0.600), B(0.150, 0.060).
 *         White point: D65.
 *         Gamma: pure power 2.8 (PAL/SECAM CRT).
 *
 * Usage:
 *   ColorValue.of(EbuTech3213.INSTANCE, linearValues);
 *   ColorValue.of(EbuTech3213.INSTANCE.gamma(), gammaValues);
 */
public final class EbuTech3213 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final EbuTech3213 INSTANCE = new EbuTech3213(true);
    private static final EbuTech3213 GAMMA = new EbuTech3213(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2220043100, 0.7066547659, 0.0713409241};
    private static final double MAX = 255.0, MIN = 0.0;

    private static final double POWER = 2.8;
    private static final double INV_POWER = 1.0 / POWER;

    private EbuTech3213(boolean linear) {
        this.linear = linear;
    }

    @Override
    public EbuTech3213 linear() {
        return INSTANCE;
    }

    @Override
    public EbuTech3213 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "EBU Tech 3213";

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

    // ===== MATRIX (EBU Tech 3213 primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the EBU Tech 3213
     * primaries matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.4305538133 * r + 0.3415498035 * g + 0.1783523102 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0201822100 * r + 0.1295533738 * g + 0.9393221670 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse EBU Tech 3213
     * matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             3.0633610901 * xyz[0] - 1.3933901749 * xyz[1] - 0.4758237380 * xyz[2],
            -0.9692436363 * xyz[0] + 1.8759675015 * xyz[1] + 0.0415550574 * xyz[2],
             0.0678610476 * xyz[0] - 0.2287992696 * xyz[1] + 1.0690896180 * xyz[2]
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