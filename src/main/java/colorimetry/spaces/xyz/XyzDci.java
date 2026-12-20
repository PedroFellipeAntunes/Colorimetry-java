package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ color space adapted to the DCI white point (digital cinema projection).
 *
 * Source: SMPTE RP 431-2:2011, "D-Cinema Quality -- Reference Projector and Environment".
 *         White point chromaticity: x = 0.314, y = 0.351.
 *         Tristimulus: derived from the chromaticity with Y = 1.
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

    // DCI white point tristimulus, from its chromaticity
    private static final double[] NEUTRAL = ColorMath.xyToXyz(0.314, 0.351, 1.0);

    // Bradford chromatic adaptation: DCI -> Illuminant E
    private static final double[][] DCI_TO_E = BradfordAdaptation.matrix(NEUTRAL, Xyz.WHITE);

    // Bradford chromatic adaptation: Illuminant E -> DCI
    private static final double[][] E_TO_DCI = ColorMath.invert(DCI_TO_E);

    private XyzDci() {}

    @Override
    public double[] referenceWhite() {
        return NEUTRAL.clone();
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
        return ColorMath.multiply(DCI_TO_E, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Illuminant E (absolute root) -> Bradford -> DCI
        return ColorMath.multiply(E_TO_DCI, parentRaw);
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