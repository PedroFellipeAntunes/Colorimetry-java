package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * How {@link GoldenConversionSnapshot} encodes a line: the SHA-256 of the
 * results of one operation, every value as its bits (NaN in canonical form)
 * and every exception as its class and message, and the metadata of a
 * space as text, one entry per line.
 */
final class GoldenSnapshotEncoding {
    private GoldenSnapshotEncoding() {
    }

    static void entry(StringBuilder text, String label, Supplier<Object> value, boolean readable) {
        text.append(label).append('=');

        try {
            text.append(format(value.get(), readable));
        } catch (RuntimeException e) {
            text.append("! ").append(e.getClass().getName()).append(": ").append(e.getMessage());
        }

        text.append('\n');
    }

    static String format(Object value, boolean readable) {
        if (value == null) {
            return "null";
        }

        if (value instanceof Double) {
            double number = (Double) value;
            String bits = Long.toHexString(Double.doubleToLongBits(number));
            return readable ? bits + " (" + number + ")" : bits;
        }

        if (value instanceof double[]) {
            StringBuilder text = new StringBuilder("[");

            for (double number : (double[]) value) {
                text.append(format(number, readable)).append(' ');
            }

            return text.toString().trim() + "]";
        }

        if (value instanceof int[]) {
            return Arrays.toString((int[]) value);
        }

        if (value instanceof Class) {
            return ((Class<?>) value).getName();
        }

        if (value instanceof ColorSpace) {
            return ((ColorSpace) value).displayName();
        }

        return value.toString();
    }

    static String hash(List<double[]> inputs, Function<double[], double[]> step) {
        MessageDigest digest = sha256();

        for (double[] input : inputs) {
            try {
                double[] result = step.apply(input.clone());
                digest.update((byte) 'v');

                for (double value : result) {
                    digest.update(longBytes(Double.doubleToLongBits(value)));
                }
            } catch (RuntimeException e) {
                digest.update((byte) 'e');
                digest.update((e.getClass().getName() + ": " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
            }

            digest.update((byte) ';');
        }

        return hex(digest.digest());
    }

    static String hex(byte[] bytes) {
        StringBuilder hex = new StringBuilder();

        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }

        return hex.toString();
    }

    static String hashText(String text) {
        return hex(sha256().digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    static byte[] longBytes(long bits) {
        byte[] bytes = new byte[8];

        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) (bits >>> (56 - 8 * i));
        }

        return bytes;
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
