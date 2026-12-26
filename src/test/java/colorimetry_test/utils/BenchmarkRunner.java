package colorimetry_test.utils;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntToDoubleFunction;

/**
 * Times benchmark cases: a warmup pass, then a number of timed repetitions
 * of a fixed number of iterations each. Each case prints the median ns/op
 * over the repetitions, the minimum and maximum (the spread shows the noise),
 * and the allocated bytes per operation of the median repetition.
 *
 * Each case is an {@link IntToDoubleFunction} that receives the iteration
 * index (so cases can cycle through sample arrays) and returns a value.
 * Every returned value is added to an accumulator printed at the end, so the
 * JIT cannot drop the work as dead code.
 *
 * Allocated bytes come from {@code com.sun.management.ThreadMXBean} (the
 * bytes the current thread allocated during the timed pass). On a JVM
 * without that support, B/op is reported as not measured. Escape analysis
 * can remove allocations that never leave the inlined code, so B/op can be
 * lower than the arrays the source creates, down to 0.
 *
 * Filter: a case runs if its name contains the filter (case ignored); a
 * filter starting with "=" selects the case whose name equals the rest, for
 * running one case per JVM.
 */
public final class BenchmarkRunner {
    /**
     * Minimum warmup iterations. The JIT's optimizing compiler (C2) compiles
     * ColorConverter.convert after about 0.7 s of calls; a shorter warmup
     * times the profiling tier in its place, where a change in the size of
     * convert or of the methods it calls moved results by up to 60%.
     */
    private static final int MIN_WARMUP = 2000000;

    private final int iterations;
    private final int repetitions;
    private final int warmup;
    private final String filter;
    private final com.sun.management.ThreadMXBean threads;
    private double accumulator;
    private int ran;

    /**
     * Creates a runner.
     *
     * @param iterations timed iterations per repetition
     * @param filter case name filter (substring, or "=" and the exact name;
     *        case ignored); empty runs every case
     * @param repetitions timed repetitions per case, at least 1
     */
    public BenchmarkRunner(int iterations, String filter, int repetitions) {
        if (repetitions < 1) {
            throw new IllegalArgumentException("repetitions must be at least 1: " + repetitions);
        }

        this.iterations = iterations;
        this.repetitions = repetitions;
        this.warmup = Math.max(iterations / 10, MIN_WARMUP);
        this.filter = filter.toLowerCase(Locale.ROOT);
        this.threads = allocationBean();
    }

    /**
     * Returns the thread bean with allocation counting enabled, or null if
     * this JVM does not support it.
     *
     * @return allocation-capable thread bean, or null
     */
    private static com.sun.management.ThreadMXBean allocationBean() {
        java.lang.management.ThreadMXBean bean = ManagementFactory.getThreadMXBean();

        if (!(bean instanceof com.sun.management.ThreadMXBean)) {
            return null;
        }

        com.sun.management.ThreadMXBean sun = (com.sun.management.ThreadMXBean) bean;

        if (!sun.isThreadAllocatedMemorySupported()) {
            return null;
        }

        sun.setThreadAllocatedMemoryEnabled(true);

        return sun;
    }

    /**
     * Prints the benchmark title and run settings.
     *
     * @param title benchmark title
     */
    public void printHeader(String title) {
        System.out.println("=== " + title + " ===");
        System.out.println("Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("Iterations: " + iterations + " | Repetitions: " + repetitions + " | Warmup: " + warmup
            + (filter.isEmpty() ? "" : " | Filter: " + filter));

        if (threads == null) {
            System.out.println("B/op: not measured (no allocation counter in this JVM)");
        }

        System.out.println();
    }

    /**
     * Whether a case name passes a filter: the name contains the filter, or,
     * for a filter starting with "=", equals the rest. Case is ignored.
     *
     * @param filter case name filter; empty matches every name
     * @param name case name
     * @return true if the case should run
     */
    static boolean matches(String filter, String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        String wanted = filter.toLowerCase(Locale.ROOT);

        if (wanted.startsWith("=")) {
            return lower.equals(wanted.substring(1));
        }

        return lower.contains(wanted);
    }

    /**
     * Runs one case if its name matches the filter: warmup, then the timed
     * repetitions, then one line with the median, minimum and maximum ns/op
     * and the B/op of the median repetition.
     *
     * @param name case name
     * @param body case body, receives the iteration index
     */
    public void run(String name, IntToDoubleFunction body) {
        if (!matches(filter, name)) {
            return;
        }

        double sum = 0.0;

        for (int i = 0; i < warmup; i++) {
            sum += body.applyAsDouble(i);
        }

        long threadId = Thread.currentThread().getId();
        double[] nanos = new double[repetitions];
        double[] bytes = new double[repetitions];

        for (int r = 0; r < repetitions; r++) {
            long bytesBefore = threads == null ? 0L : threads.getThreadAllocatedBytes(threadId);
            long start = System.nanoTime();

            for (int i = 0; i < iterations; i++) {
                sum += body.applyAsDouble(i);
            }

            long elapsed = System.nanoTime() - start;
            long bytesAfter = threads == null ? 0L : threads.getThreadAllocatedBytes(threadId);

            nanos[r] = elapsed / (double) iterations;
            bytes[r] = (bytesAfter - bytesBefore) / (double) iterations;
        }

        accumulator += sum;
        ran++;

        // Median repetition by time (the lower middle one for an even count)
        double[] sorted = nanos.clone();
        Arrays.sort(sorted);

        double median = sorted[(repetitions - 1) / 2];
        int medianRun = 0;

        while (nanos[medianRun] != median) {
            medianRun++;
        }

        String allocated = threads == null ? "not measured" : String.format(Locale.ROOT, "%8.1f B/op", bytes[medianRun]);

        System.out.println(String.format(Locale.ROOT, "%-44s %9.1f ns/op (min %.1f, max %.1f)  %s",
            name, median, sorted[0], sorted[repetitions - 1], allocated));
    }

    /**
     * Prints how many cases ran and the accumulator of all returned values.
     * Exits with code 1 if the filter matched no case, so a run that
     * measured nothing does not look successful.
     */
    public void finish() {
        System.out.println();
        System.out.println(ran + " case(s) | accumulator " + accumulator);

        if (ran == 0) {
            System.exit(1);
        }
    }
}
