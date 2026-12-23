package colorimetry.grayscale.perceptual;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.cie.CieLab;

/**
 * CIE L* Lightness grayscale.
 *
 * Source: CIE Publication 15:2004, "Colorimetry".
 *         Originally defined in CIE 1976 (L*, a*, b*) recommendation.
 *
 * Extracts L* from CIE Lab and zeroes the chromatic channels.
 * Perceptually uniform: L*=50 appears visually half as bright as L*=100.
 */
public final class CieLightness implements Grayscale {
    public static final CieLightness INSTANCE = new CieLightness();

    private CieLightness() {}

    @Override
    public ColorSpace nativeSpace() {
        return CieLab.INSTANCE;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[0], 0.0, 0.0};
    }

    @Override
    public String displayName() {
        return "CIE L* Lightness";
    }
}
