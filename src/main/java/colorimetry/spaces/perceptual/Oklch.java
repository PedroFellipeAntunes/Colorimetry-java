package colorimetry.spaces.perceptual;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * OKLCH cylindrical color space descriptor.
 *
 * Source: B. Ottosson, "A perceptual color space for image processing", 2020.
 *         Cylindrical transform of Oklab.
 *
 * The range of chroma is the parent's chroma extent: for OK Lab, the
 * extent of the sRGB cube (8 bits per channel), 0 to its maximum, rounded
 * outward to 4 decimals.
 */
public final class Oklch extends PolarLabSpace {
    public static final Oklch INSTANCE = new Oklch(Oklab.INSTANCE);

    // ===== METADATA =====

    private Oklch(LabLike parent) {
        super("OK LCh", parent, Oklab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"});
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's, and the chroma range the parent's
     * chroma extent.
     *
     * @param parent the Lab-like space this OK LCh derives from
     * @return a new OK LCh descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static Oklch of(LabLike parent) {
        return new Oklch(parent);
    }
}
