package colorimetry_test;

import colorimetry.*;
import colorimetry.engine.ColorConverter;
import colorimetry_test.utils.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.stream.IntStream;

/**
 * Round-trip numerical accuracy test for color spaces.
 *
 * Samples the source space cube in normalized [0,1] steps via
 * {@link CubeSampler}, converts each sample to the target space and back,
 * then measures per-channel error in 0-255 scale. Detects gamut clipping
 * by checking whether the raw conversion (without gamut mapping) produces
 * out-of-bounds values in the target space or any ancestor in the target's
 * chain.
 *
 * Results are categorized as:
 *   PASS -- no significant error
 *   CLIP -- all errors explained by gamut clipping
 *   WARN -- small unexplained errors
 *   FAIL -- large unexplained errors
 *
 * Output: console only.
 *
 * Usage:
 *   java RoundTripTest                         sRGB to all, step=17
 *   java RoundTripTest "BT.2020"               BT.2020 to all
 *   java RoundTripTest "BT.2020" "sRGB"        BT.2020 to sRGB (detailed)
 *   java RoundTripTest "BT.2020" "" 5          BT.2020 to all, step=5
 */
public final class RoundTripTest {
    /** Source space name. Overridden by args[0]. */
    private static final String DEFAULT_SOURCE = "srgb";

    /** Target space filter. Empty = all spaces. Overridden by args[1]. */
    private static final String DEFAULT_TARGET = "";

    /** RGB step size. Lower = more samples, slower. Overridden by args[2]. */
    private static final int DEFAULT_STEP = 17;

    /** Max channel error (0-255) below which a space is considered PASS. */
    private static final int WARN_THRESHOLD = 2;

    /** Max channel error (0-255) above which a space is considered FAIL. */
    private static final int FAIL_THRESHOLD = 4;

    /**
     * Parses arguments, resolves source and target spaces, and runs
     * round-trip accuracy tests. In summary mode (no target filter),
     * prints one line per space sorted by tag. In detailed mode
     * (target filter set), prints individual failing samples.
     *
     * @param args [0] source name, [1] target filter, [2] step size
     */
    public static void main(String[] args) {
        String sourceName = args.length > 0 ? args[0] : DEFAULT_SOURCE;
        String targetFilter = args.length > 1 ? args[1] : DEFAULT_TARGET;
        int step = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_STEP;

        ColorSpace sourceSpace = ColorTestUtil.resolveSpace(sourceName);

        if (sourceSpace == null) {
            return;
        }

        List<ColorSpace> targets = ColorTestUtil.filterSpaces(targetFilter);

        if (targets.isEmpty()) {
            System.err.println("No target space found matching: " + targetFilter);

            return;
        }

        CubeSampler sampler = new CubeSampler(step);
        boolean detailed = !targetFilter.isEmpty();

        System.out.println("=== Round-Trip Test ===");
        System.out.println("Source: " + sourceSpace.displayName() + " | Targets: " + targets.size() + " | Step: " + step + " | Samples: " + sampler.total());
        System.out.println();

        int passCount = 0;
        int clipCount = 0;
        int warnCount = 0;
        int failCount = 0;

        for (ColorSpace target : targets) {
            double[] result = testSpace(sourceSpace, target, sampler, detailed);

            double maxError = result[0];
            double meanError = result[1];
            int totalErrors = (int) result[2];
            int clips = (int) result[3];
            int exceptions = (int) result[4];
            long elapsed = (long) result[5];
            int errors = totalErrors - clips;

            if (!detailed) {
                String tag;

                if (maxError < WARN_THRESHOLD && exceptions == 0) {
                    tag = "PASS";
                    passCount++;
                } else if (errors <= 0 && clips > 0 && exceptions == 0) {
                    tag = "CLIP";
                    clipCount++;
                } else if (maxError < FAIL_THRESHOLD && exceptions == 0) {
                    tag = "WARN";
                    warnCount++;
                } else {
                    tag = "FAIL";
                    failCount++;
                }

                System.out.printf("%-4s  %-28s  max=%-6.1f  mean=%.3f  clipped=%d  errors=%d  (%dms)%n",
                    tag, target.displayName(), maxError, meanError, clips, errors, elapsed);
            }
        }

        if (!detailed) {
            System.out.println();
            System.out.println("Summary: " + passCount + " PASS | " + clipCount + " CLIP | " + warnCount + " WARN | " + failCount + " FAIL");
        }
    }

    /**
     * Tests round-trip accuracy for one source-target pair across
     * the source cube. Each sample is converted source -> target -> source
     * and the per-channel error is measured. Samples with error above 0.5
     * are checked for gamut clipping via {@link #isClippedInChain}.
     *
     * @param sourceSpace source color space
     * @param target target color space
     * @param sampler cube sampler defining the sample grid
     * @param detailed if true, prints individual samples with error
     * @return {maxError, meanError, totalErrors, clipCount, exceptionCount, elapsed}
     */
    private static double[] testSpace(ColorSpace sourceSpace, ColorSpace target, CubeSampler sampler, boolean detailed) {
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

                if (error > 0.5) {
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

        if (detailed) {
            int errors = errorCount.get() - clipCounter.get();
            String stats = String.format("max=%.1f  mean=%.3f  clipped=%d  errors=%d  exceptions=%d  (%dms)",
                maxError, meanError, clipCounter.get(), errors, exceptionCounter.get(), elapsed);
            ColorTestUtil.printResult(target.displayName() + " | " + stats, elapsed, log);
        }

        return new double[] {maxError, meanError, errorCount.get(), clipCounter.get(), exceptionCounter.get(), elapsed};
    }

    /**
     * Checks whether a source color would be clipped at any space
     * in the target's ancestor chain. Walks from target up to root,
     * converting the source raw values to each space via
     * {@link ColorConverter#convertRaw} and checking gamut via
     * {@link ColorConverter#inGamut}.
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