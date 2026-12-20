package colorimetry_test.unit;

import colorimetry.ColorValue;
import colorimetry.grayscale.luma.Bt601Luma;
import colorimetry.grayscale.luma.Smpte240mLuma;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Smpte240m;
import colorimetry.types.RgbLike;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Luma coefficients: RgbLike.lumaCoefficients() is the single source. It is
 * the Y-row of the RGB-to-XYZ matrix unless the standard defines its own
 * constants (BT.601, SMPTE 240M), and every luma consumer reads it. HSP is
 * not a luma consumer: its weights are Finley's, fixed by the model.
 */
class LumaTests {
    /**
     * Supplies every registered RgbLike space.
     *
     * @return named RGB spaces
     */
    static Stream<Named<RgbLike>> registeredRgbSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(space -> space instanceof RgbLike)
            .map(space -> Named.of(space.displayName(), (RgbLike) space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredRgbSpaces")
    void coefficientsSumToOne(RgbLike space) {
        double[] luma = space.lumaCoefficients();

        assertEquals(1.0, luma[0] + luma[1] + luma[2], 1e-9);
    }

    @Test
    void bt709MatchesStandard() {
        // ITU-R BT.709-6 item 3.2: 0.2126, 0.7152, 0.0722 (matrix Y-row rounded)
        assertArrayEquals(new double[] {0.2126, 0.7152, 0.0722}, Bt709.INSTANCE.lumaCoefficients(), 5e-5);
    }

    @Test
    void bt601LumaOfGreen() {
        // ITU-R BT.601-7: Y = 0.299 R + 0.587 G + 0.114 B
        ColorValue green = ColorValue.of(Bt601.INSTANCE.gamma(), 0, 255, 0);

        assertEquals(0.587 * 255.0, green.toGrayscale(Bt601Luma.INSTANCE).get(1), 0.6);
    }

    @Test
    void hcyLumaOfGreen() {
        // HCY default parent BT.601 Gamma: Y = Wg = 0.587
        ColorValue green = ColorValue.of(Bt601.INSTANCE.gamma(), 0, 255, 0);

        assertEquals(58.7, green.to(Hcy.INSTANCE).get(2), 1e-6);
    }

    @Test
    void hspUsesFinleyWeights() {
        // Finley: P = sqrt(0.299 R^2 + 0.587 G^2 + 0.114 B^2) over sRGB, so pure green gives 100 * sqrt(0.587)
        ColorValue green = ColorValue.of(Bt709.INSTANCE.gamma(), 0, 255, 0);

        assertEquals(100.0 * Math.sqrt(0.587), green.to(Hsp.INSTANCE).get(2), 1e-6);
    }

    @Test
    void hspWeightsDoNotDependOnParent() {
        // Pure green of a BT.2020 parent: still Finley's 0.587, not BT.2020's luma 0.678
        ColorValue green2020 = ColorValue.of(Bt2020.INSTANCE.gamma(), 0, 255, 0);

        assertEquals(100.0 * Math.sqrt(0.587), green2020.to(Hsp.of(Bt2020.INSTANCE.gamma())).get(2), 1e-6);
    }

    @Test
    void smpte240mLumaOfBlue() {
        // SMPTE 240M: Y = 0.212 R + 0.701 G + 0.087 B
        ColorValue blue = ColorValue.of(Smpte240m.INSTANCE, 0, 0, 255);

        assertEquals(0.087, blue.toGrayscale(Smpte240mLuma.INSTANCE).getNormalized(0), 0.002);
    }
}
