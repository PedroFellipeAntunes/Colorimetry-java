package colorimetry.grayscale;

/**
 * How a {@link ChannelGrayscale} forms the gray from the kept channel.
 */
public enum ChannelGrayscaleFill {
    /**
     * The kept channel is copied into every channel: a gray in an RGB space,
     * whose channels are equal.
     */
    REPLICATE,

    /**
     * The kept channel stays and every other channel becomes 0: a gray in a
     * space whose other channels carry the chroma (CIE Lab, Oklab, HSL, HSP).
     */
    ZERO_OTHERS
}
