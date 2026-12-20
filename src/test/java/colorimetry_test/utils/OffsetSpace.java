package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Fake bounded color space whose values are XYZ D65 shifted by 10, so the
 * midpoint of XYZ D65 (the gamut mapping anchor) is far outside its gamut
 * and no bisection bracket exists.
 *
 * Not registered. Used by the gamut mapping unit test.
 */
public final class OffsetSpace implements ColorSpace {
    public static final OffsetSpace INSTANCE = new OffsetSpace();

    private static final String[] NAMES = {"A", "B", "C"};
    private static final double OFFSET = 10.0;

    private OffsetSpace() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "OffsetSpace";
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
        return true;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return new double[] {raw[0] - OFFSET, raw[1] - OFFSET, raw[2] - OFFSET};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return new double[] {parentRaw[0] + OFFSET, parentRaw[1] + OFFSET, parentRaw[2] + OFFSET};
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
