package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;

/**
 * DCI-P3 color space descriptor (gamma 2.6 encoded).
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector and Environment".
 *
 * The display-encoded form of DCI-P3 as used in theatrical projection.
 * Uses a pure power function gamma of 2.6, chosen for the near-dark
 * viewing conditions of blacked-out theaters.
 *
 * Transfer function:
 *   Encode (linear to display): V = L^(1/2.6)
 *   Decode (display to linear): L = V^2.6
 */
public final class DciP3 implements RgbLike {
    public static final DciP3 INSTANCE = new DciP3();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2094916779, 0.7215952542, 0.0689130679};

    private static final double GAMMA = 2.6;
    private static final double INV_GAMMA = 1.0 / GAMMA;

    private DciP3() {}

    @Override
    public String displayName() {
        return "DCI-P3";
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
        return DciP3Linear.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        // Decode: gamma [0,255] -> linear [0,255]
        return new double[]{
            Math.pow(raw[0] / 255.0, GAMMA) * 255.0,
            Math.pow(raw[1] / 255.0, GAMMA) * 255.0,
            Math.pow(raw[2] / 255.0, GAMMA) * 255.0
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Encode: linear [0,255] -> gamma [0,255]
        return new double[]{
            Math.pow(parentRaw[0] / 255.0, INV_GAMMA) * 255.0,
            Math.pow(parentRaw[1] / 255.0, INV_GAMMA) * 255.0,
            Math.pow(parentRaw[2] / 255.0, INV_GAMMA) * 255.0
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