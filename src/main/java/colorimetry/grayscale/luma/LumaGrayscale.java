package colorimetry.grayscale.luma;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;

/**
 * A grayscale that weighs the channels of an RGB space by its luma
 * coefficients ({@link Grayscale#applyLuma(double[], double[])}). A subclass
 * gives the space, its coefficients and the display name.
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
        return Grayscale.applyLuma(raw, luma);
    }

    @Override
    public String displayName() {
        return displayName;
    }
}
