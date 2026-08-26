package colorimetry_test;

import colorimetry.*;
import colorimetry.engine.ColorConverter;
import colorimetry_test.utils.*;

import java.util.List;
import java.util.Map;

/**
 * Conversion timing benchmark. Finds the most distant pair of color spaces
 * by computing the tree diameter (longest path) via two BFS traversals,
 * then benchmarks back-and-forth conversion (A to B, then B to A) to
 * reflect real-world usage where a color is converted, processed, and
 * converted back.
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
    /** Number of round-trip conversions. Overridden by args[0]. */
    private static final int DEFAULT_ITERATIONS = 1000000;

    /** Warmup iterations (not timed, triggers JIT and chain caching). */
    private static final int WARMUP = 10000;

    /**
     * Finds the most distant pair in the tree and benchmarks back-and-forth
     * conversion with warmup.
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

        // Sample color at midpoint of space A (guaranteed in-gamut)
        double[] sampleA = a.getMidPoint();

        System.out.println("=== Conversion Benchmark ===");
        System.out.println("Tree diameter: " + diameter + " steps");
        System.out.println("Pair: " + a.displayName() + " <-> " + b.displayName());
        System.out.println("Iterations: " + iterations + " | Warmup: " + WARMUP);
        System.out.println();

        // Benchmark back-and-forth: A -> B -> A per iteration
        long avgRoundTrip = benchmark(a, b, sampleA, iterations);

        System.out.printf("%s <-> %s  %d ns/round-trip  (%d ms total)%n",
            a.displayName(), b.displayName(), avgRoundTrip, avgRoundTrip * iterations / 1_000_000);
    }

    /**
     * Benchmarks back-and-forth conversion between two spaces. Each iteration
     * converts from A to B, then from B back to A. Runs a warmup pass to
     * trigger JIT compilation and chain caching before timing.
     *
     * @param a first space
     * @param b second space
     * @param sample raw values in A's native units
     * @param iterations number of timed round-trips
     * @return average time per round-trip in nanoseconds
     */
    private static long benchmark(ColorSpace a, ColorSpace b, double[] sample, int iterations) {
        // Warmup: trigger JIT and populate chain cache
        for (int i = 0; i < WARMUP; i++) {
            double[] mid = ColorConverter.convert(a, b, sample);
            ColorConverter.convert(b, a, mid);
        }

        // Timed run: A -> B -> A each iteration
        long start = System.nanoTime();

        for (int i = 0; i < iterations; i++) {
            double[] mid = ColorConverter.convert(a, b, sample);
            ColorConverter.convert(b, a, mid);
        }

        return (System.nanoTime() - start) / iterations;
    }
}