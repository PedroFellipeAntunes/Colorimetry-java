package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.LabLike;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Nominal ranges, selected by metadata: every channel whose range is
 * declared nominal, in every registered space and factory variant. Its
 * declared range is the extent of the 8-bit sRGB cube in the space rounded
 * outward to 4 decimals: symmetric at the larger magnitude for a channel
 * the cube takes below 0 (opponent), from 0 to the maximum otherwise
 * (radial and lightness channels). A nominal channel is never bounded.
 * Every Lab-like space with nominal opponent channels declares its chroma
 * and magnitude extents by the same rule; the polar forms and MSH, on any
 * of them, take their chroma and magnitude ranges from it.
 */
class NominalRangeTests {
    // Rounding noise ignored by the outward rounding, in units of the 4th decimal
    private static final double NOISE = 1e-8;

    @Test
    void nominalRangesAreTheRoundedSrgbExtent() {
        List<ColorSpace> spaces = withNominalRange();

        assertFalse(spaces.isEmpty());

        for (ColorSpace space : spaces) {
            double[][] extent = extent(space);

            for (int i = 0; i < space.componentCount(); i++) {
                if (!space.isRangeNominal(i)) {
                    continue;
                }

                String label = space.displayName() + " " + space.componentName(i, true) + ", extent " + extent[0][i] + " to " + extent[1][i];
                boolean opponent = extent[0][i] < 0.0;
                double magnitude = opponent ? Math.max(-extent[0][i], extent[1][i]) : extent[1][i];
                double expected = Math.ceil(magnitude * 1e4 - NOISE) / 1e4;

                assertEquals(expected, space.componentMax(i), 0.0, label + ": maximum");
                assertEquals(opponent ? -expected : 0.0, space.componentMin(i), 0.0, label + ": minimum");
            }
        }
    }

    @Test
    void labLikeExtentsAreTheRoundedSrgbExtent() {
        List<ColorSpace> all = new ArrayList<>(ColorSpaceRegistry.INSTANCE.getEntries());
        all.addAll(GoldenConversionSnapshot.variants());

        List<LabLike> labs = all.stream()
            .filter(space -> space instanceof LabLike && space.isRangeNominal(1) && space.isRangeNominal(2))
            .map(space -> (LabLike) space)
            .collect(Collectors.toList());

        assertEquals(4, labs.size());

        for (LabLike lab : labs) {
            double[] extent = chromaAndMagnitude(lab);

            assertEquals(Math.ceil(extent[0] * 1e4 - NOISE) / 1e4, lab.chromaExtent(), 0.0, lab.displayName() + " chroma, extent " + extent[0]);
            assertEquals(Math.ceil(extent[1] * 1e4 - NOISE) / 1e4, lab.magnitudeExtent(), 0.0, lab.displayName() + " magnitude, extent " + extent[1]);
        }
    }

    @Test
    void nominalChannelIsNeverBounded() {
        for (ColorSpace space : withNominalRange()) {
            for (int i = 0; i < space.componentCount(); i++) {
                assertFalse(space.isRangeNominal(i) && space.isChannelBounded(i), space.displayName() + " " + space.componentName(i, true));
            }
        }
    }

    /**
     * @param lab a Lab-like space
     * @return {largest sqrt(a² + b²), largest sqrt(L² + a² + b²)} over every 8-bit sRGB color
     */
    private static double[] chromaAndMagnitude(LabLike lab) {
        ColorSpace rgb = Bt709.INSTANCE.gamma();

        double[][] parts = IntStream.range(0, 256).parallel().mapToObj(r -> {
            double[] max = new double[2];

            for (int g = 0; g < 256; g++) {
                for (int b = 0; b < 256; b++) {
                    double[] v = ColorConverter.convertRaw(rgb, lab, new double[] {r, g, b});

                    max[0] = Math.max(max[0], Math.sqrt(v[1] * v[1] + v[2] * v[2]));
                    max[1] = Math.max(max[1], Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
                }
            }

            return max;
        }).toArray(double[][]::new);

        return new double[] {
            Arrays.stream(parts).mapToDouble(p -> p[0]).max().getAsDouble(),
            Arrays.stream(parts).mapToDouble(p -> p[1]).max().getAsDouble()
        };
    }

    /**
     * @return registered spaces and factory variants with at least one nominal channel
     */
    private static List<ColorSpace> withNominalRange() {
        List<ColorSpace> all = new ArrayList<>(ColorSpaceRegistry.INSTANCE.getEntries());
        all.addAll(GoldenConversionSnapshot.variants());

        return all.stream()
            .filter(space -> IntStream.range(0, space.componentCount()).anyMatch(space::isRangeNominal))
            .collect(Collectors.toList());
    }

    /**
     * @param space target space
     * @return {minimums, maximums} over every 8-bit sRGB color
     */
    private static double[][] extent(ColorSpace space) {
        int n = space.componentCount();
        ColorSpace rgb = Bt709.INSTANCE.gamma();

        double[][] parts = IntStream.range(0, 256).parallel().mapToObj(r -> {
            double[] minMax = new double[2 * n];
            Arrays.fill(minMax, 0, n, Double.POSITIVE_INFINITY);
            Arrays.fill(minMax, n, 2 * n, Double.NEGATIVE_INFINITY);

            for (int g = 0; g < 256; g++) {
                for (int b = 0; b < 256; b++) {
                    double[] v = ColorConverter.convertRaw(rgb, space, new double[] {r, g, b});

                    for (int i = 0; i < n; i++) {
                        minMax[i] = Math.min(minMax[i], v[i]);
                        minMax[n + i] = Math.max(minMax[n + i], v[i]);
                    }
                }
            }

            return minMax;
        }).toArray(double[][]::new);

        double[][] extent = new double[2][n];

        for (int i = 0; i < n; i++) {
            int channel = i;
            extent[0][i] = Arrays.stream(parts).mapToDouble(p -> p[channel]).min().getAsDouble();
            extent[1][i] = Arrays.stream(parts).mapToDouble(p -> p[n + channel]).max().getAsDouble();
        }

        return extent;
    }
}
