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
 */
public final class Cam16Ucs extends CamUcsSpace {
    public static final Cam16Ucs INSTANCE = new Cam16Ucs();

    private Cam16Ucs() {
        super("CAM16 UCS", Cam16.INSTANCE);
    }
}
