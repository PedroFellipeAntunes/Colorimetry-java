package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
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
    private static final double MAX = 1.0, MIN = 0.0;

    // DaVinci Wide Gamut primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.8000, 0.3130}, {0.1682, 0.9877}, {0.0790, -0.1155}};
    private static final double[][] TO_XYZ = RgbPrimaryMatrix.rgbToXyz(PRIMARIES, XyzD65.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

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
        return ColorMath.multiply(TO_XYZ, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(FROM_XYZ, parentRaw);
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
        return TO_XYZ[1].clone();
    }
}