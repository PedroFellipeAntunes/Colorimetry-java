package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;

/**
 * CMY (Cyan, Magenta, Yellow) color space descriptor.
 *
 * Subtractive complement of RGB: C = 100 - R%, M = 100 - G%, Y = 100 - B%.
 */
public final class Cmy implements ColorSpace {
    public static final Cmy INSTANCE = new Cmy(Bt709.INSTANCE.gamma());

    private final RgbLike parent;
    private final String displayName;

    // Channel maximum of the parent RGB space, the scale of its raw values
    private final double parentMax;

    private static final String[] NAMES = {"Cyan", "Magenta", "Yellow"};
    private static final double MAX = 100.0;

    private Cmy(RgbLike parent) {
        // Rejects a null parent with IllegalArgumentException
        this.displayName = ColorSpace.nameWithParent("CMY", parent, Bt709.INSTANCE.gamma());
        this.parent = parent;
        this.parentMax = parent.componentMax(0);
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this CMY derives from
     * @return a new CMY descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Cmy of(RgbLike parent) {
        return new Cmy(parent);
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return MAX;
    }

    @Override
    public double componentDefault(int i) {
        return 0.0;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return parent;
    }

    @Override
    public double[] toParent(double[] raw) {
        // CMY [0,100] -> RGB [0, parentMax]
        return new double[] {
            (1.0 - raw[0] / 100.0) * parentMax,
            (1.0 - raw[1] / 100.0) * parentMax,
            (1.0 - raw[2] / 100.0) * parentMax
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // RGB [0, parentMax] -> CMY [0,100]
        return new double[] {
            (1.0 - parentRaw[0] / parentMax) * 100.0,
            (1.0 - parentRaw[1] / parentMax) * 100.0,
            (1.0 - parentRaw[2] / parentMax) * 100.0
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {
            raw[0] / MAX,
            raw[1] / MAX,
            raw[2] / MAX
        };
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAX,
            normalized[1] * MAX,
            normalized[2] * MAX
        };
    }

    @Override
    public Class<? extends ColorSpace> acceptedParentType() {
        return RgbLike.class;
    }
}