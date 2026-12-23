package colorimetry_test.unit;

import colorimetry.spaces.hue.Hsi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HSI hue is Gonzalez and Woods' angle (Digital Image Processing, 1992):
 * theta = arccos(((R - G) + (R - B)) / 2 / sqrt((R - G)^2 + (R - B)(G - B))),
 * 360 - theta when B > G. Taken by atan2, it keeps its precision where the
 * arccos ratio is near 1.
 */
class HsiHueTests {
    /**
     * The textbook formula, in degrees, for 8-bit values.
     *
     * @param r red
     * @param g green
     * @param b blue
     * @return hue in degrees
     */
    private static double textbookHue(double r, double g, double b) {
        double theta = Math.toDegrees(Math.acos(0.5 * ((r - g) + (r - b)) / Math.sqrt((r - g) * (r - g) + (r - b) * (g - b))));

        return b > g ? 360.0 - theta : theta;
    }

    // Where arccos is well conditioned (ratio within [-0.9, 0.9]) both give the same angle
    @Test
    void hueIsTheTextbookAngle() {
        int compared = 0;

        for (int r = 0; r < 256; r += 15) {
            for (int g = 0; g < 256; g += 15) {
                for (int b = 0; b < 256; b += 15) {
                    double den = Math.sqrt((double) (r - g) * (r - g) + (double) (r - b) * (g - b));

                    if (den == 0.0 || Math.abs(0.5 * ((r - g) + (r - b)) / den) > 0.9) {
                        continue;
                    }

                    double hue = Hsi.INSTANCE.fromParent(new double[] {r, g, b})[0];

                    assertEquals(textbookHue(r, g, b), hue, 1e-9, "(" + r + ", " + g + ", " + b + ")");
                    compared++;
                }
            }
        }

        assertTrue(compared > 1000, "compared " + compared);
    }

    // Before, arccos of a ratio near 1 left the hue of (80, 243, 243) 1.2e-6 degrees off after a round trip
    @Test
    void hueRoundTripsNearAPrimaryAxis() {
        double[] hsi = Hsi.INSTANCE.fromParent(new double[] {80, 243, 243});
        double[] again = Hsi.INSTANCE.fromParent(Hsi.INSTANCE.toParent(hsi));

        assertEquals(hsi[0], again[0], 1e-10);
    }
}
