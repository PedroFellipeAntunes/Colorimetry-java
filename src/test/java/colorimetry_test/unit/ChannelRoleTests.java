package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules the channel roles of every registered space and factory
 * variant follow, variants keeping their model's roles, and the hue and
 * radial queries derived from the roles. The roles each model declares are
 * locked by the golden snapshot (operation channelRoles).
 */
class ChannelRoleTests {
    /**
     * @param space a color space
     * @return its roles, separated by spaces
     */
    private static String rolesOf(ColorSpace space) {
        return IntStream.range(0, space.componentCount()).mapToObj(i -> space.channelRole(i).name()).collect(Collectors.joining(" "));
    }

    /**
     * @param space a color space
     * @param role a role
     * @return indices of the channels with the role
     */
    private static int[] channelsWith(ColorSpace space, ChannelRole role) {
        return IntStream.range(0, space.componentCount()).filter(i -> space.channelRole(i) == role).toArray();
    }

    // A variant is the same model on another parent: it keeps the model's roles
    @Test
    void variantsKeepTheirModelsRoles() {
        Map<Class<?>, String> byClass = new HashMap<>();

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            byClass.put(space.getClass(), rolesOf(space));
        }

        for (ColorSpace variant : GoldenConversionSnapshot.variants()) {
            assertEquals(byClass.get(variant.getClass()), rolesOf(variant), variant.displayName());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#snapshot")
    void rolesAreConsistent(ColorSpace space) {
        int[] hue = channelsWith(space, ChannelRole.HUE);
        int radial = (int) IntStream.range(0, space.componentCount()).filter(i -> space.channelRole(i).isRadial()).count();
        int[] whiteness = channelsWith(space, ChannelRole.WHITENESS);
        int[] blackness = channelsWith(space, ChannelRole.BLACKNESS);

        for (ChannelRole role : ChannelRole.values()) {
            if (role != ChannelRole.NONE) {
                assertTrue(channelsWith(space, role).length <= 1, role + " held once at most");
            }
        }

        assertTrue(radial <= 1, "one radial channel at most");
        assertTrue(radial == 0 || hue.length == 1, "a radial channel needs a hue");
        assertEquals(whiteness.length, blackness.length, "whiteness and blackness in pairs");

        if (whiteness.length == 1) {
            assertEquals(1, hue.length, "whiteness and blackness need a hue");
            assertEquals(space.componentMin(whiteness[0]), space.componentMin(blackness[0]), "equal minimums");
            assertEquals(space.componentMax(whiteness[0]), space.componentMax(blackness[0]), "equal maximums");
        }

        if (channelsWith(space, ChannelRole.SATURATION).length == 1) {
            assertEquals(1, channelsWith(space, ChannelRole.LIGHTNESS).length + channelsWith(space, ChannelRole.VALUE).length, "a saturation has one lightness or value");
        }
    }

    // isCylindrical, hueChannel, hasRadialChannel and radialChannel come from the roles
    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#snapshot")
    void hueAndRadialQueriesDeriveFromTheRoles(ColorSpace space) {
        int[] hue = channelsWith(space, ChannelRole.HUE);
        int[] radial = IntStream.range(0, space.componentCount()).filter(i -> space.channelRole(i).isRadial()).toArray();

        assertEquals(hue.length == 1, space.isCylindrical());
        assertEquals(radial.length == 1, space.hasRadialChannel());

        if (hue.length == 1) {
            assertEquals(hue[0], space.hueChannel());
        }

        if (radial.length == 1) {
            assertEquals(radial[0], space.radialChannel());
        }
    }

    @Test
    void radialRolesAreTheThreeMeasuredFromTheAxis() {
        List<ChannelRole> radial = Arrays.stream(ChannelRole.values()).filter(ChannelRole::isRadial).collect(Collectors.toList());

        assertEquals(Arrays.asList(ChannelRole.RADIAL, ChannelRole.SATURATION, ChannelRole.INCLINATION), radial);
        assertFalse(ChannelRole.HUE.isRadial());
    }
}
