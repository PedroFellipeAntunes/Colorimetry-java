package colorimetry.types;

import colorimetry.ChannelRole;

import java.util.Objects;

/**
 * One channel of a color space: its name, short name, raw range, role,
 * and whether it clamps when normalized, is bounded, has a nominal range
 * and is shown rounded.
 *
 * Immutable. Built with {@link #of(String, double, double)} and the
 * {@code with...} methods, each of which returns a new channel.
 *
 * A bounded channel is limited to its range: values outside it are out of
 * gamut. A nominal range is the extent of the 8-bit sRGB cube in the
 * space, rounded outward, rather than a range the model defines; values
 * outside it are valid colors, so a nominal channel is never bounded.
 */
public final class Channel {
    private final String name;
    private final String shortName;
    private final double min;
    private final double max;
    private final ChannelRole role;
    private final boolean clamped;
    private final boolean bounded;
    private final boolean nominal;
    private final boolean rounded;

    private Channel(String name, String shortName, double min, double max, ChannelRole role, boolean clamped, boolean bounded, boolean nominal, boolean rounded) {
        this.name = name;
        this.shortName = shortName;
        this.min = min;
        this.max = max;
        this.role = role;
        this.clamped = clamped;
        this.bounded = bounded;
        this.nominal = nominal;
        this.rounded = rounded;
    }

    /**
     * Creates a channel from its name and raw range. The short name is the
     * uppercase letters of the name; the role is {@link ChannelRole#NONE};
     * the channel does not clamp, is not bounded, has a defined range and is
     * not rounded.
     *
     * @param name full channel name
     * @param min raw minimum
     * @param max raw maximum
     * @return a new channel
     * @throws IllegalArgumentException if the name is null, a limit is not
     *         finite, or the minimum is above the maximum
     */
    public static Channel of(String name, double min, double max) {
        if (name == null) {
            throw new IllegalArgumentException("Channel name must not be null");
        }

        if (!Double.isFinite(min) || !Double.isFinite(max)) {
            throw new IllegalArgumentException("Channel " + name + " range must be finite");
        }

        if (min > max) {
            throw new IllegalArgumentException("Channel " + name + " minimum is above its maximum");
        }

        return new Channel(name, shortOf(name), min, max, ChannelRole.NONE, false, false, false, false);
    }

    /**
     * Returns this channel with an explicit short name, for channels whose
     * short name is not the uppercase letters of the name.
     *
     * @param shortName short channel name
     * @return a new channel
     * @throws IllegalArgumentException if the short name is null
     */
    public Channel withShortName(String shortName) {
        if (shortName == null) {
            throw new IllegalArgumentException("Short name must not be null");
        }

        return new Channel(name, shortName, min, max, role, clamped, bounded, nominal, rounded);
    }

    /**
     * Returns this channel with a role. A hue starts at 0 and does not
     * clamp; the layout checks both.
     *
     * @param role role of the channel
     * @return a new channel
     * @throws IllegalArgumentException if the role is null
     */
    public Channel withRole(ChannelRole role) {
        if (role == null) {
            throw new IllegalArgumentException("Role must not be null");
        }

        return new Channel(name, shortName, min, max, role, clamped, bounded, nominal, rounded);
    }

    /**
     * Returns this channel clamped to [0, 1] when normalized.
     *
     * @return a new channel
     */
    public Channel withClamping() {
        return new Channel(name, shortName, min, max, role, true, bounded, nominal, rounded);
    }

    /**
     * Returns this channel bounded: limited to its range.
     *
     * @return a new channel
     * @throws IllegalStateException if the channel has a nominal range
     */
    public Channel withBound() {
        if (nominal) {
            throw new IllegalStateException("A channel with a nominal range is not bounded: " + name);
        }

        return new Channel(name, shortName, min, max, role, clamped, true, nominal, rounded);
    }

    /**
     * Returns this channel with a nominal range: the extent of the 8-bit
     * sRGB cube in the space, rounded outward to 4 decimals.
     *
     * @return a new channel
     * @throws IllegalStateException if the channel is bounded
     */
    public Channel withNominalRange() {
        if (bounded) {
            throw new IllegalStateException("A bounded channel has no nominal range: " + name);
        }

        return new Channel(name, shortName, min, max, role, clamped, bounded, true, rounded);
    }

    /**
     * Returns this channel with raw values shown rounded to the nearest
     * integer.
     *
     * @return a new channel
     */
    public Channel withRounding() {
        return new Channel(name, shortName, min, max, role, clamped, bounded, nominal, true);
    }

    /**
     * @return full channel name
     */
    public String name() {
        return name;
    }

    /**
     * @return short channel name
     */
    public String shortName() {
        return shortName;
    }

    /**
     * @return raw minimum
     */
    public double min() {
        return min;
    }

    /**
     * @return raw maximum
     */
    public double max() {
        return max;
    }

    /**
     * @return role of the channel
     */
    public ChannelRole role() {
        return role;
    }

    /**
     * @return true if the channel clamps to [0, 1] when normalized
     */
    public boolean isClamped() {
        return clamped;
    }

    /**
     * @return true if the channel is limited to its range
     */
    public boolean isBounded() {
        return bounded;
    }

    /**
     * @return true if the range is the measured extent of the 8-bit sRGB
     *         cube, not a range the model defines
     */
    public boolean isRangeNominal() {
        return nominal;
    }

    /**
     * @return true if raw values are shown rounded to the nearest integer
     */
    public boolean isRounded() {
        return rounded;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof Channel)) {
            return false;
        }

        Channel that = (Channel) other;

        return name.equals(that.name)
            && shortName.equals(that.shortName)
            && Double.compare(min, that.min) == 0
            && Double.compare(max, that.max) == 0
            && role == that.role
            && clamped == that.clamped
            && bounded == that.bounded
            && nominal == that.nominal
            && rounded == that.rounded;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, shortName, min, max, role, clamped, bounded, nominal, rounded);
    }

    @Override
    public String toString() {
        return "Channel[" + name + " (" + shortName + "), " + min + " to " + max
            + ", role=" + role
            + ", clamped=" + clamped
            + ", bounded=" + bounded
            + ", nominal=" + nominal
            + ", rounded=" + rounded + "]";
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
