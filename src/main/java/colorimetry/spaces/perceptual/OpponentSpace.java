package colorimetry.spaces.perceptual;

import colorimetry.ColorSpace;

/**
 * Metadata shared by the opponent spaces of this package (ICtCp, IgPgTg,
 * IPT, JzAzBz, OK Lab): an intensity or lightness channel 0 in [0, max],
 * bounded, and two signed opponent channels, unbounded, on a fixed parent.
 *
 * A subclass gives its name, parent, channel names and ranges, and its own
 * conversion. Scaling maps channel 0 by its maximum and each opponent channel
 * from [min, max] to [0, 1]. The spaces are unbounded: opponent coordinates
 * have no gamut of their own.
 */
abstract class OpponentSpace implements ColorSpace {
    private static final int CHANNELS = 3;
    private static final double STEP = 0.001;

    private final String displayName;
    private final ColorSpace parent;
    private final String[] names;
    private final String[] shortNames;
    private final double[] mins;
    private final double[] maxs;

    /**
     * Builds the metadata.
     *
     * @param displayName name of the space
     * @param parent space this one converts through
     * @param names full channel names: intensity or lightness, two opponent channels
     * @param shortNames short channel names, in the same order
     * @param mins channel minima, in the same order
     * @param maxs channel maxima, in the same order
     * @throws IllegalArgumentException if an argument is null or an array
     *         does not have 3 elements
     */
    OpponentSpace(String displayName, ColorSpace parent, String[] names, String[] shortNames, double[] mins, double[] maxs) {
        if (displayName == null || parent == null || names == null || shortNames == null || mins == null || maxs == null) {
            throw new IllegalArgumentException("Opponent space arguments must not be null");
        }

        if (names.length != CHANNELS || shortNames.length != CHANNELS || mins.length != CHANNELS || maxs.length != CHANNELS) {
            throw new IllegalArgumentException("An opponent space has " + CHANNELS + " channels");
        }

        this.displayName = displayName;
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
    public double componentStep(int i) {
        return STEP;
    }

    @Override
    public final boolean isBounded() {
        return false;
    }

    @Override
    public final boolean isChannelBounded(int i) {
        // Intensity or lightness [0, max] is physically bounded; the opponent channels are not
        return i == 0;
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
