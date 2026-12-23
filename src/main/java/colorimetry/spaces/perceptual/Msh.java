package colorimetry.spaces.perceptual;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.spaces.cie.CieLab;
import colorimetry.types.AbstractColorSpace;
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
 */
public final class Msh extends AbstractColorSpace {
    public static final Msh INSTANCE = new Msh(CieLab.INSTANCE);

    private Msh(LabLike parent) {
        // Rejects a null parent with IllegalArgumentException
        super("MSH", parent, CieLab.INSTANCE, LabLike.class, channels());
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

    /**
     * Magnitude and saturation in [0, 180], unbounded; hue in [0, 360),
     * bounded. Saturation is the radial channel: the chroma analog, 0 on the
     * L axis (Moreland 2009).
     */
    private static ChannelLayout channels() {
        return ChannelLayout.of(new String[] {"Magnitude", "Saturation", "Hue"}, new double[] {0.0, 0.0, 0.0}, new double[] {180.0, 180.0, 360.0})
            .withBoundedChannels(2)
            .withHue(2, 1);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double M = raw[0];
        double s = Math.toRadians(raw[1]);
        double h = Math.toRadians(ColorSpace.wrap(raw[2], 360.0));

        double L = M * Math.cos(s);
        double a = M * Math.sin(s) * Math.cos(h);
        double b = M * Math.sin(s) * Math.sin(h);

        return new double[] {L, a, b};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double L = parentRaw[0];
        double a = parentRaw[1];
        double b = parentRaw[2];

        double M = Math.sqrt(L * L + a * a + b * b);
        double s = (M == 0.0) ? 0.0 : Math.toDegrees(Math.acos(ColorSpace.clamp(L / M, -1.0, 1.0)));
        double h = ColorMath.hueDegrees(a, b);

        return new double[] {M, s, h};
    }
}
