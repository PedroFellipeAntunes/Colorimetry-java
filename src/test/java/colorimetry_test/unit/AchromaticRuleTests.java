package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hwb;
import colorimetry.spaces.perceptual.Msh;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.Xyy;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One rule for the hue of every cylindrical space, in
 * AbstractColorSpace.fromParent, derived from the channel roles. An
 * achromatic color (radial at an achromatic end, saturation at a lightness
 * end, magnitude at its minimum, whiteness plus blackness at the maximum,
 * each within 1e-9 of the range) gets the radial channel's achromatic end
 * and hue 0, and every other hue is in [0, 360).
 *
 * Radial values that a model gives grays are far above the tolerance and
 * stay as the model defines them: CAM16 white chroma 1.71, ZCAM white
 * colorfulness 0.379 and HCT white chroma 2.869.
 */
class AchromaticRuleTests {
    // Spaces whose white has a radial value by definition (incomplete adaptation, white not neutral)
    private static final Set<String> WHITE_HAS_CHROMA = new HashSet<>(Arrays.asList("CAM16", "CIECAM02", "HCT", "ZCAM", "JzCzHz"));

    /**
     * @return every registered space with a radial channel
     */
    static Stream<Named<ColorSpace>> radialSpaces() {
        return TestSpaces.registered(ColorSpace::hasRadialChannel);
    }

    /**
     * @return every registered cylindrical space
     */
    static Stream<Named<ColorSpace>> cylindricalSpaces() {
        return TestSpaces.registered(ColorSpace::isCylindrical);
    }

    /**
     * @param name display name of a registered space
     * @return that space
     */
    private static ColorSpace registered(String name) {
        return TestSpaces.registered(s -> s.displayName().equals(name)).findFirst().get().getPayload();
    }

    /**
     * @param name display name of a registered space
     * @return D65 white in that space
     */
    private static double[] whiteIn(String name) {
        return ColorConverter.convertRaw(XyzD65.INSTANCE, registered(name), XyzD65.INSTANCE.referenceWhite());
    }

    // Values before the rule; HCT white chroma 2.869 is also material-color-utilities' (hct_test.ts lines 33-75, 3 digits)
    @Test
    void modelRadialValuesOfWhiteStay() {
        assertEquals(1.7137500927809795, whiteIn("CAM16")[1], 1e-12, "CAM16 white chroma");
        assertEquals(1.7519410029998252, whiteIn("CIECAM02")[1], 1e-12, "CIECAM02 white chroma");
        assertEquals(2.869035203677322, whiteIn("HCT")[1], 1e-12, "HCT white chroma");
        assertEquals(0.3794407666995144, whiteIn("ZCAM")[1], 1e-12, "ZCAM white colorfulness");
        assertEquals(1.9873933566668563e-4, whiteIn("JzCzHz")[1], 1e-16, "JzCzHz white chroma");
        assertArrayEquals(new double[] {-1.606249262307291e-4, -1.1703399768703271e-4}, Arrays.copyOfRange(whiteIn("Jzazbz"), 1, 3), 1e-16, "JzAzBz white az, bz");
    }

    // A gray with a tiny negative Y reaches MSH as a tiny magnitude pointing down (saturation 180): the
    // magnitude at its minimum makes it achromatic, saturation keeps its nearer end 180 and the hue is 0
    @Test
    void mshOfTinyNegativeLuminanceIsAchromatic() {
        double[] msh = ColorConverter.convertRaw(Xyy.INSTANCE, Msh.INSTANCE, new double[] {0.5, 0.5, -1e-12});

        assertTrue(msh[0] > 0.0 && msh[0] < 1e-7, "magnitude " + msh[0]);
        assertEquals(180.0, msh[1], 0.0, "saturation");
        assertEquals(0.0, msh[2], 0.0, "hue");
    }

    // A gray of XYZ D65 (the white at Y = 0.753) reaches HWB with rounding noise in its channels, which gave
    // hue 90 before the rule: whiteness plus blackness at 100 gives hue 0
    @Test
    void hwbGrayHasHueZero() {
        double[] gray = {0.7156374038977291, 0.7529411764705883, 0.8199964241015555};
        double[] hwb = ColorConverter.convertRaw(XyzD65.INSTANCE, Hwb.INSTANCE, gray);

        assertEquals(100.0, hwb[1] + hwb[2], 1e-7, "whiteness plus blackness");
        assertEquals(0.0, hwb[0], 0.0, "hue");
    }

    // A tiny negative green made the hue 360 - tiny, which rounds to 360
    @Test
    void hsbHueOfTinyNegativeGreenIsBelow360() {
        for (int exponent = -18; exponent <= -12; exponent++) {
            double e = Math.pow(10.0, exponent);
            double[] hsb = Hsb.INSTANCE.fromParent(new double[] {255.0, -e, 0.0});

            assertTrue(hsb[0] >= 0.0 && hsb[0] < 360.0, "e = " + e + ": hue " + hsb[0]);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radialSpaces")
    void blackHasHueAndRadialZero(ColorSpace space) {
        double[] black = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), space, new double[] {0.0, 0.0, 0.0});

        assertEquals(0.0, black[space.radialChannel()], 0.0, "radial");
        assertEquals(0.0, black[space.hueChannel()], 0.0, "hue");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radialSpaces")
    void whiteHasHueAndRadialZeroUnlessTheModelGivesItChroma(ColorSpace space) {
        double[] white = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), space, new double[] {255.0, 255.0, 255.0});

        if (WHITE_HAS_CHROMA.contains(space.displayName())) {
            assertTrue(white[space.radialChannel()] > 1e-6 * (space.componentMax(space.radialChannel()) - space.componentMin(space.radialChannel())), "model chroma of white");
            return;
        }

        assertEquals(0.0, white[space.radialChannel()], 0.0, "radial");
        assertEquals(0.0, white[space.hueChannel()], 0.0, "hue");
    }

    // The hue of every color of a coarse sRGB cube, including the reds that gave 360 before, is in [0, 360)
    @ParameterizedTest(name = "{0}")
    @MethodSource("cylindricalSpaces")
    void hueIsInZeroTo360(ColorSpace space) {
        for (int r = 0; r <= 255; r += 51) {
            for (int g = 0; g <= 255; g += 51) {
                for (int b = 0; b <= 255; b += 51) {
                    double[] raw = {r, g, b};
                    double viaSrgb = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), space, raw)[space.hueChannel()];
                    double[] xyz = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), XyzD65.INSTANCE, raw);
                    double viaXyz = ColorConverter.convertRaw(XyzD65.INSTANCE, space, xyz)[space.hueChannel()];

                    assertTrue(viaSrgb >= 0.0 && viaSrgb < 360.0, () -> Arrays.toString(raw) + ": hue " + viaSrgb);
                    assertTrue(viaXyz >= 0.0 && viaXyz < 360.0, () -> Arrays.toString(raw) + " through XYZ: hue " + viaXyz);
                }
            }
        }
    }
}
