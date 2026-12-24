package colorimetry.spaces.xyz;

/**
 * CIE XYZ color space adapted to the DCI white point (digital cinema projection).
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector and Environment".
 *         White point chromaticity: x = 0.314, y = 0.351.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * This white point approximates the spectral output of xenon arc lamps used in
 * theatrical digital cinema projectors.
 *
 * Conversion to the absolute XyzE root uses Bradford chromatic adaptation
 * from DCI to Illuminant E.
 */
public final class XyzDci extends AdaptedXyzSpace {
    public static final XyzDci INSTANCE = new XyzDci();

    private XyzDci() {
        super("CIE XYZ DCI", 0.314, 0.351);
    }
}
