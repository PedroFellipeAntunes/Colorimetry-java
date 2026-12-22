package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.DisplayP3;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * ColorSpace.nameWithParent at fixed values: the name alone with the default
 * parent, the parent in parentheses with another, and null arguments
 * rejected as the hue model bases reject them.
 */
class NameWithParentTests {
    @Test
    void defaultParentGivesTheNameAlone() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        assertEquals("HSB", ColorSpace.nameWithParent("HSB", srgb, srgb));
    }

    @Test
    void otherParentIsAddedInParentheses() {
        assertEquals("HSB (Display P3 Gamma)", ColorSpace.nameWithParent("HSB", DisplayP3.INSTANCE.gamma(), Bt709.INSTANCE.gamma()));

        // The default parent is compared by identity: the linear variant is another parent
        assertEquals("HSB (BT.709 Linear)", ColorSpace.nameWithParent("HSB", Bt709.INSTANCE, Bt709.INSTANCE.gamma()));
    }

    @Test
    void nullArgumentsAreRejected() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        assertThrows(IllegalArgumentException.class, () -> ColorSpace.nameWithParent(null, srgb, srgb));
        assertThrows(IllegalArgumentException.class, () -> ColorSpace.nameWithParent("HSB", null, srgb));
        assertThrows(IllegalArgumentException.class, () -> ColorSpace.nameWithParent("HSB", srgb, null));
    }
}
