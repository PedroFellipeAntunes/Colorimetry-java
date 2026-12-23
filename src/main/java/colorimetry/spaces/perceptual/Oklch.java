package colorimetry.spaces.perceptual;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * OKLCH cylindrical color space descriptor.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         Cylindrical transform of Oklab.
 */
public final class Oklch extends PolarLabSpace {
    public static final Oklch INSTANCE = new Oklch(Oklab.INSTANCE);

    // ===== METADATA =====

    static final double C_MAX = 0.3296;

    private Oklch(LabLike parent) {
        super("OK LCh", parent, Oklab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, C_MAX);
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's.
     *
     * @param parent the Lab-like space this OK LCh derives from
     * @return a new OK LCh descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static Oklch of(LabLike parent) {
        return new Oklch(parent);
    }
}
