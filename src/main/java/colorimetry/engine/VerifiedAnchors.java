package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Gamut mapping anchors of conversion steps, each verified inside the
 * destination's gamut (see {@link GamutMapper}). A step is named by its
 * child space: up is the child's toParent, down its fromParent. The anchor
 * and whether it is inside depend only on the step, so the record outlives
 * any pair of spaces being converted. Spaces are held weakly, so a space no
 * longer used elsewhere leaves the record. A step with no anchor inside is
 * never recorded.
 */
final class VerifiedAnchors {
    private final Map<ColorSpace, double[]> up = new WeakHashMap<>();
    private final Map<ColorSpace, double[]> down = new WeakHashMap<>();

    /**
     * @param child child space of the step
     * @return the verified anchor of child.toParent, in the child's raw
     *         units, or null if not verified yet; not to be modified
     */
    double[] upAnchor(ColorSpace child) {
        return up.get(child);
    }

    /**
     * @param child child space of the step
     * @return the verified anchor of child.fromParent, in the parent's raw
     *         units, or null if not verified yet; not to be modified
     */
    double[] downAnchor(ColorSpace child) {
        return down.get(child);
    }

    /**
     * @param child child space whose toParent anchor was verified
     * @param anchor that anchor, in the child's raw units
     */
    void putUp(ColorSpace child, double[] anchor) {
        up.put(child, anchor);
    }

    /**
     * @param child child space whose fromParent anchor was verified
     * @param anchor that anchor, in the parent's raw units
     */
    void putDown(ColorSpace child, double[] anchor) {
        down.put(child, anchor);
    }
}
