package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD50;

/**
 * ProPhoto RGB (ROMM RGB) color space descriptor. Provides both the
 * linear-light and gamma-encoded variants as cached instances.
 *
 * Source: Kodak, "ROMM RGB Color Encoding Specification", 1999.
 *         Primaries: R(0.7347, 0.2653), G(0.1596, 0.8404), B(0.0366, 0.0001).
 *         White point: D50.
 *         Gamma: 1.8 with linear segment.
 *
 * Note: parent is XyzD50 (not XyzD65) because ProPhoto is defined under
 * D50 illuminant. Chromatic adaptation to D65 happens via Bradford in the
 * XyzD50 to Xyz to XyzD65 path.
 *
 * Usage:
 *   ColorValue.of(ProPhotoRgb.INSTANCE, linearValues);
 *   ColorValue.of(ProPhotoRgb.INSTANCE.gamma(), gammaValues);
 */
public final class ProPhotoRgb implements RgbLike {
    /** Linear-light variant. Lives in the conversion tree (parent is XYZ D50). */
    public static final ProPhotoRgb INSTANCE = new ProPhotoRgb(true);
    private static final ProPhotoRgb GAMMA = new ProPhotoRgb(false);

    private final boolean linear;

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2880711282, 0.7118432178, 0.0000856540};
    private static final double MAX = 255.0, MIN = 0.0;

    // Transfer function, ROMM RGB: V = 16 * L below 1/512, V = L^(1/1.8) above
    private static final TransferCurve CURVE = TransferCurve.piecewise(1.0, 1.0 / 1.8, 1.0 / 512.0, 16.0);

    private ProPhotoRgb(boolean linear) {
        this.linear = linear;
    }

    @Override
    public ProPhotoRgb linear() {
        return INSTANCE;
    }

    @Override
    public ProPhotoRgb gamma() {
        return GAMMA;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        String name = "ProPhoto RGB";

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
        return linear ? XyzD50.INSTANCE : INSTANCE;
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

    // ===== MATRIX (ProPhoto primaries, D50) =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D50 using the ProPhoto RGB (ROMM)
     * primaries matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D50 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.7977604896 * r + 0.1351917082 * g + 0.0313534211 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0000000000 * r + 0.0000000000 * g + 0.8251046026 * b
        };
    }

    /**
     * Converts CIE XYZ D50 to linear [0,1] RGB using the inverse ProPhoto RGB
     * (ROMM) matrix.
     *
     * @param xyz CIE XYZ D50 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
             1.3459433009 * xyz[0] - 0.2556075298 * xyz[1] - 0.0511118023 * xyz[2],
            -0.5445989113 * xyz[0] + 1.5081673429 * xyz[1] + 0.0205351076 * xyz[2],
             0.0000000000 * xyz[0] + 0.0000000000 * xyz[1] + 1.2118127757 * xyz[2]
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