package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzDci;

/**
 * Linear RGB color space with DCI-P3 primaries (no gamma).
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector and Environment".
 *         Digital Cinema System Specification v1.0, 2005 (Digital Cinema Initiatives).
 *         Primaries: R(0.680, 0.320), G(0.265, 0.690), B(0.150, 0.060).
 *         White point: DCI (0.314, 0.351).
 *
 * Not to be confused with Display P3 (same primaries, D65 white, sRGB gamma)
 * or P3-D60 (same primaries, ACES D60 white).
 */
public final class DciP3Linear implements RgbLike {
    public static final DciP3Linear INSTANCE = new DciP3Linear();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    // Y-row of RGB->XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2094916779, 0.7215952542, 0.0689130679};

    private DciP3Linear() {}

    @Override
    public String displayName() {
        return "DCI-P3 Linear";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return 255.0;
    }

    @Override
    public double componentDefault(int i) {
        return 0.0;
    }

    @Override
    public boolean isBounded() {
        return true;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzDci.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return linearToXyz(raw[0] / 255.0, raw[1] / 255.0, raw[2] / 255.0);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] linear = xyzToLinear(parentRaw);

        return new double[]{
            linear[0] * 255.0,
            linear[1] * 255.0,
            linear[2] * 255.0
        };
    }

    // ===== MATH =====

    static double[] linearToXyz(double r, double g, double b) {
        return new double[]{
            0.4451698156 * r + 0.2771344092 * g + 0.1722826698 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0000000000 * r + 0.0470605601 * g + 0.9073553944 * b
        };
    }

    static double[] xyzToLinear(double[] xyz) {
        return new double[]{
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
        return new double[]{raw[0] / 255.0, raw[1] / 255.0, raw[2] / 255.0};
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[]{
            normalized[0] * 255.0,
            normalized[1] * 255.0,
            normalized[2] * 255.0
        };
    }

    @Override
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}