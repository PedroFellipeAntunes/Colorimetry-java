package colorimetry.types;

import colorimetry.ColorSpace;

/**
 * Interface for RGB color spaces that exist in both linear-light and
 * gamma-encoded forms.
 *
 * Each concrete implementation exposes a public {@code INSTANCE} field
 * (the linear variant, which lives in the conversion tree) and instance
 * methods {@link #linear()} / {@link #gamma()} that return cached
 * variants.
 *
 * Also used as the parameter type in factory methods like
 * {@code Hsb.of(RgbLike parent)} to enforce compile-time type safety
 * when selecting an RGB parent.
 */
public interface RgbLike extends ColorSpace {
    /**
     * Returns the linear RGB to XYZ matrix of this space, derived from its
     * primaries and the reference white of its XYZ parent.
     *
     * @return copy of the 3x3 matrix, rows X, Y, Z; columns R, G, B
     */
    double[][] rgbToXyzMatrix();

    /**
     * Returns the luma coefficients {Wr, Wg, Wb} for this RGB space.
     *
     * By default they are the Y-row of the RGB-to-XYZ matrix: the relative
     * luminance contribution of each primary. A space whose standard defines
     * its own rounded luma constants overrides this (e.g. BT.601 defines
     * 0.299, 0.587, 0.114). Luma grayscale methods and HCY read this
     * method, so the override applies everywhere.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    default double[] lumaCoefficients() {
        return rgbToXyzMatrix()[1];
    }

    /**
     * Returns the linear-light variant of this RGB space.
     *
     * @return the linear instance (same object if already linear)
     */
    RgbLike linear();

    /**
     * Returns the gamma-encoded variant of this RGB space.
     *
     * @return the gamma instance (same object if already gamma)
     */
    RgbLike gamma();

    /**
     * RGB spaces are bounded by default.
     */
    @Override
    default boolean isBounded() {
        return true;
    }
}