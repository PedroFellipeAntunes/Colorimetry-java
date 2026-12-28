package colorimetry.engine;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The chain caches of one thread, in access order, holding at most
 * {@link #MAX_PAIRS} pairs: past it, the least recently used pair is
 * evicted.
 */
final class ChainCacheMap extends LinkedHashMap<ChainCacheKey, ChainCache> {
    private static final long serialVersionUID = 1L;

    /**
     * Pairs of spaces kept per thread. The pairs are not fixed, since users
     * create spaces at runtime (Hsb.of(parent), user whites): an unbounded
     * map would grow without end and keep every space it holds alive.
     */
    static final int MAX_PAIRS = 16;

    ChainCacheMap() {
        // Room for MAX_PAIRS + 1 entries (the one about to be evicted) without a resize
        super(32, 0.75f, true);
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<ChainCacheKey, ChainCache> eldest) {
        return size() > MAX_PAIRS;
    }
}
