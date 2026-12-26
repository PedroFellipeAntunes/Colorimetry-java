package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color and three darker versions of the same hue and chroma:
 * lightness mixes 0, -0.25, -0.5 and -0.75, a quarter, half and three
 * quarters of the way toward black.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class Shades extends AbstractHarmony {
    public static final Shades INSTANCE = new Shades();

    private Shades() {
        super(Oklch.INSTANCE, "Shades", new double[] {0, 0, 0, 0}, new double[] {0, -0.25, -0.5, -0.75});
    }
}
