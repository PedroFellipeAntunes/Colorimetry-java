package colorimetry.spaces.xyz;

/**
 * CIE XYZ color space adapted to CIE Standard Illuminant D50 (horizon daylight).
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         D50 white point chromaticity: x = 0.3457, y = 0.3585.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Parent of color spaces that reference D50 as their adapted white point,
 * including CIE Lab, CIE LCh, and ProPhoto RGB. Also the standard white
 * point for the ICC Profile Connection Space (PCS).
 *
 * Conversion to the absolute XyzE root uses Bradford chromatic adaptation
 * from D50 to Illuminant E.
 */
public final class XyzD50 extends AdaptedXyzSpace {
    public static final XyzD50 INSTANCE = new XyzD50();

    private XyzD50() {
        super("CIE XYZ D50", 0.3457, 0.3585);
    }
}
