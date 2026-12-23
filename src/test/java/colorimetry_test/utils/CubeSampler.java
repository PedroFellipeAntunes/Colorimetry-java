package colorimetry_test.utils;

/**
 * Samples the RGB cube [0,255]^3 at regular intervals.
 * Converts a flat index to 3-channel values for parallel iteration.
 *
 * Usage:
 *   CubeSampler sampler = new CubeSampler(17);
 *   IntStream.range(0, sampler.total()).parallel().forEach(idx -> {
 *       int[] rgb = sampler.indexToRgb(idx);
 *       double[] norm = sampler.indexToNormalized(idx);
 *   });
 */
public final class CubeSampler {
    private final int step;
    private final int maxVal;
    private final int nPerCh;
    private final int nGxB;
    private final int total;

    /**
     * Creates a sampler with the given step size.
     * Always includes 0 and the highest multiple of step at or below 255.
     *
     * @param step interval between samples per channel
     */
    public CubeSampler(int step) {
        this.step = step;
        this.maxVal = (255 / step) * step;
        this.nPerCh = maxVal / step + 1;
        this.nGxB = nPerCh * nPerCh;
        this.total = nPerCh * nPerCh * nPerCh;
    }

    /**
     * Highest sampled value per channel.
     * May be less than 255 if step does not divide 255 evenly.
     *
     * @return highest multiple of step at or below 255
     */
    public int maxVal() {
        return maxVal;
    }

    /**
     * Total number of samples in the cube.
     *
     * @return nPerCh^3
     */
    public int total() {
        return total;
    }

    /**
     * Samples per channel.
     *
     * @return number of distinct values per channel
     */
    public int perChannel() {
        return nPerCh;
    }

    /**
     * Step size.
     *
     * @return interval between samples
     */
    public int step() {
        return step;
    }

    /**
     * Converts a flat index to integer RGB values [0, maxVal].
     *
     * @param idx flat index in [0, total)
     * @return {r, g, b} in integer steps
     */
    public int[] indexToRgb(int idx) {
        return new int[] {
            (idx / nGxB) * step,
            ((idx / nPerCh) % nPerCh) * step,
            (idx % nPerCh) * step
        };
    }

    /**
     * Converts a flat index to normalized [0, 1] values.
     *
     * @param idx flat index in [0, total)
     * @return {r, g, b} normalized to [0, 1]
     */
    public double[] indexToNormalized(int idx) {
        int[] rgb = indexToRgb(idx);

        return new double[] {rgb[0] / 255.0, rgb[1] / 255.0, rgb[2] / 255.0};
    }
}
