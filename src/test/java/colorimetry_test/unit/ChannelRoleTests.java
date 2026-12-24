package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The role of every channel of every registered space and factory variant:
 * the roles each model declares, the rules they follow, and the hue and
 * radial queries derived from them.
 */
class ChannelRoleTests {
    // Roles of the registered spaces with at least one role; every other registered space has none
    private static final Map<String, String> ROLES = new HashMap<>();

    static {
        ROLES.put("HSB", "HUE SATURATION VALUE");
        ROLES.put("HSL", "HUE SATURATION LIGHTNESS");
        ROLES.put("HSI", "HUE SATURATION VALUE");
        ROLES.put("HSP", "HUE SATURATION VALUE");
        ROLES.put("HCB", "HUE RADIAL VALUE");
        ROLES.put("HCL", "HUE RADIAL LIGHTNESS");
        ROLES.put("HCY", "HUE RADIAL LIGHTNESS");
        ROLES.put("HwB", "HUE WHITENESS BLACKNESS");
        ROLES.put("HSLuv", "HUE SATURATION LIGHTNESS");
        ROLES.put("HPLuv", "HUE SATURATION LIGHTNESS");
        ROLES.put("OK HSL", "HUE SATURATION LIGHTNESS");
        ROLES.put("OK HSV", "HUE SATURATION VALUE");
        ROLES.put("HCT", "HUE RADIAL LIGHTNESS");
        ROLES.put("MSH", "MAGNITUDE INCLINATION HUE");

        for (String polar : new String[] {"CIE LCh", "CIE LCHuv", "OK LCh", "JzCzHz", "CAM16", "CIECAM02", "ZCAM"}) {
            ROLES.put(polar, "LIGHTNESS RADIAL HUE");
        }

        for (String opponent : new String[] {"CIE Lab", "CIE Luv", "OK Lab", "IPT", "IgPgTg", "JzAzBz", "ICtCp", "CAM16-UCS", "CAM02-UCS"}) {
            ROLES.put(opponent, "LIGHTNESS NONE NONE");
        }
    }

    /**
     * @return every registered space and factory variant
     */
    static Stream<Named<ColorSpace>> allSpaces() {
        List<ColorSpace> all = new ArrayList<>(ColorSpaceRegistry.INSTANCE.getEntries());
        all.addAll(GoldenConversionSnapshot.variants());

        return all.stream().map(space -> Named.of(space.displayName(), space));
    }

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

    @Test
    void registeredSpacesDeclareTheirModelsRoles() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            String expected = ROLES.getOrDefault(space.displayName(), String.join(" ", Collections.nCopies(space.componentCount(), "NONE")));

            assertEquals(expected, rolesOf(space), space.displayName());
        }

        assertTrue(ColorSpaceRegistry.INSTANCE.getEntries().stream().map(ColorSpace::displayName).collect(Collectors.toSet()).containsAll(ROLES.keySet()));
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
    @MethodSource("allSpaces")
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
    @MethodSource("allSpaces")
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
