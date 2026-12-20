package colorimetry.math;

/**
 * Shared numeric helpers used by color space implementations.
 */
public final class ColorMath {
    private ColorMath() {
    }

    // ===== POWER =====

    /**
     * Sign-preserving power: returns -(|v|^exponent) for negative v.
     *
     * Fractional exponents of negative numbers are NaN in Math.pow. Transfer
     * and compression curves use this odd extension so out-of-range values
     * stay finite and invert exactly.
     *
     * @param v base, any sign
     * @param exponent exponent
     * @return sign(v) * |v|^exponent
     */
    public static double signedPow(double v, double exponent) {
        if (v < 0.0) {
            return -Math.pow(-v, exponent);
        }

        return Math.pow(v, exponent);
    }
}
