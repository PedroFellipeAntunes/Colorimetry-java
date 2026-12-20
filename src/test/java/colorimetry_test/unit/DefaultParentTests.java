package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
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

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * RGB-derived models (hue spaces, CMY) are defined on display values, so
 * their default instance is parented to the gamma-encoded RGB variant.
 */
class DefaultParentTests {
    private static final ColorValue ORANGE = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 128, 0);

    /**
     * Default instances of the RGB-derived models and their expected parent.
     *
     * @return named pairs of space and expected parent
     */
    static Stream<Named<ColorSpace[]>> defaults() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        return Stream.of(
            Named.of("HSB", new ColorSpace[] {Hsb.INSTANCE, srgb}),
            Named.of("HSL", new ColorSpace[] {Hsl.INSTANCE, srgb}),
            Named.of("HSI", new ColorSpace[] {Hsi.INSTANCE, srgb}),
            Named.of("HCB", new ColorSpace[] {Hcb.INSTANCE, srgb}),
            Named.of("HCL", new ColorSpace[] {Hcl.INSTANCE, srgb}),
            Named.of("HwB", new ColorSpace[] {Hwb.INSTANCE, srgb}),
            Named.of("HSP", new ColorSpace[] {Hsp.INSTANCE, srgb}),
            Named.of("HCY", new ColorSpace[] {Hcy.INSTANCE, Bt601.INSTANCE.gamma()}),
            Named.of("CMY", new ColorSpace[] {Cmy.INSTANCE, srgb})
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("defaults")
    void defaultParentIsGamma(ColorSpace[] pair) {
        assertSame(pair[1], pair[0].parentSpace());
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
