package colorimetry.bridge;

import colorimetry.*;
import colorimetry.spaces.rgb.Bt709;

/**
 * Conversion utilities between ColorValue and java.awt.Color.
 * All AWT interop goes through sRGB since java.awt.Color is sRGB-based.
 */
public final class ColorAwt {
    private ColorAwt() {}

    /**
     * Converts a ColorValue to a java.awt.Color via sRGB.
     * Channels are clamped to [0, 255] before rounding.
     *
     * @param color source color in any space
     * @return AWT Color with alpha
     */
    public static java.awt.Color toAWT(ColorValue color) {
        ColorValue rgb = color.to(Bt709.INSTANCE.gamma());

        int r = (int) Math.round(ColorSpace.clamp(rgb.get(0), 0.0, 255.0));
        int g = (int) Math.round(ColorSpace.clamp(rgb.get(1), 0.0, 255.0));
        int b = (int) Math.round(ColorSpace.clamp(rgb.get(2), 0.0, 255.0));
        int a = (int) Math.round(color.alpha() / ColorValue.ALPHA_MAX * 255.0);

        return new java.awt.Color(r, g, b, a);
    }

    /**
     * Creates a ColorValue in sRGB from a java.awt.Color.
     *
     * @param color AWT Color source
     * @return new ColorValue in sRGB with normalized alpha
     */
    public static ColorValue fromAWT(java.awt.Color color) {
        double alpha = color.getAlpha() / 255.0 * ColorValue.ALPHA_MAX;

        return ColorValue.of(
            Bt709.INSTANCE.gamma(),
            new double[] {color.getRed(), color.getGreen(), color.getBlue()},
            alpha
        );
    }
}