package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Oklab;

/**
 * OkHSL color space descriptor.
 *
 * Source: Bjorn Ottosson, "Okhsv and Okhsl - Two new color spaces for
 *         color picking", 2021.
 *         https://bottosson.github.io/posts/colorpicker/
 *         Reference C++ implementation: ok_color.h (MIT license).
 *
 * Perceptual HSL based on Oklab. Saturation is normalized via a piecewise
 * spline through C_0, C_mid and C_max so the full sRGB gamut maps to S in [0,1].
 */
public final class OkHsl implements ColorSpace {
    public static final OkHsl INSTANCE = new OkHsl();

    private static final String[] NAMES = {"Hue", "Saturation", "Lightness"};
    private static final double[] MAXS = {360.0, 1.0, 1.0};

    // Matrices taken from Oklab, so the sRGB gamut boundary used here is the
    // one the conversion pipeline produces
    private static final double[][] LAB_TO_LMS = Oklab.labToLmsMatrix();
    private static final double[][] LMS_TO_SRGB = Oklab.lmsToLinearSrgbMatrix();

    private OkHsl() {}

    @Override
    public String displayName() {
        return "Ok HSL";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return MAXS[i];
    }

    @Override
    public double componentDefault(int i) {
        if (i == 1) {
            return 1.0;
        }

        if (i == 2) {
            return 0.5;
        }

        return 0.0;
    }

    // ===== SHARED MATH (package-private for OkHsv) =====

    static double toe(double x) {
        double k1 = 0.206;
        double k2 = 0.03;
        double k3 = (1.0 + k1) / (1.0 + k2);

        return 0.5 * (k3 * x - k1 + Math.sqrt((k3 * x - k1) * (k3 * x - k1) + 4.0 * k2 * k3 * x));
    }

    static double toeInv(double x) {
        double k1 = 0.206;
        double k2 = 0.03;
        double k3 = (1.0 + k1) / (1.0 + k2);

        return (x * x + k1 * x) / (k3 * (x + k2));
    }

    static double computeMaxSaturation(double a, double b) {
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

    /** Polynomial approximation of ST_mid for a given hue direction. */
    private static double[] getStMid(double a, double b) {
        double S = 0.11516993 + 1.0 / (
            7.44778970 + 4.15901240 * b
            + a * (-2.19557347 + 1.75198401 * b
                + a * (-2.13704948 - 10.02301043 * b
                    + a * (-4.24894561 + 5.38770819 * b + 4.69891013 * a
                        )))
            );

        double T = 0.11239642 + 1.0 / (
            1.61320320 - 0.68124379 * b
            + a * (0.40370612 + 0.90148123 * b
                + a * (-0.27087943 + 0.61223990 * b
                    + a * (0.00299215 - 0.45399568 * b - 0.14661872 * a
                        )))
            );

        return new double[] {S, T};
    }

    /**
     * Finds the intersection of the line L = L0*(1-t) + t*L1, C = t*C1
     * with the sRGB gamut boundary for the given hue direction.
     */
    private static double findGamutIntersection(double a, double b, double L1, double C1, double L0, double[] cusp) {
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

    /** Returns {C_0, C_mid, C_max} for the given Oklab L and hue direction. */
    private static double[] getCs(double L, double a, double b) {
        double[] cusp = findCusp(a, b);

        double cMax = findGamutIntersection(a, b, L, 1.0, L, cusp);
        double[] stMax = toST(cusp);

        // Scale factor for curved gamut shape
        double k = cMax / Math.min(L * stMax[0], (1.0 - L) * stMax[1]);

        double[] stMid = getStMid(a, b);
        double caMid = L * stMid[0];
        double cbMid = (1.0 - L) * stMid[1];
        double cMid = 0.9 * k * Math.sqrt(Math.sqrt(1.0 / (1.0 / (caMid * caMid * caMid * caMid) + 1.0 / (cbMid * cbMid * cbMid * cbMid))));

        double ca0 = L * 0.4;
        double cb0 = (1.0 - L) * 0.8;
        double c0 = Math.sqrt(1.0 / (1.0 / (ca0 * ca0) + 1.0 / (cb0 * cb0)));

        return new double[] {c0, cMid, cMax};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return Oklab.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        double H = raw[0];
        double S = raw[1];
        double l = raw[2];

        if (SaturationSingularity.isBlack(l, 0.0)) {
            return new double[] {0.0, 0.0, 0.0};
        }

        if (SaturationSingularity.isWhite(l, 1.0)) {
            return new double[] {1.0, 0.0, 0.0};
        }

        double a_ = Math.cos(Math.toRadians(H));
        double b_ = Math.sin(Math.toRadians(H));
        double L = toeInv(l);

        double[] cs = getCs(L, a_, b_);
        double c0 = cs[0];
        double cMid = cs[1];
        double cMax = cs[2];

        double mid = 0.8;
        double midInv = 1.25;

        double C;

        if (S < mid) {
            double t = midInv * S;
            double k1 = mid * c0;
            double k2 = 1.0 - k1 / cMid;
            C = t * k1 / (1.0 - k2 * t);
        } else {
            double t = (S - mid) / (1.0 - mid);
            double k0 = cMid;
            double k1 = (1.0 - mid) * cMid * cMid * midInv * midInv / c0;
            double k2 = 1.0 - k1 / (cMax - cMid);
            C = k0 + t * k1 / (1.0 - k2 * t);
        }

        return new double[] {L, C * a_, C * b_};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double C = Math.sqrt(a * a + b * b);
        double H = Math.toDegrees(Math.atan2(b, a));

        if (H < 0.0) {
            H += 360.0;
        }

        // Black and white: chroma capacity vanishes, saturation is 0
        if (SaturationSingularity.isLightnessExtreme(L)) {
            return new double[] {H, 0.0, toe(ColorSpace.clamp(L, 0.0, 1.0))};
        }

        double a_ = (C == 0.0) ? 1.0 : a / C;
        double b_ = (C == 0.0) ? 0.0 : b / C;

        double[] cs = getCs(L, a_, b_);
        double c0 = cs[0];
        double cMid = cs[1];
        double cMax = cs[2];

        double mid = 0.8;
        double midInv = 1.25;

        double S;

        if (C < cMid) {
            double k1 = mid * c0;
            double k2 = 1.0 - k1 / cMid;
            double t = C / (k1 + k2 * C);
            S = t * mid;
        } else {
            double k0 = cMid;
            double k1 = (1.0 - mid) * cMid * cMid * midInv * midInv / c0;
            double k2 = 1.0 - k1 / (cMax - cMid);
            double t = (C - k0) / (k1 + k2 * (C - k0));
            S = mid + (1.0 - mid) * t;
        }

        double l = toe(L);

        return new double[] {H, S, l};
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {
            ColorSpace.wrap(raw[0], MAXS[0]) / MAXS[0],
            ColorSpace.clamp(raw[1] / MAXS[1], 0.0, 1.0),
            ColorSpace.clamp(raw[2] / MAXS[2], 0.0, 1.0)
        };
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAXS[0],
            normalized[1] * MAXS[1],
            normalized[2] * MAXS[2]
        };
    }

    @Override
    public boolean hasPalette() {
        return true;
    }

    @Override
    public int[] paletteChannels() {
        return new int[] {0, 2};
    }

    @Override
    public boolean isCylindrical() {
        return true;
    }

    @Override
    public int hueChannel() {
        return 0;
    }

    @Override
    public int radialChannel() {
        return 1;
    }
}