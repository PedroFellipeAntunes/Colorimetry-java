package colorimetry.harmony;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.Harmony;
import colorimetry.MappingMode;
import colorimetry.Preconditions;
import colorimetry.engine.ColorConverter;
import colorimetry.math.ColorMath;

/**
 * Base of the harmonies: holds the native space, the display name and the
 * members, builds the members in the native space, and converts to and
 * from it, so a subclass only passes its members to the constructor.
 *
 * Each member is a hue offset in degrees and a lightness mix in [-1, 1].
 * The offset is added to the hue, wrapped into the hue channel's range; an
 * offset of 0 keeps the hue as it is. A negative mix moves the lightness
 * toward the channel's minimum, min + (L - min) * (1 + mix); a positive mix
 * moves it toward the maximum, L + mix * (max - L); a mix of 0 keeps it.
 * Every other channel, the chroma among them, is kept. The first member
 * has offset 0 and mix 0: it is the color itself.
 *
 * The hue and lightness channels are found by their roles
 * ({@link ChannelRole#HUE}, and {@link ChannelRole#LIGHTNESS} or
 * {@link ChannelRole#VALUE}), not by index, so any space with both can be
 * the native space.
 */
public abstract class AbstractHarmony implements Harmony {
    private final ColorSpace nativeSpace;
    private final String displayName;
    private final double[] hueOffsets;
    private final double[] lightnessMixes;
    private final int hue;
    private final int lightness;

    /**
     * @param nativeSpace space the members are built in
     * @param displayName name of the harmony
     * @param hueOffsets hue offset of each member, in degrees
     * @param lightnessMixes lightness mix of each member, in [-1, 1]
     * @throws IllegalArgumentException if the native space has no hue channel
     *         or no lightness channel, the arrays differ in length or are
     *         empty, an offset is not finite, a mix is outside [-1, 1], or
     *         the first member has an offset or a mix other than 0
     */
    protected AbstractHarmony(ColorSpace nativeSpace, String displayName, double[] hueOffsets, double[] lightnessMixes) {
        this.nativeSpace = nativeSpace;
        this.displayName = displayName;
        this.hueOffsets = hueOffsets.clone();
        this.lightnessMixes = lightnessMixes.clone();
        this.hue = channelWithRole(nativeSpace, ChannelRole.HUE, ChannelRole.HUE);
        this.lightness = channelWithRole(nativeSpace, ChannelRole.LIGHTNESS, ChannelRole.VALUE);

        if (hue < 0 || lightness < 0) {
            throw new IllegalArgumentException(displayName + ": native space " + nativeSpace.displayName() + " has no hue channel and lightness or value channel");
        }

        if (hueOffsets.length == 0 || hueOffsets.length != lightnessMixes.length) {
            throw new IllegalArgumentException(displayName + ": needs as many hue offsets as lightness mixes, at least one");
        }

        for (int i = 0; i < hueOffsets.length; i++) {
            if (!Double.isFinite(hueOffsets[i]) || !(lightnessMixes[i] >= -1.0 && lightnessMixes[i] <= 1.0)) {
                throw new IllegalArgumentException(displayName + ": member " + i + " needs a finite hue offset and a lightness mix in [-1, 1]");
            }
        }

        if (hueOffsets[0] != 0.0 || lightnessMixes[0] != 0.0) {
            throw new IllegalArgumentException(displayName + ": the first member is the color itself, with hue offset 0 and lightness mix 0");
        }
    }

    @Override
    public ColorSpace nativeSpace() {
        return nativeSpace;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    /**
     * @return number of members, the color itself included
     */
    public int memberCount() {
        return hueOffsets.length;
    }

    /**
     * @param i member index
     * @return hue offset of member i, in degrees
     * @throws IndexOutOfBoundsException if i is not a member index
     */
    public double hueOffset(int i) {
        return hueOffsets[Preconditions.checkIndex(i, hueOffsets.length)];
    }

    /**
     * @param i member index
     * @return lightness mix of member i, in [-1, 1]
     * @throws IndexOutOfBoundsException if i is not a member index
     */
    public double lightnessMix(int i) {
        return lightnessMixes[Preconditions.checkIndex(i, lightnessMixes.length)];
    }

    @Override
    public double[][] harmonyNative(double[] raw) {
        double[][] members = new double[hueOffsets.length][];
        double hueMax = nativeSpace.componentMax(hue);
        double min = nativeSpace.componentMin(lightness);
        double max = nativeSpace.componentMax(lightness);

        for (int i = 0; i < members.length; i++) {
            double[] member = raw.clone();
            double offset = hueOffsets[i];
            double mix = lightnessMixes[i];
            double l = raw[lightness];

            if (offset != 0.0) {
                member[hue] = ColorMath.wrap(raw[hue] + offset, hueMax);
            }

            if (mix < 0.0) {
                member[lightness] = min + (l - min) * (1.0 + mix);
            } else if (mix > 0.0) {
                member[lightness] = l + mix * (max - l);
            }

            members[i] = member;
        }

        return members;
    }

    /**
     * Builds the members of a color in any space: converts it to the native
     * space with {@link ColorConverter#convertRaw(ColorSpace, ColorSpace, double[])},
     * builds the members there, and converts each member but the first back
     * with the mapping mode. The first member is a copy of the input.
     *
     * @param space color space of the input values
     * @param raw values in the input space's raw units
     * @param mapping how a member outside the input space's gamut is brought
     *        into it
     * @return the members in the input space's raw units
     * @throws IllegalArgumentException if space, raw or mapping is null, or
     *         raw does not hold one value per channel of space
     */
    @Override
    public double[][] harmony(ColorSpace space, double[] raw, MappingMode mapping) {
        Preconditions.requireNonNull(space, "space");
        Preconditions.requireLength(raw, space.componentCount(), "raw");
        Preconditions.requireNonNull(mapping, "mapping");

        double[] converted = ColorConverter.convertRawUnchecked(space, nativeSpace, raw);
        double[][] members = harmonyNative(converted);
        members[0] = raw.clone();

        for (int i = 1; i < members.length; i++) {
            members[i] = mapping.map(nativeSpace, space, members[i]);
        }

        return members;
    }

    /**
     * @param space a color space
     * @param role a channel role
     * @param alternative another channel role
     * @return index of the first channel with either role, or -1
     */
    private static int channelWithRole(ColorSpace space, ChannelRole role, ChannelRole alternative) {
        for (int i = 0; i < space.componentCount(); i++) {
            ChannelRole r = space.channelRole(i);

            if (r == role || r == alternative) {
                return i;
            }
        }

        return -1;
    }
}
