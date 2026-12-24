package colorimetry_test.unit;

import colorimetry.spaces.rgb.Ryb;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RYB: the trilinear map of Gossett and Chen (corners and the text's worked
 * example), and its inverse, which returns a real solution of the trilinear
 * system for every 8-bit sRGB color, inside the RYB gamut or not.
 *
 * Every color of the 8-bit grid with step 15 (4158 outside the RYB gamut),
 * the colors where the former Newton iteration failed and a root near the
 * red face return to themselves. isWithinBoundsFromParent agrees with
 * converting and checking, and (300, -255, -150), which has no real
 * solution, gives NaN.
 */
class RybTests {
    // sRGB colors on which a Newton iteration without limits (1000 steps) found no solution
    private static final int[][] NEWTON_FAILURES = {
        {1, 11, 242},
        {1, 18, 231},
        {1, 44, 234},
        {3, 0, 251},
        {3, 37, 222},
        {4, 14, 150},
        {5, 13, 149},
        {6, 2, 191},
        {6, 6, 220},
        {6, 7, 189},
        {10, 2, 255},
        {10, 10, 238},
        {11, 9, 234},
        {12, 2, 183},
        {21, 2, 172},
        {26, 3, 246},
        {26, 4, 206},
        {28, 23, 243},
        {31, 9, 167},
        {33, 6, 219},
        {33, 9, 169},
        {40, 4, 184},
        {48, 1, 182},
        {91, 3, 209},
        {99, 1, 218}
    };

    /**
     * @param rgb sRGB raw values
     * @return largest difference between the input and RYB to sRGB of sRGB to RYB
     */
    private static double roundTripError(double[] rgb) {
        double[] back = Ryb.INSTANCE.toParent(Ryb.INSTANCE.fromParent(rgb));
        double error = 0.0;

        for (int c = 0; c < 3; c++) {
            error = Math.max(error, Math.abs(back[c] - rgb[c]));
        }

        return error;
    }

    @Test
    void cornersAreThePublishedOnes() {
        double[][] ryb = {{0, 0, 0}, {255, 0, 0}, {0, 255, 0}, {0, 0, 255}, {255, 255, 0}, {255, 0, 255}, {0, 255, 255}, {255, 255, 255}};
        double[][] rgb = {{1.0, 1.0, 1.0}, {1.0, 0.0, 0.0}, {1.0, 1.0, 0.0}, {0.163, 0.373, 0.6}, {1.0, 0.5, 0.0}, {0.5, 0.0, 0.5}, {0.0, 0.66, 0.2}, {0.2, 0.094, 0.0}};

        for (int i = 0; i < ryb.length; i++) {
            double[] expected = {rgb[i][0] * 255.0, rgb[i][1] * 255.0, rgb[i][2] * 255.0};

            assertArrayEquals(expected, Ryb.INSTANCE.toParent(ryb[i]), 1e-12, "corner " + i);
            assertArrayEquals(ryb[i], Ryb.INSTANCE.fromParent(expected), 1e-9, "inverse of corner " + i);
        }
    }

    // Gossett and Chen, section 2.1, p. 2: RYB (1, 0.5, 0.25) is RGB (0.8375, 0.19925, 0.0625)
    @Test
    void workedExampleOfTheText() {
        double[] ryb = {255.0, 127.5, 63.75};
        double[] rgb = {0.8375 * 255.0, 0.19925 * 255.0, 0.0625 * 255.0};

        assertArrayEquals(rgb, Ryb.INSTANCE.toParent(ryb), 1e-12);
        assertArrayEquals(ryb, Ryb.INSTANCE.fromParent(rgb), 1e-9);
    }

    // Grid of the 8-bit cube with step 15 (5832 colors, 4158 outside the RYB gamut)
    @Test
    void everyGridColorReturnsToItself() {
        List<String> failures = new ArrayList<>();
        int outside = 0;

        for (int r = 0; r <= 255; r += 15) {
            for (int g = 0; g <= 255; g += 15) {
                for (int b = 0; b <= 255; b += 15) {
                    double[] rgb = {r, g, b};
                    double[] ryb = Ryb.INSTANCE.fromParent(rgb);

                    for (double v : ryb) {
                        if (v < 0.0 || v > 255.0) {
                            outside++;
                            break;
                        }
                    }

                    if (!(roundTripError(rgb) <= 1e-9)) {
                        failures.add(r + "," + g + "," + b);
                    }
                }
            }
        }

        assertTrue(failures.isEmpty(), () -> failures.size() + " colors do not return: " + failures);
        assertTrue(outside > 4000, "the grid covers colors outside the RYB gamut: " + outside);
    }

    @Test
    void colorsWhereNewtonFailedReturnToThemselves() {
        for (int[] color : NEWTON_FAILURES) {
            double[] rgb = {color[0], color[1], color[2]};

            assertTrue(roundTripError(rgb) <= 1e-9, () -> rgb[0] + "," + rgb[1] + "," + rgb[2] + " error " + roundTripError(rgb));
        }
    }

    // R just above 255 and B near 0: D(b) is close to 0 at the root, which Cramer's rule alone misses
    @Test
    void rootNearTheRedFaceIsFound() {
        double[] rgb = {255.00000000125706, 92.1324908627307, 2.125822898156043};
        double[] ryb = Ryb.INSTANCE.fromParent(rgb);

        assertTrue(roundTripError(rgb) <= 1e-9, () -> "error " + roundTripError(rgb));
        assertTrue(Ryb.INSTANCE.isWithinBounds(ryb, 1e-6, 0.0), () -> Arrays.toString(ryb));
    }

    // The gamut test of the bisection gives the answer of converting and checking
    @Test
    void boundsTestFromRgbAgreesWithConverting() {
        List<String> failures = new ArrayList<>();
        double[] offsets = {-1.0, -1e-6, -1e-9, 0.0, 1e-9, 1e-6, 1.0};

        for (int r = 0; r <= 255; r += 15) {
            for (int g = 0; g <= 255; g += 15) {
                for (int b = 0; b <= 255; b += 15) {
                    for (double offset : offsets) {
                        double[] rgb = {r + offset, g, b - offset};
                        boolean fast = Ryb.INSTANCE.isWithinBoundsFromParent(rgb, 1e-6, 0.0);
                        boolean full = Ryb.INSTANCE.isWithinBounds(Ryb.INSTANCE.fromParent(rgb), 1e-6, 0.0);

                        if (fast != full) {
                            failures.add(rgb[0] + "," + rgb[1] + "," + rgb[2]);
                        }
                    }
                }
            }
        }

        assertTrue(failures.isEmpty(), () -> failures.size() + " answers differ: " + failures);
    }

    // (300, -255, -150): the trilinear system has no real solution (G has no real root, by an exact count)
    @Test
    void anRgbValueWithNoSolutionGivesNaN() {
        double[] ryb = Ryb.INSTANCE.fromParent(new double[] {300.0, -255.0, -150.0});

        assertTrue(Double.isNaN(ryb[0]) && Double.isNaN(ryb[1]) && Double.isNaN(ryb[2]));
    }
}
