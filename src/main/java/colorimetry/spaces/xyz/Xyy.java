package colorimetry.spaces.xyz;

import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * CIE xyY chromaticity color space descriptor.
 *
 * Source: CIE 1931 color space. Separates chromaticity (x, y) from luminance (Y).
 *         Used for chromaticity diagrams and gamut boundary visualization.
 *
 * x and y lie in [0, 1] for colors with nonnegative XYZ, but XYZ is not
 * bounded and encodings with imaginary primaries leave that range: the
 * ACES 2065-1 green primary has x = -0.0062 and its blue primary
 * y = -0.0642. No channel is bounded, as in XYZ.
 */
public final class Xyy extends AbstractColorSpace {
    public static final Xyy INSTANCE = new Xyy(XyzD65.INSTANCE);

    // Parent white point projected onto the chromaticity plane
    private final double whiteX;
    private final double whiteY;

    private Xyy(XyzLike parent) {
        super("xyY", parent, XyzD65.INSTANCE, XyzLike.class, channels());

        double[] wp = parent.referenceWhite();
        double sum = wp[0] + wp[1] + wp[2];

        this.whiteX = wp[0] / sum;
        this.whiteY = wp[1] / sum;
    }

    /**
     * Creates an instance whose parent is the given XYZ space.
     *
     * @param parent the XYZ space this xyY derives from
     * @return a new xyY descriptor parented to the given XYZ
     * @throws IllegalArgumentException if parent is null
     */
    public static Xyy of(XyzLike parent) {
        return new Xyy(parent);
    }

    // Built per instance: a static field would still be null when INSTANCE is constructed
    private static ChannelLayout channels() {
        return ChannelLayout.of(false, Channel.of("x", 0.0, 1.0).withShortName("x"), Channel.of("y", 0.0, 1.0).withShortName("y"), Channel.of("Y", 0.0, 1.0).withShortName("Y"));
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        // Recover X and Z from chromaticity and luminance (black when y = 0)
        return ColorMath.xyToXyz(raw[0], raw[1], raw[2]);
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double bigX = parentRaw[0];
        double bigY = parentRaw[1];
        double bigZ = parentRaw[2];
        double sum = bigX + bigY + bigZ;

        // Black: chromaticity undefined, fall back to parent white point
        if (sum == 0.0) {
            return new double[] {whiteX, whiteY, 0.0};
        }

        // Infinite sum: x and y would be 0 whatever X and Y are, so they are undefined
        if (Double.isInfinite(sum)) {
            return new double[] {Double.NaN, Double.NaN, bigY};
        }

        // Project onto the chromaticity plane
        return new double[] {bigX / sum, bigY / sum, bigY};
    }
}
