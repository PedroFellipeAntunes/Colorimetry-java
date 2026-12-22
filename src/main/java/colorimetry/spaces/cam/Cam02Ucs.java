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
 */
public final class Cam02Ucs extends CamUcsSpace {
    public static final Cam02Ucs INSTANCE = new Cam02Ucs();

    private Cam02Ucs() {
        super("CAM02 UCS", Cam02.INSTANCE);
    }
}
