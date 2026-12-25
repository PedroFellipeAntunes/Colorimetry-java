package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.perceptual.Msh;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzE;
import colorimetry.types.RgbLike;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Structure of the color space hierarchy and registry. Every registered
 * space must reach the XyzE root without loops, have a registered parent,
 * and have a unique display name. Every RgbLike space must have consistent,
 * registered linear() and gamma() variants. Every cylindrical space must
 * have hue and radial channels that are distinct channels of the space. A
 * space with a whiteness channel (HWB) has a hue and no radial channel, and the MSH radial channel is the
 * saturation, 0 for a gray.
 *
 * New spaces are covered automatically once registered.
 */
class HierarchyTests {
    /**
     * Supplies every registered space with a radial channel.
     *
     * @return spaces with a radial channel as named arguments
     */
    static Stream<Named<ColorSpace>> radialSpaces() {
        return TestSpaces.registered(ColorSpace::hasRadialChannel);
    }

    /**
     * Supplies every registered RGB space that has linear and gamma variants.
     *
     * @return registered RgbLike spaces as named arguments
     */
    static Stream<Named<RgbLike>> registeredRgbSpaces() {
        return TestSpaces.registeredOfType(RgbLike.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void chainReachesRootWithoutLoops(ColorSpace space) {
        Set<ColorSpace> visited = new HashSet<>();
        ColorSpace current = space;

        while (current != null) {
            if (!visited.add(current)) {
                fail("Loop in parent chain of " + space.displayName() + " at " + current.displayName());
            }

            if (current == XyzE.INSTANCE) {
                return;
            }

            current = current.parentSpace();
        }

        fail("Parent chain of " + space.displayName() + " ends without reaching the XyzE root");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void parentIsRegistered(ColorSpace space) {
        ColorSpace parent = space.parentSpace();
        boolean known = parent == XyzE.INSTANCE || ColorSpaceRegistry.INSTANCE.contains(parent);

        assertTrue(known, () -> space.displayName() + " has unregistered parent " + parent.displayName());
    }

    @Test
    void displayNamesAreUnique() {
        Map<String, ColorSpace> seen = new HashMap<>();
        List<ColorSpace> spaces = ColorSpaceRegistry.INSTANCE.getEntries();

        for (ColorSpace space : spaces) {
            // Lookups by name ignore case and punctuation, so uniqueness must too
            String key = ColorTestUtil.normalizeName(space.displayName());
            ColorSpace previous = seen.put(key, space);

            assertTrue(previous == null, () -> "Duplicate display name: " + space.displayName());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredRgbSpaces")
    void rgbVariantsAreConsistent(RgbLike space) {
        RgbLike linear = space.linear();
        RgbLike gamma = space.gamma();

        assertSame(linear, linear.linear(), "linear().linear() must return the same instance");
        assertSame(gamma, gamma.gamma(), "gamma().gamma() must return the same instance");
        assertSame(linear, gamma.linear(), "gamma().linear() must return the linear instance");

        // SMPTE 240M encodes the SMPTE C primaries, whose own gamma() is SMPTE C Gamma
        assertSame(linear, linear.gamma().linear(), "linear().gamma() must be an encoding of the linear instance");

        // A scene-linear space with no standard encoding is its own gamma()
        if (gamma != linear) {
            assertSame(linear, gamma.parentSpace(), "Gamma variant must be a child of the linear variant");
        }
        assertTrue(ColorSpaceRegistry.INSTANCE.contains(linear), "Linear variant must be registered");
        assertTrue(ColorSpaceRegistry.INSTANCE.contains(gamma), "Gamma variant must be registered");
        assertEquals(3, space.lumaCoefficients().length, "Luma coefficients must have 3 entries");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radialSpaces")
    void radialAndHueChannelsAreDistinct(ColorSpace space) {
        int hue = space.hueChannel();
        int radial = space.radialChannel();

        assertTrue(hue >= 0 && hue < space.componentCount(), () -> "hue channel " + hue);
        assertTrue(radial >= 0 && radial < space.componentCount(), () -> "radial channel " + radial);
        assertNotEquals(hue, radial, "radial channel must not be the hue channel");
    }

    // Whiteness and blackness are not the distance from the achromatic axis
    @Test
    void hwbHasHueAndNoRadialChannel() {
        List<ColorSpace> whiteness = TestSpaces.registered(HierarchyTests::hasWhiteness).map(Named::getPayload).collect(Collectors.toList());

        assertFalse(whiteness.isEmpty(), "a registered space has a whiteness channel");

        for (ColorSpace space : whiteness) {
            assertTrue(space.isCylindrical(), () -> space.displayName() + " has a hue channel");
            assertFalse(space.hasRadialChannel(), () -> space.displayName() + " has no radial channel");
            assertThrows(UnsupportedOperationException.class, space::radialChannel);
        }
    }

    /**
     * @param space a color space
     * @return true if a channel of the space has the WHITENESS role
     */
    private static boolean hasWhiteness(ColorSpace space) {
        return IntStream.range(0, space.componentCount()).anyMatch(i -> space.channelRole(i) == ChannelRole.WHITENESS);
    }

    @Test
    void mshRadialChannelIsSaturation() {
        // Moreland's MSH: s (index 1) is the chroma analog, 0 for every neutral
        // color; M (index 0) is the distance from the Lab origin, nonzero for grays
        Msh msh = Msh.INSTANCE;
        double[] gray = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), msh, new double[] {128, 128, 128});

        assertEquals(1, msh.radialChannel());
        assertEquals(0.0, gray[msh.radialChannel()], 1e-9, () -> "MSH radial channel of gray: " + gray[msh.radialChannel()]);
    }
}
