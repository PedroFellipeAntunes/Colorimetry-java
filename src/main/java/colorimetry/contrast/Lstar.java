package colorimetry.contrast;

import colorimetry.spaces.cie.CieLab;

/**
 * The difference of CIE lightness: |L*1 - L*2|, from 0 to 100 for black
 * and white. Material Design's HCT tone is L*, and its contrast rules
 * use this difference.
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition": L* of the relative
 *         luminance, with the white at Y = 1
 *         ({@link CieLab#lightnessOf(double)}, as CIE Lab's L*).
 *
 * Native space: CIE XYZ D65. Symmetric.
 */
public final class Lstar extends AbstractContrastMethod {
    public static final Lstar INSTANCE = new Lstar();

    private Lstar() {
        super("L* Difference", true);
    }

    @Override
    protected double fromLuminance(double ya, double yb) {
        return Math.abs(CieLab.lightnessOf(ya) - CieLab.lightnessOf(yb));
    }
}
