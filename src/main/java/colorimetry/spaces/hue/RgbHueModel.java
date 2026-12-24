package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;
import colorimetry.types.RgbLike;

/**
 * Base of the hue models defined on RGB (HSB, HSL, HSI, HCB, HCL, HCY, HwB,
 * HSP). Their math works on unit RGB [0, 1]; the base scales between unit
 * RGB and the raw range [0, max] of the parent RGB space, and gives every
 * model the same layout: hue in degrees, two channels in percent.
 */
abstract class RgbHueModel extends AbstractColorSpace {

    /**
     * @param name name of the model
     * @param parent parent RGB space
     * @param defaultParent parent whose name is not added to the model's name
     * @param channelNames full channel names: hue, second, third
     * @param secondRole role of the second channel
     * @param thirdRole role of the third channel
     */
    RgbHueModel(String name, RgbLike parent, RgbLike defaultParent, String[] channelNames, ChannelRole secondRole, ChannelRole thirdRole) {
        this(name, parent, defaultParent, HueModelLayout.ofRgb(channelNames, secondRole, thirdRole, HueModelLayout.boundedAs(parent)));
    }

    /**
     * @param name name of the model
     * @param parent parent RGB space
     * @param defaultParent parent whose name is not added to the model's name
     * @param layout channel layout of the model
     */
    RgbHueModel(String name, RgbLike parent, RgbLike defaultParent, ChannelLayout layout) {
        super(name, parent, defaultParent, RgbLike.class, layout);
    }

    /**
     * Converts the model's channels to unit RGB.
     *
     * @param hue hue in degrees
     * @param second second channel in percent
     * @param third third channel in percent
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    abstract double[] toUnitRgb(double hue, double second, double third);

    /**
     * Converts unit RGB to the model's channels.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return hue in degrees, then the two other channels in percent
     */
    abstract double[] fromUnitRgb(double red, double green, double blue);

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // Model -> RGB [0,1] -> parent raw [0, parentMax]
        double[] rgb = toUnitRgb(raw[0], raw[1], raw[2]);
        double max = parentScale();

        return new double[] {rgb[0] * max, rgb[1] * max, rgb[2] * max};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // Parent raw [0, parentMax] -> RGB [0,1] -> model
        double max = parentScale();

        return fromUnitRgb(parentRaw[0] / max, parentRaw[1] / max, parentRaw[2] / max);
    }
}
