package colorimetry.grayscale.perceptual;

import colorimetry.grayscale.ChannelGrayscale;
import colorimetry.grayscale.ChannelGrayscaleFill;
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
public final class CieLightness extends ChannelGrayscale {
    public static final CieLightness INSTANCE = new CieLightness();

    private CieLightness() {
        super(CieLab.INSTANCE, 0, ChannelGrayscaleFill.ZERO_OTHERS, "CIE L* Lightness");
    }
}
