package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.DisplayP3;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Display names at fixed values. ColorSpace.nameWithParent gives the name
 * alone with the default parent, the parent in parentheses with another,
 * and rejects null arguments as the hue model bases reject them.
 * ColorValue.toString names the space by its display name, so two variants
 * of one class print differently, and ends with the alpha.
 */
class DisplayNameTests {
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

    @Test
    void namesTheSpaceByDisplayName() {
        String gamma = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0).toString();
        String linear = ColorValue.of(Bt709.INSTANCE, 255, 0, 0).toString();

        assertTrue(gamma.startsWith("sRGB["), gamma);
        assertTrue(linear.startsWith("BT.709 Linear["), linear);
    }

    @Test
    void endsWithTheAlpha() {
        assertEquals("sRGB[255.0, 0.0, 0.0] alpha=1.0", ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0).toString());
    }
}
