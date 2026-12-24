package colorimetry.spaces.cie;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * CIE LCH(uv) color space descriptor. Polar (cylindrical) form of CIE L*u*v*.
 *
 * Source: CIE 015:2018. L* is lightness, C is chroma (distance from neutral axis),
 *         H is hue angle in degrees.
 *
 * The range of chroma is the parent's chroma extent: for CIE Luv, the
 * extent of the sRGB cube (8 bits per channel), 0 to its maximum, rounded
 * outward to 4 decimals.
 */
public final class CieLchuv extends PolarLabSpace {
    public static final CieLchuv INSTANCE = new CieLchuv(CieLuv.INSTANCE);

    private CieLchuv(LabLike parent) {
        super("CIE LCHuv", parent, CieLuv.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"});
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's, and the chroma range the parent's
     * chroma extent.
     *
     * @param parent the Lab-like space this CIE LCHuv derives from
     * @return a new CIE LCHuv descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLchuv of(LabLike parent) {
        return new CieLchuv(parent);
    }
}
