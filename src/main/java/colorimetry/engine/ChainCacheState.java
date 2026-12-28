package colorimetry.engine;

/**
 * The chain cache map of one thread (see {@link ColorConverter}), with up
 * to {@link ChainCacheMap#MAX_PAIRS} pairs, and its lookup key. The last
 * used entry is kept apart, in its own thread-local, so the hit on it
 * reads one thread-local and the entry, as with a single cached pair.
 */
final class ChainCacheState {
    // Every cached pair of this thread, the last used one included
    final ChainCacheMap pairs = new ChainCacheMap();

    // Set before each lookup in pairs, so a lookup allocates no key
    final ChainCacheKey probe = new ChainCacheKey(null, null);
}
