package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color, its two neighbors 30 degrees away, and the two hues 30
 * degrees either side of its complement (offsets 0, 30, 150, 210 and 330
 * degrees), at the same lightness and chroma. Some tools use the name for
 * other sets of hues.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class DoubleSplitComplementary extends AbstractHarmony {
    public static final DoubleSplitComplementary INSTANCE = new DoubleSplitComplementary();

    private DoubleSplitComplementary() {
        super(Oklch.INSTANCE, "Double split-complementary", new double[] {0, 30, 150, 210, 330}, new double[] {0, 0, 0, 0, 0});
    }
}
