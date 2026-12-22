package colorimetry.spaces.perceptual;

import colorimetry.types.PolarLabSpace;

/**
 * JzCzHz color space descriptor. Polar (cylindrical) form of JzAzBz.
 *
 * Source: Safdar, Cui, Kim and Luo (2017). Jz is lightness, Cz is chroma (distance
 *         from neutral axis), Hz is hue angle in degrees.
 */
public final class JzCzHz extends PolarLabSpace {
    public static final JzCzHz INSTANCE = new JzCzHz();

    private static final double[] DEFAULTS = {0.11, 0.0, 0.0};

    private JzCzHz() {
        super("JzCzHz", JzAzBz.INSTANCE, new String[] {"Jz", "Chroma", "Hue"}, new double[] {0.25, 0.22, 360.0});
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    @Override
    public double componentStep(int i) {
        return i == 2 ? 1.0 : 0.001;
    }
}
