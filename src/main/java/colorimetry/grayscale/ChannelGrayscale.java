package colorimetry.grayscale;

import colorimetry.ColorSpace;

/**
 * A grayscale that keeps one channel of its native space and forms the gray
 * from it as its {@link ChannelGrayscaleFill} says. A subclass gives the
 * space, the channel index, the fill and the display name.
 */
public abstract class ChannelGrayscale extends AbstractGrayscale {
    private final int channel;

    private final ChannelGrayscaleFill fill;

    /**
     * @param nativeSpace space whose channel is kept
     * @param channel index of the kept channel
     * @param fill how the gray is formed from the kept channel
     * @param displayName name of the grayscale
     */
    protected ChannelGrayscale(ColorSpace nativeSpace, int channel, ChannelGrayscaleFill fill, String displayName) {
        super(nativeSpace, displayName);

        this.channel = channel;
        this.fill = fill;
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        if (fill == ChannelGrayscaleFill.REPLICATE) {
            return new double[] {raw[channel], raw[channel], raw[channel]};
        }

        double[] gray = new double[raw.length];
        gray[channel] = raw[channel];

        return gray;
    }
}
