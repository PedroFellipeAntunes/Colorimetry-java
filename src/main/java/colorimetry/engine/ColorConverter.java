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
     * Resolves and caches the conversion chains and LCA index for a
     * source-target pair. Skips resolution if the pair matches the cache.
     *
     * @param source origin color space
     * @param target destination color space
     * @return cached chain data
     */
    private static ChainCache resolveChains(ColorSpace source, ColorSpace target) {
        ChainCache c = cache.get();

        if (c != null && c.source == source && c.target == target) {
            return c;
        }

        c = new ChainCache();
        c.source = source;
        c.target = target;
        c.sourceChain = buildChain(source);
        c.targetChain = buildChain(target);

        Set<ColorSpace> sourceSet = new HashSet<>(c.sourceChain);

        for (int i = 0; i < c.targetChain.size(); i++) {
            if (sourceSet.contains(c.targetChain.get(i))) {
                c.lcaIndex = i;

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
     */
    public static double[] convert(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return raw.clone();
        }

        ChainCache c = resolveChains(source, target);
        double[] current = raw.clone();

        // Walk source up to LCA via toParent(), checking gamut at each step
        for (ColorSpace cs : c.sourceChain) {
            if (cs == c.targetChain.get(c.lcaIndex)) {
                break;
            }

            ColorSpace parent = cs.parentSpace();
            double[] childValues = current;
            current = cs.toParent(current);

            if (!inGamut(parent, current)) {
                if (parent.isBounded() && !nearlyInGamut(parent, current)) {
                    current = GamutMapper.map(childValues, cs, parent);
                } else {
                    current = clip(parent, current);
                }
            }
        }

        // Walk LCA down to target via fromParent(), checking gamut at each step
        for (int i = c.lcaIndex - 1; i >= 0; i--) {
            ColorSpace child = c.targetChain.get(i);
            double[] parentValues = current;
            current = child.fromParent(parentValues);

            if (!inGamut(child, current)) {
                if (child.isBounded() && !nearlyInGamut(child, current)) {
                    current = GamutMapper.map(parentValues, child.parentSpace(), child);
                } else {
                    current = clip(child, current);
                }
            }
        }

        return current;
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
        double[] current = raw.clone();

        for (ColorSpace cs : c.sourceChain) {
            if (cs == c.targetChain.get(c.lcaIndex)) {
                break;
            }

            current = cs.toParent(current);
        }

        for (int i = c.lcaIndex - 1; i >= 0; i--) {
            current = c.targetChain.get(i).fromParent(current);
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