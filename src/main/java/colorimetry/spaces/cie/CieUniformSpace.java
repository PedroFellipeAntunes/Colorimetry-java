package colorimetry.spaces.cie;

import colorimetry.ColorSpace;
import colorimetry.types.XyzLike;

/**
 * Metadata shared by the CIE 1976 uniform color spaces of this package
 * (CIE Lab, CIE Luv): lightness L* on channel 0, bounded in [0, max], and two
 * opponent channels with negative minima, computed from any adapted XYZ
 * space.
 *
 * A subclass gives its name, default parent, parent, channel names and
 * ranges, and its own conversion. Scaling maps lightness by its maximum and
 * each opponent channel from [min, max] to [0, 1].
 */
abstract class CieUniformSpace implements ColorSpace {
    private static final int CHANNELS = 3;
    private static final double[] DEFAULTS = {50.0, 0.0, 0.0};

    private final String displayName;
    private final XyzLike parent;
    private final String[] names;
    private final String[] shortNames;
    private final double[] mins;
    private final double[] maxs;

    /**
     * Builds the metadata.
     *
     * @param name name of the space with its default parent
     * @param defaultParent the space's default parent
     * @param parent adapted XYZ space this instance is built on
     * @param names full channel names: lightness, two opponent channels
     * @param shortNames short channel names, in the same order
     * @param mins channel minima, in the same order
     * @param maxs channel maxima, in the same order
     * @throws IllegalArgumentException if an argument is null or an array
     *         does not have 3 elements
     */
    CieUniformSpace(String name, XyzLike defaultParent, XyzLike parent, String[] names, String[] shortNames, double[] mins, double[] maxs) {
        if (name == null || defaultParent == null || parent == null || names == null || shortNames == null || mins == null || maxs == null) {
            throw new IllegalArgumentException("CIE uniform space arguments must not be null");
        }

        if (names.length != CHANNELS || shortNames.length != CHANNELS || mins.length != CHANNELS || maxs.length != CHANNELS) {
            throw new IllegalArgumentException("A CIE uniform space has " + CHANNELS + " channels");
        }

        this.displayName = ColorSpace.nameWithParent(name, parent, defaultParent);
        this.parent = parent;
        this.names = names.clone();
        this.shortNames = shortNames.clone();
        this.mins = mins.clone();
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
        return full ? names[i] : shortNames[i];
    }

    @Override
    public final double componentMin(int i) {
        return mins[i];
    }

    @Override
    public final double componentMax(int i) {
        return maxs[i];
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    @Override
    public final boolean isChannelBounded(int i) {
        // L* [0, max] is physically bounded; the opponent channels are not
        return i == 0;
    }

    @Override
    public final Class<? extends ColorSpace> acceptedParentType() {
        return XyzLike.class;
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
            raw[0] / maxs[0],
            (raw[1] - mins[1]) / (maxs[1] - mins[1]),
            (raw[2] - mins[2]) / (maxs[2] - mins[2])
        };
    }

    @Override
    public final double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * maxs[0],
            normalized[1] * (maxs[1] - mins[1]) + mins[1],
            normalized[2] * (maxs[2] - mins[2]) + mins[2]
        };
    }
}
