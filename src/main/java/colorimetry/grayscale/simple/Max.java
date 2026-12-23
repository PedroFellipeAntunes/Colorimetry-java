package colorimetry.grayscale.simple;

/**
 * Max decomposition grayscale.
 *
 * Uses the maximum of the three sRGB channels: max(R, G, B).
 */
public final class Max extends SimpleGrayscale {
    public static final Max INSTANCE = new Max();

    private Max() {
        super("Max");
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double v = Math.max(raw[0], Math.max(raw[1], raw[2]));

        return new double[] {v, v, v};
    }
}
