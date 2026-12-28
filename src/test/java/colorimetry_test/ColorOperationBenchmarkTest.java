package colorimetry_test;

import colorimetry.grayscale.luma.Bt709Luma;
import colorimetry.grayscale.perceptual.CieLightness;
import colorimetry.grayscale.perceptual.OklabLightness;
import colorimetry.metric.Correlation;
import colorimetry.metric.Euclidean;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.BenchmarkLauncher;
import colorimetry_test.utils.BenchmarkRunner;
import colorimetry_test.utils.BenchmarkSamples;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

/**
 * Color operation timing benchmark: ns/op and B/op of grayscale, distance
 * and interpolation. Each case cycles through {@link BenchmarkSamples#COUNT}
 * fixed colors.
 *
 * Uses only API that exists in v3.0.0, so the same file runs against the
 * tag for a before/after comparison on one machine.
 *
 * Output: console only.
 *
 * Usage:
 *   java ColorOperationBenchmarkTest
 *     2000000 iterations, 5 repetitions, every case
 *   java ColorOperationBenchmarkTest 500000
 *     custom iteration count
 *   java ColorOperationBenchmarkTest 500000 lerp
 *     only cases whose name contains "lerp"
 *   java ColorOperationBenchmarkTest 500000 "=lerp Oklab" 10
 *     only the case named "lerp Oklab", 10 repetitions
 *   java ColorOperationBenchmarkTest --list
 *     case names, one per line
 *   java ColorOperationBenchmarkTest --per-case 2000000 5
 *     every case in its own JVM
 */
public final class ColorOperationBenchmarkTest {
    /** Timed iterations per repetition. Overridden by args[0]. */
    private static final int DEFAULT_ITERATIONS = 2000000;

    /** Timed repetitions per case. Overridden by args[2]. */
    private static final int DEFAULT_REPETITIONS = 5;

    private static final int MASK = BenchmarkSamples.MASK;

    private ColorOperationBenchmarkTest() {}

    /**
     * Runs every case whose name matches the filter.
     *
     * @param args [0] iteration count, [1] case name filter, [2] repetitions;
     *        or "--list" to print the case names, one per line; or
     *        "--per-case" [iterations] [repetitions] to run every case in
     *        its own JVM
     */
    public static void main(String[] args) {
        if (BenchmarkLauncher.handleOptions(args, ColorOperationBenchmarkTest.class, cases().keySet(), DEFAULT_ITERATIONS, DEFAULT_REPETITIONS)) {
            return;
        }

        int iterations = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_ITERATIONS;
        String filter = args.length > 1 ? args[1] : "";
        int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_REPETITIONS;
        BenchmarkRunner runner = new BenchmarkRunner(iterations, filter, repetitions);

        runner.printHeader("Color Operation Benchmark");

        for (Map.Entry<String, IntToDoubleFunction> c : cases().entrySet()) {
            runner.run(c.getKey(), c.getValue());
        }

        runner.finish();
    }

    /**
     * Builds the cases, in run order. Sample setup happens here, outside the
     * timed loops. Prints nothing, so "--list" output holds only names.
     *
     * @return case names and bodies
     */
    static Map<String, IntToDoubleFunction> cases() {
        Map<String, IntToDoubleFunction> cases = new LinkedHashMap<>();
        ColorValue[] srgb = BenchmarkSamples.colors(Bt709.INSTANCE.gamma());
        ColorValue[] oklab = BenchmarkSamples.colors(Oklab.INSTANCE);
        ColorValue[] oklch = BenchmarkSamples.colors(Oklch.INSTANCE);

        // Grayscale from sRGB colors: each method converts to its native space and back
        cases.put("grayscale BT.709 Luma", i -> srgb[i & MASK].toGrayscale(Bt709Luma.INSTANCE).get(0));
        cases.put("grayscale Oklab Lightness", i -> srgb[i & MASK].toGrayscale(OklabLightness.INSTANCE).get(0));
        cases.put("grayscale CIE Lightness", i -> srgb[i & MASK].toGrayscale(CieLightness.INSTANCE).get(0));

        // Distance between successive Oklab samples (same space, no conversion)
        cases.put("distance Euclidean (Oklab)", i -> oklab[i & MASK].distance(oklab[(i + 1) & MASK], Euclidean.INSTANCE));
        cases.put("distance Correlation (Oklab)", i -> oklab[i & MASK].distance(oklab[(i + 1) & MASK], Correlation.INSTANCE));

        // Midpoint of successive samples, in the samples' own space
        cases.put("lerp Oklab", i -> oklab[i & MASK].lerp(oklab[(i + 1) & MASK], 0.5).get(0));
        cases.put("lerp OkLch (shortest hue arc)", i -> oklch[i & MASK].lerp(oklch[(i + 1) & MASK], 0.5).get(0));

        // Grays with the lightness of the samples, each interpolated to a chromatic sample
        ColorValue[] grays = new ColorValue[oklch.length];

        for (int k = 0; k < grays.length; k++) {
            grays[k] = ColorValue.of(Oklch.INSTANCE, oklch[k].get(0), 0.0, 0.0);
        }

        cases.put("lerp OkLch (gray to chromatic)", i -> grays[i & MASK].lerp(oklch[(i + 1) & MASK], 0.5).get(0));

        return cases;
    }
}
