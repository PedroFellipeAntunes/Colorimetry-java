package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.DistanceMetric;
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorAwt;
import colorimetry.bridge.ColorHex;
import colorimetry.contrast.ContrastMethod;
import colorimetry.contrast.Wcag21;
import colorimetry.engine.ColorConverter;
import colorimetry.harmony.AbstractHarmony;
import colorimetry.harmony.Triadic;
import colorimetry.mapping.HuePreserving;
import colorimetry.metric.Ciede2000;
import colorimetry.metric.Euclidean;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.registry.ContrastRegistry;
import colorimetry.registry.MetricRegistry;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.value.ColorValue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules for input that the library rejects or keeps:
 * <ul>
 * <li>A number of values other than the space's channel count: NONE keeps
 * them in ColorValue.of and ERROR throws; ofNormalized throws in NONE too,
 * since denormalizing needs one value per channel. ResolveCorrectionTests
 * covers how RESOLVE corrects the count.</li>
 * <li>A null argument throws IllegalArgumentException naming the
 * parameter, in every mode.</li>
 * <li>A channel index out of range throws IndexOutOfBoundsException naming
 * the index and the count, in every registered space, and still names
 * them after 20,000 calls have compiled the throwing path.</li>
 * <li>An array whose length does not match its space or the other array
 * throws IllegalArgumentException, in the methods on raw arrays of every
 * registered space, metric and contrast method.</li>
 * </ul>
 */
class PreconditionTests {
    // Calls of one accessor with a bad index, enough for the JIT to compile its throwing path
    private static final int COMPILED_CALLS = 20_000;

    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();

    @Test
    void valueCountFollowsTheMode() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            int n = space.componentCount();
            double[] longer = Arrays.copyOf(space.getMidPoint(), n + 1);
            double[] shorter = Arrays.copyOf(space.getMidPoint(), n - 1);

            assertEquals(n + 1, ColorValue.of(ValidationMode.NONE, space, longer).get().length, space.displayName());

            assertCounts(() -> ColorValue.of(ValidationMode.ERROR, space, longer), n, n + 1);
            assertCounts(() -> ColorValue.of(ValidationMode.ERROR, space, shorter), n, n - 1);

            for (ValidationMode mode : new ValidationMode[] {ValidationMode.NONE, ValidationMode.ERROR}) {
                assertCounts(() -> ColorValue.ofNormalized(mode, space, new double[n + 1]), n, n + 1);
            }
        }
    }

    @Test
    void nullArgumentsThrowNamingTheParameter() {
        for (ValidationMode mode : ValidationMode.values()) {
            ColorValue color = ColorValue.of(mode, SRGB, 230, 96, 40);

            assertNamed("mode", () -> ColorValue.of(null, SRGB, 1, 2, 3));
            assertNamed("space", () -> ColorValue.of(mode, null, 1, 2, 3));
            assertNamed("values", () -> ColorValue.of(mode, SRGB, (double[]) null));
            assertNamed("mode", () -> color.withMode(null));
            assertNamed("target", () -> color.to(null));
            assertNamed("mapping", () -> color.to(Oklab.INSTANCE, null));
            assertNamed("method", () -> color.toGrayscale(null));
            assertNamed("harmony", () -> color.harmony(null));
            assertNamed("mapping", () -> color.harmony(Triadic.INSTANCE, null));
            assertNamed("other", () -> color.distance(null, Euclidean.INSTANCE));
            assertNamed("metric", () -> color.distance(color, null));
            assertNamed("other", () -> color.contrast(null, Wcag21.INSTANCE));
            assertNamed("method", () -> color.contrast(color, null));
            assertNamed("other", () -> color.lerp(null, 0.5));
            assertNamed("hueMode", () -> color.lerp(color, 0.5, null));
            assertNamed("mode", () -> ColorHex.parse(null, "#FFFFFF"));
        }

        assertNamed("color", () -> ColorHex.toHex(null));
        assertNamed("color", () -> ColorAwt.toAWT(null));
        assertNamed("color", () -> ColorAwt.fromAWT(null));
        assertNamed("source", () -> ColorConverter.convert(null, SRGB, new double[3]));
        assertNamed("target", () -> ColorConverter.convertRaw(SRGB, null, new double[3]));
        assertNamed("raw", () -> ColorConverter.convertIfInGamut(SRGB, Oklab.INSTANCE, null));
        assertNamed("target", () -> HuePreserving.INSTANCE.map(SRGB, null, new double[3]));
        assertNamed("spaceA", () -> Ciede2000.INSTANCE.distance(null, new double[3], SRGB, new double[3]));
    }

    @Test
    void channelIndexOutOfRangeThrows() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            int n = space.componentCount();
            ColorValue color = ColorValue.of(space, space.getMidPoint());

            for (int i : new int[] {-1, n}) {
                assertIndex(i, n, () -> space.componentMin(i));
                assertIndex(i, n, () -> space.componentMax(i));
                assertIndex(i, n, () -> space.componentName(i, false));
                assertIndex(i, n, () -> space.channelRole(i));
                assertIndex(i, n, () -> space.isChannelBounded(i));
                assertIndex(i, n, () -> space.isRangeNominal(i));
                assertIndex(i, n, () -> space.isZeroOnAchromaticAxis(i));
                assertIndex(i, n, () -> color.get(i));
                assertIndex(i, n, () -> color.getNormalized(i));
            }
        }

        AbstractHarmony triad = Triadic.INSTANCE;

        assertIndex(3, triad.memberCount(), () -> triad.hueOffset(3));
        assertIndex(3, triad.memberCount(), () -> triad.lightnessMix(3));
    }

    /**
     * The JIT may replace an exception the JVM throws by itself, such as an
     * array index out of bounds, with a preallocated one without a message
     * once compiled code throws it often. Each accessor is called with a
     * bad index enough times to compile its throwing path, and every
     * exception must still name the index and the count.
     */
    @Test
    void badIndexMessageSurvivesCompilation() {
        ColorSpace space = Oklab.INSTANCE;
        int n = space.componentCount();
        ColorValue color = ColorValue.of(space, space.getMidPoint());
        ChannelLayout layout = ChannelLayout.of(Channel.of("A", 0.0, 1.0), Channel.of("B", 0.0, 1.0));
        AbstractHarmony triad = Triadic.INSTANCE;
        int members = triad.memberCount();

        assertIndexRepeatedly(n, n, () -> space.componentMin(n));
        assertIndexRepeatedly(n, n, () -> space.componentMax(n));
        assertIndexRepeatedly(n, n, () -> space.componentName(n, false));
        assertIndexRepeatedly(n, n, () -> space.channelRole(n));
        assertIndexRepeatedly(n, n, () -> space.isChannelBounded(n));
        assertIndexRepeatedly(n, n, () -> space.isRangeNominal(n));
        assertIndexRepeatedly(n, n, () -> space.isZeroOnAchromaticAxis(n));
        assertIndexRepeatedly(n, n, () -> color.get(n));
        assertIndexRepeatedly(n, n, () -> color.getNormalized(n));
        assertIndexRepeatedly(2, 2, () -> layout.channel(2));
        assertIndexRepeatedly(2, 2, () -> layout.name(2));
        assertIndexRepeatedly(2, 2, () -> layout.shortName(2));
        assertIndexRepeatedly(2, 2, () -> layout.min(2));
        assertIndexRepeatedly(2, 2, () -> layout.max(2));
        assertIndexRepeatedly(2, 2, () -> layout.role(2));
        assertIndexRepeatedly(2, 2, () -> layout.isChannelBounded(2));
        assertIndexRepeatedly(2, 2, () -> layout.isRangeNominal(2));
        assertIndexRepeatedly(2, 2, () -> layout.isZeroOnAchromaticAxis(2));
        assertIndexRepeatedly(members, members, () -> triad.hueOffset(members));
        assertIndexRepeatedly(members, members, () -> triad.lightnessMix(members));
    }

    @Test
    void arrayOfTheWrongLengthThrows() {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            int n = space.componentCount();
            double[] wrong = Arrays.copyOf(space.getMidPoint(), n + 1);

            assertCounts(() -> ColorConverter.convert(space, SRGB, wrong), n, n + 1);
            assertCounts(() -> ColorConverter.convertRaw(space, SRGB, wrong), n, n + 1);
            assertCounts(() -> ColorConverter.convertIfInGamut(space, SRGB, wrong), n, n + 1);
            assertCounts(() -> space.isWithinGamut(wrong, 0.0, 0.0), n, n + 1);
            assertCounts(() -> space.isAchromatic(wrong), n, n + 1);
            assertCounts(() -> space.normalize(wrong), n, n + 1);
            assertCounts(() -> space.denormalize(wrong), n, n + 1);

            for (DistanceMetric metric : MetricRegistry.INSTANCE.getEntries()) {
                assertCounts(() -> metric.distance(space, wrong, space, space.getMidPoint()), n, n + 1);
            }

            for (ContrastMethod method : ContrastRegistry.INSTANCE.getEntries()) {
                assertCounts(() -> method.contrast(space, space.getMidPoint(), space, wrong), n, n + 1);
            }
        }

        for (DistanceMetric metric : MetricRegistry.INSTANCE.getEntries()) {
            if (metric.nativeSpace() == null) {
                assertCounts(() -> metric.compute(new double[] {1, 2}, new double[] {1, 2, 3}), 2, 3);
            }
        }
    }

    /**
     * @param call call that must throw IllegalArgumentException
     * @param expected one count the message names
     * @param given the other count it names
     */
    private static void assertCounts(Executable call, int expected, int given) {
        String message = assertThrows(IllegalArgumentException.class, call).getMessage();

        assertTrue(message.contains(String.valueOf(expected)) && message.contains(String.valueOf(given)), message);
    }

    /**
     * @param name parameter the message must name first
     * @param call call that must throw IllegalArgumentException
     */
    private static void assertNamed(String name, Executable call) {
        String message = assertThrows(IllegalArgumentException.class, call).getMessage();

        assertTrue(message.startsWith(name + " "), message);
    }

    /**
     * @param index index the message must name
     * @param count count the message must name
     * @param call call that must throw IndexOutOfBoundsException
     */
    private static void assertIndex(int index, int count, Executable call) {
        String message = assertThrows(IndexOutOfBoundsException.class, call).getMessage();

        assertTrue(message != null && message.contains(String.valueOf(index)) && message.contains(String.valueOf(count)), () -> "message: " + message);
    }

    /**
     * @param index index the message must name
     * @param count count the message must name
     * @param call call that must throw IndexOutOfBoundsException every time
     */
    private static void assertIndexRepeatedly(int index, int count, Executable call) {
        for (int k = 0; k < COMPILED_CALLS; k++) {
            assertIndex(index, count, call);
        }
    }
}
