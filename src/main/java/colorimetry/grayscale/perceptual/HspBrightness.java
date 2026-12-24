package colorimetry.grayscale.perceptual;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
import colorimetry.spaces.hue.Hsp;

/**
 * HSP Perceived Brightness grayscale.
 *
 * Source: D. R. Finley, "HSP Color Model - Alternative to HSV (HSB) and HSL",
 *         http://alienryderflex.com/hsp.html
 *
 * Extracts P from HSP (default instance, BT.709 Gamma parent) and zeroes hue
 * and saturation. P = sqrt(0.299 R^2 + 0.587 G^2 + 0.114 B^2) over the sRGB
 * values, with Finley's weights, the model's definition (see {@link Hsp}).
 */
public final class HspBrightness extends ChannelGrayscale {
    public static final HspBrightness INSTANCE = new HspBrightness();

    private HspBrightness() {
        super(Hsp.INSTANCE, 2, ChannelGrayscaleFill.ZERO_OTHERS, "HSP Perceived Brightness");
    }
}
