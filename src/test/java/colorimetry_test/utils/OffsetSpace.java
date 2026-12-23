package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Fake bounded color space on XYZ D65 shifted by 10, so the midpoint of
 * XYZ D65 is far outside its gamut.
 *
 * {@link #SHIFTED} inverts exactly: its own midpoint taken to XYZ D65 and
 * back is inside, so gamut mapping from XYZ D65 has an anchor.
 * {@link #BROKEN} shifts by 10 to XYZ D65 and by 20 back, so neither anchor
 * is inside and no bisection bracket exists.
 *
 * Not registered. Used by the gamut mapping unit test.
 */
public final class OffsetSpace implements ColorSpace {
    /** Shifted by 10 both ways. */
    public static final OffsetSpace SHIFTED = new OffsetSpace("OffsetSpace", 10.0);

    /** Shifted by 10 to XYZ D65 and by 20 back. */
    public static final OffsetSpace BROKEN = new OffsetSpace("BrokenOffsetSpace", 20.0);

    private static final String[] NAMES = {"A", "B", "C"};
    private static final double OFFSET = 10.0;

    private final String name;
    private final double backOffset;

    /**
     * @param name display name
     * @param backOffset shift added by fromParent
     */
    private OffsetSpace(String name, double backOffset) {
        this.name = name;
        this.backOffset = backOffset;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        return name;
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
        return new double[] {parentRaw[0] + backOffset, parentRaw[1] + backOffset, parentRaw[2] + backOffset};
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
