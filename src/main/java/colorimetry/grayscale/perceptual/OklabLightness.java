package colorimetry.grayscale.perceptual;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.perceptual.Oklab;

/**
 * Oklab L Lightness grayscale.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         https://bottosson.github.io/posts/oklab/
 *
 * Extracts L from Oklab and zeroes the chromatic channels.
 * More perceptually uniform than CIE L*, especially in saturated tones.
 */
public final class OklabLightness extends ChannelGrayscale {
    public static final OklabLightness INSTANCE = new OklabLightness();

    private OklabLightness() {
        super(Oklab.INSTANCE, 0, ChannelGrayscaleFill.ZERO_OTHERS, "Oklab L Lightness");
    }
}
