package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * Scene-linear RGB spaces defined by primaries and a white (ACES 2065-1,
 * ACEScg, DaVinci Wide Gamut): linear only, raw values in [0, 1] with no
 * upper limit, so the spaces are unbounded. The parent is an adapted XYZ
 * space whose white the primaries are balanced to.
 */
abstract class SceneLinearRgbSpace implements ColorSpace {
    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 1.0;
    private static final double MIN = 0.0;

    private final String displayName;
    private final XyzLike parent;
    private final double[][] toXyz;
    private final double[][] fromXyz;

    /**
     * Builds the space from its primaries and the white of its parent.
     *
     * @param displayName name of the space
     * @param white adapted XYZ space whose white the primaries are balanced to; the parent
     * @param primaries xy chromaticities of red, green and blue
     */
    SceneLinearRgbSpace(String displayName, XyzLike white, double[][] primaries) {
        this.displayName = displayName;
        this.parent = white;
        this.toXyz = RgbPrimaryMatrix.rgbToXyz(primaries, white.referenceWhite());
        this.fromXyz = ColorMath.invert(toXyz);
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        return displayName;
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
        return parent;
    }

    @Override
    public double[] toParent(double[] raw) {
        return ColorMath.multiply(toXyz, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(fromXyz, parentRaw);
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
     * Returns the luma coefficients of the space: the Y row of its RGB to
     * XYZ matrix.
     *
     * @return array of {Wr, Wg, Wb} summing to 1.0
     */
    public double[] lumaCoefficients() {
        return toXyz[1].clone();
    }
}
