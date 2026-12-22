package colorimetry.spaces.hue;

import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Oklab;

/**
 * Ottosson's geometry of the sRGB gamut in Oklab, shared by OkHSL and OkHSV:
 * the lightness toe, the cusp of the gamut for a hue, its S and T slopes,
 * and the intersection of a line with the gamut boundary.
 *
 * Source: Bjorn Ottosson, "Okhsv and Okhsl - Two new color spaces for
 *         color picking", 2021. Reference C++ implementation: ok_color.h
 *         (MIT license).
 */
final class OkGamutGeometry {
    // Matrices taken from Oklab, so the sRGB gamut boundary used here is the
    // one the conversion pipeline produces
    private static final double[][] LAB_TO_LMS = Oklab.labToLmsMatrix();
    private static final double[][] LMS_TO_SRGB = Oklab.lmsToLinearSrgbMatrix();

    private OkGamutGeometry() {
    }

    /**
     * Ottosson's toe: maps Oklab lightness L to the lightness l of OkHSL and
     * OkHSV, closer to CIE L* near black.
     *
     * @param x Oklab lightness
     * @return toe-mapped lightness
     */
    static double toe(double x) {
        double k1 = 0.206;
        double k2 = 0.03;
        double k3 = (1.0 + k1) / (1.0 + k2);

        return 0.5 * (k3 * x - k1 + Math.sqrt((k3 * x - k1) * (k3 * x - k1) + 4.0 * k2 * k3 * x));
    }

    /**
     * Inverse of {@link #toe}.
     *
     * @param x toe-mapped lightness
     * @return Oklab lightness
     */
    static double toeInv(double x) {
        double k1 = 0.206;
        double k2 = 0.03;
        double k3 = (1.0 + k1) / (1.0 + k2);

        return (x * x + k1 * x) / (k3 * (x + k2));
    }

    /**
     * Largest saturation S = C / L inside the sRGB gamut for a hue
     * direction: a polynomial guess refined by one step of Halley's method.
     *
     * @param a normalized hue direction a
     * @param b normalized hue direction b
     * @return maximum saturation
     */
    private static double computeMaxSaturation(double a, double b) {
        double k0, k1, k2, k3, k4;
        double[] w;

        // Polynomial initial guess per channel that clips first (Ottosson 2021)
        if (-1.88170328 * a - 0.80936493 * b > 1) {
            k0 = 1.19086277;
            k1 = 1.76576728;
            k2 = 0.59662641;
            k3 = 0.75515197;
            k4 = 0.56771245;
            w = LMS_TO_SRGB[0];
        } else if (1.81444104 * a - 1.19445276 * b > 1) {
            k0 = 0.73956515;
            k1 = -0.45954404;
            k2 = 0.08285427;
            k3 = 0.12541070;
            k4 = 0.14503204;
            w = LMS_TO_SRGB[1];
        } else {
            k0 = 1.35733652;
            k1 = -0.00915799;
            k2 = -1.15130210;
            k3 = -0.50559606;
            k4 = 0.00692167;
            w = LMS_TO_SRGB[2];
        }

        double S = k0 + k1 * a + k2 * b + k3 * a * a + k4 * a * b;

        double kl = chromaWeight(0, a, b);
        double km = chromaWeight(1, a, b);
        double ks = chromaWeight(2, a, b);

        double l_ = 1.0 + S * kl;
        double m_ = 1.0 + S * km;
        double s_ = 1.0 + S * ks;

        double l = l_ * l_ * l_;
        double m = m_ * m_ * m_;
        double s = s_ * s_ * s_;

        double ldS = 3.0 * kl * l_ * l_;
        double mdS = 3.0 * km * m_ * m_;
        double sdS = 3.0 * ks * s_ * s_;

        double ldS2 = 6.0 * kl * kl * l_;
        double mdS2 = 6.0 * km * km * m_;
        double sdS2 = 6.0 * ks * ks * s_;

        double f = ColorMath.dot(w, l, m, s);
        double f1 = ColorMath.dot(w, ldS, mdS, sdS);
        double f2 = ColorMath.dot(w, ldS2, mdS2, sdS2);

        S = S - f * f1 / (f1 * f1 - 0.5 * f * f2);

        return S;
    }

    /**
     * Chroma part of one row of the Lab to LMS matrix: the change of that
     * cube-rooted cone response per unit of chroma along (a, b).
     *
     * @param row LMS row (0 = L, 1 = M, 2 = S)
     * @param a normalized hue direction a
     * @param b normalized hue direction b
     * @return row[1] * a + row[2] * b
     */
    private static double chromaWeight(int row, double a, double b) {
        return LAB_TO_LMS[row][1] * a + LAB_TO_LMS[row][2] * b;
    }

    /**
     * Converts Oklab to linear sRGB with the matrices of Oklab.
     *
     * @param L Oklab lightness
     * @param a Oklab a
     * @param b Oklab b
     * @return linear sRGB, 1 at the gamut boundary
     */
    static double[] oklabToLinearSrgb(double L, double a, double b) {
        double l_ = ColorMath.dot(LAB_TO_LMS[0], L, a, b);
        double m_ = ColorMath.dot(LAB_TO_LMS[1], L, a, b);
        double s_ = ColorMath.dot(LAB_TO_LMS[2], L, a, b);

        double l = l_ * l_ * l_;
        double m = m_ * m_ * m_;
        double s = s_ * s_ * s_;

        return new double[] {
            ColorMath.dot(LMS_TO_SRGB[0], l, m, s),
            ColorMath.dot(LMS_TO_SRGB[1], l, m, s),
            ColorMath.dot(LMS_TO_SRGB[2], l, m, s)
        };
    }

    /** Returns {L_cusp, C_cusp} for the given hue direction. */
    static double[] findCusp(double a, double b) {
        double sCusp = computeMaxSaturation(a, b);
        double[] rgb = oklabToLinearSrgb(1.0, sCusp * a, sCusp * b);
        double lCusp = Math.cbrt(1.0 / Math.max(Math.max(rgb[0], rgb[1]), rgb[2]));
        double cCusp = lCusp * sCusp;

        return new double[] {lCusp, cCusp};
    }

    /** Returns {S, T} from cusp {L, C}. */
    static double[] toST(double[] cusp) {
        double L = cusp[0];
        double C = cusp[1];

        return new double[] {C / L, C / (1.0 - L)};
    }

    /**
     * Finds the intersection of the line L = L0*(1-t) + t*L1, C = t*C1
     * with the sRGB gamut boundary for the given hue direction.
     */
    static double findGamutIntersection(double a, double b, double L1, double C1, double L0, double[] cusp) {
        double lCusp = cusp[0];
        double cCusp = cusp[1];

        double t;

        if (((L1 - L0) * cCusp - (lCusp - L0) * C1) <= 0.0) {
            // Lower half
            t = cCusp * L0 / (C1 * lCusp + cCusp * (L0 - L1));
        } else {
            // Upper half: first intersect with triangle
            t = cCusp * (L0 - 1.0) / (C1 * (lCusp - 1.0) + cCusp * (L0 - L1));

            // One step of Halley's method
            double dL = L1 - L0;
            double dC = C1;

            double kl = chromaWeight(0, a, b);
            double km = chromaWeight(1, a, b);
            double ks = chromaWeight(2, a, b);

            double ldt = dL + dC * kl;
            double mdt = dL + dC * km;
            double sdt = dL + dC * ks;

            double L = L0 * (1.0 - t) + t * L1;
            double C = t * C1;

            double l_ = L + C * kl;
            double m_ = L + C * km;
            double s_ = L + C * ks;

            double l = l_ * l_ * l_;
            double m = m_ * m_ * m_;
            double s = s_ * s_ * s_;

            double ldt_ = 3.0 * ldt * l_ * l_;
            double mdt_ = 3.0 * mdt * m_ * m_;
            double sdt_ = 3.0 * sdt * s_ * s_;

            double ldt2 = 6.0 * ldt * ldt * l_;
            double mdt2 = 6.0 * mdt * mdt * m_;
            double sdt2 = 6.0 * sdt * sdt * s_;

            double r = ColorMath.dot(LMS_TO_SRGB[0], l, m, s) - 1.0;
            double r1 = ColorMath.dot(LMS_TO_SRGB[0], ldt_, mdt_, sdt_);
            double r2 = ColorMath.dot(LMS_TO_SRGB[0], ldt2, mdt2, sdt2);

            double ur = r1 / (r1 * r1 - 0.5 * r * r2);
            double tr = -r * ur;

            double g = ColorMath.dot(LMS_TO_SRGB[1], l, m, s) - 1.0;
            double g1 = ColorMath.dot(LMS_TO_SRGB[1], ldt_, mdt_, sdt_);
            double g2 = ColorMath.dot(LMS_TO_SRGB[1], ldt2, mdt2, sdt2);

            double ug = g1 / (g1 * g1 - 0.5 * g * g2);
            double tg = -g * ug;

            double bb = ColorMath.dot(LMS_TO_SRGB[2], l, m, s) - 1.0;
            double b1 = ColorMath.dot(LMS_TO_SRGB[2], ldt_, mdt_, sdt_);
            double b2 = ColorMath.dot(LMS_TO_SRGB[2], ldt2, mdt2, sdt2);

            double ub = b1 / (b1 * b1 - 0.5 * bb * b2);
            double tb = -bb * ub;

            tr = ur >= 0.0 ? tr : Double.MAX_VALUE;
            tg = ug >= 0.0 ? tg : Double.MAX_VALUE;
            tb = ub >= 0.0 ? tb : Double.MAX_VALUE;

            t += Math.min(tr, Math.min(tg, tb));
        }

        return t;
    }
}
