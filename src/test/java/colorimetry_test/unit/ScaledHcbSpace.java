package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.spaces.hue.Hcb;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * Test space on top of HCB: HCB with chroma and brightness scaled to
 * [0, 1]. Its box maps onto HCB's box, which is larger than HCB's gamut, so
 * the gamut check goes on through HCB to sRGB, whether or not the layout
 * declares its box within the parent's box.
 */
final class ScaledHcbSpace extends AbstractColorSpace {
    private static final double SCALE = 100.0;

    private ScaledHcbSpace(ChannelLayout layout) {
        super("Scaled HCB", Hcb.INSTANCE, layout);
    }

    /**
     * @param declared whether the layout declares its box within the parent's box
     * @return a new space
     */
    static ScaledHcbSpace of(boolean declared) {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound(),
            Channel.of("Chroma", 0.0, 1.0).withRole(ChannelRole.RADIAL).withBound(),
            Channel.of("Brightness", 0.0, 1.0).withRole(ChannelRole.VALUE).withBound());

        return new ScaledHcbSpace(declared ? layout.withBoxWithinParentBounds() : layout);
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return new double[] {raw[0], raw[1] * SCALE, raw[2] * SCALE};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return new double[] {parentRaw[0], parentRaw[1] / SCALE, parentRaw[2] / SCALE};
    }
}
