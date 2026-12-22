package colorimetry_test.utils;

/**
 * Rule of the toParent and fromParent contract that a
 * {@link ContractBreakingSpace} breaks.
 */
public enum ContractViolation {
    /** Negates the first input value after computing the result. */
    WRITES_INPUT,

    /** Returns the input array itself. */
    RETURNS_INPUT,

    /** Writes every result into the same array and returns it. */
    REUSES_RESULT,

    /** Keeps the last input array and returns the last result again when it gets the same array. */
    KEEPS_INPUT
}
