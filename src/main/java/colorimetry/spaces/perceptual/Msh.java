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
 * The nominal range of M comes from the extent of the sRGB cube in MSH
 * (8 bits per channel): 0 to its maximum, rounded outward to 4 decimals.
 * The saturation angle keeps [0, 180]: that is its domain by definition,
 * not a measured extent.
 */
public final class Msh extends AbstractColorSpace {
    public static final Msh INSTANCE = new Msh(CieLab.INSTANCE);

    private Msh(LabLike parent) {
        // Rejects a null parent with IllegalArgumentException
        super("MSH", parent, CieLab.INSTANCE, LabLike.class, channels(parent == CieLab.INSTANCE));
    }

    /**
     * Creates an instance whose parent is the given Lab space.
     *
     * @param parent the Lab space this MSH derives from
     * @return a new MSH descriptor parented to the given Lab
     * @throws IllegalArgumentException if parent is null
     */
    public static Msh of(LabLike parent) {
        return new Msh(parent);
    }

    // Extent of the 8-bit sRGB cube: magnitude 0 to 143.374050
    private static final double M_MAX = 143.3741;

    /**
     * Magnitude in [0, M_MAX] and saturation in [0, 180], unbounded; hue in [0, 360),
     * bounded. Saturation is the radial channel: the chroma analog, 0 on the
     * L axis (Moreland 2009). Magnitude has a nominal range for the default
     * parent, CIE Lab, for which M_MAX was measured.
     *
     * @param nominal whether the parent is CIE Lab
     * @return the channel layout
     */
    private static ChannelLayout channels(boolean nominal) {
        Channel magnitude = Channel.of("Magnitude", 0.0, M_MAX).withRole(ChannelRole.MAGNITUDE);

        return ChannelLayout.of(false,
            nominal ? magnitude.withNominalRange() : magnitude,
            Channel.of("Saturation", 0.0, 180.0).withRole(ChannelRole.INCLINATION),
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
