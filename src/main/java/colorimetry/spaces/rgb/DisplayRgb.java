package colorimetry.spaces.rgb;

import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * What the display RGB spaces share: raw values in [0, 255], shown rounded,
 * bounded, and the two conversions of each pair (linear variant to its
 * white's XYZ, encoded variant to the linear one).
 */
final class DisplayRgb {
    /** Raw value of a full channel. */
    static final double MAX = 255.0;

    /** Red, green and blue in [0, 255], bounded, shown rounded. */
    static final ChannelLayout LAYOUT = RgbConversionSpace.rgbLayout(MAX).withBounded(true).withRounding();

    private DisplayRgb() {}

    /**
     * @param primaries xy chromaticities of red, green and blue
     * @param white adapted XYZ space whose white the primaries are balanced to
     * @return the conversion of a linear-light display space to its white's XYZ
     */
    static RgbConversion linear(double[][] primaries, XyzLike white) {
        return new PrimariesConversion(primaries, white, MAX);
    }

    /**
     * @param curve transfer curve between linear and encoded values
     * @return the conversion of an encoded display space to its linear variant
     */
    static RgbConversion encoded(TransferCurve curve) {
        return new TransferCurveConversion(curve, MAX);
    }
}
