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

    /** Returns {C_0, C_mid, C_max} for the given Oklab L and hue direction. */
    private static double[] getCs(double L, double a, double b) {
        double[] cusp = OkGamutGeometry.findCusp(a, b);

        double cMax = OkGamutGeometry.findGamutIntersection(a, b, L, 1.0, L, cusp);
        double[] stMax = OkGamutGeometry.toST(cusp);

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
        double L = OkGamutGeometry.toeInv(l);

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

        double C = ColorMath.chroma(a, b);
        double H = ColorMath.hueDegrees(a, b);

        // Black and white: chroma capacity vanishes, saturation is 0
        if (SaturationSingularity.isLightnessExtreme(L)) {
            return new double[] {H, 0.0, OkGamutGeometry.toe(ColorSpace.clamp(L, 0.0, 1.0))};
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

        double l = OkGamutGeometry.toe(L);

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