package colorimetry_test;

import colorimetry.*;
import colorimetry.engine.ColorConverter;
import colorimetry_test.utils.*;

import java.util.List;
import java.util.Map;

/**
 * Conversion timing benchmark. Finds the most distant pair of color spaces
 * by computing the tree diameter (longest path) via two BFS traversals,
 * then benchmarks conversion in both directions.
 *
 * The tree diameter identifies the worst-case conversion path, where
 * chain resolution and intermediate steps have the highest cost.
 *
 * Output: console only.
 *
 * Usage:
 *   java ConversionBenchmark              100000 iterations
 *   java ConversionBenchmark 500000       custom iteration count
 */
public final class ConversionBenchmark {
    /** Number of conversions per direction. Overridden by args[0]. */
    private static final int DEFAULT_ITERATIONS = 100000;

    /** Warmup iterations (not timed, triggers JIT and chain caching). */
    private static final int WARMUP = 10000;

    /**
     * Finds the most distant pair in the tree and benchmarks conversion
     * in both directions with warmup.
     *
     * @param args [0] iteration count
     */
    public static void main(String[] args) {
        int iterations = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_ITERATIONS;

        // Find the most distant pair via tree diameter
        Map<ColorSpace, List<ColorSpace>> adj = TreeUtil.buildAdjacency();
        ColorSpace[] endpoints = TreeUtil.findDiameter(adj);
        ColorSpace a = endpoints[0];
        ColorSpace b = endpoints[1];
        int diameter = TreeUtil.bfsDistance(a, b, adj);

        // Sample colors at midpoint of each space (guaranteed in-gamut)
        double[] sampleA = a.getMidPoint();
        double[] sampleB = b.getMidPoint();

        System.out.println("=== Conversion Benchmark ===");
        System.out.println("Tree diameter: " + diameter + " steps");
        System.out.println("Pair: " + a.displayName() + " <-> " + b.displayName());
        System.out.println("Iterations: " + iterations + " | Warmup: " + WARMUP);
        System.out.println();

        // Benchmark A -> B
        long avgAB = benchmark(a, b, sampleA, iterations);
        System.out.printf("%-28s -> %-28s  %7d ns/conv  (%d ms total)%n",
            a.displayName(), b.displayName(), avgAB, avgAB * iterations / 1_000_000);

        // Benchmark B -> A
        long avgBA = benchmark(b, a, sampleB, iterations);
        System.out.printf("%-28s -> %-28s  %7d ns/conv  (%d ms total)%n",
            b.displayName(), a.displayName(), avgBA, avgBA * iterations / 1_000_000);
    }

    /**
     * Benchmarks conversion between two spaces. Runs a warmup pass to
     * trigger JIT compilation and chain caching before timing.
     *
     * @param source origin space
     * @param target destination space
     * @param sample raw values in source's native units
     * @param iterations number of timed conversions
     * @return average time per conversion in nanoseconds
     */
    private static long benchmark(ColorSpace source, ColorSpace target, double[] sample, int iterations) {
        // Warmup: trigger JIT and populate chain cache
        for (int i = 0; i < WARMUP; i++) {
            ColorConverter.convert(source, target, sample);
        }

        // Timed run
        long start = System.nanoTime();

        for (int i = 0; i < iterations; i++) {
            ColorConverter.convert(source, target, sample);
        }

        return (System.nanoTime() - start) / iterations;
    }
}