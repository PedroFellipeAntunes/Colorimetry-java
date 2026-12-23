package colorimetry.spaces.hue;

import colorimetry.types.ChannelLayout;

/**
 * Layouts of the RGB hue models: {@link ChannelLayout#ofHue} on [0, 360]
 * and two channels on [0, 100], and HwB's, which has no radial channel.
 */
final class HueModelLayout {
    // Hue in degrees, radial and third channel in percent: the RGB hue models
    private static final double[] RGB_MAXS = {360.0, 100.0, 100.0};

    private HueModelLayout() {}

    /**
     * @param names full channel names: hue, radial, third
     * @return a new hue model layout on [0, 360] and two channels on [0, 100]
     */
    static ChannelLayout ofRgb(String[] names) {
        return ChannelLayout.ofHue(names, RGB_MAXS);
    }

    /**
     * @param names full channel names: hue and two channels that are not
     *        the distance from the achromatic axis (HwB)
     * @return a new layout on [0, 360] and two channels on [0, 100], with
     *         no radial channel
     */
    static ChannelLayout ofRgbWithoutRadial(String[] names) {
        return ChannelLayout.of(names, new double[] {0.0, 0.0, 0.0}, RGB_MAXS)
            .withHue(0)
            .withClamped(1, 2);
    }
}
