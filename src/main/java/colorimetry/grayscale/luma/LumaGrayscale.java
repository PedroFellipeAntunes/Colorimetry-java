package colorimetry.grayscale.luma;

import colorimetry.grayscale.AbstractGrayscale;
import colorimetry.types.RgbLike;

/**
 * A grayscale that weighs the encoded channels of an RGB space by luma
 * coefficients and copies the weighted sum into all three channels. The
 * coefficients are the space's {@link RgbLike#lumaCoefficients()}, the
 * published luma weights of its standard; a subclass gives the space and
 * the display name.
 */
abstract class LumaGrayscale extends AbstractGrayscale {
    private final double[] luma;

    /**
     * @param nativeSpace RGB space the luma is computed in, whose luma
     *        coefficients weigh the channels
     * @param displayName name of the grayscale
     */
    LumaGrayscale(RgbLike nativeSpace, String displayName) {
        super(nativeSpace, displayName);

        this.luma = nativeSpace.lumaCoefficients();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return applyLuma(raw, luma);
    }

    /**
     * @param raw RGB channel values
     * @param luma luma coefficients {Wr, Wg, Wb}
     * @return uniform gray {Y, Y, Y} where Y = Wr*R + Wg*G + Wb*B
     */
    private static double[] applyLuma(double[] raw, double[] luma) {
        double y = luma[0] * raw[0] + luma[1] * raw[1] + luma[2] * raw[2];

        return new double[] {y, y, y};
    }
}
