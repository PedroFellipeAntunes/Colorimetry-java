package colorimetry.spaces.cam;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

/**
 * CIECAM02-UCS (Uniform Color Space) descriptor.
 *
 * Source: Luo, Cui, Li, "Uniform colour spaces based on CIECAM02 colour
 *         appearance model", Color Research &amp; Application, 2006.
 *
 * Applies a compressive transform to CIECAM02 J and M (colorfulness)
 * for improved perceptual uniformity. Stores J' (compressed lightness),
 * a' and b' (Cartesian from compressed colorfulness and hue).
 */
public final class Cam02Ucs extends CamUcsSpace {
    public static final Cam02Ucs INSTANCE = new Cam02Ucs();

    // ===== METADATA =====

    // UCS compression constants (same form as CAM16-UCS)
    private static final double KL = 1.0;
    private static final double C1 = 0.007;
    private static final double C2 = 0.0228;

    private Cam02Ucs() {
        super("CAM02 UCS", Cam02.INSTANCE);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double jPrime = raw[0];
        double aPrime = raw[1];
        double bPrime = raw[2];

        // J' → J
        double J = jPrime / (1.0 + 100.0 * C1 - C1 * jPrime) / KL;

        // Recover M' and h from Cartesian
        double mPrime = ColorMath.chroma(aPrime, bPrime);
        double hDeg = ColorMath.hueDegrees(aPrime, bPrime);

        // M' → M → C
        double M = mPrime / (1.0 + 100.0 * C2 - C2 * mPrime);
        double C = M / Math.pow(Cam02.fl(), 0.25);

        return new double[] {J, C, hDeg};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double J = parentRaw[0];
        double chroma = parentRaw[1];
        double hDeg = parentRaw[2];

        // J → J'
        double jPrime = (1.0 + 100.0 * C1) * J * KL / (1.0 + C1 * J * KL);

        // C → M → M'
        double M = chroma * Math.pow(Cam02.fl(), 0.25);
        double mPrime = (1.0 + 100.0 * C2) * M / (1.0 + C2 * M);

        // Cartesian
        return ColorMath.toCartesian(jPrime, mPrime, ColorSpace.wrap(hDeg, 360.0));
    }

    // ===== COLORSPACE OVERRIDES =====

}