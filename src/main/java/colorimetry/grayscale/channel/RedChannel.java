package colorimetry.grayscale.channel;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.rgb.Bt709;

/**
 * Red channel isolation grayscale.
 *
 * Extracts the red channel value as brightness.
 */
public final class RedChannel extends ChannelGrayscale {
    public static final RedChannel INSTANCE = new RedChannel();

    private RedChannel() {
        super(Bt709.INSTANCE.gamma(), 0, ChannelGrayscaleFill.REPLICATE, "Red Channel");
    }
}
