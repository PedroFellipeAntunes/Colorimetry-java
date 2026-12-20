package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.xyz.Xyz;
import colorimetry.types.RgbLike;
import colorimetry_test.utils.ColorTestUtil;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Structure of the color space hierarchy and registry.
 *
 * Every registered space must reach the Xyz root without loops, have a
 * registered parent, and have a unique display name. RGB spaces must expose
 * consistent linear and gamma variants.
 *
 * New spaces are covered automatically once registered.
 */
class HierarchyTests {
    /**
     * Supplies every registered color space, named by its display name.
     *
     * @return registered spaces as named arguments
     */
    static Stream<Named<ColorSpace>> registeredSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream().map(space -> Named.of(space.displayName(), space));
    }

    /**
     * Supplies every registered RGB space that has linear and gamma variants.
     *
     * @return registered RgbLike spaces as named arguments
     */
    static Stream<Named<RgbLike>> registeredRgbSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(space -> space instanceof RgbLike)
            .map(space -> Named.of(space.displayName(), (RgbLike) space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void chainReachesRootWithoutLoops(ColorSpace space) {
        Set<ColorSpace> visited = new HashSet<>();
        ColorSpace current = space;

        while (current != null) {
            if (!visited.add(current)) {
                fail("Loop in parent chain of " + space.displayName() + " at " + current.displayName());
            }

            if (current == Xyz.INSTANCE) {
                return;
            }

            current = current.parentSpace();
        }

        fail("Parent chain of " + space.displayName() + " ends without reaching the Xyz root");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void parentIsRegistered(ColorSpace space) {
        ColorSpace parent = space.parentSpace();
        boolean known = parent == Xyz.INSTANCE || ColorSpaceRegistry.INSTANCE.contains(parent);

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
        assertSame(gamma, linear.gamma(), "linear().gamma() must return the gamma instance");
        assertSame(linear, gamma.linear(), "gamma().linear() must return the linear instance");
        assertSame(linear, gamma.parentSpace(), "Gamma variant must be a child of the linear variant");
        assertTrue(ColorSpaceRegistry.INSTANCE.contains(linear), "Linear variant must be registered");
        assertTrue(ColorSpaceRegistry.INSTANCE.contains(gamma), "Gamma variant must be registered");
        assertEquals(3, space.lumaCoefficients().length, "Luma coefficients must have 3 entries");
    }
}
