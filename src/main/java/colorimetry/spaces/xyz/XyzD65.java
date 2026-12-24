package colorimetry.spaces.xyz;

/**
 * CIE XYZ color space adapted to CIE Standard Illuminant D65 (midday daylight).
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         D65 white point chromaticity: x = 0.3127, y = 0.3290.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Parent of all color spaces that reference D65 as their adapted white point,
 * including sRGB/BT.709, Display P3, Adobe RGB, OkLab, CIE Luv, and others.
 *
 * Conversion to the absolute XyzE root uses Bradford chromatic adaptation
 * from D65 to Illuminant E.
 */
public final class XyzD65 extends AdaptedXyzSpace {
    public static final XyzD65 INSTANCE = new XyzD65();

    private XyzD65() {
        super("CIE XYZ D65", 0.3127, 0.3290);
    }
}
