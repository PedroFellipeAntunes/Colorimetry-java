package colorimetry.spaces.xyz;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.XyzLike;

/**
 * CIE xyY chromaticity color space descriptor.
 *
 * Source: CIE 1931 color space. Separates chromaticity (x, y) from luminance (Y).
 *         Used for chromaticity diagrams and gamut boundary visualization.
 */
public final class Xyy implements ColorSpace {
    public static final Xyy INSTANCE = new Xyy(XyzD65.INSTANCE);

    private final XyzLike parent;

    // ===== METADATA =====

    private static final String[] NAMES = {"x", "y", "Y"};
    private static final double[] MAXS = {1.0, 1.0, 1.0};

    private Xyy(XyzLike parent) {
        this.parent = parent;
    }

    /**
     * Creates an instance whose parent is the given XYZ space.
     *
     * @param parent the XYZ space this xyY derives from
     * @return a new xyY descriptor parented to the given XYZ
     */
    public static Xyy of(XyzLike parent) {
        return new Xyy(parent);
    }

    /**
     * Returns the parent white point projected onto the chromaticity plane.
     *
     * @return {x, y} chromaticity of the parent illuminant
     */
    private double[] whiteXy() {
        double[] wp = parent.referenceWhite();
        double sum = wp[0] + wp[1] + wp[2];

        return new double[] {wp[0] / sum, wp[1] / sum};
    }

    @Override
    public String displayName() {
        if (parent == XyzD65.INSTANCE) {
            return "xyY";
        }

        return "xyY (" + parent.displayName() + ")";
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
        return MAXS[i];
    }

    @Override
    public double componentDefault(int i) {
        if (i == 2) {
            return 0.5;
        }

        return whiteXy()[i];
    }

    @Override
    public double componentStep(int i) {
        return 0.001;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public Class<? extends ColorSpace> acceptedParentType() {
        return XyzLike.class;
    }

    @Override
    public ColorSpace parentSpace() {
        return parent;
    }

    @Override
    public double[] toParent(double[] raw) {
        // Recover X and Z from chromaticity and luminance (black when y = 0)
        return ColorMath.xyToXyz(raw[0], raw[1], raw[2]);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double bigX = parentRaw[0];
        double bigY = parentRaw[1];
        double bigZ = parentRaw[2];
        double sum = bigX + bigY + bigZ;

        // Black: chromaticity undefined, fall back to parent white point
        if (sum == 0.0) {
            double[] wp = whiteXy();

            return new double[] {wp[0], wp[1], 0.0};
        }

        // Infinite sum: x and y would be 0 whatever X and Y are, so they are undefined
        if (Double.isInfinite(sum)) {
            return new double[] {Double.NaN, Double.NaN, bigY};
        }

        // Project onto the chromaticity plane
        return new double[] {bigX / sum, bigY / sum, bigY};
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return raw.clone();
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return normalized.clone();
    }
}