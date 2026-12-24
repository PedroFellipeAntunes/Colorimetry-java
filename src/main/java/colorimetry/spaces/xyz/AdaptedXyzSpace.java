package colorimetry.spaces.xyz;

import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ adapted to a white point given by its chromaticity (D50, D60, D65,
 * DCI). The white's tristimulus values, with Y = 1, are the channel maxima;
 * the channel names and the bounds are the root's. The parent is the
 * absolute XYZ root (Illuminant E), reached through Bradford chromatic
 * adaptation.
 */
abstract class AdaptedXyzSpace extends AbstractColorSpace implements XyzLike {
    // White point chromaticity, as published
    private final double[] chromaticity;

    // White point tristimulus, from its chromaticity
    private final double[] neutral;

    // Bradford chromatic adaptation to and from Illuminant E
    private final double[][] toE;
    private final double[][] fromE;

    /**
     * Builds the space from its white's chromaticity.
     *
     * @param displayName name of the space
     * @param x chromaticity x of the white
     * @param y chromaticity y of the white
     */
    AdaptedXyzSpace(String displayName, double x, double y) {
        this(displayName, new double[] {x, y}, ColorMath.xyToXyz(x, y, 1.0));
    }

    private AdaptedXyzSpace(String displayName, double[] chromaticity, double[] neutral) {
        super(displayName, XyzE.INSTANCE, layoutOf(neutral));
        this.chromaticity = chromaticity;
        this.neutral = neutral;
        this.toE = BradfordAdaptation.matrix(neutral, XyzE.WHITE);
        this.fromE = ColorMath.invert(toE);
    }

    /**
     * X, Y and Z from 0 to the white's tristimulus values, unbounded like the XYZ root.
     *
     * @param neutral the white's tristimulus values
     * @return a new layout
     */
    private static ChannelLayout layoutOf(double[] neutral) {
        String[] names = XyzE.INSTANCE.componentNames(true);

        return ChannelLayout.of(
            Channel.of(names[0], 0.0, neutral[0]),
            Channel.of(names[1], 0.0, neutral[1]),
            Channel.of(names[2], 0.0, neutral[2]));
    }

    /**
     * @return x and y of the white, the literal the space is built from
     */
    @Override
    public double[] whiteChromaticity() {
        return chromaticity.clone();
    }

    @Override
    public double[] referenceWhite() {
        return neutral.clone();
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        // Bradford adapted white -> Illuminant E (absolute root)
        return ColorMath.multiply(toE, raw);
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // Illuminant E (absolute root) -> Bradford -> adapted white
        return ColorMath.multiply(fromE, parentRaw);
    }
}
