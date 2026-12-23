package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;

/**
 * An RGB space defined by its conversion to the parent: the primaries
 * matrix for a linear-light space, a transfer curve for an encoded one.
 * toParent and fromParent hand the values to that conversion.
 */
abstract class RgbConversionSpace extends AbstractColorSpace {
    private final RgbConversion conversion;

    /**
     * @param displayName display name of the space
     * @param parent parent space: the white's XYZ space or the linear variant
     * @param conversion conversion between this space and the parent
     * @param layout the channels of the space
     */
    RgbConversionSpace(String displayName, ColorSpace parent, RgbConversion conversion, ChannelLayout layout) {
        super(displayName, parent, layout);
        this.conversion = conversion;
    }

    /**
     * Red, green and blue channels in [0, max], with bounds still to declare.
     *
     * @param max raw value of a full channel
     * @return a new layout
     */
    static ChannelLayout rgbLayout(double max) {
        return ChannelLayout.of(new String[] {"Red", "Green", "Blue"}, new double[] {0.0, 0.0, 0.0}, new double[] {max, max, max});
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return conversion.toParent(raw);
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return conversion.fromParent(parentRaw);
    }
}
