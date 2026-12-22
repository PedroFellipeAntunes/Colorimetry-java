package colorimetry.spaces.rgb;

import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * Conversion of a linear-light RGB space to the adapted XYZ space of its
 * white: the matrices between raw values in [0, max] and XYZ, derived once
 * from the primaries and the white, with the channel scale folded in.
 */
final class PrimariesConversion implements RgbConversion {
    private final double[][] rawToXyz;
    private final double[][] xyzToRaw;

    // Y row of the unscaled RGB to XYZ matrix
    private final double[] lumaRow;

    /**
     * @param primaries xy chromaticities of red, green and blue
     * @param white adapted XYZ space whose white the primaries are balanced to
     * @param max raw value of a full channel
     */
    PrimariesConversion(double[][] primaries, XyzLike white, double max) {
        double[][] toXyz = RgbPrimaryMatrix.rgbToXyz(primaries, white.referenceWhite());
        double[][] fromXyz = ColorMath.invert(toXyz);

        this.rawToXyz = ColorMath.scale(toXyz, 1.0 / max);
        this.xyzToRaw = ColorMath.scale(fromXyz, max);
        this.lumaRow = toXyz[1].clone();
    }

    @Override
    public double[] toParent(double[] raw) {
        return ColorMath.multiply(rawToXyz, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(xyzToRaw, parentRaw);
    }

    /**
     * Returns the luma coefficients of the primaries: the Y row of the RGB to
     * XYZ matrix.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    double[] lumaRow() {
        return lumaRow.clone();
    }
}
