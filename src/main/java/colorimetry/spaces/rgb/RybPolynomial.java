package colorimetry.spaces.rgb;

/**
 * Polynomials in one variable for the inverse of {@link RybCube}, as
 * coefficient arrays from the constant term up: sums, products, the
 * determinant of a 3x3 matrix of polynomials, evaluation and real roots.
 */
final class RybPolynomial {
    private static final int BRACKET_ITERATIONS = 200;
    private static final double BRACKET_TOLERANCE = 1e-15;

    private RybPolynomial() {
    }

    static double[] add(double[] a, double[] b) {
        double[] out = new double[Math.max(a.length, b.length)];
        for (int i = 0; i < a.length; i++) {
            out[i] += a[i];
        }
        for (int i = 0; i < b.length; i++) {
            out[i] += b[i];
        }
        return out;
    }

    static double[] scale(double[] a, double factor) {
        double[] out = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            out[i] = a[i] * factor;
        }
        return out;
    }

    static double[] multiply(double[] a, double[] b) {
        double[] out = new double[a.length + b.length - 1];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b.length; j++) {
                out[i + j] += a[i] * b[j];
            }
        }
        return out;
    }

    /**
     * Determinant of a 3x3 matrix of polynomials in b.
     *
     * @param m m[row][column], polynomials from the constant term up
     * @return the determinant
     */
    static double[] det3(double[][][] m) {
        double[] t1 = multiply(m[0][0], add(multiply(m[1][1], m[2][2]), scale(multiply(m[1][2], m[2][1]), -1.0)));
        double[] t2 = multiply(m[0][1], add(multiply(m[1][0], m[2][2]), scale(multiply(m[1][2], m[2][0]), -1.0)));
        double[] t3 = multiply(m[0][2], add(multiply(m[1][0], m[2][1]), scale(multiply(m[1][1], m[2][0]), -1.0)));

        return add(add(t1, scale(t2, -1.0)), t3);
    }

    static double evaluate(double[] p, double x) {
        double out = 0.0;
        for (int i = p.length - 1; i >= 0; i--) {
            out = out * x + p[i];
        }
        return out;
    }

    /**
     * Real roots of a polynomial whose leading coefficient is not zero, in
     * increasing order. The roots of the derivative (found the same way)
     * split the interval of Fujiwara's bound into pieces where the polynomial is
     * monotonic; each piece whose ends have opposite signs holds one root,
     * found by Newton steps safeguarded by bisection (degree 2 by the
     * closed form). Deterministic and with no complex arithmetic; a root of even multiplicity (a tangency) is found only if
     * the polynomial is exactly 0 at a piece end.
     *
     * @param p coefficients from the constant term up
     * @return the real roots
     */
    static double[] realRoots(double[] p) {
        int degree = p.length - 1;
        if (degree == 0) {
            return new double[0];
        }
        if (degree == 1) {
            return new double[] {-p[0] / p[1]};
        }
        if (degree == 2) {
            return quadraticRoots(p[0], p[1], p[2]);
        }

        double[] derivative = new double[degree];
        for (int i = 1; i <= degree; i++) {
            derivative[i - 1] = i * p[i];
        }
        double[] critical = realRoots(derivative);

        // Fujiwara's bound on the absolute value of every root
        double bound = 0.0;
        for (int i = 1; i <= degree; i++) {
            double ratio = Math.abs(p[degree - i] / p[degree]);
            if (i == degree) {
                ratio *= 0.5;
            }
            bound = Math.max(bound, Math.pow(ratio, 1.0 / i));
        }
        bound *= 2.0;

        double[] ends = new double[critical.length + 2];
        ends[0] = -bound;
        for (int i = 0; i < critical.length; i++) {
            ends[i + 1] = Math.max(-bound, Math.min(bound, critical[i]));
        }
        ends[ends.length - 1] = bound;

        double[] roots = new double[degree];
        int count = 0;
        for (int i = 0; i + 1 < ends.length; i++) {
            double lo = ends[i];
            double hi = ends[i + 1];
            double flo = evaluate(p, lo);
            double fhi = evaluate(p, hi);

            if (flo == 0.0) {
                if (count == 0 || roots[count - 1] != lo) {
                    roots[count++] = lo;
                }
                continue;
            }
            if (fhi == 0.0 || (flo < 0.0) == (fhi < 0.0)) {
                continue;
            }

            roots[count++] = rootInBracket(p, derivative, lo, hi, flo);
        }
        double fEnd = evaluate(p, ends[ends.length - 1]);
        if (fEnd == 0.0 && (count == 0 || roots[count - 1] != ends[ends.length - 1])) {
            roots[count++] = ends[ends.length - 1];
        }

        double[] out = new double[count];
        System.arraycopy(roots, 0, out, 0, count);
        return out;
    }

    /**
     * Real roots of c + b x + a x^2 (a != 0), in increasing order, with the
     * form that avoids cancellation.
     *
     * @param c constant term
     * @param b linear coefficient
     * @param a quadratic coefficient
     * @return the real roots
     */
    private static double[] quadraticRoots(double c, double b, double a) {
        double disc = b * b - 4.0 * a * c;
        if (disc < 0.0) {
            return new double[0];
        }
        if (disc == 0.0) {
            return new double[] {-b / (2.0 * a)};
        }
        double q = -0.5 * (b + Math.copySign(Math.sqrt(disc), b));
        double x1 = q / a;
        double x2 = c / q;
        return x1 < x2 ? new double[] {x1, x2} : new double[] {x2, x1};
    }

    /**
     * The root of a polynomial in a bracket where it is monotonic and
     * changes sign: Newton steps from the middle, replaced by a bisection
     * whenever a step leaves the bracket, until a Newton step is below 1e-15
     * of the root (or of 1) or the bracket has no point left inside.
     *
     * @param p the polynomial
     * @param derivative its derivative
     * @param lo lower end
     * @param hi upper end
     * @param flo p(lo), not zero, with the sign opposite to p(hi)
     * @return the root
     */
    private static double rootInBracket(double[] p, double[] derivative, double lo, double hi, double flo) {
        double x = 0.5 * (lo + hi);

        for (int iter = 0; iter < BRACKET_ITERATIONS; iter++) {
            double fx = evaluate(p, x);
            if (fx == 0.0) {
                return x;
            }
            if ((fx < 0.0) == (flo < 0.0)) {
                lo = x;
            } else {
                hi = x;
            }
            double next = x - fx / evaluate(derivative, x);
            if (Math.abs(next - x) <= BRACKET_TOLERANCE * Math.max(1.0, Math.abs(x))) {
                return next > lo && next < hi ? next : x;
            }
            if (!(next > lo && next < hi)) {
                next = 0.5 * (lo + hi);
            }
            if (next <= lo || next >= hi) {
                return x;
            }
            x = next;
        }

        return x;
    }
}
