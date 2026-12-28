package colorimetry_test.utils;

import java.util.List;

/**
 * Measured round-trip statistics for one source-target pair.
 */
public final class RoundTripResult {
    public final double maxError;
    public final double meanError;
    public final int totalErrors;
    public final int clips;
    public final int exceptions;
    public final long elapsed;
    public final ErrorLog log;
    /** The first samples, in sample order, whose error clipping does not explain: source, result and error. */
    public final List<String> unexplainedSamples;

    RoundTripResult(double maxError, double meanError, int totalErrors, int clips, int exceptions, long elapsed, ErrorLog log, List<String> unexplainedSamples) {
        this.maxError = maxError;
        this.meanError = meanError;
        this.totalErrors = totalErrors;
        this.clips = clips;
        this.exceptions = exceptions;
        this.elapsed = elapsed;
        this.log = log;
        this.unexplainedSamples = unexplainedSamples;
    }

    /**
     * Returns the number of errors not explained by gamut clipping.
     *
     * @return unexplained error count
     */
    public int errors() {
        return totalErrors - clips;
    }

    /**
     * Categorizes the result using {@link RoundTrip#WARN_THRESHOLD} and
     * {@link RoundTrip#FAIL_THRESHOLD}.
     *
     * @return result category
     */
    public RoundTripTag tag() {
        if (maxError < RoundTrip.WARN_THRESHOLD && exceptions == 0) {
            return RoundTripTag.PASS;
        }

        if (errors() <= 0 && clips > 0 && exceptions == 0) {
            return RoundTripTag.CLIP;
        }

        if (maxError < RoundTrip.FAIL_THRESHOLD && exceptions == 0) {
            return RoundTripTag.WARN;
        }

        return RoundTripTag.FAIL;
    }
}
