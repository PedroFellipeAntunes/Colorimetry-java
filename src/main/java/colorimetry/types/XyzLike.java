package colorimetry.types;

import colorimetry.ColorSpace;

/**
 * Interface for adapted XYZ color spaces that carry a reference white point.
 *
 * Implemented by the adapted XYZ spaces. The {@link #referenceWhite()} method
 * returns the tristimulus values of the adapted illuminant, allowing child
 * spaces like CIE Lab and CIE Luv to extract Xn, Yn, Zn generically
 * without hardcoding a specific illuminant.
 *
 * Used as the parameter type in factory methods like
 * {@code CieLab.of(XyzLike parent)} to enforce compile-time type safety.
 */
public interface XyzLike extends ColorSpace {
    /**
     * Returns the XYZ tristimulus values of the reference white point
     * for this adapted XYZ space.
     *
     * @return array of {Xn, Yn, Zn} tristimulus values
     */
    double[] referenceWhite();

    /**
     * Returns the CIE 1931 chromaticity of the reference white. By default it
     * is projected from {@link #referenceWhite()}: x = X / (X + Y + Z),
     * y = Y / (X + Y + Z). A space built from a published chromaticity
     * returns that literal instead.
     *
     * @return array of {x, y}
     */
    default double[] whiteChromaticity() {
        double[] white = referenceWhite();
        double sum = white[0] + white[1] + white[2];

        return new double[] {white[0] / sum, white[1] / sum};
    }
}
