package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.HueInterpolation;
import colorimetry.ValidationMode;
import colorimetry.interpolation.Decreasing;
import colorimetry.interpolation.Increasing;
import colorimetry.interpolation.Longer;
import colorimetry.interpolation.Shorter;
import colorimetry.registry.HueInterpolationRegistry;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.TestSpaces;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The hue modes of ColorValue.lerp: each mode's arc follows its CSS Color 4
 * rule, the CSS examples give their hues, t 0 and t 1 give the two colors,
 * and an achromatic color takes the hue of the other in every mode and
 * every cylindrical space, with hue 0 when both are achromatic.
 */
class HueInterpolationTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    // Signed differences h2 - h1 and the arc of each mode for them, in the order of MODES
    private static final double[] DIFFERENCES = {0, 90, 179, 180, 181, -90, -180, 270};
    private static final HueInterpolation[] MODES = {Shorter.INSTANCE, Longer.INSTANCE, Increasing.INSTANCE, Decreasing.INSTANCE};
    private static final double[][] ARCS = {
        {0, 90, 179, 180, -179, -90, -180, -90},
        {360, -270, -181, 180, 181, 270, -180, 270},
        {0, 90, 179, 180, 181, 270, 180, 270},
        {0, -270, -181, -180, -179, -90, -180, -90}
    };

    private static final double[] FACTORS = {0.25, 0.5, 0.75};

    @Test
    void theRegistryHoldsTheFourModes() {
        assertEquals(List.of(MODES), HueInterpolationRegistry.INSTANCE.getEntries());
    }

    @Test
    void eachModeTakesTheArcOfItsRule() {
        for (int m = 0; m < MODES.length; m++) {
            for (int k = 0; k < DIFFERENCES.length; k++) {
                // A start hue that keeps both hues in [0, 360): 200 for a negative difference, 50 otherwise
                double h1 = DIFFERENCES[k] < 0 ? 200 : 50;
                double h2 = h1 + DIFFERENCES[k];
                String label = MODES[m].displayName() + " d=" + DIFFERENCES[k];

                assertEquals(ARCS[m][k], MODES[m].arc(h1, h2, 360), label);
                // A quarter of each value is exact in binary
                assertEquals(ARCS[m][k] / 4, MODES[m].arc(h1 / 4, h2 / 4, 90), label + " on a period of 90");
            }
        }
    }

    @Test
    void arcsStayInTheRangeOfTheirRule() {
        for (double h1 = 0; h1 < 360; h1 += 7) {
            for (double h2 = 0; h2 < 360; h2 += 11) {
                double shorter = Shorter.INSTANCE.arc(h1, h2, 360);
                double longer = Longer.INSTANCE.arc(h1, h2, 360);
                double increasing = Increasing.INSTANCE.arc(h1, h2, 360);
                double decreasing = Decreasing.INSTANCE.arc(h1, h2, 360);

                assertTrue(Math.abs(shorter) <= 180, "shorter " + h1 + " " + h2);
                assertTrue(Math.abs(longer) >= 180 && Math.abs(longer) <= 360, "longer " + h1 + " " + h2);
                assertTrue(increasing >= 0 && increasing < 360, "increasing " + h1 + " " + h2);
                assertTrue(decreasing <= 0 && decreasing > -360, "decreasing " + h1 + " " + h2);
            }
        }
    }

    @Test
    void theCssExamplesGiveTheirMidpoints() {
        ColorValue red = oklch(0.6, 0.24, 30);
        ColorValue yellow = oklch(0.8, 0.15, 90);
        ColorValue brown = oklch(0.5, 0.1, 30);
        ColorValue turquoise = oklch(0.7, 0.1, 190);
        ColorValue blue = oklch(0.7, 0.1, 230);

        assertArrayEquals(new double[] {0.7, 0.195, 60}, red.lerp(yellow, 0.5, Shorter.INSTANCE).get(), 1e-12);
        assertArrayEquals(new double[] {0.7, 0.195, 240}, red.lerp(yellow, 0.5, Longer.INSTANCE).get(), 1e-12);
        assertArrayEquals(new double[] {0.6, 0.1, 110}, brown.lerp(turquoise, 0.5, Increasing.INSTANCE).get(), 1e-12);
        assertArrayEquals(new double[] {0.6, 0.1, 130}, brown.lerp(blue, 0.5, Increasing.INSTANCE).get(), 1e-12);
        assertArrayEquals(new double[] {0.6, 0.1, 290}, brown.lerp(turquoise, 0.5, Decreasing.INSTANCE).get(), 1e-12);
        assertArrayEquals(new double[] {0.6, 0.1, 310}, brown.lerp(blue, 0.5, Decreasing.INSTANCE).get(), 1e-12);
        assertArrayEquals(red.lerp(yellow, 0.5, Shorter.INSTANCE).get(), red.lerp(yellow, 0.5).get(), "the default is shorter");
    }

    @Test
    void factorsZeroAndOneGiveTheTwoColors() {
        ColorValue from = oklch(0.4, 0.1, 350);
        ColorValue to = oklch(0.8, 0.2, 20);

        for (HueInterpolation mode : MODES) {
            assertArrayEquals(from.get(), from.lerp(to, 0.0, mode).get(), 1e-12, mode.displayName() + " t=0");
            assertArrayEquals(to.get(), from.lerp(to, 1.0, mode).get(), 1e-12, mode.displayName() + " t=1");
        }
    }

    @Test
    void anAchromaticColorTakesTheHueOfTheOther() {
        List<ColorSpace> spaces = TestSpaces.registered(ColorSpace::isCylindrical).map(n -> n.getPayload()).collect(Collectors.toList());
        int tested = 0;

        for (ColorSpace space : spaces) {
            double[] gray = ColorValue.of(ValidationMode.NONE, SRGB, new double[] {0.5, 0.5, 0.5}).to(space).get();
            double[] chromatic = ColorValue.of(ValidationMode.NONE, SRGB, new double[] {0.2, 0.4, 0.9}).to(space).get();

            // A model whose gray has a chroma (incomplete adaptation) has no achromatic gray to test
            if (!space.isAchromatic(gray) || space.isAchromatic(chromatic)) {
                continue;
            }

            tested++;
            ColorValue grayValue = ColorValue.of(ValidationMode.NONE, space, gray);
            ColorValue chromaticValue = ColorValue.of(ValidationMode.NONE, space, chromatic);
            double hue = chromatic[space.hueChannel()];

            for (HueInterpolation mode : MODES) {
                for (double t : FACTORS) {
                    String label = space.displayName() + " " + mode.displayName() + " t=" + t;

                    assertEquals(hue, grayValue.lerp(chromaticValue, t, mode).get()[space.hueChannel()], 1e-12, label);
                    assertEquals(hue, chromaticValue.lerp(grayValue, t, mode).get()[space.hueChannel()], 1e-12, label);
                }
            }
        }

        assertTrue(tested >= spaces.size() / 2, tested + " of " + spaces.size() + " cylindrical spaces tested");
    }

    @Test
    void twoAchromaticColorsGiveHueZero() {
        ColorValue dark = ColorValue.of(ValidationMode.NONE, SRGB, new double[] {0.2, 0.2, 0.2}).to(Oklch.INSTANCE);
        ColorValue light = ColorValue.of(ValidationMode.NONE, SRGB, new double[] {0.7, 0.7, 0.7}).to(Oklch.INSTANCE);

        for (HueInterpolation mode : MODES) {
            for (double t : FACTORS) {
                assertEquals(0.0, dark.lerp(light, t, mode).get()[2], mode.displayName() + " t=" + t);
            }
        }
    }

    @Test
    void onlyACylindricalSpaceHasAchromaticColors() {
        double[] gray = new double[] {0.5, 0.0, 0.0};

        assertFalse(Oklab.INSTANCE.isAchromatic(gray));
        assertTrue(Oklch.INSTANCE.isAchromatic(gray));
        assertFalse(Oklch.INSTANCE.isAchromatic(new double[] {0.5, 0.1, 0.0}));
    }

    /**
     * @param l lightness
     * @param c chroma
     * @param h hue in degrees
     * @return the OkLCh color in NONE mode
     */
    private static ColorValue oklch(double l, double c, double h) {
        return ColorValue.of(ValidationMode.NONE, Oklch.INSTANCE, new double[] {l, c, h});
    }
}
