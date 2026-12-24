package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * LMS color space using the Hunt-Pointer-Estevez (HPE) matrix.
 *
 * Source: Hunt, "The Reproduction of Colour", 6th edition, 2004.
 *         Estevez, "On the Fundamental Data-Base of Normal and Dichromatic
 *         Color Vision", PhD Thesis, University of Amsterdam, 1979.
 *
 * Models the response of the three cone types in the human retina:
 * L (long, red), M (medium, green), S (short, blue).
 */
public final class LmsHpeD65 extends AbstractColorSpace {
    public static final LmsHpeD65 INSTANCE = new LmsHpeD65();

    // XYZ D65 -> LMS (Hunt-Pointer-Estevez)
    private static final double[][] XYZ_TO_LMS = {
        { 0.4002,  0.7076, -0.0808},
        {-0.2263,  1.1653,  0.0457},
        { 0.0000,  0.0000,  0.9182}
    };

    // LMS -> XYZ D65
    private static final double[][] LMS_TO_XYZ = ColorMath.invert(XYZ_TO_LMS);

    private LmsHpeD65() {
        super("LMS HPE D65", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("Long", 0.0, 1.0),
            Channel.of("Medium", 0.0, 1.0),
            Channel.of("Short", 0.0, 1.0)));
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        return ColorMath.multiply(LMS_TO_XYZ, raw);
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return ColorMath.multiply(XYZ_TO_LMS, parentRaw);
    }
}
