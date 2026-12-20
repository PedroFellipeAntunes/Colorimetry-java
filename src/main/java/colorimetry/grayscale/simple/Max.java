package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * Max decomposition grayscale.
 *
 * Uses the maximum of the three sRGB channels: max(R, G, B).
 */
public final class Max implements Grayscale {
    public static final Max INSTANCE = new Max();

    private Max() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double v = Math.max(raw[0], Math.max(raw[1], raw[2]));

        return new double[] {v, v, v};
    }

    @Override
    public String displayName() {
        return "Max";
    }
}