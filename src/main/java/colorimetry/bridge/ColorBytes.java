package colorimetry.bridge;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.spaces.rgb.Bt709;

/**
 * Shared 8-bit sRGB quantization for the bridges (hex, AWT).
 * Channels and alpha are clamped to [0, 255] before rounding, so every
 * bridge produces values its target format accepts.
 */
final class ColorBytes {
    private ColorBytes() {}

    /**
     * Converts a color to 8-bit sRGB channels and alpha.
     *
     * @param color source color in any space
     * @return {r, g, b, a}, each in [0, 255]
     */
    static int[] toRgba(ColorValue color) {
        ColorValue rgb = color.to(Bt709.INSTANCE.gamma());

        return new int[] {
            toByte(rgb.get(0)),
            toByte(rgb.get(1)),
            toByte(rgb.get(2)),
            toByte(color.alpha() / ColorValue.ALPHA_MAX * 255.0)
        };
    }

    /**
     * Clamps a value to [0, 255] and rounds it.
     *
     * @param value value in 8-bit units
     * @return rounded value in [0, 255]
     */
    private static int toByte(double value) {
        return (int) Math.round(ColorSpace.clamp(value, 0.0, 255.0));
    }
}
