package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry_test.utils.ContractBreakingSpace;
import colorimetry_test.utils.ContractViolation;
import colorimetry_test.utils.ParentConversionContract;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * toParent and fromParent of every registered space and every variant with
 * a non-default parent, the spaces the golden snapshot covers, keep the
 * contract the gamut mapper relies on (see
 * {@link ParentConversionContract}).
 *
 * They are called on the midpoint, on a fixed-seed set of values up to 50%
 * of each channel's range outside it, and with NaN, infinity, -infinity,
 * -0.0 and 0.0 in each channel. The input is unchanged bit for bit. The
 * result is not the input and does not change when the input is
 * overwritten. The same array overwritten with new values converts like a
 * new array, and no later call changes an earlier result. Each check
 * catches a space that breaks its rule.
 */
class ParentConversionContractTests {
    /**
     * Supplies every registered space and every variant that has a parent.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> spacesWithParent() {
        return TestSpaces.snapshot(TestSpaces::hasParent);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spacesWithParent")
    void parentConversionsKeepTheContract(ColorSpace space) {
        List<String> violations = ParentConversionContract.violations(space);

        assertTrue(violations.isEmpty(), violations.size() + " breaches: " + violations);
    }

    @Test
    void inputsCoverMidpointRandomAndSpecialValues() {
        ColorSpace space = new ContractBreakingSpace(ContractViolation.WRITES_INPUT);

        // Midpoint, 40 random inputs, 5 special values in each of 3 channels
        assertEquals(1 + 40 + 5 * 3, ParentConversionContract.inputs(space).size());
    }

    @ParameterizedTest
    @EnumSource(ContractViolation.class)
    void eachCheckCatchesItsViolation(ContractViolation violation) {
        List<String> violations = ParentConversionContract.violations(new ContractBreakingSpace(violation));

        for (String check : expectedChecks(violation)) {
            long count = violations.stream().filter(message -> message.startsWith(check + ": ")).count();

            assertTrue(count > 0, violation + " not caught by \"" + check + "\": " + violations);
        }
    }

    @Test
    void contractBreakingSpacesBreakOnlyTheirRules() {
        for (ContractViolation violation : ContractViolation.values()) {
            List<String> expected = expectedChecks(violation);
            List<String> unexpected = ParentConversionContract.violations(new ContractBreakingSpace(violation)).stream()
                .filter(message -> expected.stream().noneMatch(check -> message.startsWith(check + ": ")))
                .collect(Collectors.toList());

            assertTrue(unexpected.isEmpty(), violation + " also failed: " + unexpected);
        }
    }

    /**
     * Checks that a space breaking the given rule must fail.
     *
     * @param violation rule broken
     * @return names of the checks
     */
    private static List<String> expectedChecks(ContractViolation violation) {
        switch (violation) {
            case WRITES_INPUT: {
                return List.of(ParentConversionContract.INPUT_CHANGED);
            }
            case RETURNS_INPUT: {
                // The test overwrites each input, so the results kept for the last check change as well
                return List.of(
                    ParentConversionContract.RESULT_IS_INPUT,
                    ParentConversionContract.RESULT_FOLLOWS_INPUT,
                    ParentConversionContract.EARLIER_RESULT_CHANGED
                );
            }
            case REUSES_RESULT: {
                return List.of(ParentConversionContract.EARLIER_RESULT_CHANGED);
            }
            default: {
                return List.of(ParentConversionContract.REUSED_INPUT_DIFFERS);
            }
        }
    }
}
