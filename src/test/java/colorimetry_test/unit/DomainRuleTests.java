package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cam.Cam02;
import colorimetry.spaces.cam.Cam02Ucs;
import colorimetry.spaces.cam.Cam16;
import colorimetry.spaces.cam.Cam16Ucs;
import colorimetry.spaces.cam.Hct;
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.perceptual.JzCzHz;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.xyz.XyzD65;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * One rule for non-finite and out-of-domain inputs: a non-finite channel
 * gives NaN in every channel; a negative radial value is |radial| at the
 * opposite hue, its canonical form; lightness below a model's domain gives
 * black; what has no extension gives NaN in every channel, where the space
 * documents it. No conversion throws, and no result mixes finite and
 * non-finite values.
 *
 * Every space is tested on its midpoint with a NaN or infinite channel, and
 * with each channel just below, far below and far above its range. The
 * inputs in src/test/resources/domain/documented-nan.txt give NaN in every
 * channel, from the space (from) or towards it from its parent (to). The
 * list names exactly the files whose Javadoc states a domain with no color.
 */
class DomainRuleTests {
    // Inputs with no color, one per line: space, direction, raw input, source file whose Javadoc states it
    private static final String DOCUMENTED_NAN = "/domain/documented-nan.txt";

    /**
     * Direction "from": the input is raw in the space, and converting it to
     * any other space gives NaN. Direction "to": the input is raw in the
     * space's parent, and converting it to the space gives NaN.
     *
     * @return the documented inputs with no color, each as {space, direction, input, source file}
     */
    private static List<String[]> documentedNaN() {
        try (InputStream in = DomainRuleTests.class.getResourceAsStream(DOCUMENTED_NAN)) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            return Arrays.stream(text.split("\n"))
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .map(line -> line.split("\t"))
                .peek(entry -> {
                    if (entry.length != 4 || !(entry[1].equals("from") || entry[1].equals("to"))) {
                        throw new IllegalStateException("Entry needs space, from or to, input and source file: " + String.join(" | ", entry));
                    }
                })
                .collect(Collectors.toList());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * @param text raw input as listed, comma-separated
     * @return the values
     */
    private static double[] parse(String text) {
        return Arrays.stream(text.split(",")).mapToDouble(v -> Double.parseDouble(v.trim())).toArray();
    }

    /**
     * @param space a space
     * @param input raw input in it
     * @return true if the input is listed as having no color
     */
    private static boolean isDocumentedNaN(ColorSpace space, double[] input) {
        return documentedNaN().stream().anyMatch(entry -> entry[0].equals(space.displayName()) && entry[1].equals("from") && Arrays.equals(parse(entry[2]), input));
    }

    /**
     * @param v values
     * @return true if every value is finite
     */
    private static boolean allFinite(double[] v) {
        return Arrays.stream(v).allMatch(Double::isFinite);
    }

    /**
     * @param v values
     * @return true if every value is NaN
     */
    private static boolean allNaN(double[] v) {
        return Arrays.stream(v).allMatch(Double::isNaN);
    }

    // Midpoint with a NaN or infinite channel 0, and each channel just below, far below and far above its range
    @Test
    void everySpaceGivesAColorOrNaNInEveryChannel() {
        List<String> failures = new ArrayList<>();

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space == XyzD65.INSTANCE) {
                continue;
            }

            List<double[]> inputs = new ArrayList<>();
            List<String> names = new ArrayList<>();
            double[] specials = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

            for (double special : specials) {
                double[] v = space.getMidPoint();
                v[0] = special;
                inputs.add(v);
                names.add("non-finite");
            }

            for (int c = 0; c < space.componentCount(); c++) {
                double range = space.componentMax(c) - space.componentMin(c);
                double[][] moved = {space.getMidPoint(), space.getMidPoint(), space.getMidPoint()};
                moved[0][c] = space.componentMin(c) - 1e-10 * range;
                moved[1][c] = space.componentMin(c) - range;
                moved[2][c] = space.componentMax(c) + range;
                String[] labels = {"min-1e-10@", "min-1r@", "max+1r@"};

                for (int m = 0; m < 3; m++) {
                    inputs.add(moved[m]);
                    names.add(labels[m] + c);
                }
            }

            for (int i = 0; i < inputs.size(); i++) {
                double[] in = inputs.get(i);
                boolean nanExpected = names.get(i).equals("non-finite") || isDocumentedNaN(space, in);

                for (boolean raw : new boolean[] {false, true}) {
                    String label = space.displayName() + " " + names.get(i) + " " + Arrays.toString(in) + (raw ? " convertRaw" : " convert");

                    try {
                        double[] out = raw ? ColorConverter.convertRaw(space, XyzD65.INSTANCE, in) : ColorConverter.convert(space, XyzD65.INSTANCE, in);

                        if (nanExpected ? !allNaN(out) : !allFinite(out)) {
                            failures.add(label + " -> " + Arrays.toString(out));
                        }
                    } catch (RuntimeException e) {
                        failures.add(label + " threw " + e);
                    }
                }
            }
        }

        if (!failures.isEmpty()) {
            fail(failures.size() + " results break the rule, e.g. " + failures.subList(0, Math.min(5, failures.size())));
        }
    }

    @Test
    void documentedInputsGiveNaNInEveryChannel() {
        for (String[] entry : documentedNaN()) {
            ColorSpace space = ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(s -> s.displayName().equals(entry[0])).findFirst().get();
            double[] in = parse(entry[2]);
            ColorSpace source = entry[1].equals("from") ? space : space.parentSpace();
            ColorSpace target = entry[1].equals("from") ? XyzD65.INSTANCE : space;

            assertTrue(allNaN(ColorConverter.convert(source, target, in)), () -> Arrays.toString(entry) + " convert");
            assertTrue(allNaN(ColorConverter.convertRaw(source, target, in)), () -> Arrays.toString(entry) + " convertRaw");
        }
    }

    // The list and the Javadocs agree: the files that state a domain with no color are the files the list names, and each names its spaces
    @Test
    void documentedListMatchesTheJavadocs() throws IOException {
        Set<String> stating;

        try (Stream<Path> files = Files.walk(Paths.get("src/main/java"))) {
            stating = files.filter(f -> f.toString().endsWith(".java"))
                .filter(f -> statesNoColor(read(f)))
                .map(f -> f.toString().replace('\\', '/'))
                .collect(Collectors.toCollection(TreeSet::new));
        }

        Set<String> listed = documentedNaN().stream().map(entry -> entry[3]).collect(Collectors.toCollection(TreeSet::new));

        assertEquals(stating, listed);

        for (String[] entry : documentedNaN()) {
            String javadoc = read(Paths.get(entry[3])).replaceAll("\\s*\\n\\s*\\*\\s*", " ");

            assertTrue(javadoc.contains(entry[0]), () -> entry[3] + " does not name " + entry[0]);
        }
    }

    /**
     * @param source text of a source file
     * @return true if a "Domain of the inverse" paragraph says some input gives NaN in every channel
     */
    private static boolean statesNoColor(String source) {
        int at = source.indexOf("Domain of the inverse");

        return at >= 0 && source.substring(at, Math.min(source.length(), at + 600)).replaceAll("\\s*\\n\\s*\\*\\s*", " ").contains("NaN in every channel");
    }

    /**
     * @param file a source file
     * @return its text
     */
    private static String read(Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // A negative chroma reaching a UCS from its model takes the canonical form, as going up does
    @Test
    void negativeChromaFromTheModelEqualsTheOppositeHue() {
        ColorSpace[][] pairs = {{Cam16.INSTANCE, Cam16Ucs.INSTANCE}, {Cam02.INSTANCE, Cam02Ucs.INSTANCE}};

        for (ColorSpace[] pair : pairs) {
            double[] negative = ColorConverter.convert(pair[0], pair[1], new double[] {50.0, -60.0, 180.0});
            double[] opposite = ColorConverter.convert(pair[0], pair[1], new double[] {50.0, 60.0, 0.0});

            assertTrue(allFinite(negative), () -> Arrays.toString(negative));
            assertArrayEquals(opposite, negative, 0.0, pair[1].displayName());
        }
    }

    // J' = -1e-10 is black with rounding noise; it threw before
    @Test
    void ucsLightnessJustBelowZeroIsBlack() {
        for (ColorSpace ucs : new ColorSpace[] {Cam16Ucs.INSTANCE, Cam02Ucs.INSTANCE}) {
            double[] in = {-1e-10, 0.0, 0.0};

            assertArrayEquals(new double[] {0.0, 0.0, 0.0}, ColorConverter.convert(ucs, XyzD65.INSTANCE, in), 0.0, ucs.displayName());
            assertArrayEquals(new double[] {0.0, 0.0, 0.0}, ColorConverter.convertRaw(ucs, XyzD65.INSTANCE, in), 0.0, ucs.displayName());
        }
    }

    // HCT with tone above 100 and negative chroma gave non-finite values; now |chroma| at the opposite hue
    @Test
    void hctNegativeChromaAboveWhiteIsFinite() {
        double[] out = ColorConverter.convertRaw(Hct.INSTANCE, XyzD65.INSTANCE, new double[] {450.0, -30.0, 125.0});
        double[] opposite = ColorConverter.convertRaw(Hct.INSTANCE, XyzD65.INSTANCE, new double[] {270.0, 30.0, 125.0});

        assertTrue(allFinite(out), () -> Arrays.toString(out));
        assertArrayEquals(opposite, out, 0.0);
    }

    // Their math already read a negative chroma as the opposite hue: a = C cos h, b = C sin h
    @Test
    void polarSpacesWithNegativeChromaKeepTheirMath() {
        ColorSpace[] spaces = {CieLch.INSTANCE, Oklch.INSTANCE, JzCzHz.INSTANCE};

        for (ColorSpace space : spaces) {
            double lightness = space.getMidPoint()[0];
            double chroma = space.componentMax(1) / 2.0;

            for (int h = 0; h < 360; h += 15) {
                double[] out = space.toParent(new double[] {lightness, -chroma, h});
                double a = -chroma * Math.cos(Math.toRadians(h));
                double b = -chroma * Math.sin(Math.toRadians(h));

                assertEquals(lightness, out[0], 0.0, space.displayName());
                assertEquals(a, out[1], 1e-14 * chroma, () -> space.displayName() + " h " + Arrays.toString(out));
                assertEquals(b, out[2], 1e-14 * chroma, () -> space.displayName() + " h " + Arrays.toString(out));
            }
        }
    }
}
