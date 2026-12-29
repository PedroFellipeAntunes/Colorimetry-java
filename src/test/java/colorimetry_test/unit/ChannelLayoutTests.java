package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Channel and ChannelLayout as values. Channel.of() derives the short
 * names. Each with-method changes one property and rejects invalid
 * arguments, and a nominal channel is never bounded. ChannelLayout.of()
 * checks the roles: cylindrical layouts, roles across channels, and reading
 * by index and by role. The space is bounded when every channel is. Inputs
 * are copied, values never change, and equality is by content. A layout
 * cannot be built with a channel whose maximum is not above its minimum.
 */
class ChannelLayoutTests {
    private static ChannelLayout lab() {
        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0),
            Channel.of("Green-Red", -128.0, 127.0),
            Channel.of("Blue-Yellow", -128.0, 127.0));
    }

    private static Channel hue() {
        return Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE);
    }

    private static Channel chroma() {
        return Channel.of("Chroma", 0.0, 150.0).withRole(ChannelRole.RADIAL);
    }

    private static ChannelLayout lch() {
        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withBound(),
            chroma(),
            hue().withBound());
    }

    @Test
    void channelOfKeepsTheDataAndDerivesTheShortName() {
        Channel channel = Channel.of("Green-Red", -128.0, 127.0);

        assertEquals("Green-Red", channel.name());
        assertEquals("GR", channel.shortName());
        assertEquals(-128.0, channel.min());
        assertEquals(127.0, channel.max());
        assertEquals(ChannelRole.NONE, channel.role());
        assertFalse(channel.isBounded());
        assertFalse(channel.isRangeNominal());
        assertFalse(channel.isRounded());
        assertFalse(channel.isZeroOnAchromaticAxis());
    }

    @Test
    void channelOfRejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> Channel.of(null, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> Channel.of("A", Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> Channel.of("A", 0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> Channel.of("A", 2.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> Channel.of("A", 0.0, 1.0).withShortName(null));
        assertThrows(IllegalArgumentException.class, () -> Channel.of("A", 0.0, 1.0).withRole(null));
    }

    @Test
    void withMethodsChangeOneProperty() {
        Channel base = Channel.of("Lightness", 0.0, 100.0);

        assertEquals("L*", base.withShortName("L*").shortName());
        assertEquals("Lightness", base.withShortName("L*").name());
        assertEquals(ChannelRole.RADIAL, base.withRole(ChannelRole.RADIAL).role());
        assertTrue(base.withBound().isBounded());
        assertTrue(base.withNominalRange().isRangeNominal());
        assertTrue(base.withRounding().isRounded());
        assertTrue(base.withZeroOnAchromaticAxis().isZeroOnAchromaticAxis());
        assertEquals(Channel.of("Lightness", 0.0, 100.0), base);
    }

    @Test
    void aNominalChannelIsNeverBounded() {
        Channel channel = Channel.of("A", 0.0, 1.0);

        assertThrows(IllegalStateException.class, () -> channel.withBound().withNominalRange());
        assertThrows(IllegalStateException.class, () -> channel.withNominalRange().withBound());
    }

    @Test
    void layoutOfKeepsTheChannels() {
        ChannelLayout layout = lab();

        assertEquals(3, layout.count());
        assertEquals("Green-Red", layout.name(1));
        assertEquals("GR", layout.shortName(1));
        assertEquals(-128.0, layout.min(2));
        assertEquals(127.0, layout.max(2));
        assertEquals(Channel.of("Green-Red", -128.0, 127.0), layout.channel(1));
        assertFalse(layout.isCylindrical());
        assertFalse(layout.hasRadialChannel());
        assertFalse(layout.isChannelBounded(0));
        assertFalse(layout.isBounded());
        assertFalse(layout.rounds());
    }

    @Test
    void layoutOfCopiesItsArray() {
        Channel[] channels = {Channel.of("A", 0.0, 1.0).withBound(), Channel.of("B", 0.0, 2.0).withBound()};
        ChannelLayout layout = ChannelLayout.of(channels);

        channels[0] = Channel.of("Changed", -5.0, 9.0);

        assertEquals("A", layout.name(0));
        assertEquals(0.0, layout.min(0));
        assertTrue(layout.isBounded());
    }

    @Test
    void layoutOfRejectsInvalidArguments() {
        Channel a = Channel.of("A", 0.0, 1.0);

        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of((Channel[]) null));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of());
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(a, null));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(a, a.withRounding()));
    }

    @Test
    void rolesMakeTheLayoutCylindrical() {
        ChannelLayout layout = lch();

        assertTrue(layout.isCylindrical());
        assertEquals(2, layout.hueChannel());
        assertTrue(layout.hasRadialChannel());
        assertEquals(1, layout.radialChannel());

        ChannelLayout hueOnly = ChannelLayout.of(hue(), Channel.of("A", 0.0, 1.0));

        assertTrue(hueOnly.isCylindrical());
        assertFalse(hueOnly.hasRadialChannel());
    }

    @Test
    void rolesAreChecked() {
        Channel a = Channel.of("A", 0.0, 1.0);

        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), hue()));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), chroma(), chroma()));

        // A radial channel is measured from the achromatic axis around a hue
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(a, chroma()));

        // The hue rule of normalize needs a hue channel starting at 0
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(Channel.of("Hue", -1.0, 359.0).withRole(ChannelRole.HUE)));
    }

    @Test
    void rolesAcrossChannelsAreChecked() {
        Channel a = Channel.of("A", 0.0, 1.0);
        Channel saturation = Channel.of("S", 0.0, 1.0).withRole(ChannelRole.SATURATION);
        Channel lightness = Channel.of("L", 0.0, 1.0).withRole(ChannelRole.LIGHTNESS);
        Channel value = Channel.of("V", 0.0, 1.0).withRole(ChannelRole.VALUE);
        Channel whiteness = Channel.of("W", 0.0, 100.0).withRole(ChannelRole.WHITENESS);
        Channel blackness = Channel.of("B", 0.0, 100.0).withRole(ChannelRole.BLACKNESS);

        // Each role at most once
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(lightness, lightness));

        // One radial channel, of any radial role, starting at 0
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), chroma(), saturation, lightness));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), Channel.of("C", -1.0, 1.0).withRole(ChannelRole.RADIAL)));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(Channel.of("M", 0.0, 1.0), Channel.of("S", 0.0, 90.0).withRole(ChannelRole.RADIAL)));

        // A saturation needs exactly one lightness or value
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), saturation, a));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), saturation, lightness, value));
        assertEquals(1, ChannelLayout.of(hue(), saturation, value).channelWithRole(ChannelRole.SATURATION));

        // Whiteness and blackness together, with equal ranges, around a hue
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), whiteness, a));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(whiteness, blackness));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(hue(), whiteness, Channel.of("B", 0.0, 1.0).withRole(ChannelRole.BLACKNESS)));
        assertFalse(ChannelLayout.of(hue(), whiteness, blackness).hasRadialChannel());

        // A lightness alone describes the channel: no hue needed
        assertFalse(ChannelLayout.of(lightness, a, a).isCylindrical());
    }

    @Test
    void rolesAreReadByIndexAndByRole() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("M", 0.0, 1.0).withRole(ChannelRole.MAGNITUDE),
            Channel.of("S", 0.0, 90.0).withRole(ChannelRole.RADIAL),
            hue());

        assertEquals(ChannelRole.MAGNITUDE, layout.role(0));
        assertEquals(0, layout.channelWithRole(ChannelRole.MAGNITUDE));
        assertEquals(-1, layout.channelWithRole(ChannelRole.LIGHTNESS));
        assertEquals(1, layout.radialChannel());
        assertEquals(2, layout.hueChannel());
        assertThrows(IllegalArgumentException.class, () -> layout.channelWithRole(ChannelRole.NONE));
        assertThrows(IllegalArgumentException.class, () -> layout.channelWithRole(null));
    }

    // A channel 0 for every neutral color is a radial channel or one with no role, such as a*
    @Test
    void zeroOnAchromaticAxisIsRadialOrHasNoRole() {
        Channel lightness = Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS);
        Channel a = Channel.of("A", -128.0, 127.0).withZeroOnAchromaticAxis();
        ChannelLayout polar = ChannelLayout.of(lightness, chroma().withZeroOnAchromaticAxis(), hue());

        assertTrue(polar.isZeroOnAchromaticAxis(1));
        assertFalse(polar.isZeroOnAchromaticAxis(0));
        assertTrue(ChannelLayout.of(lightness, a, a).isZeroOnAchromaticAxis(2));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(lightness.withZeroOnAchromaticAxis(), chroma(), hue()));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(lightness, chroma(), hue().withZeroOnAchromaticAxis()));
    }

    @Test
    void hueAccessorsNeedTheRole() {
        assertThrows(IllegalStateException.class, () -> lab().hueChannel());
        assertThrows(IllegalStateException.class, () -> lab().radialChannel());
    }

    @Test
    void boundsAreDeclaredPerSpaceAndPerChannel() {
        ChannelLayout layout = lch();

        assertFalse(layout.isBounded());
        assertTrue(layout.isChannelBounded(0));
        assertFalse(layout.isChannelBounded(1));
        assertTrue(layout.isChannelBounded(2));
    }

    @Test
    void nominalAndRoundingAreRecorded() {
        Channel a = Channel.of("A", 0.0, 1.0).withRounding();
        Channel b = Channel.of("B", 0.0, 1.0).withNominalRange().withRounding();
        ChannelLayout layout = ChannelLayout.of(a, b);

        assertFalse(layout.isRangeNominal(0));
        assertTrue(layout.isRangeNominal(1));
        assertTrue(layout.rounds());
    }

    // The space is bounded when every channel is: one unbounded channel leaves it unbounded
    @Test
    void spaceBoundDerivesFromTheChannels() {
        Channel a = Channel.of("A", 0.0, 1.0);

        assertTrue(ChannelLayout.of(a.withBound(), a.withBound()).isBounded());
        assertFalse(ChannelLayout.of(a.withBound(), a).isBounded());
        assertFalse(ChannelLayout.of(a, a).isBounded());
    }

    @Test
    void channelReturnsTheSameValue() {
        Channel a = Channel.of("A", 0.0, 1.0);

        assertSame(a, ChannelLayout.of(a).channel(0));
    }

    @Test
    void equalityIsByContent() {
        assertEquals(lch(), lch());
        assertEquals(lch().hashCode(), lch().hashCode());
        assertEquals(chroma(), chroma());
        assertEquals(chroma().hashCode(), chroma().hashCode());
        assertNotEquals(lab(), ChannelLayout.of(lab().channel(0), lab().channel(1).withBound(), lab().channel(2)));
        assertNotEquals(chroma(), chroma().withNominalRange());
        assertNotEquals(chroma(), chroma().withZeroOnAchromaticAxis());
        assertNotEquals(chroma(), chroma().withShortName("c"));
        assertTrue(lch().toString().contains("bounded=false"));
        assertTrue(chroma().toString().contains("role=RADIAL"));
    }

    @Test
    void channelMaximumMustBeAboveItsMinimum() {
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(Channel.of("Flat", 1.0, 1.0)));
        assertThrows(IllegalArgumentException.class, () -> ChannelLayout.of(Channel.of("Reversed", 1.0, 0.0)));
    }
}
