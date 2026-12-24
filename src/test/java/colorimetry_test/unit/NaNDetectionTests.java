package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.ColorTestUtil;
import colorimetry_test.utils.BrokenSpace;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Non-finite values in the conversion pipeline. Uses {@link BrokenSpace},
 * whose fromParent produces NaN from valid input, to check that a NaN
 * result from finite input throws ArithmeticException instead of being
 * returned silently, and that the message names the failing step and the
 * conversion chain.
 *
 * NaN or infinity in each channel of every registered space, converted to
 * every registered space by to() and convertRaw in NONE and RESOLVE mode,
 * never gives a finite result, and alpha is kept. Where a space drops the
 * value, every channel of the result is NaN. Every space's toParent and
 * fromParent, called directly, never give an all-finite result for NaN or
 * infinity in a channel that affects the output, and a NaN reaches every
 * output channel that depends on that input channel. In every space,
 * RESOLVE keeps NaN and infinity in any channel and the alpha, and ERROR
 * rejects them.
 */
class NaNDetectionTests {
    private static final double[] BAD = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    /** Alpha of the converted colors; conversions must keep it. */
    private static final double ALPHA = 0.25;

    /** Fractions of every channel's range that place the base colors of the direct conversion tests. */
    private static final double[] BASE_FRACTIONS = {0.25, 0.5, 0.75};

    /**
     * Supplies every registered space.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> spaces() {
        return TestSpaces.registered();
    }

    /**
     * Converts colors of a source space with one non-finite channel to every
     * registered space, through {@link ColorValue#to(ColorSpace)} and
     * {@link ColorConverter#convertRaw}, and checks every result still
     * carries a non-finite value and the alpha. The base colors are the minimum, middle
     * and maximum of every channel, so black, white and saturation 0 (where
     * spaces drop a channel) are included.
     *
     * @param source source space
     */
    private static void assertPropagatesFrom(ValidationMode mode, ColorSpace source) {
        int n = source.componentCount();

        for (double fraction : new double[] {0.0, 0.5, 1.0}) {
            for (int channel = 0; channel < n; channel++) {
                for (double bad : BAD) {
                    double[] input = new double[n];

                    for (int i = 0; i < n; i++) {
                        input[i] = source.componentMin(i) + fraction * (source.componentMax(i) - source.componentMin(i));
                    }

                    input[channel] = bad;

                    for (ColorSpace target : ColorSpaceRegistry.INSTANCE.getEntries()) {
                        ColorValue converted = ColorValue.of(mode, source, input, ALPHA).to(target);
                        double[] viaTo = converted.get();
                        double[] viaRaw = ColorConverter.convertRaw(source, target, input);
                        String label = source.displayName() + " " + Arrays.toString(input) + " -> " + target.displayName();

                        assertFalse(ColorTestUtil.allFinite(viaTo), () -> label + " by to() became " + Arrays.toString(viaTo));
                        assertFalse(ColorTestUtil.allFinite(viaRaw), () -> label + " by convertRaw became " + Arrays.toString(viaRaw));
                        assertEquals(ALPHA, converted.alpha(), 0.0, () -> label + " changed the alpha");
                    }
                }
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesFromEverySpaceInNone(ColorSpace source) {
        assertPropagatesFrom(ValidationMode.NONE, source);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void nonFiniteInputPropagatesFromEverySpaceInResolve(ColorSpace source) {
        assertPropagatesFrom(ValidationMode.RESOLVE, source);
    }

    @Test
    void nonFiniteChannelGivesNaNInEveryChannelOfEveryStep() {
        // The base templates give NaN in every channel for a non-finite
        // channel, so a direct step and the converter agree. Bases at the
        // minimum, middle and maximum of every channel
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space.parentSpace() == null) {
                continue;
            }

            for (double fraction : new double[] {0.0, 0.5, 1.0}) {
                for (int channel = 0; channel < space.componentCount(); channel++) {
                    for (double bad : BAD) {
                        double[] input = baseColor(space, fraction);
                        input[channel] = bad;

                        double[] up = space.toParent(input);
                        double[] viaConverter = ColorConverter.convert(space, space.parentSpace(), input);
                        double[] parentInput = baseColor(space.parentSpace(), fraction);
                        parentInput[channel % parentInput.length] = bad;
                        double[] down = space.fromParent(parentInput);
                        String label = space.displayName() + " " + Arrays.toString(input);

                        for (double v : up) {
                            assertTrue(Double.isNaN(v), () -> label + " toParent " + Arrays.toString(up));
                        }

                        for (double v : viaConverter) {
                            assertTrue(Double.isNaN(v), () -> label + " convert " + Arrays.toString(viaConverter));
                        }

                        for (double v : down) {
                            assertTrue(Double.isNaN(v), () -> label + " fromParent " + Arrays.toString(down));
                        }
                    }
                }
            }
        }
    }

    /**
     * Color whose every channel sits at the same fraction of its range.
     *
     * @param space color space
     * @param fraction position in each channel's range, 0 to 1
     * @return raw values
     */
    private static double[] baseColor(ColorSpace space, double fraction) {
        double[] raw = new double[space.componentCount()];

        for (int i = 0; i < raw.length; i++) {
            raw[i] = space.componentMin(i) + fraction * (space.componentMax(i) - space.componentMin(i));
        }

        return raw;
    }

    /**
     * One conversion step of a space, called directly.
     *
     * @param space color space
     * @param up true for toParent (input in the space), false for fromParent
     *        (input in the parent space)
     * @param input raw input values
     * @return raw output values
     */
    private static double[] step(ColorSpace space, boolean up, double[] input) {
        return up ? space.toParent(input) : space.fromParent(input);
    }

    /**
     * Space whose values a step reads: the space itself for toParent, its
     * parent for fromParent.
     *
     * @param space color space
     * @param up true for toParent
     * @return input space of the step
     */
    private static ColorSpace inputSpace(ColorSpace space, boolean up) {
        return up ? space : space.parentSpace();
    }

    /**
     * Whether a channel affects a step at a base color: the output changes
     * when the channel takes the minimum, the middle and the maximum of its
     * range. A channel that does not count there (hue of a gray) may be
     * dropped.
     *
     * @param space color space
     * @param up true for toParent
     * @param base base color in the step's input space
     * @param channel input channel
     * @return true if the output depends on the channel
     */
    private static boolean channelMatters(ColorSpace space, boolean up, double[] base, int channel) {
        ColorSpace input = inputSpace(space, up);
        double[] previous = null;

        for (double fraction : new double[] {0.0, 0.5, 1.0}) {
            double[] values = base.clone();
            values[channel] = input.componentMin(channel) + fraction * (input.componentMax(channel) - input.componentMin(channel));
            double[] out = step(space, up, values);

            if (previous != null && !Arrays.equals(previous, out)) {
                return true;
            }

            previous = out;
        }

        return false;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void directConversionKeepsNonFiniteInput(ColorSpace space) {
        // toParent and fromParent alone, without the converter's propagation:
        // a non-finite value in a channel that counts never gives a finite result
        for (boolean up : new boolean[] {true, false}) {
            ColorSpace input = inputSpace(space, up);

            for (double fraction : BASE_FRACTIONS) {
                double[] base = baseColor(input, fraction);

                for (int channel = 0; channel < input.componentCount(); channel++) {
                    if (!channelMatters(space, up, base, channel)) {
                        continue;
                    }

                    for (double bad : BAD) {
                        double[] values = base.clone();
                        values[channel] = bad;
                        double[] out = step(space, up, values);
                        String label = space.displayName() + (up ? ".toParent" : ".fromParent") + Arrays.toString(values);

                        assertFalse(ColorTestUtil.allFinite(out), () -> label + " gave " + Arrays.toString(out));
                    }
                }
            }
        }
    }

    /**
     * Output channels of a step that depend on an input channel near a base
     * color: moving the channel by 1e-3 of its range, either way, changes
     * them.
     *
     * @param space color space
     * @param up true for toParent
     * @param base base color in the step's input space
     * @param channel input channel
     * @return one flag per output channel
     */
    private static boolean[] dependentOutputs(ColorSpace space, boolean up, double[] base, int channel) {
        ColorSpace input = inputSpace(space, up);
        double delta = 1e-3 * (input.componentMax(channel) - input.componentMin(channel));
        double[] center = step(space, up, base);
        boolean[] dependent = new boolean[center.length];

        for (double offset : new double[] {-delta, delta}) {
            double[] values = base.clone();
            values[channel] += offset;
            double[] out = step(space, up, values);

            for (int j = 0; j < out.length; j++) {
                dependent[j] |= out[j] != center[j];
            }
        }

        return dependent;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void directConversionKeepsNaNInDependentChannels(ColorSpace space) {
        // Stronger than a non-finite result: NaN reaches every output channel
        // that depends on the NaN input channel around the base color
        for (boolean up : new boolean[] {true, false}) {
            ColorSpace input = inputSpace(space, up);

            for (double fraction : BASE_FRACTIONS) {
                double[] base = baseColor(input, fraction);

                for (int channel = 0; channel < input.componentCount(); channel++) {
                    boolean[] dependent = dependentOutputs(space, up, base, channel);
                    double[] values = base.clone();
                    values[channel] = Double.NaN;
                    double[] out = step(space, up, values);
                    String label = space.displayName() + (up ? ".toParent" : ".fromParent") + Arrays.toString(values);

                    for (int j = 0; j < out.length; j++) {
                        int index = j;

                        if (dependent[j]) {
                            assertTrue(Double.isNaN(out[j]), () -> label + " gave " + Arrays.toString(out) + ", channel " + index + " depends on the input");
                        }
                    }
                }
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void resolveKeepsNonFiniteValues(ColorSpace space) {
        for (int channel = 0; channel < space.componentCount(); channel++) {
            for (double bad : BAD) {
                double[] input = space.getMidPoint();
                input[channel] = bad;
                double kept = ColorValue.of(ValidationMode.RESOLVE, space, input).get(channel);
                String label = space.displayName() + " " + Arrays.toString(input);

                assertEquals(Double.doubleToLongBits(bad), Double.doubleToLongBits(kept), () -> label + " resolved to " + kept);
            }
        }

        for (double bad : BAD) {
            double alpha = ColorValue.of(ValidationMode.RESOLVE, space, space.getMidPoint(), bad).alpha();

            assertEquals(Double.doubleToLongBits(bad), Double.doubleToLongBits(alpha), () -> space.displayName() + " alpha " + bad + " resolved to " + alpha);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void errorRejectsNonFiniteValues(ColorSpace space) {
        for (double bad : BAD) {
            for (int channel = 0; channel < space.componentCount(); channel++) {
                double[] input = space.getMidPoint();
                input[channel] = bad;

                assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, input), () -> space.displayName() + " " + Arrays.toString(input));
            }

            assertThrows(IllegalArgumentException.class, () -> ColorValue.of(ValidationMode.ERROR, space, space.getMidPoint(), bad), () -> space.displayName() + " alpha " + bad);
        }
    }

    @Test
    void messageNamesStepAndChain() {
        ArithmeticException e = assertThrows(ArithmeticException.class, () ->
            ColorConverter.convert(Bt709.INSTANCE.gamma(), BrokenSpace.INSTANCE, new double[] {255, 0, 0}));

        String message = e.getMessage();

        assertTrue(message.contains("BrokenSpace.fromParent()"), () -> "Step missing from message: " + message);
        assertTrue(message.contains("sRGB -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace"), () -> "Chain missing from message: " + message);
    }

    @Test
    void colorValueConversionThrows() {
        ColorValue red = ColorValue.of(Bt709.INSTANCE.gamma(), 255, 0, 0);

        assertThrows(ArithmeticException.class, () -> red.to(BrokenSpace.INSTANCE));
    }
}
