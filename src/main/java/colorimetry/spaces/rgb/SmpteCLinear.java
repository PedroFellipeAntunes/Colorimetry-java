package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Linear RGB color space with SMPTE C primaries (no gamma).
 *
 * Source: SMPTE 170M:2004, "Composite Analog Video Signal -- NTSC for Studio Applications".
 *         SMPTE EG 27:2004, "Supplemental Information for SMPTE 170M".
 *         Primaries: R(0.630, 0.340), G(0.310, 0.595), B(0.155, 0.070).
 *         White point: D65.
 *
 * The practical SDTV color standard for NTSC regions (North America, Japan).
 * Replaced the NTSC 1953 primaries when TV manufacturers adopted brighter
 * but narrower-gamut phosphors.
 */
public final class SmpteCLinear implements RgbLike {
    public static final SmpteCLinear INSTANCE = new SmpteCLinear();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    // Y-row of RGB->XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2123763607, 0.7010598569, 0.0865637824};

    private SmpteCLinear() {}

    @Override
    public String displayName() {
        return "SMPTE C Linear";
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
            0.3935209037 * r + 0.3652580767 * g + 0.1916769467 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
            0.0187390907 * r + 0.1119339267 * g + 0.9583847334 * b
        };
    }

    static double[] xyzToLinear(double[] xyz) {
        return new double[]{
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