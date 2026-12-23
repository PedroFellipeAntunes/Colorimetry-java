package colorimetry.grayscale.simple;

import java.util.Arrays;

/**
 * Median grayscale.
 *
 * Takes the middle value of the three sRGB channels.
 */
public final class Median extends SimpleGrayscale {
    public static final Median INSTANCE = new Median();

    private Median() {
        super("Median");
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double[] sorted = {raw[0], raw[1], raw[2]};
        Arrays.sort(sorted);
        double v = sorted[1];

        return new double[] {v, v, v};
    }
}
