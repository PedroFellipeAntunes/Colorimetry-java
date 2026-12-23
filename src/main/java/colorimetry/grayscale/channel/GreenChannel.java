package colorimetry.grayscale.channel;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.rgb.Bt709;

/**
 * Green channel isolation grayscale.
 *
 * Extracts the green channel value as brightness.
 */
public final class GreenChannel extends ChannelGrayscale {
    public static final GreenChannel INSTANCE = new GreenChannel();

    private GreenChannel() {
        super(Bt709.INSTANCE.gamma(), 1, ChannelGrayscaleFill.REPLICATE, "Green Channel");
    }
}
