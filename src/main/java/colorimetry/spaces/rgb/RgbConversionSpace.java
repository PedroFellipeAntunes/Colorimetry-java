package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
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
     * Red, green and blue channels in [0, max]; the space and the channels
     * bounded, or neither.
     *
     * @param max raw value of a full channel
     * @param bounded whether the space and its channels are bounded
     * @param rounded whether raw values are shown rounded
     * @return a new layout
     */
    static ChannelLayout rgbLayout(double max, boolean bounded, boolean rounded) {
        Channel[] channels = {Channel.of("Red", 0.0, max), Channel.of("Green", 0.0, max), Channel.of("Blue", 0.0, max)};

        for (int i = 0; i < channels.length; i++) {
            channels[i] = bounded ? channels[i].withBound() : channels[i];
            channels[i] = rounded ? channels[i].withRounding() : channels[i];
        }

        return ChannelLayout.of(bounded, channels);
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
