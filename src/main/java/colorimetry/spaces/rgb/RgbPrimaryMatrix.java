package colorimetry.spaces.rgb;

import colorimetry.math.ColorMath;

import java.util.Arrays;

/**
 * Linear RGB to XYZ matrix of an RGB space, derived from its primary
 * chromaticities and white point (SMPTE RP 177). Shared by the RGB spaces
 * of this package.
 */
final class RgbPrimaryMatrix {
    private RgbPrimaryMatrix() {
    }

    /**
     * Builds the linear RGB to XYZ matrix from primary chromaticities and a
     * white point. RGB white (1, 1, 1) maps exactly to white.
     *
     * @param primaries {{xr, yr}, {xg, yg}, {xb, yb}}
     * @param white white point XYZ (Y = 1)
     * @return 3x3 matrix, rows X, Y, Z; columns R, G, B
     * @throws IllegalArgumentException if the primaries and white give a
     *         singular matrix, such as three primaries on one line, in
     *         every validation mode
     */
    static double[][] rgbToXyz(double[][] primaries, double[] white) {
        double[] r = ColorMath.xyToXyz(primaries[0][0], primaries[0][1], 1.0);
        double[] g = ColorMath.xyToXyz(primaries[1][0], primaries[1][1], 1.0);
        double[] b = ColorMath.xyToXyz(primaries[2][0], primaries[2][1], 1.0);
        double[][] p = {
            {r[0], g[0], b[0]},
            {r[1], g[1], b[1]},
            {r[2], g[2], b[2]}
        };
        requireInvertible(p, primaries, white);
        double[] s = ColorMath.multiply(ColorMath.invert(p), white);
        double[][] m = {
            {p[0][0] * s[0], p[0][1] * s[1], p[0][2] * s[2]},
            {p[1][0] * s[0], p[1][1] * s[1], p[1][2] * s[2]},
            {p[2][0] * s[0], p[2][1] * s[1], p[2][2] * s[2]}
        };
        requireInvertible(m, primaries, white);

        return m;
    }

    /**
     * @param m 3x3 matrix built from the primaries
     * @param primaries the primaries, for the message
     * @param white the white, for the message
     * @throws IllegalArgumentException if m's determinant is 0 or not finite
     */
    private static void requireInvertible(double[][] m, double[][] primaries, double[] white) {
        double det = m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
            - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
            + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);

        if (det == 0.0 || !Double.isFinite(det)) {
            throw new IllegalArgumentException("Primaries " + Arrays.deepToString(primaries) + " and white " + Arrays.toString(white) + " give a singular RGB matrix");
        }
    }
}
