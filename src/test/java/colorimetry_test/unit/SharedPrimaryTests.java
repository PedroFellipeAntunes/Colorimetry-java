package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.perceptual.Xyb;
import colorimetry.spaces.rgb.AdobeRgb;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.EbuTech3213;
import colorimetry.spaces.xyz.XyzE;
import colorimetry.types.RgbLike;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Float noise around a bound is set onto the bound, so a later transfer
 * curve cannot amplify it. Two registered RGB spaces share a primary when
 * their primaries have the same chromaticity in CIE XYZ E. The colors of a
 * space made only of shared primaries (a shared primary at its maximum, and
 * the secondary of two shared primaries) lie on the boundary of the other
 * space when they are inside it: such a color converted there and back
 * returns within {@link ColorConverter#GAMUT_TOLERANCE} of each channel's
 * range. A color made of shared primaries that is outside the other space
 * (sRGB blue is brighter than the blue of EBU Tech. 3213) is gamut mapped,
 * and is left out.
 *
 * Before the snap, sRGB (255, 0, 0) came back from Adobe RGB (1998) Gamma
 * as (254.9999, 0.0031, 0.0031), and XYB black reached EBU Tech. 3213 Gamma
 * as (1.80, 1.80, 1.80).
 */
class SharedPrimaryTests {
    // Chromaticity difference below which two primaries are the same
    private static final double SAME_CHROMATICITY = 1e-9;

    // Range tolerance within which a color counts as inside the other space: float noise only
    private static final double INSIDE = 1e-12;

    // The colors of the current registry that the round trip covers
    private static final int COLORS_INSIDE = 236;

    /**
     * @return every ordered pair of registered RGB spaces that share a primary
     */
    static Stream<Arguments> pairs() {
        List<Arguments> cases = new ArrayList<>();

        for (ColorSpace a : rgbSpaces()) {
            for (ColorSpace b : rgbSpaces()) {
                if (a != b && shareAPrimary(a, b)) {
                    cases.add(Arguments.of(Named.of(a.displayName(), a), Named.of(b.displayName(), b)));
                }
            }
        }

        return cases.stream();
    }

    @ParameterizedTest(name = "{0} through {1}")
    @MethodSource("pairs")
    void sharedPrimariesRoundTripWithoutNoise(ColorSpace a, ColorSpace b) {
        for (double[] color : colorsInside(a, b)) {
            double[] back = ColorConverter.convert(b, a, ColorConverter.convert(a, b, color));

            for (int i = 0; i < color.length; i++) {
                double tolerance = ColorConverter.GAMUT_TOLERANCE * (a.componentMax(i) - a.componentMin(i));
                int channel = i;

                assertTrue(Math.abs(back[i] - color[i]) <= tolerance, () -> Arrays.toString(color) + " came back as " + Arrays.toString(back) + " (channel " + channel + ")");
            }
        }
    }

    @Test
    void theRoundTripCoversEveryColorInside() {
        int count = 0;

        for (ColorSpace a : rgbSpaces()) {
            for (ColorSpace b : rgbSpaces()) {
                if (a != b && shareAPrimary(a, b)) {
                    count += colorsInside(a, b).size();
                }
            }
        }

        assertEquals(COLORS_INSIDE, count);
    }

    // The snap writes into the step's result, a new array: the caller's array is never written
    @Test
    void theInputArrayIsLeftUnchangedWhenAValueIsSnapped() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace adobe = AdobeRgb.INSTANCE.gamma();

        // sRGB red: green and blue are snapped onto 0 in Adobe RGB (1998) Linear
        double[] red = {255.0, 0.0, 0.0};
        double[] converted = ColorConverter.convert(srgb, adobe, red);

        assertArrayEquals(new double[] {255.0, 0.0, 0.0}, red);
        assertArrayEquals(new double[] {0.0, 0.0}, new double[] {converted[1], converted[2]});

        double[] raw = ColorConverter.convertRaw(srgb, adobe, red);

        assertArrayEquals(new double[] {255.0, 0.0, 0.0}, red);
        assertTrue(raw[1] != 0.0, () -> "convertRaw " + Arrays.toString(raw));

        // Red 254.999999745 is 254.99999941990532 in BT.709 Linear, within the tolerance of 255, and is snapped onto it
        double[] nearRed = {254.999999745, 127.5, 127.5};
        double[] parent = ColorConverter.mapToParent(srgb, nearRed);

        assertArrayEquals(new double[] {254.999999745, 127.5, 127.5}, nearRed);
        assertEquals(255.0, parent[0]);
    }

    @Test
    void xybBlackIsBlackInEbuTech3213Gamma() {
        double[] black = ColorConverter.convert(Xyb.INSTANCE, EbuTech3213.INSTANCE.gamma(), new double[] {0.0, 0.0, 0.0});

        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, black);
    }

    @Test
    void aColorOfSharedPrimariesOutsideTheOtherSpaceIsLeftOut() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace ebu = EbuTech3213.INSTANCE.gamma();
        double[] blue = {0.0, 0.0, srgb.componentMax(2)};

        assertTrue(shareAPrimary(srgb, ebu));
        assertFalse(colorsInside(srgb, ebu).stream().anyMatch(c -> Arrays.equals(c, blue)));
    }

    /**
     * @return the registered RGB spaces, linear and encoded
     */
    private static List<ColorSpace> rgbSpaces() {
        return TestSpaces.registeredOfType(RgbLike.class).map(Named::getPayload).map(s -> (ColorSpace) s).collect(Collectors.toList());
    }

    /**
     * @param a first space
     * @param b second space
     * @return true if a primary of a has the chromaticity of a primary of b
     */
    private static boolean shareAPrimary(ColorSpace a, ColorSpace b) {
        boolean[] shared = sharedPrimaries(a, b);

        return shared[0] || shared[1] || shared[2];
    }

    /**
     * @param a space whose primaries are tested
     * @param b other space
     * @return for each primary of a, whether b has a primary of the same chromaticity
     */
    private static boolean[] sharedPrimaries(ColorSpace a, ColorSpace b) {
        boolean[] shared = new boolean[3];

        for (int i = 0; i < 3; i++) {
            double[] xyA = chromaticity(a, primary(a, i));

            for (int j = 0; j < 3; j++) {
                double[] xyB = chromaticity(b, primary(b, j));

                if (Math.abs(xyA[0] - xyB[0]) < SAME_CHROMATICITY && Math.abs(xyA[1] - xyB[1]) < SAME_CHROMATICITY) {
                    shared[i] = true;
                }
            }
        }

        return shared;
    }

    /**
     * The primaries and secondaries of a made only of primaries it shares
     * with b, that lie inside b up to float noise.
     *
     * @param a space of the colors
     * @param b other space
     * @return raw values in a
     */
    private static List<double[]> colorsInside(ColorSpace a, ColorSpace b) {
        boolean[] shared = sharedPrimaries(a, b);
        List<double[]> colors = new ArrayList<>();

        // Masks of one or two primaries: red, green, blue, yellow, magenta, cyan
        for (int mask = 1; mask < 7; mask++) {
            double[] color = new double[3];
            boolean madeOfShared = true;

            for (int i = 0; i < 3; i++) {
                if ((mask >> i & 1) == 1) {
                    madeOfShared &= shared[i];
                    color[i] = a.componentMax(i);
                }
            }

            if (madeOfShared && b.isWithinBounds(ColorConverter.convertRaw(a, b, color), 0.0, INSIDE)) {
                colors.add(color);
            }
        }

        return colors;
    }

    /**
     * @param space RGB space
     * @param i channel of the primary
     * @return the primary at the channel's maximum, in raw values
     */
    private static double[] primary(ColorSpace space, int i) {
        double[] raw = new double[3];
        raw[i] = space.componentMax(i);

        return raw;
    }

    /**
     * @param space space of the values
     * @param raw raw values
     * @return x and y of the values in CIE XYZ E
     */
    private static double[] chromaticity(ColorSpace space, double[] raw) {
        double[] xyz = ColorConverter.convertRaw(space, XyzE.INSTANCE, raw);
        double sum = xyz[0] + xyz[1] + xyz[2];

        return new double[] {xyz[0] / sum, xyz[1] / sum};
    }
}
