package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ color space adapted to the DCI white point (digital cinema projection).
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector and Environment".
 *         White point chromaticity: x = 0.314, y = 0.351.
 *         Tristimulus: X = 0.89459, Y = 1.00000, Z = 0.95442.
 *
 * This white point approximates the spectral output of xenon arc lamps used in
 * theatrical digital cinema projectors.
 *
 * Conversion to the absolute Xyz root uses Bradford chromatic adaptation
 * from DCI to Illuminant E.
 */
public final class XyzDci implements XyzLike {
    public static final XyzDci INSTANCE = new XyzDci();

    private static final String[] NAMES = {"X", "Y", "Z"};

    // Bradford chromatic adaptation: DCI -> Illuminant E
    private static final double[][] DCI_TO_E = {
        { 1.0765820674,  0.0425661826, -0.0059328335},
        { 0.0649105512,  0.9469763607, -0.0052854200},
        { 0.0034569844, -0.0087138364,  1.0536509358}
    };

    // Bradford chromatic adaptation: Illuminant E -> DCI
    private static final double[][] E_TO_DCI = {
        { 0.9313707528, -0.0418183907,  0.0050345325},
        {-0.0638608670,  1.0589086567,  0.0049522103},
        {-0.0035839263,  0.0088945229,  0.9491053578}
    };

    // DCI white point tristimulus values
    private static final double[] NEUTRAL = {0.89459, 1.00000, 0.95442};

    private XyzDci() {}

    @Override
    public double[] referenceWhite() {
        return new double[] {0.89459, 1.00000, 0.95442};
    }

    @Override
    public String displayName() {
        return "CIE XYZ DCI";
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
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return NEUTRAL[i];
    }

    @Override
    public double componentDefault(int i) {
        return 0.0;
    }

    @Override
    public double componentStep(int i) {
        return 0.001;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return Xyz.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        // Bradford DCI -> Illuminant E (absolute root)
        return new double[] {
            DCI_TO_E[0][0] * raw[0] + DCI_TO_E[0][1] * raw[1] + DCI_TO_E[0][2] * raw[2],
            DCI_TO_E[1][0] * raw[0] + DCI_TO_E[1][1] * raw[1] + DCI_TO_E[1][2] * raw[2],
            DCI_TO_E[2][0] * raw[0] + DCI_TO_E[2][1] * raw[1] + DCI_TO_E[2][2] * raw[2]
        };
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Illuminant E (absolute root) -> Bradford -> DCI
        return new double[] {
            E_TO_DCI[0][0] * parentRaw[0] + E_TO_DCI[0][1] * parentRaw[1] + E_TO_DCI[0][2] * parentRaw[2],
            E_TO_DCI[1][0] * parentRaw[0] + E_TO_DCI[1][1] * parentRaw[1] + E_TO_DCI[1][2] * parentRaw[2],
            E_TO_DCI[2][0] * parentRaw[0] + E_TO_DCI[2][1] * parentRaw[1] + E_TO_DCI[2][2] * parentRaw[2]
        };
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {
            raw[0] / NEUTRAL[0],
            raw[1] / NEUTRAL[1],
            raw[2] / NEUTRAL[2]
        };
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {
            normalized[0] * NEUTRAL[0],
            normalized[1] * NEUTRAL[1],
            normalized[2] * NEUTRAL[2]
        };
    }
}