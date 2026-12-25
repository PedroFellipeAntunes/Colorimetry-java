package colorimetry_test.unit;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.spaces.cam.Cam16;
import colorimetry.spaces.cam.Cam16Ucs;
import colorimetry.spaces.cam.Hct;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.cie.CieLchuv;
import colorimetry.spaces.hue.Hpluv;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.hue.Hsluv;
import colorimetry.spaces.perceptual.ICtCp;
import colorimetry.spaces.perceptual.IgPgTg;
import colorimetry.spaces.perceptual.JzAzBz;
import colorimetry.spaces.perceptual.LmsHpeD65;
import colorimetry.spaces.perceptual.Msh;
import colorimetry.spaces.perceptual.OkHsl;
import colorimetry.spaces.perceptual.OkHsv;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Xyb;
import colorimetry.spaces.rgb.AcesCg;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmy;
import colorimetry.spaces.rgb.Cmyk;
import colorimetry.spaces.rgb.Ryb;
import colorimetry.spaces.rgb.Smpte240m;
import colorimetry.spaces.xyz.Xyy;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.spaces.xyz.XyzE;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;
import colorimetry.types.RgbLike;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AbstractColorSpace built from data alone, through a minimal subclass
 * (SampleLayoutSpace). Metadata comes from the layout. The generic
 * normalize and denormalize reproduce every scaling the spaces use bit for
 * bit, including -0.0 where a channel starts at 0. normalize is affine
 * without a clamp, and denormalize wraps the hue into [0, 360). Bounds come
 * from the layout and are not inherited from the parent.
 *
 * The achromatic rule is checked for saturation, magnitude and whiteness
 * plus blackness. parentToUnit maps the parent's values by each
 * parent channel's range. Both naming constructors name the space and
 * reject invalid arguments, and every public method is final.
 */
class AbstractColorSpaceTests {
    private static final double[] SPECIAL = {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
        1.0, -1.0, 0.5, 1e-300, -1e-300, 1e300, -1e300, 255.0, 127.5, 360.0, -360.0, 720.5, 100.0, 50.0, 0.01, -0.3, 0.999999
    };

    private static ChannelLayout lch() {
        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0),
            Channel.of("Chroma", 0.0, 150.0).withRole(ChannelRole.RADIAL),
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE));
    }

    // ===== METADATA =====

    @Test
    void metadataComesFromTheLayout() {
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Sample", CieLab.INSTANCE, ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withShortName("L").withBound(),
            Channel.of("Chroma", 0.0, 150.0).withShortName("C").withRole(ChannelRole.RADIAL),
            Channel.of("Hue", 0.0, 360.0).withShortName("h").withRole(ChannelRole.HUE).withBound()));

        assertEquals("Sample", space.displayName());
        assertEquals(3, space.componentCount());
        assertEquals("Chroma", space.componentName(1, true));
        assertEquals("h", space.componentName(2, false));
        assertEquals(0.0, space.componentMin(1));
        assertEquals(150.0, space.componentMax(1));
        assertTrue(space.isCylindrical());
        assertEquals(2, space.hueChannel());
        assertEquals(1, space.radialChannel());
        assertSame(CieLab.INSTANCE, space.parentSpace());
        assertNull(space.acceptedParentType());
        assertEquals(12.4, space.formatRaw(12.4));
        assertArrayEquals(new String[] {"Lightness", "Chroma", "Hue"}, space.componentNames(true));
    }

    @Test
    void roundingLayoutsFormatAsTheRgbSpacesDo() {
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Sample", Bt709.INSTANCE, ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withRounding(),
            Channel.of("Chroma", 0.0, 150.0).withRole(ChannelRole.RADIAL).withRounding(),
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withRounding()));

        for (double v : SPECIAL) {
            if (Double.isFinite(v)) {
                assertEquals(Bt709.INSTANCE.formatRaw(v), space.formatRaw(v));
            }
        }
    }

    @Test
    void nonCylindricalSpacesRejectHueQueriesWithTheInterfaceMessage() {
        ChannelLayout flat = ChannelLayout.of(
            Channel.of("A", 0.0, 1.0),
            Channel.of("B", 0.0, 1.0));
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Flat", XyzD65.INSTANCE, flat);

        assertFalse(space.isCylindrical());
        UnsupportedOperationException e = assertThrows(UnsupportedOperationException.class, space::hueChannel);
        assertEquals("Flat is not cylindrical", e.getMessage());
        assertThrows(UnsupportedOperationException.class, space::radialChannel);
    }

    @Test
    void layoutIsAvailableToSubclasses() {
        ChannelLayout layout = lch();

        assertEquals(layout, SampleLayoutSpace.fixed("Sample", CieLab.INSTANCE, layout).layoutOfSpace());
    }

    // ===== NORMALIZATION =====

    static Stream<Named<ColorSpace>> scaledSpaces() {
        return Stream.of(
            Bt709.INSTANCE, Bt709.INSTANCE.gamma(), Smpte240m.INSTANCE, Ryb.INSTANCE, Cmy.INSTANCE, Cmyk.INSTANCE,
            AcesCg.INSTANCE, XyzE.INSTANCE, XyzD65.INSTANCE, Xyy.INSTANCE, LmsHpeD65.INSTANCE, Xyb.INSTANCE, CieLab.INSTANCE,
            Oklab.INSTANCE, ICtCp.INSTANCE, IgPgTg.INSTANCE, JzAzBz.INSTANCE, Cam16Ucs.INSTANCE, CieLch.INSTANCE,
            CieLchuv.INSTANCE, Cam16.INSTANCE, Msh.INSTANCE, Hct.INSTANCE, Hsl.INSTANCE, Hsluv.INSTANCE, Hpluv.INSTANCE,
            OkHsl.INSTANCE, OkHsv.INSTANCE)
            .map(space -> Named.of(space.displayName(), space));
    }

    // Same names, ranges and hue as the given space, on the base
    private static SampleLayoutSpace mirrorOf(ColorSpace space) {
        int n = space.componentCount();
        Channel[] channels = new Channel[n];

        for (int i = 0; i < n; i++) {
            channels[i] = Channel.of(space.componentName(i, true), space.componentMin(i), space.componentMax(i));
        }

        if (space.isCylindrical()) {
            channels[space.hueChannel()] = channels[space.hueChannel()].withRole(ChannelRole.HUE);
            channels[space.radialChannel()] = channels[space.radialChannel()].withRole(ChannelRole.RADIAL);
        }

        ChannelLayout layout = ChannelLayout.of(channels);

        return SampleLayoutSpace.fixed("Mirror of " + space.displayName(), null, layout);
    }

    @ParameterizedTest
    @MethodSource("scaledSpaces")
    void normalizeAndDenormalizeMatchTodaysSpacesBitForBit(ColorSpace space) {
        SampleLayoutSpace mirror = mirrorOf(space);
        int n = space.componentCount();

        for (double a : SPECIAL) {
            for (double b : SPECIAL) {
                double[] v = new double[n];

                for (int i = 0; i < n; i++) {
                    v[i] = i % 2 == 0 ? a : b;
                }

                assertBits(space.normalize(v), mirror.normalize(v), "normalize " + Arrays.toString(v));
                assertBits(space.denormalize(v), mirror.denormalize(v), "denormalize " + Arrays.toString(v));
            }
        }
    }

    private static void assertBits(double[] expected, double[] actual, String what) {
        assertEquals(expected.length, actual.length, what);

        for (int i = 0; i < expected.length; i++) {
            assertEquals(Double.doubleToLongBits(expected[i]), Double.doubleToLongBits(actual[i]), what + " channel " + i);
        }
    }

    // -0.0 stays -0.0 on a channel starting at 0; the hue wraps, which gives +0.0
    @Test
    void denormalizeKeepsNegativeZeroWhereTheChannelStartsAtZero() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE),
            Channel.of("Zero", 0.0, 2.0).withRole(ChannelRole.RADIAL),
            Channel.of("Signed", -1.0, 1.0));
        double[] raw = SampleLayoutSpace.fixed("Sample", XyzD65.INSTANCE, layout).denormalize(new double[] {-0.0, -0.0, -0.0});

        assertEquals(Double.doubleToLongBits(0.0), Double.doubleToLongBits(raw[0]));
        assertEquals(Double.doubleToLongBits(-0.0), Double.doubleToLongBits(raw[1]));

        // A channel with another minimum goes through the range and the minimum
        assertEquals(-1.0, raw[2]);
    }

    // Bounded or not, values outside the range map outside [0, 1], and denormalize gives them back
    @Test
    void normalizeIsAffineWithoutAClamp() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("A", -1.0, 1.0).withBound(),
            Channel.of("B", 0.0, 4.0));
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Sample", XyzD65.INSTANCE, layout);

        assertArrayEquals(new double[] {3.0, -0.75}, space.normalize(new double[] {5.0, -3.0}));
        assertArrayEquals(new double[] {-2.0, 7.5}, space.normalize(new double[] {-5.0, 30.0}));
        assertArrayEquals(new double[] {5.0, -3.0}, space.denormalize(new double[] {3.0, -0.75}));
    }

    // Every raw hue denormalize gives is in [0, 360)
    @Test
    void denormalizeWrapsTheHue() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE),
            Channel.of("B", 0.0, 1.0));
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Sample", XyzD65.INSTANCE, layout);

        assertEquals(0.0, space.denormalize(new double[] {1.0, 0.0})[0], 0.0);
        assertEquals(180.0, space.denormalize(new double[] {1.5, 0.0})[0], 0.0);
        assertEquals(270.0, space.denormalize(new double[] {-0.25, 0.0})[0], 0.0);
        assertEquals(90.0, space.denormalize(new double[] {0.25, 0.0})[0], 0.0);
        assertEquals(0.25, space.normalize(new double[] {450.0, 0.0})[0], 0.0);
    }

    @Test
    void anyChannelCountIsScaled() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("A", 0.0, 100.0),
            Channel.of("B", -2.0, 2.0),
            Channel.of("C", 0.0, 1.0),
            Channel.of("D", 0.0, 4.0),
            Channel.of("E", 10.0, 20.0));
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Five", XyzD65.INSTANCE, layout);
        double[] raw = {50.0, 1.0, 0.25, 4.0, 15.0};

        assertArrayEquals(new double[] {0.5, 0.75, 0.25, 1.0, 0.5}, space.normalize(raw));
        assertArrayEquals(raw, space.denormalize(space.normalize(raw)));
    }

    // ===== BOUNDS =====

    @Test
    void boundsComeFromTheLayout() {
        ChannelLayout layout = ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withBound(),
            Channel.of("Chroma", 0.0, 150.0).withRole(ChannelRole.RADIAL),
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound());
        SampleLayoutSpace space = SampleLayoutSpace.fixed("Sample", Bt709.INSTANCE.gamma(), layout);

        assertFalse(space.isBounded());
        assertTrue(space.isChannelBounded(0));
        assertFalse(space.isChannelBounded(1));
        assertTrue(space.isChannelBounded(2));
    }

    @Test
    void boundsAreNotInheritedFromTheParent() {
        SampleLayoutSpace overRgb = SampleLayoutSpace.fixed("Over RGB", Bt709.INSTANCE.gamma(), lch());

        assertFalse(overRgb.isBounded());
        assertFalse(overRgb.isChannelBounded(1));

        ChannelLayout bounded = ChannelLayout.of(
            Channel.of("A", 0.0, 1.0).withBound(),
            Channel.of("B", 0.0, 1.0).withBound());
        SampleLayoutSpace overXyz = SampleLayoutSpace.fixed("Over XYZ", XyzD65.INSTANCE, bounded);

        assertTrue(overXyz.isBounded());
        assertTrue(overXyz.isChannelBounded(0));
        assertTrue(overXyz.isChannelBounded(1));
    }

    // ===== ACHROMATIC RULE =====

    // Identity conversions: fromParent applies the rule to the values given
    private static double[] ruleOf(ChannelLayout layout, double... raw) {
        return SampleLayoutSpace.fixed("Sample", XyzD65.INSTANCE, layout).fromParent(raw);
    }

    @Test
    void saturationIsAchromaticAtTheEndsOfItsLightnessOrValue() {
        ChannelLayout hsl = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE),
            Channel.of("Saturation", 0.0, 100.0).withRole(ChannelRole.SATURATION),
            Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS));
        ChannelLayout hsv = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE),
            Channel.of("Saturation", 0.0, 100.0).withRole(ChannelRole.SATURATION),
            Channel.of("Value", 0.0, 100.0).withRole(ChannelRole.VALUE));

        // Tolerance 1e-9 of the range, inclusive; lightness keeps its value
        assertArrayEquals(new double[] {0.0, 0.0, 1e-7}, ruleOf(hsl, 120.0, 40.0, 1e-7));
        assertArrayEquals(new double[] {0.0, 0.0, 100.0 - 1e-7}, ruleOf(hsl, 120.0, 40.0, 100.0 - 1e-7));
        assertArrayEquals(new double[] {0.0, 0.0, 130.0}, ruleOf(hsl, 120.0, 40.0, 130.0));
        assertArrayEquals(new double[] {120.0, 40.0, 2e-7}, ruleOf(hsl, 120.0, 40.0, 2e-7));

        // A value is achromatic at its minimum only
        assertArrayEquals(new double[] {0.0, 0.0, -5.0}, ruleOf(hsv, 120.0, 40.0, -5.0));
        assertArrayEquals(new double[] {120.0, 40.0, 100.0}, ruleOf(hsv, 120.0, 40.0, 100.0));
    }

    @Test
    void magnitudeAtItsMinimumMakesBlackAndSaturationIsAchromaticAtZeroOnly() {
        ChannelLayout msh = ChannelLayout.of(
            Channel.of("Magnitude", 0.0, 100.0).withRole(ChannelRole.MAGNITUDE),
            Channel.of("Saturation", 0.0, 90.0).withRole(ChannelRole.RADIAL),
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE));

        assertArrayEquals(new double[] {50.0, 0.0, 0.0}, ruleOf(msh, 50.0, 1e-8, 75.0));
        assertArrayEquals(new double[] {50.0, 90.0, 75.0}, ruleOf(msh, 50.0, 90.0, 75.0));
        assertArrayEquals(new double[] {50.0, 180.0, 75.0}, ruleOf(msh, 50.0, 180.0, 75.0));
        assertArrayEquals(new double[] {1e-8, 0.0, 0.0}, ruleOf(msh, 1e-8, 120.0, 75.0));
        assertArrayEquals(new double[] {1e-8, 0.0, 0.0}, ruleOf(msh, 1e-8, 60.0, 75.0));
        assertArrayEquals(new double[] {50.0, 60.0, 75.0}, ruleOf(msh, 50.0, 60.0, 75.0));
    }

    @Test
    void whitenessPlusBlacknessAtTheMaximumIsAchromatic() {
        ChannelLayout hwb = ChannelLayout.of(
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE),
            Channel.of("Whiteness", 0.0, 100.0).withRole(ChannelRole.WHITENESS),
            Channel.of("Blackness", 0.0, 100.0).withRole(ChannelRole.BLACKNESS));

        assertArrayEquals(new double[] {0.0, 40.0, 60.0 - 1e-7}, ruleOf(hwb, 90.0, 40.0, 60.0 - 1e-7));
        assertArrayEquals(new double[] {90.0, 40.0, 59.0}, ruleOf(hwb, 90.0, 40.0, 59.0));
    }

    // ===== PARENT =====

    // The parent's values map to [0, 1] by each parent channel's range, with no clamp; -0.0 stays -0.0
    @Test
    void parentValuesMapToUnitByTheParentsRanges() {
        SampleLayoutSpace overRgb = SampleLayoutSpace.fixed("A", Bt709.INSTANCE.gamma(), lch());
        SampleLayoutSpace overLab = SampleLayoutSpace.fixed("B", CieLab.INSTANCE, lch());
        double aMin = CieLab.INSTANCE.componentMin(1);
        double bMax = CieLab.INSTANCE.componentMax(2);

        assertArrayEquals(new double[] {1.0, 0.5, -0.0}, overRgb.unitOfParent(255.0, 127.5, -0.0));
        assertArrayEquals(new double[] {1.5, -0.5, 0.0}, overRgb.unitOfParent(382.5, -127.5, 0.0));
        assertArrayEquals(new double[] {255.0, 127.5, -0.0}, overRgb.parentOfUnit(1.0, 0.5, -0.0));
        assertEquals(1.0 / 0.0, 1.0 / overRgb.unitOfParent(0.0, 0.0, 0.0)[0]);
        assertEquals(-1.0 / 0.0, 1.0 / overRgb.parentOfUnit(-0.0, 0.0, 0.0)[0]);
        assertArrayEquals(new double[] {0.5, 0.0, 1.0}, overLab.unitOfParent(50.0, aMin, bMax));
        assertArrayEquals(new double[] {50.0, aMin, bMax}, overLab.parentOfUnit(0.5, 0.0, 1.0), 1e-12);
        assertEquals(1.0, SampleLayoutSpace.fixed("C", AcesCg.INSTANCE, lch()).unitOfParent(1.0, 1.0, 1.0)[2]);
        assertEquals(1.0, SampleLayoutSpace.fixed("D", Cmy.INSTANCE, lch()).unitOfParent(100.0, 100.0, 100.0)[1]);
    }

    @Test
    void aRootHasNoParentRanges() {
        SampleLayoutSpace root = SampleLayoutSpace.fixed("Root", null, lch());

        assertNull(root.parentSpace());
        assertFalse(root.isBounded());
        assertThrows(IllegalStateException.class, () -> root.unitOfParent(0.0, 0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> root.parentOfUnit(0.0, 0.0, 0.0));
    }

    // ===== CONSTRUCTORS =====

    @Test
    void fixedNameConstructorValidates() {
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.fixed(null, CieLab.INSTANCE, lch()));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.fixed("Sample", CieLab.INSTANCE, null));
    }

    @Test
    void parentedConstructorNamesAfterTheParent() {
        SampleLayoutSpace standard = SampleLayoutSpace.parented("Sample", CieLab.INSTANCE, CieLab.INSTANCE, LabLike.class, lch());
        SampleLayoutSpace other = SampleLayoutSpace.parented("Sample", Oklab.INSTANCE, CieLab.INSTANCE, LabLike.class, lch());

        assertEquals("Sample", standard.displayName());
        assertEquals("Sample (Oklab)", other.displayName());
        assertEquals(LabLike.class, other.acceptedParentType());
    }

    @Test
    void parentedConstructorValidates() {
        ChannelLayout layout = lch();

        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented("Sample", null, CieLab.INSTANCE, LabLike.class, layout));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented(null, CieLab.INSTANCE, CieLab.INSTANCE, LabLike.class, layout));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented("Sample", CieLab.INSTANCE, null, LabLike.class, layout));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented("Sample", CieLab.INSTANCE, CieLab.INSTANCE, null, layout));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented("Sample", CieLab.INSTANCE, CieLab.INSTANCE, RgbLike.class, layout));
        assertThrows(IllegalArgumentException.class, () -> SampleLayoutSpace.parented("Sample", CieLab.INSTANCE, CieLab.INSTANCE, LabLike.class, null));
    }

    // ===== API SHAPE =====

    @Test
    void everyPublicMethodIsFinal() {
        for (Method m : AbstractColorSpace.class.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers())) {
                assertTrue(Modifier.isFinal(m.getModifiers()), m.getName() + " is final");
            }
        }
    }
}
