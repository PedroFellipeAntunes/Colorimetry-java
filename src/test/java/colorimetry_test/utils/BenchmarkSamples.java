package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

/**
 * Fixed sample colors for the benchmarks: {@link #COUNT} sRGB colors spread
 * over the cube by multiplicative hashing, the same on every run. Cases
 * index them with {@code i & MASK}, so successive iterations use different
 * colors without a modulo.
 */
public final class BenchmarkSamples {
    /** Number of samples, a power of two. */
    public static final int COUNT = 1024;

    /** Index mask, COUNT - 1. */
    public static final int MASK = COUNT - 1;

    private BenchmarkSamples() {}

    /**
     * Returns the sRGB (BT.709 Gamma) sample values in [0, 255].
     *
     * @return COUNT raw sRGB triples
     */
    public static double[][] srgb() {
        double[][] samples = new double[COUNT][];

        for (int k = 0; k < COUNT; k++) {
            samples[k] = new double[] {(k * 67) & 255, (k * 131) & 255, (k * 197) & 255};
        }

        return samples;
    }

    /**
     * Returns the sRGB samples converted to a space, as colors.
     *
     * @param space target space
     * @return COUNT colors in the space
     */
    public static ColorValue[] colors(ColorSpace space) {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        double[][] raw = srgb();
        ColorValue[] colors = new ColorValue[COUNT];

        for (int k = 0; k < COUNT; k++) {
            colors[k] = ColorValue.of(srgb, raw[k]).to(space);
        }

        return colors;
    }
}
