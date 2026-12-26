package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.BoxGrid;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.OffsetSpace;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gamut mapping far outside the gamut: bisection converges to the nearest
 * in-gamut color instead of stopping at a fixed iteration count, and a
 * missing bracket (anchor outside the gamut) is reported.
 *
 * Every step into a bounded space maps a color far outside the gamut inside
 * it. From a source with channel roles, the mapped color keeps the input's
 * hue and its clamped lightness, so only chroma is reduced. From any source
 * with a hue channel, it keeps the hue. Colors far outside the gamut map to
 * the nearest in-gamut color: bright XYZ goes to white, and a huge CIE Lab
 * a* stays red. When the source's midpoint is outside, the destination's
 * midpoint taken to the source is the anchor. An anchor outside the
 * destination's gamut throws IllegalStateException on every call, and the
 * cached anchor check never hides it. An overshoot of at most 1% of a
 * channel's range is mapped as well, at the input's hue, not clipped.
 */
class GamutMappingTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    /**
     * @return registered spaces that have a parent, with that parent or the
     *         space itself fully bounded (a step that can be gamut mapped)
     */
    static Stream<Named<ColorSpace>> boundedSteps() {
        return TestSpaces.registered(s -> s.parentSpace() != null && (s.parentSpace().isBounded() || s.isBounded()));
    }

    /**
     * @return registered cylindrical spaces whose step to the parent is
     *         gamut mapped (the parent is fully bounded)
     */
    static Stream<Named<ColorSpace>> cylindricalBoundedSteps() {
        return TestSpaces.registered(s -> s.isCylindrical() && s.parentSpace() != null && s.parentSpace().isBounded());
    }

    /**
     * @return gamut-mapped steps whose source has a hue and a lightness or
     *         value channel, over the snapshot spaces: the source, then the
     *         destination
     */
    static Stream<Arguments> lightnessSteps() {
        List<Arguments> steps = new ArrayList<>();

        for (ColorSpace space : GoldenConversionSnapshot.snapshotSpaces()) {
            ColorSpace parent = space.parentSpace();

            if (parent == null) {
                continue;
            }

            if (parent.isBounded() && lightnessChannel(space) >= 0) {
                steps.add(Arguments.of(Named.of(space.displayName(), space), Named.of(parent.displayName(), parent)));
            }

            if (space.isBounded() && lightnessChannel(parent) >= 0) {
                steps.add(Arguments.of(Named.of(parent.displayName(), parent), Named.of(space.displayName(), space)));
            }
        }

        return steps.stream();
    }

    /**
     * @param space space whose channels to search
     * @return the channel with the lightness or value role, or -1 if the
     *         space has none or no hue channel
     */
    private static int lightnessChannel(ColorSpace space) {
        if (!space.isCylindrical()) {
            return -1;
        }

        for (int i = 0; i < space.getMidPoint().length; i++) {
            ChannelRole role = space.channelRole(i);

            if (role == ChannelRole.LIGHTNESS || role == ChannelRole.VALUE) {
                return i;
            }
        }

        return -1;
    }

    /**
     * Values outside every channel's range by a quarter of it: the channel's
     * midpoint moved by three quarters of its range, up on even channels and
     * down on odd ones. Far enough to need mapping, near enough to stay in
     * the domain of every model (a PQ signal far above 1 has no inverse).
     *
     * @param space space of the values
     * @return raw values outside the space's gamut
     */
    private static double[] outside(ColorSpace space) {
        double[] raw = space.getMidPoint();

        for (int i = 0; i < raw.length; i++) {
            double range = space.componentMax(i) - space.componentMin(i);

            raw[i] += (i % 2 == 0 ? 0.75 : -0.75) * range;
        }

        return raw;
    }

    // The anchor is the destination's midpoint, inside its gamut whatever the source
    @ParameterizedTest
    @MethodSource("boundedSteps")
    void everyBoundedStepMaps(ColorSpace space) {
        ColorSpace parent = space.parentSpace();

        if (parent.isBounded()) {
            double[] up = ColorConverter.convert(space, parent, outside(space));

            assertTrue(parent.isWithinBounds(up, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> "up to " + parent.displayName() + ": " + Arrays.toString(up));
        }

        if (space.isBounded()) {
            double[] down = ColorConverter.convert(parent, space, outside(parent));

            assertTrue(space.isWithinBounds(down, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> "down from " + parent.displayName() + ": " + Arrays.toString(down));
        }
    }

    // The bisection runs at the input's hue: a straight line from a midpoint anchor at another hue passed through other hues
    @ParameterizedTest
    @MethodSource("cylindricalBoundedSteps")
    void mappingKeepsTheInputHue(ColorSpace space) {
        ColorSpace parent = space.parentSpace();
        int hue = space.hueChannel();

        for (int h = 0; h < 360; h += 15) {
            double[] raw = space.getMidPoint();
            raw[hue] = h;

            // Radial a quarter of its range above the maximum; without one (HWB), whiteness a quarter below 0
            int moved = space.hasRadialChannel() ? space.radialChannel() : (hue + 1) % raw.length;
            double range = space.componentMax(moved) - space.componentMin(moved);
            raw[moved] += (space.hasRadialChannel() ? 0.75 : -0.75) * range;

            double[] mapped = ColorConverter.convert(space, parent, raw);
            double[] back = space.fromParent(mapped);
            double difference = Math.abs(back[hue] - h);
            double angle = Math.min(difference, 360.0 - difference);
            String label = Arrays.toString(raw) + " -> " + parent.displayName() + " " + Arrays.toString(mapped) + " -> " + Arrays.toString(back);

            assertTrue(parent.isWithinBounds(mapped, 0.0, ColorConverter.GAMUT_TOLERANCE), label);
            assertTrue(angle < 1e-6, () -> label + ": hue moved " + angle);
        }
    }

    // An overshoot of at most 1% of a channel's range is mapped too, not clipped: a clip in RGB turned the hue
    @ParameterizedTest
    @MethodSource("cylindricalBoundedSteps")
    void smallOvershootKeepsTheInputHue(ColorSpace space) {
        ColorSpace parent = space.parentSpace();
        int hue = space.hueChannel();

        for (double[] raw : BoxGrid.points(space, 21)) {
            double[] converted = space.toParent(raw);

            if (parent.isWithinBounds(converted, 0.0, ColorConverter.GAMUT_TOLERANCE) || !parent.isWithinBounds(converted, 0.0, 0.01)) {
                continue;
            }

            double[] mapped = ColorConverter.convert(space, parent, raw);
            double[] back = space.fromParent(mapped);

            if (space.hasRadialChannel() && back[space.radialChannel()] <= 0.01 * (space.componentMax(space.radialChannel()) - space.componentMin(space.radialChannel()))) {
                continue;
            }

            double difference = Math.abs(back[hue] - raw[hue] % 360.0);
            double angle = Math.min(difference, 360.0 - difference);
            String label = Arrays.toString(raw) + " -> " + parent.displayName() + " " + Arrays.toString(mapped) + " -> " + Arrays.toString(back);

            assertTrue(parent.isWithinBounds(mapped, 0.0, ColorConverter.GAMUT_TOLERANCE), label);

            // The snap sets a channel within GAMUT_TOLERANCE of a bound onto it, which turns the hue by up to about 1e-6 degrees near a corner (HSP (18, 10, 95): 1.5e-6)
            assertTrue(angle < 1e-5, () -> label + ": hue moved " + angle);
        }
    }

    // HSP (306, 10, 95) is sRGB (257.33, 231.60, 254.76): R over by 0.92% of its range. Mapping keeps hue and brightness
    @Test
    void smallOvershootOfHspIsMappedAtItsHue() {
        double[] mapped = ColorConverter.convert(Hsp.INSTANCE, SRGB, new double[] {306.0, 10.0, 95.0});
        double[] back = Hsp.INSTANCE.fromParent(mapped);

        assertTrue(SRGB.isWithinBounds(mapped, 0.0, ColorConverter.GAMUT_TOLERANCE), Arrays.toString(mapped));
        assertTrue(Math.abs(back[0] - 306.0) < 1e-6, () -> "hue " + back[0]);
        assertTrue(Math.abs(back[2] - 95.0) < 1e-6, () -> "perceived brightness " + back[2]);
        assertTrue(back[1] > 8.0 && back[1] < 10.0, () -> "saturation " + back[1]);
    }

    // The anchor is the input's gray: mapping only reduces chroma, so lightness (clamped to its range) and hue stay
    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("lightnessSteps")
    void mappingKeepsTheInputLightnessAndHue(ColorSpace source, ColorSpace destination) {
        int hue = source.hueChannel();
        int lightness = lightnessChannel(source);
        int radial = source.radialChannel();
        double lightnessRange = source.componentMax(lightness) - source.componentMin(lightness);
        double radialRange = source.componentMax(radial) - source.componentMin(radial);
        int mapped = 0;

        for (int h = 0; h < 360; h += 15) {
            for (double l : new double[] {-0.25, 0.05, 0.5, 0.95, 1.25}) {
                for (double r : new double[] {1.25, 2.0}) {
                    double[] raw = source.getMidPoint();
                    raw[hue] = h;
                    raw[lightness] = source.componentMin(lightness) + l * lightnessRange;
                    raw[radial] = source.componentMin(radial) + r * radialRange;

                    if (destination.isWithinBounds(ColorConverter.convertRaw(source, destination, raw), 0.0, ColorConverter.GAMUT_TOLERANCE)) {
                        continue;
                    }

                    double[] out = ColorConverter.convert(source, destination, raw);
                    double[] back = ColorConverter.convertRaw(destination, source, out);
                    double expected = Math.max(source.componentMin(lightness), Math.min(source.componentMax(lightness), raw[lightness]));
                    double difference = Math.abs(back[hue] - h);
                    double angle = Math.min(difference, 360.0 - difference);
                    String label = Arrays.toString(raw) + " -> " + Arrays.toString(out) + " -> " + Arrays.toString(back);

                    mapped++;

                    // The snap moves a channel by at most GAMUT_TOLERANCE of its range, and the lightness with it (HSL (60, 125, 95): 6.3e-9)
                    assertTrue(Math.abs(back[lightness] - expected) <= ColorConverter.GAMUT_TOLERANCE * lightnessRange, () -> label + ": lightness moved");

                    // A result on the achromatic axis has no hue to keep; the snap turns the hue as it moves the lightness (HSL (255, 125, 95): 9.5e-7 degrees)
                    if (back[radial] > 1e-6 * radialRange) {
                        assertTrue(angle <= ColorConverter.GAMUT_TOLERANCE * source.componentMax(hue), () -> label + ": hue moved " + angle);
                    }
                }
            }
        }

        assertTrue(mapped > 0, "no input needed mapping");
    }

    @ParameterizedTest(name = "white x {0}")
    @ValueSource(doubles = {1e3, 1e5, 1e7})
    void veryBrightXyzMapsToWhite(double scale) {
        double[] white = XyzD65.INSTANCE.referenceWhite();
        double[] bright = {white[0] * scale, white[1] * scale, white[2] * scale};
        double[] out = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();

        assertArrayEquals(new double[] {255, 255, 255}, out, 1e-3, () -> "Got " + Arrays.toString(out));
    }

    @Test
    void hugeChromaKeepsDirection() {
        double[] out = ColorValue.of(CieLab.INSTANCE, 50, 1e8, 0).to(SRGB).get();

        assertTrue(out[0] > out[1] + 50, () -> "Lab(50, 1e8, 0) -> sRGB " + Arrays.toString(out));
    }

    @Test
    void anchorOutsideGamutThrows() {
        // The anchor check is cached per pair once it passes; a failing pair must keep throwing
        for (int call = 0; call < 2; call++) {
            IllegalStateException e = assertThrows(IllegalStateException.class, () ->
                ColorConverter.convert(XyzD65.INSTANCE, OffsetSpace.BROKEN, new double[] {50, 50, 50}));

            String message = e.getMessage();

            assertTrue(message.contains("CIE XYZ D65") && message.contains("BrokenOffsetSpace"), () -> "Spaces missing from message: " + message);
        }
    }

    // The midpoint of XYZ D65 is outside: the destination's midpoint, taken to XYZ D65, is the anchor
    @Test
    void destinationMidpointAnchorsWhenTheSourceMidpointIsOutside() {
        double[] out = ColorConverter.convert(XyzD65.INSTANCE, OffsetSpace.SHIFTED, new double[] {50, 50, 50});

        assertTrue(OffsetSpace.SHIFTED.isWithinBounds(out, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> "Got " + Arrays.toString(out));
        assertArrayEquals(new double[] {1.0, 1.0, 1.0}, out, 1e-6, () -> "Got " + Arrays.toString(out));
    }

    @Test
    void cachedAnchorStillMaps() {
        // Same pair in both directions and repeated: the cached check must not change results
        double[] bright = {95.0, 100.0, 108.9};
        double[] first = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();
        double[] back = ColorValue.of(SRGB, 255, 0, 0).to(XyzD65.INSTANCE).get();
        double[] second = ColorValue.of(XyzD65.INSTANCE, bright).to(SRGB).get();

        assertArrayEquals(first, second, 0.0);
        assertTrue(ColorTestUtil.allFinite(back));
        assertArrayEquals(new double[] {255, 255, 255}, second, 1e-3, () -> "Got " + Arrays.toString(second));
    }
}
