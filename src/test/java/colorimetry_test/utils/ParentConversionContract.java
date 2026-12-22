package colorimetry_test.utils;

import colorimetry.ColorSpace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Checks the contract of toParent and fromParent that the gamut mapper
 * relies on: the method does not modify its input, does not keep a
 * reference to it after returning, and returns a new array.
 *
 * Inputs for each direction, in the space the method reads: the midpoint, a
 * fixed-seed set of values up to 50% of each channel's range outside it, and
 * NaN, infinity, -infinity, -0.0 and 0.0 in each channel with the other
 * channels at the midpoint. After each call:
 *   the input is unchanged, bit for bit;
 *   the result is not the input;
 *   the result does not change when the input is overwritten;
 *   the same array, overwritten with new values, converts like a new array
 *   with those values.
 * After all calls of a direction, no earlier result has changed.
 */
public final class ParentConversionContract {
    /** The input array changed during the call. */
    public static final String INPUT_CHANGED = "input changed";

    /** The method returned its input array. */
    public static final String RESULT_IS_INPUT = "result is the input";

    /** Overwriting the input changed the result. */
    public static final String RESULT_FOLLOWS_INPUT = "result changed with the input";

    /** The same array with new values converted unlike a new array. */
    public static final String REUSED_INPUT_DIFFERS = "reused input converted differently";

    /** A later call changed an earlier result. */
    public static final String EARLIER_RESULT_CHANGED = "earlier result changed";

    private static final long SEED = 20261221L;
    private static final int RANDOM_INPUTS = 40;
    private static final double[] SPECIAL_VALUES = {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -0.0, 0.0
    };

    private ParentConversionContract() {}

    /**
     * Breaches of the contract by toParent and fromParent of a space.
     *
     * @param space space with a parent
     * @return one message per breach, each starting with the name of the
     *         check; empty if the space keeps the contract
     */
    public static List<String> violations(ColorSpace space) {
        List<String> violations = new ArrayList<>();

        check(space, true, violations);
        check(space, false, violations);

        return violations;
    }

    /**
     * Inputs of one direction, in the space the method reads.
     *
     * @param space space of the inputs
     * @return new arrays, in a fixed order
     */
    public static List<double[]> inputs(ColorSpace space) {
        List<double[]> inputs = new ArrayList<>();
        int count = space.componentCount();
        Random random = new Random(SEED);

        inputs.add(space.getMidPoint());

        for (int k = 0; k < RANDOM_INPUTS; k++) {
            double[] values = new double[count];

            for (int i = 0; i < count; i++) {
                double min = space.componentMin(i);
                double range = space.componentMax(i) - min;

                values[i] = min - 0.5 * range + random.nextDouble() * 2.0 * range;
            }

            inputs.add(values);
        }

        for (int i = 0; i < count; i++) {
            for (double special : SPECIAL_VALUES) {
                double[] values = space.getMidPoint();
                values[i] = special;
                inputs.add(values);
            }
        }

        return inputs;
    }

    /**
     * Runs every check on one direction.
     *
     * @param space space with a parent
     * @param up true for toParent, false for fromParent
     * @param violations list the breaches are added to
     */
    private static void check(ColorSpace space, boolean up, List<String> violations) {
        ColorSpace inputSpace = up ? space : space.parentSpace();
        String method = space.displayName() + (up ? ".toParent " : ".fromParent ");
        double[] overwrite = inputSpace.getMidPoint();
        List<double[]> results = new ArrayList<>();
        List<double[]> copies = new ArrayList<>();

        for (double[] input : inputs(inputSpace)) {
            double[] before = input.clone();
            String call = method + Arrays.toString(before);
            double[] result = convert(space, up, input);

            if (!sameBits(input, before)) {
                violations.add(INPUT_CHANGED + ": " + call);
            }

            if (result == input) {
                violations.add(RESULT_IS_INPUT + ": " + call);
            }

            double[] copy = result.clone();

            for (int i = 0; i < input.length; i++) {
                input[i] = overwrite[i] + 1.0;
            }

            if (!sameBits(result, copy)) {
                violations.add(RESULT_FOLLOWS_INPUT + ": " + call);
            }

            double[] freshInput = input.clone();
            double[] reused = convert(space, up, input);
            double[] fresh = convert(space, up, freshInput);

            if (!sameValues(reused, fresh)) {
                violations.add(REUSED_INPUT_DIFFERS + ": " + call);
            }

            results.add(result);
            copies.add(copy);
        }

        for (int k = 0; k < results.size(); k++) {
            if (!sameBits(results.get(k), copies.get(k))) {
                violations.add(EARLIER_RESULT_CHANGED + ": " + method + "result " + k);
            }
        }
    }

    /**
     * One step toward the parent or from it.
     *
     * @param space space with a parent
     * @param up true for toParent, false for fromParent
     * @param values input values
     * @return result of the method
     */
    private static double[] convert(ColorSpace space, boolean up, double[] values) {
        return up ? space.toParent(values) : space.fromParent(values);
    }

    /**
     * Whether two arrays hold the same bits, NaN payloads included.
     *
     * @param a first array
     * @param b second array
     * @return true if every element has the same raw bits
     */
    private static boolean sameBits(double[] a, double[] b) {
        if (a.length != b.length) {
            return false;
        }

        for (int i = 0; i < a.length; i++) {
            if (Double.doubleToRawLongBits(a[i]) != Double.doubleToRawLongBits(b[i])) {
                return false;
            }
        }

        return true;
    }

    /**
     * Whether two arrays hold the same values, every NaN counted as equal:
     * two calls may produce NaN with different payloads.
     *
     * @param a first array
     * @param b second array
     * @return true if every element has the same canonical bits
     */
    private static boolean sameValues(double[] a, double[] b) {
        if (a.length != b.length) {
            return false;
        }

        for (int i = 0; i < a.length; i++) {
            if (Double.doubleToLongBits(a[i]) != Double.doubleToLongBits(b[i])) {
                return false;
            }
        }

        return true;
    }
}
