package colorimetry.spaces.cam;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * The uniform color spaces built on an appearance model (CAM02 UCS, CAM16
 * UCS): compressed lightness J' in [0, 100], bounded, and the opponent
 * coordinates a' and b' in [-100, 100], unbounded. Both spaces have the same
 * channels, ranges and compression; only the parent model differs, and
 * with it the luminance adaptation factor FL that turns chroma into
 * colorfulness.
 *
 * Source: Luo, Cui, Li, "Uniform colour spaces based on CIECAM02 colour
 *         appearance model", Color Research &amp; Application, 2006
 *         (CAM02-UCS, K_L = 1); Li, Li, Wang, Zu, Luo, Cui, 2017 (CAM16-UCS,
 *         same compression).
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

    // UCS compression constants
    private static final double C1 = 0.007;
    private static final double C2 = 0.0228;

    private final String displayName;
    private final CieCamSpace parent;

    /**
     * Builds the metadata.
     *
     * @param displayName name of the space
     * @param parent appearance model this space compresses
     * @throws IllegalArgumentException if an argument is null
     */
    CamUcsSpace(String displayName, CieCamSpace parent) {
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

    @Override
    public final double[] toParent(double[] raw) {
        double jPrime = raw[0];
        double aPrime = raw[1];
        double bPrime = raw[2];

        // J' → J: invert compressive lightness
        double J = jPrime / (1.0 + 100.0 * C1 - C1 * jPrime);

        // Recover M' and h from Cartesian a', b'
        double mPrime = ColorMath.chroma(aPrime, bPrime);
        double hDeg = ColorMath.hueDegrees(aPrime, bPrime);

        // M' → M: invert compressive colorfulness
        double M = mPrime / (1.0 + 100.0 * C2 - C2 * mPrime);

        // M → C: colorfulness to chroma via FL
        double C = M / Math.pow(parent.luminanceAdaptationFactor(), 0.25);

        return new double[] {J, C, hDeg};
    }

    @Override
    public final double[] fromParent(double[] parentRaw) {
        double J = parentRaw[0];
        double chroma = parentRaw[1];
        double hDeg = parentRaw[2];

        // J → J': compressive lightness
        double jPrime = (1.0 + 100.0 * C1) * J / (1.0 + C1 * J);

        // C → M: chroma to colorfulness via FL
        double M = chroma * Math.pow(parent.luminanceAdaptationFactor(), 0.25);

        // M → M': compressive colorfulness
        double mPrime = (1.0 + 100.0 * C2) * M / (1.0 + C2 * M);

        // M', h → Cartesian a', b'
        return ColorMath.toCartesian(jPrime, mPrime, ColorSpace.wrap(hDeg, 360.0));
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
