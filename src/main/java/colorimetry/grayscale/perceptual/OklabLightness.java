package colorimetry.grayscale.perceptual;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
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
public final class OklabLightness implements Grayscale {
    public static final OklabLightness INSTANCE = new OklabLightness();

    private OklabLightness() {}

    @Override
    public ColorSpace nativeSpace() {
        return Oklab.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[0], 0.0, 0.0};
    }

    @Override
    public String displayName() {
        return "Oklab L Lightness";
    }
}
