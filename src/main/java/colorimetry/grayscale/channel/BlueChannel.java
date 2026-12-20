package colorimetry.grayscale.channel;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * Blue channel isolation grayscale.
 *
 * Extracts the blue channel value as brightness.
 */
public final class BlueChannel implements Grayscale {
    public static final BlueChannel INSTANCE = new BlueChannel();

    private BlueChannel() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[2], raw[2], raw[2]};
    }

    @Override
    public String displayName() {
        return "Blue Channel";
    }
}