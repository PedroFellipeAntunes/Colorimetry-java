package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.spaces.cie.CieLab;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;

/**
 * Lab-like space for the unit tests of PolarLabSpace whose opponent
 * channels are not nominal: CIE Lab's values under ranges of 100 that are
 * not measured. Every Lab-like space of the library is nominal.
 */
final class SampleLabSpace extends AbstractColorSpace implements LabLike {
    static final SampleLabSpace INSTANCE = new SampleLabSpace();

    private SampleLabSpace() {
        super("Sample Lab", CieLab.INSTANCE, ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            Channel.of("Green-Red", -100.0, 100.0),
            Channel.of("Blue-Yellow", -100.0, 100.0)));
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return raw.clone();
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return parentRaw.clone();
    }

    @Override
    public double chromaExtent() {
        return 100.0;
    }

    @Override
    public double magnitudeExtent() {
        return 150.0;
    }
}
