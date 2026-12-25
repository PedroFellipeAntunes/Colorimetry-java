package colorimetry.spaces.cie;

import colorimetry.types.XyzLike;

import java.lang.ref.WeakReference;

/**
 * One entry of {@link SrgbCubeExtent}'s cache: the extents measured for a
 * space kind on one parent XYZ space, which it holds weakly so that a
 * parent the user drops is not retained.
 */
final class CachedExtent {
    private final int kind;
    private final WeakReference<XyzLike> parent;
    private final double[] extent;

    /**
     * @param kind 0 for CIE Lab, 1 for CIE Luv
     * @param parent the parent XYZ space, held weakly
     * @param extent the measured extents
     */
    CachedExtent(int kind, XyzLike parent, double[] extent) {
        this.kind = kind;
        this.parent = new WeakReference<>(parent);
        this.extent = extent;
    }

    /**
     * @param kind space kind
     * @param space parent XYZ space
     * @return true if this entry is for that kind and that very instance
     */
    boolean isFor(int kind, XyzLike space) {
        return this.kind == kind && parent.get() == space;
    }

    /**
     * @return true if the parent was collected
     */
    boolean isCleared() {
        return parent.get() == null;
    }

    /**
     * @return a copy of the measured extents
     */
    double[] extent() {
        return extent.clone();
    }
}
