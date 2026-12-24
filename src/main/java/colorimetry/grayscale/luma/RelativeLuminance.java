package colorimetry.grayscale.luma;

import colorimetry.grayscale.AbstractGrayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * Relative Luminance (CIE Y) grayscale.
 *
 * Source: CIE 1931 color matching functions.
 *
 * Y = Yr*Rl + Yg*Gl + Yb*Bl, the Y row of the BT.709 primaries' RGB to XYZ
 * matrix (about 0.2126, 0.7152, 0.0722), applied to LINEAR (gamma-removed)
 * RGB. This is the physical luminance, not the gamma-encoded luma: it reads
 * Bt709.linearMatrix(), not the published luma weights of
 * Bt709.lumaCoefficients(). It is not a luma, but it lives in this
 * package, which holds the luma and luminance grayscales.
 */
public final class RelativeLuminance extends AbstractGrayscale {
    public static final RelativeLuminance INSTANCE = new RelativeLuminance();

    private final double[] weights;

    private RelativeLuminance() {
        // Bt709.INSTANCE is BT.709 Linear
        super(Bt709.INSTANCE, "Relative Luminance (CIE Y)");

        this.weights = Bt709.INSTANCE.linearMatrix()[1];
    }

    /**
     * @param raw linear BT.709 values
     * @return uniform gray {Y, Y, Y} with Y the relative luminance
     */
    @Override
    public double[] toGrayNative(double[] raw) {
        double y = weights[0] * raw[0] + weights[1] * raw[1] + weights[2] * raw[2];

        return new double[] {y, y, y};
    }
}
