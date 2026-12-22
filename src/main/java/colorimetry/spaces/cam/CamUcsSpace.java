package colorimetry.spaces.cam;

import colorimetry.ColorSpace;

/**
 * Metadata shared by the uniform color spaces built on an appearance model
 * (CAM02 UCS, CAM16 UCS): compressed lightness J' in [0, 100], bounded, and
 * the opponent coordinates a' and b' in [-100, 100], unbounded. Both spaces
 * have the same channels and ranges; only the parent model differs.
 *
 * Scaling maps J' by its maximum and each opponent channel from [min, max]
 * to [0, 1].
 */
abstract class CamUcsSpace implements ColorSpace {
    private static final String[] NAMES = {"Lightness", "Green-Red", "Blue-Yellow"};
    private static final String[] SHORT_NAMES = {"L", "GR", "BY"};
    private static final double[] MINS = {0.0, -100.0, -100.0};
    private static final double[] MAXS = {100.0, 100.0, 100.0};
    private static final double[] DEFAULTS = {50.0, 0.0, 0.0};

    private final String displayName;
    private final ColorSpace parent;

    /**
     * Builds the metadata.
     *
     * @param displayName name of the space
     * @param parent appearance model this space compresses
     * @throws IllegalArgumentException if an argument is null
     */
    CamUcsSpace(String displayName, ColorSpace parent) {
        if (displayName == null || parent == null) {
            throw new IllegalArgumentException("UCS arguments must not be null");
        }

        this.displayName = displayName;
        this.parent = parent;
    }

    // ===== METADATA =====

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public final int componentCount() {
        return NAMES.length;
    }

    @Override
    public final String componentName(int i, boolean full) {
        return full ? NAMES[i] : SHORT_NAMES[i];
    }

    @Override
    public final double componentMin(int i) {
        return MINS[i];
    }

    @Override
    public final double componentMax(int i) {
        return MAXS[i];
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    @Override
    public double componentStep(int i) {
        return 0.1;
    }

    @Override
    public final boolean isChannelBounded(int i) {
        // J' [0, 100] is bounded; a' and b' are not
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
            raw[0] / MAXS[0],
            (raw[1] - MINS[1]) / (MAXS[1] - MINS[1]),
            (raw[2] - MINS[2]) / (MAXS[2] - MINS[2])
        };
    }

    @Override
    public final double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAXS[0],
            normalized[1] * (MAXS[1] - MINS[1]) + MINS[1],
            normalized[2] * (MAXS[2] - MINS[2]) + MINS[2]
        };
    }
}
