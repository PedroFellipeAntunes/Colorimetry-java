package colorimetry.types;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * Interface for RGB color spaces: a linear-light form and, when the
 * standard defines one, an encoded (gamma) form.
 *
 * Each concrete implementation exposes a public {@code INSTANCE} field
 * and instance methods {@link #linear()} / {@link #gamma()} that return
 * cached variants. A scene-linear space with no standard encoding (ACES
 * 2065-1, ACEScg, DaVinci Wide Gamut) returns itself from both; SMPTE
 * 240M, an encoding of the SMPTE C primaries, returns SMPTE C Linear from
 * {@link #linear()}.
 *
 * Also used as the parameter type in factory methods like
 * {@code Hsb.of(RgbLike parent)} to enforce compile-time type safety
 * when selecting an RGB parent.
 */
public interface RgbLike extends ColorSpace {
    /**
     * Returns the luma coefficients {Wr, Wg, Wb} for this RGB space.
     *
     * Luma weighs the encoded (gamma) channels. A space whose standard
     * publishes luma weights returns them: BT.709 (ITU-R BT.709-6, item
     * 3.2: 0.2126, 0.7152, 0.0722), BT.2020 (ITU-R BT.2020-2, Table 4:
     * 0.2627, 0.6780, 0.0593), BT.601 (ITU-R BT.601-7, section 2.5.1:
     * 0.299, 0.587, 0.114), SMPTE C (SMPTE 170M-2004, section 6.1: 0.299,
     * 0.587, 0.114) and SMPTE 240M (SMPTE 240M-1999, section 5: 0.212,
     * 0.701, 0.087). Every other space returns the default: the Y
     * row of {@link #linearMatrix()}, the relative luminance contribution
     * of each primary. Luma grayscales and HCY read this method, so the
     * weights apply everywhere.
     *
     * Relative luminance is a different quantity: the Y of linear values,
     * always the Y row of {@link #linearMatrix()}, whatever this method
     * returns.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    default double[] lumaCoefficients() {
        return linearMatrix()[1];
    }

    /**
     * Matrix of the conversion of {@link #linear()} to its parent, from
     * normalized values: column j is the parent value of the unit vector e_j,
     * so toParent(denormalize(v)) = M * v for every normalized v of the
     * linear variant.
     *
     * @return 3x3 matrix, rows in the parent's channels, columns R, G, B
     */
    default double[][] linearMatrix() {
        RgbLike space = linear();

        return ColorMath.matrixOf(v -> space.toParent(space.denormalize(v)));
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
     * RGB spaces are bounded by default. A space built on AbstractColorSpace
     * derives the bound from its channels instead: the scene-linear spaces
     * are unbounded.
     */
    @Override
    default boolean isBounded() {
        return true;
    }
}
