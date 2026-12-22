package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * Test-only RGB space with channels in [0, 1]: BT.709 Linear with its
 * [0, 255] range rescaled. Every RGB space of the library uses [0, 255], so
 * this stands in for a user-defined RGB space with another range.
 */
public final class UnitRangeRgb implements RgbLike {
    public static final UnitRangeRgb INSTANCE = new UnitRangeRgb();

    private static final String[] NAMES = {"Red", "Green", "Blue"};

    // Channel maximum of BT.709 Linear, the space this one rescales
    private static final double BYTE_MAX = Bt709.INSTANCE.componentMax(0);

    private UnitRangeRgb() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "Unit range RGB";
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
    public RgbLike linear() {
        return this;
    }

    @Override
    public RgbLike gamma() {
        return this;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return Bt709.INSTANCE.toParent(new double[] {raw[0] * BYTE_MAX, raw[1] * BYTE_MAX, raw[2] * BYTE_MAX});
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] bytes = Bt709.INSTANCE.fromParent(parentRaw);

        return new double[] {bytes[0] / BYTE_MAX, bytes[1] / BYTE_MAX, bytes[2] / BYTE_MAX};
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
