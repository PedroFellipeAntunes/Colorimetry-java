package colorimetry.spaces.perceptual;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.LabLike;
import colorimetry.spaces.xyz.XyzD65;

/**
 * JzAzBz color space descriptor.
 *
 * Source: Safdar, Cui, Kim and Luo (2017), "Perceptually uniform color space for image
 *         signals including high dynamic range and wide gamut", Optics Express
 *         25(13), 15131.
 *
 * A perceptually uniform space designed for HDR/WCG content. Uses the Perceptual
 * Quantizer (SMPTE ST 2084) transfer function internally with a re-optimized m2
 * exponent.
 *
 * SDR white (Y=1 in the library's XYZ scale) is mapped to 203 cd/m² per
 * ITU-R BT.2408 before PQ encoding.
 */
public final class JzAzBz implements LabLike {
    public static final JzAzBz INSTANCE = new JzAzBz();

    private static final String[] NAMES = {"Jz", "az", "bz"};
    private static final double[] MINS = {0.0, -0.15, -0.20};
    private static final double[] MAXS = {0.25, 0.15, 0.15};
    private static final double[] DEFAULTS = {0.11, 0.0, 0.0};

    // JzAzBz-specific constants
    private static final double B = 1.15;
    private static final double G = 0.66;
    private static final double D = -0.56;
    private static final double D0 = 1.6295499532821566e-11;

    // SDR reference white luminance (BT.2408)
    private static final double SDR_WHITE = 203.0;

    // PQ (ST 2084) exponent m2, re-optimized for JzAzBz
    private static final double PQ_M2 = 1.7 * 2523.0 / 32.0;

    // XYZ' → LMS matrix
    private static final double[][] XYZ_TO_LMS = {
        { 0.41478972,  0.579999,  0.0146480},
        {-0.2015100,   1.120649,  0.0531008},
        {-0.0166008,   0.264800,  0.6684799}
    };

    // PQ-encoded LMS' → IzAzBz matrix
    private static final double[][] LMS_P_TO_IZAZBZ = {
        {0.500000,  0.500000,  0.000000},
        {3.524000, -4.066708,  0.542708},
        {0.199076,  1.096799, -1.295875}
    };

    // Precomputed inverse matrices
    private static final double[][] LMS_TO_XYZ = PerceptualCofactorInverse.invert(XYZ_TO_LMS);
    private static final double[][] IZAZBZ_TO_LMS_P = PerceptualCofactorInverse.invert(LMS_P_TO_IZAZBZ);

    private JzAzBz() {}

    @Override
    public String displayName() {
        return "JzAzBz";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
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

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        double Jz = raw[0];
        double az = raw[1];
        double bz = raw[2];

        // Jz → Iz: undo the perceptual adjustment
        double Iz = (Jz + D0) / (1.0 + D - D * (Jz + D0));

        // IzAzBz → PQ-encoded LMS
        double[] lmsP = ColorMath.multiply(IZAZBZ_TO_LMS_P, new double[] {Iz, az, bz});

        // Undo PQ encoding to recover absolute LMS
        double L = ColorMath.pqDecode(lmsP[0], PQ_M2);
        double M = ColorMath.pqDecode(lmsP[1], PQ_M2);
        double S = ColorMath.pqDecode(lmsP[2], PQ_M2);

        // LMS → modified XYZ'
        double[] xyzP = ColorMath.multiply(LMS_TO_XYZ, new double[] {L, M, S});

        // Undo the XYZ pre-modification to recover D65 XYZ
        double X = (xyzP[0] + (B - 1.0) * xyzP[2]) / B;
        double Y = (xyzP[1] + (G - 1.0) * X) / G;

        // Remove SDR scaling
        return new double[] {X / SDR_WHITE, Y / SDR_WHITE, xyzP[2] / SDR_WHITE};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Scale from library XYZ [0,1] to absolute nits (BT.2408)
        double X = parentRaw[0] * SDR_WHITE;
        double Y = parentRaw[1] * SDR_WHITE;
        double Z = parentRaw[2] * SDR_WHITE;

        // Pre-modify XYZ to enhance blue accuracy
        double Xp = B * X - (B - 1.0) * Z;
        double Yp = G * Y - (G - 1.0) * X;

        // Modified XYZ' → LMS
        double[] lms = ColorMath.multiply(XYZ_TO_LMS, new double[] {Xp, Yp, Z});

        // Apply PQ encoding to each LMS channel
        double Lp = ColorMath.pqEncode(lms[0], PQ_M2);
        double Mp = ColorMath.pqEncode(lms[1], PQ_M2);
        double Sp = ColorMath.pqEncode(lms[2], PQ_M2);

        // PQ-encoded LMS → IzAzBz
        double[] iab = ColorMath.multiply(LMS_P_TO_IZAZBZ, new double[] {Lp, Mp, Sp});

        // Iz → Jz: perceptual adjustment for lightness
        double Jz = ((1.0 + D) * iab[0]) / (1.0 + D * iab[0]) - D0;

        return new double[] {Jz, iab[1], iab[2]};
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
    @Override
    public boolean isChannelBounded(int i) {
        return i == 0;
    }

}