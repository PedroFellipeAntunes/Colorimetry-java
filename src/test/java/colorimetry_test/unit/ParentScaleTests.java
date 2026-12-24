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
import colorimetry_test.utils.RescaledRgb;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * Spaces built on any RGB space (HSB, HSL, HSI, HCB, HCL, HCY, HSP, HWB and
 * CMY) read the raw values of their parent by each parent channel's own
 * range. The same color gives the same result whether the parent stores
 * channels in [0, 255] (BT.709 Linear), in [0, 1] unbounded or in [16, 235]
 * (test-only rescaled BT.709 Linear), colors outside the gamut included,
 * and converts back to the parent's values.
 */
class ParentScaleTests {
    private static final double TOLERANCE = 1e-12;

    // Colors as fractions from black to white: black, grays, white, one chromatic color and two outside the gamut
    private static final double[][] FRACTIONS = {
        {0.0, 0.0, 0.0},
        {0.25, 0.25, 0.25},
        {0.5, 0.5, 0.5},
        {1.0, 1.0, 1.0},
        {0.8, 0.4, 0.1},
        {-0.5, 0.5, 1.5},
        {1.5, -0.5, 0.25}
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
            Named.of("HWB", (Function<RgbLike, ColorSpace>) Hwb::of),
            Named.of("CMY", (Function<RgbLike, ColorSpace>) Cmy::of)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void sameColorInAnyParentRange(Function<RgbLike, ColorSpace> factory) {
        RgbLike byteParent = Bt709.INSTANCE;
        ColorSpace onByte = factory.apply(byteParent);

        for (RgbLike parent : new RgbLike[] {RescaledRgb.UNIT, RescaledRgb.VIDEO}) {
            ColorSpace onParent = factory.apply(parent);

            for (double[] fraction : FRACTIONS) {
                double[] fromParent = onParent.fromParent(scaled(fraction, parent));
                double[] fromByte = onByte.fromParent(scaled(fraction, byteParent));
                String label = parent.displayName() + " " + Arrays.toString(fraction);

                assertArrayEquals(fromByte, fromParent, TOLERANCE, label);

                // Back to the parent, as fractions: the same as through BT.709 (HCB and HCL limit colors outside the gamut)
                assertArrayEquals(fractions(onByte.toParent(fromByte), byteParent), fractions(onParent.toParent(fromParent), parent), TOLERANCE, label + " back to the parent");
            }
        }
    }

    /**
     * Maps raw channel values of a parent to fractions from black to white.
     *
     * @param raw raw channel values
     * @param parent RGB space whose range is [black, white]
     * @return channel fractions
     */
    private static double[] fractions(double[] raw, RgbLike parent) {
        double[] fraction = new double[raw.length];

        for (int i = 0; i < raw.length; i++) {
            fraction[i] = (raw[i] - parent.componentMin(i)) / (parent.componentMax(i) - parent.componentMin(i));
        }

        return fraction;
    }

    /**
     * Maps fractions from black to white to raw channel values of a parent.
     *
     * @param fraction channel fractions
     * @param parent RGB space whose range is [black, white]
     * @return raw channel values
     */
    private static double[] scaled(double[] fraction, RgbLike parent) {
        double[] raw = new double[fraction.length];

        for (int i = 0; i < fraction.length; i++) {
            raw[i] = parent.componentMin(i) + fraction[i] * (parent.componentMax(i) - parent.componentMin(i));
        }

        return raw;
    }
}
