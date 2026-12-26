package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ColorConverter.convertIfInGamut gives null exactly when convert maps or
 * clips at a step, and otherwise the result of convert, bit for bit.
 *
 * The expected answer comes from a walk written here from the documented
 * rules: the path up from the source to the shared ancestor and down to the
 * target; the bound of a step into a bounded space applies when every later
 * space or every earlier space, the source included, is bounded, and a step
 * into a space that is not bounded is always checked; in a fully bounded
 * space a value outside its bounds by more than GAMUT_TOLERANCE of the range
 * is mapped, and a bounded channel other than the hue within that tolerance
 * of a bound is set to it; in a partially bounded space a value outside its
 * bounds is clipped. Every registered space is a source, with its golden
 * samples, and a target. No input array is written.
 */
class ConvertIfInGamutTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#registered")
    void goldenSamplesMatchTheDocumentedWalk(ColorSpace source) {
        for (ColorSpace target : targets()) {
            for (double[] raw : GoldenConversionSnapshot.samples(source)) {
                double[] copy = raw.clone();
                double[] expected = documentedWalk(source, target, raw);
                double[] actual = ColorConverter.convertIfInGamut(source, target, raw);
                String label = source.displayName() + " " + Arrays.toString(raw) + " -> " + target.displayName();

                assertArrayEquals(copy, raw, () -> label + ": input written");
                assertTrue(Arrays.equals(expected, actual), () -> label + ": expected " + Arrays.toString(expected) + ", was " + Arrays.toString(actual));

                if (actual != null) {
                    assertTrue(Arrays.equals(ColorConverter.convert(source, target, raw), actual), () -> label + ": differs from convert");
                }
            }
        }
    }

    // OkLCh chroma 0.05 at hue 150 is inside sRGB, chroma 0.3 is outside, and an OkLCh lightness of 1.2 is clipped in Oklab
    @Test
    void nullOnlyOutsideTheGamut() {
        double[] inside = {0.6, 0.05, 150.0};

        assertArrayEquals(ColorConverter.convert(Oklch.INSTANCE, SRGB, inside), ColorConverter.convertIfInGamut(Oklch.INSTANCE, SRGB, inside));
        assertNull(ColorConverter.convertIfInGamut(Oklch.INSTANCE, SRGB, new double[] {0.6, 0.3, 150.0}));
        assertNull(ColorConverter.convertIfInGamut(Oklch.INSTANCE, SRGB, new double[] {1.2, 0.0, 0.0}));
    }

    // Non-finite input gives NaN in every channel, as convert does, not null
    @Test
    void nonFiniteInputGivesNaN() {
        double[] result = ColorConverter.convertIfInGamut(Oklch.INSTANCE, SRGB, new double[] {Double.NaN, 0.1, 30.0});

        assertNotNull(result);
        assertArrayEquals(new double[] {Double.NaN, Double.NaN, Double.NaN}, result);
    }

    /**
     * Converts along the path by the documented rules.
     *
     * @return the result, or null where a step would be mapped or clipped
     */
    private static double[] documentedWalk(ColorSpace source, ColorSpace target, double[] raw) {
        if (source == target) {
            return isFinite(raw) ? raw.clone() : nan(raw.length);
        }

        List<ColorSpace> path = path(source, target);
        int length = path.size();
        boolean[] checked = new boolean[length];
        boolean laterBounded = true;

        for (int k = length - 1; k >= 1; k--) {
            boolean bounded = path.get(k).isBounded();
            checked[k] = !bounded || laterBounded;
            laterBounded = laterBounded && bounded;
        }

        boolean earlierBounded = source.isBounded();

        for (int k = 1; k < length; k++) {
            checked[k] = checked[k] || earlierBounded;
            earlierBounded = earlierBounded && path.get(k).isBounded();
        }

        double[] current = raw.clone();

        for (int k = 1; k < length; k++) {
            ColorSpace from = path.get(k - 1);
            ColorSpace to = path.get(k);
            current = from.parentSpace() == to ? from.toParent(current) : to.fromParent(current);

            if (!isFinite(current) || !checked[k]) {
                continue;
            }

            if (to.isBounded()) {
                if (!snap(to, current)) {
                    return null;
                }
            } else if (!to.isWithinBounds(current, 0.0, ColorConverter.GAMUT_TOLERANCE)) {
                return null;
            }
        }

        return isFinite(raw) && isFinite(current) ? current : nan(current.length);
    }

    /**
     * Checks the values of a fully bounded space and sets each bounded
     * channel other than the hue within the tolerance of a bound onto it.
     *
     * @return false if a bounded channel is outside its bounds by more than
     *         the tolerance
     */
    private static boolean snap(ColorSpace space, double[] values) {
        int hue = space.isCylindrical() ? space.hueChannel() : -1;

        for (int i = 0; i < values.length; i++) {
            if (!space.isChannelBounded(i)) {
                continue;
            }

            double min = space.componentMin(i);
            double max = space.componentMax(i);
            double tolerance = ColorConverter.GAMUT_TOLERANCE * (max - min);

            if (!(values[i] >= min - tolerance && values[i] <= max + tolerance)) {
                return false;
            }

            if (i == hue) {
                continue;
            }

            if (values[i] < min + tolerance) {
                values[i] = min;
            } else if (values[i] > max - tolerance) {
                values[i] = max;
            }
        }

        return true;
    }

    /**
     * @return the spaces from the source up to the shared ancestor and down
     *         to the target, both included
     */
    private static List<ColorSpace> path(ColorSpace source, ColorSpace target) {
        List<ColorSpace> up = chain(source);
        List<ColorSpace> down = chain(target);
        List<ColorSpace> path = new ArrayList<>();
        int shared = 0;

        while (!down.contains(up.get(shared))) {
            shared++;
        }

        path.addAll(up.subList(0, shared + 1));

        for (int i = down.indexOf(up.get(shared)) - 1; i >= 0; i--) {
            path.add(down.get(i));
        }

        return path;
    }

    private static List<ColorSpace> chain(ColorSpace space) {
        List<ColorSpace> chain = new ArrayList<>();

        for (ColorSpace s = space; s != null; s = s.parentSpace()) {
            chain.add(s);
        }

        return chain;
    }

    private static List<ColorSpace> targets() {
        return TestSpaces.registered().map(Named::getPayload).collect(Collectors.toList());
    }

    private static double[] nan(int count) {
        double[] values = new double[count];
        Arrays.fill(values, Double.NaN);

        return values;
    }

    private static boolean isFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }
}
