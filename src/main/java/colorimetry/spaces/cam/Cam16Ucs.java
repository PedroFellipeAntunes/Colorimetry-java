package colorimetry.spaces.cam;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * CAM16-UCS (Uniform Color Space) descriptor.
 *
 * Source: Li, Li, Wang, Zu, Luo, Cui, 2017.
 *         Applies a compressive transform to CAM16 J and M (colorfulness)
 *         to improve perceptual uniformity for color difference evaluation.
 *
 * Stores J' (compressed lightness), a' and b' (Cartesian from compressed
 * colorfulness M' and hue h).
 */
public final class Cam16Ucs extends CamUcsSpace {
    public static final Cam16Ucs INSTANCE = new Cam16Ucs();

    // ===== METADATA =====

    // UCS compression constants
    private static final double C1 = 0.007;
    private static final double C2 = 0.0228;

    private Cam16Ucs() {
        super("CAM16 UCS", Cam16.INSTANCE);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double jPrime = raw[0];
        double aPrime = raw[1];
        double bPrime = raw[2];

        // J' → J: invert compressive lightness
        double J = jPrime / (1.0 + 100.0 * C1 - C1 * jPrime);

        // Recover M' and h from Cartesian a', b'
        double mPrime = ColorMath.chroma(aPrime, bPrime);
        double hDeg = ColorMath.hueDegrees(aPrime, bPrime);

        // M' → M: invert compressive colorfulness
        double M = mPrime / (1.0 + 100.0 * C2 - C2 * mPrime);

        // M → C: colorfulness to chroma via FL
        double C = M / Math.pow(Cam16.fl(), 0.25);

        return new double[] {J, C, hDeg};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double J = parentRaw[0];
        double chroma = parentRaw[1];
        double hDeg = parentRaw[2];

        // J → J': compressive lightness
        double jPrime = (1.0 + 100.0 * C1) * J / (1.0 + C1 * J);

        // C → M: chroma to colorfulness via FL
        double M = chroma * Math.pow(Cam16.fl(), 0.25);

        // M → M': compressive colorfulness
        double mPrime = (1.0 + 100.0 * C2) * M / (1.0 + C2 * M);

        // M', h → Cartesian a', b'
        return ColorMath.toCartesian(jPrime, mPrime, ColorSpace.wrap(hDeg, 360.0));
    }

    // ===== COLORSPACE OVERRIDES =====

}