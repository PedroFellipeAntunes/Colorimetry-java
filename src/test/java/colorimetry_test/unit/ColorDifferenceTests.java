package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.DistanceMetric;
import colorimetry.engine.ColorConverter;
import colorimetry.metric.AbstractDistanceMetric;
import colorimetry.metric.Cie94GraphicArts;
import colorimetry.metric.Cie94Textiles;
import colorimetry.metric.Ciede2000;
import colorimetry.metric.Cmc2To1;
import colorimetry.metric.DeltaEItp;
import colorimetry.metric.DeltaEok;
import colorimetry.metric.DeltaEz;
import colorimetry.metric.Euclidean;
import colorimetry.metric.HyAb;
import colorimetry.registry.MetricRegistry;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.AcesCg;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.DisplayP3;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The color-difference metrics, which compute in a native space: CIEDE2000
 * against the test data of Sharma, Wu and Dalal (2005), CIE94, CMC, HyAB
 * and Delta E ITP against the doctest values of colour-science
 * (colour/difference/delta_e.py), and the conversion of both colors into
 * the native space, raw: no gamut mapping and no clamp of a bounded channel.
 */
class ColorDifferenceTests {
    // Sharma, Wu, Dalal (2005), Table I: L1, a1, b1, L2, a2, b2 and the CIEDE2000 difference, printed to 4 decimals
    private static final double[][] SHARMA = {
        {50.0000, 2.6772, -79.7751, 50.0000, 0.0000, -82.7485, 2.0425},
        {50.0000, 3.1571, -77.2803, 50.0000, 0.0000, -82.7485, 2.8615},
        {50.0000, 2.8361, -74.0200, 50.0000, 0.0000, -82.7485, 3.4412},
        {50.0000, -1.3802, -84.2814, 50.0000, 0.0000, -82.7485, 1.0000},
        {50.0000, -1.1848, -84.8006, 50.0000, 0.0000, -82.7485, 1.0000},
        {50.0000, -0.9009, -85.5211, 50.0000, 0.0000, -82.7485, 1.0000},
        {50.0000, 0.0000, 0.0000, 50.0000, -1.0000, 2.0000, 2.3669},
        {50.0000, -1.0000, 2.0000, 50.0000, 0.0000, 0.0000, 2.3669},
        {50.0000, 2.4900, -0.0010, 50.0000, -2.4900, 0.0009, 7.1792},
        {50.0000, 2.4900, -0.0010, 50.0000, -2.4900, 0.0010, 7.1792},
        {50.0000, 2.4900, -0.0010, 50.0000, -2.4900, 0.0011, 7.2195},
        {50.0000, 2.4900, -0.0010, 50.0000, -2.4900, 0.0012, 7.2195},
        {50.0000, -0.0010, 2.4900, 50.0000, 0.0009, -2.4900, 4.8045},
        {50.0000, -0.0010, 2.4900, 50.0000, 0.0010, -2.4900, 4.8045},
        {50.0000, -0.0010, 2.4900, 50.0000, 0.0011, -2.4900, 4.7461},
        {50.0000, 2.5000, 0.0000, 50.0000, 0.0000, -2.5000, 4.3065},
        {50.0000, 2.5000, 0.0000, 73.0000, 25.0000, -18.0000, 27.1492},
        {50.0000, 2.5000, 0.0000, 61.0000, -5.0000, 29.0000, 22.8977},
        {50.0000, 2.5000, 0.0000, 56.0000, -27.0000, -3.0000, 31.9030},
        {50.0000, 2.5000, 0.0000, 58.0000, 24.0000, 15.0000, 19.4535},
        {50.0000, 2.5000, 0.0000, 50.0000, 3.1736, 0.5854, 1.0000},
        {50.0000, 2.5000, 0.0000, 50.0000, 3.2972, 0.0000, 1.0000},
        {50.0000, 2.5000, 0.0000, 50.0000, 1.8634, 0.5757, 1.0000},
        {50.0000, 2.5000, 0.0000, 50.0000, 3.2592, 0.3350, 1.0000},
        {60.2574, -34.0099, 36.2677, 60.4626, -34.1751, 39.4387, 1.2644},
        {63.0109, -31.0961, -5.8663, 62.8187, -29.7946, -4.0864, 1.2630},
        {61.2901, 3.7196, -5.3901, 61.4292, 2.2480, -4.9620, 1.8731},
        {35.0831, -44.1164, 3.7933, 35.0232, -40.0716, 1.5901, 1.8645},
        {22.7233, 20.0904, -46.6940, 23.0331, 14.9730, -42.5619, 2.0373},
        {36.4612, 47.8580, 18.3852, 36.2715, 50.5065, 21.2231, 1.4146},
        {90.8027, -2.0831, 1.4410, 91.1528, -1.6435, 0.0447, 1.4441},
        {90.9257, -0.5406, -0.9208, 88.6381, -0.8985, -0.7239, 1.5381},
        {6.7747, -0.2908, -2.4247, 5.8714, -0.0985, -2.2286, 0.6377},
        {2.0776, 0.0795, -1.1350, 0.9033, -0.0636, -0.5514, 0.9082}
    };

    // colour-science doctest pair of delta_E_CIE1994, delta_E_CMC and delta_E_CIE2000
    private static final double[] DOCTEST_LAB_1 = {48.99183622, -0.10561667, 400.65619925};
    private static final double[] DOCTEST_LAB_2 = {50.65907324, -0.11671910, 402.82235718};

    /**
     * @return every registered metric with a native space, named by its display name
     */
    static Stream<Named<DistanceMetric>> nativeMetrics() {
        return MetricRegistry.INSTANCE.getEntries().stream()
            .filter(metric -> metric.nativeSpace() != null)
            .map(metric -> Named.of(metric.displayName(), metric));
    }

    @Test
    void ciede2000MatchesSharmasTestData() {
        for (double[] row : SHARMA) {
            double[] a = Arrays.copyOfRange(row, 0, 3);
            double[] b = Arrays.copyOfRange(row, 3, 6);

            assertEquals(row[6], Ciede2000.INSTANCE.compute(a, b), 5e-5, () -> Arrays.toString(row));
        }
    }

    // The doctests print 7 decimals and an ellipsis: the value truncated, so it lies in [printed, printed + 1e-7)
    @Test
    void cie94CmcHyAbAndItpMatchColourScience() {
        assertTruncatedTo7Decimals(1.6711191, Cie94GraphicArts.INSTANCE.compute(DOCTEST_LAB_1, DOCTEST_LAB_2));
        assertTruncatedTo7Decimals(0.8404677, Cie94Textiles.INSTANCE.compute(DOCTEST_LAB_1, DOCTEST_LAB_2));
        assertTruncatedTo7Decimals(0.8996999, Cmc2To1.INSTANCE.compute(DOCTEST_LAB_1, DOCTEST_LAB_2));
        assertTruncatedTo7Decimals(1.6709303, Ciede2000.INSTANCE.compute(DOCTEST_LAB_1, DOCTEST_LAB_2));
        assertTruncatedTo7Decimals(151.0215481, HyAb.INSTANCE.compute(new double[] {39.91531343, 51.16658481, 146.12933781}, new double[] {53.12207516, -39.92365056, 249.54831278}));
        assertTruncatedTo7Decimals(1.4265722, DeltaEItp.INSTANCE.compute(new double[] {0.4885468072, -0.04739350675, 0.07475401302}, new double[] {0.4899203231, -0.04567508203, 0.07361341775}));
    }

    /**
     * @param printed value printed with 7 decimals and an ellipsis
     * @param actual computed value
     */
    private static void assertTruncatedTo7Decimals(double printed, double actual) {
        assertTrue(actual >= printed - 1e-12 && actual < printed + 1e-7, () -> "printed " + printed + "..., computed " + actual);
    }

    // Same Jz and hue, chroma 0.01 apart: 0.01; equal chroma c a quarter turn apart: dHz = 2c sin(45 degrees)
    @Test
    void deltaEzSeparatesChromaAndHue() {
        assertEquals(0.01, DeltaEz.INSTANCE.compute(new double[] {0.1, 0.02, 0.0}, new double[] {0.1, 0.01, 0.0}), 1e-15);
        assertEquals(0.02 * Math.sqrt(2.0), DeltaEz.INSTANCE.compute(new double[] {0.1, 0.02, 0.0}, new double[] {0.1, 0.0, 0.02}), 1e-15);
    }

    @Test
    void deltaEokIsTheEuclideanDistanceInOklab() {
        ColorValue red = ColorValue.of(Bt709.INSTANCE.gamma(), 255.0, 0.0, 0.0);
        ColorValue blue = ColorValue.of(Bt709.INSTANCE.gamma(), 0.0, 0.0, 255.0);

        assertEquals(red.to(Oklab.INSTANCE).distance(blue.to(Oklab.INSTANCE), Euclidean.INSTANCE), red.distance(blue, DeltaEok.INSTANCE), 1e-15);
    }

    // Both colors are converted into the native space, each from its own space; the order is kept
    @ParameterizedTest(name = "{0}")
    @MethodSource("nativeMetrics")
    void distanceConvertsBothColorsIntoTheNativeSpace(DistanceMetric metric) {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace p3 = DisplayP3.INSTANCE.gamma();
        double[] a = {200.0, 40.0, 90.0};
        double[] b = {30.0, 160.0, 220.0};
        double expected = metric.compute(ColorConverter.convertRaw(srgb, metric.nativeSpace(), a), ColorConverter.convertRaw(p3, metric.nativeSpace(), b));

        assertEquals(expected, ColorValue.of(srgb, a).distance(ColorValue.of(p3, b), metric), 0.0);
        assertEquals(expected, metric.distance(srgb, a, p3, b), 0.0);
    }

    // The values are converted raw: two ACEScg grays above white keep different L* (130.15 and 151.30), where a clamp to 100 would make them equal
    @Test
    void colorsAboveWhiteKeepTheirTrueNativeValues() {
        ColorSpace aces = AcesCg.INSTANCE;
        double[] gray2 = {2.0, 2.0, 2.0};
        double[] gray3 = {3.0, 3.0, 3.0};
        double[] reddish = {3.0, 2.0, 2.0};
        double expected = Ciede2000.INSTANCE.compute(ColorConverter.convertRaw(aces, CieLab.INSTANCE, gray2), ColorConverter.convertRaw(aces, CieLab.INSTANCE, gray3));
        double[] okA = ColorConverter.convertRaw(aces, Oklab.INSTANCE, gray2);
        double[] okB = ColorConverter.convertRaw(aces, Oklab.INSTANCE, reddish);

        assertTrue(expected > 1.0, () -> "CIEDE2000 of the two grays: " + expected);
        assertEquals(expected, ColorValue.of(aces, gray2).distance(ColorValue.of(aces, gray3), Ciede2000.INSTANCE), 0.0);
        assertTrue(ColorValue.of(aces, gray2).distance(ColorValue.of(aces, reddish), Ciede2000.INSTANCE) > 0.0);
        assertEquals(Euclidean.INSTANCE.compute(okA, okB), ColorValue.of(aces, gray2).distance(ColorValue.of(aces, reddish), DeltaEok.INSTANCE), 0.0);
    }

    // A generic metric compares colors of one space; one with a native space that does not convert is refused
    @Test
    void defaultDistanceComparesColorsOfOneSpace() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        double[] a = {10.0, 20.0, 30.0};
        double[] b = {40.0, 20.0, 0.0};

        assertEquals(Euclidean.INSTANCE.compute(a, b), Euclidean.INSTANCE.distance(srgb, a, srgb, b), 0.0);
        assertThrows(IllegalArgumentException.class, () -> Euclidean.INSTANCE.distance(srgb, a, DisplayP3.INSTANCE.gamma(), b));
    }

    // Every color-difference metric extends the base that converts
    @Test
    void nativeMetricsExtendTheConvertingBase() {
        List<String> others = nativeMetrics()
            .map(Named::getPayload)
            .filter(metric -> !(metric instanceof AbstractDistanceMetric))
            .map(DistanceMetric::displayName)
            .collect(Collectors.toList());

        assertEquals(0, others.size(), others.toString());
    }
}
