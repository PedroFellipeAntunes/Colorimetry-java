package colorimetry.contrast;

/**
 * The Weber contrast: (Ymax - Ymin) / Ymin, from 0 for equal luminances,
 * without an upper bound. Ymin 0 with Ymax above 0 gives positive
 * infinity, and two luminances of 0 give 0.
 *
 * Source: the Weber fraction of a target on a background, as defined in
 *         E. Peli, "Contrast in complex images", Journal of the Optical
 *         Society of America A 7(10), 2032-2040, 1990.
 *
 * Native space: CIE XYZ D65. Symmetric: the darker color is the
 * background.
 */
public final class Weber extends AbstractContrastMethod {
    public static final Weber INSTANCE = new Weber();

    private Weber() {
        super("Weber", true);
    }

    @Override
    protected double fromLuminance(double ya, double yb) {
        double max = Math.max(ya, yb);
        double min = Math.min(ya, yb);

        if (max == 0.0) {
            return 0.0;
        }

        if (min == 0.0) {
            return Double.POSITIVE_INFINITY;
        }

        return (max - min) / min;
    }
}
