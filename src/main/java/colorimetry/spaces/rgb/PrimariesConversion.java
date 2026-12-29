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

    /**
     * @param primaries xy chromaticities of red, green and blue
     * @param white adapted XYZ space whose white the primaries are balanced to
     * @param max raw value of a full channel
     * @throws IllegalArgumentException if the primaries and the white give
     *         a singular matrix, in every validation mode
     */
    PrimariesConversion(double[][] primaries, XyzLike white, double max) {
        double[][] toXyz = RgbPrimaryMatrix.rgbToXyz(primaries, white.referenceWhite());
        double[][] fromXyz = ColorMath.invert(toXyz);

        this.rawToXyz = ColorMath.scale(toXyz, 1.0 / max);
        this.xyzToRaw = ColorMath.scale(fromXyz, max);
    }

    @Override
    public double[] toParent(double[] raw) {
        return ColorMath.multiply(rawToXyz, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(xyzToRaw, parentRaw);
    }
}
