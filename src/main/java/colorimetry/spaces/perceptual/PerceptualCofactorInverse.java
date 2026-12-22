package colorimetry.spaces.perceptual;

/**
 * Inverse of a 3x3 matrix by cofactor expansion, as IgPgTg and JzAzBz derive
 * their inverse matrices. Kept apart from ColorMath.invert, which orders the
 * operations differently and so gives different bits.
 */
final class PerceptualCofactorInverse {
    private PerceptualCofactorInverse() {
    }

    /**
     * Computes the inverse of a 3x3 matrix via cofactor expansion: the
     * cofactors times the reciprocal of the determinant.
     *
     * @param m 3x3 matrix
     * @return inverted 3x3 matrix
     */
    static double[][] invert(double[][] m) {
        double a = m[0][0], b = m[0][1], c = m[0][2];
        double d = m[1][0], e = m[1][1], f = m[1][2];
        double g = m[2][0], h = m[2][1], k = m[2][2];

        double det = a * (e * k - f * h) - b * (d * k - f * g) + c * (d * h - e * g);
        double inv = 1.0 / det;

        return new double[][] {
            {(e * k - f * h) * inv, (c * h - b * k) * inv, (b * f - c * e) * inv},
            {(f * g - d * k) * inv, (a * k - c * g) * inv, (c * d - a * f) * inv},
            {(d * h - e * g) * inv, (b * g - a * h) * inv, (a * e - b * d) * inv}
        };
    }
}
