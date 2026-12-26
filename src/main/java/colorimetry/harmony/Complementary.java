package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color and the hue opposite it on the OkLCh hue circle (offsets 0 and
 * 180 degrees), at the same lightness and chroma.
 *
 * Source: J. Itten, The Art of Color (1960), as summarized by D. Cohen-Or,
 * O. Sorkine, R. Gal, T. Leyvand and Y.-Q. Xu, "Color Harmonization", ACM
 * Transactions on Graphics 25(3), 2006, section 2: complementary
 * colors as a two-color harmony.
 */
public final class Complementary extends AbstractHarmony {
    public static final Complementary INSTANCE = new Complementary();

    private Complementary() {
        super(Oklch.INSTANCE, "Complementary", new double[] {0, 180}, new double[] {0, 0});
    }
}
