package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.MappingMode;
import colorimetry.engine.ColorConverter;
import colorimetry.mapping.HuePreserving;
import colorimetry.mapping.Stepwise;
import colorimetry.registry.MappingModeRegistry;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmyk;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The gamut mapping modes. The stepwise mode is the converter's own
 * mapping. The hue-preserving mode converts a color that converts without
 * mapping at any step as the stepwise mode does, bit for bit, and brings
 * any other color inside the target's gamut at the OkLCh hue and lightness
 * that was asked for, by reducing chroma; a lightness whose gray is outside
 * the target's gamut is first moved to the nearest in-gamut gray.
 *
 * Every registered space is a source, with its golden samples, and a
 * target; an OkLCh grid, with lightness also below 0 and above 1, covers
 * colors of clear hue. No input array is written.
 *
 * Hue and lightness are checked in fully bounded targets. A partially
 * bounded target bounds only lightness-like channels, and its conversion
 * need not return a mapped color: HCT reads XYB (0, 0.04227, 0.80313),
 * mapped to OkLCh chroma 1.18 at the edge of its tone range, back as a
 * different color, and CIE Luv loses hue next to L* = 0.
 */
class MappingModeTests {
    // Largest hue error of a mapped color, in degrees
    private static final double HUE_TOLERANCE = 1e-4;

    // Largest lightness error of a mapped color, in OkLCh units. The mapping keeps the lightness exactly;
    // reading the result back to OkLCh adds float error, up to 1.1e-12 in ROMM RGB Linear
    private static final double LIGHTNESS_TOLERANCE = 1e-11;

    // Fraction of OkLCh's chroma range above which a mapped color has a hue to check
    private static final double CHROMA_FRACTION = 0.01;

    private static final ColorSpace LCH = Oklch.INSTANCE;
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    @Test
    void theRegistryHoldsBothModes() {
        List<MappingMode> modes = MappingModeRegistry.INSTANCE.getEntries();

        assertTrue(modes.contains(Stepwise.INSTANCE));
        assertTrue(modes.contains(HuePreserving.INSTANCE));
    }

    @Test
    void stepwiseIsTheConverter() {
        for (double[] raw : GoldenConversionSnapshot.samples(LCH)) {
            assertArrayEquals(ColorConverter.convert(LCH, SRGB, raw), Stepwise.INSTANCE.map(LCH, SRGB, raw));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void goldenSamplesMapIntoEveryTarget(ColorSpace source) {
        for (ColorSpace target : targets()) {
            for (double[] raw : GoldenConversionSnapshot.samples(source)) {
                check(source, target, raw);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void oklchGridMapsAtItsHueAndLightness(ColorSpace target) {
        for (double[] raw : oklchGrid()) {
            check(LCH, target, raw);
        }
    }

    // OkLCh lightness 1.2 is brighter than sRGB white: the gray at chroma 0 is outside, so the lightness moves to white first
    @Test
    void lightnessBeyondTheGrayRangeMovesToTheNearestGray() {
        double[] bright = {1.2, 0.1, 30.0};
        double[] white = HuePreserving.INSTANCE.map(LCH, SRGB, bright);
        double[] dark = {-0.2, 0.1, 30.0};
        double[] black = HuePreserving.INSTANCE.map(LCH, SRGB, dark);

        assertTrue(SRGB.isWithinGamut(white, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> Arrays.toString(white));
        assertTrue(SRGB.isWithinGamut(black, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> Arrays.toString(black));
        assertArrayEquals(new double[] {255.0, 255.0, 255.0}, white, 1e-4);
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, black, 1e-4);
        assertArrayEquals(new double[] {1.2, 0.1, 30.0}, bright);
        assertArrayEquals(new double[] {-0.2, 0.1, 30.0}, dark);
    }

    // A mapped OkLCh color (chroma 0.3 at hue 150 is outside sRGB) and one inside: neither input array is written
    @Test
    void theInputArrayIsNeverWritten() {
        double[] outside = {0.6, 0.3, 150.0};
        double[] inside = {0.6, 0.05, 150.0};

        HuePreserving.INSTANCE.map(LCH, Cmyk.INSTANCE, outside);
        HuePreserving.INSTANCE.map(LCH, Cmyk.INSTANCE, inside);

        assertArrayEquals(new double[] {0.6, 0.3, 150.0}, outside);
        assertArrayEquals(new double[] {0.6, 0.05, 150.0}, inside);
    }

    @Test
    void colorValueToUsesTheMode() {
        ColorValue color = ColorValue.of(LCH, 0.6, 0.3, 150.0);
        double[] stepwise = color.to(SRGB).get();
        double[] huePreserving = color.to(SRGB, HuePreserving.INSTANCE).get();

        assertArrayEquals(stepwise, color.to(SRGB, Stepwise.INSTANCE).get());
        assertArrayEquals(ColorValue.of(SRGB, HuePreserving.INSTANCE.map(LCH, SRGB, new double[] {0.6, 0.3, 150.0})).get(), huePreserving);
        assertArrayEquals(color.get(), color.to(LCH, HuePreserving.INSTANCE).get());
        assertArrayEquals(new double[] {0.6, 0.3, 150.0}, color.get());
    }

    /**
     * Checks one hue-preserving conversion: the input is not written; finite
     * input whose stepwise result is finite gives a finite result; a finite
     * result is inside the target's gamut; a color that converts without
     * mapping at any step (and, on a path that only goes down from the
     * source, inside the target's gamut) converts bit for bit as stepwise;
     * in a fully
     * bounded target, a mapped color of enough chroma, whose lightness has
     * its gray inside the gamut, keeps its OkLCh hue and lightness.
     */
    private static void check(ColorSpace source, ColorSpace target, double[] raw) {
        double[] copy = raw.clone();
        double[] result = HuePreserving.INSTANCE.map(source, target, raw);
        double[] stepwise = ColorConverter.convert(source, target, raw);
        String label = source.displayName() + " " + Arrays.toString(raw) + " -> " + target.displayName() + " " + Arrays.toString(result);

        assertArrayEquals(copy, raw, () -> label + ": input written");

        if (isFinite(raw) && isFinite(stepwise)) {
            assertTrue(isFinite(result), () -> label + ": not finite");
        }

        if (!isFinite(result)) {
            return;
        }

        assertTrue(target.isWithinGamut(result, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> label + ": outside the gamut");

        // The converter does not check the source's values: on a path that only goes down, unmapped values must be inside the gamut
        double[] direct = ColorConverter.convertIfInGamut(source, target, raw);
        boolean unmapped = direct != null && isFinite(direct) && (!descends(target, source) || target.isWithinGamut(direct, 0.0, ColorConverter.GAMUT_TOLERANCE));

        if (unmapped) {
            assertTrue(Arrays.equals(stepwise, result), () -> label + ": differs from stepwise " + Arrays.toString(stepwise));

            return;
        }

        double[] intended = ColorConverter.convertRaw(source, LCH, raw);
        double[] back = ColorConverter.convertRaw(target, LCH, result);
        double threshold = CHROMA_FRACTION * (LCH.componentMax(1) - LCH.componentMin(1));
        double[] gray = ColorConverter.convertRaw(LCH, target, new double[] {intended[0], 0.0, intended[2]});

        if (!target.isBounded() || !isFinite(intended) || back[1] <= threshold || !target.isWithinGamut(gray, 0.0, ColorConverter.GAMUT_TOLERANCE)) {
            return;
        }

        double difference = Math.abs(back[2] - intended[2]) % 360.0;
        double angle = Math.min(difference, 360.0 - difference);

        assertTrue(angle <= HUE_TOLERANCE, () -> label + ": hue moved " + angle);
        assertEquals(intended[0], back[0], LIGHTNESS_TOLERANCE, () -> label + ": lightness moved");
    }

    /**
     * @return true if the space is the ancestor or one of its descendants
     */
    private static boolean descends(ColorSpace space, ColorSpace ancestor) {
        for (ColorSpace s = space; s != null; s = s.parentSpace()) {
            if (s == ancestor) {
                return true;
            }
        }

        return false;
    }

    /**
     * @return every registered space
     */
    private static List<ColorSpace> targets() {
        return TestSpaces.registered().map(Named::getPayload).collect(Collectors.toList());
    }

    /**
     * @return OkLCh colors: lightness -0.1 to 1.1 in steps of 0.1, chroma
     *         0.05 to 0.4 in steps of 0.05, hue every 15 degrees
     */
    private static List<double[]> oklchGrid() {
        List<double[]> grid = new ArrayList<>();

        for (int l = -1; l <= 11; l++) {
            for (int c = 1; c <= 8; c++) {
                for (int h = 0; h < 360; h += 15) {
                    grid.add(new double[] {l / 10.0, c * 0.05, h});
                }
            }
        }

        return grid;
    }

    private static boolean isFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }
}
