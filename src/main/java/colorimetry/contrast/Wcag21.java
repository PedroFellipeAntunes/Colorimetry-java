package colorimetry.contrast;

/**
 * The contrast ratio of WCAG 2.1: (Ymax + 0.05) / (Ymin + 0.05), from 1
 * for equal luminances to 21 for black and white.
 *
 * Source: W3C, "Web Content Accessibility Guidelines (WCAG) 2.1", 2018:
 *         the definitions of contrast ratio and relative luminance.
 *
 * Native space: CIE XYZ D65. Symmetric. The luminance comes from the
 * library's sRGB curve, whose linear segment ends at 0.04045
 * (IEC 61966-2-1), not at the 0.03928 of the WCAG text. No 8-bit sRGB
 * value lies between the two, so every 8-bit color gets the same Y; between
 * them the two curves differ by less than 8e-7 in Y.
 */
public final class Wcag21 extends AbstractContrastMethod {
    public static final Wcag21 INSTANCE = new Wcag21();

    private Wcag21() {
        super("WCAG 2.1", true);
    }

    @Override
    protected double fromLuminance(double ya, double yb) {
        double max = Math.max(ya, yb);
        double min = Math.min(ya, yb);

        return (max + 0.05) / (min + 0.05);
    }
}
