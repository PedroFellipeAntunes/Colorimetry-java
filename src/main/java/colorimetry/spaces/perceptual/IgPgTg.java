package colorimetry.spaces.perceptual;

import colorimetry.math.ColorMath;
import colorimetry.types.ChannelLayout;

/**
 * IgPgTg color space descriptor.
 *
 * Source: Derived from IPT (Ebner and Fairchild, 1998) with Perceptual
 *         Quantizer (SMPTE ST 2084) replacing the power 0.43 compression,
 *         and the BT.2100 opponent matrix replacing IPT's opponent matrix.
 *
 * SDR white (Y=1) is mapped to 100 cd/m^2 before PQ encoding.
 */
public final class IgPgTg extends LmsOpponentSpace {
    private static final double SDR_WHITE = 100.0;

    // PQ (ST 2084) exponent m2, shared with ICtCp
    private static final double PQ_M2 = ICtCp.PQ_M2;

    // PQ-encoded LMS' -> IgPgTg: the BT.2100 opponent matrix of ICtCp
    private static final double[][] LMSP_TO_IGPGTG = ICtCp.LMSP_TO_ICTCP;

    // IgPgTg -> PQ-encoded LMS'
    private static final double[][] IGPGTG_TO_LMSP = PerceptualCofactorInverse.invert(LMSP_TO_IGPGTG);

    public static final IgPgTg INSTANCE = new IgPgTg();

    private IgPgTg() {
        super("IgPgTg", LmsHpe.INSTANCE, ChannelLayout.of(new String[] {"Ig", "Pg", "Tg"}, new double[] {0.0, -1.0, -1.0}, new double[] {1.0, 1.0, 1.0}).withShortNames("Ig", "Pg", "Tg").withBoundedChannels(0).withBounded(false), LMSP_TO_IGPGTG, IGPGTG_TO_LMSP);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        return new double[] {parentRaw[0] * SDR_WHITE, parentRaw[1] * SDR_WHITE, parentRaw[2] * SDR_WHITE};
    }

    @Override
    double[] parentOf(double[] lms) {
        return new double[] {lms[0] / SDR_WHITE, lms[1] / SDR_WHITE, lms[2] / SDR_WHITE};
    }

    @Override
    double[] compress(double[] lms) {
        return ColorMath.pqEncode(lms, PQ_M2);
    }

    @Override
    double[] expand(double[] lmsP) {
        return ColorMath.pqDecode(lmsP, PQ_M2);
    }

    // ===== COLORSPACE OVERRIDES =====
}
