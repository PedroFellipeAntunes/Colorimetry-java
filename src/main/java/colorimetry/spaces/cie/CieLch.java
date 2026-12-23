package colorimetry.spaces.cie;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * CIE LCh(ab) color space descriptor.
 *
 * Source: CIE Publication 15:2004, "Colorimetry".
 *         Cylindrical transform of CIE L*a*b* (1976).
 */
public final class CieLch extends PolarLabSpace {
    public static final CieLch INSTANCE = new CieLch(CieLab.INSTANCE);

    // ===== METADATA =====

    private static final double C_MAX = 150.0;

    private CieLch(LabLike parent) {
        super("CIE LCh", parent, CieLab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, C_MAX);
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's.
     *
     * @param parent the Lab-like space this CIE LCh derives from
     * @return a new CIE LCh descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLch of(LabLike parent) {
        return new CieLch(parent);
    }
}
