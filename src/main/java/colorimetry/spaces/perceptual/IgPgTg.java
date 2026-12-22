package colorimetry.spaces.perceptual;

import colorimetry.ColorSpace;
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
public final class IgPgTg implements ColorSpace {
    public static final IgPgTg INSTANCE = new IgPgTg();

    private static final String[] NAMES = {"Ig", "Pg", "Tg"};
    private static final double[] MINS = {0.0, -1.0, -1.0};
    private static final double[] MAXS = {1.0, 1.0, 1.0};
    private static final double[] DEFAULTS = {0.5, 0.0, 0.0};

    private static final double SDR_WHITE = 100.0;

    // PQ (ST 2084) exponent m2
    private static final double PQ_M2 = 2523.0 / 4096.0 * 128.0;

    // PQ-encoded LMS' -> IgPgTg: the BT.2100 opponent matrix of ICtCp
    private static final double[][] LMSP_TO_IGPGTG = ICtCp.LMSP_TO_ICTCP;

    // IgPgTg -> PQ-encoded LMS'
    private static final double[][] IGPGTG_TO_LMSP = PerceptualCofactorInverse.invert(LMSP_TO_IGPGTG);

    private IgPgTg() {}

    @Override
    public String displayName() {
        return "IgPgTg";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return NAMES[i];
    }

    @Override
    public double componentMin(int i) {
        return MINS[i];
    }

    @Override
    public double componentMax(int i) {
        return MAXS[i];
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    @Override
    public double componentStep(int i) {
        return 0.001;
    }

    @Override
    public boolean isChannelBounded(int i) {
        return i == 0;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return LmsHpe.INSTANCE;
    }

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

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {
            raw[0] / MAXS[0],
            (raw[1] - MINS[1]) / (MAXS[1] - MINS[1]),
            (raw[2] - MINS[2]) / (MAXS[2] - MINS[2])
        };
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * MAXS[0],
            normalized[1] * (MAXS[1] - MINS[1]) + MINS[1],
            normalized[2] * (MAXS[2] - MINS[2]) + MINS[2]
        };
    }
}