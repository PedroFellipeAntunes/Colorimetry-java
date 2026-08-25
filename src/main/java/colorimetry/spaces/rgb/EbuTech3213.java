package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;

/**
 * EBU Tech 3213 color space descriptor (gamma 2.8 encoded).
 *
 * Source: EBU Tech 3213-E:1975, "E.B.U. Standard for Chromaticity Tolerances
 *         for Studio Monitors".
 *
 * The display-encoded form of EBU Tech 3213 as used in PAL/SECAM CRT
 * studio monitors. Uses a pure power function gamma of 2.8.
 *
 * Transfer function:
 *   Encode (linear to display): V = L^(1/2.8)
 *   Decode (display to linear): L = V^2.8
 */
public final class EbuTech3213 implements RgbLike {
    public static final EbuTech3213 INSTANCE = new EbuTech3213();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2220043100, 0.7066547659, 0.0713409241};

    private static final double GAMMA = 2.8;
    private static final double INV_GAMMA = 1.0 / GAMMA;

    private EbuTech3213() {}

    @Override
    public String displayName() {
        return "EBU Tech 3213";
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
        return EbuTech3213Linear.INSTANCE;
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