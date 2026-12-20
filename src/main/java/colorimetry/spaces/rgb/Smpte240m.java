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
    // Luma constants defined by SMPTE 240M
    private static final double[] LUMA = {0.212, 0.701, 0.087};
    private static final double MAX = 255.0, MIN = 0.0;

    // Transfer function, SMPTE 240M: V = 4 * L below 0.0228, V = 1.1115 * L^0.45 - 0.1115 above
    private static final TransferCurve CURVE = TransferCurve.piecewise(1.1115, 0.45, 0.0228, 4.0);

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

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return SmpteC.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return CURVE.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return CURVE.encode(parentRaw, MAX);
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
     * Returns the luma coefficients defined by SMPTE 240M.
     *
     * @return {0.212, 0.701, 0.087}
     */
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}