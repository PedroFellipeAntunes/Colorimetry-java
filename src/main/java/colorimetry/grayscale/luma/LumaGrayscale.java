package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;

/**
 * A grayscale that weighs the channels of an RGB space by luma
 * coefficients and copies the weighted sum into all three channels. A
 * subclass gives the space, its coefficients and the display name.
 */
abstract class LumaGrayscale implements Grayscale {
    private final ColorSpace nativeSpace;
    private final double[] luma;
    private final String displayName;

    /**
     * @param nativeSpace RGB space the luma is computed in
     * @param luma red, green and blue weights of that space
     * @param displayName name of the grayscale
     */
    LumaGrayscale(ColorSpace nativeSpace, double[] luma, String displayName) {
        this.nativeSpace = nativeSpace;
        this.luma = luma.clone();
        this.displayName = displayName;
    }

    @Override
    public ColorSpace nativeSpace() {
        return nativeSpace;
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

    @Override
    public String displayName() {
        return displayName;
    }
}
