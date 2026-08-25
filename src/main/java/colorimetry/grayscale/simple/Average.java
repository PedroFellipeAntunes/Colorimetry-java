package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.SRgb;

/**
 * Average grayscale.
 *
 * Y = (R + G + B) / 3
 */
public final class Average implements Grayscale {
    public static final Average INSTANCE = new Average();

    private Average() {}

    @Override
    public ColorSpace nativeSpace() {
        return SRgb.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        double y = (raw[0] + raw[1] + raw[2]) / 3.0;

        return new double[] {y, y, y};
    }

    @Override
    public String displayName() {
        return "Average";
    }
}