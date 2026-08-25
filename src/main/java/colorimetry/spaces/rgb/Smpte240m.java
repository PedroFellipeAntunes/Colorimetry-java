package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;

/**
 * SMPTE 240M color space descriptor.
 *
 * Source: ANSI/SMPTE 240M-1995, "Signal Parameters -- 1125-Line
 *         High-Definition Production Systems".
 *
 * An interim HDTV standard used from 1988 to 1998, superseded by BT.709.
 * Uses the same primaries as SMPTE C (SMPTE 170M) with a distinct
 * transfer function and luma coefficients.
 *
 * Transfer function:
 *   Encode (linear to display):
 *     V = 4 * L                              for L below 0.0228
 *     V = 1.1115 * L^0.45 - 0.1115           for L at or above 0.0228
 *   Decode (display to linear):
 *     L = V / 4                              for V below 0.0913
 *     L = ((V + 0.1115) / 1.1115)^(1/0.45)   for V at or above 0.0913
 */
public final class Smpte240m implements RgbLike {
    public static final Smpte240m INSTANCE = new Smpte240m();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2122, 0.7013, 0.0865};

    private static final double ALPHA = 1.1115;
    private static final double BETA = 0.0228;
    private static final double GAMMA = 0.45;
    private static final double INV_GAMMA = 1.0 / GAMMA;
    private static final double LINEAR_SCALE = 4.0;
    private static final double LINEAR_CUTOFF = 0.0913;

    private Smpte240m() {}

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

    // ===== TRANSFER FUNCTION =====

    private static double gammaToLinear(double v) {
        if (v < LINEAR_CUTOFF) {
            return v / LINEAR_SCALE;
        }
        
        return Math.pow((v + (ALPHA - 1.0)) / ALPHA, INV_GAMMA);
    }

    private static double linearToGamma(double l) {
        if (l < BETA) {
            return LINEAR_SCALE * l;
        }
        
        return ALPHA * Math.pow(l, GAMMA) - (ALPHA - 1.0);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return SmpteCLinear.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        // Decode: gamma [0,255] -> linear [0,255]
        return new double[] {
            gammaToLinear(raw[0] / 255.0) * 255.0,
            gammaToLinear(raw[1] / 255.0) * 255.0,
            gammaToLinear(raw[2] / 255.0) * 255.0
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Encode: linear [0,255] -> gamma [0,255]
        return new double[] {
            linearToGamma(parentRaw[0] / 255.0) * 255.0,
            linearToGamma(parentRaw[1] / 255.0) * 255.0,
            linearToGamma(parentRaw[2] / 255.0) * 255.0
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double formatRaw(double value) {
        return Math.round(value);
    }

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {raw[0] / 255.0, raw[1] / 255.0, raw[2] / 255.0};
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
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