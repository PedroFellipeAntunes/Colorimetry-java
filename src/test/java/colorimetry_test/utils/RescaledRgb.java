package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;

/**
 * Test-only RGB spaces: BT.709 Linear with its [0, 255] range mapped onto
 * another [black, white] range. Every RGB space of the library uses
 * [0, 255], so these stand in for user-defined RGB spaces with other
 * ranges: [0, 1] unbounded, whose values may lie outside it, and [16, 235]
 * (8-bit video range), whose channels do not start at 0.
 */
public final class RescaledRgb implements RgbLike {
    /** Channels in [0, 1], unbounded: values below 0 and above 1 are colors outside the gamut. */
    public static final RescaledRgb UNIT = new RescaledRgb("Unit range RGB", 0.0, 1.0, false);

    /** Channels in [16, 235], bounded: black at 16 and white at 235. */
    public static final RescaledRgb VIDEO = new RescaledRgb("Video range RGB", 16.0, 235.0, true);

    private static final String[] NAMES = {"Red", "Green", "Blue"};

    // Channel maximum of BT.709 Linear, the space these rescale
    private static final double BYTE_MAX = Bt709.INSTANCE.componentMax(0);

    private final String name;
    private final double min;
    private final double max;
    private final boolean bounded;

    private RescaledRgb(String name, double min, double max, boolean bounded) {
        this.name = name;
        this.min = min;
        this.max = max;
        this.bounded = bounded;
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
        return min;
    }

    @Override
    public double componentMax(int i) {
        return max;
    }

    @Override
    public boolean isBounded() {
        return bounded;
    }

    @Override
    public RgbLike linear() {
        return this;
    }

    @Override
    public RgbLike gamma() {
        return this;
    }

    /**
     * @return the luma weights of BT.709, the space these rescale
     */
    @Override
    public double[] lumaCoefficients() {
        return Bt709.INSTANCE.lumaCoefficients();
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        double[] unit = normalize(raw);

        return Bt709.INSTANCE.toParent(new double[] {unit[0] * BYTE_MAX, unit[1] * BYTE_MAX, unit[2] * BYTE_MAX});
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] bytes = Bt709.INSTANCE.fromParent(parentRaw);

        return denormalize(new double[] {bytes[0] / BYTE_MAX, bytes[1] / BYTE_MAX, bytes[2] / BYTE_MAX});
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        double[] unit = new double[raw.length];

        for (int i = 0; i < raw.length; i++) {
            unit[i] = (raw[i] - min) / (max - min);
        }

        return unit;
    }

    @Override
    public double[] denormalize(double[] normalized) {
        double[] raw = new double[normalized.length];

        for (int i = 0; i < normalized.length; i++) {
            raw[i] = normalized[i] * (max - min) + min;
        }

        return raw;
    }
}
