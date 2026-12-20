package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Color space conversion engine. Walks the parent hierarchy to find the
 * Lowest Common Ancestor (LCA) between two spaces. Since all spaces descend
 * from Xyz, every pair always has an LCA.
 *
 * Both the walk-up and walk-down are checked for gamut violations at every
 * step. For fully bounded spaces (isBounded = true), significant violations
 * trigger gamut mapping via binary search. For partially bounded spaces,
 * out-of-range channels are clamped or wrapped.
 *
 * Chain resolution is cached per thread. Repeated conversions between the
 * same pair of spaces skip chain building entirely.
 *
 * NaN produced by a conversion step is tolerated while gamut mapping can
 * still recover from it. If NaN reaches the final result, an
 * {@link ArithmeticException} is thrown naming the step that produced it and
 * the full conversion chain.
 */
public final class ColorConverter {
    /** Tolerance for the in-gamut check (absolute, per channel). */
    private static final double GAMUT_EPSILON = 1e-6;

    /**
     * Maximum overshoot (as fraction of channel range) that is treated as
     * floating point noise and clamped instead of gamut mapped.
     */
    private static final double CLIP_THRESHOLD = 0.01;

    // CHAIN CACHE
    private static final ThreadLocal<ChainCache> cache = new ThreadLocal<>();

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

        cache.set(c);

        return c;
    }

    /**
     * Converts raw values from one color space to another.
     * Checks gamut at every step during both walk-up and walk-down.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return values in target's native units
     * @throws ArithmeticException if the result contains NaN
     */
    public static double[] convert(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return raw.clone();
        }

        ChainCache c = resolveChains(source, target);

        // Resolve which chain is source and which is target
        boolean forward = (c.spaceA == source);
        List<ColorSpace> srcChain = forward ? c.chainA : c.chainB;
        List<ColorSpace> tgtChain = forward ? c.chainB : c.chainA;
        int lcaIndex = forward ? c.lcaInB : c.lcaInA;

        double[] current = raw.clone();

        // First step that produced NaN, reported only if NaN reaches the result
        String nanStep = null;

        // Walk source up to LCA via toParent(), checking gamut at each step
        for (ColorSpace cs : srcChain) {
            // Stop when we reach the LCA (shared ancestor of both chains)
            if (cs == tgtChain.get(lcaIndex)) {
                break;
            }

            ColorSpace parent = cs.parentSpace();
            double[] childValues = current;
            current = cs.toParent(current);

            if (nanStep == null && hasNaN(current)) {
                nanStep = cs.displayName() + ".toParent()";
            }

            if (!inGamut(parent, current)) {
                // Large overshoot on a fully bounded space: bisection gamut mapping
                if (parent.isBounded() && !nearlyInGamut(parent, current)) {
                    current = GamutMapper.map(childValues, cs, parent);
                } else {
                    // Small overshoot or partially bounded: clamp/wrap
                    current = clip(parent, current);
                }
            }
        }

        // Walk LCA down to target via fromParent(), checking gamut at each step
        for (int i = lcaIndex - 1; i >= 0; i--) {
            ColorSpace child = tgtChain.get(i);
            double[] parentValues = current;
            current = child.fromParent(parentValues);

            if (nanStep == null && hasNaN(current)) {
                nanStep = child.displayName() + ".fromParent()";
            }

            if (!inGamut(child, current)) {
                // Large overshoot on a fully bounded space: bisection gamut mapping
                if (child.isBounded() && !nearlyInGamut(child, current)) {
                    current = GamutMapper.map(parentValues, child.parentSpace(), child);
                } else {
                    // Small overshoot or partially bounded: clamp/wrap
                    current = clip(child, current);
                }
            }
        }

        if (hasNaN(current)) {
            String step = nanStep != null ? nanStep : "input";

            throw new ArithmeticException("NaN in result of " + source.displayName() + " -> " + target.displayName()
                + " (first produced by " + step + ", chain: " + describeChain(srcChain, tgtChain, lcaIndex) + ")");
        }

        return current;
    }

    /**
     * Tests whether any value is NaN.
     *
     * @param values values to test
     * @return true if at least one value is NaN
     */
    private static boolean hasNaN(double[] values) {
        for (double v : values) {
            if (Double.isNaN(v)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Describes the conversion path from source up to the LCA and down to
     * the target, for error messages.
     *
     * @param srcChain source ancestor chain (source to root)
     * @param tgtChain target ancestor chain (target to root)
     * @param lcaIndex index of the LCA in the target chain
     * @return path such as "HSB -> BT.709 Linear -> CIE XYZ D65 -> OK Lab"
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
     * Values may fall outside the target's channel bounds.
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return values in target's native units (may be out of gamut)
     */
    public static double[] convertRaw(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return raw.clone();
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

        return current;
    }

    /**
     * Tests whether raw values are within the space's channel bounds.
     * Only checks channels marked as bounded. NaN is treated as out of gamut.
     *
     * @param space color space
     * @param raw values in the space's native units
     * @return true if all bounded channels are within [min, max]
     */
    public static boolean inGamut(ColorSpace space, double[] raw) {
        for (int i = 0; i < space.componentCount(); i++) {
            if (Double.isNaN(raw[i])) {
                return false;
            }

            if (space.isChannelBounded(i)) {
                if (raw[i] < space.componentMin(i) - GAMUT_EPSILON || raw[i] > space.componentMax(i) + GAMUT_EPSILON) {
                    return false;
                }
            }
        }

        return true;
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
        for (int i = 0; i < space.componentCount(); i++) {
            if (Double.isNaN(raw[i])) {
                return false;
            }

            if (space.isChannelBounded(i)) {
                double range = space.componentMax(i) - space.componentMin(i);
                double tolerance = range * CLIP_THRESHOLD;

                if (raw[i] < space.componentMin(i) - tolerance || raw[i] > space.componentMax(i) + tolerance) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Constrains raw values to the space's channel bounds.
     * Bounded channels are clamped to [min, max]. For cylindrical spaces,
     * the hue channel is wrapped instead of clamped.
     *
     * @param space color space
     * @param raw values in the space's native units
     * @return constrained values
     */
    public static double[] clip(ColorSpace space, double[] raw) {
        double[] result = raw.clone();
        int hueIdx = space.isCylindrical() ? space.hueChannel() : -1;

        for (int i = 0; i < space.componentCount(); i++) {
            if (space.isChannelBounded(i)) {
                if (i == hueIdx) {
                    // Hue is angular: wrap around instead of clamping
                    result[i] = ColorSpace.wrap(result[i], space.componentMax(i));
                } else {
                    result[i] = ColorSpace.clamp(result[i], space.componentMin(i), space.componentMax(i));
                }
            }
        }

        return result;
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