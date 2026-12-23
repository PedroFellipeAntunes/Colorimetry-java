package colorimetry.grayscale.simple;

/**
 * Min decomposition grayscale.
 *
 * Uses the minimum of the three sRGB channels: min(R, G, B).
 */
public final class Min extends SimpleGrayscale {
    public static final Min INSTANCE = new Min();

    private Min() {
        super("Min");
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double v = Math.min(raw[0], Math.min(raw[1], raw[2]));

        return new double[] {v, v, v};
    }
}
