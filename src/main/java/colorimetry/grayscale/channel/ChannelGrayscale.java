package colorimetry.grayscale.channel;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.spaces.rgb.Bt709;

/**
 * A grayscale that copies one channel of BT.709 Gamma into all three. A
 * subclass gives the channel index and the display name.
 */
abstract class ChannelGrayscale implements Grayscale {
    private final int channel;
    private final String displayName;

    /**
     * @param channel index of the copied channel: 0 red, 1 green, 2 blue
     * @param displayName name of the grayscale
     */
    ChannelGrayscale(int channel, String displayName) {
        this.channel = channel;
        this.displayName = displayName;
    }

    @Override
    public ColorSpace nativeSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[channel], raw[channel], raw[channel]};
    }

    @Override
    public String displayName() {
        return displayName;
    }
}
