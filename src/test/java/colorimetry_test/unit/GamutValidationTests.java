package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.spaces.hue.Hcb;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmyk;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.BoxGrid;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validation against the gamut of a space whose box is larger than its
 * parent's gamut. ERROR rejects HCB (127.25, 7.47, 6.08), sRGB
 * (-3.54, 15.50, -1.24), naming the parent.
 *
 * For HCB, HCL, HCY, HSI and HSP, on the golden samples and a 21-point grid
 * over the box: every RESOLVE result of finite input is in the gamut, ERROR
 * rejects every value of the box outside it, a value in the gamut is
 * returned as it is, and RESOLVE keeps the hue of a chromatic result. Fixed
 * RESOLVE results of each space are checked too.
 *
 * isBoxWithinParentGamut is derived: true for sRGB, HSB and CMYK (whose
 * parent CMY has it), false for HCB, and false for a space on top of HCB
 * even when its layout declares its box within HCB's box. The gamut check
 * of that space goes on through HCB to sRGB, so ERROR and RESOLVE treat it
 * as they treat HCB.
 */
class GamutValidationTests {
    private static final double TOLERANCE = 1e-6;
    private static final int GRID = 21;

    // A result whose radial channel is above this fraction of its range has a hue to keep
    private static final double CHROMATIC = 0.01;
    private static final double HUE_TOLERANCE = 1e-5;

    // RESOLVE bisects to 1e-6 of each channel's range: results agree with the fixed values to this much
    private static final double RESOLVE_TOLERANCE = 1e-3;

    @Test
    void errorRejectsAValueThatIsNotAColor() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, Hcb.INSTANCE, 127.25, 7.47, 6.08));

        assertEquals("HCB: [127.25, 7.47, 6.08] is within the channel ranges but not a color of sRGB", e.getMessage());
    }

    /**
     * @return the spaces whose box is larger than the parent's gamut
     */
    static Stream<Named<ColorSpace>> largerBoxes() {
        return TestSpaces.spaces(Arrays.<ColorSpace>asList(Hcb.INSTANCE, Hcl.INSTANCE, Hcy.INSTANCE, Hsi.INSTANCE, Hsp.INSTANCE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("largerBoxes")
    void validationFollowsTheGamut(ColorSpace space) {
        List<double[]> samples = new ArrayList<>(GoldenConversionSnapshot.samples(space));
        samples.addAll(BoxGrid.points(space, GRID));
        int hue = space.hueChannel();
        int radial = space.radialChannel();
        double radialRange = space.componentMax(radial) - space.componentMin(radial);

        for (double[] raw : samples) {
            if (!isFinite(raw)) {
                continue;
            }

            double[] clipped = space.clipToBounds(raw);
            double[] resolved = ColorValue.of(ValidationMode.RESOLVE, space, raw).get();
            String label = space.displayName() + " " + Arrays.toString(raw);

            assertTrue(space.isWithinGamut(resolved, TOLERANCE, 0.0), () -> label + " resolved to " + Arrays.toString(resolved));

            if (space.isWithinGamut(clipped, TOLERANCE, 0.0)) {
                assertArrayEquals(ColorValue.of(ValidationMode.NONE, space, clipped).get(), resolved, label);
            } else if (resolved[radial] > CHROMATIC * radialRange) {
                assertEquals(0.0, hueDifference(resolved[hue], clipped[hue]), HUE_TOLERANCE, label);
            }

            if (space.isWithinBounds(raw, 0.0, 0.0)) {
                if (space.isWithinGamut(raw, TOLERANCE, 0.0)) {
                    assertArrayEquals(ColorValue.of(ValidationMode.NONE, space, clipped).get(), ColorValue.of(ValidationMode.ERROR, space, raw).get(), label);
                } else {
                    assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, raw), label);
                }
            }
        }
    }

    /**
     * @return a space, an input outside its gamut and the expected RESOLVE result
     */
    static Stream<Arguments> resolveResults() {
        return Stream.of(
            resolveCase(Hcb.INSTANCE, new double[] {127.25, 7.47, 6.08}, new double[] {127.25, 6.08, 6.08}),
            resolveCase(Hcb.INSTANCE, new double[] {200.0, 80.0, 30.0}, new double[] {200.0, 30.0, 30.0}),
            resolveCase(Hcl.INSTANCE, new double[] {200.0, 80.0, 30.0}, new double[] {200.0, 60.0, 30.0}),
            resolveCase(Hcy.INSTANCE, new double[] {120.0, 60.0, 95.0}, new double[] {120.0, 12.1065, 95.0}),
            resolveCase(Hsi.INSTANCE, new double[] {120.0, 60.0, 95.0}, new double[] {120.0, 2.6316, 95.0}),
            resolveCase(Hsp.INSTANCE, new double[] {120.0, 60.0, 95.0}, new double[] {120.0, 12.5973, 95.0}),
            resolveCase(Hsi.INSTANCE, new double[] {30.0, 100.0, 100.0}, new double[] {0.0, 0.0, 100.0}));
    }

    private static Arguments resolveCase(ColorSpace space, double[] input, double[] expected) {
        return Arguments.of(Named.of(space.displayName(), space), input, expected);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("resolveResults")
    void resolveGivesTheNearestColorAtTheSameHue(ColorSpace space, double[] input, double[] expected) {
        assertArrayEquals(expected, ColorValue.of(ValidationMode.RESOLVE, space, input).get(), RESOLVE_TOLERANCE);
    }

    @Test
    void boxWithinParentGamutIsDerived() {
        assertTrue(Bt709.INSTANCE.gamma().isBoxWithinParentGamut());
        assertTrue(Hsb.INSTANCE.isBoxWithinParentGamut());
        assertTrue(Cmyk.INSTANCE.isBoxWithinParentGamut());
        assertFalse(Hcb.INSTANCE.isBoxWithinParentGamut());
        assertFalse(ScaledHcbSpace.of(false).isBoxWithinParentGamut());
        assertFalse(ScaledHcbSpace.of(true).isBoxWithinParentGamut());
    }

    @Test
    void gamutCheckGoesOnThroughTheParent() {
        for (boolean declared : new boolean[] {false, true}) {
            ColorSpace scaled = ScaledHcbSpace.of(declared);
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, scaled, 127.25, 0.0747, 0.0608));

            assertEquals("Scaled HCB: [127.25, 0.0747, 0.0608] is within the channel ranges but not a color of HCB", e.getMessage());
            assertArrayEquals(new double[] {127.25, 0.0608, 0.0608}, ColorValue.of(ValidationMode.RESOLVE, scaled, 127.25, 0.0747, 0.0608).get(), RESOLVE_TOLERANCE / 100.0);
            assertTrue(scaled.isWithinGamut(new double[] {127.25, 0.05, 0.0608}, TOLERANCE, 0.0));
        }
    }

    /**
     * @param a hue in degrees
     * @param b hue in degrees
     * @return the angle between them, in [0, 180]
     */
    private static double hueDifference(double a, double b) {
        double d = Math.abs(a - b) % 360.0;

        return Math.min(d, 360.0 - d);
    }

    /**
     * @param values values to test
     * @return true if every value is finite
     */
    private static boolean isFinite(double[] values) {
        return Arrays.stream(values).allMatch(Double::isFinite);
    }
}
