package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.cie.CieLab;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;

/**
 * MSH color space descriptor. Spherical coordinates of a Lab space.
 *
 * Source: Moreland, "Diverging Color Maps for Scientific Visualization",
 *         ISVC 2009. DOI: 10.1007/978-3-642-10520-3_9.
 *
 * M (magnitude) is the distance from the origin in Lab space,
 * s (saturation angle) is the inclination from the L axis,
 * h (hue) is the azimuth in the ab plane.
 *
 * The range of M is the parent's magnitude extent: for CIE Lab, the extent
 * of the sRGB cube (8 bits per channel), 0 to its maximum, rounded outward
 * to 4 decimals.
 * The saturation angle is [0, 90] by definition: s = arccos(L / M), and
 * L is not negative for any color, so s is at most 90 degrees. The range
 * is the same for every parent and is not a measured extent. A value
 * above 90 has a negative L and is not a color; it still converts, as the
 * channel is unbounded.
 *
 * The saturation angle is 0 on the achromatic axis when the parent's two
 * opponent channels are: Moreland gives s = 0 when a = b = 0.
 */
public final class Msh extends AbstractColorSpace {
    public static final Msh INSTANCE = new Msh(CieLab.INSTANCE);

    private Msh(LabLike parent) {
        super("MSH", parent, CieLab.INSTANCE, LabLike.class, channels(parent));
    }

    /**
     * Creates an instance whose parent is the given Lab space.
     *
     * The magnitude range is the parent's magnitude extent.
     *
     * @param parent the Lab space this MSH derives from
     * @return a new MSH descriptor parented to the given Lab
     * @throws IllegalArgumentException if parent is null
     */
    public static Msh of(LabLike parent) {
        return new Msh(parent);
    }

    /**
     * Magnitude in [0, the parent's magnitude extent] and saturation in
     * [0, 90], unbounded; hue in [0, 360), bounded. Saturation is the
     * inclination from the L axis, the chroma analog (Moreland 2009).
     * Magnitude has a nominal range when the parent's channels have, whose
     * extent the parent's magnitude extent is.
     *
     * @param parent the Lab space this MSH derives from
     * @return the channel layout
     * @throws IllegalArgumentException if parent is null
     */
    private static ChannelLayout channels(LabLike parent) {
        if (parent == null) {
            throw new IllegalArgumentException("Parent must not be null");
        }

        boolean nominal = parent.isRangeNominal(1) && parent.isRangeNominal(2);
        Channel magnitude = Channel.of("Magnitude", 0.0, parent.magnitudeExtent()).withRole(ChannelRole.MAGNITUDE);
        Channel saturation = Channel.of("Saturation", 0.0, 90.0).withRole(ChannelRole.RADIAL);
        boolean neutralZero = parent.isZeroOnAchromaticAxis(1) && parent.isZeroOnAchromaticAxis(2);

        return ChannelLayout.of(
            nominal ? magnitude.withNominalRange() : magnitude,
            neutralZero ? saturation.withZeroOnAchromaticAxis() : saturation,
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound());
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double M = raw[0];
        double s = Math.toRadians(raw[1]);
        double h = Math.toRadians(ColorMath.wrap(raw[2], 360.0));

        double L = M * Math.cos(s);
        double a = M * Math.sin(s) * Math.cos(h);
        double b = M * Math.sin(s) * Math.sin(h);

        return new double[] {L, a, b};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double M = Math.sqrt(L * L + a * a + b * b);
        double s = (M == 0.0) ? 0.0 : Math.toDegrees(Math.acos(ColorMath.clamp(L / M, -1.0, 1.0)));
        double h = ColorMath.hueDegrees(a, b);

        return new double[] {M, s, h};
    }
}
