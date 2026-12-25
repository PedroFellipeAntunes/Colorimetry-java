package colorimetry.types;

import colorimetry.ChannelRole;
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
 * A subclass gives its name, parent, default parent and channel names.
 * The lightness range is the parent's and the chroma range is the parent's
 * chroma extent ({@link LabLike#chromaExtent()}), read once at
 * construction. The conversion, scaling and channel layout are fixed here,
 * so every polar form converts the same way.
 *
 * The chroma is sqrt(a^2 + b^2) of the parent's opponent channels, so it is
 * 0 on the achromatic axis exactly when both of them are
 * ({@link ColorSpace#isZeroOnAchromaticAxis(int)}): CIE LCh and CIE LCHuv
 * on CIE Lab and CIE Luv (CIE 015), OkLCh on Oklab (Ottosson 2020), and not
 * JzCzHz, whose Jzazbz gives D65 white a chroma.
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
     * @throws IllegalArgumentException if an argument is null or names does
     *         not have 3 elements
     */
    protected PolarLabSpace(String name, LabLike parent, LabLike defaultParent, String[] names) {
        super(name, parent, defaultParent, LabLike.class, layoutOf(parent, names));
    }

    /**
     * Lightness in the parent's lightness range, bounded when the parent's
     * is; chroma in [0, the parent's chroma extent], not bounded; hue in
     * [0, 360), bounded. Lightness has a nominal range when the parent's
     * has; chroma when the parent's opponent channels have, whose extent
     * the parent's chroma extent is, and is 0 on the achromatic axis when
     * both of them are.
     */
    private static ChannelLayout layoutOf(LabLike parent, String[] names) {
        if (parent == null) {
            throw new IllegalArgumentException("Parent must not be null");
        }

        if (names == null || names.length != 3) {
            throw new IllegalArgumentException("A polar form has 3 channel names: lightness, chroma, hue");
        }

        Channel lightness = Channel.of(names[0], 0.0, parent.componentMax(0)).withRole(ChannelRole.LIGHTNESS);
        Channel chroma = Channel.of(names[1], 0.0, parent.chromaExtent()).withRole(ChannelRole.RADIAL);

        lightness = parent.isChannelBounded(0) ? lightness.withBound() : lightness;
        lightness = parent.isRangeNominal(0) ? lightness.withNominalRange() : lightness;
        chroma = parent.isRangeNominal(1) && parent.isRangeNominal(2) ? chroma.withNominalRange() : chroma;
        chroma = parent.isZeroOnAchromaticAxis(1) && parent.isZeroOnAchromaticAxis(2) ? chroma.withZeroOnAchromaticAxis() : chroma;

        return ChannelLayout.of(
            lightness,
            chroma,
            Channel.of(names[2], 0.0, FULL_TURN).withRole(ChannelRole.HUE).withBound());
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
