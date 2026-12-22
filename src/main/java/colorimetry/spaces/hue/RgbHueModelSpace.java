package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;

/**
 * Hue models built on any RGB space: hue in [0, 360) and two channels in
 * [0, 100], computed from RGB in [0, 1]. The parent's raw values are read in
 * the parent's own range, its channel maximum.
 */
abstract class RgbHueModelSpace extends HueModelSpace {
    private static final double[] MAXS = {360.0, 100.0, 100.0};

    // Channel maximum of the parent RGB space, the scale of its raw values
    private final double parentMax;

    /**
     * @param name name of the space with its default parent
     * @param defaultParent the space's default parent
     * @param parent RGB space this instance is built on
     * @param names full channel names: hue, radial channel, third channel
     * @throws IllegalArgumentException if an argument is null or names does
     *         not have 3 elements
     */
    RgbHueModelSpace(String name, RgbLike defaultParent, RgbLike parent, String[] names) {
        super(name, defaultParent, parent, names, MAXS);
        this.parentMax = parent.componentMax(0);
    }

    @Override
    public final Class<? extends ColorSpace> acceptedParentType() {
        return RgbLike.class;
    }

    /**
     * Scales RGB in [0, 1] to the parent's raw range.
     *
     * @param unitRgb RGB in [0, 1]
     * @return RGB in [0, parent maximum], in a new array
     */
    final double[] toParentRange(double[] unitRgb) {
        return new double[] {unitRgb[0] * parentMax, unitRgb[1] * parentMax, unitRgb[2] * parentMax};
    }

    /**
     * Scales one raw parent channel to [0, 1].
     *
     * @param parentValue raw channel value of the parent
     * @return the value over the parent's channel maximum
     */
    final double unitOf(double parentValue) {
        return parentValue / parentMax;
    }
}
