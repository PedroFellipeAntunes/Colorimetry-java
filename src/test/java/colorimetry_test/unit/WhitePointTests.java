package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.rgb.Aces2065;
import colorimetry.spaces.rgb.AcesCg;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.spaces.rgb.DaVinciWideGamut;
import colorimetry.spaces.rgb.SmpteC;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
     * Linear RGB spaces built from primaries and the parent's white: the
     * linear variant of every registered RgbLike space, plus ACES 2065-1,
     * ACEScg and DaVinci Wide Gamut. Those three are RGB spaces over XYZ
     * that do not implement RgbLike; no metadata tells them apart from other
     * linear children of XYZ (LMS), so they are listed.
     *
     * @return linear RGB spaces
     */
    private static List<ColorSpace> linearRgb() {
        List<ColorSpace> spaces = new ArrayList<>();

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space instanceof RgbLike && ((RgbLike) space).linear() == space) {
                spaces.add(space);
            }
        }

        spaces.add(Aces2065.INSTANCE);
        spaces.add(AcesCg.INSTANCE);
        spaces.add(DaVinciWideGamut.INSTANCE);

        return spaces;
    }

    /**
     * Supplies the linear RGB spaces.
     *
     * @return named linear RGB spaces
     */
    static Stream<Named<ColorSpace>> linearRgbSpaces() {
        return linearRgb().stream().map(space -> Named.of(space.displayName(), space));
    }

    /**
     * Supplies the linear RGB spaces and every registered bounded space
     * whose parent is one of them (the encoded variants and SMPTE 240M).
     *
     * @return named RGB spaces
     */
    static Stream<Named<ColorSpace>> rgbSpaces() {
        List<ColorSpace> linear = linearRgb();
        List<ColorSpace> spaces = new ArrayList<>(linear);

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space.isBounded() && linear.contains(space.parentSpace())) {
                spaces.add(space);
            }
        }

        return spaces.stream().map(space -> Named.of(space.displayName(), space));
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
    @MethodSource("rgbSpaces")
    void whiteIsNeutralInLab(ColorSpace space) {
        double[] white = space.denormalize(new double[] {1.0, 1.0, 1.0});
        double[] lab = ColorConverter.convertRaw(space, CieLab.INSTANCE, white);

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
