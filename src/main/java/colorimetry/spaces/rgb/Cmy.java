package colorimetry.spaces.rgb;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;
import colorimetry.types.RgbLike;

/**
 * CMY (Cyan, Magenta, Yellow) color space descriptor.
 *
 * Subtractive complement of RGB: C = 100 - R%, M = 100 - G%, Y = 100 - B%.
 */
public final class Cmy extends AbstractColorSpace {
    public static final Cmy INSTANCE = new Cmy(Bt709.INSTANCE.gamma());

    // Raw value of a full CMY channel
    private static final double MAX = 100.0;

    // Channel maximum of the parent RGB space, the scale of its raw values
    private final double parentMax;

    private Cmy(RgbLike parent) {
        super("CMY", parent, Bt709.INSTANCE.gamma(), RgbLike.class,
            ChannelLayout.of(new String[] {"Cyan", "Magenta", "Yellow"}, new double[] {0.0, 0.0, 0.0}, new double[] {MAX, MAX, MAX}));
        this.parentMax = parentScale();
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

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // CMY [0,100] -> RGB [0, parentMax]
        return new double[] {
            (1.0 - raw[0] / MAX) * parentMax,
            (1.0 - raw[1] / MAX) * parentMax,
            (1.0 - raw[2] / MAX) * parentMax
        };
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // RGB [0, parentMax] -> CMY [0,100]
        return new double[] {
            (1.0 - parentRaw[0] / parentMax) * MAX,
            (1.0 - parentRaw[1] / parentMax) * MAX,
            (1.0 - parentRaw[2] / parentMax) * MAX
        };
    }
}
