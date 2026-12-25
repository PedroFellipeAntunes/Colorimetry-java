package colorimetry.spaces.rgb;

import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * RYB (Red, Yellow, Blue) color space descriptor.
 *
 * Source: Gossett and Chen, "Paint Inspired Color Mixing and Compositing
 *         for Visualization", IEEE INFOVIS, 2004.
 *
 * Uses trilinear interpolation of 8 RGB corners to map the RYB cube to RGB,
 * as the paper's text and worked example do (its appendix code uses a
 * cubic weight instead). Corner values approximate Johannes Itten's color
 * wheel for subtractive paint mixing. Parent is the gamma-encoded BT.709
 * variant (sRGB).
 *
 * Its box lies within sRGB's box by construction: trilinear interpolation
 * gives each RGB channel as a weighted mean of the corners' values, with
 * weights in [0, 1] summing to 1 for RYB in its box, and every corner is in
 * [0, 1].
 *
 * Inverse: the paper gives none. RGB to RYB returns the solution of the
 * trilinear system nearest the RYB cube (the smallest largest distance
 * outside [0, 1] on any axis). Inside the RYB gamut (32.0% of the 8-bit
 * sRGB cube) that solution is the only one in the cube, and a Newton
 * iteration from an inverse-distance guess finds it; otherwise the system
 * is solved exactly: elimination to a polynomial of degree 6 in blue, its
 * real roots, and the nearest solution polished by Newton. Every color of the 8-bit sRGB cube has a real solution
 * (verified over all 16777216 colors, each returning to its RGB value);
 * outside the gamut it lies outside the RYB cube (red -284.7 to 377.2,
 * yellow -360.6 to 380.4, blue 0 to 506.7 on [0, 255]), and the conversion
 * engine maps it into range. The choice is not continuous there: 25494 pairs
 * of adjacent 8-bit colors differ by more than 0.05 of the range, the
 * largest jump 407 on [0, 255], between sRGB (0, 0, 255) and (0, 1, 255).
 * The Newton iteration alone, used before, was not continuous there either.
 *
 * Domain of the inverse: an RGB value outside [0, 255] can have no real
 * solution (for example (300, -255, -150)); converting it to RYB gives NaN
 * in every channel.
 */
public final class Ryb extends AbstractColorSpace {
    public static final Ryb INSTANCE = new Ryb();

    // Raw value of a full RYB channel
    private static final double MAX = 255.0;

    // Full 8-corner lookup: CORNERS[r][y][b] = {R, G, B}
    // Values from Gossett and Chen (2004), based on Itten's color model.
    private static final double[][][][] CORNERS = {
        { // r=0
            {{1.0, 1.0, 1.0}, {0.163, 0.373, 0.6}}, // y=0: white, blue
            {{1.0, 1.0, 0.0}, {0.0, 0.66, 0.2}} // y=1: yellow, green
        },
        { // r=1
            {{1.0, 0.0, 0.0}, {0.5, 0.0, 0.5}}, // y=0: red, violet
            {{1.0, 0.5, 0.0}, {0.2, 0.094, 0.0}} // y=1: orange, black
        }
    };

    // Polynomials of the elimination (see cramerPolynomials and eliminantPolynomials)
    private static final double[][] CRAMER = cramerPolynomials();
    private static final double[][] ELIMINANT = eliminantPolynomials();

    // Fast path: Newton from the inverse-distance guess
    private static final int NEWTON_ITERATIONS = 20;
    private static final double NEWTON_TOLERANCE = 1e-15;
    private static final double NEWTON_JACOBIAN_EPS = 1e-6;

    // A fast-path result inside the cube by at most this much (unit scale) is the inside solution
    private static final double INSIDE_TOLERANCE = 1e-12;

    // How much nearer the cube the fast path's solution must be to replace the exact path's (unit scale)
    private static final double MISSED_ROOT_MARGIN = 1e-9;

    // Newton steps after elimination, and the residual a solution must reach
    private static final int POLISH_ITERATIONS = 8;
    private static final int BRACKET_ITERATIONS = 200;
    private static final double BRACKET_TOLERANCE = 1e-15;
    private static final double ROOT_TOLERANCE = 1e-12;

    private Ryb() {
        super("RYB", Bt709.INSTANCE.gamma(), ChannelLayout.of(
            Channel.of("Red", 0.0, MAX).withBound().withRounding(),
            Channel.of("Yellow", 0.0, MAX).withBound().withRounding(),
            Channel.of("Blue", 0.0, MAX).withBound().withRounding()).withBoxWithinParentBounds());
    }

    // ===== MATH =====

    /**
     * Trilinear interpolation of the RYB cube corners to produce RGB.
     *
     * @param r red in [0, 1]
     * @param y yellow in [0, 1]
     * @param b blue in [0, 1]
     * @return RGB values in [0, 1]
     */
    private static double[] rybToRgb(double r, double y, double b) {
        return new double[] {channel(0, r, y, b), channel(1, r, y, b), channel(2, r, y, b)};
    }

    /**
     * One RGB channel of the trilinear interpolation of the RYB cube
     * corners.
     *
     * @param ch RGB channel index
     * @param r red in [0, 1]
     * @param y yellow in [0, 1]
     * @param b blue in [0, 1]
     * @return channel value
     */
    private static double channel(int ch, double r, double y, double b) {
        double c000 = CORNERS[0][0][0][ch];
        double c001 = CORNERS[0][0][1][ch];
        double c010 = CORNERS[0][1][0][ch];
        double c011 = CORNERS[0][1][1][ch];
        double c100 = CORNERS[1][0][0][ch];
        double c101 = CORNERS[1][0][1][ch];
        double c110 = CORNERS[1][1][0][ch];
        double c111 = CORNERS[1][1][1][ch];

        double c00 = c000 * (1 - r) + c100 * r;
        double c01 = c001 * (1 - r) + c101 * r;
        double c10 = c010 * (1 - r) + c110 * r;
        double c11 = c011 * (1 - r) + c111 * r;

        double c0 = c00 * (1 - y) + c10 * y;
        double c1 = c01 * (1 - y) + c11 * y;

        return c0 * (1 - b) + c1 * b;
    }

    /**
     * Jacobian of the trilinear map at a point: entry 3 ch + axis is the
     * derivative of RGB channel ch with respect to RYB axis (red, yellow,
     * blue).
     *
     * @param r red in unit scale
     * @param y yellow in unit scale
     * @param b blue in unit scale
     * @return the 9 partial derivatives
     */
    private static double[] jacobian(double r, double y, double b) {
        double[] out = new double[9];

        for (int i = 0; i < 2; i++) {
            double wr = i == 1 ? r : 1.0 - r;
            double sr = i == 1 ? 1.0 : -1.0;
            for (int j = 0; j < 2; j++) {
                double wy = j == 1 ? y : 1.0 - y;
                double sy = j == 1 ? 1.0 : -1.0;
                for (int k = 0; k < 2; k++) {
                    double wb = k == 1 ? b : 1.0 - b;
                    double sb = k == 1 ? 1.0 : -1.0;
                    double dr = sr * wy * wb;
                    double dy = wr * sy * wb;
                    double db = wr * wy * sb;
                    for (int ch = 0; ch < 3; ch++) {
                        double corner = CORNERS[i][j][k][ch];
                        out[3 * ch] += corner * dr;
                        out[3 * ch + 1] += corner * dy;
                        out[3 * ch + 2] += corner * db;
                    }
                }
            }
        }

        return out;
    }

    /**
     * Coefficients, in b, of the system that is linear in (r, y, ry) when b
     * is fixed: channel ch is p + q r + s y + u ry, each coefficient linear
     * in b. Returns {p, q, s, u}, each as {constant, slope}.
     *
     * @param ch RGB channel index
     * @return the four linear polynomials
     */
    private static double[][] bilinearCoefficients(int ch) {
        double[][] corner = new double[4][];
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                double at0 = CORNERS[i][j][0][ch];
                double at1 = CORNERS[i][j][1][ch];
                corner[2 * i + j] = new double[] {at0, at1 - at0};
            }
        }

        double[] p = corner[0];
        double[] q = add(corner[2], scale(corner[0], -1.0));
        double[] s = add(corner[1], scale(corner[0], -1.0));
        double[] u = add(add(corner[3], scale(corner[2], -1.0)), add(scale(corner[1], -1.0), corner[0]));

        return new double[][] {p, q, s, u};
    }

    /**
     * Determinant of a 3x3 matrix of polynomials in b.
     *
     * @param m m[row][column], polynomials from the constant term up
     * @return the determinant
     */
    private static double[] det3(double[][][] m) {
        double[] t1 = multiply(m[0][0], add(multiply(m[1][1], m[2][2]), scale(multiply(m[1][2], m[2][1]), -1.0)));
        double[] t2 = multiply(m[0][1], add(multiply(m[1][0], m[2][2]), scale(multiply(m[1][2], m[2][0]), -1.0)));
        double[] t3 = multiply(m[0][2], add(multiply(m[1][0], m[2][1]), scale(multiply(m[1][1], m[2][0]), -1.0)));

        return add(add(t1, scale(t2, -1.0)), t3);
    }

    /**
     * The polynomials Cramer's rule needs, fixed by the corners. Index 0 is
     * D, the determinant of the system matrix. For column k of (r, y, ry),
     * the numerator is D_k = BASE + sum over c of t_c COF_c: index 1 + 4k
     * holds BASE (the matrix with column k replaced by -p) and 2 + 4k + c
     * holds COF_c (column k replaced by the unit vector of channel c).
     *
     * @return the polynomials in b
     */
    private static double[][] cramerPolynomials() {
        double[][][] coefficients = new double[3][][];
        for (int ch = 0; ch < 3; ch++) {
            coefficients[ch] = bilinearCoefficients(ch);
        }

        double[][] out = new double[13][];
        double[][][] system = new double[3][3][];
        for (int ch = 0; ch < 3; ch++) {
            for (int col = 0; col < 3; col++) {
                system[ch][col] = coefficients[ch][col + 1];
            }
        }
        out[0] = det3(system);

        for (int k = 0; k < 3; k++) {
            double[][][] base = new double[3][3][];
            for (int ch = 0; ch < 3; ch++) {
                for (int col = 0; col < 3; col++) {
                    base[ch][col] = col == k ? scale(coefficients[ch][0], -1.0) : system[ch][col];
                }
            }
            out[1 + 4 * k] = det3(base);

            for (int c = 0; c < 3; c++) {
                double[][][] cofactor = new double[3][3][];
                for (int ch = 0; ch < 3; ch++) {
                    for (int col = 0; col < 3; col++) {
                        cofactor[ch][col] = col == k ? new double[] {ch == c ? 1.0 : 0.0} : system[ch][col];
                    }
                }
                out[2 + 4 * k + c] = det3(cofactor);
            }
        }

        return out;
    }

    /**
     * G(b) = D D_w - D_r D_y as a quadratic in the target (t_0, t_1, t_2):
     * index 0 is the constant part, 1 + c the coefficient of t_c, and
     * 4 + 3c + d (c <= d) the coefficient of t_c t_d, each a polynomial of
     * degree at most 6 padded to 7 coefficients.
     *
     * @return the polynomials in b
     */
    private static double[][] eliminantPolynomials() {
        double[] d = CRAMER[0];
        double[] baseR = CRAMER[1];
        double[] baseY = CRAMER[5];
        double[] baseW = CRAMER[9];
        double[][] out = new double[13][];

        out[0] = add(multiply(d, baseW), scale(multiply(baseR, baseY), -1.0));
        for (int c = 0; c < 3; c++) {
            double[] cofR = CRAMER[2 + c];
            double[] cofY = CRAMER[6 + c];
            double[] cofW = CRAMER[10 + c];
            out[1 + c] = add(multiply(d, cofW), scale(add(multiply(baseR, cofY), multiply(cofR, baseY)), -1.0));
            for (int e = c; e < 3; e++) {
                double[] pair = multiply(cofR, CRAMER[6 + e]);
                if (e != c) {
                    pair = add(pair, multiply(CRAMER[2 + e], cofY));
                }
                out[4 + 3 * c + e] = scale(pair, -1.0);
            }
        }

        for (int i = 0; i < out.length; i++) {
            if (out[i] != null) {
                double[] padded = new double[7];
                System.arraycopy(out[i], 0, padded, 0, Math.min(7, out[i].length));
                out[i] = padded;
            }
        }

        return out;
    }

    private static double[] add(double[] a, double[] b) {
        double[] out = new double[Math.max(a.length, b.length)];
        for (int i = 0; i < a.length; i++) {
            out[i] += a[i];
        }
        for (int i = 0; i < b.length; i++) {
            out[i] += b[i];
        }
        return out;
    }

    private static double[] scale(double[] a, double factor) {
        double[] out = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            out[i] = a[i] * factor;
        }
        return out;
    }

    private static double[] multiply(double[] a, double[] b) {
        double[] out = new double[a.length + b.length - 1];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b.length; j++) {
                out[i + j] += a[i] * b[j];
            }
        }
        return out;
    }

    private static double evaluate(double[] p, double x) {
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
    private static double[] realRoots(double[] p) {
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

    /**
     * Newton steps on the full trilinear system from a root found by
     * elimination, until the correction no longer shrinks the residual.
     *
     * @param target RGB in unit scale
     * @param start {r, y, b}
     * @return the polished root
     */
    private static double[] polish(double[] target, double[] start) {
        double r = start[0];
        double y = start[1];
        double b = start[2];
        double residual = residual(target, r, y, b);

        for (int iter = 0; iter < POLISH_ITERATIONS && residual > 0.0; iter++) {
            double er = target[0] - channel(0, r, y, b);
            double eg = target[1] - channel(1, r, y, b);
            double eb = target[2] - channel(2, r, y, b);
            double[] jac = jacobian(r, y, b);
            double j00 = jac[0];
            double j01 = jac[1];
            double j02 = jac[2];
            double j10 = jac[3];
            double j11 = jac[4];
            double j12 = jac[5];
            double j20 = jac[6];
            double j21 = jac[7];
            double j22 = jac[8];
            double det = j00 * (j11 * j22 - j12 * j21) - j01 * (j10 * j22 - j12 * j20) + j02 * (j10 * j21 - j11 * j20);

            if (det == 0.0) {
                break;
            }

            double inv = 1.0 / det;
            double nr = r + inv * ((j11 * j22 - j12 * j21) * er + (j02 * j21 - j01 * j22) * eg + (j01 * j12 - j02 * j11) * eb);
            double ny = y + inv * ((j12 * j20 - j10 * j22) * er + (j00 * j22 - j02 * j20) * eg + (j02 * j10 - j00 * j12) * eb);
            double nb = b + inv * ((j10 * j21 - j11 * j20) * er + (j01 * j20 - j00 * j21) * eg + (j00 * j11 - j01 * j10) * eb);
            double next = residual(target, nr, ny, nb);

            if (!(next < residual)) {
                break;
            }

            r = nr;
            y = ny;
            b = nb;
            residual = next;
        }

        return new double[] {r, y, b};
    }

    private static double residual(double[] target, double r, double y, double b) {
        double er = Math.abs(target[0] - channel(0, r, y, b));
        double eg = Math.abs(target[1] - channel(1, r, y, b));
        double eb = Math.abs(target[2] - channel(2, r, y, b));
        return Math.max(er, Math.max(eg, eb));
    }

    /**
     * Inverse distance from an RGB point to the RGB value of one RYB cube
     * corner: the weight of that corner in the initial guess.
     *
     * @param corner RGB value of the corner
     * @param r red in [0, 1]
     * @param g green in [0, 1]
     * @param b blue in [0, 1]
     * @return 1 / distance, or 1e12 when the point is on the corner
     */
    private static double inverseDistance(double[] corner, double r, double g, double b) {
        double dr = corner[0] - r;
        double dg = corner[1] - g;
        double db = corner[2] - b;
        double dist = Math.sqrt(dr * dr + dg * dg + db * db);

        return (dist < 1e-12) ? 1e12 : 1.0 / dist;
    }

    /**
     * Fast path of the inverse: Newton-Raphson from an inverse-distance
     * guess (the guess limited to [0, 1], every iterate to [-1, 2]). Its
     * result is used only when it solves the system inside the RYB cube,
     * where the solution is unique: the limits then do not change it.
     *
     * @param r red in [0, 1]
     * @param g green in [0, 1]
     * @param b blue in [0, 1]
     * @return {r, y, b} in unit scale, the last iterate
     */
    private static double[] newtonFromGuess(double r, double g, double b) {
        // Barycentric initial guess: every corner weighted by its inverse distance
        double w000 = inverseDistance(CORNERS[0][0][0], r, g, b);
        double w001 = inverseDistance(CORNERS[0][0][1], r, g, b);
        double w010 = inverseDistance(CORNERS[0][1][0], r, g, b);
        double w011 = inverseDistance(CORNERS[0][1][1], r, g, b);
        double w100 = inverseDistance(CORNERS[1][0][0], r, g, b);
        double w101 = inverseDistance(CORNERS[1][0][1], r, g, b);
        double w110 = inverseDistance(CORNERS[1][1][0], r, g, b);
        double w111 = inverseDistance(CORNERS[1][1][1], r, g, b);
        double sum = w000 + w001 + w010 + w011 + w100 + w101 + w110 + w111;

        // Coordinate of each axis: the weights of the corners where it is 1
        double guessR = w100 / sum + w101 / sum + w110 / sum + w111 / sum;
        double guessY = w010 / sum + w011 / sum + w110 / sum + w111 / sum;
        double guessB = w001 / sum + w011 / sum + w101 / sum + w111 / sum;

        double ry = ColorMath.clamp(guessR, 0.0, 1.0);
        double yy = ColorMath.clamp(guessY, 0.0, 1.0);
        double by = ColorMath.clamp(guessB, 0.0, 1.0);

        for (int iter = 0; iter < NEWTON_ITERATIONS; iter++) {
            double red = channel(0, ry, yy, by);
            double green = channel(1, ry, yy, by);
            double blue = channel(2, ry, yy, by);
            double er = r - red;
            double eg = g - green;
            double eb = b - blue;

            if (Math.abs(er) < NEWTON_TOLERANCE && Math.abs(eg) < NEWTON_TOLERANCE && Math.abs(eb) < NEWTON_TOLERANCE) {
                break;
            }

            // Numerical Jacobian
            double j00 = (channel(0, ry + NEWTON_JACOBIAN_EPS, yy, by) - red) / NEWTON_JACOBIAN_EPS;
            double j01 = (channel(0, ry, yy + NEWTON_JACOBIAN_EPS, by) - red) / NEWTON_JACOBIAN_EPS;
            double j02 = (channel(0, ry, yy, by + NEWTON_JACOBIAN_EPS) - red) / NEWTON_JACOBIAN_EPS;
            double j10 = (channel(1, ry + NEWTON_JACOBIAN_EPS, yy, by) - green) / NEWTON_JACOBIAN_EPS;
            double j11 = (channel(1, ry, yy + NEWTON_JACOBIAN_EPS, by) - green) / NEWTON_JACOBIAN_EPS;
            double j12 = (channel(1, ry, yy, by + NEWTON_JACOBIAN_EPS) - green) / NEWTON_JACOBIAN_EPS;
            double j20 = (channel(2, ry + NEWTON_JACOBIAN_EPS, yy, by) - blue) / NEWTON_JACOBIAN_EPS;
            double j21 = (channel(2, ry, yy + NEWTON_JACOBIAN_EPS, by) - blue) / NEWTON_JACOBIAN_EPS;
            double j22 = (channel(2, ry, yy, by + NEWTON_JACOBIAN_EPS) - blue) / NEWTON_JACOBIAN_EPS;

            double det = j00 * (j11 * j22 - j12 * j21)
                - j01 * (j10 * j22 - j12 * j20)
                + j02 * (j10 * j21 - j11 * j20);

            if (Math.abs(det) < 1e-15) {
                break;
            }

            double inv = 1.0 / det;
            ry += inv * ((j11 * j22 - j12 * j21) * er + (j02 * j21 - j01 * j22) * eg + (j01 * j12 - j02 * j11) * eb);
            yy += inv * ((j12 * j20 - j10 * j22) * er + (j00 * j22 - j02 * j20) * eg + (j02 * j10 - j00 * j12) * eb);
            by += inv * ((j10 * j21 - j11 * j20) * er + (j01 * j20 - j00 * j21) * eg + (j00 * j11 - j01 * j10) * eb);

            ry = ColorMath.clamp(ry, -1.0, 2.0);
            yy = ColorMath.clamp(yy, -1.0, 2.0);
            by = ColorMath.clamp(by, -1.0, 2.0);
        }

        return new double[] {ry, yy, by};
    }

    /**
     * Largest distance of a point outside [0, 1] on any axis: 0 inside the
     * RYB cube.
     *
     * @param ryb {r, y, b} in unit scale
     * @return the distance
     */
    private static double distanceOutside(double[] ryb) {
        double d = 0.0;
        for (double v : ryb) {
            d = Math.max(d, Math.max(-v, v - 1.0));
        }
        return d;
    }

    /**
     * Inverse mapping from RGB to RYB: the real solution of the trilinear
     * system nearest the RYB cube.
     *
     * For fixed b each channel is linear in (r, y, ry); Cramer's rule gives
     * r = D_r / D, y = D_y / D and ry = D_w / D, cubics in b, and ry = r y
     * becomes G(b) = D D_w - D_r D_y = 0, of degree 6. Every real root b
     * with D(b) != 0 gives one solution. D(0) = 0 for every color (red is 1
     * on the whole b = 0 face): solutions on that face exist only when
     * R = 1, G(b) then has the factor b^2 (removed before the roots are
     * found), and they come from G = 1 - r + r y / 2 and
     * B = (1 - r)(1 - y): with u = 1 - r, u^2 + (1 + B - 2 G) u - B = 0 and
     * y = 1 - B / u (y = 2 G when u = 0). Each solution is polished by
     * Newton on the full system, in order of their largest distance outside
     * [0, 1] (the first found on a tie: the face roots, then in order of
     * b); the first that solves the system is taken. Near the b = 0 face
     * D(b) is close to 0, and r and y from Cramer's rule can be too far off
     * for the polish to converge (R just above 1, B near 0), so that root is
     * missing: the fast path's solution, when it solves the system and is
     * nearer the cube by more than 1e-9, is returned instead.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return RYB raw values, in [0, 255] for a color inside the RYB gamut;
     *         NaN in every channel if the system has no real solution
     */
    private static double[] rgbToRyb(double red, double green, double blue) {
        double[] target = {red, green, blue};

        // Fast path: inside the cube the solution is unique, so a Newton result there is the answer
        double[] fast = newtonFromGuess(red, green, blue);
        if (distanceOutside(fast) <= INSIDE_TOLERANCE && residual(target, fast[0], fast[1], fast[2]) <= ROOT_TOLERANCE) {
            return new double[] {fast[0] * MAX, fast[1] * MAX, fast[2] * MAX};
        }

        double[][] numerators = new double[2][4];
        for (int k = 0; k < 2; k++) {
            double[] base = CRAMER[1 + 4 * k];
            for (int i = 0; i < base.length; i++) {
                numerators[k][i] = base[i];
            }
            for (int c = 0; c < 3; c++) {
                double[] cofactor = CRAMER[2 + 4 * k + c];
                for (int i = 0; i < cofactor.length; i++) {
                    numerators[k][i] += target[c] * cofactor[i];
                }
            }
        }
        double[] d = CRAMER[0];
        double[] g = new double[7];
        for (int i = 0; i < 7; i++) {
            double value = ELIMINANT[0][i];
            for (int c = 0; c < 3; c++) {
                value += target[c] * ELIMINANT[1 + c][i];
                for (int e = c; e < 3; e++) {
                    value += target[c] * target[e] * ELIMINANT[4 + 3 * c + e][i];
                }
            }
            g[i] = value;
        }

        boolean onFace = red == 1.0;
        double[] reduced = g;
        if (onFace) {
            reduced = new double[g.length - 2];
            System.arraycopy(g, 2, reduced, 0, reduced.length);
        }

        // Unpolished solutions: the roots on the face first, then in order of b
        double[][] candidates = new double[reduced.length + 1][];
        int count = 0;

        if (onFace) {
            double half = 0.5 * (1.0 + blue - 2.0 * green);
            double disc = half * half + blue;
            if (disc >= 0.0) {
                double root = Math.sqrt(disc);
                for (double u : new double[] {-half + root, -half - root}) {
                    double y = u != 0.0 ? 1.0 - blue / u : 2.0 * green;
                    candidates[count++] = new double[] {1.0 - u, y, 0.0};
                }
            }
        }

        for (double b : realRoots(reduced)) {
            double db = evaluate(d, b);
            double r = evaluate(numerators[0], b) / db;
            double y = evaluate(numerators[1], b) / db;

            if (Double.isFinite(r) && Double.isFinite(y)) {
                candidates[count++] = new double[] {r, y, b};
            }
        }

        // Nearest the cube first; polish in that order until one solves the system
        double[] best = null;
        boolean[] used = new boolean[count];
        for (int round = 0; round < count && best == null; round++) {
            int pick = -1;
            for (int i = 0; i < count; i++) {
                if (!used[i] && (pick < 0 || distanceOutside(candidates[i]) < distanceOutside(candidates[pick]))) {
                    pick = i;
                }
            }
            used[pick] = true;
            double[] polished = polish(target, candidates[pick]);
            if (residual(target, polished[0], polished[1], polished[2]) <= ROOT_TOLERANCE) {
                best = polished;
            }
        }

        // Near the b = 0 face D(b) is close to 0, and r, y from Cramer's rule can
        // be too far off for the polish to converge: the root is then missing,
        // and the fast path's solution, when it has one, is nearer
        if (residual(target, fast[0], fast[1], fast[2]) <= ROOT_TOLERANCE
            && (best == null || distanceOutside(fast) < distanceOutside(best) - MISSED_ROOT_MARGIN)) {
            best = fast;
        }

        if (best == null) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        return new double[] {best[0] * MAX, best[1] * MAX, best[2] * MAX};
    }

    // ===== GAMUT =====

    /**
     * Whether an RGB value converts inside the RYB cube, answered by the
     * Newton fast path alone: true when it finds a solution of the system
     * (residual within 1e-12) whose raw values are within the bounds with
     * the given tolerances. Inside the cube the solution is unique, so this
     * agrees with converting and checking. A value whose solution lies
     * outside the cube, or whose Newton iteration finds none, is outside
     * without running the exact solver.
     *
     * @param parentRaw RGB values in the parent's native units
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if the RGB value converts within the widened bounds
     */
    @Override
    public boolean isWithinBoundsFromParent(double[] parentRaw, double absoluteTolerance, double rangeTolerance) {
        double[] rgb = parentToUnit(parentRaw);
        double[] fast = newtonFromGuess(rgb[0], rgb[1], rgb[2]);

        if (!(residual(rgb, fast[0], fast[1], fast[2]) <= ROOT_TOLERANCE)) {
            return false;
        }

        return isWithinBounds(new double[] {fast[0] * MAX, fast[1] * MAX, fast[2] * MAX}, absoluteTolerance, rangeTolerance);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        return unitToParent(rybToRgb(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX));
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double[] rgb = parentToUnit(parentRaw);

        return rgbToRyb(rgb[0], rgb[1], rgb[2]);
    }
}
