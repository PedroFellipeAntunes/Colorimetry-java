package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.xyz.XyzD65;

/**
 * Fake color space whose toParent and fromParent copy the values but break
 * one rule of their contract, chosen by a {@link ContractViolation}. Each
 * instance keeps its own state, so a test creates a new one.
 *
 * Not registered. Used by the self-test of ParentConversionContractTests.
 */
public final class ContractBreakingSpace implements ColorSpace {
    private static final String[] NAMES = {"A", "B", "C"};

    private final ContractViolation violation;
    private final double[] sharedResult = new double[NAMES.length];

    private double[] lastInput;
    private double[] lastResult;

    /**
     * @param violation rule to break
     */
    public ContractBreakingSpace(ContractViolation violation) {
        this.violation = violation;
    }

    // ===== METADATA =====

    @Override
    public String displayName() {
        return "ContractBreakingSpace " + violation;
    }

    @Override
    public int componentCount() {
        return NAMES.length;
    }

    @Override
    public String componentName(int i, boolean full) {
        return NAMES[i];
    }

    @Override
    public double componentMin(int i) {
        return 0.0;
    }

    @Override
    public double componentMax(int i) {
        return 1.0;
    }

    @Override
    public boolean isBounded() {
        return false;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public ColorSpace parentSpace() {
        return XyzD65.INSTANCE;
    }

    @Override
    public double[] toParent(double[] raw) {
        return copy(raw);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        return copy(parentRaw);
    }

    // ===== COLORSPACE OVERRIDES =====

    @Override
    public double[] normalize(double[] raw) {
        return raw.clone();
    }

    @Override
    public double[] denormalize(double[] normalized) {
        return normalized.clone();
    }

    // ===== MATH =====

    /**
     * Copies the values, breaking the chosen rule.
     *
     * @param values input values
     * @return the same values
     */
    private double[] copy(double[] values) {
        switch (violation) {
            case WRITES_INPUT: {
                double[] result = values.clone();
                values[0] = -values[0];
                return result;
            }
            case RETURNS_INPUT: {
                return values;
            }
            case REUSES_RESULT: {
                System.arraycopy(values, 0, sharedResult, 0, sharedResult.length);
                return sharedResult;
            }
            default: {
                if (values != lastInput) {
                    lastInput = values;
                    lastResult = values.clone();
                }

                return lastResult.clone();
            }
        }
    }
}
