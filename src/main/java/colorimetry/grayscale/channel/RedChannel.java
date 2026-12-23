package colorimetry.grayscale.channel;

/**
 * Red channel isolation grayscale.
 *
 * Extracts the red channel value as brightness.
 */
public final class RedChannel extends ChannelGrayscale {
    public static final RedChannel INSTANCE = new RedChannel();

    private RedChannel() {
        super(0, "Red Channel");
    }
}
