package colorimetry.contrast;

/**
 * The Michelson contrast: (Ymax - Ymin) / (Ymax + Ymin), from 0 for equal
 * luminances to 1 when one is 0. Two luminances of 0 give 0.
 *
 * Source: A. A. Michelson, "Studies in Optics", University of Chicago
 *         Press, 1927; as defined in E. Peli, "Contrast in complex images",
 *         Journal of the Optical Society of America A 7(10), 2032-2040,
 *         1990.
 *
 * Native space: CIE XYZ D65. Symmetric.
 */
public final class Michelson extends AbstractContrastMethod {
    public static final Michelson INSTANCE = new Michelson();

    private Michelson() {
        super("Michelson", true);
    }

    @Override
    protected double fromLuminance(double ya, double yb) {
        double max = Math.max(ya, yb);
        double min = Math.min(ya, yb);

        if (max == 0.0) {
            return 0.0;
        }

        return (max - min) / (max + min);
    }
}
