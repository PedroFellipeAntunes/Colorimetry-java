package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD60;

/**
 * ACES 2065-1 (AP0) linear RGB color space descriptor.
 *
 * Source: SMPTE ST 2065-1:2012, "Academy Color Encoding Specification".
 *         Primaries: R(0.7347, 0.2653), G(0.0, 1.0), B(0.0001, -0.077).
 *         White point: D60.
 *
 * Scene-referred, unbounded, no standardized gamma curve.
 */
public final class Aces2065 implements ColorSpace {
    public static final Aces2065 INSTANCE = new Aces2065();

    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 1.0, MIN = 0.0;

    // ACES AP0 primaries (xy) and white of the parent; matrices derived at load
    private static final double[][] PRIMARIES = {{0.7347, 0.2653}, {0.0, 1.0}, {0.0001, -0.077}};
    private static final double[][] TO_XYZ = RgbPrimaryMatrix.rgbToXyz(PRIMARIES, XyzD60.INSTANCE.referenceWhite());
    private static final double[][] FROM_XYZ = ColorMath.invert(TO_XYZ);

    private Aces2065() {}

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "ACES 2065-1";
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

    @Override
    public boolean isBounded() {
        return false;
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
     * Returns the luma coefficients for ACES 2065-1.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return TO_XYZ[1].clone();
    }
}