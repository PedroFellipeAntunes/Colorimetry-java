package colorimetry.spaces.xyz;

/**
 * CIE XYZ color space adapted to the ACES D60 white point.
 *
 * Source: SMPTE ST 2065-1:2021, "Academy Color Encoding Specification",
 *         Table 2, p. 7.
 *         White point chromaticity: x = 0.32168, y = 0.33767.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Conversion to the absolute XyzE root uses Bradford chromatic adaptation
 * from D60 to Illuminant E.
 */
public final class XyzD60 extends AdaptedXyzSpace {
    public static final XyzD60 INSTANCE = new XyzD60();

    private XyzD60() {
        super("CIE XYZ D60", 0.32168, 0.33767);
    }
}
