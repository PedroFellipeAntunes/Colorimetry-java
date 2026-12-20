package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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

    // Y-row of RGB-to-XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2126729, 0.7151522, 0.0721750};
    private static final double MAX = 255.0, MIN = 0.0;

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
            // Linear [0,255] -> normalize to [0,1] -> XYZ D65 via matrix
            return linearToXyz(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);
        }

        // Gamma [0,255] -> remove sRGB curve -> linear [0,255]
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

        // Linear [0,255] -> apply sRGB curve -> gamma [0,255]
        return new double[] {
            applyGamma(parentRaw[0] / MAX) * MAX,
            applyGamma(parentRaw[1] / MAX) * MAX,
            applyGamma(parentRaw[2] / MAX) * MAX
        };
    }

    // ===== TRANSFER FUNCTION (sRGB, IEC 61966-2-1) =====

    /**
     * sRGB gamma decode. Piecewise: linear below 0.04045,
     * power curve above. Converts a [0,1] gamma-encoded value to linear light.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /**
     * sRGB gamma encode. Piecewise: linear below 0.0031308,
     * power curve above. Mirrors negative inputs so out-of-gamut values
     * round-trip without NaN from fractional exponents.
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

    // ===== MATRIX (BT.709 primaries) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the BT.709 primaries matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.4124564 * r + 0.3575761 * g + 0.1804375 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0193339 * r + 0.1191920 * g + 0.9503041 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse BT.709 matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             3.2404542 * xyz[0] - 1.5371385 * xyz[1] - 0.4985314 * xyz[2],
            -0.9692660 * xyz[0] + 1.8760108 * xyz[1] + 0.0415560 * xyz[2],
             0.0556434 * xyz[0] - 0.2040259 * xyz[1] + 1.0572252 * xyz[2]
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