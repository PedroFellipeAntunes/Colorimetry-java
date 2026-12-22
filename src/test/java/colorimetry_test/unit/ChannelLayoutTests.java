package colorimetry_test.unit;

import colorimetry.types.ChannelLayout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ChannelLayout as a value: what of() derives, what each with-method changes,
 * which arguments it rejects, that inputs are copied and layouts never
 * change, and equality by content.
 */
class ChannelLayoutTests {
    private static ChannelLayout lab() {
        return ChannelLayout.of(new String[] {"Lightness", "Green-Red", "Blue-Yellow"}, new double[] {0.0, -128.0, -128.0}, new double[] {100.0, 127.0, 127.0});
    }

    private static ChannelLayout lch() {
        return ChannelLayout.of(new String[] {"Lightness", "Chroma", "Hue"}, new double[] {0.0, 0.0, 0.0}, new double[] {100.0, 150.0, 360.0});
    }

    @Test
    void ofKeepsTheDataAndDerivesShortNames() {
        ChannelLayout layout = lab();

        assertEquals(3, layout.count());
        assertEquals("Green-Red", layout.name(1));
        assertEquals("GR", layout.shortName(1));
        assertEquals(-128.0, layout.min(2));
        assertEquals(127.0, layout.max(2));
        assertFalse(layout.isCylindrical());
        assertFalse(layout.isClamped(0));
        assertFalse(layout.declaresChannelBounds());
        assertFalse(layout.declaresBounded());
        assertFalse(layout.rounds());
    }

    @Test
    void ofCopiesItsArrays() {
        String[] names = {"A", "B"};
        double[] mins = {0.0, 0.0};
        double[] maxs = {1.0, 2.0};
        ChannelLayout layout = ChannelLayout.of(names, mins, maxs);

        names[0] = "Changed";
        mins[0] = -5.0;
        maxs[1] = 9.0;

        assertEquals("A", layout.name(0));
        assertEquals(0.0, layout.min(0));
        assertEquals(2.0, layout.max(1));
    }

    @Test
    void ofRejectsInvalidArguments() {
        String[] names = {"A", "B"};
        double[] range = {0.0, 1.0};

        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(null, range, range));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, null, range));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, range, null));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(new String[0], new double[0], new double[0]));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(new String[] {"A", null}, range, range));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, new double[] {0.0}, range));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, range, new double[] {1.0, 1.0, 1.0}));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, new double[] {Double.NaN, 0.0}, range));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, range, new double[] {1.0, Double.POSITIVE_INFINITY}));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(names, new double[] {2.0, 0.0}, new double[] {1.0, 1.0}));
    }

    @Test
    void withShortNamesReplacesOnlyTheShortNames() {
        ChannelLayout layout = lab().withShortNames("L", "A", "B");

        assertEquals("A", layout.shortName(1));
        assertEquals("Green-Red", layout.name(1));
        assertThrows(IllegalArgumentException.class, () -> lab().withShortNames("L", "A"));
        assertThrows(IllegalArgumentException.class, () -> lab().withShortNames("L", null, "B"));
        assertThrows(IllegalArgumentException.class, () -> lab().withShortNames((String[]) null));
    }

    @Test
    void withHueMakesTheLayoutCylindrical() {
        ChannelLayout layout = lch().withHue(2, 1);

        assertTrue(layout.isCylindrical());
        assertEquals(2, layout.hueChannel());
        assertEquals(1, layout.radialChannel());
    }

    @Test
    void withHueRejectsInvalidChannels() {
        assertThrows(IllegalArgumentException.class, () -> lch().withHue(3, 1));
        assertThrows(IllegalArgumentException.class, () -> lch().withHue(2, -1));
        assertThrows(IllegalArgumentException.class, () -> lch().withHue(2, 2));

        // The hue rule of normalize needs a hue channel starting at 0
        assertThrows(IllegalArgumentException.class, () -> lab().withHue(1, 0));

        // A hue wraps, it never clamps, in either order of the calls
        assertThrows(IllegalArgumentException.class, () -> lch().withClamped(2).withHue(2, 1));
        assertThrows(IllegalArgumentException.class, () -> lch().withHue(2, 1).withClamped(2));
    }

    @Test
    void hueAccessorsNeedACylindricalLayout() {
        assertThrows(IllegalStateException.class, () -> lab().hueChannel());
        assertThrows(IllegalStateException.class, () -> lab().radialChannel());
    }

    @Test
    void channelListsRejectInvalidIndices() {
        assertThrows(IllegalArgumentException.class, () -> lab().withClamped(3));
        assertThrows(IllegalArgumentException.class, () -> lab().withClamped(1, 1));
        assertThrows(IllegalArgumentException.class, () -> lab().withClamped((int[]) null));
        assertThrows(IllegalArgumentException.class, () -> lab().withBoundedChannels(-1));
        assertThrows(IllegalArgumentException.class, () -> lab().withBoundedChannels(0, 0));
        assertThrows(IllegalArgumentException.class, () -> lab().withBoundedChannels((int[]) null));
    }

    @Test
    void boundsAreDeclaredOrInherited() {
        ChannelLayout inherited = lab();

        assertThrows(IllegalStateException.class, () -> inherited.isBounded());
        assertThrows(IllegalStateException.class, () -> inherited.isChannelBounded(0));

        ChannelLayout declared = lab().withBounded(false).withBoundedChannels(0);

        assertTrue(declared.declaresBounded());
        assertFalse(declared.isBounded());
        assertTrue(declared.declaresChannelBounds());
        assertTrue(declared.isChannelBounded(0));
        assertFalse(declared.isChannelBounded(1));

        // An empty list declares every channel unbounded
        ChannelLayout none = lab().withBoundedChannels();

        assertTrue(none.declaresChannelBounds());
        assertFalse(none.isChannelBounded(0));
    }

    @Test
    void clampAndRoundingAreRecorded() {
        ChannelLayout layout = lch().withClamped(0, 1).withRounding();

        assertTrue(layout.isClamped(0));
        assertTrue(layout.isClamped(1));
        assertFalse(layout.isClamped(2));
        assertTrue(layout.rounds());
    }

    @Test
    void withMethodsLeaveTheOriginalUnchanged() {
        ChannelLayout original = lch();

        original.withHue(2, 1);
        original.withClamped(0);
        original.withBounded(true);
        original.withBoundedChannels(0);
        original.withRounding();
        original.withShortNames("X", "Y", "Z");

        assertEquals(lch(), original);
        assertFalse(original.isCylindrical());
        assertEquals("L", original.shortName(0));
    }

    @Test
    void equalityIsByContent() {
        ChannelLayout a = lch().withHue(2, 1).withBoundedChannels(0, 2);
        ChannelLayout b = lch().withHue(2, 1).withBoundedChannels(0, 2);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, lch().withHue(2, 1));
        assertNotEquals(a, a.withBounded(false));
        assertNotEquals(a, a.withRounding());
        assertNotEquals(lch().withBounded(true), lch().withBounded(false));
        assertTrue(lch().toString().contains("bounded=inherited"));
    }
}
