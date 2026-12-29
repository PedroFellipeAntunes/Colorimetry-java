package colorimetry.types;

import colorimetry.ChannelRole;
import colorimetry.Preconditions;

import java.util.Arrays;

/**
 * The channels of a color space, one {@link Channel} per channel.
 *
 * Immutable. Built with {@link #of(Channel...)}; the channels are copied in
 * and never handed out as an array.
 *
 * Every layout declares each channel's bound, and the space is bounded when
 * every channel is: nothing is inherited from the parent. Each channel has
 * a {@link ChannelRole}; the
 * hue and radial channel queries derive from the roles. Rounding is the
 * same for every channel, since {@code formatRaw} takes no channel index.
 *
 * A layout can declare that its box lies within its parent's box
 * ({@link #withBoxWithinParentBounds()}): a fact of the model, true for
 * every parent the space accepts.
 *
 * Roles are checked when the layout is built: each role other than
 * {@link ChannelRole#NONE} is held by at most one channel; at most one
 * channel is radial ({@link ChannelRole#isRadial()}), it starts at 0 and
 * needs a hue; a {@link ChannelRole#SATURATION} needs exactly one
 * {@link ChannelRole#LIGHTNESS} or {@link ChannelRole#VALUE}; whiteness
 * and blackness come together, with equal ranges, and need a hue; the hue
 * starts at 0; a channel declared 0 on the achromatic axis
 * ({@link Channel#withZeroOnAchromaticAxis()}) is radial or has no role.
 */
public final class ChannelLayout {
    private static final int NONE = -1;

    private final Channel[] channels;

    // Whether every channel is bounded: derived from the channels
    private final boolean bounded;
    private final boolean rounds;

    // Index of the channel holding each role, by ordinal, or NONE: derived from the channels' roles
    private final int[] roleIndex;

    // Index of the radial channel, whichever radial role it holds, or NONE: derived from the roles
    private final int radialIndex;

    // Whether every value within the bounds converts to a value within the parent's bounds: declared
    private final boolean boxWithinParentBounds;

    private ChannelLayout(Channel[] channels, boolean bounded, boolean rounds, int[] roleIndex, int radialIndex, boolean boxWithinParentBounds) {
        this.channels = channels;
        this.bounded = bounded;
        this.rounds = rounds;
        this.roleIndex = roleIndex;
        this.radialIndex = radialIndex;
        this.boxWithinParentBounds = boxWithinParentBounds;
    }

    /**
     * Creates a layout from its channels. The space is bounded when every
     * channel is.
     *
     * @param channels the channels, in order
     * @return a new layout
     * @throws IllegalArgumentException if the channels or one of them is
     *         null, there are none, the roles break a rule of this class,
     *         or the channels round differently
     */
    public static ChannelLayout of(Channel... channels) {
        Preconditions.requireNonNull(channels, "channels");

        if (channels.length == 0) {
            throw new IllegalArgumentException("A layout has at least one channel");
        }

        int[] roleIndex = new int[ChannelRole.values().length];
        int radial = NONE;
        boolean bounded = true;

        Arrays.fill(roleIndex, NONE);

        for (int i = 0; i < channels.length; i++) {
            Channel channel = channels[i];

            Preconditions.requireNonNull(channel, "channel " + i);

            ChannelRole role = channel.role();

            if (role != ChannelRole.NONE) {
                if (roleIndex[role.ordinal()] != NONE) {
                    throw new IllegalArgumentException("A layout has at most one channel with the role " + role);
                }

                roleIndex[role.ordinal()] = i;
            }

            if (role.isRadial()) {
                if (radial != NONE) {
                    throw new IllegalArgumentException("A layout has at most one radial channel");
                }

                if (channel.min() != 0.0) {
                    throw new IllegalArgumentException("The radial channel starts at 0, on the achromatic axis");
                }

                radial = i;
            }

            if (channel.isZeroOnAchromaticAxis() && role != ChannelRole.NONE && !role.isRadial()) {
                throw new IllegalArgumentException("A channel 0 on the achromatic axis is radial or has no role: " + channel.name());
            }

            bounded &= channel.isBounded();

            if (channel.isRounded() != channels[0].isRounded()) {
                throw new IllegalArgumentException("Every channel rounds or none does");
            }
        }

        checkRoles(channels, roleIndex, radial);

        return new ChannelLayout(channels.clone(), bounded, channels[0].isRounded(), roleIndex, radial, false);
    }

    /**
     * Returns this layout declaring that its box lies within the parent's
     * box: every value within the bounds of a space with this layout
     * converts, through toParent, to a value within the parent's bounds,
     * whatever parent the space accepts. Declare it only where it holds by
     * the model's construction or its source, and say why in the space's
     * class description. With it, the space's gamut stops at its own box
     * when the parent's box is the parent's gamut (see
     * {@link colorimetry.ColorSpace#isBoxWithinParentGamut()}).
     *
     * @return a new layout with the same channels and the declaration
     */
    public ChannelLayout withBoxWithinParentBounds() {
        return new ChannelLayout(channels, bounded, rounds, roleIndex, radialIndex, true);
    }

    /**
     * Checks the rules that involve more than one channel.
     *
     * @param channels the channels
     * @param roleIndex index of the channel holding each role, or NONE
     * @param radial index of the radial channel, or NONE
     * @throws IllegalArgumentException if a rule is broken
     */
    private static void checkRoles(Channel[] channels, int[] roleIndex, int radial) {
        int hue = roleIndex[ChannelRole.HUE.ordinal()];
        int lightness = roleIndex[ChannelRole.LIGHTNESS.ordinal()];
        int value = roleIndex[ChannelRole.VALUE.ordinal()];
        int whiteness = roleIndex[ChannelRole.WHITENESS.ordinal()];
        int blackness = roleIndex[ChannelRole.BLACKNESS.ordinal()];

        if (hue != NONE && channels[hue].min() != 0.0) {
            throw new IllegalArgumentException("The hue channel starts at 0");
        }

        if (radial != NONE && hue == NONE) {
            throw new IllegalArgumentException("A radial channel needs a hue channel");
        }

        if (roleIndex[ChannelRole.SATURATION.ordinal()] != NONE && (lightness == NONE) == (value == NONE)) {
            throw new IllegalArgumentException("A saturation needs exactly one lightness or value channel");
        }

        if ((whiteness == NONE) != (blackness == NONE)) {
            throw new IllegalArgumentException("Whiteness and blackness come together");
        }

        if (whiteness != NONE) {
            if (hue == NONE) {
                throw new IllegalArgumentException("Whiteness and blackness need a hue channel");
            }

            if (channels[whiteness].min() != channels[blackness].min() || channels[whiteness].max() != channels[blackness].max()) {
                throw new IllegalArgumentException("Whiteness and blackness have equal ranges");
            }
        }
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
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public Channel channel(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)];
    }

    /**
     * Returns the full name of channel i.
     *
     * @param i channel index
     * @return full name of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public String name(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].name();
    }

    /**
     * Returns the short name of channel i.
     *
     * @param i channel index
     * @return short name of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public String shortName(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].shortName();
    }

    /**
     * Returns the raw minimum of channel i.
     *
     * @param i channel index
     * @return raw minimum of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public double min(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].min();
    }

    /**
     * Returns the raw maximum of channel i.
     *
     * @param i channel index
     * @return raw maximum of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public double max(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].max();
    }

    /**
     * Returns the role of channel i.
     *
     * @param i channel index
     * @return role of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public ChannelRole role(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].role();
    }

    /**
     * Returns the index of the channel with a role.
     *
     * @param role a role other than {@link ChannelRole#NONE}
     * @return index of the channel with the role, or -1 if none has it
     * @throws IllegalArgumentException if the role is null or NONE
     */
    public int channelWithRole(ChannelRole role) {
        if (role == null || role == ChannelRole.NONE) {
            throw new IllegalArgumentException("Role must be one a single channel holds");
        }

        return roleIndex[role.ordinal()];
    }

    /**
     * Returns true if a channel is the hue.
     *
     * @return true if the layout has a hue channel
     */
    public boolean isCylindrical() {
        return roleIndex[ChannelRole.HUE.ordinal()] != NONE;
    }

    /**
     * Returns the index of the hue channel.
     *
     * @return index of the hue channel
     * @throws IllegalStateException if the layout is not cylindrical
     */
    public int hueChannel() {
        if (!isCylindrical()) {
            throw new IllegalStateException("The layout is not cylindrical");
        }

        return roleIndex[ChannelRole.HUE.ordinal()];
    }

    /**
     * Returns true if a channel has a radial role
     * ({@link ChannelRole#isRadial()}).
     *
     * @return true if the layout has a radial channel
     */
    public boolean hasRadialChannel() {
        return radialIndex != NONE;
    }

    /**
     * Returns the index of the radial channel.
     *
     * @return index of the radial channel
     * @throws IllegalStateException if the layout has no radial channel
     */
    public int radialChannel() {
        if (radialIndex == NONE) {
            throw new IllegalStateException("The layout has no radial channel");
        }

        return radialIndex;
    }

    /**
     * Returns true if channel i is limited to its range.
     *
     * @param i channel index
     * @return true if channel i is bounded
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public boolean isChannelBounded(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].isBounded();
    }

    /**
     * Returns true if the space has a finite gamut to map into: every
     * channel is bounded.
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
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public boolean isRangeNominal(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].isRangeNominal();
    }

    /**
     * Returns true if channel i is 0 for every color neutral to the space's
     * white, by the model's definition
     * ({@link Channel#withZeroOnAchromaticAxis()}).
     *
     * @param i channel index
     * @return true if channel i is declared 0 on the achromatic axis
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    public boolean isZeroOnAchromaticAxis(int i) {
        return channels[Preconditions.checkIndex(i, channels.length)].isZeroOnAchromaticAxis();
    }

    /**
     * Returns true if the layout declares that its box lies within the
     * parent's box ({@link #withBoxWithinParentBounds()}).
     *
     * @return true if declared
     */
    public boolean isBoxWithinParentBounds() {
        return boxWithinParentBounds;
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

        return boxWithinParentBounds == that.boxWithinParentBounds && Arrays.equals(channels, that.channels);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(channels) + Boolean.hashCode(boxWithinParentBounds);
    }

    @Override
    public String toString() {
        return "ChannelLayout[bounded=" + bounded + ", boxWithinParentBounds=" + boxWithinParentBounds + ", channels=" + Arrays.toString(channels) + "]";
    }
}
