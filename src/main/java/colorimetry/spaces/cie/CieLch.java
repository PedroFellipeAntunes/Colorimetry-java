package colorimetry.spaces.cie;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * CIE LCh(ab) color space descriptor.
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         Cylindrical transform of CIE L*a*b* (1976).
 *
 * The range of chroma is the parent's chroma extent: for CIE Lab, the
 * extent of the sRGB cube (8 bits per channel), 0 to its maximum, rounded
 * outward to 4 decimals.
 */
public final class CieLch extends PolarLabSpace {
    public static final CieLch INSTANCE = new CieLch(CieLab.INSTANCE);

    // ===== METADATA =====

    private CieLch(LabLike parent) {
        super("CIE LCh", parent, CieLab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"});
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's, and the chroma range the parent's
     * chroma extent.
     *
     * @param parent the Lab-like space this CIE LCh derives from
     * @return a new CIE LCh descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLch of(LabLike parent) {
        return new CieLch(parent);
    }
}
