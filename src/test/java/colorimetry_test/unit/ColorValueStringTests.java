package colorimetry_test.unit;

import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ColorValue.toString names the space by its display name, so two
 * variants of one class print differently, and ends with the alpha.
 */
class ColorValueStringTests {
    @Test
    void namesTheSpaceByDisplayName() {
        String gamma = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0).toString();
        String linear = ColorValue.of(Bt709.INSTANCE, 255, 0, 0).toString();

        assertTrue(gamma.startsWith("BT.709 Gamma["), gamma);
        assertTrue(linear.startsWith("BT.709 Linear["), linear);
    }

    @Test
    void endsWithTheAlpha() {
        assertEquals("BT.709 Gamma[255.0, 0.0, 0.0] alpha=1.0", ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0).toString());
    }
}
