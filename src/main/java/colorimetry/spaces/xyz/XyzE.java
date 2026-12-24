package colorimetry.spaces.xyz;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * CIE XYZ absolute color space.
 *
 * This space is illuminant-independent and represents raw tristimulus values
 * as defined by the CIE 1931 2° Standard Observer. It acts as the conversion hub
 * between illuminant-adapted subtrees (D65, D50, etc.).
 *
 * The root uses Illuminant E (equal-energy, X=Y=Z) as its neutral reference.
 * Illuminant-specific children (XyzD65, XyzD50) perform Bradford chromatic
 * adaptation to/from this neutral root.
 */
public final class XyzE extends AbstractColorSpace {
    public static final XyzE INSTANCE = new XyzE();

    /** Illuminant E white point (X = Y = Z = 1), the neutral of the root. */
    static final double[] WHITE = {1.0, 1.0, 1.0};

    private XyzE() {
        super("CIE XYZ E", null, ChannelLayout.of(
            Channel.of("X", 0.0, 1.0),
            Channel.of("Y", 0.0, 1.0),
            Channel.of("Z", 0.0, 1.0)));
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        throw new UnsupportedOperationException(displayName() + " is a root space and has no parent conversion");
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        throw new UnsupportedOperationException(displayName() + " is a root space and has no parent conversion");
    }
}
