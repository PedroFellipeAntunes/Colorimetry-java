package colorimetry.contrast;

/**
 * The Weber contrast of a target on a background: (Yt - Yb) / Yb, where
 * the first color is the target and the second the background. It is
 * signed: 0 for equal luminances, negative for a target darker than its
 * background, down to -1 for a black target, and positive without an
 * upper bound for a brighter target. A background Y of 0 gives positive
 * infinity when the target's Y is above 0, and 0 when both are 0.
 *
 * Source: Weber contrast relative to the background luminance, as defined
 *         in E. Peli, "Contrast in complex images", Journal of the Optical
 *         Society of America A 7(10), 2032-2040, 1990.
 *
 * Native space: CIE XYZ D65. Not symmetric: swapping the target and the
 * background changes the result.
 */
public final class Weber extends AbstractContrastMethod {
    public static final Weber INSTANCE = new Weber();

    private Weber() {
        super("Weber", false);
    }

    /**
     * @param ya relative luminance of the target
     * @param yb relative luminance of the background
     * @return (ya - yb) / yb; positive infinity for yb 0 and ya above 0,
     *         0 when both are 0
     */
    @Override
    protected double fromLuminance(double ya, double yb) {
        if (yb == 0.0) {
            return ya == 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }

        return (ya - yb) / yb;
    }
}
