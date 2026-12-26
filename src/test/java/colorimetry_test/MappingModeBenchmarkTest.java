package colorimetry_test;

import colorimetry.ColorSpace;
import colorimetry.harmony.Triadic;
import colorimetry.mapping.HuePreserving;
import colorimetry.mapping.Stepwise;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmyk;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.BenchmarkLauncher;
import colorimetry_test.utils.BenchmarkRunner;
import colorimetry_test.utils.BenchmarkSamples;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

/**
 * Mapping mode timing benchmark: ns/op and B/op of ColorValue.to(space),
 * the stepwise mode, against ColorValue.to(space, HuePreserving.INSTANCE),
 * from OkLCh colors into sRGB and CMYK. Each case cycles through
 * {@link BenchmarkSamples#COUNT} fixed colors: the sRGB samples as OkLCh
 * colors (inside both targets), and OkLCh colors of chroma beyond sRGB at
 * every hue (outside both). Also times ColorValue.harmony(Triadic) from the
 * sRGB samples, with each mode.
 *
 * Uses the mapping modes, so it runs only against versions that have them,
 * unlike the other two benchmarks.
 *
 * Output: console only.
 *
 * Usage:
 *   java MappingModeBenchmarkTest                              2000000 iterations, 5 repetitions, every case
 *   java MappingModeBenchmarkTest 500000 CMYK                  only cases whose name contains "CMYK"
 *   java MappingModeBenchmarkTest --list                       case names, one per line
 *   java MappingModeBenchmarkTest --per-case 2000000 5         every case in its own JVM
 */
public final class MappingModeBenchmarkTest {
    /** Timed iterations per repetition. Overridden by args[0]. */
    private static final int DEFAULT_ITERATIONS = 2000000;

    /** Timed repetitions per case. Overridden by args[2]. */
    private static final int DEFAULT_REPETITIONS = 5;

    private static final int MASK = BenchmarkSamples.MASK;

    private MappingModeBenchmarkTest() {}

    /**
     * Runs every case whose name matches the filter.
     *
     * @param args [0] iteration count, [1] case name filter, [2] repetitions;
     *        or "--list" to print the case names, one per line; or
     *        "--per-case" [iterations] [repetitions] to run every case in
     *        its own JVM
     */
    public static void main(String[] args) {
        if (BenchmarkLauncher.handleOptions(args, MappingModeBenchmarkTest.class, cases().keySet(), DEFAULT_ITERATIONS, DEFAULT_REPETITIONS)) {
            return;
        }

        int iterations = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_ITERATIONS;
        String filter = args.length > 1 ? args[1] : "";
        int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_REPETITIONS;
        BenchmarkRunner runner = new BenchmarkRunner(iterations, filter, repetitions);

        runner.printHeader("Mapping Mode Benchmark");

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
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace cmyk = Cmyk.INSTANCE;
        ColorValue[] inside = BenchmarkSamples.colors(Oklch.INSTANCE);
        ColorValue[] outside = outOfSrgb();

        for (ColorSpace target : new ColorSpace[] {srgb, cmyk}) {
            String name = target.displayName();

            cases.put("OkLCh -> " + name + ", in gamut, stepwise", i -> inside[i & MASK].to(target).get(0));
            cases.put("OkLCh -> " + name + ", in gamut, hue-preserving", i -> inside[i & MASK].to(target, HuePreserving.INSTANCE).get(0));
            cases.put("OkLCh -> " + name + ", out of gamut, stepwise", i -> outside[i & MASK].to(target).get(0));
            cases.put("OkLCh -> " + name + ", out of gamut, hue-preserving", i -> outside[i & MASK].to(target, HuePreserving.INSTANCE).get(0));
        }

        // A triad from each sRGB sample: two members built in OkLCh and mapped back into sRGB
        ColorValue[] srgbColors = BenchmarkSamples.colors(srgb);

        cases.put("harmony Triadic from sRGB, stepwise", i -> srgbColors[i & MASK].harmony(Triadic.INSTANCE, Stepwise.INSTANCE).get(1).get(0));
        cases.put("harmony Triadic from sRGB, hue-preserving", i -> srgbColors[i & MASK].harmony(Triadic.INSTANCE, HuePreserving.INSTANCE).get(1).get(0));

        return cases;
    }

    /**
     * OkLCh colors with chroma beyond the sRGB gamut at every hue, the
     * samples of ConversionBenchmarkTest's out-of-gamut case.
     *
     * @return the colors
     */
    private static ColorValue[] outOfSrgb() {
        ColorValue[] colors = new ColorValue[BenchmarkSamples.COUNT];

        for (int k = 0; k < colors.length; k++) {
            double l = 0.4 + 0.4 * ((k * 37) & 255) / 255.0;
            double c = 0.25 + 0.12 * ((k * 91) & 255) / 255.0;
            double h = 360.0 * k / colors.length;

            colors[k] = ColorValue.of(Oklch.INSTANCE, l, c, h);
        }

        return colors;
    }
}
