package colorimetry.harmony;

import colorimetry.spaces.perceptual.Oklch;

/**
 * The color at five lightnesses of the same hue and chroma: lightness mixes
 * 0, -0.5, -0.25, 0.25 and 0.5, halfway and a quarter of the way toward
 * black and toward white, the color itself first.
 *
 * Source: a convention of color tools and design handbooks, with no single
 * defining reference.
 */
public final class Monochromatic extends AbstractHarmony {
    public static final Monochromatic INSTANCE = new Monochromatic();

    private Monochromatic() {
        super(Oklch.INSTANCE, "Monochromatic", new double[] {0, 0, 0, 0, 0}, new double[] {0, -0.5, -0.25, 0.25, 0.5});
    }
}
