package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * Min decomposition grayscale.
 *
 * Uses the minimum of the three sRGB channels: min(R, G, B).
 */
public final class Min implements Grayscale {
    public static final Min INSTANCE = new Min();

    private Min() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double v = Math.min(raw[0], Math.min(raw[1], raw[2]));

        return new double[] {v, v, v};
    }

    @Override
    public String displayName() {
        return "Min";
    }
}