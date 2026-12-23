package colorimetry.grayscale.perceptual;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.hue.Hsp;

/**
 * HSP Perceived Brightness grayscale.
 *
 * Source: D. R. Finley, "HSP Color Model - Alternative to HSV (HSB) and HSL",
 *         http://alienryderflex.com/hsp.html
 *
 * Extracts P from HSP (default instance, BT.709 Gamma parent) and zeroes hue
 * and saturation. P = sqrt(0.299 R^2 + 0.587 G^2 + 0.114 B^2) over the sRGB
 * values, with Finley's weights.
 */
public final class HspBrightness implements Grayscale {
    public static final HspBrightness INSTANCE = new HspBrightness();

    private HspBrightness() {}

    @Override
    public ColorSpace nativeSpace() {
        return Hsp.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {0.0, 0.0, raw[2]};
    }

    @Override
    public String displayName() {
        return "HSP Perceived Brightness";
    }
}
