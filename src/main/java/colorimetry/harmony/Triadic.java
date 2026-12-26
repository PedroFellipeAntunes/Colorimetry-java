package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * Three hues forming an equilateral triangle on the OkLCh hue circle
 * (offsets 0, 120 and 240 degrees), at the same lightness and chroma.
 *
 * Source: J. Itten, The Art of Color (1960), as summarized by D. Cohen-Or,
 * O. Sorkine, R. Gal, T. Leyvand and Y.-Q. Xu, "Color Harmonization", ACM
 * Transactions on Graphics 25(3), 2006, section 2: the
 * three-color harmony of hues that form an equilateral triangle.
 */
public final class Triadic extends AbstractHarmony {
    public static final Triadic INSTANCE = new Triadic();

    private Triadic() {
        super(Oklch.INSTANCE, "Triadic", new double[] {0, 120, 240}, new double[] {0, 0, 0});
    }
}
