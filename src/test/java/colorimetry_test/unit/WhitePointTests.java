package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.spaces.rgb.SmpteC;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * RGB matrices are derived from the primaries and the parent's white point:
 * RGB white maps to the parent's referenceWhite(), the XYZ-to-RGB matrix is
 * the exact inverse, white is neutral in CIE Lab, and spaces declaring the
 * same primaries and white share one matrix.
 */
class WhitePointTests {
    private static final double TOL = 1e-12;

    /**
     * Registered RGB spaces (channels Red, Green, Blue) whose parent is an
     * adapted XYZ space: every linear RGB variant, ACES and DaVinci.
     *
     * @return named linear RGB spaces
     */
    static Stream<Named<ColorSpace>> linearRgbSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(space -> space.parentSpace() instanceof XyzLike && "Red".equals(space.componentName(0, true)))
            .map(space -> Named.of(space.displayName(), space));
    }

    /**
     * Gamma variants of every registered RgbLike space.
     *
     * @return named gamma spaces
     */
    static Stream<Named<RgbLike>> gammaRgbSpaces() {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(space -> space instanceof RgbLike && ((RgbLike) space).gamma() == space)
            .map(space -> Named.of(space.displayName(), (RgbLike) space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("linearRgbSpaces")
    void whiteMapsToReferenceWhite(ColorSpace space) {
        double[] white = space.denormalize(new double[] {1.0, 1.0, 1.0});
        double[] xyz = space.toParent(white);
        double[] reference = ((XyzLike) space.parentSpace()).referenceWhite();

        assertArrayEquals(reference, xyz, TOL, () -> space.displayName() + " white -> " + Arrays.toString(xyz)
            + ", parent white " + Arrays.toString(reference));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("linearRgbSpaces")
    void matricesAreInverse(ColorSpace space) {
        for (double[] n : new double[][] {{1, 1, 1}, {1, 0, 0}, {0, 1, 0}, {0, 0, 1}}) {
            double[] raw = space.denormalize(n);
            double[] back = space.normalize(space.fromParent(space.toParent(raw)));

            assertArrayEquals(n, back, TOL, () -> space.displayName() + " " + Arrays.toString(n) + " -> " + Arrays.toString(back));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("gammaRgbSpaces")
    void whiteIsNeutralInLab(RgbLike space) {
        double[] lab = ColorValue.of(space, 255, 255, 255).to(CieLab.INSTANCE).get();

        assertEquals(100.0, lab[0], 1e-9, "L*");
        assertEquals(0.0, lab[1], 1e-9, "a*");
        assertEquals(0.0, lab[2], 1e-9, "b*");
    }

    @Test
    void bt601MatchesSmpteC() {
        for (double[] n : new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}}) {
            double[] a = Bt601.INSTANCE.toParent(Bt601.INSTANCE.denormalize(n));
            double[] b = SmpteC.INSTANCE.toParent(SmpteC.INSTANCE.denormalize(n));

            assertArrayEquals(a, b, TOL, () -> "primary " + Arrays.toString(n) + ": BT.601 " + Arrays.toString(a) + " vs SMPTE C " + Arrays.toString(b));
        }
    }
}
