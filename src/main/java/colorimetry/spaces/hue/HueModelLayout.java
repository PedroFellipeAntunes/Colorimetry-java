package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * Layouts of the RGB hue models: hue on [0, 360] and two channels
 * on [0, 100], each with the role its model gives it (HWB's whiteness and
 * blackness are not radial).
 * The space and its channels are bounded as the parent RGB space is: the
 * channels are the same kind of values as the parent's.
 *
 * A radial second channel is declared 0 on the achromatic axis
 * ({@link Channel#withZeroOnAchromaticAxis()}): every model built here
 * with one defines its saturation or chroma as 0 when R = G = B, and each
 * model's class gives its source. HWB's whiteness is not radial and is not
 * declared.
 */
final class HueModelLayout {
    // Hue in degrees, second and third channel in percent: the RGB hue models
    private static final double HUE_MAX = 360.0;
    private static final double PERCENT = 100.0;

    private HueModelLayout() {}

    /**
     * @param names full channel names: hue, second, third
     * @param secondRole role of the second channel: a radial role, or
     *        whiteness (HWB)
     * @param thirdRole role of the third channel: lightness or value, or
     *        blackness (HWB)
     * @param bounded whether the parent RGB space is bounded
     * @return a new layout on [0, 360] and two channels on [0, 100]
     */
    static ChannelLayout ofRgb(String[] names, ChannelRole secondRole, ChannelRole thirdRole, boolean bounded) {
        Channel hue = Channel.of(names[0], 0.0, HUE_MAX).withRole(ChannelRole.HUE);
        Channel second = Channel.of(names[1], 0.0, PERCENT).withRole(secondRole);
        second = secondRole.isRadial() ? second.withZeroOnAchromaticAxis() : second;
        Channel third = Channel.of(names[2], 0.0, PERCENT).withRole(thirdRole);

        return bounded
            ? ChannelLayout.of(hue.withBound(), second.withBound(), third.withBound())
            : ChannelLayout.of(hue, second, third);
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
