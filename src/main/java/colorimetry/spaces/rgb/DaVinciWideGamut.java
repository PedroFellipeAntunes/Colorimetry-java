package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * DaVinci Wide Gamut color space descriptor.
 *
 * Source: Blackmagic Design, "DaVinci Resolve 17 Wide Gamut Intermediate",
 *         August 2021 (white paper).
 *         Primaries: R(0.8000, 0.3130), G(0.1682, 0.9877), B(0.0790, -0.1155).
 *         White point: D65.
 *
 * The internal working color space of DaVinci Resolve. Designed to encompass
 * all professional camera gamuts without clipping, while avoiding the numerical
 * instability of extremely large gamuts like ACES AP0. Uses imaginary primaries
 * (green and blue fall outside the spectral locus).
 *
 * This is a natively linear, scene-referred color space. DaVinci Intermediate
 * (a log transfer function) is a separate encoding, not part of the gamut
 * definition itself.
 */
public final class DaVinciWideGamut implements RgbLike {
    public static final DaVinciWideGamut INSTANCE = new DaVinciWideGamut();

    // ===== METADATA =====

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    // Y-row of RGB->XYZ matrix: relative luminance contribution of each primary
    private static final double[] LUMA = {0.2741185109, 0.8736318959, -0.1477504068};

    private DaVinciWideGamut() {}

    @Override
    public String displayName() {
        return "DaVinci Wide Gamut";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return 1.0;
    }

    @Override
    public double componentDefault(int i) {
        return 0.0;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return linearToXyz(raw[0], raw[1], raw[2]);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return xyzToLinear(parentRaw);
    }

    // ===== MATH =====

    static double[] linearToXyz(double r, double g, double b) {
        return new double[]{
            0.7006223921 * r + 0.1487748151 * g + 0.1010587198 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
           -0.0989629129 * r - 0.1378953251 * g + 1.3259159887 * b
        };
    }

    static double[] xyzToLinear(double[] xyz) {
        return new double[]{
             1.5166720420 * xyz[0] - 0.2814780479 * xyz[1] - 0.1469636332 * xyz[2],
            -0.4649171012 * xyz[0] + 1.2514237757 * xyz[1] + 0.1748846089 * xyz[2],
             0.0648490471 * xyz[0] + 0.1091393437 * xyz[1] + 0.7614146215 * xyz[2]
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return raw.clone();
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return normalized.clone();
    }

    @Override
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}