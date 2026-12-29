package colorimetry.metric;

import colorimetry.spaces.perceptual.JzAzBz;

/**
 * Delta Ez color difference of Jzazbz.
 *
 * Formula: sqrt(dJz^2 + dCz^2 + dHz^2), with Cz = sqrt(az^2 + bz^2),
 * hz = arctan(bz / az) and dHz = 2 sqrt(Cz1 Cz2) sin(dhz / 2)
 *
 * Source: M. Safdar, G. Cui, Y. J. Kim, M. R. Luo, "Perceptually uniform
 *         color space for image signals including high dynamic range and
 *         wide gamut", Optics Express 25(13), 15131-15151, 2017,
 *         equations (13), (14) and (15).
 *
 * Native space: Jzazbz. Symmetric: dHz uses both chromas and the sine of
 * half the hue difference, whose square does not depend on the order.
 */
public final class DeltaEz extends AbstractDistanceMetric {
    public static final DeltaEz INSTANCE = new DeltaEz();

    private DeltaEz() {
        super(JzAzBz.INSTANCE, "ΔEz", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        double c1 = Math.hypot(a[1], a[2]);
        double c2 = Math.hypot(b[1], b[2]);
        double deltaJ = a[0] - b[0];
        double deltaC = c1 - c2;
        double deltaHue = Math.atan2(a[2], a[1]) - Math.atan2(b[2], b[1]);
        double deltaH = 2.0 * Math.sqrt(c1 * c2) * Math.sin(deltaHue / 2.0);

        return Math.sqrt(deltaJ * deltaJ + deltaC * deltaC + deltaH * deltaH);
    }
}
