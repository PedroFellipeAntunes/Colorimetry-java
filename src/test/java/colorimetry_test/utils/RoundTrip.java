package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.engine.ColorConverter;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.stream.IntStream;

/**
 * Round-trip accuracy measurement shared by RoundTripTest (console report)
 * and the round-trip unit test.
 *
 * Samples the source space cube in normalized [0,1] steps via
 * {@link CubeSampler}, converts each sample to the target space and back,
 * then measures per-channel error in 0-255 scale. Errors explained by gamut
 * clipping anywhere in the target's ancestor chain are counted separately.
 */
public final class RoundTrip {
    /** Max channel error (0-255) below which a space is considered PASS. */
    public static final int WARN_THRESHOLD = 2;

    /** Max channel error (0-255) above which a space is considered FAIL. */
    public static final int FAIL_THRESHOLD = 4;

    /** Per-sample error (0-255) above which the sample counts as an error. */
    private static final double SAMPLE_ERROR = 0.5;

    private RoundTrip() {}

    /**
     * Result category for one source-target pair.
     *
     * PASS: no significant error. CLIP: all errors explained by gamut
     * clipping. WARN: small unexplained errors. FAIL: large unexplained
     * errors or exceptions.
     */
    public enum Tag {
        PASS, CLIP, WARN, FAIL
    }

    /**
     * Measured round-trip statistics for one source-target pair.
     */
    public static final class Result {
        public final double maxError;
        public final double meanError;
        public final int totalErrors;
        public final int clips;
        public final int exceptions;
        public final long elapsed;
        public final ErrorLog log;

        private Result(double maxError, double meanError, int totalErrors, int clips, int exceptions, long elapsed, ErrorLog log) {
            this.maxError = maxError;
            this.meanError = meanError;
            this.totalErrors = totalErrors;
            this.clips = clips;
            this.exceptions = exceptions;
            this.elapsed = elapsed;
            this.log = log;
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
         * Categorizes the result using {@link #WARN_THRESHOLD} and
         * {@link #FAIL_THRESHOLD}.
         *
         * @return result category
         */
        public Tag tag() {
            if (maxError < WARN_THRESHOLD && exceptions == 0) {
                return Tag.PASS;
            }

            if (errors() <= 0 && clips > 0 && exceptions == 0) {
                return Tag.CLIP;
            }

            if (maxError < FAIL_THRESHOLD && exceptions == 0) {
                return Tag.WARN;
            }

            return Tag.FAIL;
        }
    }

    /**
     * Measures round-trip accuracy for one source-target pair across the
     * source cube. Each sample is converted source -> target -> source and
     * the per-channel error is measured. Samples with error above 0.5 are
     * checked for gamut clipping via {@link #isClippedInChain}.
     *
     * @param sourceSpace source color space
     * @param target target color space
     * @param sampler cube sampler defining the sample grid
     * @param detailed if true, prints individual samples with error
     * @return measured statistics
     */
    public static Result run(ColorSpace sourceSpace, ColorSpace target, CubeSampler sampler, boolean detailed) {
        long start = System.currentTimeMillis();
        ErrorLog log = new ErrorLog();

        AtomicLong atomicMaxError = new AtomicLong(0);
        DoubleAdder totalError = new DoubleAdder();
        AtomicInteger sampleCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        AtomicInteger clipCounter = new AtomicInteger(0);
        AtomicInteger exceptionCounter = new AtomicInteger(0);

        IntStream.range(0, sampler.total()).parallel().forEach(idx -> {
            int[] rgb = sampler.indexToRgb(idx);
            double[] norm = sampler.indexToNormalized(idx);

            try {
                ColorValue source = ColorValue.ofNormalized(sourceSpace, norm);
                ColorValue converted = source.to(target);
                ColorValue roundTripped = converted.to(sourceSpace);
                double[] result = roundTripped.getNormalized();

                double d0 = Math.abs(norm[0] - result[0]) * 255.0;
                double d1 = Math.abs(norm[1] - result[1]) * 255.0;
                double d2 = Math.abs(norm[2] - result[2]) * 255.0;
                double error = Math.max(d0, Math.max(d1, d2));

                long errBits = Double.doubleToLongBits(error);
                atomicMaxError.getAndAccumulate(errBits, (old, cur) ->
                    Double.doubleToLongBits(Math.max(Double.longBitsToDouble(old), Double.longBitsToDouble(cur))));

                totalError.add(error);
                sampleCount.incrementAndGet();

                if (error > SAMPLE_ERROR) {
                    errorCount.incrementAndGet();

                    double[] sourceRaw = sourceSpace.denormalize(norm);
                    boolean clipped = isClippedInChain(sourceSpace, target, sourceRaw);

                    if (clipped) {
                        clipCounter.incrementAndGet();
                    }

                    if (detailed) {
                        int r0 = (int) Math.round(result[0] * 255.0);
                        int r1 = (int) Math.round(result[1] * 255.0);
                        int r2 = (int) Math.round(result[2] * 255.0);
                        String clipTag = clipped ? " [CLIP]" : "";

                        System.out.printf("  [%3d,%3d,%3d] -> [%3d,%3d,%3d]  err=%.1f%s%n",
                            rgb[0], rgb[1], rgb[2], r0, r1, r2, error, clipTag);
                    }
                }
            } catch (Exception e) {
                exceptionCounter.incrementAndGet();
                String context = String.format("src=(%d,%d,%d)", rgb[0], rgb[1], rgb[2]);
                log.log(context, e);
            }
        });

        long elapsed = System.currentTimeMillis() - start;
        double maxError = Double.longBitsToDouble(atomicMaxError.get());
        double meanError = sampleCount.get() > 0 ? totalError.sum() / sampleCount.get() : 0.0;

        return new Result(maxError, meanError, errorCount.get(), clipCounter.get(), exceptionCounter.get(), elapsed, log);
    }

    /**
     * Checks whether a source color would be clipped at any space in the
     * target's ancestor chain. Walks from target up to root, converting the
     * source raw values to each space via {@link ColorConverter#convertRaw}
     * and checking gamut via {@link ColorConverter#inGamut}.
     *
     * @param sourceSpace source color space
     * @param target target color space
     * @param sourceRaw raw values in the source space
     * @return true if any space in the chain clips the color
     */
    private static boolean isClippedInChain(ColorSpace sourceSpace, ColorSpace target, double[] sourceRaw) {
        ColorSpace cs = target;

        while (cs != null) {
            double[] rawAtCs = ColorConverter.convertRaw(sourceSpace, cs, sourceRaw);

            if (!ColorConverter.inGamut(cs, rawAtCs)) {
                return true;
            }

            cs = cs.parentSpace();
        }

        return false;
    }
}
