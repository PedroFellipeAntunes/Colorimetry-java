package colorimetry.spaces.perceptual;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * JzCzHz color space descriptor. Polar (cylindrical) form of JzAzBz.
 *
 * Source: Safdar, Cui, Kim and Luo (2017). Jz is lightness, Cz is chroma (distance
 *         from neutral axis), Hz is hue angle in degrees.
 *
 * The range of chroma is the parent's chroma extent: for JzAzBz, the
 * extent of the sRGB cube (8 bits per channel), 0 to its maximum, rounded
 * outward to 4 decimals.
 */
public final class JzCzHz extends PolarLabSpace {

    public static final JzCzHz INSTANCE = new JzCzHz(JzAzBz.INSTANCE);

    private JzCzHz(LabLike parent) {
        super("JzCzHz", parent, JzAzBz.INSTANCE, new String[] {"Jz", "Chroma", "Hue"});
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's, and the chroma range the parent's
     * chroma extent.
     *
     * @param parent the Lab-like space this JzCzHz derives from
     * @return a new JzCzHz descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static JzCzHz of(LabLike parent) {
        return new JzCzHz(parent);
    }
}
