package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * Two complementary pairs 60 degrees apart, a rectangle on the OkLCh hue
 * circle (offsets 0, 60, 180 and 240 degrees), at the same lightness and
 * chroma.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class Tetradic extends AbstractHarmony {
    public static final Tetradic INSTANCE = new Tetradic();

    private Tetradic() {
        super(Oklch.INSTANCE, "Tetradic", new double[] {0, 60, 180, 240}, new double[] {0, 0, 0, 0});
    }
}
