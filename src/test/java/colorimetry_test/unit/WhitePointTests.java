package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt601;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.SmpteC;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RGB matrices are derived from the primaries and the parent's white point.
 * In the linear variant of every RgbLike space, the scene-linear spaces
 * included, RGB white maps to the parent's referenceWhite() and the
 * XYZ-to-RGB matrix is the exact inverse. White is neutral in CIE Lab in
 * those spaces and in every bounded space built on them (the gamma
 * variants, SMPTE 240M). Spaces declaring the same primaries and white
 * share one matrix, as BT.601 and SMPTE C do.
 *
 * With CSS Color 4's XYZ to LMS matrix (section 19, "recalculated for 64bit
 * precision"), D65 white and sRGB white map to Oklab (1, 0, 0) within
 * rounding. Ottosson's 10-digit M1 left them at chroma 8.5e-11.
 */
class WhitePointTests {
    private static final double TOL = 1e-12;

    /**
     * Supplies the linear RGB spaces, built from primaries and the parent's
     * white: the linear variant of every registered RgbLike space.
     *
     * @return named linear RGB spaces
     */
    static Stream<Named<ColorSpace>> linearRgbSpaces() {
        return TestSpaces.registered(TestSpaces::isLinearRgb);
    }

    /**
     * Supplies the linear RGB spaces and every registered bounded space
     * whose parent is one of them (the encoded variants and SMPTE 240M).
     *
     * @return named RGB spaces
     */
    static Stream<Named<ColorSpace>> rgbSpaces() {
        return Stream.concat(linearRgbSpaces(), TestSpaces.registered(space -> space.isBounded() && space.parentSpace() != null && TestSpaces.isLinearRgb(space.parentSpace())));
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

    /**
     * @param lab Oklab values
     * @param label name of the white
     */
    private static void assertNeutralOklabWhite(double[] lab, String label) {
        assertEquals(1.0, lab[0], 1e-15, label + " L");
        assertTrue(Math.hypot(lab[1], lab[2]) < 1e-15, () -> label + " chroma " + Math.hypot(lab[1], lab[2]));
    }

    @Test
    void d65WhiteIsNeutral() {
        assertNeutralOklabWhite(ColorConverter.convertRaw(XyzD65.INSTANCE, Oklab.INSTANCE, XyzD65.INSTANCE.referenceWhite()), "D65 white");
    }

    @Test
    void srgbWhiteIsNeutral() {
        assertNeutralOklabWhite(ColorConverter.convertRaw(Bt709.INSTANCE.gamma(), Oklab.INSTANCE, new double[] {255, 255, 255}), "sRGB white");
    }
}
