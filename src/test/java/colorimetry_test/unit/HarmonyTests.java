package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.Harmony;
import colorimetry.ValidationMode;
import colorimetry.engine.ColorConverter;
import colorimetry.harmony.AbstractHarmony;
import colorimetry.harmony.Triadic;
import colorimetry.mapping.HuePreserving;
import colorimetry.mapping.Stepwise;
import colorimetry.math.ColorMath;
import colorimetry.registry.HarmonyRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hwb;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.HarmonyFixture;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The color harmonies. Every registered harmony builds its members in its
 * native space from its hue offsets and lightness mixes exactly, the first
 * member being the color itself; ColorValue.harmony returns them in the
 * color's space with its alpha and mode, in an unmodifiable list.
 *
 * With the hue-preserving mapping, from the golden samples of every fully
 * bounded registered space, every member after the first is inside that
 * space's gamut, and a member of enough chroma whose lightness has its gray
 * inside the gamut keeps the OkLCh hue and lightness the harmony asks for.
 * A test harmony in HSB finds the hue and value channels by their roles; a
 * native space without a hue channel or a lightness channel is rejected.
 * Non-finite input gives NaN members, and no input array is written.
 */
class HarmonyTests {
    // Largest hue error of a member, in degrees
    private static final double HUE_TOLERANCE = 1e-4;

    // Largest lightness error of a member, in OkLCh units: reading the result back to OkLCh adds float error
    private static final double LIGHTNESS_TOLERANCE = 1e-11;

    // Fraction of OkLCh's chroma range above which a member has a hue to check
    private static final double CHROMA_FRACTION = 0.01;

    private static final ColorSpace LCH = Oklch.INSTANCE;
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    static Stream<Named<Harmony>> harmonies() {
        return HarmonyRegistry.INSTANCE.getEntries().stream().map(h -> Named.of(h.displayName(), h));
    }

    @Test
    void theRegistryHoldsTheNineHarmonies() {
        List<String> names = HarmonyRegistry.INSTANCE.getEntries().stream().map(Harmony::displayName).collect(Collectors.toList());

        assertEquals(Arrays.asList("Complementary", "Triadic", "Square", "Analogous", "Split-complementary", "Tetradic", "Double split-complementary", "Monochromatic", "Shades"), names);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("harmonies")
    void membersMatchTheOffsetsAndMixes(Harmony harmony) {
        AbstractHarmony h = (AbstractHarmony) harmony;
        ColorSpace space = h.nativeSpace();

        assertSame(LCH, space);

        for (double[] raw : GoldenConversionSnapshot.samples(space)) {
            double[] copy = raw.clone();
            double[][] members = h.harmonyNative(raw);

            assertArrayEquals(copy, raw);
            assertEquals(h.memberCount(), members.length);
            assertArrayEquals(raw, members[0]);

            // OkLCh: lightness in channel 0, hue in channel 2
            for (int i = 0; i < members.length; i++) {
                assertArrayEquals(expectedMember(space, raw, h.hueOffset(i), h.lightnessMix(i), 2, 0), members[i], () -> Arrays.toString(raw));
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("harmonies")
    void colorValueHarmonyKeepsSpaceAlphaAndMode(Harmony harmony) {
        ColorValue color = ColorValue.of(ValidationMode.RESOLVE, SRGB, new double[] {200.0, 80.0, 40.0}, 0.4);
        List<ColorValue> members = color.harmony(harmony);
        int count = ((AbstractHarmony) harmony).memberCount();

        assertEquals(count, members.size());
        assertArrayEquals(color.get(), members.get(0).get());

        for (ColorValue member : members) {
            assertSame(SRGB, member.getSpace());
            assertEquals(0.4, member.alpha());
            assertEquals(ValidationMode.RESOLVE, member.mode());
        }

        assertThrows(UnsupportedOperationException.class, () -> members.add(color));
        assertEquals(color.harmony(harmony, HuePreserving.INSTANCE).toString(), members.toString());
        assertEquals(count, color.harmony(harmony, Stepwise.INSTANCE).size());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundedSpaces")
    void huePreservingMembersKeepHueAndLightness(ColorSpace space) {
        double threshold = CHROMA_FRACTION * (LCH.componentMax(1) - LCH.componentMin(1));

        for (Harmony harmony : HarmonyRegistry.INSTANCE.getEntries()) {
            for (double[] raw : GoldenConversionSnapshot.samples(space)) {
                double[] copy = raw.clone();
                double[][] members = harmony.harmony(space, raw, HuePreserving.INSTANCE);
                double[] input = ColorConverter.convertRaw(space, LCH, raw);
                double[][] intended = harmony.harmonyNative(input);

                assertArrayEquals(copy, raw, "input written");
                assertArrayEquals(raw, members[0]);

                for (int i = 1; i < members.length; i++) {
                    double[] member = members[i];
                    String label = harmony.displayName() + " " + i + " of " + space.displayName() + " " + Arrays.toString(raw) + ": " + Arrays.toString(member);

                    if (!isFinite(input)) {
                        continue;
                    }

                    assertTrue(isFinite(member), () -> label + " not finite");
                    assertTrue(space.isWithinGamut(member, 0.0, ColorConverter.GAMUT_TOLERANCE), () -> label + " outside the gamut");

                    double[] back = ColorConverter.convertRaw(space, LCH, member);
                    double[] gray = ColorConverter.convertRaw(LCH, space, new double[] {intended[i][0], 0.0, intended[i][2]});

                    if (back[1] <= threshold || !space.isWithinGamut(gray, 0.0, ColorConverter.GAMUT_TOLERANCE)) {
                        continue;
                    }

                    double difference = Math.abs(back[2] - intended[i][2]) % 360.0;
                    double angle = Math.min(difference, 360.0 - difference);

                    assertTrue(angle <= HUE_TOLERANCE, () -> label + " hue moved " + angle);
                    assertEquals(intended[i][0], back[0], LIGHTNESS_TOLERANCE, () -> label + " lightness moved");
                }
            }
        }
    }

    // HSB has its hue in channel 0 and its value (brightness, role VALUE) in channel 2
    @Test
    void aHarmonyInHsbFindsItsChannelsByRole() {
        HarmonyFixture harmony = new HarmonyFixture(Hsb.INSTANCE, new double[] {0.0, 120.0, -60.0}, new double[] {0.0, 0.5, -0.5});
        double[] raw = {300.0, 50.0, 40.0};
        double[][] members = harmony.harmonyNative(raw);

        assertArrayEquals(raw, members[0]);
        assertArrayEquals(expectedMember(Hsb.INSTANCE, raw, 120.0, 0.5, 0, 2), members[1]);
        assertArrayEquals(expectedMember(Hsb.INSTANCE, raw, -60.0, -0.5, 0, 2), members[2]);
        assertEquals(60.0, members[1][0]);
        assertEquals(240.0, members[2][0]);

        ColorValue color = ColorValue.of(SRGB, 200.0, 80.0, 40.0);
        List<ColorValue> fromSrgb = color.harmony(harmony, Stepwise.INSTANCE);

        assertEquals(3, fromSrgb.size());
        assertArrayEquals(ColorValue.of(Hsb.INSTANCE, harmony.harmonyNative(color.to(Hsb.INSTANCE).get())[1]).to(SRGB).get(), fromSrgb.get(1).get(), 1e-9);
    }

    // Oklab has a lightness but no hue; HWB has a hue but no lightness or value
    @Test
    void aNativeSpaceWithoutHueOrLightnessIsRejected() {
        double[] offsets = {0.0, 180.0};
        double[] mixes = {0.0, 0.0};

        assertThrows(IllegalArgumentException.class, () -> new HarmonyFixture(Oklab.INSTANCE, offsets, mixes));
        assertThrows(IllegalArgumentException.class, () -> new HarmonyFixture(Hwb.INSTANCE, offsets, mixes));
        assertThrows(IllegalArgumentException.class, () -> new HarmonyFixture(LCH, new double[] {30.0, 180.0}, mixes));
        assertThrows(IllegalArgumentException.class, () -> new HarmonyFixture(LCH, offsets, new double[] {0.0, 1.5}));
        assertThrows(IllegalArgumentException.class, () -> new HarmonyFixture(LCH, offsets, new double[] {0.0}));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("harmonies")
    void nonFiniteInputGivesNaNMembers(Harmony harmony) {
        double[] raw = {Double.NaN, 100.0, 50.0};
        double[][] members = harmony.harmony(SRGB, raw, HuePreserving.INSTANCE);

        assertArrayEquals(raw, members[0]);

        for (int i = 1; i < members.length; i++) {
            assertArrayEquals(new double[] {Double.NaN, Double.NaN, Double.NaN}, members[i]);
        }

        assertArrayEquals(new double[] {Double.NaN, 100.0, 50.0}, raw);
    }

    /**
     * Fully bounded registered spaces: those the hue-preserving mapping
     * brings every member into.
     */
    static Stream<Named<ColorSpace>> boundedSpaces() {
        return TestSpaces.registered().filter(n -> n.getPayload().isBounded());
    }

    /**
     * The member the documented rule gives: the offset added to the hue and
     * wrapped (an offset of 0 keeps it), the lightness mixed toward its
     * minimum or maximum, every other channel kept.
     */
    private static double[] expectedMember(ColorSpace space, double[] raw, double offset, double mix, int hue, int lightness) {
        double[] member = raw.clone();
        double min = space.componentMin(lightness);
        double max = space.componentMax(lightness);

        if (offset != 0.0) {
            member[hue] = ColorMath.wrap(raw[hue] + offset, space.componentMax(hue));
        }

        if (mix < 0.0) {
            member[lightness] = min + (raw[lightness] - min) * (1.0 + mix);
        } else if (mix > 0.0) {
            member[lightness] = raw[lightness] + mix * (max - raw[lightness]);
        }

        return member;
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
