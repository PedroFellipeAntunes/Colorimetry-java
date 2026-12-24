package colorimetry.types;

import java.util.Arrays;

/**
 * The channels of a color space, one {@link Channel} per channel, and
 * whether the space is bounded.
 *
 * Immutable. Built with {@link #of(boolean, Channel...)}; the channels are
 * copied in and never handed out as an array.
 *
 * Every layout declares the space's bound and each channel's bound: nothing
 * is inherited from the parent. A cylindrical layout has one hue channel and
 * at most one radial channel; a radial channel needs a hue. Rounding is the
 * same for every channel, since {@code formatRaw} takes no channel index.
 */
public final class ChannelLayout {
    private static final int NONE = -1;

    private final Channel[] channels;
    private final boolean bounded;
    private final int hueChannel;
    private final int radialChannel;
    private final boolean rounds;

    private ChannelLayout(Channel[] channels, boolean bounded, int hueChannel, int radialChannel, boolean rounds) {
        this.channels = channels;
        this.bounded = bounded;
        this.hueChannel = hueChannel;
        this.radialChannel = radialChannel;
        this.rounds = rounds;
    }

    /**
     * Creates a layout from the space's bound and its channels.
     *
     * @param bounded whether the space has a finite gamut to map into
     * @param channels the channels, in order
     * @return a new layout
     * @throws IllegalArgumentException if the channels or one of them is
     *         null, there are none, more than one channel is the hue or the
     *         radial channel, a radial channel has no hue, the hue does not
     *         start at 0 or clamps, or the channels round differently
     */
    public static ChannelLayout of(boolean bounded, Channel... channels) {
        if (channels == null) {
            throw new IllegalArgumentException("Channels must not be null");
        }

        if (channels.length == 0) {
            throw new IllegalArgumentException("A layout has at least one channel");
        }

        int hue = NONE;
        int radial = NONE;

        for (int i = 0; i < channels.length; i++) {
            Channel channel = channels[i];

            if (channel == null) {
                throw new IllegalArgumentException("Channel " + i + " must not be null");
            }

            if (channel.role() == ChannelRole.HUE) {
                if (hue != NONE) {
                    throw new IllegalArgumentException("A layout has at most one hue channel");
                }

                if (channel.min() != 0.0) {
                    throw new IllegalArgumentException("The hue channel starts at 0");
                }

                if (channel.isClamped()) {
                    throw new IllegalArgumentException("The hue channel wraps and cannot clamp");
                }

                hue = i;
            }

            if (channel.role() == ChannelRole.RADIAL) {
                if (radial != NONE) {
                    throw new IllegalArgumentException("A layout has at most one radial channel");
                }

                radial = i;
            }

            if (channel.isRounded() != channels[0].isRounded()) {
                throw new IllegalArgumentException("Every channel rounds or none does");
            }
        }

        if (radial != NONE && hue == NONE) {
            throw new IllegalArgumentException("A radial channel needs a hue channel");
        }

        return new ChannelLayout(channels.clone(), bounded, hue, radial, channels[0].isRounded());
    }

    /**
     * Returns the number of channels.
     *
     * @return number of channels
     */
    public int count() {
        return channels.length;
    }

    /**
     * Returns channel i.
     *
     * @param i channel index
     * @return channel i
     */
    public Channel channel(int i) {
        return channels[i];
    }

    /**
     * Returns the full name of channel i.
     *
     * @param i channel index
     * @return full name of channel i
     */
    public String name(int i) {
        return channels[i].name();
    }

    /**
     * Returns the short name of channel i.
     *
     * @param i channel index
     * @return short name of channel i
     */
    public String shortName(int i) {
        return channels[i].shortName();
    }

    /**
     * Returns the raw minimum of channel i.
     *
     * @param i channel index
     * @return raw minimum of channel i
     */
    public double min(int i) {
        return channels[i].min();
    }

    /**
     * Returns the raw maximum of channel i.
     *
     * @param i channel index
     * @return raw maximum of channel i
     */
    public double max(int i) {
        return channels[i].max();
    }

    /**
     * Returns true if the layout has a hue channel.
     *
     * @return true if the layout has a hue channel
     */
    public boolean isCylindrical() {
        return hueChannel != NONE;
    }

    /**
     * Returns the index of the hue channel.
     *
     * @return index of the hue channel
     * @throws IllegalStateException if the layout is not cylindrical
     */
    public int hueChannel() {
        if (hueChannel == NONE) {
            throw new IllegalStateException("The layout is not cylindrical");
        }

        return hueChannel;
    }

    /**
     * Returns true if the layout has a radial channel: a channel that is the
     * distance from the achromatic axis, 0 on it.
     *
     * @return true if the layout has a radial channel
     */
    public boolean hasRadialChannel() {
        return radialChannel != NONE;
    }

    /**
     * Returns the index of the radial channel.
     *
     * @return index of the radial channel
     * @throws IllegalStateException if the layout has no radial channel
     */
    public int radialChannel() {
        if (radialChannel == NONE) {
            throw new IllegalStateException("The layout has no radial channel");
        }

        return radialChannel;
    }

    /**
     * Returns true if channel i clamps to [0, 1] when normalized.
     *
     * @param i channel index
     * @return true if channel i clamps to [0, 1] when normalized
     */
    public boolean isClamped(int i) {
        return channels[i].isClamped();
    }

    /**
     * Returns true if channel i is limited to its range.
     *
     * @param i channel index
     * @return true if channel i is bounded
     */
    public boolean isChannelBounded(int i) {
        return channels[i].isBounded();
    }

    /**
     * Returns true if the space has a finite gamut to map into.
     *
     * @return the space's bound
     */
    public boolean isBounded() {
        return bounded;
    }

    /**
     * Returns true if the range of channel i is nominal: the measured extent
     * of the 8-bit sRGB cube, not a range the model defines.
     *
     * @param i channel index
     * @return true if the range of channel i is nominal
     */
    public boolean isRangeNominal(int i) {
        return channels[i].isRangeNominal();
    }

    /**
     * Returns true if raw values are shown rounded to the nearest integer.
     *
     * @return true if every channel is rounded
     */
    public boolean rounds() {
        return rounds;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof ChannelLayout)) {
            return false;
        }

        ChannelLayout that = (ChannelLayout) other;

        return bounded == that.bounded && Arrays.equals(channels, that.channels);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(channels) + (bounded ? 1 : 0);
    }

    @Override
    public String toString() {
        return "ChannelLayout[bounded=" + bounded + ", channels=" + Arrays.toString(channels) + "]";
    }
}
