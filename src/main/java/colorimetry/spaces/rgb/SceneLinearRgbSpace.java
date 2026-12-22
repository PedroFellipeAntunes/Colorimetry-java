package colorimetry.spaces.rgb;

import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * Scene-linear RGB spaces defined by primaries and a white (ACES 2065-1,
 * ACEScg, DaVinci Wide Gamut): linear only, raw values in [0, 1] with no
 * upper limit, so the spaces are unbounded. The parent is an adapted XYZ
 * space whose white the primaries are balanced to.
 */
abstract class SceneLinearRgbSpace extends RgbConversionSpace {
    private static final double MAX = 1.0;

    // Red, green and blue in [0, 1], unbounded
    private static final ChannelLayout LAYOUT = rgbLayout(MAX).withBounded(false);

    private final PrimariesConversion primaries;

    /**
     * Builds the space from its primaries and the white of its parent.
     *
     * @param displayName name of the space
     * @param white adapted XYZ space whose white the primaries are balanced to; the parent
     * @param primaries xy chromaticities of red, green and blue
     */
    SceneLinearRgbSpace(String displayName, XyzLike white, double[][] primaries) {
        this(displayName, white, new PrimariesConversion(primaries, white, MAX));
    }

    private SceneLinearRgbSpace(String displayName, XyzLike white, PrimariesConversion primaries) {
        super(displayName, white, primaries, LAYOUT);
        this.primaries = primaries;
    }

    /**
     * Returns the luma coefficients of the space: the Y row of its RGB to
     * XYZ matrix.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return primaries.lumaRow();
    }
}
