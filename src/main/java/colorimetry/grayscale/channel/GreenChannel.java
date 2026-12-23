package colorimetry.grayscale.channel;

/**
 * Green channel isolation grayscale.
 *
 * Extracts the green channel value as brightness.
 */
public final class GreenChannel extends ChannelGrayscale {
    public static final GreenChannel INSTANCE = new GreenChannel();

    private GreenChannel() {
        super(1, "Green Channel");
    }
}
