package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.grayscale.simple.LightnessHsl;
import colorimetry.spaces.hue.Hcb;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.hue.Hwb;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmy;
import colorimetry.types.RgbLike;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RGB-derived models (hue spaces, CMY) are defined on display values, so
 * their default instance is parented to the gamma-encoded RGB variant.
 */
class DefaultParentTests {
    private static final ColorValue ORANGE = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 128, 0);

    /**
     * Registered spaces built on any RGB space (acceptedParentType is
     * RgbLike): the hue models and CMY.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> rgbDerivedSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(space -> space.acceptedParentType() == RgbLike.class)
            .map(space -> Named.of(space.displayName(), space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rgbDerivedSpaces")
    void defaultParentIsGamma(ColorSpace space) {
        ColorSpace parent = space.parentSpace();

        assertTrue(parent instanceof RgbLike, () -> "parent " + parent.displayName() + " is not RgbLike");
        assertSame(((RgbLike) parent).gamma(), parent, () -> "parent " + parent.displayName() + " is not a gamma variant");
    }

    @Test
    void defaultParentsAreTheDocumentedOnes() {
        // README: HCY uses BT.601 Gamma (its luma weights), the others BT.709 Gamma
        assertSame(Bt601.INSTANCE.gamma(), Hcy.INSTANCE.parentSpace(), "HCY");

        for (ColorSpace space : new ColorSpace[] {Hsb.INSTANCE, Hsl.INSTANCE, Hsi.INSTANCE, Hcb.INSTANCE, Hcl.INSTANCE, Hwb.INSTANCE, Hsp.INSTANCE, Cmy.INSTANCE}) {
            assertSame(Bt709.INSTANCE.gamma(), space.parentSpace(), space::displayName);
        }
    }

    @Test
    void orangeHue() {
        // Smith 1978: hue = 60 * (G - B) / (max - min) = 60 * 128 / 255
        double expected = 60.0 * 128.0 / 255.0;

        assertEquals(expected, ORANGE.to(Hsb.INSTANCE).get(0), 1e-6, "HSB hue");
        assertEquals(expected, ORANGE.to(Hsl.INSTANCE).get(0), 1e-6, "HSL hue");
    }

    @Test
    void cmyOfOrange() {
        // C = 100 - R%, M = 100 - G%, Y = 100 - B%
        assertEquals(100.0 * (1.0 - 128.0 / 255.0), ORANGE.to(Cmy.INSTANCE).get(1), 1e-6);
    }

    @Test
    void lightnessHslOfRed() {
        // (max + min) / 2 of gamma channels; BT.709 Gamma rounds 127.5 to 128
        double gray = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0).toGrayscale(LightnessHsl.INSTANCE).get(0);

        assertEquals(127.5, gray, 0.5);
    }
}
