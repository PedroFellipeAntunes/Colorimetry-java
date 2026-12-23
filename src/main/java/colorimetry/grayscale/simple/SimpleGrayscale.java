package colorimetry.grayscale.simple;

import colorimetry.grayscale.AbstractGrayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * A grayscale computed from the three channels of BT.709 Gamma. A subclass
 * gives the display name and the computation.
 */
abstract class SimpleGrayscale extends AbstractGrayscale {
    /**
     * @param displayName name of the grayscale
     */
    SimpleGrayscale(String displayName) {
        super(Bt709.INSTANCE.gamma(), displayName);
    }
}
