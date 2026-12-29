package colorimetry.spaces.rgb;

import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * What the display RGB spaces share: raw values in [0, 255], shown rounded,
 * bounded, and the two conversions of each pair (linear variant to its
 * white's XYZ, encoded variant to the linear one).
 *
 * The layout declares its box within the parent's box: every transfer curve
 * maps [0, 1] onto [0, 1], so an encoded variant's box decodes into its
 * linear parent's box (SMPTE 240M's parent is SMPTE C Linear, the linear
 * form of its own primaries and white). A linear variant's parent, an XYZ
 * space, is not bounded, so there the declaration adds nothing.
 */
final class DisplayRgb {
    /** Raw value of a full channel. */
    static final double MAX = 255.0;

    /** Red, green and blue in [0, 255], bounded, shown rounded, box within the parent's box. */
    static final ChannelLayout LAYOUT = RgbConversionSpace.rgbLayout(MAX, true, true).withBoxWithinParentBounds();

    private DisplayRgb() {}

    /**
     * @param primaries xy chromaticities of red, green and blue
     * @param white adapted XYZ space whose white the primaries are balanced to
     * @return the conversion of a linear-light display space to its white's XYZ
     * @throws IllegalArgumentException if the primaries and the white give
     *         a singular matrix, in every validation mode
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
