package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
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
 * all professional camera gamuts without clipping. Uses imaginary primaries
 * (green and blue fall outside the spectral locus).
 *
 * Natively linear, scene-referred, no standardized gamma curve.
 */
public final class DaVinciWideGamut implements ColorSpace {
    public static final DaVinciWideGamut INSTANCE = new DaVinciWideGamut();

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double[] LUMA = {0.2741185109, 0.8736318959, -0.1477504068};
    private static final double MAX = 1.0, MIN = 0.0;

    private DaVinciWideGamut() {}

    // ===== METADATA =====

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
        return MIN;
    }

    @Override
    public double componentMax(int i) {
        return MAX;
    }

    @Override
    public double componentDefault(int i) {
        return MIN;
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

    // ===== MATRIX =====

    /**
     * Converts linear [0,1] RGB to CIE XYZ D65 using the DaVinci Wide Gamut
     * primaries matrix.
     *
     * @param r red channel in [0, 1]
     * @param g green channel in [0, 1]
     * @param b blue channel in [0, 1]
     * @return CIE XYZ D65 triplet
     */
    static double[] linearToXyz(double r, double g, double b) {
        return new double[] {
            0.7006223921 * r + 0.1487748151 * g + 0.1010587198 * b,
            LUMA[0] * r + LUMA[1] * g + LUMA[2] * b,
           -0.0989629129 * r - 0.1378953251 * g + 1.3259159887 * b
        };
    }

    /**
     * Converts CIE XYZ D65 to linear [0,1] RGB using the inverse DaVinci Wide
     * Gamut matrix.
     *
     * @param xyz CIE XYZ D65 triplet
     * @return linear RGB in [0, 1] (may exceed bounds for out-of-gamut colors)
     */
    static double[] xyzToLinear(double[] xyz) {
        return new double[] {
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

    /**
     * Returns the luma coefficients for DaVinci Wide Gamut.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}