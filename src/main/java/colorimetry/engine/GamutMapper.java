package colorimetry.engine;

import colorimetry.ColorSpace;

/**
 * Binary-search gamut mapper. Bisects in the source space, checks gamut
 * in the destination space.
 *
 * The conversion direction (toParent or fromParent) is deduced from the
 * parent-child relationship between source and destination. Works for
 * both ascent and descent with the same method.
 *
 * Bisection runs from the source's midpoint (the in-gamut anchor) toward
 * the input until the bracket is narrower than {@link #TOLERANCE} in the
 * source's normalized units, or {@link #MAX_ITERATIONS} is reached. Each
 * iteration halves the bracket in every channel, so the number of
 * iterations follows from the initial width and is computed once, before
 * the loop.
 *
 * Whether the anchor lies inside the destination's gamut depends only on
 * the (source, destination) pair. {@link ColorConverter} verifies it the
 * first time a thread maps a step, whatever pair is being converted, and
 * skips the check afterwards; a direct call to {@link #map} always verifies.
 */
public final class GamutMapper {
    /** Bracket width, in the source's normalized units, at which bisection stops. */
    static final double TOLERANCE = 1e-6;

    /** Iteration cap; reached only by inputs about 1e13 ranges away from the anchor. */
    static final int MAX_ITERATIONS = 64;

    private GamutMapper() {}

    /**
     * Maps an out-of-gamut color to the nearest in-gamut color by bisecting
     * in the source space and checking gamut in the destination space.
     *
     * Non-finite input has no nearest color: it is converted without
     * mapping, so NaN and infinity propagate instead of becoming the anchor.
     *
     * @param raw values in the source space that produce out-of-gamut results
     * @param source space where bisection occurs (provides midpoint anchor)
     * @param destination space where gamut is verified
     * @return values in the destination's native units, within channel bounds
     *         (non-finite if the input is non-finite)
     * @throws IllegalStateException if the source's midpoint is outside the
     *         destination's gamut, so no bracket exists
     */
    public static double[] map(double[] raw, ColorSpace source, ColorSpace destination) {
        return map(raw, source, destination, true);
    }

    /**
     * Maps an out-of-gamut color, optionally skipping the anchor check for a
     * pair the caller has already verified.
     *
     * @param raw values in the source space that produce out-of-gamut results
     * @param source space where bisection occurs (provides midpoint anchor)
     * @param destination space where gamut is verified
     * @param verifyAnchor true to check that the anchor is inside the
     *        destination's gamut (needed once per pair)
     * @return values in the destination's native units, within channel bounds
     *         (non-finite if the input is non-finite)
     * @throws IllegalStateException if verifyAnchor is true and the source's
     *         midpoint is outside the destination's gamut
     */
    static double[] map(double[] raw, ColorSpace source, ColorSpace destination, boolean verifyAnchor) {
        boolean descending = destination.parentSpace() == source;

        double[] inside = source.getMidPoint();

        // Checked before anything else, so a call that returns has verified the pair
        if (verifyAnchor && !destination.isWithinBounds(step(inside, source, destination, descending), ColorConverter.GAMUT_EPSILON, 0.0)) {
            throw new IllegalStateException("Gamut mapping anchor (midpoint of " + source.displayName()
                + ") is outside the gamut of " + destination.displayName());
        }

        if (!ColorConverter.isFinite(raw)) {
            return step(raw, source, destination, descending);
        }

        double[] outside = raw.clone();
        int iterations = iterations(width(source, inside, outside));

        if (iterations == 0) {
            return step(inside, source, destination, descending);
        }

        // One array holds the bisection point: it takes the place of the bound
        // it replaces, and that bound's array holds the next point
        double[] mid = new double[inside.length];

        for (int i = 0; i < iterations; i++) {
            midpoint(inside, outside, mid);

            double[] replaced;

            if (destination.isWithinBounds(step(mid, source, destination, descending), ColorConverter.GAMUT_EPSILON, 0.0)) {
                replaced = inside;
                inside = mid;
            } else {
                replaced = outside;
                outside = mid;
            }

            mid = replaced;
        }

        return step(inside, source, destination, descending);
    }

    /**
     * Number of halvings that bring a bracket of the given width to at most
     * {@link #TOLERANCE}, capped at {@link #MAX_ITERATIONS}: the smallest k
     * with width / 2^k <= TOLERANCE.
     *
     * @param initialWidth largest per-channel width of the initial bracket,
     *        in units of each channel's range
     * @return number of bisection iterations
     */
    static int iterations(double initialWidth) {
        if (!(initialWidth > TOLERANCE)) {
            return 0;
        }

        // floor(log2(width / TOLERANCE)) is at most the answer (the cap also
        // covers a quotient that overflows to infinity); scalb is exact
        int k = Math.min(MAX_ITERATIONS, Math.max(0, Math.getExponent(initialWidth / TOLERANCE)));

        while (k < MAX_ITERATIONS && Math.scalb(initialWidth, -k) > TOLERANCE) {
            k++;
        }

        return k;
    }

    /**
     * Converts source values one step toward the destination.
     *
     * @param values values in the source space
     * @param source source space
     * @param destination parent or child of the source
     * @param descending true if the destination is the source's child
     * @return values in the destination space
     */
    private static double[] step(double[] values, ColorSpace source, ColorSpace destination, boolean descending) {
        return descending ? destination.fromParent(values) : source.toParent(values);
    }

    /**
     * Largest per-channel distance between two vectors, in units of each
     * channel's range.
     *
     * @param space space of both vectors
     * @param a first vector
     * @param b second vector
     * @return maximum normalized distance
     */
    private static double width(ColorSpace space, double[] a, double[] b) {
        double max = 0.0;

        for (int i = 0; i < a.length; i++) {
            double range = space.componentMax(i) - space.componentMin(i);

            max = Math.max(max, Math.abs(a[i] - b[i]) / range);
        }

        return max;
    }

    /**
     * Component-wise midpoint of two vectors.
     *
     * @param a first vector
     * @param b second vector
     * @param result array that receives the element-wise average; neither a
     *        nor b
     */
    private static void midpoint(double[] a, double[] b, double[] result) {
        for (int i = 0; i < a.length; i++) {
            result[i] = (a[i] + b[i]) / 2.0;
        }
    }
}
