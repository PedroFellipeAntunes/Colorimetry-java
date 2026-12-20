package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ color space adapted to CIE Standard Illuminant D50 (horizon daylight).
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         D50 white point chromaticity: x = 0.3457, y = 0.3585.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Parent of color spaces that reference D50 as their adapted white point,
 * including CIE Lab, CIE LCh, and ProPhoto RGB. Also the standard white
 * point for the ICC Profile Connection Space (PCS).
 *
 * Conversion to the absolute Xyz root uses Bradford chromatic adaptation
 * from D50 to Illuminant E.
 */
public final class XyzD50 implements XyzLike {
    public static final XyzD50 INSTANCE = new XyzD50();

    private static final String[] NAMES = {"X", "Y", "Z"};

    // D50 white point tristimulus, from its chromaticity
    private static final double[] NEUTRAL = ColorMath.xyToXyz(0.3457, 0.3585, 1.0);

    // Bradford chromatic adaptation: D50 -> Illuminant E
    private static final double[][] D50_TO_E = BradfordAdaptation.matrix(NEUTRAL, Xyz.WHITE);

    // Bradford chromatic adaptation: Illuminant E -> D50
    private static final double[][] E_TO_D50 = ColorMath.invert(D50_TO_E);

    private XyzD50() {}

    @Override
    public double[] referenceWhite() {
        return NEUTRAL.clone();
    }

    @Override
    public String displayName() {
        return "CIE XYZ D50";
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
        // Bradford D50 → Illuminant E (absolute root)
        return ColorMath.multiply(D50_TO_E, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Illuminant E (absolute root) → Bradford → D50
        return ColorMath.multiply(E_TO_D50, parentRaw);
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