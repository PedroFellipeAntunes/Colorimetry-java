package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * Four hues forming a square on the OkLCh hue circle (offsets 0, 90, 180
 * and 270 degrees), at the same lightness and chroma.
 *
 * Source: J. Itten, The Art of Color (1960), as summarized by D. Cohen-Or,
 * O. Sorkine, R. Gal, T. Leyvand and Y.-Q. Xu, "Color Harmonization", ACM
 * Transactions on Graphics 25(3), 2006, section 2: the
 * four-color harmony of hues forming a square.
 */
public final class Square extends AbstractHarmony {
    public static final Square INSTANCE = new Square();

    private Square() {
        super(Oklch.INSTANCE, "Square", new double[] {0, 90, 180, 270}, new double[] {0, 0, 0, 0});
    }
}
