package colorimetry_test.unit;

import colorimetry.ColorValue;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.BrokenSpace;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NaN detection in the conversion pipeline.
 *
 * Uses {@link BrokenSpace}, whose fromParent produces NaN from valid input,
 * to check that a NaN result throws instead of being returned silently, and
 * that the message names the failing step and the conversion chain.
 */
class NaNDetectionTests {
    @Test
    void nanResultThrows() {
        assertThrows(ArithmeticException.class, () ->
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0}));
    }

    @Test
    void messageNamesStepAndChain() {
        ArithmeticException e = assertThrows(ArithmeticException.class, () ->
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0}));

        String message = e.getMessage();

        assertTrue(message.contains("BrokenSpace.fromParent()"), () -> "Step missing from message: " + message);
        assertTrue(message.contains("BT.709 Gamma -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace"), () -> "Chain missing from message: " + message);
    }

    @Test
    void colorValueConversionThrows() {
        ColorValue red = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0);

        assertThrows(ArithmeticException.class, () -> red.to(BrokenSpace.INSTANCE));
    }
}
