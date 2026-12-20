package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;

/**
 * SMPTE 240M color space descriptor.
 *
 * Source: ANSI/SMPTE 240M-1995, "Signal Parameters -- 1125-Line
 *         High-Definition Production Systems".
 *
 * An interim HDTV standard used from 1988 to 1998, superseded by BT.709.
 * Uses the same primaries as SMPTE C with a distinct transfer function
 * and luma coefficients. Parent is the linear variant of SMPTE C.
 *
 * Transfer function:
 *   Encode: V = 4 * L                            for L below 0.0228
 *           V = 1.1115 * L^0.45 - 0.1115         for L at or above 0.0228
 *   Decode: L = V / 4                            for V below 0.0913
 *           L = ((V + 0.1115) / 1.1115)^(1/0.45) for V at or above 0.0913
 */
public final class Smpte240m implements ColorSpace {
    public static final Smpte240m INSTANCE = new Smpte240m();

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2122, 0.7013, 0.0865};
    private static final double MAX = 255.0, MIN = 0.0;

    private static final double ALPHA = 1.1115;
    private static final double BETA = 0.0228;
    private static final double GAMMA = 0.45;
    private static final double INV_GAMMA = 1.0 / GAMMA;
    private static final double LINEAR_SCALE = 4.0;
    private static final double LINEAR_CUTOFF = 0.0913;

    private Smpte240m() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "SMPTE 240M";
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

    // ===== TRANSFER FUNCTION =====

    /**
     * SMPTE 240M gamma decode. Piecewise: linear below 0.0913, power curve
     * above. Converts a [0,1] gamma-encoded value to linear light.
     *
     * @param v gamma-encoded value in [0, 1]
     * @return linear-light value
     */
    private static double removeGamma(double v) {
        if (v < LINEAR_CUTOFF) {
            return v / LINEAR_SCALE;
        }

        return Math.pow((v + (ALPHA - 1.0)) / ALPHA, INV_GAMMA);
    }

    /**
     * SMPTE 240M gamma encode. Piecewise: linear below 0.0228, power curve
     * above.
     *
     * @param l linear-light value
     * @return gamma-encoded value
     */
    private static double applyGamma(double l) {
        if (l < BETA) {
            return LINEAR_SCALE * l;
        }

        return ALPHA * Math.pow(l, GAMMA) - (ALPHA - 1.0);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return SmpteC.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return new double[] {
            removeGamma(raw[0] / MAX) * MAX,
            removeGamma(raw[1] / MAX) * MAX,
            removeGamma(raw[2] / MAX) * MAX
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return new double[] {
            applyGamma(parentRaw[0] / MAX) * MAX,
            applyGamma(parentRaw[1] / MAX) * MAX,
            applyGamma(parentRaw[2] / MAX) * MAX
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

    /**
     * Returns the luma coefficients for SMPTE 240M.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}