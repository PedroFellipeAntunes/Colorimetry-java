package colorimetry.bridge;

import colorimetry.*;
import colorimetry.spaces.rgb.Bt709;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hex string conversion utilities for colors.
 * All hex values are interpreted as sRGB. Conversions to other spaces
 * go through the standard ColorValue pipeline.
 */
public final class ColorHex {
    private static final Pattern HEX_PATTERN = Pattern.compile("^#?([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$");

    private ColorHex() {}

    /**
     * Formats a color as an uppercase hex string.
     * Returns "#RRGGBB" for fully opaque colors, "#RRGGBBAA" when alpha is present.
     * Channels and alpha are clamped to the 8-bit range before formatting.
     * Converts through sRGB regardless of the color's current space.
     * NaN and infinity have no hex representation: a non-finite channel
     * (after conversion to sRGB) or alpha throws, in every validation mode.
     *
     * @param color source color in any space
     * @return uppercase hex string with leading '#'
     * @throws IllegalArgumentException if a channel or alpha is NaN or infinite
     */
    public static String toHex(ColorValue color) {
        int[] rgba = ColorBytes.toRgba(color);

        if (rgba[3] < 255) {
            return String.format("#%02X%02X%02X%02X", rgba[0], rgba[1], rgba[2], rgba[3]);
        }

        return String.format("#%02X%02X%02X", rgba[0], rgba[1], rgba[2]);
    }

    /**
     * Parses a hex string into a ColorValue in sRGB.
     * Accepts "#RRGGBB", "RRGGBB", "#RRGGBBAA", or "RRGGBBAA" (hex digits in
     * either case, surrounding whitespace ignored). Anything else returns null.
     *
     * @param hex hex string, may be null
     * @return new ColorValue in sRGB with alpha, or null if parsing fails
     */
    public static ColorValue parse(String hex) {
        if (hex == null) {
            return null;
        }

        Matcher m = HEX_PATTERN.matcher(hex.trim());

        if (!m.matches()) {
            return null;
        }

        String digits = m.group(1);
        int r = Integer.parseInt(digits.substring(0, 2), 16);
        int g = Integer.parseInt(digits.substring(2, 4), 16);
        int b = Integer.parseInt(digits.substring(4, 6), 16);

        if (digits.length() == 8) {
            double a = Integer.parseInt(digits.substring(6, 8), 16) / 255.0 * ColorValue.ALPHA_MAX;

            return ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {r, g, b}, a);
        }

        return ColorValue.of(Bt709.INSTANCE.gamma(), r, g, b);
    }
}