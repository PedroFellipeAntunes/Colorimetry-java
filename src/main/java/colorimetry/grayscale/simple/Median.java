package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

import java.util.Arrays;

/**
 * Median grayscale.
 *
 * Takes the middle value of the three sRGB channels.
 */
public final class Median implements Grayscale {
    public static final Median INSTANCE = new Median();

    private Median() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double[] sorted = {raw[0], raw[1], raw[2]};
        Arrays.sort(sorted);
        double v = sorted[1];

        return new double[] {v, v, v};
    }

    @Override
    public String displayName() {
        return "Median";
    }
}