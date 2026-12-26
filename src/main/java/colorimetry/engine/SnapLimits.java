package colorimetry.engine;

import colorimetry.ColorSpace;

/**
 * The gamut check and snap of a fully bounded space (see
 * {@link ColorConverter}): values are within the bounds when no channel is
 * NaN and every bounded channel is within {@link ColorConverter#GAMUT_TOLERANCE}
 * of its range outside them, the decision of
 * {@link ColorSpace#isWithinBounds(double[], double, double)} with that
 * tolerance; every bounded channel other than the hue that lies within the
 * tolerance of a bound, on either side, is set to that bound. The limits
 * are read from the space once, and one pass over the channels both checks
 * and snaps them.
 *
 * The snap writes into the array it is given. The converter passes only
 * arrays it owns: the result of a step, which {@link ColorSpace#toParent(double[])}
 * and {@link ColorSpace#fromParent(double[])} return new, or of gamut
 * mapping, never the caller's input.
 */
final class SnapLimits {
    // Values per channel in the limits array
    private static final int STRIDE = 6;

    // Offsets of a channel's limits: the widened bounds a value must lie within (infinite for an
    // unbounded channel), the bounds, and the values below or above which a channel is set to its
    // bound (NaN, which never matches, for the hue and an unbounded channel)
    private static final int LOWEST = 0;
    private static final int MIN = 1;
    private static final int LOW = 2;
    private static final int HIGH = 3;
    private static final int MAX = 4;
    private static final int HIGHEST = 5;

    // The limits of every channel, STRIDE values each, in one array so a channel costs one index check
    private final double[] limits;

    private SnapLimits(double[] limits) {
        this.limits = limits;
    }

    /**
     * @param space color space
     * @return the snap limits of the space, or null if it is not fully
     *         bounded, so nothing is snapped
     */
    static SnapLimits of(ColorSpace space) {
        if (!space.isBounded()) {
            return null;
        }

        int count = space.componentCount();
        int hue = space.isCylindrical() ? space.hueChannel() : -1;
        double[] limits = new double[count * STRIDE];

        for (int i = 0; i < count; i++) {
            int j = i * STRIDE;
            double min = space.componentMin(i);
            double max = space.componentMax(i);
            double tolerance = ColorConverter.GAMUT_TOLERANCE * (max - min);
            limits[j + MIN] = min;
            limits[j + MAX] = max;

            if (space.isChannelBounded(i)) {
                limits[j + LOWEST] = min - tolerance;
                limits[j + HIGHEST] = max + tolerance;
            } else {
                limits[j + LOWEST] = Double.NEGATIVE_INFINITY;
                limits[j + HIGHEST] = Double.POSITIVE_INFINITY;
            }

            if (i == hue || !space.isChannelBounded(i)) {
                // The hue is an angle, and an unbounded channel has no bound to snap to
                limits[j + LOW] = Double.NaN;
                limits[j + HIGH] = Double.NaN;
            } else {
                limits[j + LOW] = min + tolerance;
                limits[j + HIGH] = max - tolerance;
            }
        }

        return new SnapLimits(limits);
    }

    /**
     * Checks values against the bounds and snaps them in place, in one pass.
     *
     * @param values values of the space, in an array the caller owns
     * @return true if every channel is within its widened bounds, the values
     *         then snapped; false if a channel is NaN or outside them, so the
     *         values need mapping and are left partly snapped, to be discarded
     */
    boolean checkAndSnap(double[] values) {
        double[] l = limits;

        for (int j = 0, i = 0; j < l.length; j += STRIDE, i++) {
            double value = values[i];

            // Written so that NaN fails
            if (!(value >= l[j + LOWEST] && value <= l[j + HIGHEST])) {
                return false;
            }

            if (value < l[j + LOW]) {
                values[i] = l[j + MIN];
            } else if (value > l[j + HIGH]) {
                values[i] = l[j + MAX];
            }
        }

        return true;
    }

    /**
     * Snaps values that are already within the bounds, such as a gamut
     * mapped result, in place.
     *
     * @param values values of the space, in an array the caller owns
     * @return the same array
     */
    double[] apply(double[] values) {
        double[] l = limits;

        for (int j = 0, i = 0; j < l.length; j += STRIDE, i++) {
            double value = values[i];

            if (value < l[j + LOW]) {
                values[i] = l[j + MIN];
            } else if (value > l[j + HIGH]) {
                values[i] = l[j + MAX];
            }
        }

        return values;
    }
}
