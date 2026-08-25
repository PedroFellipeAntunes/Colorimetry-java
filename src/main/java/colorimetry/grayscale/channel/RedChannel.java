package colorimetry.grayscale.channel;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.SRgb;

/**
 * Red channel isolation grayscale.
 *
 * Extracts the red channel value as brightness.
 */
public final class RedChannel implements Grayscale {
    public static final RedChannel INSTANCE = new RedChannel();

    private RedChannel() {}

    @Override
    public ColorSpace nativeSpace() {
        return SRgb.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[0], raw[0], raw[0]};
    }

    @Override
    public String displayName() {
        return "Red Channel";
    }
}