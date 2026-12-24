package colorimetry.spaces.cam;

/**
 * CAM16-UCS (Uniform Color Space) descriptor.
 *
 * Source: Li, Li, Wang, Xu, Luo, Cui, Melgosa, Brill, Pointer, 2017 (see Cam16).
 *         Applies a compressive transform to CAM16 J and M (colorfulness)
 *         to improve perceptual uniformity for color difference evaluation.
 *
 * Stores J' (compressed lightness), a' and b' (Cartesian from compressed
 * colorfulness M' and hue h).
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in CAM16-UCS (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class Cam16Ucs extends CamUcsSpace {
    // Extent of the 8-bit sRGB cube: a' -40.416020 to 50.015894, b' -43.952697 to 38.573745
    private static final double A_MAX = 50.0159;
    private static final double B_MAX = 43.9527;

    public static final Cam16Ucs INSTANCE = new Cam16Ucs();

    private Cam16Ucs() {
        super("CAM16-UCS", Cam16.INSTANCE, A_MAX, B_MAX, true);
    }
}
