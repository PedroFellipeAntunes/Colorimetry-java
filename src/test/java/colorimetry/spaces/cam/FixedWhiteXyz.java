package colorimetry.spaces.cam;

import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * Test-only XYZ space whose reference white is given as tristimulus values,
 * so a CAM can adopt the white of a published example exactly. Its own
 * conversions are the identity: only the values handed to the CAM matter.
 */
final class FixedWhiteXyz extends AbstractColorSpace implements XyzLike {
    private final double[] white;

    /**
     * @param white reference white, [0, 1] scale with Y = 1
     */
    FixedWhiteXyz(double[] white) {
        super("XYZ with a fixed white", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("X", 0.0, white[0]),
            Channel.of("Y", 0.0, white[1]),
            Channel.of("Z", 0.0, white[2])));
        this.white = white.clone();
    }

    @Override
    public double[] referenceWhite() {
        return white.clone();
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return raw.clone();
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return parentRaw.clone();
    }
}
