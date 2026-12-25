package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.perceptual.ICtCp;
import colorimetry.spaces.perceptual.Xyb;
import colorimetry.spaces.rgb.AcesCg;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.spaces.rgb.DisplayP3;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which steps of a conversion path apply their bound. A step into a bounded
 * space applies it when every space after it up to the target is bounded,
 * or every space before it back to the source, the source included, is
 * bounded; a step that lies between unbounded spaces of the path passes its
 * values unchecked.
 *
 * Round trips through XYB and ICtCp, whose bounded parents (BT.709 Linear,
 * BT.2020 Linear) lie between unbounded spaces on the way to and from them,
 * are exact from Display P3 Gamma, BT.2020 Gamma and ACEScg: a color outside
 * the parent's gamut is not cut.
 *
 * For every ordered pair of registered spaces, on the golden samples of the
 * source, converting in one go gives the same bits as converting first to
 * the last space of the path's bounded start (the source and the bounded
 * spaces right after it) and then on, and as converting first to the first
 * space of the path's bounded end (the target and the bounded spaces right
 * before it) and then on. A step on either bounded side that went unchecked
 * would make the conversion in one go differ.
 */
class BoundedPathTests {
    // Round trip tolerance, in units of the channel's range
    private static final double ROUND_TRIP_TOLERANCE = 1e-9;

    // Grid points per channel of the round trip sources
    private static final int GRID = 18;

    /**
     * @return the round trip sources and intermediates
     */
    static Stream<Arguments> roundTrips() {
        List<Arguments> cases = new ArrayList<>();

        for (ColorSpace source : new ColorSpace[] {DisplayP3.INSTANCE.gamma(), Bt2020.INSTANCE.gamma(), AcesCg.INSTANCE}) {
            for (ColorSpace via : new ColorSpace[] {Xyb.INSTANCE, ICtCp.INSTANCE}) {
                cases.add(Arguments.of(Named.of(source.displayName(), source), Named.of(via.displayName(), via)));
            }
        }

        return cases.stream();
    }

    @ParameterizedTest(name = "{0} through {1}")
    @MethodSource("roundTrips")
    void roundTripThroughAnUnboundedSpaceIsExact(ColorSpace source, ColorSpace via) {
        // ACEScg's range is nominal; its grid covers [0, 1], the AP1 gamut up to its white
        double max = source == AcesCg.INSTANCE ? 1.0 : source.componentMax(0);

        for (int r = 0; r < GRID; r++) {
            for (int g = 0; g < GRID; g++) {
                for (int b = 0; b < GRID; b++) {
                    double[] raw = {r * max / (GRID - 1), g * max / (GRID - 1), b * max / (GRID - 1)};
                    double[] back = ColorConverter.convert(via, source, ColorConverter.convert(source, via, raw));

                    for (int i = 0; i < raw.length; i++) {
                        double tolerance = ROUND_TRIP_TOLERANCE * max;

                        assertTrue(Math.abs(back[i] - raw[i]) <= tolerance, () -> Arrays.toString(raw) + " came back as " + Arrays.toString(back));
                    }
                }
            }
        }
    }

    /**
     * @return every registered space
     */
    static Stream<Named<ColorSpace>> registeredSpaces() {
        return TestSpaces.registered();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registeredSpaces")
    void stepsOnABoundedSideAreChecked(ColorSpace source) {
        List<double[]> samples = GoldenConversionSnapshot.samples(source);

        for (ColorSpace target : TestSpaces.registered().map(Named::getPayload).collect(Collectors.toList())) {
            if (target == source) {
                continue;
            }

            List<ColorSpace> path = path(source, target);
            int start = 0;

            while (start + 1 < path.size() && path.get(start).isBounded() && path.get(start + 1).isBounded()) {
                start++;
            }

            int end = path.size() - 1;

            while (end > 0 && path.get(end).isBounded() && path.get(end - 1).isBounded()) {
                end--;
            }

            for (int split : new int[] {start, end}) {
                // A split at the source, the target or an unbounded space checks nothing
                if (split == 0 || split == path.size() - 1 || !path.get(split).isBounded()) {
                    continue;
                }

                ColorSpace middle = path.get(split);

                for (double[] raw : samples) {
                    double[] direct = ColorConverter.convert(source, target, raw);
                    double[] inTwo = ColorConverter.convert(middle, target, ColorConverter.convert(source, middle, raw));

                    assertArrayEquals(direct, inTwo, () -> source.displayName() + " -> " + middle.displayName() + " -> " + target.displayName() + " " + Arrays.toString(raw));
                }
            }
        }
    }

    /**
     * Conversion path from a source up to the lowest common ancestor and
     * down to a target.
     *
     * @param source first space
     * @param target last space
     * @return the spaces of the path, source first
     */
    private static List<ColorSpace> path(ColorSpace source, ColorSpace target) {
        List<ColorSpace> up = chain(source);
        List<ColorSpace> down = chain(target);
        Set<ColorSpace> upSet = new HashSet<>(up);
        int lcaInDown = 0;

        while (!upSet.contains(down.get(lcaInDown))) {
            lcaInDown++;
        }

        List<ColorSpace> path = new ArrayList<>(up.subList(0, up.indexOf(down.get(lcaInDown)) + 1));

        for (int i = lcaInDown - 1; i >= 0; i--) {
            path.add(down.get(i));
        }

        return path;
    }

    /**
     * @param space starting space
     * @return the space and its ancestors up to the root
     */
    private static List<ColorSpace> chain(ColorSpace space) {
        List<ColorSpace> chain = new ArrayList<>();

        for (ColorSpace s = space; s != null; s = s.parentSpace()) {
            chain.add(s);
        }

        return chain;
    }
}
