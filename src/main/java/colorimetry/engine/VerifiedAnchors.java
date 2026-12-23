package colorimetry.engine;

import colorimetry.ColorSpace;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Conversion steps whose gamut mapping anchor is known to be inside the
 * destination's gamut (see {@link GamutMapper}). A step is named by its child
 * space: up is the child's toParent, down its fromParent. Whether the anchor
 * is inside depends only on the step, so the record outlives any pair of
 * spaces being converted. Spaces are held weakly, so a space no longer used
 * elsewhere leaves the record.
 */
final class VerifiedAnchors {
    private final Set<ColorSpace> up = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<ColorSpace> down = Collections.newSetFromMap(new WeakHashMap<>());

    /**
     * @param child child space of the step
     * @return true if the anchor of child.toParent was verified
     */
    boolean isUpVerified(ColorSpace child) {
        return up.contains(child);
    }

    /**
     * @param child child space of the step
     * @return true if the anchor of child.fromParent was verified
     */
    boolean isDownVerified(ColorSpace child) {
        return down.contains(child);
    }

    /**
     * @param child child space whose toParent anchor was verified
     */
    void markUp(ColorSpace child) {
        up.add(child);
    }

    /**
     * @param child child space whose fromParent anchor was verified
     */
    void markDown(ColorSpace child) {
        down.add(child);
    }
}
