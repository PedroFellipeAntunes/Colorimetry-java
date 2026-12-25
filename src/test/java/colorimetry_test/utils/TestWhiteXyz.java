package colorimetry_test.utils;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzE;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

/**
 * CIE XYZ adapted to D55 (x 0.33242, y 0.34743), a white the library does
 * not register, to and from Illuminant E. Two instances share the white
 * and differ in the adaptation: {@link #D55} scales each tristimulus value,
 * {@link #D55_BRADFORD} scales in Bradford's cone space. Not registered.
 * Used to check what CIE Lab and CIE Luv measure on a user-supplied white.
 */
public final class TestWhiteXyz extends AbstractColorSpace implements XyzLike {
    // Bradford cone response matrix (Lam 1985)
    private static final double[][] BRADFORD = {
        {0.8951, 0.2664, -0.1614},
        {-0.7502, 1.7135, 0.0367},
        {0.0389, -0.0685, 1.0296}
    };

    // The identity: adaptation by scaling X, Y and Z
    private static final double[][] IDENTITY = {
        {1.0, 0.0, 0.0},
        {0.0, 1.0, 0.0},
        {0.0, 0.0, 1.0}
    };

    private static final double[] WHITE = ColorMath.xyToXyz(0.33242, 0.34743, 1.0);

    /** D55 adapted by scaling X, Y and Z. */
    public static final TestWhiteXyz D55 = new TestWhiteXyz("Test XYZ D55", IDENTITY);

    /** D55 adapted by scaling in Bradford's cone space. */
    public static final TestWhiteXyz D55_BRADFORD = new TestWhiteXyz("Test XYZ D55 Bradford", BRADFORD);

    private final double[][] toE;
    private final double[][] fromE;

    /**
     * @param name display name
     * @param cone matrix to the space the adaptation scales in
     */
    private TestWhiteXyz(String name, double[][] cone) {
        super(name, XyzE.INSTANCE, ChannelLayout.of(
            Channel.of("X", 0.0, WHITE[0]),
            Channel.of("Y", 0.0, WHITE[1]),
            Channel.of("Z", 0.0, WHITE[2])));
        double[] source = ColorMath.multiply(cone, WHITE);
        double[] target = ColorMath.multiply(cone, new double[] {1.0, 1.0, 1.0});
        double[][] scale = {
            {target[0] / source[0], 0.0, 0.0},
            {0.0, target[1] / source[1], 0.0},
            {0.0, 0.0, target[2] / source[2]}
        };
        this.toE = ColorMath.multiply(ColorMath.invert(cone), ColorMath.multiply(scale, cone));
        this.fromE = ColorMath.invert(toE);
    }

    @Override
    public double[] referenceWhite() {
        return WHITE.clone();
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        return ColorMath.multiply(toE, raw);
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        return ColorMath.multiply(fromE, parentRaw);
    }
}
