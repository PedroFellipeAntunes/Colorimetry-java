package colorimetry.types;

import colorimetry.ColorSpace;
import java.util.Arrays;

/**
 * The channels of a color space: their names, raw ranges and bounds, which
 * channel is the hue, which channels clamp when normalized, and whether raw
 * values are shown rounded.
 *
 * Immutable. Built with {@link #of(String[], double[], double[])} and the
 * {@code with...} methods, each of which returns a new layout. Arrays are
 * copied in and never handed out.
 *
 * Bounds are either declared or inherited. A layout that does not call
 * {@link #withBounded(boolean)} leaves the space's bound to its parent, and
 * one that does not call {@link #withBoundedChannels(int...)} leaves each
 * channel's bound to the space's bound, as the {@link ColorSpace} defaults do.
 *
 * A channel's range is either defined by the model (a hue's full turn, a
 * saturation's 0 to 100, a bounded channel's limits) or nominal: the extent
 * of the 8-bit sRGB cube in the space, rounded outward, declared with
 * {@link #withNominalRanges(int...)}. Values outside a nominal range are
 * valid colors.
 */
public final class ChannelLayout {
    private static final int NONE = -1;

    private final String[] names;
    private final String[] shortNames;
    private final double[] mins;
    private final double[] maxs;
    private final int hueChannel;
    private final int radialChannel;
    private final boolean[] clamped;

    // Null when the layout does not declare per-channel bounds
    private final boolean[] boundedChannels;

    // Null when the layout does not declare the space's bound
    private final Boolean bounded;

    private final boolean rounds;

    // Channels whose range is the measured extent of the sRGB cube, not defined by the model
    private final boolean[] nominal;

    private ChannelLayout(String[] names, String[] shortNames, double[] mins, double[] maxs, int hueChannel, int radialChannel,
            boolean[] clamped, boolean[] boundedChannels, Boolean bounded, boolean rounds, boolean[] nominal) {
        this.names = names;
        this.shortNames = shortNames;
        this.mins = mins;
        this.maxs = maxs;
        this.hueChannel = hueChannel;
        this.radialChannel = radialChannel;
        this.clamped = clamped;
        this.boundedChannels = boundedChannels;
        this.bounded = bounded;
        this.rounds = rounds;
        this.nominal = nominal;
    }

    /**
     * Creates a layout from channel names and raw ranges. Short names are
     * the uppercase letters of the names; bounds are inherited;
     * no channel is a hue or clamps; raw values are not rounded.
     *
     * @param names full channel names, one per channel
     * @param mins raw minimum of each channel
     * @param maxs raw maximum of each channel
     * @return a new layout
     * @throws IllegalArgumentException if an argument or element is null,
     *         there are no channels, the lengths differ, a limit is not
     *         finite, or a minimum is above its maximum
     */
    public static ChannelLayout of(String[] names, double[] mins, double[] maxs) {
        if (names == null || mins == null || maxs == null) {
            throw new IllegalArgumentException("Names, mins and maxs must not be null");
        }

        if (names.length == 0) {
            throw new IllegalArgumentException("A layout has at least one channel");
        }

        if (mins.length != names.length || maxs.length != names.length) {
            throw new IllegalArgumentException("Mins and maxs need one value per channel name");
        }

        String[] shortNames = new String[names.length];

        for (int i = 0; i < names.length; i++) {
            if (names[i] == null) {
                throw new IllegalArgumentException("Channel name " + i + " must not be null");
            }

            if (!Double.isFinite(mins[i]) || !Double.isFinite(maxs[i])) {
                throw new IllegalArgumentException("Channel " + i + " range must be finite");
            }

            if (mins[i] > maxs[i]) {
                throw new IllegalArgumentException("Channel " + i + " minimum is above its maximum");
            }

            shortNames[i] = shortOf(names[i]);
        }

        return new ChannelLayout(names.clone(), shortNames, mins.clone(), maxs.clone(), NONE, NONE,
            new boolean[names.length], null, null, false, new boolean[names.length]);
    }

    /**
     * Creates the layout every hue model shares: hue on channel 0 in degrees,
     * the radial channel 1 and the third channel starting at 0, the two of
     * them clamped when normalized; bounds are inherited.
     *
     * @param names full channel names: hue, radial, third
     * @param maxs channel maxima: hue, radial, third
     * @return a new layout
     * @throws IllegalArgumentException as {@link #of(String[], double[], double[])}
     */
    public static ChannelLayout ofHue(String[] names, double[] maxs) {
        return of(names, new double[] {0.0, 0.0, 0.0}, maxs)
            .withHue(0, 1)
            .withClamped(1, 2);
    }

    /**
     * Returns this layout with explicit short names, for spaces whose short
     * names are not the uppercase letters of their names.
     *
     * @param shortNames short channel names, one per channel
     * @return a new layout
     * @throws IllegalArgumentException if the argument or an element is null
     *         or the length differs from the channel count
     */
    public ChannelLayout withShortNames(String... shortNames) {
        if (shortNames == null || shortNames.length != names.length) {
            throw new IllegalArgumentException("Short names need one value per channel");
        }

        for (int i = 0; i < shortNames.length; i++) {
            if (shortNames[i] == null) {
                throw new IllegalArgumentException("Short name " + i + " must not be null");
            }
        }

        return new ChannelLayout(names, shortNames.clone(), mins, maxs, hueChannel, radialChannel, clamped, boundedChannels, bounded, rounds, nominal);
    }

    /**
     * Returns this layout as a cylindrical one, with a hue channel in degrees
     * and a radial channel.
     *
     * @param hueChannel index of the hue channel; its minimum must be 0
     * @param radialChannel index of the radial channel
     * @return a new layout
     * @throws IllegalArgumentException if an index is out of range, the two
     *         are equal, the hue minimum is not 0, or the hue channel clamps
     */
    public ChannelLayout withHue(int hueChannel, int radialChannel) {
        checkIndex(radialChannel);

        if (hueChannel == radialChannel) {
            throw new IllegalArgumentException("Hue and radial channels must differ");
        }

        return cylindrical(hueChannel, radialChannel);
    }

    /**
     * Returns this layout as a cylindrical one with a hue channel in degrees
     * and no radial channel: no channel is the distance from the achromatic
     * axis (HwB's whiteness and blackness are not).
     *
     * @param hueChannel index of the hue channel; its minimum must be 0
     * @return a new layout
     * @throws IllegalArgumentException if the index is out of range, the hue
     *         minimum is not 0, or the hue channel clamps
     */
    public ChannelLayout withHue(int hueChannel) {
        return cylindrical(hueChannel, NONE);
    }

    /**
     * @param hueChannel index of the hue channel
     * @param radialChannel index of the radial channel, or NONE
     * @return a new cylindrical layout
     */
    private ChannelLayout cylindrical(int hueChannel, int radialChannel) {
        checkIndex(hueChannel);

        if (mins[hueChannel] != 0.0) {
            throw new IllegalArgumentException("The hue channel starts at 0");
        }

        if (clamped[hueChannel]) {
            throw new IllegalArgumentException("The hue channel wraps and cannot clamp");
        }

        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, clamped, boundedChannels, bounded, rounds, nominal);
    }

    /**
     * Returns this layout with the given channels clamped to [0, 1] when
     * normalized.
     *
     * @param channels indices of the clamped channels
     * @return a new layout
     * @throws IllegalArgumentException if an index is out of range or
     *         repeated, or names the hue channel
     */
    public ChannelLayout withClamped(int... channels) {
        boolean[] flags = flagsOf(channels);

        if (hueChannel != NONE && flags[hueChannel]) {
            throw new IllegalArgumentException("The hue channel wraps and cannot clamp");
        }

        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, flags, boundedChannels, bounded, rounds, nominal);
    }

    /**
     * Returns this layout with declared per-channel bounds: the given channels
     * are bounded, the others are not.
     *
     * @param channels indices of the bounded channels; may be empty
     * @return a new layout
     * @throws IllegalArgumentException if an index is out of range or
     *         repeated
     */
    public ChannelLayout withBoundedChannels(int... channels) {
        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, clamped, flagsOf(channels), bounded, rounds, nominal);
    }

    /**
     * Returns this layout with a declared bound for the whole space.
     *
     * @param bounded whether the space has a finite gamut to map into
     * @return a new layout
     */
    public ChannelLayout withBounded(boolean bounded) {
        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, clamped, boundedChannels, bounded, rounds, nominal);
    }

    /**
     * Returns this layout with the given channels' ranges declared nominal:
     * the extent of the 8-bit sRGB cube in the space, rounded outward to 4
     * decimals, rather than a range the model defines. The other channels'
     * ranges are defined.
     *
     * @param channels indices of the channels with a nominal range; may be empty
     * @return a new layout
     * @throws IllegalArgumentException if an index is out of range or
     *         repeated
     */
    public ChannelLayout withNominalRanges(int... channels) {
        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, clamped, boundedChannels, bounded, rounds, flagsOf(channels));
    }

    /**
     * Returns this layout with raw values shown rounded to the nearest
     * integer.
     *
     * @return a new layout
     */
    public ChannelLayout withRounding() {
        return new ChannelLayout(names, shortNames, mins, maxs, hueChannel, radialChannel, clamped, boundedChannels, bounded, true, nominal);
    }

    /**
     * Returns the number of channels.
     *
     * @return number of channels
     */
    public int count() {
        return names.length;
    }

    /**
     * Returns the full name of channel i.
     *
     * @param i channel index
     * @return full name of channel i
     */
    public String name(int i) {
        return names[i];
    }

    /**
     * Returns the short name of channel i.
     *
     * @param i channel index
     * @return short name of channel i
     */
    public String shortName(int i) {
        return shortNames[i];
    }

    /**
     * Returns the raw minimum of channel i.
     *
     * @param i channel index
     * @return raw minimum of channel i
     */
    public double min(int i) {
        return mins[i];
    }

    /**
     * Returns the raw maximum of channel i.
     *
     * @param i channel index
     * @return raw maximum of channel i
     */
    public double max(int i) {
        return maxs[i];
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
        requireCylindrical();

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
        return clamped[i];
    }

    /**
     * Returns true if the layout declares per-channel bounds.
     *
     * @return true if the layout declares per-channel bounds
     */
    public boolean declaresChannelBounds() {
        return boundedChannels != null;
    }

    /**
     * Returns the declared bound of channel i.
     *
     * @param i channel index
     * @return the declared bound of channel i
     * @throws IllegalStateException if per-channel bounds are not declared
     */
    public boolean isChannelBounded(int i) {
        if (boundedChannels == null) {
            throw new IllegalStateException("Per-channel bounds are not declared");
        }

        return boundedChannels[i];
    }

    /**
     * Returns true if the layout declares the space's bound.
     *
     * @return true if the layout declares the space's bound
     */
    public boolean declaresBounded() {
        return bounded != null;
    }

    /**
     * Returns the declared bound of the space.
     *
     * @return the declared bound of the space
     * @throws IllegalStateException if the space's bound is not declared
     */
    public boolean isBounded() {
        if (bounded == null) {
            throw new IllegalStateException("The space's bound is not declared");
        }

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
        return nominal[i];
    }

    /**
     * Returns true if raw values are shown rounded to the nearest integer.
     *
     * @return true if raw values are shown rounded to the nearest integer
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

        return Arrays.equals(names, that.names)
            && Arrays.equals(shortNames, that.shortNames)
            && Arrays.equals(mins, that.mins)
            && Arrays.equals(maxs, that.maxs)
            && hueChannel == that.hueChannel
            && radialChannel == that.radialChannel
            && Arrays.equals(clamped, that.clamped)
            && Arrays.equals(boundedChannels, that.boundedChannels)
            && (bounded == null ? that.bounded == null : bounded.equals(that.bounded))
            && rounds == that.rounds
            && Arrays.equals(nominal, that.nominal);
    }

    @Override
    public int hashCode() {
        int h = Arrays.hashCode(names);
        h = 31 * h + Arrays.hashCode(shortNames);
        h = 31 * h + Arrays.hashCode(mins);
        h = 31 * h + Arrays.hashCode(maxs);
        h = 31 * h + hueChannel;
        h = 31 * h + radialChannel;
        h = 31 * h + Arrays.hashCode(clamped);
        h = 31 * h + Arrays.hashCode(boundedChannels);
        h = 31 * h + (bounded == null ? 0 : bounded.hashCode());

        h = 31 * h + (rounds ? 1 : 0);

        return 31 * h + Arrays.hashCode(nominal);
    }

    @Override
    public String toString() {
        return "ChannelLayout[names=" + Arrays.toString(names)
            + ", shortNames=" + Arrays.toString(shortNames)
            + ", mins=" + Arrays.toString(mins)
            + ", maxs=" + Arrays.toString(maxs)
            + ", hue=" + hueChannel
            + ", radial=" + radialChannel
            + ", clamped=" + Arrays.toString(clamped)
            + ", boundedChannels=" + (boundedChannels == null ? "inherited" : Arrays.toString(boundedChannels))
            + ", bounded=" + (bounded == null ? "inherited" : bounded)
            + ", rounds=" + rounds
            + ", nominal=" + Arrays.toString(nominal) + "]";
    }

    private void checkIndex(int i) {
        if (i < 0 || i >= names.length) {
            throw new IllegalArgumentException("Channel index " + i + " is outside [0, " + names.length + ")");
        }
    }

    private boolean[] flagsOf(int[] channels) {
        if (channels == null) {
            throw new IllegalArgumentException("Channel indices must not be null");
        }

        boolean[] flags = new boolean[names.length];

        for (int i : channels) {
            checkIndex(i);

            if (flags[i]) {
                throw new IllegalArgumentException("Channel index " + i + " is repeated");
            }

            flags[i] = true;
        }

        return flags;
    }

    private void requireCylindrical() {
        if (hueChannel == NONE) {
            throw new IllegalStateException("The layout is not cylindrical");
        }
    }

    /**
     * Extracts an abbreviation by keeping only uppercase letters.
     *
     * @param fullName full channel name (e.g. "Saturation")
     * @return abbreviation (e.g. "S")
     */
    private static String shortOf(String fullName) {
        StringBuilder sb = new StringBuilder();

        for (char c : fullName.toCharArray()) {
            if (Character.isUpperCase(c)) {
                sb.append(c);
            }
        }

        return sb.toString();
    }
}
