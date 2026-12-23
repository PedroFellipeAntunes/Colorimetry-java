package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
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
public final class LmsHpe extends AbstractColorSpace {
    public static final LmsHpe INSTANCE = new LmsHpe();

    // XYZ D65 -> LMS (Hunt-Pointer-Estevez)
    private static final double[][] XYZ_TO_LMS = {
        { 0.4002,  0.7076, -0.0808},
        {-0.2263,  1.1653,  0.0457},
        { 0.0000,  0.0000,  0.9182}
    };

    // LMS -> XYZ D65
    private static final double[][] LMS_TO_XYZ = {
        { 1.8600666125, -1.1294800781,  0.2198983030},
        { 0.3612229249,  0.6388043065, -0.0000071275},
        { 0.0000000000,  0.0000000000,  1.0890873448}
    };

    private LmsHpe() {
        super("LMS (HPE)", XyzD65.INSTANCE, ChannelLayout.of(new String[] {"Long", "Medium", "Short"}, new double[] {0.0, 0.0, 0.0}, new double[] {1.0, 1.0, 1.0}));
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        return ColorMath.multiply(LMS_TO_XYZ, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(XYZ_TO_LMS, parentRaw);
    }
}
