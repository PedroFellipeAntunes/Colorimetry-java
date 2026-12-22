package colorimetry.types;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * Polar form of a Lab-like space: lightness, chroma and hue in degrees,
 * computed from the parent's lightness and its two opponent channels.
 *
 * Channels: 0 is the parent's lightness, 1 the chroma (distance from the
 * neutral axis), 2 the hue angle in [0, 360). Every channel starts at 0;
 * lightness and hue are bounded, chroma is not.
 *
 * A subclass gives its name, parent, channel names and channel maxima. The
 * conversion, scaling and channel layout are fixed here, so every polar
 * form converts the same way.
 */
public abstract class PolarLabSpace implements ColorSpace {
    private static final int CHANNELS = 3;
    private static final double FULL_TURN = 360.0;

    private final String displayName;
    private final LabLike parent;
    private final String[] names;
    private final double[] maxs;

    /**
     * @param displayName canonical display name
     * @param parent Lab-like space this polar form derives from
     * @param names full channel names: lightness, chroma, hue
     * @param maxs channel maxima: lightness, chroma, hue
     * @throws IllegalArgumentException if an argument is null or an array
     *         does not have 3 elements
     */
    protected PolarLabSpace(String displayName, LabLike parent, String[] names, double[] maxs) {
        if (displayName == null || parent == null || names == null || maxs == null) {
            throw new IllegalArgumentException("Polar Lab space arguments must not be null");
        }

        if (names.length != CHANNELS || maxs.length != CHANNELS) {
            throw new IllegalArgumentException("A polar Lab space has " + CHANNELS + " channels");
        }

        this.displayName = displayName;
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
    public final boolean isChannelBounded(int i) {
        // Lightness and hue are bounded; chroma is not
        return i == 0 || i == 2;
    }

    @Override
    public boolean hasPalette() {
        return true;
    }

    @Override
    public int[] paletteChannels() {
        return new int[] {2, 0};
    }

    @Override
    public final boolean isCylindrical() {
        return true;
    }

    @Override
    public final int hueChannel() {
        return 2;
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

    @Override
    public final double[] toParent(double[] raw) {
        return ColorMath.toCartesian(raw[0], raw[1], ColorSpace.wrap(raw[2], FULL_TURN));
    }

    @Override
    public final double[] fromParent(double[] parentRaw) {
        return new double[] {
            parentRaw[0],
            ColorMath.chroma(parentRaw[1], parentRaw[2]),
            ColorMath.hueDegrees(parentRaw[1], parentRaw[2])
        };
    }

    @Override
    public final Class<? extends ColorSpace> acceptedParentType() {
        return LabLike.class;
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public final double[] normalize(double[] raw) {
        return new double[] {
            raw[0] / maxs[0],
            raw[1] / maxs[1],
            ColorSpace.wrap(raw[2], maxs[2]) / maxs[2]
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
