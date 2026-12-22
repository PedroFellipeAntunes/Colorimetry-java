package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Oklab;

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
 */
public final class OkHsv implements ColorSpace {
    public static final OkHsv INSTANCE = new OkHsv();

    private static final String[] NAMES = {"Hue", "Saturation", "Value"};
    private static final double[] MAXS = {360.0, 1.0, 1.0};

    private OkHsv() {}

    @Override
    public String displayName() {
        return "Ok HSV";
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
        return (i == 0) ? 0.0 : 1.0;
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
        double V = raw[2];

        if (SaturationSingularity.isBlack(V, 0.0)) {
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
    public double[] fromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double C = ColorMath.chroma(a, b);
        double H = ColorMath.hueDegrees(a, b);

        // Black: chroma capacity vanishes, saturation is 0 (white is not singular in OkHSV)
        if (SaturationSingularity.isBlack(L, SaturationSingularity.LIGHTNESS_EPSILON)) {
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