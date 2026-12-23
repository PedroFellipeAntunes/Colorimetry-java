package colorimetry_test.utils;

import colorimetry.*;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.registry.GrayscaleRegistry;
import colorimetry.registry.MetricRegistry;
import colorimetry.spaces.rgb.Bt709;

import colorimetry.value.ColorValue;
import colorimetry.bridge.ColorAwt;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Name matching, pixel conversion, value checks and reporting utilities
 * for color tests.
 */
public final class ColorTestUtil {
    private static final int ERROR_PIXEL = 0xFFFF00FF;

    private ColorTestUtil() {}

    // ===== VALUE CHECKS =====

    /**
     * Tests whether every value is finite (neither NaN nor infinite).
     *
     * @param values values to test
     * @return true if all values are finite
     */
    public static boolean allFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }

    // ===== NAME MATCHING =====

    /**
     * Normalizes a name for fuzzy matching: lowercase, strip all non-alphanumeric.
     *
     * @param name raw display name
     * @return normalized lowercase alphanumeric string
     */
    public static String normalizeName(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    /**
     * Sanitizes a display name for use as a filename.
     *
     * @param name display name
     * @return sanitized filename-safe string
     */
    public static String sanitizeName(String name) {
        return name.replace(" ", "_").replace("(", "").replace(")", "").replace("*", "");
    }

    /**
     * Returns a comparator that ranks matches by relevance to a normalized key.
     * Exact matches first, then "starts with", then "contains". Within each
     * group, shorter names rank higher.
     *
     * @param key normalized search key
     * @return comparator for sorting matches by relevance
     */
    private static Comparator<String> matchRelevance(String key) {
        return (a, b) -> {
            boolean exactA = a.equals(key);
            boolean exactB = b.equals(key);

            if (exactA != exactB) {
                return exactA ? -1 : 1;
            }

            boolean startsA = a.startsWith(key);
            boolean startsB = b.startsWith(key);

            if (startsA != startsB) {
                return startsA ? -1 : 1;
            }

            return Integer.compare(a.length(), b.length());
        };
    }

    /**
     * Filters registered color spaces whose normalized display name contains
     * the normalized input, sorted by relevance.
     *
     * @param input user filter string
     * @return matching color spaces sorted by relevance, or all if input is empty
     */
    public static List<ColorSpace> filterSpaces(String input) {
        List<ColorSpace> spaces = ColorSpaceRegistry.INSTANCE.getEntries();

        if (input == null || input.isEmpty()) {
            return spaces;
        }

        String key = normalizeName(input);
        Comparator<String> relevance = matchRelevance(key);

        return spaces.stream()
            .filter(s -> normalizeName(s.displayName()).contains(key))
            .sorted((a, b) -> relevance.compare(normalizeName(a.displayName()), normalizeName(b.displayName())))
            .collect(Collectors.toList());
    }

    /**
     * Resolves a space name to the best matching registered space.
     * Prints an error and returns null if no match is found.
     *
     * @param name space name to resolve
     * @return the best matching ColorSpace, or null
     */
    public static ColorSpace resolveSpace(String name) {
        List<ColorSpace> matches = filterSpaces(name);

        if (matches.isEmpty()) {
            System.err.println("No color space found matching: " + name);

            return null;
        }

        return matches.get(0);
    }

    /**
     * Filters registered grayscale methods whose normalized display name
     * contains the normalized input, sorted by relevance.
     *
     * @param input user filter string
     * @return matching methods sorted by relevance, or all if input is empty
     */
    public static List<Grayscale> filterMethods(String input) {
        List<Grayscale> methods = GrayscaleRegistry.INSTANCE.getEntries();

        if (input == null || input.isEmpty()) {
            return methods;
        }

        String key = normalizeName(input);
        Comparator<String> relevance = matchRelevance(key);

        return methods.stream()
            .filter(m -> normalizeName(m.displayName()).contains(key))
            .sorted((a, b) -> relevance.compare(normalizeName(a.displayName()), normalizeName(b.displayName())))
            .collect(Collectors.toList());
    }

    /**
     * Filters registered distance metrics whose normalized display name
     * contains the normalized input, sorted by relevance.
     *
     * @param input user filter string
     * @return matching metrics sorted by relevance, or all if input is empty
     */
    public static List<DistanceMetric> filterMetrics(String input) {
        List<DistanceMetric> metrics = MetricRegistry.INSTANCE.getEntries();

        if (input == null || input.isEmpty()) {
            return metrics;
        }

        String key = normalizeName(input);
        Comparator<String> relevance = matchRelevance(key);

        return metrics.stream()
            .filter(m -> normalizeName(m.displayName()).contains(key))
            .sorted((a, b) -> relevance.compare(normalizeName(a.displayName()), normalizeName(b.displayName())))
            .collect(Collectors.toList());
    }

    // ===== SAFE PIXEL CONVERSION =====

    /**
     * Converts a ColorValue to an ARGB pixel via ColorAwt.toAWT.
     * Returns magenta on error and logs the failure.
     *
     * @param color source color
     * @param log error log
     * @param context description of the pixel
     * @return ARGB packed int
     */
    public static int toPixel(ColorValue color, ErrorLog log, String context) {
        try {
            return ColorAwt.toAWT(color).getRGB();
        } catch (Exception e) {
            log.log(context, e);

            return ERROR_PIXEL;
        }
    }

    /**
     * Applies a grayscale method to a ColorValue and returns the ARGB pixel.
     * Returns magenta on error and logs the failure.
     *
     * @param source color to convert
     * @param method grayscale conversion strategy
     * @param log error log
     * @param context description of the pixel
     * @return ARGB packed int
     */
    public static int toGrayscalePixel(ColorValue source, Grayscale method, ErrorLog log, String context) {
        try {
            ColorValue gray = source.toGrayscale(method);

            return ColorAwt.toAWT(gray).getRGB();
        } catch (Exception e) {
            log.log(context, e);

            return ERROR_PIXEL;
        }
    }

    /**
     * Converts an ARGB packed int to a ColorValue in sRGB.
     *
     * @param argb ARGB packed int
     * @return ColorValue in sRGB
     */
    public static ColorValue pixelToColor(int argb) {
        int red = (argb >> 16) & 0xFF;
        int green = (argb >> 8) & 0xFF;
        int blue = argb & 0xFF;

        return ColorValue.of(Bt709.INSTANCE.gamma(), red, green, blue);
    }

    // ===== REPORTING =====

    /**
     * Prints a summary line for a generated file.
     *
     * @param fileName name of the output file
     * @param elapsedMs generation time in milliseconds
     * @param log error log from the generation
     */
    public static void printResult(String fileName, long elapsedMs, ErrorLog log) {
        System.out.println(fileName + " (" + elapsedMs + "ms)" + (log.count() > 0 ? " ERRORS: " + log.count() : " OK"));
        log.print();
    }
}
