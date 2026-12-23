package colorimetry.grayscale.simple;

/**
 * Average grayscale.
 *
 * Y = (R + G + B) / 3
 */
public final class Average extends SimpleGrayscale {
    public static final Average INSTANCE = new Average();

    private Average() {
        super("Average");
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double y = (raw[0] + raw[1] + raw[2]) / 3.0;

        return new double[] {y, y, y};
    }
}
