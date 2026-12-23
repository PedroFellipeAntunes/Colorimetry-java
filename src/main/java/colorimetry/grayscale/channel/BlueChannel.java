package colorimetry.grayscale.channel;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.rgb.Bt709;

/**
 * Blue channel isolation grayscale.
 *
 * Extracts the blue channel value as brightness.
 */
public final class BlueChannel extends ChannelGrayscale {
    public static final BlueChannel INSTANCE = new BlueChannel();

    private BlueChannel() {
        super(Bt709.INSTANCE.gamma(), 2, ChannelGrayscaleFill.REPLICATE, "Blue Channel");
    }
}
