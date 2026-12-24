package colorimetry.spaces.hue;

import colorimetry.types.Channel;
import colorimetry.ColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.ChannelRole;
import colorimetry.types.ChannelRole;

/**
 * Layouts of the RGB hue models: hue on [0, 360] and two clamped channels
 * on [0, 100], the second radial, and HwB's, which has no radial channel.
 * The space and its channels are bounded as the parent RGB space is: the
 * channels are the same kind of values as the parent's.
 */
final class HueModelLayout {
    // Hue in degrees, second and third channel in percent: the RGB hue models
    private static final double HUE_MAX = 360.0;
    private static final double PERCENT = 100.0;

    private HueModelLayout() {}

    /**
     * @param names full channel names: hue, radial, third
     * @param bounded whether the parent RGB space is bounded
     * @return a new hue model layout on [0, 360] and two channels on [0, 100]
     */
    static ChannelLayout ofRgb(String[] names, boolean bounded) {
        return of(names, bounded, ChannelRole.RADIAL);
    }

    /**
     * @param names full channel names: hue and two channels that are not
     *        the distance from the achromatic axis (HwB)
     * @param bounded whether the parent RGB space is bounded
     * @return a new layout on [0, 360] and two channels on [0, 100], with
     *         no radial channel
     */
    static ChannelLayout ofRgbWithoutRadial(String[] names, boolean bounded) {
        return of(names, bounded, ChannelRole.NONE);
    }

    /**
     * @param names full channel names: hue, second, third
     * @param bounded whether the space and its channels are bounded
     * @param secondRole role of the second channel
     * @return a new layout
     */
    private static ChannelLayout of(String[] names, boolean bounded, ChannelRole secondRole) {
        Channel hue = Channel.of(names[0], 0.0, HUE_MAX).withRole(ChannelRole.HUE);
        Channel second = Channel.of(names[1], 0.0, PERCENT).withRole(secondRole).withClamping();
        Channel third = Channel.of(names[2], 0.0, PERCENT).withClamping();

        return bounded
            ? ChannelLayout.of(true, hue.withBound(), second.withBound(), third.withBound())
            : ChannelLayout.of(false, hue, second, third);
    }

    /**
     * @param parent parent RGB space, or null
     * @return whether the parent is bounded; false for null, which the
     *         space's constructor rejects
     */
    static boolean boundedAs(ColorSpace parent) {
        return parent != null && parent.isBounded();
    }
}
