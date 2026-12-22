package colorimetry.spaces.cam;

import colorimetry.ColorSpace;

/**
 * Metadata shared by the polar appearance spaces of this package (CAM02,
 * CAM16, ZCAM): lightness on channel 0, a radial correlate (chroma or
 * colorfulness) on channel 1 and hue on channel 2, each from 0 to its
 * maximum, on a fixed parent.
 *
 * A subclass gives its name, parent, channel names and maxima, and its own
 * conversion. Scaling maps lightness and the radial correlate by their
 * maxima and wraps hue into [0, 360).
 */
abstract class CamPolarSpace implements ColorSpace {
    private static final int CHANNELS = 3;
    private static final int LIGHTNESS = 0;
    private static final int RADIAL = 1;
    private static final int HUE = 2;
    private static final double[] DEFAULTS = {50.0, 0.0, 0.0};

    private final String displayName;
    private final ColorSpace parent;
    private final String[] names;
    private final String[] shortNames;
    private final double[] maxs;

    /**
     * Builds the metadata.
     *
     * @param displayName name of the space
     * @param parent space this one converts through
     * @param names full channel names: lightness, radial correlate, hue
     * @param shortNames short channel names, in the same order
     * @param maxs channel maxima, in the same order; every minimum is 0
     * @throws IllegalArgumentException if an argument is null or an array
     *         does not have 3 elements
     */
    CamPolarSpace(String displayName, ColorSpace parent, String[] names, String[] shortNames, double[] maxs) {
        if (displayName == null || parent == null || names == null || shortNames == null || maxs == null) {
            throw new IllegalArgumentException("Polar appearance space arguments must not be null");
        }

        if (names.length != CHANNELS || shortNames.length != CHANNELS || maxs.length != CHANNELS) {
            throw new IllegalArgumentException("A polar appearance space has " + CHANNELS + " channels");
        }

        this.displayName = displayName;
        this.parent = parent;
        this.names = names.clone();
        this.shortNames = shortNames.clone();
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
        return 0.0;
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
    public double componentStep(int i) {
        return i == HUE ? 1.0 : 0.1;
    }

    @Override
    public boolean hasPalette() {
        return true;
    }

    @Override
    public int[] paletteChannels() {
        return new int[] {HUE, LIGHTNESS};
    }

    @Override
    public final boolean isCylindrical() {
        return true;
    }

    @Override
    public final int hueChannel() {
        return HUE;
    }

    @Override
    public final int radialChannel() {
        return RADIAL;
    }

    @Override
    public final boolean isChannelBounded(int i) {
        // Lightness [0, max] and hue [0, 360) are bounded; the radial correlate is not
        return i == LIGHTNESS || i == HUE;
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
