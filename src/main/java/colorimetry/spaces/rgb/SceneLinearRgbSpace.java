package colorimetry.spaces.rgb;

import colorimetry.types.ChannelLayout;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;

/**
 * Scene-linear RGB spaces defined by primaries and a white (ACES 2065-1,
 * ACEScg, DaVinci Wide Gamut): linear only, raw values in [0, 1] with no
 * upper limit, so the spaces are unbounded. The parent is an adapted XYZ
 * space whose white the primaries are balanced to.
 *
 * None of their standards defines an encoding: {@link #gamma()} returns the
 * space itself, as {@link #linear()} does. None publishes luma weights
 * (SMPTE ST 2065-1:2021, Table B.1, p. 13: "Luma-chroma matrix N/A"; the
 * ACEScg specification S-2014-004 and the DaVinci Wide Gamut white paper
 * v1.1, p. 3, give primaries and an RGB to XYZ matrix only), so
 * {@link #lumaCoefficients()} is the Y row of the RGB to XYZ matrix.
 */
abstract class SceneLinearRgbSpace extends RgbConversionSpace implements RgbLike {
    private static final double MAX = 1.0;

    // Red, green and blue in [0, 1], unbounded
    private static final ChannelLayout LAYOUT = rgbLayout(MAX, false, false);

    /**
     * Builds the space from its primaries and the white of its parent.
     *
     * @param displayName name of the space
     * @param white adapted XYZ space whose white the primaries are balanced to; the parent
     * @param primaries xy chromaticities of red, green and blue
     * @throws IllegalArgumentException if the primaries and the white give
     *         a singular matrix, in every validation mode
     */
    SceneLinearRgbSpace(String displayName, XyzLike white, double[][] primaries) {
        super(displayName, white, new PrimariesConversion(primaries, white, MAX), LAYOUT);
    }

    /**
     * @return this space: it is linear
     */
    @Override
    public RgbLike linear() {
        return this;
    }

    /**
     * @return this space: its standard defines no encoding
     */
    @Override
    public RgbLike gamma() {
        return this;
    }
}
