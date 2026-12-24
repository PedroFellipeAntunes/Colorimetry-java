package colorimetry.types;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * Polar form of a Lab-like space: lightness, chroma and hue in degrees,
 * computed from the parent's lightness and its two opponent channels.
 *
 * Channels: 0 is the parent's lightness, 1 the chroma (distance from the
 * neutral axis), 2 the hue angle in [0, 360). Every channel starts at 0;
 * lightness and hue are bounded, chroma is not.
 *
 * A subclass gives its name, parent, default parent, channel names and
 * chroma maximum. The lightness range is the parent's, read once at
 * construction. The conversion, scaling and channel layout are fixed here,
 * so every polar form converts the same way.
 */
public abstract class PolarLabSpace extends AbstractColorSpace {
    private static final double FULL_TURN = 360.0;

    /**
     * Creates a polar form whose display name is
     * {@link ColorSpace#nameWithParent(String, ColorSpace, ColorSpace)}.
     *
     * @param name name of the polar form
     * @param parent Lab-like space this polar form derives from
     * @param defaultParent parent for which the name stands alone
     * @param names full channel names: lightness, chroma, hue
     * @param chromaMax chroma maximum
     * @throws IllegalArgumentException if an argument is null or names does
     *         not have 3 elements
     */
    protected PolarLabSpace(String name, LabLike parent, LabLike defaultParent, String[] names, double chromaMax) {
        super(name, parent, defaultParent, LabLike.class, layoutOf(parent, defaultParent, names, chromaMax));
    }

    /**
     * Lightness in the parent's lightness range, bounded when the parent's
     * is; chroma in [0, chromaMax], not bounded; hue in [0, 360), bounded.
     * Lightness has a nominal range when the parent's has; chroma when the
     * parent is the default one, for which chromaMax was measured.
     */
    private static ChannelLayout layoutOf(LabLike parent, LabLike defaultParent, String[] names, double chromaMax) {
        if (parent == null) {
            throw new IllegalArgumentException("Parent must not be null");
        }

        return ChannelLayout.of(names, new double[] {0.0, 0.0, 0.0}, new double[] {parent.componentMax(0), chromaMax, FULL_TURN})
            .withBoundedChannels(parent.isChannelBounded(0) ? new int[] {0, 2} : new int[] {2})
            .withNominalRanges(nominalChannels(parent.isRangeNominal(0), parent == defaultParent))
            .withHue(2, 1);
    }

    /**
     * @param lightness whether lightness has a nominal range
     * @param chroma whether chroma has a nominal range
     * @return the indices of the channels with a nominal range
     */
    private static int[] nominalChannels(boolean lightness, boolean chroma) {
        if (lightness && chroma) {
            return new int[] {0, 1};
        }

        if (lightness) {
            return new int[] {0};
        }

        return chroma ? new int[] {1} : new int[0];
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected final double[] convertToParent(double[] raw) {
        return ColorMath.toCartesian(raw[0], raw[1], ColorMath.wrap(raw[2], FULL_TURN));
    }

    @Override
    protected final double[] convertFromParent(double[] parentRaw) {
        return new double[] {
            parentRaw[0],
            ColorMath.chroma(parentRaw[1], parentRaw[2]),
            ColorMath.hueDegrees(parentRaw[1], parentRaw[2])
        };
    }
}
