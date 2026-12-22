package colorimetry.spaces.perceptual;

import colorimetry.types.PolarLabSpace;

/**
 * OKLCH cylindrical color space descriptor.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         Cylindrical transform of Oklab.
 */
public final class Oklch extends PolarLabSpace {
    public static final Oklch INSTANCE = new Oklch();

    // ===== METADATA =====

    static final double C_MAX = 0.3296;

    private Oklch() {
        super("OK LCh", Oklab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, new double[] {1.0, C_MAX, 360.0});
    }
}
