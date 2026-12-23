package colorimetry.grayscale.channel;

/**
 * Blue channel isolation grayscale.
 *
 * Extracts the blue channel value as brightness.
 */
public final class BlueChannel extends ChannelGrayscale {
    public static final BlueChannel INSTANCE = new BlueChannel();

    private BlueChannel() {
        super(2, "Blue Channel");
    }
}
