package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.hue.Hsl;

/**
 * HSL Lightness grayscale.
 *
 * Source: G. H. Joblove and D. Greenberg, "Color Spaces for Computer
 *         Graphics", SIGGRAPH 1978.
 *
 * Uses the Lightness channel of HSL: (max + min) / 2.
 */
public final class LightnessHsl implements Grayscale {
    public static final LightnessHsl INSTANCE = new LightnessHsl();

    private LightnessHsl() {}

    @Override
    public ColorSpace nativeSpace() {
        return Hsl.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {0.0, 0.0, raw[2]};
    }

    @Override
    public String displayName() {
        return "Lightness (HSL)";
    }
}
