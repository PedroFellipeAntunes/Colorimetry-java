package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * RESOLVE corrects input with the space's own data, in every registered
 * space. Each correction is compared with RESOLVE of the values it stands
 * for, so the gamut resolution that follows is the same on both sides:
 * <ul>
 * <li>Extra values are dropped.</li>
 * <li>A missing channel takes the matching channel of the space's
 * midpoint.</li>
 * <li>Infinity in a bounded channel becomes the bound it points to.</li>
 * <li>NaN in any channel, and infinity in an unbounded one, become the
 * matching channel of the midpoint.</li>
 * <li>An alpha that is NaN or positive infinity becomes 1, and negative
 * infinity 0.</li>
 * <li>ofNormalized makes the same corrections in [0, 1] units.</li>
 * </ul>
 */
class ResolveCorrectionTests {
    private static final ValidationMode RESOLVE = ValidationMode.RESOLVE;

    @Test
    void extraValuesAreDropped() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            double[] mid = space.getMidPoint();
            double[] longer = Arrays.copyOf(mid, mid.length + 2);

            assertSame(space, mid, longer);
        }
    }

    @Test
    void missingChannelsTakeTheMidpoint() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            double[] mid = space.getMidPoint();
            double[] given = Arrays.copyOf(mid, mid.length - 1);
            given[0] = space.componentMin(0);
            double[] expected = mid.clone();
            expected[0] = space.componentMin(0);

            assertSame(space, expected, given);
        }
    }

    @Test
    void infinityInABoundedChannelBecomesItsBound() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            for (int i = 0; i < space.componentCount(); i++) {
                if (space.isChannelBounded(i)) {
                    assertSame(space, with(space, i, space.componentMax(i)), with(space, i, Double.POSITIVE_INFINITY));
                    assertSame(space, with(space, i, space.componentMin(i)), with(space, i, Double.NEGATIVE_INFINITY));
                }
            }
        }
    }

    @Test
    void nanAndUnboundedInfinityBecomeTheMidpoint() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            double[] mid = space.getMidPoint();

            for (int i = 0; i < space.componentCount(); i++) {
                assertSame(space, mid, with(space, i, Double.NaN));

                if (!space.isChannelBounded(i)) {
                    assertSame(space, mid, with(space, i, Double.POSITIVE_INFINITY));
                    assertSame(space, mid, with(space, i, Double.NEGATIVE_INFINITY));
                }
            }
        }
    }

    @Test
    void nonFiniteAlphaBecomesOpaqueOrTransparent() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            double[] mid = space.getMidPoint();

            assertEquals(1.0, ColorValue.of(RESOLVE, space, mid, Double.NaN).alpha(), space.displayName());
            assertEquals(1.0, ColorValue.of(RESOLVE, space, mid, Double.POSITIVE_INFINITY).alpha(), space.displayName());
            assertEquals(0.0, ColorValue.of(RESOLVE, space, mid, Double.NEGATIVE_INFINITY).alpha(), space.displayName());
        }
    }

    @Test
    void ofNormalizedCorrectsInUnitRange() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            double[] mid = space.normalize(space.getMidPoint());
            double[] given = Arrays.copyOf(mid, mid.length + 1);
            double[] expected = mid.clone();
            given[0] = Double.NaN;

            for (int i = 1; i < mid.length; i++) {
                if (space.isChannelBounded(i)) {
                    given[i] = Double.POSITIVE_INFINITY;
                    expected[i] = 1.0;
                }
            }

            double[] read = ColorValue.ofNormalized(RESOLVE, space, given).get();

            assertArrayEquals(ColorValue.ofNormalized(RESOLVE, space, expected).get(), read, 0.0, space.displayName());
            assertArrayEquals(ColorValue.ofNormalized(RESOLVE, space, mid).get(), ColorValue.ofNormalized(RESOLVE, space, Arrays.copyOf(mid, mid.length - 1)).get(), 0.0, space.displayName());
        }
    }

    /**
     * @param space color space
     * @param channel channel to set
     * @param value its value
     * @return the space's midpoint with the channel set to the value
     */
    private static double[] with(ColorSpace space, int channel, double value) {
        double[] values = space.getMidPoint();
        values[channel] = value;

        return values;
    }

    /**
     * @param space color space
     * @param expected values the correction stands for
     * @param given values as given
     */
    private static void assertSame(ColorSpace space, double[] expected, double[] given) {
        double[] want = ColorValue.of(RESOLVE, space, expected).get();
        double[] got = ColorValue.of(RESOLVE, space, given).get();

        assertArrayEquals(want, got, 0.0, () -> space.displayName() + " " + Arrays.toString(given));
    }
}
