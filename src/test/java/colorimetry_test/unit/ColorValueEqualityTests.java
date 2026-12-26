package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ColorValue.equals and hashCode: two colors are equal when they have the
 * same space (the same instance), the same stored values and the same
 * alpha; the validation mode does not take part. NaN equals NaN, 0.0 and
 * -0.0 differ, equal colors have equal hash codes, and a color works as a
 * HashSet element and a HashMap key.
 */
class ColorValueEqualityTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    @Test
    void sameSpaceValuesAndAlphaAreEqual() {
        ColorValue a = ColorValue.of(SRGB, new double[] {10.5, 20.0, 30.0}, 0.5);
        ColorValue b = ColorValue.of(SRGB, new double[] {10.5, 20.0, 30.0}, 0.5);

        assertEquals(a, b);
        assertEquals(b, a);
        assertEquals(a, a);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void eachDifferenceMakesThemUnequal() {
        ColorValue base = ColorValue.of(SRGB, new double[] {10.0, 20.0, 30.0}, 0.5);

        assertNotEquals(base, ColorValue.of(SRGB, new double[] {11.0, 20.0, 30.0}, 0.5));
        assertNotEquals(base, ColorValue.of(SRGB, new double[] {10.0, 21.0, 30.0}, 0.5));
        assertNotEquals(base, ColorValue.of(SRGB, new double[] {10.0, 20.0, 31.0}, 0.5));
        assertNotEquals(base, ColorValue.of(SRGB, new double[] {10.0, 20.0, 30.0}, 0.6));
        assertNotEquals(base, ColorValue.of(Bt709.INSTANCE.linear(), new double[] {10.0, 20.0, 30.0}, 0.5));
        assertNotEquals(base, ColorValue.of(Hsb.INSTANCE, new double[] {10.0, 20.0, 30.0}, 0.5));
        assertFalse(base.equals(null));
        assertFalse(base.equals("sRGB[10.0, 20.0, 30.0] alpha=0.5"));
    }

    // get() rounds sRGB, but equals compares the stored values: 10.4 and 10.0 both read as 10
    @Test
    void storedValuesAreComparedNotFormattedOnes() {
        ColorValue stored = ColorValue.of(SRGB, 10.4, 20.0, 30.0);
        ColorValue rounded = ColorValue.of(SRGB, 10.0, 20.0, 30.0);

        assertEquals(stored.get(0), rounded.get(0));
        assertNotEquals(stored, rounded);
    }

    @Test
    void theModeDoesNotTakePart() {
        ColorValue none = ColorValue.of(ValidationMode.NONE, SRGB, 10.0, 20.0, 30.0);
        ColorValue strict = ColorValue.of(ValidationMode.ERROR, SRGB, 10.0, 20.0, 30.0);
        ColorValue resolved = none.withMode(ValidationMode.RESOLVE);

        assertEquals(none, strict);
        assertEquals(none, resolved);
        assertEquals(none.hashCode(), strict.hashCode());
        assertEquals(none.hashCode(), resolved.hashCode());
    }

    @Test
    void nanEqualsNanAndSignedZerosDiffer() {
        ColorValue nan = ColorValue.of(Oklab.INSTANCE, Double.NaN, 0.1, 0.2);

        assertEquals(nan, ColorValue.of(Oklab.INSTANCE, Double.NaN, 0.1, 0.2));
        assertEquals(nan.hashCode(), ColorValue.of(Oklab.INSTANCE, Double.NaN, 0.1, 0.2).hashCode());
        assertEquals(ColorValue.of(Oklab.INSTANCE, new double[] {0.5, 0.1, 0.2}, Double.NaN), ColorValue.of(Oklab.INSTANCE, new double[] {0.5, 0.1, 0.2}, Double.NaN));
        assertNotEquals(ColorValue.of(Oklab.INSTANCE, 0.5, 0.0, 0.2), ColorValue.of(Oklab.INSTANCE, 0.5, -0.0, 0.2));
    }

    @Test
    void worksInHashSetAndHashMap() {
        Set<ColorValue> set = new HashSet<>();
        set.add(ColorValue.of(SRGB, 255.0, 0.0, 0.0));
        set.add(ColorValue.of(ValidationMode.ERROR, SRGB, 255.0, 0.0, 0.0));
        set.add(ColorValue.of(SRGB, 0.0, 255.0, 0.0));

        assertEquals(2, set.size());
        assertTrue(set.contains(ColorValue.of(SRGB, 255.0, 0.0, 0.0)));
        assertFalse(set.contains(ColorValue.of(SRGB, new double[] {255.0, 0.0, 0.0}, 0.5)));

        Map<ColorValue, String> names = new HashMap<>();
        names.put(ColorValue.of(SRGB, 255.0, 0.0, 0.0), "red");
        names.put(ColorValue.of(SRGB, 0.0, 0.0, 255.0), "blue");
        names.put(ColorValue.of(ValidationMode.RESOLVE, SRGB, 255.0, 0.0, 0.0), "still red");

        assertEquals(2, names.size());
        assertEquals("still red", names.get(ColorValue.of(SRGB, 255.0, 0.0, 0.0)));
        assertEquals("blue", names.get(ColorValue.of(SRGB, 0.0, 0.0, 255.0)));
    }
}
