package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ color space adapted to CIE Standard Illuminant D65 (midday daylight).
 *
 * Source: CIE 015:2018, "Colorimetry, 4th Edition".
 *         D65 white point chromaticity: x = 0.3127, y = 0.3290.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Parent of all color spaces that reference D65 as their adapted white point,
 * including sRGB/BT.709, Display P3, Adobe RGB, OkLab, CIE Luv, and others.
 *
 * Conversion to the absolute Xyz root uses Bradford chromatic adaptation
 * from D65 to Illuminant E.
 */
public final class XyzD65 implements XyzLike {
    public static final XyzD65 INSTANCE = new XyzD65();

    private static final String[] NAMES = {"X", "Y", "Z"};

    // D65 white point tristimulus, from its chromaticity
    private static final double[] NEUTRAL = ColorMath.xyToXyz(0.3127, 0.3290, 1.0);

    // Bradford chromatic adaptation: D65 -> Illuminant E
    private static final double[][] D65_TO_E = BradfordAdaptation.matrix(NEUTRAL, Xyz.WHITE);

    // Bradford chromatic adaptation: Illuminant E -> D65
    private static final double[][] E_TO_D65 = ColorMath.invert(D65_TO_E);

    private XyzD65() {}

    @Override
    public double[] referenceWhite() {
        return NEUTRAL.clone();
    }

    @Override
    public String displayName() {
        return "CIE XYZ D65";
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
        // Bradford D65 → Illuminant E (absolute root)
        return ColorMath.multiply(D65_TO_E, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Illuminant E (absolute root) → Bradford → D65
        return ColorMath.multiply(E_TO_D65, parentRaw);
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