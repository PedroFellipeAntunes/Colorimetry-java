package colorimetry_test;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.rgb.SRgb;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Diagnostic test that forces a NaN through the conversion pipeline
 * to verify the error message and chain output from checkNaN.
 *
 * Uses a fake color space whose fromParent deliberately produces NaN
 * from valid XYZ inputs, simulating a math bug.
 */
public final class NaNTest {
    /**
     * Fake color space that produces NaN. Unbounded so the gamut check
     * does not intercept before fromParent is called.
     */
    private static final ColorSpace BROKEN_SPACE = new ColorSpace() {
        @Override
        public String displayName() {
            return "BrokenSpace";
        }

        @Override
        public int componentCount() {
            return 3;
        }

        @Override
        public String componentName(int i, boolean full) {
            return new String[] {"A", "B", "C"}[i];
        }

        @Override
        public double componentMin(int i) {
            return 0.0;
        }

        @Override
        public double componentMax(int i) {
            return 1.0;
        }

        @Override
        public boolean isBounded() {
            return false;
        }

        @Override
        public ColorSpace parentSpace() {
            return XyzD65.INSTANCE;
        }

        @Override
        public double[] toParent(double[] raw) {
            return raw.clone();
        }

        @Override
        public double[] fromParent(double[] parentRaw) {
            return new double[] {Double.NaN, parentRaw[1], parentRaw[2]};
        }

        @Override
        public double[] normalize(double[] raw) {
            return raw.clone();
        }

        @Override
        public double[] denormalize(double[] normalized) {
            return normalized.clone();
        }
    };

    public static void main(String[] args) {
        System.out.println("=== NaN Error Message Test ===");
        System.out.println("Converting sRGB [255, 0, 0] to BrokenSpace");
        System.out.println("Expected: ArithmeticException with conversion chain");
        System.out.println();

        try {
            ColorConverter.convert(SRgb.INSTANCE, BROKEN_SPACE, new double[] {255, 0, 0});
            System.out.println("ERROR: No exception thrown!");
        } catch (ArithmeticException e) {
            System.out.println("OK: " + e.getMessage());
        }
    }
}