package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ color space adapted to the ACES D60 white point.
 *
 * Source: SMPTE ST 2065-1:2012, "Academy Color Encoding Specification".
 *         White point chromaticity: x = 0.32168, y = 0.33767.
 *         Tristimulus: derived from the chromaticity with Y = 1.
 *
 * Conversion to the absolute Xyz root uses Bradford chromatic adaptation
 * from D60 to Illuminant E.
 */
public final class XyzD60 implements XyzLike {
    public static final XyzD60 INSTANCE = new XyzD60();

    private static final String[] NAMES = {"X", "Y", "Z"};

    // D60 white point tristimulus, from its chromaticity
    private static final double[] NEUTRAL = ColorMath.xyToXyz(0.32168, 0.33767, 1.0);

    // Bradford chromatic adaptation: D60 -> Illuminant E
    private static final double[][] D60_TO_E = BradfordAdaptation.matrix(NEUTRAL, Xyz.WHITE);

    // Bradford chromatic adaptation: Illuminant E -> D60
    private static final double[][] E_TO_D60 = ColorMath.invert(D60_TO_E);

    private XyzD60() {}

    @Override
    public double[] referenceWhite() {
        return NEUTRAL.clone();
    }

    @Override
    public String displayName() {
        return "CIE XYZ D60";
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
        return ColorMath.multiply(D60_TO_E, raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return ColorMath.multiply(E_TO_D60, parentRaw);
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