package colorimetry.engine;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The per-thread chain cache of {@link ColorConverter}: it holds at most
 * {@link ChainCacheMap#MAX_PAIRS} pairs, and a pair evicted from it is built
 * again with the same result.
 */
class ChainCacheTests {
    @Test
    void evictedPairConvertsAsBefore() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        List<ColorSpace> targets = ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(s -> s != srgb).limit(ChainCacheMap.MAX_PAIRS + 1).collect(Collectors.toList());
        double[] rgb = {200, 120, 40};
        assertEquals(ChainCacheMap.MAX_PAIRS + 1, targets.size());

        double[] first = ColorConverter.convert(srgb, targets.get(0), rgb);

        for (ColorSpace target : targets.subList(1, targets.size())) {
            ColorConverter.convert(srgb, target, rgb);
            assertTrue(ColorConverter.cachedPairCount() <= ChainCacheMap.MAX_PAIRS, "pairs held: " + ColorConverter.cachedPairCount());
        }

        assertEquals(ChainCacheMap.MAX_PAIRS, ColorConverter.cachedPairCount());
        assertArrayEquals(first, ColorConverter.convert(srgb, targets.get(0), rgb));
    }
}
