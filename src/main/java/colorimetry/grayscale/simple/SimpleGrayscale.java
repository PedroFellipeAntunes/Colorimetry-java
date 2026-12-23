package colorimetry.grayscale.simple;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * A grayscale computed from the three channels of BT.709 Gamma. A subclass
 * gives the display name and the computation.
 */
abstract class SimpleGrayscale implements Grayscale {
    private final String displayName;

    /**
     * @param displayName name of the grayscale
     */
    SimpleGrayscale(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public String displayName() {
        return displayName;
    }
}
