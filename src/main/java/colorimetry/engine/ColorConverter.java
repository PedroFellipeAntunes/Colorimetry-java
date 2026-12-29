package colorimetry.engine;

import colorimetry.ColorSpace;
import colorimetry.Preconditions;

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
 * every value outside the bounds by more than {@link #GAMUT_TOLERANCE} of
 * each channel's range is gamut mapped via binary search, which keeps the
 * hue; there is no clamp of small overshoots. A step that amplifies an
 * overshoot left within the tolerance of a space that is not snapped (see
 * below), such as a transfer curve's slope near 0 or a saturation's
 * division by a small value, can carry it past the tolerance of the next
 * space, where it is mapped. For partially bounded spaces, out-of-range
 * channels are clamped or wrapped.
 *
 * In a fully bounded space, every bounded channel other than the hue that
 * a checked step leaves within {@link #GAMUT_TOLERANCE} of a bound, on
 * either side, is set to the bound before the next step. Float noise
 * around a bound (sRGB red is -3.4e-15 off the green bound, on 0 to 255, of Adobe
 * RGB (1998) Linear) would otherwise pass the check and be amplified by a
 * later transfer curve whose slope is steep near 0, then gamut mapped.
 * Partially bounded spaces are not snapped: their bounded channels are
 * lightness-like, and a lightness near 0 is a real color.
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
 * Chain resolution is cached per thread, for up to 16 pairs of spaces in
 * either direction. A conversion checks the pair of the last conversion
 * first, then the thread's other cached pairs; a pair found in either
 * skips chain building entirely. A new pair is built and cached, and past
 * 16 pairs the least recently used one is evicted.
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
    /**
     * Tolerance of the gamut checks, as a fraction of each channel's range:
     * a value counts as within a bounded channel when it is outside the
     * bounds by at most 1e-8 of the channel's range (2.55e-6 on a 0 to 255
     * channel, 1e-6 on 0 to 100, 3.6e-6 on a hue of 0 to 360). Pass it as
     * the rangeTolerance of
     * {@link colorimetry.ColorSpace#isWithinBounds(double[], double, double)},
     * {@link colorimetry.ColorSpace#isWithinGamut(double[], double, double)}
     * and
     * {@link colorimetry.ColorSpace#isWithinParentGamut(double[], double, double)},
     * with an absoluteTolerance of 0, to check as the conversions and
     * validation do.
     */
    public static final double GAMUT_TOLERANCE = 1e-8;

    // CHAIN CACHE: the pair of the last conversion, checked first, then the other cached pairs
    private static final ThreadLocal<ChainCache> lastUsed = new ThreadLocal<>();
    private static final ThreadLocal<ChainCacheState> cache = ThreadLocal.withInitial(ChainCacheState::new);

    // Verified gamut mapping anchor of each step, kept apart from the chain so a new pair keeps them
    private static final ThreadLocal<VerifiedAnchors> anchors = ThreadLocal.withInitial(VerifiedAnchors::new);

    private ColorConverter() {}

    /**
     * @return the number of pairs in this thread's chain cache map, for tests
     */
    static int cachedPairCount() {
        return cache.get().pairs.size();
    }

    /**
     * Resolves and caches the conversion chains for a pair of color spaces.
     * The cache is direction-agnostic: A-to-B and B-to-A reuse the same entry.
     * Callers pick the right chain for source/target via the space references.
     * The last used pair is checked first, then the thread's map of up to
     * {@link ChainCacheMap#MAX_PAIRS} pairs; a new pair evicts the least
     * recently used one.
     *
     * @param source origin color space
     * @param target destination color space
     * @return cached chain data
     */
    private static ChainCache resolveChains(ColorSpace source, ColorSpace target) {
        ChainCache c = lastUsed.get();

        // The last used pair first, matched in either direction
        if (c != null && ((c.spaceA == source && c.spaceB == target) || (c.spaceA == target && c.spaceB == source))) {
            return c;
        }

        return lookUpOrBuild(source, target);
    }

    /**
     * Finds a pair in this thread's chain cache map, or builds and caches
     * it, evicting the least recently used pair past
     * {@link ChainCacheMap#MAX_PAIRS}. Either way the pair becomes the last
     * used. Kept apart from {@link #resolveChains} so the check of the last
     * used pair stays small.
     *
     * @param source origin color space
     * @param target destination color space
     * @return cached chain data
     */
    private static ChainCache lookUpOrBuild(ColorSpace source, ColorSpace target) {
        // The other cached pairs; a hit becomes the most recently used
        ChainCacheState state = cache.get();
        state.probe.set(source, target);
        ChainCache c = state.pairs.get(state.probe);
        state.probe.set(null, null);

        if (c != null) {
            lastUsed.set(c);

            return c;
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

        ColorSpace[] pathAToB = path(c.chainA, c.lcaInA, c.chainB, c.lcaInB);
        ColorSpace[] pathBToA = path(c.chainB, c.lcaInB, c.chainA, c.lcaInA);
        c.checkedAToB = checkedSteps(pathAToB);
        c.checkedBToA = checkedSteps(pathBToA);
        c.snapAToB = snapSteps(pathAToB, c.checkedAToB);
        c.snapBToA = snapSteps(pathBToA, c.checkedBToA);
        state.pairs.put(new ChainCacheKey(source, target), c);
        lastUsed.set(c);

        return c;
    }

    /**
     * The path from the source up to the LCA, then down to the target;
     * position k is the k-th space on it, the source at 0.
     *
     * @param srcChain source ancestor chain (source to root)
     * @param srcLca index of the LCA in the source chain
     * @param tgtChain target ancestor chain (target to root)
     * @param tgtLca index of the LCA in the target chain
     * @return the spaces of the path
     */
    private static ColorSpace[] path(List<ColorSpace> srcChain, int srcLca, List<ColorSpace> tgtChain, int tgtLca) {
        ColorSpace[] path = new ColorSpace[srcLca + tgtLca + 1];

        for (int k = 0; k <= srcLca; k++) {
            path[k] = srcChain.get(k);
        }

        for (int k = 1; k <= tgtLca; k++) {
            path[srcLca + k] = tgtChain.get(tgtLca - k);
        }

        return path;
    }

    /**
     * Whether the bound of each step of a path applies. A step into a space
     * that is not bounded always applies; a step into a bounded space
     * applies when every later space is bounded or every earlier space, the
     * source included, is bounded.
     *
     * @param path spaces of the path, source first
     * @return per position of the path, whether the step that produces it
     *         is checked; position 0 (the source) is false
     */
    private static boolean[] checkedSteps(ColorSpace[] path) {
        int length = path.length;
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
     * The snap onto the bounds of each checked step of a path.
     *
     * @param path spaces of the path, source first
     * @param checked per position, whether the step that produces it is checked
     * @return per position, the snap limits of a checked step into a fully
     *         bounded space, otherwise null
     */
    private static SnapLimits[] snapSteps(ColorSpace[] path, boolean[] checked) {
        SnapLimits[] snaps = new SnapLimits[path.length];

        for (int k = 1; k < path.length; k++) {
            snaps[k] = checked[k] ? SnapLimits.of(path[k]) : null;
        }

        return snaps;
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
     * @throws IllegalArgumentException if source, target or raw is null, or
     *         raw does not hold one value per channel of source
     */
    public static double[] convert(ColorSpace source, ColorSpace target, double[] raw) {
        requireArguments(source, target, raw);

        return walk(source, target, raw, true);
    }

    /**
     * The checks of the public entry points, which hold in every
     * validation mode.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @throws IllegalArgumentException if source, target or raw is null, or
     *         raw does not hold one value per channel of source
     */
    private static void requireArguments(ColorSpace source, ColorSpace target, double[] raw) {
        Preconditions.requireNonNull(source, "source");
        Preconditions.requireNonNull(target, "target");
        Preconditions.requireLength(raw, source.componentCount(), "raw");
    }

    /**
     * Converts raw values as {@link #convert(ColorSpace, ColorSpace, double[])}
     * does, with the same steps whose bound applies and the same snap, but
     * returns null instead of mapping: when a checked step into a fully
     * bounded space leaves a value outside its bounds by more than the
     * tolerance, or a checked step into a partially bounded space leaves a
     * value outside its bounds, where convert would clamp or wrap it. A
     * result that is not null is the result of convert, bit for bit, and is
     * inside the bounds of every space whose bound applies, the target
     * included. As in convert, the source's own values are not checked:
     * from a source to itself the values are returned as they are, and on a
     * path that only goes down from the source an input outside the
     * source's gamut can give values inside the target's bounds but outside
     * its parent's gamut. Non-finite input, or a step that documents NaN,
     * gives NaN in every channel, as in convert.
     *
     * One walk replaces a {@link #convertRaw(ColorSpace, ColorSpace, double[])}
     * and a gamut check followed by convert.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return values in target's native units, or null if convert would map
     *         or clip at a step
     * @throws ArithmeticException if a step turns finite input into a
     *         non-finite result other than NaN in every channel
     * @throws IllegalArgumentException if source, target or raw is null, or
     *         raw does not hold one value per channel of source
     */
    public static double[] convertIfInGamut(ColorSpace source, ColorSpace target, double[] raw) {
        requireArguments(source, target, raw);

        return walk(source, target, raw, false);
    }

    /**
     * The walk of {@link #convert(ColorSpace, ColorSpace, double[])} and
     * {@link #convertIfInGamut(ColorSpace, ColorSpace, double[])}.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @param mapping true to map or clip a step outside its bounds, false to
     *        return null there
     * @return values in target's native units, or null
     */
    private static double[] walk(ColorSpace source, ColorSpace target, double[] raw, boolean mapping) {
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
        SnapLimits[] snaps = forward ? c.snapAToB : c.snapBToA;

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
            } else if (checked[i + 1]) {
                SnapLimits snap = snaps[i + 1];

                if (snap != null) {
                    // Fully bounded: checked and snapped in place in one pass (the step's result is a new array); outside, bisection gamut mapping
                    if (!snap.checkAndSnap(current)) {
                        if (!mapping) {
                            return null;
                        }

                        current = snap.apply(mapUp(cs, childValues));
                    }
                } else if (!parent.isWithinBounds(current, 0.0, GAMUT_TOLERANCE)) {
                    if (!mapping) {
                        return null;
                    }

                    // Partially bounded: clamp/wrap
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
            } else if (checked[srcLca + lcaIndex - i]) {
                SnapLimits snap = snaps[srcLca + lcaIndex - i];

                if (snap != null) {
                    // Fully bounded: checked and snapped in place in one pass (the step's result is a new array); outside, bisection gamut mapping
                    if (!snap.checkAndSnap(current)) {
                        if (!mapping) {
                            return null;
                        }

                        current = snap.apply(mapDown(child, parentValues));
                    }
                } else if (!child.isWithinBounds(current, 0.0, GAMUT_TOLERANCE)) {
                    if (!mapping) {
                        return null;
                    }

                    // Partially bounded: clamp/wrap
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
     * maps it, with the same verified anchor and achromatic check,
     * bisecting in this space so that a hue channel keeps its value. Values
     * whose conversion is already within the parent's bounds (with the
     * conversions' tolerance, {@link #GAMUT_TOLERANCE} of each channel's
     * range) are converted without
     * mapping. Non-finite input is converted without mapping. As in a
     * conversion, every bounded channel other than the hue within the
     * tolerance of a bound is then set to the bound.
     *
     * @param space color space of the values
     * @param raw values in the space's native units
     * @return values in the parent's native units, within its bounds for
     *         finite input
     * @throws IllegalArgumentException if space or raw is null, raw does not
     *         hold one value per channel of the space, or the space has no
     *         parent or its parent is not bounded
     */
    public static double[] mapToParent(ColorSpace space, double[] raw) {
        Preconditions.requireNonNull(space, "space");
        Preconditions.requireLength(raw, space.componentCount(), "raw");
        ColorSpace parent = space.parentSpace();

        if (parent == null || !parent.isBounded()) {
            throw new IllegalArgumentException(space.displayName() + " has no bounded parent to map into");
        }

        double[] converted = space.toParent(raw);

        if (!isFinite(raw)) {
            return converted;
        }

        // The step's result is a new array, so it is snapped in place; the caller's array is never written
        SnapLimits snap = SnapLimits.of(parent);

        return snap.checkAndSnap(converted) ? converted : snap.apply(mapUp(space, raw));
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
     * Gamut maps the step from a bounded space's parent down to the space,
     * bisecting in the parent. The anchor is chosen and checked only the
     * first time the step is mapped, and with a radial channel in the
     * parent so is whether the achromatic anchor at the input's hue is
     * inside.
     *
     * @param space bounded color space the values go down to
     * @param parentValues values in the space's parent, outside the space's
     *        bounds once converted
     * @return values in the space, within its bounds
     */
    private static double[] mapDown(ColorSpace space, double[] parentValues) {
        ColorSpace parent = space.parentSpace();
        VerifiedAnchors verified = anchors.get();
        double[] anchor = verified.downAnchor(space);

        if (anchor == null) {
            anchor = GamutMapper.anchor(parent, space);
            verified.putDown(space, anchor);
        }

        Boolean achromatic = null;

        if (parent.hasRadialChannel()) {
            achromatic = verified.downAchromatic(space);

            if (achromatic == null) {
                achromatic = GamutMapper.achromaticAnchorInside(parent, space, anchor);
                verified.putDownAchromatic(space, achromatic);
            }
        }

        return GamutMapper.map(parentValues, parent, space, anchor, achromatic);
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
     * @throws IllegalArgumentException if source, target or raw is null, or
     *         raw does not hold one value per channel of source
     */
    public static double[] convertRaw(ColorSpace source, ColorSpace target, double[] raw) {
        requireArguments(source, target, raw);

        return convertRawUnchecked(source, target, raw);
    }

    /**
     * {@link #convertRaw(ColorSpace, ColorSpace, double[])} without the
     * checks of its arguments, for code that has already checked them: the
     * library's measures, harmonies and gamut mapping call it after their
     * own checks, the mapping in its bisection loop. source and target must
     * not be null, and raw must hold one value per channel of source; other
     * input gives an undefined result or an unchecked exception.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units, one per channel
     * @return values in target's native units (may be out of gamut)
     */
    public static double[] convertRawUnchecked(ColorSpace source, ColorSpace target, double[] raw) {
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
