package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.OffsetSpace;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gamut mapping far outside the gamut: bisection converges to the nearest
 * in-gamut color instead of stopping at a fixed iteration count, and a
 * missing bracket (anchor outside the gamut) is reported.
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

            assertTrue(parent.isWithinBounds(up, 1e-6, 0.0), () -> "up to " + parent.displayName() + ": " + Arrays.toString(up));
        }

        if (space.isBounded()) {
            double[] down = ColorConverter.convert(parent, space, outside(parent));

            assertTrue(space.isWithinBounds(down, 1e-6, 0.0), () -> "down from " + parent.displayName() + ": " + Arrays.toString(down));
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

            // Radial a quarter of its range above the maximum; without one (HwB), whiteness a quarter below 0
            int moved = space.hasRadialChannel() ? space.radialChannel() : (hue + 1) % raw.length;
            double range = space.componentMax(moved) - space.componentMin(moved);
            raw[moved] += (space.hasRadialChannel() ? 0.75 : -0.75) * range;

            double[] mapped = ColorConverter.convert(space, parent, raw);
            double[] back = space.fromParent(mapped);
            double difference = Math.abs(back[hue] - h);
            double angle = Math.min(difference, 360.0 - difference);
            String label = Arrays.toString(raw) + " -> " + parent.displayName() + " " + Arrays.toString(mapped) + " -> " + Arrays.toString(back);

            assertTrue(parent.isWithinBounds(mapped, 1e-6, 0.0), label);
            assertTrue(angle < 1e-6, () -> label + ": hue moved " + angle);
        }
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

        assertTrue(OffsetSpace.SHIFTED.isWithinBounds(out, 1e-6, 0.0), () -> "Got " + Arrays.toString(out));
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
