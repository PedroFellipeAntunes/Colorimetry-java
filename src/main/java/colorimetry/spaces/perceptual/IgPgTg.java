package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;

/**
 * IgPgTg color space descriptor.
 *
 * Source: Derived from IPT (Ebner and Fairchild, 1998) with Perceptual
 *         Quantizer (SMPTE ST 2084) replacing the power 0.43 compression,
 *         and the BT.2100 opponent matrix replacing IPT's opponent matrix.
 *
 * SDR white (Y=1) is mapped to 100 cd/m^2 before PQ encoding.
 */
public final class IgPgTg extends OpponentSpace {
    public static final IgPgTg INSTANCE = new IgPgTg();

    private static final double[] DEFAULTS = {0.5, 0.0, 0.0};

    private static final double SDR_WHITE = 100.0;

    // PQ (ST 2084) exponent m2
    private static final double PQ_M2 = 2523.0 / 4096.0 * 128.0;

    // PQ-encoded LMS' -> IgPgTg: the BT.2100 opponent matrix of ICtCp
    private static final double[][] LMSP_TO_IGPGTG = ICtCp.LMSP_TO_ICTCP;

    // IgPgTg -> PQ-encoded LMS'
    private static final double[][] IGPGTG_TO_LMSP = PerceptualCofactorInverse.invert(LMSP_TO_IGPGTG);

    private IgPgTg() {
        super("IgPgTg", LmsHpe.INSTANCE, new String[] {"Ig", "Pg", "Tg"}, new String[] {"Ig", "Pg", "Tg"}, new double[] {0.0, -1.0, -1.0}, new double[] {1.0, 1.0, 1.0});
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        double[] lmsP = ColorMath.multiply(IGPGTG_TO_LMSP, raw);

        return new double[] {
            ColorMath.pqDecode(lmsP[0], PQ_M2) / SDR_WHITE,
            ColorMath.pqDecode(lmsP[1], PQ_M2) / SDR_WHITE,
            ColorMath.pqDecode(lmsP[2], PQ_M2) / SDR_WHITE
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] lmsP = new double[] {
            ColorMath.pqEncode(parentRaw[0] * SDR_WHITE, PQ_M2),
            ColorMath.pqEncode(parentRaw[1] * SDR_WHITE, PQ_M2),
            ColorMath.pqEncode(parentRaw[2] * SDR_WHITE, PQ_M2)
        };

        return ColorMath.multiply(LMSP_TO_IGPGTG, lmsP);
    }

    // ===== COLORSPACE OVERRIDES =====

}