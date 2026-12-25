package colorimetry.spaces.rgb;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * CMYK (Cyan, Magenta, Yellow, Key/Black) color space descriptor.
 *
 * Extracts the common black component from CMY: K = min(C, M, Y), and each
 * of C, M, Y becomes (X - K) / (1 - K) on [0, 1]. Library-defined: no source
 * is cited, and this formula is the definition. It is not a printing model
 * or an ICC profile.
 *
 * Its box lies within CMY's box by construction: each CMY channel is
 * X (1 - K) + K, a weighted mean of X and 1 with weights in [0, 1], so
 * inside [0, 1] for X and K in [0, 1].
 */
public final class Cmyk extends AbstractColorSpace {
    public static final Cmyk INSTANCE = new Cmyk();

    private Cmyk() {
        super("CMYK", Cmy.INSTANCE, channelsOf(Cmy.INSTANCE));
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

        return ChannelLayout.of(channels).withBoxWithinParentBounds();
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // CMYK -> [0,1] -> CMY [0,1] -> parent raw
        double[] unit = normalize(raw);
        double c = unit[0];
        double m = unit[1];
        double y = unit[2];
        double k = unit[3];

        return unitToParent(new double[] {c * (1.0 - k) + k, m * (1.0 - k) + k, y * (1.0 - k) + k});
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // Parent raw -> CMY [0,1] -> CMYK [0,1] -> CMYK raw
        double[] unit = parentToUnit(parentRaw);
        double c = unit[0];
        double m = unit[1];
        double y = unit[2];

        double k = Math.min(c, Math.min(m, y));

        if (k >= 1.0) {
            return denormalize(new double[] {0.0, 0.0, 0.0, 1.0});
        }

        double invK = 1.0 / (1.0 - k);

        return denormalize(new double[] {(c - k) * invK, (m - k) * invK, (y - k) * invK, k});
    }
}
