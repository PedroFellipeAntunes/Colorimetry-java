package colorimetry;

import java.util.Objects;

/**
 * The argument checks for programming errors, shared by the whole library
 * so each kind of error has one message. They hold in every validation
 * mode: a null argument, a channel index out of range, or an array of the
 * wrong length is a mistake in the calling code, not a color to validate.
 */
public final class Preconditions {
    private Preconditions() {
    }

    /**
     * @param <T> type of the argument
     * @param value argument
     * @param name parameter name, for the message
     * @return value, unchanged
     * @throws IllegalArgumentException if value is null
     */
    public static <T> T requireNonNull(T value, String name) {
        if (value == null) {
            throw nullFailure(name);
        }

        return value;
    }

    /**
     * @param index channel index
     * @param count number of channels
     * @return index, unchanged
     * @throws IndexOutOfBoundsException naming the index and the count, if
     *         index is negative or not below count
     */
    public static int checkIndex(int index, int count) {
        return Objects.checkIndex(index, count);
    }

    /**
     * @param values array argument
     * @param expected number of values it must hold
     * @param name parameter name, for the message
     * @return values, unchanged
     * @throws IllegalArgumentException if values is null, or naming the
     *         expected and given lengths if they differ
     */
    public static double[] requireLength(double[] values, int expected, String name) {
        requireNonNull(values, name);

        if (values.length != expected) {
            throw lengthFailure(name, values.length, expected);
        }

        return values;
    }

    /**
     * @param a first array argument
     * @param nameA its parameter name
     * @param b second array argument
     * @param nameB its parameter name
     * @throws IllegalArgumentException if either is null, or naming both
     *         lengths if they differ
     */
    public static void requireSameLength(double[] a, String nameA, double[] b, String nameB) {
        requireNonNull(a, nameA);
        requireNonNull(b, nameB);

        if (a.length != b.length) {
            throw sameLengthFailure(nameA, a.length, nameB, b.length);
        }
    }

    // The messages are built out of line, so the checks stay small enough for the JIT to inline into hot callers

    /**
     * @param name parameter name
     * @return the error for a null argument
     */
    private static IllegalArgumentException nullFailure(String name) {
        return new IllegalArgumentException(name + " must not be null");
    }

    /**
     * @param name parameter name
     * @param given number of values given
     * @param expected number of values expected
     * @return the error for an array of the wrong length
     */
    private static IllegalArgumentException lengthFailure(String name, int given, int expected) {
        return new IllegalArgumentException(name + " has " + given + " values, expected " + expected);
    }

    /**
     * @param nameA first parameter name
     * @param lengthA its number of values
     * @param nameB second parameter name
     * @param lengthB its number of values
     * @return the error for two arrays of different lengths
     */
    private static IllegalArgumentException sameLengthFailure(String nameA, int lengthA, String nameB, int lengthB) {
        return new IllegalArgumentException(nameA + " has " + lengthA + " values and " + nameB + " has " + lengthB);
    }
}
