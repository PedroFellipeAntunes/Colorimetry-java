package colorimetry.spaces.cam;

/**
 * CIECAM02-UCS (Uniform Color Space) descriptor.
 *
 * Source: Luo, Cui, Li, "Uniform colour spaces based on CIECAM02 colour
 *         appearance model", Color Research &amp; Application, 2006.
 *
 * Applies a compressive transform to CIECAM02 J and M (colorfulness)
 * for improved perceptual uniformity. Stores J' (compressed lightness),
 * a' and b' (Cartesian from compressed colorfulness and hue).
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in CAM02-UCS (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class Cam02Ucs extends CamUcsSpace {
    // Extent of the 8-bit sRGB cube: a' -36.701885 to 48.126090, b' -45.535832 to 41.473024
    private static final double A_MAX = 48.1261;
    private static final double B_MAX = 45.5359;

    public static final Cam02Ucs INSTANCE = new Cam02Ucs();

    private Cam02Ucs() {
        super("CAM02-UCS", Cam02.INSTANCE, A_MAX, B_MAX, true);
    }
}
