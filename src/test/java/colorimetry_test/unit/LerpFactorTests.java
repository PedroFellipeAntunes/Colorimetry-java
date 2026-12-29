package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The factor t of ColorValue.lerp follows the first color's validation
 * mode: NONE uses it as given, so a t outside [0, 1] extrapolates values
 * and alpha, and a non-finite t gives NaN in every value and the alpha;
 * RESOLVE clamps t to [0, 1], reading positive infinity as 1, negative
 * infinity as 0 and NaN as 0.5; ERROR throws for a
 * t outside [0, 1] or not finite, naming t. A t inside [0, 1] gives the
 * same result in every mode.
 */
class LerpFactorTests {
    private static final ColorSpace LAB = Oklab.INSTANCE;

    private static ColorValue from(ValidationMode mode) {
        return ColorValue.of(mode, LAB, new double[] {0.2, 0.0, 0.1}, 0.2);
    }

    private static ColorValue to(ValidationMode mode) {
        return ColorValue.of(mode, LAB, new double[] {0.6, 0.1, -0.1}, 0.6);
    }

    @Test
    void insideTheRangeEveryModeAgrees() {
        for (ValidationMode mode : ValidationMode.values()) {
            for (double t : new double[] {0.0, 0.25, 0.5, 1.0}) {
                ColorValue result = from(mode).lerp(to(mode), t);

                assertArrayEquals(new double[] {0.2 + 0.4 * t, 0.1 * t, 0.1 - 0.2 * t}, result.get(), 1e-15, () -> mode + " values");
                assertEquals(0.2 + 0.4 * t, result.alpha(), 1e-15, () -> mode + " alpha");
                assertEquals(mode, result.mode());
            }
        }
    }

    @Test
    void noneExtrapolates() {
        ColorValue past = from(ValidationMode.NONE).lerp(to(ValidationMode.NONE), 1.5);
        ColorValue before = from(ValidationMode.NONE).lerp(to(ValidationMode.NONE), -0.5);

        assertArrayEquals(new double[] {0.8, 0.15, -0.2}, past.get(), 1e-15);
        assertEquals(0.8, past.alpha(), 1e-15);
        assertArrayEquals(new double[] {0.0, -0.05, 0.2}, before.get(), 1e-15);
        assertEquals(0.0, before.alpha(), 1e-15);

        // Alpha leaves [0, 1] too: NONE does not check it
        assertEquals(1.2, from(ValidationMode.NONE).lerp(to(ValidationMode.NONE), 2.5).alpha(), 1e-15);
    }

    @Test
    void noneGivesNaNForANonFiniteT() {
        for (double t : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            ColorValue result = from(ValidationMode.NONE).lerp(to(ValidationMode.NONE), t);

            assertArrayEquals(new double[] {Double.NaN, Double.NaN, Double.NaN}, result.get(), () -> "t = " + t);
            assertTrue(Double.isNaN(result.alpha()), () -> "alpha at t = " + t);
        }

        // Equal channels too: an infinite t would give NaN there and infinity elsewhere
        ColorValue hue = ColorValue.of(Oklch.INSTANCE, 0.5, 0.1, 30.0).lerp(ColorValue.of(Oklch.INSTANCE, 0.5, 0.2, 90.0), Double.POSITIVE_INFINITY);

        assertArrayEquals(new double[] {Double.NaN, Double.NaN, Double.NaN}, hue.get());
    }

    @Test
    void resolveClamps() {
        ColorValue past = from(ValidationMode.RESOLVE).lerp(to(ValidationMode.RESOLVE), 1.5);
        ColorValue before = from(ValidationMode.RESOLVE).lerp(to(ValidationMode.RESOLVE), -0.5);

        assertArrayEquals(to(ValidationMode.RESOLVE).get(), past.get(), 1e-15);
        assertEquals(0.6, past.alpha(), 1e-15);
        assertArrayEquals(from(ValidationMode.RESOLVE).get(), before.get(), 1e-15);
        assertEquals(0.2, before.alpha(), 1e-15);

        double[][] cases = {{Double.POSITIVE_INFINITY, 1.0}, {Double.NEGATIVE_INFINITY, 0.0}, {Double.NaN, 0.5}};

        for (double[] c : cases) {
            ColorValue read = from(ValidationMode.RESOLVE).lerp(to(ValidationMode.RESOLVE), c[0]);
            ColorValue expected = from(ValidationMode.RESOLVE).lerp(to(ValidationMode.RESOLVE), c[1]);

            assertArrayEquals(expected.get(), read.get(), 0.0, () -> "t = " + c[0]);
            assertEquals(expected.alpha(), read.alpha(), 0.0, () -> "t = " + c[0]);
        }
    }

    @Test
    void errorThrowsNamingT() {
        for (double t : new double[] {-0.5, -1e-12, 1.0 + 1e-12, 1.5, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> from(ValidationMode.ERROR).lerp(to(ValidationMode.ERROR), t), () -> "t = " + t);

            assertTrue(e.getMessage().startsWith("t: "), e::getMessage);
        }
    }
}
