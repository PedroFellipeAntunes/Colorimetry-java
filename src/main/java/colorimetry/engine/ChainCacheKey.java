package colorimetry.engine;

import colorimetry.ColorSpace;

/**
 * Key of a {@link ChainCache} in a {@link ChainCacheMap}: a pair of color
 * spaces, compared by reference and in either direction, so (A, B) equals
 * (B, A). The hash is symmetric for the same reason: the sum of the
 * identity hashes of both spaces.
 *
 * A key stored in the map is never changed. The per-thread state keeps one
 * more key that it sets before each lookup, so a lookup allocates nothing.
 */
final class ChainCacheKey {
    private ColorSpace spaceA;
    private ColorSpace spaceB;

    /**
     * @param spaceA one space of the pair
     * @param spaceB the other space of the pair
     */
    ChainCacheKey(ColorSpace spaceA, ColorSpace spaceB) {
        set(spaceA, spaceB);
    }

    /**
     * Sets the pair, for the lookup key only.
     *
     * @param spaceA one space of the pair
     * @param spaceB the other space of the pair
     */
    void set(ColorSpace spaceA, ColorSpace spaceB) {
        this.spaceA = spaceA;
        this.spaceB = spaceB;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof ChainCacheKey)) {
            return false;
        }

        ChainCacheKey key = (ChainCacheKey) other;

        return (spaceA == key.spaceA && spaceB == key.spaceB) || (spaceA == key.spaceB && spaceB == key.spaceA);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(spaceA) + System.identityHashCode(spaceB);
    }
}
