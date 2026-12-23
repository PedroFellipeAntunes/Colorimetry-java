package colorimetry.spaces.cie;

import colorimetry.types.LabLike;
import colorimetry.types.PolarLabSpace;

/**
 * CIE LCH(uv) color space descriptor. Polar (cylindrical) form of CIE L*u*v*.
 *
 * Source: CIE 15:2004. L* is lightness, C is chroma (distance from neutral axis),
 *         H is hue angle in degrees.
 */
public final class CieLchuv extends PolarLabSpace {
    public static final CieLchuv INSTANCE = new CieLchuv(CieLuv.INSTANCE);

    // Practical chroma bound for sRGB gamut in LUV space
    private static final double C_MAX = 180.0;

    private CieLchuv(LabLike parent) {
        super("CIE LCHuv", parent, CieLuv.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, C_MAX);
    }

    /**
     * Creates an instance whose parent is the given Lab-like space. The
     * lightness range is the parent's.
     *
     * @param parent the Lab-like space this CIE LCHuv derives from
     * @return a new CIE LCHuv descriptor parented to the given space
     * @throws IllegalArgumentException if parent is null
     */
    public static CieLchuv of(LabLike parent) {
        return new CieLchuv(parent);
    }
}
