package colorimetry_test.unit;

import colorimetry.engine.ColorConverter;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * With CSS Color 4's XYZ to LMS matrix (section 19, "recalculated for 64bit
 * precision"), D65 white and sRGB white map to Oklab (1, 0, 0) within
 * rounding. Ottosson's 10-digit M1 left them at chroma 8.5e-11.
 */
class OklabWhiteTests {
    /**
     * @param lab Oklab values
     * @param label name of the white
     */
    private static void assertNeutralWhite(double[] lab, String label) {
        assertEquals(1.0, lab[0], 1e-15, label + " L");
        assertTrue(Math.hypot(lab[1], lab[2]) < 1e-15, () -> label + " chroma " + Math.hypot(lab[1], lab[2]));
    }

    @Test
    void d65WhiteIsNeutral() {
        assertNeutralWhite(ColorConverter.convertRaw(XyzD65.INSTANCE, Oklab.INSTANCE, XyzD65.INSTANCE.referenceWhite()), "D65 white");
    }

    @Test
    void srgbWhiteIsNeutral() {
        assertNeutralWhite(ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), Oklab.INSTANCE, new double[] {255, 255, 255}), "sRGB white");
    }
}
