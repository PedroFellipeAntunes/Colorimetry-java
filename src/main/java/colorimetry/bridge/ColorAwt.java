package colorimetry.bridge;

import colorimetry.*;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

/**
 * Conversion utilities between ColorValue and java.awt.Color.
 * All AWT interop goes through sRGB since java.awt.Color is sRGB-based.
 */
public final class ColorAwt {
    private ColorAwt() {}

    /**
     * Converts a ColorValue to a java.awt.Color via sRGB.
     * Channels and alpha are clamped to [0, 255] before rounding.
     * NaN and infinity have no AWT representation: a non-finite channel
     * (after conversion to sRGB) or alpha throws, in every validation mode.
     *
     * @param color source color in any space
     * @return AWT Color with alpha
     * @throws IllegalArgumentException if color is null, or a channel or
     *         alpha is NaN or infinite
     */
    public static java.awt.Color toAWT(ColorValue color) {
        int[] rgba = ColorBytes.toRgba(color);

        return new java.awt.Color(rgba[0], rgba[1], rgba[2], rgba[3]);
    }

    /**
     * Creates a ColorValue in sRGB from a java.awt.Color.
     *
     * @param color AWT Color source
     * @return new ColorValue in sRGB with normalized alpha
     * @throws IllegalArgumentException if color is null
     */
    public static ColorValue fromAWT(java.awt.Color color) {
        Preconditions.requireNonNull(color, "color");

        double alpha = color.getAlpha() / 255.0 * ColorValue.ALPHA_MAX;

        return ColorValue.of(
            Bt709.INSTANCE.gamma(),
            new double[] {color.getRed(), color.getGreen(), color.getBlue()},
            alpha
        );
    }
}
