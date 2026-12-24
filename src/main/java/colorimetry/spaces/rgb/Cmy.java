package colorimetry.spaces.rgb;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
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

    /**
     * Cyan, magenta and yellow in [0, MAX], bounded as the parent RGB space
     * is: the channels are the same kind of values as the parent's.
     *
     * @param bounded whether the parent is bounded
     * @return a new layout
     */
    private static ChannelLayout layoutOf(boolean bounded) {
        Channel[] channels = {Channel.of("Cyan", 0.0, MAX), Channel.of("Magenta", 0.0, MAX), Channel.of("Yellow", 0.0, MAX)};

        for (int i = 0; i < channels.length; i++) {
            channels[i] = bounded ? channels[i].withBound() : channels[i];
        }

        return ChannelLayout.of(bounded, channels);
    }

    private Cmy(RgbLike parent) {
        super("CMY", parent, Bt709.INSTANCE.gamma(), RgbLike.class,
            layoutOf(parent != null && parent.isBounded()));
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
