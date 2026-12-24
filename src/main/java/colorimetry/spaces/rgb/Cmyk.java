package colorimetry.spaces.rgb;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * CMYK (Cyan, Magenta, Yellow, Key/Black) color space descriptor.
 *
 * Extracts the common black component from CMY to save ink.
 * K = min(C, M, Y), then C/M/Y are adjusted relative to K.
 */
public final class Cmyk extends AbstractColorSpace {
    public static final Cmyk INSTANCE = new Cmyk();

    // Channel maximum of the parent CMY space: the scale of its raw values and of the four CMYK channels
    private final double parentMax;

    private Cmyk() {
        super("CMYK", Cmy.INSTANCE, channelsOf(Cmy.INSTANCE));
        this.parentMax = parentScale();
    }

    /**
     * The parent's three channels plus the key, every channel on the parent's
     * range and bounded as the parent is.
     *
     * @param parent the CMY space
     * @return a new layout
     */
    private static ChannelLayout channelsOf(Cmy parent) {
        double min = parent.componentMin(0);
        double max = parent.componentMax(0);
        String[] names = {parent.componentName(0, true), parent.componentName(1, true), parent.componentName(2, true), "Key"};
        Channel[] channels = new Channel[names.length];

        for (int i = 0; i < names.length; i++) {
            channels[i] = parent.isBounded() ? Channel.of(names[i], min, max).withBound() : Channel.of(names[i], min, max);
        }

        return ChannelLayout.of(parent.isBounded(), channels);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // CMYK [0, parentMax] -> CMY [0, parentMax]
        double c = raw[0] / parentMax;
        double m = raw[1] / parentMax;
        double y = raw[2] / parentMax;
        double k = raw[3] / parentMax;

        return new double[] {
            (c * (1.0 - k) + k) * parentMax,
            (m * (1.0 - k) + k) * parentMax,
            (y * (1.0 - k) + k) * parentMax
        };
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // CMY [0, parentMax] -> CMYK [0, parentMax]
        double c = parentRaw[0] / parentMax;
        double m = parentRaw[1] / parentMax;
        double y = parentRaw[2] / parentMax;

        double k = Math.min(c, Math.min(m, y));

        if (k >= 1.0) {
            return new double[] {0.0, 0.0, 0.0, parentMax};
        }

        double invK = 1.0 / (1.0 - k);

        return new double[] {
            (c - k) * invK * parentMax,
            (m - k) * invK * parentMax,
            (y - k) * invK * parentMax,
            k * parentMax
        };
    }
}
