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

    private static final double[] DEFAULTS = {0.6, C_MAX * 0.3, 0.0};

    private Oklch() {
        super("OK LCh", Oklab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, new double[] {1.0, C_MAX, 360.0});
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    @Override
    public double componentStep(int i) {
        return 0.001;
    }
}
