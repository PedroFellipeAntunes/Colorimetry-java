package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;

/**
 * Display RGB spaces defined by primaries, a white and a transfer curve, each
 * as a pair of instances: the linear-light variant, whose parent is an adapted
 * XYZ space, and the encoded variant, whose parent is the linear one. Raw
 * channel values are in [0, 255].
 *
 * Each variant holds only what it uses: the linear one the matrices between
 * its raw values and XYZ, derived once from the primaries and the white of
 * its parent; the encoded one the transfer curve. A subclass builds the two
 * instances and returns them from linear() and gamma().
 */
abstract class DisplayRgbSpace implements RgbLike {
    private static final String[] NAMES = {"Red", "Green", "Blue"};
    private static final double MAX = 255.0;
    private static final double MIN = 0.0;

    private final String name;
    private final boolean linear;
    private final ColorSpace parent;

    // Linear variant only: matrices with the [0, MAX] channel scale folded in
    private final double[][] rawToXyz;
    private final double[][] xyzToRaw;

    // Encoded variant only
    private final TransferCurve curve;

    /**
     * Builds the linear-light variant.
     *
     * @param name name of the space, without the variant
     * @param white adapted XYZ space whose white the primaries are balanced to; the parent
     * @param primaries xy chromaticities of red, green and blue
     */
    DisplayRgbSpace(String name, XyzLike white, double[][] primaries) {
        double[][] toXyz = RgbPrimaryMatrix.rgbToXyz(primaries, white.referenceWhite());
        double[][] fromXyz = ColorMath.invert(toXyz);

        this.name = name;
        this.linear = true;
        this.parent = white;
        this.rawToXyz = ColorMath.scale(toXyz, 1.0 / MAX);
        this.xyzToRaw = ColorMath.scale(fromXyz, MAX);
        this.curve = null;
    }

    /**
     * Builds the encoded variant of a linear one.
     *
     * @param linearVariant the linear-light variant; the parent
     * @param curve transfer curve between linear and encoded values
     */
    DisplayRgbSpace(DisplayRgbSpace linearVariant, TransferCurve curve) {
        this.name = linearVariant.name;
        this.linear = false;
        this.parent = linearVariant;
        this.rawToXyz = null;
        this.xyzToRaw = null;
        this.curve = curve;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        return linear ? name + " Linear" : name + " Gamma";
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
        return parent;
    }

    @Override
    public double[] toParent(double[] raw) {
        if (linear) {
            return ColorMath.multiply(rawToXyz, raw);
        }

        return curve.decode(raw, MAX);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        if (linear) {
            return ColorMath.multiply(xyzToRaw, parentRaw);
        }

        return curve.encode(parentRaw, MAX);
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double formatRaw(double value) {
        return Math.round(value);
    }

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {raw[0] / MAX, raw[1] / MAX, raw[2] / MAX};
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAX,
            normalized[1] * MAX,
            normalized[2] * MAX
        };
    }
}
