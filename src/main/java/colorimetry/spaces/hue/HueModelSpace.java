package colorimetry.spaces.hue;

import colorimetry.ColorSpace;

/**
 * Metadata shared by the hue models of this package: hue in degrees on
 * channel 0, the radial channel on 1, and a third channel; every channel
 * starts at 0.
 *
 * A subclass gives its name, default parent, parent, channel names and
 * channel maxima, and its own conversion. Scaling keeps the hue models'
 * behavior: the hue wraps, the other channels are clamped to [0, 1].
 */
abstract class HueModelSpace implements ColorSpace {
    private static final int CHANNELS = 3;

    private final String displayName;
    private final ColorSpace parent;
    private final String[] names;
    private final double[] maxs;

    /**
     * @param name name of the space with its default parent
     * @param defaultParent the space's default parent
     * @param parent parent this instance is built on
     * @param names full channel names: hue, radial channel, third channel
     * @param maxs channel maxima, in the same order
     * @throws IllegalArgumentException if an argument is null or an array
     *         does not have 3 elements
     */
    HueModelSpace(String name, ColorSpace defaultParent, ColorSpace parent, String[] names, double[] maxs) {
        if (name == null || defaultParent == null || parent == null || names == null || maxs == null) {
            throw new IllegalArgumentException("Hue model arguments must not be null");
        }

        if (names.length != CHANNELS || maxs.length != CHANNELS) {
            throw new IllegalArgumentException("A hue model has " + CHANNELS + " channels");
        }

        this.displayName = ColorSpace.nameWithParent(name, parent, defaultParent);
        this.parent = parent;
        this.names = names.clone();
        this.maxs = maxs.clone();
    }

    // ===== METADATA =====

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public final int componentCount() {
        return CHANNELS;
    }

    @Override
    public final String componentName(int i, boolean full) {
        return full ? names[i] : ColorSpace.shortOf(names[i]);
    }

    @Override
    public final double componentMin(int i) {
        return 0.0;
    }

    @Override
    public final double componentMax(int i) {
        return maxs[i];
    }

    @Override
    public boolean hasPalette() {
        return true;
    }

    @Override
    public int[] paletteChannels() {
        return new int[] {0, 2};
    }

    @Override
    public final boolean isCylindrical() {
        return true;
    }

    @Override
    public final int hueChannel() {
        return 0;
    }

    @Override
    public final int radialChannel() {
        return 1;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public final ColorSpace parentSpace() {
        return parent;
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public final double[] normalize(double[] raw) {
        return new double[] {
            ColorSpace.wrap(raw[0], maxs[0]) / maxs[0],
            ColorSpace.clamp(raw[1] / maxs[1], 0.0, 1.0),
            ColorSpace.clamp(raw[2] / maxs[2], 0.0, 1.0)
        };
    }

    @Override
    public final double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * maxs[0],
            normalized[1] * maxs[1],
            normalized[2] * maxs[2]
        };
    }
}
