package colorimetry.contrast;

import colorimetry.ColorSpace;
import colorimetry.measure.AbstractColorPairMeasure;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Base of the contrast methods computed from the relative luminance Y of
 * each color: the native space is CIE XYZ D65, whose white has Y = 1, and
 * a subclass writes only {@link #fromLuminance(double, double)}. Two rules
 * hold for every such method, before the formula:
 * <ul>
 * <li>A negative Y, which raw values outside a bounded space can give, is
 * clamped to 0.</li>
 * <li>A NaN Y gives NaN.</li>
 * </ul>
 */
public abstract class AbstractContrastMethod extends AbstractColorPairMeasure implements ContrastMethod {
    // Index of Y in CIE XYZ
    private static final int Y = 1;

    /**
     * @param displayName name of the method
     * @param symmetric whether the contrast of a and b equals the contrast
     *        of b and a
     */
    protected AbstractContrastMethod(String displayName, boolean symmetric) {
        super(XyzD65.INSTANCE, displayName, symmetric);
    }

    @Override
    public final double contrast(ColorSpace spaceA, double[] a, ColorSpace spaceB, double[] b) {
        return computeInNativeSpace(spaceA, a, spaceB, b);
    }

    /**
     * Reads Y of each color, clamps a negative Y to 0, and applies
     * {@link #fromLuminance(double, double)}.
     *
     * @param a first color in CIE XYZ D65
     * @param b second color in CIE XYZ D65
     * @return the contrast; NaN if either Y is NaN
     */
    @Override
    public final double computeUnchecked(double[] a, double[] b) {
        double ya = a[Y];
        double yb = b[Y];

        if (Double.isNaN(ya) || Double.isNaN(yb)) {
            return Double.NaN;
        }

        return fromLuminance(Math.max(ya, 0.0), Math.max(yb, 0.0));
    }

    /**
     * The formula.
     *
     * @param ya relative luminance of the first color, 0 or more (1 at the
     *        white)
     * @param yb relative luminance of the second color, 0 or more
     * @return the contrast
     */
    protected abstract double fromLuminance(double ya, double yb);
}
