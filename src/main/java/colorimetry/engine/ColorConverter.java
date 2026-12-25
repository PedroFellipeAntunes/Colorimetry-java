package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Color space conversion engine. Walks the parent hierarchy to find the
 * Lowest Common Ancestor (LCA) between two spaces. Since all spaces descend
 * from XyzE, every pair always has an LCA.
 *
 * Both the walk-up and walk-down are checked for gamut violations at every
 * step whose bound applies. For fully bounded spaces (isBounded = true),
 * significant violations trigger gamut mapping via binary search. For
 * partially bounded spaces, out-of-range channels are clamped or wrapped.
 *
 * The bound of a step into a bounded space applies when every space after
 * it on the path, up to the target, is bounded, or every space before it,
 * back to the source and the source included, is bounded. Otherwise the
 * step lies between two unbounded spaces of the path, its values pass
 * unchecked, and only the spaces whose bound applies limit the result: a
 * color of XYB or ICtCp outside the gamut of their bounded parent (BT.709
 * Linear, BT.2020 Linear) is not cut on its way to or from an unbounded
 * space. A step into a space that is not bounded is always checked (its
 * bounded channels are clamped or wrapped). The rule reads only
 * isBounded() along the path and is computed once per cached chain.
 *
 * Chain resolution is cached per thread. Repeated conversions between the
 * same pair of spaces skip chain building entirely.
 *
 * Non-finite values (NaN, infinity) skip gamut handling: non-finite input
 * gives NaN in every channel. A step given finite input outside its
 * model's domain, where the space documents that it has no color, returns
 * NaN in every channel, and so does the conversion. An
 * {@link ArithmeticException} means a defect: a step turned finite input
 * into a result that is not NaN in every channel yet not finite (an
 * infinity, or NaN in some channels only), which no documented rule
 * explains. It names the step and the full conversion chain.
 */
public final class ColorConverter {
    /** Tolerance for the in-gamut check (absolute, per channel); also read by GamutMapper. */
    static final double GAMUT_EPSILON = 1e-6;

    /**
     * Maximum overshoot (as fraction of channel range) that is treated as
     * floating point noise and clamped instead of gamut mapped.
     */
    private static final double CLIP_THRESHOLD = 0.01;

    // CHAIN CACHE
    private static final ThreadLocal<ChainCache> cache = new ThreadLocal<>();

    // Verified gamut mapping anchor of each step, kept apart from the chain so a new pair keeps them
    private static final ThreadLocal<VerifiedAnchors> anchors = ThreadLocal.withInitial(VerifiedAnchors::new);

    private ColorConverter() {}

    /**
     * Resolves and caches the conversion chains for a pair of color spaces.
     * The cache is direction-agnostic: A-to-B and B-to-A reuse the same entry.
     * Callers pick the right chain for source/target via the space references.
     *
     * @param source origin color space
     * @param target destination color space
     * @return cached chain data
     */
    private static ChainCache resolveChains(ColorSpace source, ColorSpace target) {
        ChainCache c = cache.get();

        if (c != null) {
            // Cache hit if the pair matches in either direction
            if ((c.spaceA == source && c.spaceB == target) || (c.spaceA == target && c.spaceB == source)) {
                return c;
            }
        }

        // Cache miss: build ancestor chains from each space up to their root
        c = new ChainCache();
        c.spaceA = source;
        c.spaceB = target;
        c.chainA = buildChain(source);
        c.chainB = buildChain(target);

        // Find the LCA: first space in chainB that also appears in chainA
        Set<ColorSpace> setA = new HashSet<>(c.chainA);

        for (int i = 0; i < c.chainB.size(); i++) {
            if (setA.contains(c.chainB.get(i))) {
                // Store the LCA index in both chains for direction-agnostic lookup
                c.lcaInB = i;
                c.lcaInA = c.chainA.indexOf(c.chainB.get(i));

                break;
            }
        }

        c.checkedAToB = checkedSteps(c.chainA, c.lcaInA, c.chainB, c.lcaInB);
        c.checkedBToA = checkedSteps(c.chainB, c.lcaInB, c.chainA, c.lcaInA);
        cache.set(c);

        return c;
    }

    /**
     * Whether the bound of each step of a path applies. The path goes from
     * the source up to the LCA, then down to the target; position k is the
     * k-th space on it, the source at 0. A step into a space that is not
     * bounded always applies; a step into a bounded space applies when
     * every later space is bounded or every earlier space, the source
     * included, is bounded.
     *
     * @param srcChain source ancestor chain (source to root)
     * @param srcLca index of the LCA in the source chain
     * @param tgtChain target ancestor chain (target to root)
     * @param tgtLca index of the LCA in the target chain
     * @return per position of the path, whether the step that produces it
     *         is checked; position 0 (the source) is false
     */
    private static boolean[] checkedSteps(List<ColorSpace> srcChain, int srcLca, List<ColorSpace> tgtChain, int tgtLca) {
        int length = srcLca + tgtLca + 1;
        ColorSpace[] path = new ColorSpace[length];

        for (int k = 0; k <= srcLca; k++) {
            path[k] = srcChain.get(k);
        }

        for (int k = 1; k <= tgtLca; k++) {
            path[srcLca + k] = tgtChain.get(tgtLca - k);
        }

        boolean[] checked = new boolean[length];
        boolean laterBounded = true;

        // From the target back: a step is checked while every later space is bounded
        for (int k = length - 1; k >= 1; k--) {
            boolean bounded = path[k].isBounded();
            checked[k] = !bounded || laterBounded;
            laterBounded = laterBounded && bounded;
        }

        boolean earlierBounded = path[0].isBounded();

        // From the source on: a step is also checked while every earlier space is bounded
        for (int k = 1; k < length; k++) {
            checked[k] = checked[k] || earlierBounded;
            earlierBounded = earlierBounded && path[k].isBounded();
        }

        return checked;
    }

    /**
     * Converts raw values from one color space to another.
     * Checks gamut at every step whose bound applies (see the class
     * description), during both walk-up and walk-down.
     *
     * A step that produces a non-finite value (NaN or infinity) skips gamut
     * handling, so no color is invented for it, and the result is NaN in
     * every channel. Non-finite input gives that result. Finite input gives
     * it when a step documents NaN outside its model's domain; any other
     * non-finite step result from finite input is a defect and throws.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return values in target's native units
     * @throws ArithmeticException if a step turns finite input into a
     *         non-finite result other than NaN in every channel
     */
    public static double[] convert(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return isFinite(raw) ? raw.clone() : allNaN(raw.length);
        }

        ChainCache c = resolveChains(source, target);

        // Resolve which chain is source and which is target
        boolean forward = (c.spaceA == source);
        List<ColorSpace> srcChain = forward ? c.chainA : c.chainB;
        List<ColorSpace> tgtChain = forward ? c.chainB : c.chainA;
        int lcaIndex = forward ? c.lcaInB : c.lcaInA;
        int srcLca = forward ? c.lcaInA : c.lcaInB;
        boolean[] checked = forward ? c.checkedAToB : c.checkedBToA;

        double[] current = raw.clone();

        // First step that turned finite values into a non-finite result no rule explains
        String badStep = null;

        // Walk source up to LCA via toParent(), checking gamut at each step whose bound applies
        for (int i = 0; i < srcChain.size(); i++) {
            ColorSpace cs = srcChain.get(i);

            // Stop when we reach the LCA (shared ancestor of both chains)
            if (cs == tgtChain.get(lcaIndex)) {
                break;
            }

            ColorSpace parent = cs.parentSpace();
            double[] childValues = current;
            current = cs.toParent(current);

            if (!isFinite(current)) {
                // No color is nearest to NaN or infinity: skip gamut handling
                if (badStep == null && isFinite(childValues) && !isAllNaN(current)) {
                    badStep = cs.displayName() + ".toParent()";
                }
            } else if (checked[i + 1] && !parent.isWithinBounds(current, GAMUT_EPSILON, 0.0)) {
                // Large overshoot on a fully bounded space: bisection gamut mapping
                if (parent.isBounded() && !nearlyInGamut(parent, current)) {
                    current = mapUp(cs, childValues);
                } else {
                    // Small overshoot or partially bounded: clamp/wrap
                    current = parent.clipToBounds(current);
                }
            }
        }

        // Walk LCA down to target via fromParent(), checking gamut at each step whose bound applies
        for (int i = lcaIndex - 1; i >= 0; i--) {
            ColorSpace child = tgtChain.get(i);
            double[] parentValues = current;
            current = child.fromParent(parentValues);

            if (!isFinite(current)) {
                // No color is nearest to NaN or infinity: skip gamut handling
                if (badStep == null && isFinite(parentValues) && !isAllNaN(current)) {
                    badStep = child.displayName() + ".fromParent()";
                }
            } else if (checked[srcLca + lcaIndex - i] && !child.isWithinBounds(current, GAMUT_EPSILON, 0.0)) {
                // Large overshoot on a fully bounded space: bisection gamut mapping
                if (child.isBounded() && !nearlyInGamut(child, current)) {
                    // Anchor chosen and checked only the first time this step is mapped
                    VerifiedAnchors verified = anchors.get();
                    double[] anchor = verified.downAnchor(child);

                    if (anchor == null) {
                        anchor = GamutMapper.anchor(child.parentSpace(), child);
                        verified.putDown(child, anchor);
                    }

                    // With a radial channel, the anchor at the input's hue is achromatic: checked once
                    ColorSpace stepSource = child.parentSpace();
                    Boolean achromatic = null;

                    if (stepSource.hasRadialChannel()) {
                        achromatic = verified.downAchromatic(child);

                        if (achromatic == null) {
                            achromatic = GamutMapper.achromaticAnchorInside(stepSource, child, anchor);
                            verified.putDownAchromatic(child, achromatic);
                        }
                    }

                    current = GamutMapper.map(parentValues, stepSource, child, anchor, achromatic);
                } else {
                    // Small overshoot or partially bounded: clamp/wrap
                    current = child.clipToBounds(current);
                }
            }
        }

        // Non-finite output from finite input that no documented rule explains is a defect of a space
        if (badStep != null && !isFinite(current)) {
            throw new ArithmeticException("Non-finite value in result of " + source.displayName() + " -> "
                + target.displayName() + " (first produced by " + badStep + ", chain: "
                + describeChain(srcChain, tgtChain, lcaIndex) + ")");
        }

        return isFinite(raw) && isFinite(current) ? current : allNaN(current.length);
    }

    /**
     * Maps raw values of a space to its parent, inside the parent's bounds:
     * the step to the parent as {@link #convert(ColorSpace, ColorSpace, double[])}
     * maps it when the overshoot is large, with the same verified anchor
     * and achromatic check, bisecting in this space so that a hue channel
     * keeps its value. Values whose conversion is already within the
     * parent's bounds (with the conversions' tolerance of 1e-6 per channel)
     * are converted without mapping; a small overshoot is mapped too, not
     * clamped. Non-finite input is converted without mapping.
     *
     * @param space color space of the values
     * @param raw values in the space's native units
     * @return values in the parent's native units, within its bounds for
     *         finite input
     * @throws IllegalArgumentException if the space has no parent or its
     *         parent is not bounded
     */
    public static double[] mapToParent(ColorSpace space, double[] raw) {
        ColorSpace parent = space.parentSpace();

        if (parent == null || !parent.isBounded()) {
            throw new IllegalArgumentException(space.displayName() + " has no bounded parent to map into");
        }

        double[] converted = space.toParent(raw);

        if (!isFinite(raw) || parent.isWithinBounds(converted, GAMUT_EPSILON, 0.0)) {
            return converted;
        }

        return mapUp(space, raw);
    }

    /**
     * Gamut maps the step from a space to its bounded parent. The anchor is
     * chosen and checked only the first time the step is mapped, and with a
     * radial channel so is whether the achromatic anchor at the input's hue
     * is inside.
     *
     * @param space color space of the values
     * @param values values in the space, outside the parent's bounds once converted
     * @return values in the parent, within its bounds
     */
    private static double[] mapUp(ColorSpace space, double[] values) {
        ColorSpace parent = space.parentSpace();
        VerifiedAnchors verified = anchors.get();
        double[] anchor = verified.upAnchor(space);

        if (anchor == null) {
            anchor = GamutMapper.anchor(space, parent);
            verified.putUp(space, anchor);
        }

        Boolean achromatic = null;

        if (space.hasRadialChannel()) {
            achromatic = verified.upAchromatic(space);

            if (achromatic == null) {
                achromatic = GamutMapper.achromaticAnchorInside(space, parent, anchor);
                verified.putUpAchromatic(space, achromatic);
            }
        }

        return GamutMapper.map(values, space, parent, anchor, achromatic);
    }

    /**
     * @param values values to test
     * @return true if every value is NaN
     */
    private static boolean isAllNaN(double[] values) {
        for (double v : values) {
            if (!Double.isNaN(v)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Result of a conversion with no color: NaN in every channel.
     *
     * @param count number of channels
     * @return a new array of NaN
     */
    private static double[] allNaN(int count) {
        double[] nan = new double[count];
        Arrays.fill(nan, Double.NaN);

        return nan;
    }

    /**
     * Tests whether every value is finite (neither NaN nor infinite).
     *
     * @param values values to test
     * @return true if all values are finite
     */
    static boolean isFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Describes the conversion path from source up to the LCA and down to
     * the target, for error messages.
     *
     * @param srcChain source ancestor chain (source to root)
     * @param tgtChain target ancestor chain (target to root)
     * @param lcaIndex index of the LCA in the target chain
     * @return path such as "HSB -> BT.709 Linear -> CIE XYZ D65 -> Oklab"
     */
    private static String describeChain(List<ColorSpace> srcChain, List<ColorSpace> tgtChain, int lcaIndex) {
        ColorSpace lca = tgtChain.get(lcaIndex);
        StringBuilder sb = new StringBuilder();

        // Walk up from source to LCA (inclusive)
        for (ColorSpace cs : srcChain) {
            if (sb.length() > 0) {
                sb.append(" -> ");
            }

            sb.append(cs.displayName());

            if (cs == lca) {
                break;
            }
        }

        // Walk down from LCA to target
        for (int i = lcaIndex - 1; i >= 0; i--) {
            sb.append(" -> ").append(tgtChain.get(i).displayName());
        }

        return sb.toString();
    }

    /**
     * Pure mathematical conversion without gamut mapping.
     * Walks up from source to LCA, then down from LCA to target.
     * Values may fall outside the target's channel bounds. A result that is
     * not finite (non-finite input, or a step outside its model's domain) is
     * NaN in every channel, as in
     * {@link #convert(ColorSpace, ColorSpace, double[])}; no exception is
     * thrown.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return values in target's native units (may be out of gamut)
     */
    public static double[] convertRaw(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return isFinite(raw) ? raw.clone() : allNaN(raw.length);
        }

        ChainCache c = resolveChains(source, target);

        // Resolve which chain is source and which is target
        boolean forward = (c.spaceA == source);
        List<ColorSpace> srcChain = forward ? c.chainA : c.chainB;
        List<ColorSpace> tgtChain = forward ? c.chainB : c.chainA;
        int lcaIndex = forward ? c.lcaInB : c.lcaInA;

        double[] current = raw.clone();

        // Walk source up to LCA
        for (ColorSpace cs : srcChain) {
            if (cs == tgtChain.get(lcaIndex)) {
                break;
            }

            current = cs.toParent(current);
        }

        // Walk LCA down to target
        for (int i = lcaIndex - 1; i >= 0; i--) {
            current = tgtChain.get(i).fromParent(current);
        }

        return isFinite(raw) && isFinite(current) ? current : allNaN(current.length);
    }

    /**
     * Tests whether raw values are only slightly outside the space's bounds.
     * Returns true if every bounded channel's overshoot is within
     * {@link #CLIP_THRESHOLD} of the channel's range.
     *
     * @param space color space
     * @param raw values in the space's native units
     * @return true if all overshoots are below the clip threshold
     */
    private static boolean nearlyInGamut(ColorSpace space, double[] raw) {
        return space.isWithinBounds(raw, 0.0, CLIP_THRESHOLD);
    }

    /**
     * Builds the ancestor chain from a space up to its root.
     *
     * @param cs starting color space
     * @return list from cs to root (inclusive)
     */
    private static List<ColorSpace> buildChain(ColorSpace cs) {
        List<ColorSpace> chain = new ArrayList<>();

        while (cs != null) {
            chain.add(cs);
            cs = cs.parentSpace();
        }

        return chain;
    }
}
