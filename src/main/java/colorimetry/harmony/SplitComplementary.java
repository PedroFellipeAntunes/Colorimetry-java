package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color and the two hues 30 degrees either side of its complement
 * (offsets 0, 150 and 210 degrees), at the same lightness and chroma.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class SplitComplementary extends AbstractHarmony {
    public static final SplitComplementary INSTANCE = new SplitComplementary();

    private SplitComplementary() {
        super(Oklch.INSTANCE, "Split-complementary", new double[] {0, 150, 210}, new double[] {0, 0, 0});
    }
}
