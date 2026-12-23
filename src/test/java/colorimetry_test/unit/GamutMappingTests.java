package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.OffsetSpace;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gamut mapping far outside the gamut: bisection converges to the nearest
 * in-gamut color instead of stopping at a fixed iteration count, and a
 * missing bracket (anchor outside the gamut) is reported.
 */
class GamutMappingTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    @ParameterizedTest(name = "white x {0}")
    @ValueSource(doubles = {1e3, 1e5, 1e7})
    void veryBrightXyzMapsToWhite(double scale) {
        double[] white = XyzD65.INSTANCE.referenceWhite();
        double[] bright = {white[0] * scale, white[1] * scale, white[2] * scale};
        double[] out = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();

        assertArrayEquals(new double[] {255, 255, 255}, out, 1e-3, () -> "Got " + Arrays.toString(out));
    }

    @Test
    void hugeChromaKeepsDirection() {
        double[] out = ColorValue.of(CieLab.INSTANCE, 50, 1e8, 0).to(SRGB).get();

        assertTrue(out[0] > out[1] + 50, () -> "Lab(50, 1e8, 0) -> sRGB " + Arrays.toString(out));
    }

    @Test
    void anchorOutsideGamutThrows() {
        // The anchor check is cached per pair once it passes; a failing pair must keep throwing
        for (int call = 0; call < 2; call++) {
            IllegalStateException e = assertThrows(IllegalStateException.class, () ->
                ColorConverter.convert(XyzD65.INSTANCE, OffsetSpace.INSTANCE, new double[] {50, 50, 50}));

            String message = e.getMessage();

            assertTrue(message.contains("CIE XYZ D65") && message.contains("OffsetSpace"), () -> "Spaces missing from message: " + message);
        }
    }

    @Test
    void cachedAnchorStillMaps() {
        // Same pair in both directions and repeated: the cached check must not change results
        double[] bright = {95.0, 100.0, 108.9};
        double[] first = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();
        double[] back = ColorValue.of(SRGB, 255, 0, 0).to(XyzD65.INSTANCE).get();
        double[] second = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();

        assertArrayEquals(first, second, 0.0);
        assertTrue(ColorTestUtil.allFinite(back));
        assertArrayEquals(new double[] {255, 255, 255}, second, 1e-3, () -> "Got " + Arrays.toString(second));
    }
}
