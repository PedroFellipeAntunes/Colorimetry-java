package colorimetry.engine;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.Preconditions;

/**
 * Binary-search gamut mapper. Bisects in the source space, checks gamut
 * in the destination space.
 *
 * The conversion direction (toParent or fromParent) is deduced from the
 * parent-child relationship between source and destination. Works for
 * both ascent and descent with the same method.
 *
 * Bisection runs from the anchor toward the input until the bracket is narrower than {@link #TOLERANCE} in the
 * source's normalized units, or {@link #MAX_ITERATIONS} is reached. Each
 * iteration halves the bracket in every channel, so the number of
 * iterations follows from the initial width and is computed once, before
 * the loop.
 *
 * The anchor is the source's midpoint when its image is inside the
 * destination's gamut, otherwise the destination's midpoint expressed in
 * the source space. A fully bounded destination is a box of channel bounds,
 * so its midpoint is inside its gamut whatever the source, and so is that
 * anchor up to the rounding of one step there and back. Which anchor a pair
 * uses, and whether it lies inside, depends only on the (source,
 * destination) pair. {@link ColorConverter} chooses and verifies it the
 * first time a thread maps a step, whatever pair is being converted, and
 * keeps it for that step; a direct call to {@link #map} always chooses and
 * verifies.
 *
 * A source whose channel roles give every channel a place on the
 * achromatic axis or around it bisects from the input's achromatic
 * projection when that projection is inside the destination's gamut: the
 * hue is kept; a lightness, value, magnitude or blackness is clamped to
 * its channel's range; a radial or saturation goes to 0, and a whiteness
 * to the maximum minus the blackness. The
 * input's lightness, value, magnitude or blackness is clamped the same
 * way, so every bisection point and the result keep the input's hue and
 * clamped lightness: the mapping only reduces chroma. A source with a
 * channel of no role (RGB, XYZ, ICtCp) has no projection.
 *
 * Otherwise a source with a hue channel bisects at the input's hue: the anchor takes
 * the input's hue, and radial 0 when the source has a radial channel, so
 * every bisection point and the result keep the hue. If that anchor is
 * outside the destination's gamut, the step's anchor is used as is. With a
 * radial channel the moved anchor is achromatic, so whether it is inside
 * does not depend on the hue: {@link ColorConverter} checks it once per
 * step and thread, as it does the step's anchor. Without one (HWB), and in
 * a direct call to {@link #map}, it is checked for each color.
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
     * @param source space where bisection occurs
     * @param destination space where gamut is verified
     * @return values in the destination's native units, within channel bounds
     *         (non-finite if the input is non-finite)
     * @throws IllegalStateException if neither the source's midpoint nor
     *         the destination's midpoint taken to the source and back is
     *         inside the destination's gamut, so no bracket exists
     * @throws IllegalArgumentException if raw, source or destination is
     *         null, or raw does not hold one value per channel of source
     */
    public static double[] map(double[] raw, ColorSpace source, ColorSpace destination) {
        Preconditions.requireNonNull(source, "source");
        Preconditions.requireNonNull(destination, "destination");
        Preconditions.requireLength(raw, source.componentCount(), "raw");

        return map(raw, source, destination, anchor(source, destination));
    }

    /**
     * Chooses the anchor of a step and verifies it: the source's midpoint
     * when its image is inside the destination's gamut, otherwise the
     * destination's midpoint expressed in the source space.
     *
     * @param source space where bisection occurs
     * @param destination parent or child of the source, fully bounded
     * @return anchor in the source's raw units, inside the destination's
     *         gamut once converted
     * @throws IllegalStateException if neither anchor is inside the
     *         destination's gamut
     */
    static double[] anchor(ColorSpace source, ColorSpace destination) {
        boolean descending = destination.parentSpace() == source;
        double[] inside = source.getMidPoint();

        if (isInside(inside, source, destination, descending)) {
            return inside;
        }

        // The source's midpoint can lie outside: the destination's midpoint is inside by construction
        double[] middle = destination.getMidPoint();
        double[] fallback = descending ? destination.toParent(middle) : source.fromParent(middle);

        if (!isInside(fallback, source, destination, descending)) {
            throw new IllegalStateException("Gamut mapping anchor (midpoint of " + source.displayName() + ", or of "
                + destination.displayName() + " through " + source.displayName() + ") is outside the gamut of "
                + destination.displayName());
        }

        return fallback;
    }

    /**
     * Maps an out-of-gamut color from an anchor already chosen and verified
     * by {@link #anchor}.
     *
     * @param raw values in the source space that produce out-of-gamut results
     * @param source space where bisection occurs
     * @param destination space where gamut is verified
     * @param anchor verified anchor of the step, in the source's raw units;
     *        not modified
     * @return values in the destination's native units, within channel bounds
     *         (non-finite if the input is non-finite)
     */
    static double[] map(double[] raw, ColorSpace source, ColorSpace destination, double[] anchor) {
        return map(raw, source, destination, anchor, null);
    }

    /**
     * Maps an out-of-gamut color from an anchor already chosen and verified
     * by {@link #anchor}, with the answer of {@link #achromaticAnchorInside}
     * for that anchor when it is known.
     *
     * @param raw values in the source space that produce out-of-gamut results
     * @param source space where bisection occurs
     * @param destination space where gamut is verified
     * @param anchor verified anchor of the step, in the source's raw units;
     *        not modified
     * @param achromaticInside for a source with a radial channel, whether
     *        the anchor at radial 0 is inside the destination's gamut; null
     *        to check the anchor at the input's hue for this color
     * @return values in the destination's native units, within channel bounds
     *         (non-finite if the input is non-finite)
     */
    static double[] map(double[] raw, ColorSpace source, ColorSpace destination, double[] anchor, Boolean achromaticInside) {
        boolean descending = destination.parentSpace() == source;

        // The bisection writes into its bounds: the caller's anchor stays as it is
        double[] inside = anchor.clone();

        if (!ColorConverter.isFinite(raw)) {
            return step(raw, source, destination, descending);
        }

        double[] outside = raw.clone();
        double[] projected = achromaticProjection(raw, source);

        if (projected != null && isInside(projected, source, destination, descending)) {
            inside = projected;

            // The bisection target takes the clamped lightness: every point between keeps it
            for (int i = 0; i < raw.length; i++) {
                if (isClampedOnProjection(source.channelRole(i))) {
                    outside[i] = projected[i];
                }
            }
        } else if (source.isCylindrical()) {
            inside = anchorAtHue(raw, source, destination, descending, inside, achromaticInside);
        }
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

            if (isInside(mid, source, destination, descending)) {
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
     * The input's achromatic projection, from the source's channel roles: the
     * hue kept; a lightness, value, magnitude or blackness clamped to its
     * channel's range; a radial or saturation at 0; a whiteness at the
     * maximum minus the blackness.
     *
     * @param raw finite input in the source's raw units
     * @param source space where bisection occurs
     * @return the projection, or null if a channel has no role, or no
     *         channel places the color on the achromatic axis
     */
    private static double[] achromaticProjection(double[] raw, ColorSpace source) {
        double[] projected = raw.clone();
        boolean onAxis = false;
        int whiteness = -1;
        int blackness = -1;

        for (int i = 0; i < raw.length; i++) {
            ChannelRole role = source.channelRole(i);
            double min = source.componentMin(i);
            double max = source.componentMax(i);

            if (role == ChannelRole.NONE) {
                return null;
            }

            if (isClampedOnProjection(role)) {
                projected[i] = Math.max(min, Math.min(max, raw[i]));
            } else if (role == ChannelRole.RADIAL || role == ChannelRole.SATURATION) {
                projected[i] = 0.0;
                onAxis = true;
            } else if (role == ChannelRole.WHITENESS) {
                whiteness = i;
                onAxis = true;
            }

            if (role == ChannelRole.BLACKNESS) {
                blackness = i;
            }
        }

        if (whiteness >= 0) {
            if (blackness < 0) {
                return null;
            }

            projected[whiteness] = source.componentMax(whiteness) - projected[blackness];
        }

        return onAxis ? projected : null;
    }

    /**
     * @param role role of a channel
     * @return true for the roles the achromatic projection clamps to their
     *         range and keeps: lightness, value, magnitude and blackness
     */
    private static boolean isClampedOnProjection(ChannelRole role) {
        return role == ChannelRole.LIGHTNESS || role == ChannelRole.VALUE || role == ChannelRole.MAGNITUDE
            || role == ChannelRole.BLACKNESS;
    }

    /**
     * The anchor moved to the input's hue, with radial 0 when the source has
     * a radial channel: an achromatic point (HWB's gray stays gray) whose
     * bisection toward the input keeps the hue.
     *
     * @param raw finite input in the source's raw units
     * @param source cylindrical space where bisection occurs
     * @param destination space where gamut is verified
     * @param descending true if the destination is the source's child
     * @param anchor verified anchor of the step, a copy that may be changed
     * @param achromaticInside whether the anchor at radial 0 is inside, or
     *        null to check the anchor at the input's hue
     * @return the anchor at the input's hue if it is inside the
     *         destination's gamut, otherwise the given anchor
     */
    private static double[] anchorAtHue(double[] raw, ColorSpace source, ColorSpace destination, boolean descending,
            double[] anchor, Boolean achromaticInside) {
        double[] atHue = anchor.clone();
        atHue[source.hueChannel()] = raw[source.hueChannel()];

        if (source.hasRadialChannel()) {
            atHue[source.radialChannel()] = 0.0;
        }

        boolean inside = achromaticInside != null ? achromaticInside : isInside(atHue, source, destination, descending);

        return inside ? atHue : anchor;
    }

    /**
     * Whether a step's anchor at radial 0 is inside the destination's gamut.
     * That point is achromatic, so the answer holds at every hue.
     *
     * @param source space where bisection occurs, with a radial channel
     * @param destination parent or child of the source
     * @param anchor verified anchor of the step, in the source's raw units;
     *        not modified
     * @return true if the anchor at radial 0 is inside
     */
    static boolean achromaticAnchorInside(ColorSpace source, ColorSpace destination, double[] anchor) {
        double[] achromatic = anchor.clone();
        achromatic[source.radialChannel()] = 0.0;

        return isInside(achromatic, source, destination, destination.parentSpace() == source);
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
     * Tests whether source values convert to a color inside the
     * destination's gamut.
     *
     * @param values values in the source space
     * @param source source space
     * @param destination parent or child of the source
     * @param descending true if the destination is the source's child
     * @return true if the converted values are within the destination's
     *         bounds
     */
    private static boolean isInside(double[] values, ColorSpace source, ColorSpace destination, boolean descending) {
        if (descending) {
            return destination.isWithinBoundsFromParent(values, 0.0, ColorConverter.GAMUT_TOLERANCE);
        }

        return destination.isWithinBounds(source.toParent(values), 0.0, ColorConverter.GAMUT_TOLERANCE);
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
