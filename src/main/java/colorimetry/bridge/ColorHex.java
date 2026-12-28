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
     * Accepts 6 or 8 hex digits, "#RRGGBB" or "#RRGGBBAA", and the
     * shorthands of 3 or 4 digits, "#RGB" or "#RGBA", in which each digit
     * stands for itself doubled ("#123" is "#112233"), as CSS Color Module
     * Level 4, section 5.2 (The RGB Hexadecimal Notations), defines them.
     * The '#' is optional, hex digits are read in either case, and
     * surrounding whitespace is ignored. Anything else, and null, returns
     * null. The result has mode NONE.
     *
     * @param hex hex string, may be null
     * @return new ColorValue in sRGB with alpha, or null if parsing fails
     */
    public static ColorValue parse(String hex) {
        return read(ValidationMode.NONE, hex);
    }

    /**
     * Parses a hex string into a ColorValue in sRGB that carries the given
     * mode, as {@link ColorValue#of(ValidationMode, ColorSpace, double...)}
     * does. The text accepted is the same as {@link #parse(String)}'s, in
     * every mode. Text that cannot be read, and null, is handled with the
     * mode:
     * <ul>
     * <li>NONE returns null.</li>
     * <li>RESOLVE throws, since there is nothing to correct.</li>
     * <li>ERROR throws.</li>
     * </ul>
     *
     * @param mode validation mode of the result
     * @param hex hex string, may be null
     * @return new ColorValue in sRGB with alpha and the given mode; null in
     *         NONE mode if parsing fails
     * @throws IllegalArgumentException if mode is null, or in RESOLVE or
     *         ERROR mode if hex is null or cannot be read
     */
    public static ColorValue parse(ValidationMode mode, String hex) {
        if (mode == null) {
            throw new IllegalArgumentException("A validation mode is required");
        }

        ColorValue color = read(mode, hex);

        if (color == null && mode != ValidationMode.NONE) {
            throw new IllegalArgumentException(hex == null ? "A hex string is required" : "Not a hex color: \"" + hex + "\"");
        }

        return color;
    }

    /**
     * @param mode validation mode of the result
     * @param hex hex string, may be null
     * @return new ColorValue in sRGB with the given mode, or null if hex is
     *         null or cannot be read
     */
    private static ColorValue read(ValidationMode mode, String hex) {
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

        if (length != 3 && length != 4 && length != 6 && length != 8) {
            return null;
        }

        // Digits per channel: 1 in the shorthands, each standing for itself doubled, 2 otherwise
        int width = length <= 4 ? 1 : 2;
        int r = channel(hex, begin, width);
        int g = channel(hex, begin + width, width);
        int b = channel(hex, begin + 2 * width, width);

        if (r < 0 || g < 0 || b < 0) {
            return null;
        }

        if (length == 4 || length == 8) {
            int alpha = channel(hex, begin + 3 * width, width);

            if (alpha < 0) {
                return null;
            }

            double a = alpha / 255.0 * ColorValue.ALPHA_MAX;

            return ColorValue.of(mode, Bt709.INSTANCE.gamma(), new double[] {r, g, b}, a);
        }

        return ColorValue.of(mode, Bt709.INSTANCE.gamma(), r, g, b);
    }

    /**
     * Reads one channel's byte: two hex digits, or one digit doubled.
     *
     * @param text text holding the digits
     * @param index position of the first digit
     * @param width 1 for a digit doubled ("c" is 0xCC), 2 for two digits
     * @return byte value 0-255, or -1 if a character is not a hex digit
     */
    private static int channel(String text, int index, int width) {
        if (width == 2) {
            return hexByte(text, index);
        }

        int digit = hexDigit(text.charAt(index));

        return digit < 0 ? -1 : digit * 17;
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
