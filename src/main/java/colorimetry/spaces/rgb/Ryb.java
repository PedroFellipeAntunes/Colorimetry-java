package colorimetry.spaces.rgb;

import colorimetry.ColorSpace;

/**
 * RYB (Red, Yellow, Blue) color space descriptor.
 *
 * Source: Gossett and Chen, "Paint Inspired Color Mixing and Compositing
 *         for Visualization", IEEE INFOVIS, 2004.
 *
 * Inverse mapping technique (barycentric initial guess for Newton-Raphson)
 * adapted from ColorAide (MIT license).
 * https://github.com/facelessuser/coloraide
 *
 * Uses trilinear interpolation of 8 RGB corners to map the RYB cube to RGB.
 * Corner values approximate Johannes Itten's color wheel for subtractive
 * paint mixing. Parent is the gamma-encoded BT.709 variant (sRGB).
 */
public final class Ryb implements ColorSpace {
    public static final Ryb INSTANCE = new Ryb();

    private static final String[] NAMES = {"Red", "Yellow", "Blue"};
    private static final double MAX = 255.0, MIN = 0.0;

    // Full 8-corner lookup: CORNERS[r][y][b] = {R, G, B}
    // Values from Gossett and Chen (2004), based on Itten's color model.
    private static final double[][][][] CORNERS = {
        { // r=0
            {{1.0, 1.0, 1.0}, {0.163, 0.373, 0.6}}, // y=0: white, blue
            {{1.0, 1.0, 0.0}, {0.0, 0.66, 0.2}} // y=1: yellow, green
        },
        { // r=1
            {{1.0, 0.0, 0.0}, {0.5, 0.0, 0.5}}, // y=0: red, violet
            {{1.0, 0.5, 0.0}, {0.2, 0.094, 0.0}} // y=1: orange, black
        }
    };

    private static final int MAX_ITERATIONS = 20;
    private static final double TOLERANCE = 1e-15;
    private static final double JACOBIAN_EPS = 1e-6;

    private Ryb() {}

    @Override
    public String displayName() {
        return "RYB";
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return full ? NAMES[i] : ColorSpace.shortOf(NAMES[i]);
    }

    @Override
    public double componentMin(int i) {
        return MIN;
    }

    @Override
    public double componentMax(int i) {
        return MAX;
    }

    @Override
    public double componentDefault(int i) {
        return MIN;
    }

    // ===== MATH =====

    /**
     * Trilinear interpolation of the RYB cube corners to produce RGB.
     */
    private static double[] rybToRgb(double r, double y, double b) {
        return new double[] {channel(0, r, y, b), channel(1, r, y, b), channel(2, r, y, b)};
    }

    /**
     * One RGB channel of the trilinear interpolation of the RYB cube
     * corners.
     *
     * @param ch RGB channel index
     * @param r red in [0, 1]
     * @param y yellow in [0, 1]
     * @param b blue in [0, 1]
     * @return channel value
     */
    private static double channel(int ch, double r, double y, double b) {
        double c000 = CORNERS[0][0][0][ch];
        double c001 = CORNERS[0][0][1][ch];
        double c010 = CORNERS[0][1][0][ch];
        double c011 = CORNERS[0][1][1][ch];
        double c100 = CORNERS[1][0][0][ch];
        double c101 = CORNERS[1][0][1][ch];
        double c110 = CORNERS[1][1][0][ch];
        double c111 = CORNERS[1][1][1][ch];

        double c00 = c000 * (1 - r) + c100 * r;
        double c01 = c001 * (1 - r) + c101 * r;
        double c10 = c010 * (1 - r) + c110 * r;
        double c11 = c011 * (1 - r) + c111 * r;

        double c0 = c00 * (1 - y) + c10 * y;
        double c1 = c01 * (1 - y) + c11 * y;

        return c0 * (1 - b) + c1 * b;
    }

    /**
     * Barycentric initial guess for inverse trilinear interpolation.
     * Weights each RYB cube corner by inverse distance from the target
     * RGB point to that corner's mapped RGB value.
     */
    private static double[] barycentricGuess(double r, double g, double b) {
        double[] invDist = new double[8];
        double sum = 0.0;
        int idx = 0;

        for (int ri = 0; ri <= 1; ri++) {
            for (int yi = 0; yi <= 1; yi++) {
                for (int bi = 0; bi <= 1; bi++) {
                    double[] corner = CORNERS[ri][yi][bi];
                    double dr = corner[0] - r;
                    double dg = corner[1] - g;
                    double db = corner[2] - b;
                    double dist = Math.sqrt(dr * dr + dg * dg + db * db);
                    invDist[idx] = (dist < 1e-12) ? 1e12 : 1.0 / dist;
                    sum += invDist[idx];
                    idx++;
                }
            }
        }

        double guessR = 0.0;
        double guessY = 0.0;
        double guessB = 0.0;
        idx = 0;

        for (int ri = 0; ri <= 1; ri++) {
            for (int yi = 0; yi <= 1; yi++) {
                for (int bi = 0; bi <= 1; bi++) {
                    double w = invDist[idx] / sum;
                    guessR += ri * w;
                    guessY += yi * w;
                    guessB += bi * w;
                    idx++;
                }
            }
        }

        return new double[] {
            ColorSpace.clamp(guessR, 0.0, 1.0),
            ColorSpace.clamp(guessY, 0.0, 1.0),
            ColorSpace.clamp(guessB, 0.0, 1.0)
        };
    }

    /**
     * Inverse mapping from RGB to RYB using Newton-Raphson
     * with barycentric initial guess.
     */
    private static double[] rgbToRyb(double r, double g, double b) {
        double[] guess = barycentricGuess(r, g, b);
        double ry = guess[0];
        double yy = guess[1];
        double by = guess[2];

        for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
            double red = channel(0, ry, yy, by);
            double green = channel(1, ry, yy, by);
            double blue = channel(2, ry, yy, by);
            double er = r - red;
            double eg = g - green;
            double eb = b - blue;

            if (Math.abs(er) < TOLERANCE && Math.abs(eg) < TOLERANCE && Math.abs(eb) < TOLERANCE) {
                break;
            }

            // Numerical Jacobian
            double j00 = (channel(0, ry + JACOBIAN_EPS, yy, by) - red) / JACOBIAN_EPS;
            double j01 = (channel(0, ry, yy + JACOBIAN_EPS, by) - red) / JACOBIAN_EPS;
            double j02 = (channel(0, ry, yy, by + JACOBIAN_EPS) - red) / JACOBIAN_EPS;
            double j10 = (channel(1, ry + JACOBIAN_EPS, yy, by) - green) / JACOBIAN_EPS;
            double j11 = (channel(1, ry, yy + JACOBIAN_EPS, by) - green) / JACOBIAN_EPS;
            double j12 = (channel(1, ry, yy, by + JACOBIAN_EPS) - green) / JACOBIAN_EPS;
            double j20 = (channel(2, ry + JACOBIAN_EPS, yy, by) - blue) / JACOBIAN_EPS;
            double j21 = (channel(2, ry, yy + JACOBIAN_EPS, by) - blue) / JACOBIAN_EPS;
            double j22 = (channel(2, ry, yy, by + JACOBIAN_EPS) - blue) / JACOBIAN_EPS;

            double det = j00 * (j11 * j22 - j12 * j21)
                - j01 * (j10 * j22 - j12 * j20)
                + j02 * (j10 * j21 - j11 * j20);

            if (Math.abs(det) < 1e-15) {
                break;
            }

            double inv = 1.0 / det;
            ry += inv * ((j11 * j22 - j12 * j21) * er + (j02 * j21 - j01 * j22) * eg + (j01 * j12 - j02 * j11) * eb);
            yy += inv * ((j12 * j20 - j10 * j22) * er + (j00 * j22 - j02 * j20) * eg + (j02 * j10 - j00 * j12) * eb);
            by += inv * ((j10 * j21 - j11 * j20) * er + (j01 * j20 - j00 * j21) * eg + (j00 * j11 - j01 * j10) * eb);

            ry = ColorSpace.clamp(ry, -1.0, 2.0);
            yy = ColorSpace.clamp(yy, -1.0, 2.0);
            by = ColorSpace.clamp(by, -1.0, 2.0);
        }

        return new double[] {ry, yy, by};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return Bt709.INSTANCE.gamma();
    }

    @Override
    public double[] toParent(double[] raw) {
        double[] rgb = rybToRgb(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX);

        return new double[] {rgb[0] * MAX, rgb[1] * MAX, rgb[2] * MAX};
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        double[] ryb = rgbToRyb(parentRaw[0] / MAX, parentRaw[1] / MAX, parentRaw[2] / MAX);

        return new double[] {ryb[0] * MAX, ryb[1] * MAX, ryb[2] * MAX};
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double formatRaw(double value) {
        return Math.round(value);
    }

    @Override
    public double[] normalize(double[] raw) {
        return new double[] {raw[0] / MAX, raw[1] / MAX, raw[2] / MAX};
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return new double[] {normalized[0] * MAX, normalized[1] * MAX, normalized[2] * MAX};
    }
}