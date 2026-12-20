package colorimetry.spaces.rgb;

import colorimetry.math.ColorMath;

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
        double[] s = ColorMath.multiply(ColorMath.invert(p), white);

        return new double[][] {
            {p[0][0] * s[0], p[0][1] * s[1], p[0][2] * s[2]},
            {p[1][0] * s[0], p[1][1] * s[1], p[1][2] * s[2]},
            {p[2][0] * s[0], p[2][1] * s[1], p[2][2] * s[2]}
        };
    }
}
