package colorimetry.spaces.perceptual;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;

/**
 * Base of the spaces built from cone signals: the parent's values become
 * LMS, each LMS channel is compressed (a power, a cube root or PQ), and an
 * opponent matrix turns the compressed signals into the space's channels.
 * The way back inverts each step in reverse order.
 *
 * A subclass gives the step between its parent and LMS and the per-channel
 * compression; the base owns the opponent matrix and its inverse. A
 * subclass whose channels are not the plain matrix product (an extra
 * adjustment of one channel) overrides {@link #opponentOf} and
 * {@link #compressedOf}.
 */
abstract class LmsOpponentSpace extends AbstractColorSpace {
    // Compressed LMS to the space's channels
    private final double[][] toOpponent;

    // The space's channels to compressed LMS
    private final double[][] fromOpponent;

    /**
     * @param displayName name of the space
     * @param parent parent space
     * @param layout channel layout
     * @param toOpponent 3x3 matrix from compressed LMS to the channels
     * @param fromOpponent 3x3 matrix from the channels to compressed LMS
     */
    LmsOpponentSpace(String displayName, ColorSpace parent, ChannelLayout layout, double[][] toOpponent, double[][] fromOpponent) {
        super(displayName, parent, layout);

        this.toOpponent = toOpponent;
        this.fromOpponent = fromOpponent;
    }

    // ===== STEPS GIVEN BY THE SUBCLASS =====

    /**
     * Cone signals of a parent value.
     *
     * @param parentRaw raw values of the parent
     * @return LMS
     */
    abstract double[] lmsOf(double[] parentRaw);

    /**
     * Parent value of cone signals; the inverse of {@link #lmsOf}.
     *
     * @param lms LMS
     * @return raw values of the parent
     */
    abstract double[] parentOf(double[] lms);

    /**
     * Per-channel compression of the cone signals.
     *
     * @param lms LMS
     * @return compressed LMS
     */
    abstract double[] compress(double[] lms);

    /**
     * Inverse of {@link #compress}.
     *
     * @param lmsP compressed LMS
     * @return LMS
     */
    abstract double[] expand(double[] lmsP);

    /**
     * Sign-preserving power: returns -(|v|^exponent) for negative v.
     *
     * Fractional exponents of negative numbers are NaN in Math.pow. The power
     * compressions (IPT, IgPgTg) use this odd extension so out-of-range
     * values stay finite and invert exactly.
     *
     * @param v base, any sign
     * @param exponent exponent
     * @return sign(v) * |v|^exponent
     */
    static double signedPow(double v, double exponent) {
        if (v < 0.0) {
            return -Math.pow(-v, exponent);
        }

        return Math.pow(v, exponent);
    }

    // ===== OPPONENT STEP =====

    /**
     * Channels of the space from compressed LMS.
     *
     * @param lmsP compressed LMS
     * @return raw values of the space
     */
    double[] opponentOf(double[] lmsP) {
        return ColorMath.multiply(toOpponent, lmsP);
    }

    /**
     * Compressed LMS from the channels of the space; the inverse of
     * {@link #opponentOf}.
     *
     * @param raw raw values of the space
     * @return compressed LMS
     */
    double[] compressedOf(double[] raw) {
        return ColorMath.multiply(fromOpponent, raw);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        return parentOf(expand(compressedOf(raw)));
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return opponentOf(compress(lmsOf(parentRaw)));
    }
}
