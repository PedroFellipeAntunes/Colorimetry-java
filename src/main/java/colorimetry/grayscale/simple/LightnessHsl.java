package colorimetry.grayscale.simple;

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
public final class LightnessHsl extends ChannelGrayscale {
    public static final LightnessHsl INSTANCE = new LightnessHsl();

    private LightnessHsl() {
        super(Hsl.INSTANCE, 2, ChannelGrayscaleFill.ZERO_OTHERS, "Lightness (HSL)");
    }
}
