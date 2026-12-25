package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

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
 * The gamut boundary is an approximation: the 8-bit sRGB cube reaches
 * S = 1.01234, and 92,699 of its colors have S above 1, so saturation is
 * not bounded. Lightness is the toe of Oklab lightness, bounded to [0, 1]
 * as Oklab's is; hue is bounded to a full turn.
 *
 * On the blue axis of sRGB, (0, 0, b), where Ottosson notes that the
 * derivative of saturation with hue is nearly infinite, saturation differs
 * from a double-precision port of ok_color.h by up to 0.0309, at (0, 0, 164), with hue
 * within 1.9e-3 degrees and lightness within 7.6e-9. This space follows
 * the CSS Color 4 matrices, which define Oklab in this library (see
 * {@link Oklab}); ok_color.h prints 10-digit matrices.
 *
 * Saturation is 0 on the achromatic axis: Ottosson computes it from the
 * Oklab chroma C = sqrt(a^2 + b^2), and it is 0 at C = 0.
 */
public final class OkHsl extends AbstractColorSpace {
    public static final OkHsl INSTANCE = new OkHsl();

    private OkHsl() {
        super("Okhsl", Oklab.INSTANCE, ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound(),
            Channel.of("Saturation", 0.0, 1.0).withRole(ChannelRole.SATURATION).withZeroOnAchromaticAxis(),
            Channel.of("Lightness", 0.0, 1.0).withRole(ChannelRole.LIGHTNESS).withBound()));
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
    protected double[] convertToParent(double[] raw) {
        double H = raw[0];
        double S = raw[1];
        double l = raw[2];

        if (isBlack(l, 0.0)) {
            return new double[] {0.0, 0.0, 0.0};
        }

        if (isWhite(l, 1.0)) {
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
    protected double[] convertFromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double C = ColorMath.chroma(a, b);
        double H = ColorMath.hueDegrees(a, b);

        // Black and white: chroma capacity vanishes, saturation is 0
        if (isLightnessExtreme(L)) {
            return new double[] {H, 0.0, OkGamutGeometry.toe(ColorMath.clamp(L, 0.0, 1.0))};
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
}
