package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Display P3 color space descriptor. Provides both the linear-light and
 * gamma-encoded variants as cached instances.
 *
 * Source: DCI-P3 primaries adapted to D65 white point, as used by Apple
 *         Display P3 and CSS color-gamut: p3.
 *         Primaries: R(0.680, 0.320), G(0.265, 0.690), B(0.150, 0.060).
 *         White point: D65.
 *         Gamma: IEC 61966-2-1 (sRGB piecewise curve).
 *
 * Usage:
 *   ColorValue.of(DisplayP3.INSTANCE, linearValues);
 *   ColorValue.of(DisplayP3.INSTANCE.gamma(), gammaValues);
 */
public final class DisplayP3 implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D65). */
    public static final DisplayP3 INSTANCE = new DisplayP3(true);
    private static final DisplayP3 GAMMA = new DisplayP3(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2289745641, 0.6917385218, 0.0792869141};
    private static final double MAX = 255.0, MIN = 0.0;

    private DisplayP3(boolean linear) {
        this.linear = linear;
    }

    @Override
    public DisplayP3 linear() {
        return INSTANCE;
    }

    @Override
    public DisplayP3 gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "Display P3";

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

    // ===== TRANSFER FUNCTION (sRGB, IEC 61966-2-1) =====

    /**
     * sRGB gamma decode. Piecewise: linear below 0.04045, power curve above.
     * Converts a [0,1] gamma-encoded value to linear light.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /**
     * sRGB gamma encode. Piecewise: linear below 0.0031308, power curve above.
     * Mirrors negative inputs so out-of-gamut values round-trip without NaN
     * from fractional exponents.
     *
     * @param v linear-light value
     * @return gamma-encoded value
     */
    private static double applyGamma(double v) {
        if (v < 0.0) {
            return -applyGamma(-v);
        }

        return v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1.0 / 2.4) - 0.055;
    }

    // ===== MATRIX (Display P3 primaries, D65) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the Display P3 primaries
     * matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.4865709486 * r + 0.2656676932 * g + 0.1982172852 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0000000000 * r + 0.0451133819 * g + 1.0439443689 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse Display P3
     * matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             2.4934969119 * xyz[0] - 0.9313836179 * xyz[1] - 0.4027107845 * xyz[2],
            -0.8294889696 * xyz[0] + 1.7626640603 * xyz[1] + 0.0236246858 * xyz[2],
             0.0358458302 * xyz[0] - 0.0761723893 * xyz[1] + 0.9568845240 * xyz[2]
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