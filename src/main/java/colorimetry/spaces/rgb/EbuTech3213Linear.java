package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Linear RGB color space with EBU Tech 3213 primaries (no gamma).
 *
 * Source: EBU Tech 3213-E:1975, "E.B.U. Standard for Chromaticity Tolerances
 *         for Studio Monitors".
 *         Primaries: R(0.640, 0.330), G(0.290, 0.600), B(0.150, 0.060).
 *         White point: D65.
 *
 * The PAL/SECAM display standard adopted by the European Broadcasting Union
 * in 1975. Very close to BT.709 (identical red and blue, green xG differs:
 * 0.290 vs 0.300).
 */
public final class EbuTech3213Linear implements RgbLike {
    public static final EbuTech3213Linear INSTANCE = new EbuTech3213Linear();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    // D65 white point at 50% linear intensity
    private static final double[] NEUTRAL_XYZ = {0.47524, 0.50000, 0.54442};
    // Y-row of RGB->XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2220043100, 0.7066547659, 0.0713409241};

    private EbuTech3213Linear() {}

    @Override
    public String displayName() {
        return "EBU Tech 3213 Linear";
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
        return XyzD65.INSTANCE;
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
            0.4305538133 * r + 0.3415498035 * g + 0.1783523102 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0201822100 * r + 0.1295533738 * g + 0.9393221670 * b
        };
    }

    static double[] xyzToLinear(double[] xyz) {
        return new double[]{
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