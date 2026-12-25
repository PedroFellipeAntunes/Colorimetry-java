package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.spaces.hue.Hcb;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsp;
import colorimetry_test.utils.BoxGrid;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The declaration that a space's box lies within its parent's gamut
 * ({@code isBoxWithinParentGamut}) holds: for every registered space and
 * parent variant that has it, every point of an 11-point grid over the box,
 * corners and edges included, converts into the parent's gamut.
 *
 * HCB, HCL, HCY, HSI and HSP do not have it, and the same grid finds points
 * of their box outside the parent's gamut: the check would catch the
 * declaration made by mistake.
 */
class BoxDeclarationTests {
    private static final int GRID = 11;
    private static final double TOLERANCE = 1e-6;

    /**
     * @return registered spaces and parent variants whose box lies within
     *         the parent's gamut
     */
    static Stream<Named<ColorSpace>> declaringSpaces() {
        return TestSpaces.snapshot(ColorSpace::isBoxWithinParentGamut);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("declaringSpaces")
    void boxConvertsIntoTheParentsGamut(ColorSpace space) {
        ColorSpace parent = space.parentSpace();

        for (double[] point : BoxGrid.points(space, GRID)) {
            double[] parentRaw = space.toParent(point);

            assertTrue(parent.isWithinGamut(parentRaw, TOLERANCE, 0.0), () -> Arrays.toString(point) + " is " + parent.displayName() + " " + Arrays.toString(parentRaw));
        }
    }

    /**
     * @return the spaces whose box is larger than the parent's gamut
     */
    static Stream<Named<ColorSpace>> largerBoxes() {
        return TestSpaces.spaces(Arrays.<ColorSpace>asList(Hcb.INSTANCE, Hcl.INSTANCE, Hcy.INSTANCE, Hsi.INSTANCE, Hsp.INSTANCE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("largerBoxes")
    void largerBoxIsNotDeclaredAndTheGridFindsIt(ColorSpace space) {
        ColorSpace parent = space.parentSpace();
        long outside = BoxGrid.points(space, GRID).stream().filter(point -> !parent.isWithinGamut(space.toParent(point), TOLERANCE, 0.0)).count();

        assertFalse(space.isBoxWithinParentGamut(), space.displayName());
        assertTrue(outside > 0, space.displayName());
    }
}
