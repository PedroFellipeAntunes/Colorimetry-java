package colorimetry.spaces.cie;

import colorimetry.types.PolarLabSpace;

/**
 * CIE LCh(ab) color space descriptor.
 *
 * Source: CIE Publication 15:2004, "Colorimetry".
 *         Cylindrical transform of CIE L*a*b* (1976).
 */
public final class CieLch extends PolarLabSpace {
    public static final CieLch INSTANCE = new CieLch();

    // ===== METADATA =====

    private static final double C_MAX = 150.0;

    private CieLch() {
        super("CIE LCh", CieLab.INSTANCE, new String[] {"Lightness", "Chroma", "Hue"}, new double[] {100.0, C_MAX, 360.0});
    }
}
