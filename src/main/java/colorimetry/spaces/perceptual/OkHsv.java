package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * OkHSV color space descriptor.
 *
 * Source: Bjorn Ottosson, "Okhsv and Okhsl - Two new color spaces for
 *         color picking", 2021.
 *         https://bottosson.github.io/posts/colorpicker/
 *         Reference C++ implementation: ok_color.h (MIT license).
 *
 * Perceptual HSV based on Oklab. Produces a cone-like shape similar to
 * traditional HSV but with perceptually uniform hue and lightness.
 * Includes toe compensation and gamut curvature scaling from the original.
 * Saturation and value are relative to an approximation of the sRGB gamut
 * boundary: the 8-bit sRGB cube reaches S = 1.01198, and 89,097 of its
 * colors have S above 1, so neither is bounded. Hue is bounded to a full
 * turn.
 *
 * On the blue axis of sRGB, (0, 0, b), where Ottosson notes that the
 * derivative of saturation with hue is nearly infinite, saturation differs
 * from a double-precision port of ok_color.h by up to 0.0874, at (0, 0, 244), with hue
 * within 1.9e-3 degrees and lightness within 7.6e-9. This space follows
 * the CSS Color 4 matrices, which define Oklab in this library (see
 * {@link Oklab}); ok_color.h prints 10-digit matrices.
 *
 * Saturation is 0 on the achromatic axis: Ottosson computes it from the
 * Oklab chroma C = sqrt(a^2 + b^2), and it is 0 at C = 0.
 */
public final class OkHsv extends AbstractColorSpace {
    public static final OkHsv INSTANCE = new OkHsv();

    private OkHsv() {
        super("Okhsv", Oklab.INSTANCE, ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound(),
            Channel.of("Saturation", 0.0, 1.0).withRole(ChannelRole.SATURATION).withZeroOnAchromaticAxis(),
            Channel.of("Value", 0.0, 1.0).withRole(ChannelRole.VALUE)));
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double H = raw[0];
        double S = raw[1];
        double V = raw[2];

        if (isBlack(V, 0.0)) {
            return new double[] {0.0, 0.0, 0.0};
        }

        double a_ = Math.cos(Math.toRadians(H));
        double b_ = Math.sin(Math.toRadians(H));

        double[] cusp = OkGamutGeometry.findCusp(a_, b_);
        double[] stMax = OkGamutGeometry.toST(cusp);
        double sMax = stMax[0];
        double tMax = stMax[1];
        double s0 = 0.5;
        double k = 1.0 - s0 / sMax;

        // Triangle approximation: L and C when v=1
        double lv = 1.0 - S * s0 / (s0 + tMax - tMax * k * S);
        double cv = S * tMax * s0 / (s0 + tMax - tMax * k * S);

        double L = V * lv;
        double C = V * cv;

        // Toe compensation
        double lvt = OkGamutGeometry.toeInv(lv);
        double cvt = cv * lvt / lv;

        double lNew = OkGamutGeometry.toeInv(L);
        C = C * lNew / L;
        L = lNew;

        // Gamut curvature scaling
        double scaleL = curvatureScale(lvt, cvt, a_, b_);

        L = L * scaleL;
        C = C * scaleL;

        return new double[] {L, C * a_, C * b_};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double C = ColorMath.chroma(a, b);
        double H = ColorMath.hueDegrees(a, b);

        // Black: chroma capacity vanishes, saturation is 0 (white is not singular in OkHSV)
        if (isBlack(L, LIGHTNESS_EPSILON)) {
            return new double[] {H, 0.0, 0.0};
        }

        double a_ = (C == 0.0) ? 1.0 : a / C;
        double b_ = (C == 0.0) ? 0.0 : b / C;

        double[] cusp = OkGamutGeometry.findCusp(a_, b_);
        double[] stMax = OkGamutGeometry.toST(cusp);
        double sMax = stMax[0];
        double tMax = stMax[1];
        double s0 = 0.5;
        double k = 1.0 - s0 / sMax;

        // Find L_v, C_v
        double t = tMax / (C + L * tMax);
        double lv = t * L;
        double cv = t * C;

        double lvt = OkGamutGeometry.toeInv(lv);
        double cvt = (lv == 0.0) ? 0.0 : cv * lvt / lv;

        // Undo gamut curvature scaling
        double scaleL = curvatureScale(lvt, cvt, a_, b_);

        L = L / scaleL;

        // Undo toe
        L = OkGamutGeometry.toe(L);

        // Recover V and S
        double V = (lv == 0.0) ? 0.0 : L / lv;
        double S = (cv == 0.0) ? 0.0 : (s0 + tMax) * cv / ((tMax * s0) + tMax * k * cv);

        return new double[] {H, S, V};
    }

    /**
     * Scale that takes the triangle approximation of the gamut to its curved
     * boundary, from the toe-compensated point at value 1.
     *
     * @param lvt toe-compensated lightness at value 1
     * @param cvt toe-compensated chroma at value 1
     * @param a_ normalized hue direction a
     * @param b_ normalized hue direction b
     * @return lightness and chroma scale
     */
    private static double curvatureScale(double lvt, double cvt, double a_, double b_) {
        double[] rgbScale = OkGamutGeometry.oklabToLinearSrgb(lvt, a_ * cvt, b_ * cvt);

        return Math.cbrt(1.0 / Math.max(Math.max(rgbScale[0], rgbScale[1]), Math.max(rgbScale[2], 0.0)));
    }
}
