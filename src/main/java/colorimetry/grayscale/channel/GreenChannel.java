package colorimetry.grayscale.channel;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * Green channel isolation grayscale.
 *
 * Extracts the green channel value as brightness.
 */
public final class GreenChannel implements Grayscale {
    public static final GreenChannel INSTANCE = new GreenChannel();

    private GreenChannel() {}

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[1], raw[1], raw[1]};
    }

    @Override
    public String displayName() {
        return "Green Channel";
    }
}