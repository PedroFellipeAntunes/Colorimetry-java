package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.cie.CieLuv;
import colorimetry.spaces.hue.Hpluv;
import colorimetry.spaces.hue.Hsluv;
import colorimetry.spaces.perceptual.IgPgTg;
import colorimetry.spaces.perceptual.Ipt;
import colorimetry.spaces.perceptual.OkHsl;
import colorimetry.spaces.perceptual.OkHsv;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Xyb;
import colorimetry.spaces.rgb.Aces2065;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.DisplayP3;
import colorimetry.spaces.xyz.Xyy;
import colorimetry.spaces.xyz.XyzD50;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Published reference values: white and grays are neutral, sRGB red matches
 * Lindbloom (CIE Lab, Luv) and Ottosson (Oklab, OkHSL), IgPgTg matches the
 * colour-science transcription of Hellwig and Fairchild (2020), IPT matches
 * the colour-science transcription of Ebner (1998), XYB follows libjxl, and CIE Lab
 * is continuous at its epsilon threshold, with no jump in the region around it.
 */
class ReferenceTests {
    // CIE 15:2004 exact constants of L*: epsilon (6/29)^3 and kappa (29/3)^3
    private static final double CIE_EPSILON = 216.0 / 24389.0;
    private static final double CIE_KAPPA = 24389.0 / 27.0;

    private static final ColorValue RED = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0);

    @Test
    void whiteIsNeutral() {
        ColorValue white = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 255, 255);

        assertArrayEquals(new double[] {100, 0, 0}, white.to(CieLab.INSTANCE).get(), 1e-3);
        assertArrayEquals(new double[] {1, 0, 0}, white.to(Oklab.INSTANCE).get(), 1e-9);
    }

    @Test
    void graysAreNeutral() {
        for (int v : new int[] {1, 17, 64, 119, 128, 200, 254}) {
            double[] lab = ColorValue.of(Bt709.INSTANCE.gamma(), v, v, v).to(CieLab.INSTANCE).get();
            double[] ok = ColorValue.of(Bt709.INSTANCE.gamma(), v, v, v).to(Oklab.INSTANCE).get();

            assertEquals(0.0, lab[1], 1e-3, "Lab a* gray " + v);
            assertEquals(0.0, lab[2], 1e-3, "Lab b* gray " + v);
            assertEquals(0.0, ok[1], 1e-3, "Oklab a gray " + v);
            assertEquals(0.0, ok[2], 1e-3, "Oklab b gray " + v);
        }
    }

    @Test
    void redLab() {
        assertArrayEquals(new double[] {54.29, 80.81, 69.89}, RED.to(CieLab.INSTANCE).get(), 0.01);
    }

    @Test
    void redLuv() {
        assertArrayEquals(new double[] {53.24, 175.01, 37.76}, RED.to(CieLuv.INSTANCE).get(), 0.01);
    }

    @Test
    void oklabTable() {
        double[][] xyz = {{0.950, 1.000, 1.089}, {1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        double[][] lab = {{1.000, 0.000, 0.000}, {0.450, 1.236, -0.019}, {0.922, -0.671, 0.263}, {0.153, -1.415, -0.449}};

        for (int i = 0; i < xyz.length; i++) {
            assertArrayEquals(lab[i], Oklab.INSTANCE.fromParent(xyz[i]), 1e-3, "XYZ row " + i);
        }
    }

    @Test
    void redOklab() {
        // Ottosson (2020) reference implementation, linear sRGB path. The reference
        // rounds its matrices to 10 decimals and the library uses the double precision
        // of CSS Color 4, so channels agree to 1e-7 and hues to 1e-5 degrees
        assertArrayEquals(new double[] {0.6279553606, 0.2248630611, 0.1258462985}, RED.to(Oklab.INSTANCE).get(), 1e-7);
    }

    @Test
    void redOkhsl() {
        // Ottosson (2021) reference implementation: sRGB red is on the gamut edge, s = 1
        assertArrayEquals(new double[] {29.2338851923, 1.0, 0.5680846525}, RED.to(OkHsl.INSTANCE).get(), 1e-5);
    }

    @Test
    void redOkhsv() {
        // Ottosson (2021) reference implementation (its cusp approximation gives s = 0.99952 for red)
        assertArrayEquals(new double[] {29.2338851923, 0.9995219692, 1.0}, RED.to(OkHsv.INSTANCE).get(), 1e-5);
    }

    @Test
    void redHsluv() {
        // hsluv.org reference implementation
        assertArrayEquals(new double[] {12.1770506301, 100.0, 53.2371155954}, RED.to(Hsluv.INSTANCE).get(), 1e-6);
    }

    // The hsluv snapshot rev4, every other step per channel (512 of its 4096 sRGB colors): CIE Luv,
    // LCHuv, HSLuv and HPLuv.
    // The reference implementation rounds epsilon and kappa and the white's u'v'; the library uses
    // the exact CIE constants, measured at most 2.9e-9 away. The hue of a gray is not compared.
    @Test
    void hsluvSnapshot() throws IOException {
        ColorSpace[] targets = {CieLuv.INSTANCE, CieLchuv.INSTANCE, Hsluv.INSTANCE, Hpluv.INSTANCE};
        int[] hueChannel = {-1, 2, 0, 0};
        int rows = 0;

        try (InputStream in = ReferenceTests.class.getResourceAsStream("/reference/hsluv-snapshot-rev4.tsv")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (line.startsWith("# ")) {
                    continue;
                }

                String[] fields = line.split("\t");
                int hex = Integer.parseInt(fields[0].substring(1), 16);
                double[] rgb = {hex >> 16 & 0xFF, hex >> 8 & 0xFF, hex & 0xFF};
                double chroma = parse(fields[2])[1];

                for (int t = 0; t < targets.length; t++) {
                    double[] expected = parse(fields[1 + t]);
                    double[] actual = ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), targets[t], rgb.clone());

                    for (int c = 0; c < 3; c++) {
                        if (c != hueChannel[t] || chroma >= 1e-8) {
                            assertEquals(expected[c], actual[c], 1e-8, fields[0] + " " + targets[t].displayName() + " channel " + c);
                        }
                    }
                }

                rows++;
            }
        }

        assertEquals(512, rows);
    }

    // Definition: hsluv.org/math. HSLuv saturation is chroma as a percentage of the largest sRGB chroma
    // at the same L* and hue, so saturation 100 is the sRGB gamut boundary: convert leaves the sRGB
    // grid unchanged, up to the snap onto a bound, and maps a color outside sRGB to saturation 100 at most, which is inside BT.709.
    @Test
    void hsluvIsTheSrgbGamut() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace p3 = DisplayP3.INSTANCE.gamma();

        assertTrue(Hsluv.INSTANCE.isBounded());

        for (int c = 0; c < 3; c++) {
            assertTrue(Hsluv.INSTANCE.isChannelBounded(c), "channel " + c);
        }

        // Saturation and lightness range over 100; the snap sets a value within GAMUT_TOLERANCE of a bound onto it, as 99.99999999999997 at sRGB (0, 0, 34)
        for (double[] rgb : srgbGrid()) {
            assertArrayEquals(ColorConverter.convertRaw(srgb, Hsluv.INSTANCE, rgb.clone()), ColorConverter.convert(srgb, Hsluv.INSTANCE, rgb.clone()), ColorConverter.GAMUT_TOLERANCE * 100.0, Arrays.toString(rgb));
        }

        for (double[] rgb : new double[][] {{255.0, 0.0, 0.0}, {0.0, 255.0, 0.0}, {0.0, 0.0, 255.0}, {255.0, 255.0, 0.0}, {0.0, 255.0, 255.0}, {255.0, 0.0, 255.0}}) {
            assertTrue(ColorConverter.convertRaw(p3, Hsluv.INSTANCE, rgb.clone())[1] > 100.0, Arrays.toString(rgb));

            double[] hsluv = ColorConverter.convert(p3, Hsluv.INSTANCE, rgb.clone());

            assertTrue(hsluv[1] <= 100.0, Arrays.toString(rgb) + " saturation " + hsluv[1]);
            assertTrue(srgb.isWithinBounds(ColorConverter.convertRaw(Hsluv.INSTANCE, srgb, hsluv), 1e-6, 0.0), Arrays.toString(rgb));
        }
    }

    // Spaces whose saturation or chromaticity is not bounded, each with a measured reason, leave
    // colors past the nominal limit unchanged in convert:
    // HPLuv saturation 100 is the largest chroma in sRGB for every hue at that L* (hsluv.org/math),
    // and sRGB reaches 1784.2; Okhsl and Okhsv saturation follow an approximation of the sRGB
    // gamut boundary (Ottosson 2021) that the 8-bit sRGB cube passes, up to 1.01234 at (255, 239, 152)
    // and 1.01198 at (0, 30, 157), the maxima over the cube;
    // xyY x and y are in [0, 1] only for nonnegative XYZ, and the ACES 2065-1 primaries are not.
    @Test
    void unboundedSaturationAndChromaticityAreKept() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        double[] green = {0.0, 1.0, 0.0};

        for (ColorSpace target : new ColorSpace[] {Hpluv.INSTANCE, OkHsl.INSTANCE, OkHsv.INSTANCE}) {
            assertTrue(!target.isBounded() && !target.isChannelBounded(1), target.displayName());

            for (double[] rgb : srgbGrid()) {
                assertArrayEquals(ColorConverter.convertRaw(srgb, target, rgb.clone()), ColorConverter.convert(srgb, target, rgb.clone()), target.displayName() + " " + Arrays.toString(rgb));
            }
        }

        assertTrue(ColorConverter.convert(srgb, Hpluv.INSTANCE, new double[] {255.0, 0.0, 0.0})[1] > 100.0);
        assertEquals(1.0123433553973602, ColorConverter.convert(srgb, OkHsl.INSTANCE, new double[] {255.0, 239.0, 152.0})[1], 1e-12);
        assertEquals(1.0119789147057343, ColorConverter.convert(srgb, OkHsv.INSTANCE, new double[] {0.0, 30.0, 157.0})[1], 1e-12);

        double[] xyy = ColorConverter.convert(Aces2065.INSTANCE, Xyy.INSTANCE, green.clone());

        assertArrayEquals(ColorConverter.convertRaw(Aces2065.INSTANCE, Xyy.INSTANCE, green.clone()), xyy);
        assertTrue(xyy[0] < 0.0 && xyy[1] > 1.0, Arrays.toString(xyy));
    }

    /**
     * @return the 8 x 8 x 8 grid of the sRGB cube in steps of 34, the hsluv snapshot subset
     */
    private static double[][] srgbGrid() {
        double[][] grid = new double[512][];
        int i = 0;

        for (int r = 0; r < 8; r++) {
            for (int g = 0; g < 8; g++) {
                for (int b = 0; b < 8; b++) {
                    grid[i++] = new double[] {34.0 * r, 34.0 * g, 34.0 * b};
                }
            }
        }

        return grid;
    }

    /**
     * @param text space-separated values
     * @return the values
     */
    private static double[] parse(String text) {
        return Arrays.stream(text.split(" ")).mapToDouble(Double::parseDouble).toArray();
    }

    // Definition: L. Hellwig and M. D. Fairchild, "Using Gaussian Spectra to Derive a Hue-linear Color
    // Space", Journal of Perceptual Imaging 3(2), 2020, doi:10.2352/J.Percept.Imaging.2020.3.2.020401,
    // equations (1) to (5), verified. The article has no worked example; these values are the doctests
    // of XYZ_to_IgPgTg and IgPgTg_to_XYZ in its transcription, colour-science colour/models/igpgtg.py
    // (develop). The doctests print 7 decimals followed by an ellipsis: the digits are truncated.
    @Test
    void igPgTgForward() {
        double[] actual = IgPgTg.INSTANCE.fromParent(new double[] {0.20654008, 0.12197225, 0.05136952});

        assertTruncated(new double[] {0.4242125, 0.1863249, 0.1068922}, actual, 1e-7, "XYZ_to_IgPgTg");
    }

    @Test
    void igPgTgInverse() {
        double[] actual = IgPgTg.INSTANCE.toParent(new double[] {0.42421258, 0.18632491, 0.10689223});

        assertTruncated(new double[] {0.2065400, 0.1219722, 0.0513695}, actual, 1e-7, "IgPgTg_to_XYZ");
    }

    // Definition: F. Ebner, "Derivation and modelling hue uniformity and development of the IPT color
    // space", MSc thesis, RIT, 1998, p. 146 (forward model and coefficients). The thesis has no worked
    // example; these values are the doctests of XYZ_to_IPT and IPT_to_XYZ in colour-science
    // colour/models/ipt.py (develop), a transcription. 7 decimals followed by an ellipsis: truncated.
    @Test
    void iptForward() {
        double[] actual = Ipt.INSTANCE.fromParent(new double[] {0.20654008, 0.12197225, 0.05136952});

        assertTruncated(new double[] {0.3842619, 0.3848730, 0.1888683}, actual, 1e-7, "XYZ_to_IPT");
    }

    @Test
    void iptInverse() {
        double[] actual = Ipt.INSTANCE.toParent(new double[] {0.38426191, 0.38487306, 0.18886838});

        assertTruncated(new double[] {0.2065400, 0.1219722, 0.0513695}, actual, 1e-7, "IPT_to_XYZ");
    }

    // Source: libjxl (BSD-3-Clause), lib/jxl/cms/opsin_params.h lines 20-36 (opsin matrix and bias)
    // and lib/jxl/enc_xyb.cc lines 50-102 (absorbance plus bias, cube root minus the bias's cube root,
    // X = (L' - M') / 2, Y = (L' + M') / 2, B = S'), on linear sRGB with the default intensity target.
    private static final double XYB_BIAS = 0.0037930732552754493;

    // libjxl opsin_image_test.cc VerifyZero (lines 111-120): black is (0, 0, 0)
    @Test
    void xybBlackIsZero() {
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, Xyb.INSTANCE.fromParent(new double[] {0.0, 0.0, 0.0}), 1e-15);
    }

    // libjxl opsin_image_test.cc VerifyGray (lines 122-131): grays have X = 0 and B / Y = kYToBRatio = 1
    @Test
    void xybGraysHaveZeroXAndBEqualToY() {
        for (int v = 1; v < 256; v++) {
            double[] xyb = Xyb.INSTANCE.fromParent(new double[] {v, v, v});

            assertEquals(0.0, xyb[0], 1e-15, "X gray " + v);
            assertEquals(xyb[1], xyb[2], 1e-15, "B - Y gray " + v);
        }
    }

    // Primaries from the libjxl constants: the absorbance of a primary is its matrix column plus the bias
    @Test
    void xybPrimariesFromLibjxlConstants() {
        double[][] columns = {
            {0.30, 0.23, 0.24342268924547819},
            {1.0 - 0.078 - 0.30, 1.0 - 0.078 - 0.23, 0.20476744424496821},
            {0.078, 0.078, 1.0 - 0.24342268924547819 - 0.20476744424496821}
        };

        for (int primary = 0; primary < 3; primary++) {
            double[] rgb = new double[3];
            rgb[primary] = 255.0;
            double l = Math.cbrt(columns[primary][0] + XYB_BIAS) - Math.cbrt(XYB_BIAS);
            double m = Math.cbrt(columns[primary][1] + XYB_BIAS) - Math.cbrt(XYB_BIAS);
            double b = Math.cbrt(columns[primary][2] + XYB_BIAS) - Math.cbrt(XYB_BIAS);

            assertArrayEquals(new double[] {(l - m) / 2.0, (l + m) / 2.0, b}, Xyb.INSTANCE.fromParent(rgb), 1e-15, "primary " + primary);
        }
    }

    /**
     * Asserts that each value starts with the published truncated digits:
     * published <= actual < published + unit, for non-negative values.
     *
     * @param published truncated published values
     * @param actual computed values
     * @param unit value of the last published digit
     * @param label name of the published example
     */
    private static void assertTruncated(double[] published, double[] actual, double unit, String label) {
        for (int i = 0; i < published.length; i++) {
            int channel = i;

            assertTrue(actual[i] >= published[i] && actual[i] < published[i] + unit,
                () -> label + " channel " + channel + ": " + actual[channel] + " does not start with " + published[channel]);
        }
    }

    @Test
    void cieLabContinuousAtEpsilon() {
        // CIE 15:2004 exact constants: both branches meet at 216/24389
        double t = CIE_EPSILON;
        double[] w = XyzD50.INSTANCE.referenceWhite();
        double below = CieLab.INSTANCE.fromParent(new double[] {w[0] * t, Math.nextDown(t), w[2] * t})[0];
        double above = CieLab.INSTANCE.fromParent(new double[] {w[0] * t, Math.nextUp(t), w[2] * t})[0];

        assertEquals(below, above, 1e-9);
    }

    @Test
    void cieLabHasNoJumpNearEpsilon() {
        // Scan Y/Yn across [0.0088, 0.0089], which holds both 216/24389 and the
        // rounded 0.008856: a step in L* larger than the steepest slope (kappa)
        // times the step means the branches do not meet. The rounded constants
        // (0.008856, 7.787) jump by 3.8e-5 here; the bound is 9.0e-7
        double[] w = XyzD50.INSTANCE.referenceWhite();
        double step = 1e-9;
        double bound = CIE_KAPPA * step * (1.0 + 1e-6);
        double previous = CieLab.INSTANCE.fromParent(new double[] {w[0] * 0.0088, 0.0088, w[2] * 0.0088})[0];

        for (int k = 1; k <= 100000; k++) {
            double t = 0.0088 + k * step;
            double l = CieLab.INSTANCE.fromParent(new double[] {w[0] * t, t, w[2] * t})[0];
            double jump = l - previous;

            assertTrue(jump >= 0.0 && jump <= bound, "L* step " + jump + " at Y = " + t);
            previous = l;
        }
    }

    // The linear branch is kappa t itself: a tiny luminance keeps its digits both ways
    @Test
    void lightnessKeepsTinyLuminance() {
        double t = 1e-30;
        double lightness = CIE_KAPPA * t;

        assertEquals(lightness, CieLab.lightnessOf(t), Math.ulp(lightness));
        assertEquals(t, CieLab.relativeYOf(lightness), Math.ulp(t));
    }

    // Both helpers meet at epsilon (L* = 8) from either side
    @Test
    void lightnessHelpersContinuousAtEpsilon() {
        double below = CieLab.lightnessOf(Math.nextDown(CIE_EPSILON));
        double above = CieLab.lightnessOf(Math.nextUp(CIE_EPSILON));
        double yBelow = CieLab.relativeYOf(Math.nextDown(8.0));
        double yAbove = CieLab.relativeYOf(Math.nextUp(8.0));

        assertEquals(8.0, below, 1e-12);
        assertEquals(8.0, above, 1e-12);
        assertEquals(CIE_EPSILON, yBelow, 1e-15);
        assertEquals(CIE_EPSILON, yAbove, 1e-15);
    }
}
