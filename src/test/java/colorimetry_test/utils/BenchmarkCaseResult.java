package colorimetry_test.utils;

/**
 * Outcome of one benchmark case run in its own JVM by
 * {@link BenchmarkLauncher}: the result line it printed and its exit code.
 */
final class BenchmarkCaseResult {
    /** Line with the ns/op result, or null if the case printed none. */
    final String line;

    /** Exit code of the child JVM, or -1 if it could not be run. */
    final int exit;

    /**
     * Creates a result.
     *
     * @param line result line, or null
     * @param exit exit code
     */
    BenchmarkCaseResult(String line, int exit) {
        this.line = line;
        this.exit = exit;
    }
}
