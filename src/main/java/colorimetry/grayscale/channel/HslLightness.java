package colorimetry.grayscale.channel;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.hue.Hsl;

/**
 * HSL Lightness grayscale.
 *
 * Source: G. H. Joblove and D. Greenberg, "Color Spaces for Computer
 *         Graphics", SIGGRAPH 1978.
 *
 * Uses the Lightness channel of HSL: (max + min) / 2.
 */
public final class HslLightness extends ChannelGrayscale {
    public static final HslLightness INSTANCE = new HslLightness();

    private HslLightness() {
        super(Hsl.INSTANCE, 2, ChannelGrayscaleFill.ZERO_OTHERS, "HSL Lightness");
    }
}
