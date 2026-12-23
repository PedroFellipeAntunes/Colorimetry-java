package colorimetry.bridge;

import colorimetry.*;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

/**
 * Hex string conversion utilities for colors.
 * All hex values are interpreted as sRGB. Conversions to other spaces
 * go through the standard ColorValue pipeline.
 */
public final class ColorHex {
    private static final char[] DIGITS = "0123456789ABCDEF".toCharArray();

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
        int bytes = rgba[3] < 255 ? 4 : 3;
        char[] text = new char[1 + 2 * bytes];
        text[0] = '#';

        // Each byte is in [0, 255]: two uppercase hex digits
        for (int i = 0; i < bytes; i++) {
            text[1 + 2 * i] = DIGITS[rgba[i] >> 4];
            text[2 + 2 * i] = DIGITS[rgba[i] & 0xF];
        }

        return new String(text);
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

        // Bounds of the trimmed text, same rule as String.trim(), without copying it
        int begin = 0;
        int end = hex.length();

        while (begin < end && hex.charAt(begin) <= ' ') {
            begin++;
        }

        while (end > begin && hex.charAt(end - 1) <= ' ') {
            end--;
        }

        if (begin < end && hex.charAt(begin) == '#') {
            begin++;
        }

        int length = end - begin;

        if (length != 6 && length != 8) {
            return null;
        }

        int r = hexByte(hex, begin);
        int g = hexByte(hex, begin + 2);
        int b = hexByte(hex, begin + 4);

        if (r < 0 || g < 0 || b < 0) {
            return null;
        }

        if (length == 8) {
            int alpha = hexByte(hex, begin + 6);

            if (alpha < 0) {
                return null;
            }

            double a = alpha / 255.0 * ColorValue.ALPHA_MAX;

            return ColorValue.of(Bt709.INSTANCE.gamma(), new double[] {r, g, b}, a);
        }

        return ColorValue.of(Bt709.INSTANCE.gamma(), r, g, b);
    }

    /**
     * Reads the byte written as two hex digits at a position.
     *
     * @param text text holding the digits
     * @param index position of the first digit
     * @return byte value 0-255, or -1 if either character is not a hex digit
     */
    private static int hexByte(String text, int index) {
        int high = hexDigit(text.charAt(index));
        int low = hexDigit(text.charAt(index + 1));

        if (high < 0 || low < 0) {
            return -1;
        }

        return high * 16 + low;
    }

    /**
     * Value of an ASCII hex digit. Unlike Character.digit, digits from other
     * scripts (such as fullwidth or Arabic-Indic digits) are rejected.
     *
     * @param c character to read
     * @return digit value 0-15, or -1 if c is not 0-9, a-f or A-F
     */
    private static int hexDigit(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }

        if (c >= 'a' && c <= 'f') {
            return c - 'a' + 10;
        }

        if (c >= 'A' && c <= 'F') {
            return c - 'A' + 10;
        }

        return -1;
    }
}
