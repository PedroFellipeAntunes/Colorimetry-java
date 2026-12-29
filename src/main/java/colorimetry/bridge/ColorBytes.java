package colorimetry.bridge;

import colorimetry.Preconditions;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

import java.util.Arrays;

/**
 * Shared 8-bit sRGB quantization for the bridges (hex, AWT).
 * Channels and alpha are clamped to [0, 255] before rounding, so every
 * bridge produces values its target format accepts. NaN and infinity have
 * no 8-bit representation: they are rejected in every validation mode
 * instead of being rounded to an unrelated value.
 */
final class ColorBytes {
    private ColorBytes() {}

    /**
     * Converts a color to 8-bit sRGB channels and alpha.
     *
     * @param color source color in any space
     * @return {r, g, b, a}, each in [0, 255]
     * @throws IllegalArgumentException if a channel (in sRGB) or alpha is
     *         NaN or infinite
     */
    static int[] toRgba(ColorValue color) {
        Preconditions.requireNonNull(color, "color");
        ColorValue rgb = color.to(Bt709.INSTANCE.gamma());

        return new int[] {
            toByte(rgb.get(0), "sRGB red", color),
            toByte(rgb.get(1), "sRGB green", color),
            toByte(rgb.get(2), "sRGB blue", color),
            toByte(color.alpha() / ColorValue.ALPHA_MAX * 255.0, "alpha", color)
        };
    }

    /**
     * Clamps a value to [0, 255] and rounds it.
     *
     * @param value value in 8-bit units
     * @param label channel name for the error message
     * @param color source color, for the error message
     * @return rounded value in [0, 255]
     * @throws IllegalArgumentException if the value is NaN or infinite
     */
    private static int toByte(double value, String label, ColorValue color) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(label + " is " + value + ", not representable in 8 bits ("
                + color.space().displayName() + " " + Arrays.toString(color.get())
                + ", alpha " + color.alpha() + ")");
        }

        return (int) Math.round(ColorMath.clamp(value, 0.0, 255.0));
    }
}
