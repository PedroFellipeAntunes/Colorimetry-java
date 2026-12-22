package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.hue.Hcb;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.hue.Hwb;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmy;
import colorimetry.types.RgbLike;
import colorimetry_test.utils.UnitRangeRgb;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * Spaces built on any RGB space read the raw values of their parent in the
 * parent's own range: the same color gives the same result whether the parent
 * stores channels in [0, 1] (a test-only rescaled BT.709 Linear) or in
 * [0, 255] (BT.709 Linear).
 */
class ParentScaleTests {
    private static final double TOLERANCE = 1e-12;

    // Colors as fractions of the channel maximum: black, grays, white and one chromatic color
    private static final double[][] FRACTIONS = {
        {0.0, 0.0, 0.0},
        {0.25, 0.25, 0.25},
        {0.5, 0.5, 0.5},
        {1.0, 1.0, 1.0},
        {0.8, 0.4, 0.1}
    };

    /**
     * Factories of every space whose parent is any RGB space.
     *
     * @return named factories taking the parent
     */
    static Stream<Named<Function<RgbLike, ColorSpace>>> factories() {
        return Stream.of(
            Named.of("HSB", (Function<RgbLike, ColorSpace>) Hsb::of),
            Named.of("HSL", (Function<RgbLike, ColorSpace>) Hsl::of),
            Named.of("HSI", (Function<RgbLike, ColorSpace>) Hsi::of),
            Named.of("HCB", (Function<RgbLike, ColorSpace>) Hcb::of),
            Named.of("HCL", (Function<RgbLike, ColorSpace>) Hcl::of),
            Named.of("HCY", (Function<RgbLike, ColorSpace>) Hcy::of),
            Named.of("HSP", (Function<RgbLike, ColorSpace>) Hsp::of),
            Named.of("HwB", (Function<RgbLike, ColorSpace>) Hwb::of),
            Named.of("CMY", (Function<RgbLike, ColorSpace>) Cmy::of)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void sameColorInEitherParentRange(Function<RgbLike, ColorSpace> factory) {
        RgbLike unitParent = UnitRangeRgb.INSTANCE;
        RgbLike byteParent = Bt709.INSTANCE;
        ColorSpace onUnit = factory.apply(unitParent);
        ColorSpace onByte = factory.apply(byteParent);

        for (double[] fraction : FRACTIONS) {
            double[] unitColor = scaled(fraction, unitParent.componentMax(0));
            double[] byteColor = scaled(fraction, byteParent.componentMax(0));
            double[] fromUnit = onUnit.fromParent(unitColor);
            String color = Arrays.toString(fraction);

            assertArrayEquals(onByte.fromParent(byteColor), fromUnit, TOLERANCE, color);
            assertArrayEquals(unitColor, onUnit.toParent(fromUnit), TOLERANCE, color + " back to the parent");
        }
    }

    /**
     * Scales fractions of the channel maximum to raw channel values.
     *
     * @param fraction channel fractions
     * @param max channel maximum
     * @return raw channel values
     */
    private static double[] scaled(double[] fraction, double max) {
        return new double[] {fraction[0] * max, fraction[1] * max, fraction[2] * max};
    }
}
