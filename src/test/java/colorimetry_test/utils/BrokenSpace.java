package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Fake color space whose fromParent deliberately produces NaN from valid
 * XYZ inputs, simulating a math bug. Unbounded so the gamut check cannot
 * clamp the NaN away before it reaches the result.
 *
 * Not registered. Used by NaNTest and the NaN detection unit test.
 */
public final class BrokenSpace implements ColorSpace {
    public static final BrokenSpace INSTANCE = new BrokenSpace();

    private static final String[] NAMES = {"A", "B", "C"};

    private BrokenSpace() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "BrokenSpace";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return NAMES[i];
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return 1.0;
    }

    @Override
    public boolean isBounded() {
        return false;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return raw.clone();
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return new double[] {Double.NaN, parentRaw[1], parentRaw[2]};
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return raw.clone();
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return normalized.clone();
    }
}
