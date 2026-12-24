package colorimetry_test;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.*;

import java.util.List;

/**
 * Round-trip numerical accuracy test for color spaces.
 *
 * Samples the source space cube in normalized [0,1] steps via
 * {@link CubeSampler}, converts each sample to the target space and back,
 * then measures per-channel error in 0-255 scale. Detects gamut clipping
 * by checking whether the raw conversion (without gamut mapping) produces
 * out-of-bounds values in the target space or any ancestor in the target's
 * chain. The measurement itself lives in {@link RoundTrip}, shared with the
 * round-trip unit test.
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
 *   java RoundTripTest                                    sRGB to all, step=17
 *   java RoundTripTest "BT.2020 Linear"                   BT.2020 Linear to all
 *   java RoundTripTest "BT.2020 Linear" "sRGB"    BT.2020 Linear to sRGB (detailed)
 *   java RoundTripTest "BT.2020 Linear" "" 5              BT.2020 Linear to all, step=5
 */
public final class RoundTripTest {
    /** Source space name. Overridden by args[0]. */
    private static final String DEFAULT_SOURCE = Bt709.INSTANCE.gamma().displayName();

    /** Target space filter. Empty = all spaces. Overridden by args[1]. */
    private static final String DEFAULT_TARGET = "";

    /** RGB step size. Lower = more samples, slower. Overridden by args[2]. */
    private static final int DEFAULT_STEP = 17;

    /**
     * Parses arguments, resolves source and target spaces, and runs
     * round-trip accuracy tests. In summary mode (no target filter),
     * prints one line per space. In detailed mode (target filter set),
     * prints individual failing samples.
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

        int[] counts = new int[RoundTripTag.values().length];

        for (ColorSpace target : targets) {
            RoundTripResult result = RoundTrip.run(sourceSpace, target, sampler, detailed);

            if (detailed) {
                String stats = String.format("max=%.1f  mean=%.3f  clipped=%d  errors=%d  exceptions=%d",
                    result.maxError, result.meanError, result.clips, result.errors(), result.exceptions);
                ColorTestUtil.printResult(target.displayName() + " | " + stats, result.elapsed, result.log);

                continue;
            }

            RoundTripTag tag = result.tag();
            counts[tag.ordinal()]++;

            System.out.printf("%-4s  %-28s  max=%-6.1f  mean=%.3f  clipped=%d  errors=%d  (%dms)%n",
                tag, target.displayName(), result.maxError, result.meanError, result.clips, result.errors(), result.elapsed);
        }

        if (!detailed) {
            System.out.println();
            System.out.println("Summary: " + counts[RoundTripTag.PASS.ordinal()] + " PASS | " + counts[RoundTripTag.CLIP.ordinal()] + " CLIP | "
                + counts[RoundTripTag.WARN.ordinal()] + " WARN | " + counts[RoundTripTag.FAIL.ordinal()] + " FAIL");
        }
    }
}
