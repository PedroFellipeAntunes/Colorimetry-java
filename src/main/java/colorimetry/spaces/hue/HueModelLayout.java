package colorimetry.spaces.hue;

import colorimetry.types.ChannelLayout;

/**
 * The channel layout every hue model shares: hue on channel 0 in degrees,
 * the radial channel 1 (none for HwB) and the third channel starting at 0,
 * the two of them clamped when normalized; bounds come from the parent.
 */
final class HueModelLayout {
    // Hue in degrees, radial and third channel in percent: the RGB hue models
    private static final double[] RGB_MAXS = {360.0, 100.0, 100.0};

    private HueModelLayout() {}

    /**
     * @param names full channel names: hue, radial, third
     * @param maxs channel maxima: hue, radial, third
     * @return a new hue model layout
     */
    static ChannelLayout of(String[] names, double[] maxs) {
        return ChannelLayout.of(names, new double[] {0.0, 0.0, 0.0}, maxs)
            .withHue(0, 1)
            .withClamped(1, 2);
    }

    /**
     * @param names full channel names: hue, radial, third
     * @return a new hue model layout on [0, 360] and two channels on [0, 100]
     */
    static ChannelLayout ofRgb(String[] names) {
        return of(names, RGB_MAXS);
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
