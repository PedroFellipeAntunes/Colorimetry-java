package colorimetry_test.utils;

import colorimetry.ColorSpace;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Command-line options shared by the benchmark programs, and the per-case
 * mode: every case runs in its own child JVM, so the order of the cases
 * cannot change their timings (code compiled for one case, garbage left by
 * another).
 *
 * The child is started with the java executable of the running JVM
 * (java.home) and a classpath built from where the program's classes and
 * the library's classes were loaded. That classpath is right however the
 * parent was started: under mvn exec:java, java.class.path holds only
 * Maven's launcher.
 *
 * Options, handled by {@link #handleOptions}:
 *   --list                                    case names, one per line
 *   --per-case [iterations] [repetitions]     every case in its own JVM
 */
public final class BenchmarkLauncher {
    private BenchmarkLauncher() {}

    /**
     * Handles the shared options. Returns false when the arguments are a
     * normal run (iterations, filter, repetitions) for the program to do.
     *
     * @param args program arguments
     * @param program benchmark program class, with a main that takes
     *        iterations, "=" and the case name, and repetitions
     * @param names case names in run order
     * @param defaultIterations iterations when not given
     * @param defaultRepetitions repetitions when not given
     * @return true if an option was handled and the program should stop
     */
    public static boolean handleOptions(String[] args, Class<?> program, Collection<String> names, int defaultIterations, int defaultRepetitions) {
        if (args.length == 0) {
            return false;
        }

        if (args[0].equals("--list")) {
            for (String name : names) {
                System.out.println(name);
            }

            return true;
        }

        if (args[0].equals("--per-case")) {
            int iterations = args.length > 1 ? Integer.parseInt(args[1]) : defaultIterations;
            int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : defaultRepetitions;

            runPerCase(program, names, iterations, repetitions);

            return true;
        }

        return false;
    }

    /**
     * Runs every case in its own child JVM, one after another, and prints
     * the result line of each. A case that prints no result line is
     * reported as failed and the run goes on.
     *
     * @param program benchmark program class
     * @param names case names in run order
     * @param iterations timed iterations per repetition
     * @param repetitions timed repetitions per case
     */
    public static void runPerCase(Class<?> program, Collection<String> names, int iterations, int repetitions) {
        String java = javaExecutable();
        String classpath = classpath(program, ColorSpace.class);
        int failed = 0;

        System.out.println("=== " + program.getSimpleName() + ", one JVM per case ===");
        System.out.println("Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("Iterations: " + iterations + " | Repetitions: " + repetitions + " | Cases: " + names.size());
        System.out.println();

        for (String name : names) {
            ProcessBuilder builder = new ProcessBuilder(java, "-cp", classpath, program.getName(),
                String.valueOf(iterations), "=" + name, String.valueOf(repetitions));
            builder.redirectErrorStream(true);

            BenchmarkCaseResult result = runCase(builder);

            if (result.line == null) {
                System.out.println("FAILED " + name + " (exit " + result.exit + ")");
                failed++;
            } else {
                System.out.println(result.line);
            }
        }

        System.out.println();
        System.out.println(names.size() + " case(s), " + failed + " failed");
    }

    /**
     * Starts one child JVM and keeps its result line (the one with ns/op).
     *
     * @param builder child process
     * @return result line (null if none) and exit code (-1 if the child
     *         could not be started or waited for)
     */
    private static BenchmarkCaseResult runCase(ProcessBuilder builder) {
        String line = null;

        try {
            Process process = builder.start();

            try (BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String read;

                // Read to the end so the child never blocks on a full pipe
                while ((read = out.readLine()) != null) {
                    if (read.contains("ns/op")) {
                        line = read;
                    }
                }
            }

            return new BenchmarkCaseResult(line, process.waitFor());
        } catch (IOException e) {
            return new BenchmarkCaseResult(null, -1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            return new BenchmarkCaseResult(null, -1);
        }
    }

    /**
     * Java executable of the running JVM.
     *
     * @return path of bin/java, or bin/java.exe on Windows
     */
    private static String javaExecutable() {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");

        return Paths.get(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
    }

    /**
     * Classpath made of the locations the given classes were loaded from
     * (a directory or a jar each).
     *
     * @param classes classes whose locations the child needs
     * @return locations joined with the platform's path separator
     */
    private static String classpath(Class<?>... classes) {
        Set<String> locations = new LinkedHashSet<>();

        for (Class<?> c : classes) {
            try {
                locations.add(Paths.get(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
            } catch (URISyntaxException e) {
                throw new IllegalStateException("Location of " + c.getName() + " is not a valid path", e);
            }
        }

        return String.join(File.pathSeparator, locations);
    }
}
