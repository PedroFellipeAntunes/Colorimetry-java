package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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
    private static final double[] LUMA = {0.2973769, 0.6273491, 0.0752741};
    private static final double MAX = 255.0, MIN = 0.0;

    // Pure power gamma: 563/256
    private static final double POWER = 563.0 / 256.0;
    private static final double INV_POWER = 256.0 / 563.0;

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

    // ===== TRANSFER FUNCTION (pure power 563/256) =====

    /**
     * Adobe RGB gamma decode. Pure power curve with exponent 563/256. Converts
     * a [0,1] gamma-encoded value to linear light. Mirrors negative inputs so
     * out-of-gamut values round-trip without NaN from fractional exponents.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        if (v < 0.0) {
            return -Math.pow(-v, POWER);
        }

        return Math.pow(v, POWER);
    }

    /**
     * Adobe RGB gamma encode. Pure power curve with exponent 256/563. Mirrors
     * negative inputs so out-of-gamut values round-trip without NaN from
     * fractional exponents.
     *
     * @param v linear-light value
     * @return gamma-encoded value
     */
    private static double applyGamma(double v) {
        if (v < 0.0) {
            return -Math.pow(-v, INV_POWER);
        }

        return Math.pow(v, INV_POWER);
    }

    // ===== MATRIX (Adobe RGB primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the Adobe RGB (1998)
     * primaries matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.5767309 * r + 0.1855540 * g + 0.1881852 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0270343 * r + 0.0706872 * g + 0.9911085 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse Adobe RGB
     * (1998) matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             2.0415879 * xyz[0] - 0.5650070 * xyz[1] - 0.3447314 * xyz[2],
            -0.9692660 * xyz[0] + 1.8760108 * xyz[1] + 0.0415560 * xyz[2],
             0.0134474 * xyz[0] - 0.1183897 * xyz[1] + 1.0154096 * xyz[2]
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