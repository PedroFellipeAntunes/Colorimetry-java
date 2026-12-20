package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD60;

/**
 * ACEScg (AP1) linear RGB color space descriptor.
 *
 * Source: SMPTE S-2014-004, "ACEScg - A Working Space for CGI Render
 *         and Compositing".
 *         Primaries: R(0.713, 0.293), G(0.165, 0.830), B(0.128, 0.044).
 *         White point: D60.
 *
 * Scene-referred, unbounded, no standardized gamma curve.
 */
public final class AcesCg implements ColorSpace {
    public static final AcesCg INSTANCE = new AcesCg();

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 1.0, MIN = 0.0;

    // ACES AP1 primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.713, 0.293}, {0.165, 0.830}, {0.128, 0.044}};
    private static final double[][] TO_XYZ = RgbPrimaryMatrix.rgbToXyz(PRIMARIES, XyzD60.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    private AcesCg() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "ACEScg";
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
    public double componentStep(int i) {
        return 0.001;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD60.INSTANCE;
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
     * Returns the luma coefficients for ACEScg.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return TO_XYZ[1].clone();
    }
}