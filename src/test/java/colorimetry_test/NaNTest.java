package colorimetry_test;

import colorimetry.engine.ColorConverter;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.BrokenSpace;

/**
 * Diagnostic test that forces a NaN through the conversion pipeline
 * to show the error message produced by ColorConverter, including the
 * step that produced the NaN and the full conversion chain.
 *
 * Uses {@link BrokenSpace}, whose fromParent deliberately produces NaN
 * from valid XYZ inputs, simulating a math bug.
 */
public final class NaNTest {
    /**
     * Converts a valid color into BrokenSpace and prints the resulting
     * exception message.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        System.out.println("=== NaN Error Message Test ===");
        System.out.println("Converting BT.709 Gamma [255, 0, 0] to BrokenSpace");
        System.out.println("Expected: ArithmeticException with conversion chain");
        System.out.println();

        try {
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0});
            System.out.println("ERROR: No exception thrown!");
        } catch (ArithmeticException e) {
            System.out.println("OK: " + e.getMessage());
        }
    }
}
