package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color and its two neighbors 30 degrees away on the OkLCh hue circle
 * (offsets 0, -30 and 30 degrees), at the same lightness and chroma.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class Analogous extends AbstractHarmony {
    public static final Analogous INSTANCE = new Analogous();

    private Analogous() {
        super(Oklch.INSTANCE, "Analogous", new double[] {0, -30, 30}, new double[] {0, 0, 0});
    }
}
