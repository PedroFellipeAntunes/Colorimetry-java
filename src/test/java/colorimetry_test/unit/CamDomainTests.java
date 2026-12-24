package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cam.Hct;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * CIECAM02, CAM16 and HCT outside the model's domain: inputs whose achromatic
 * response A or chroma base t is negative give a defined value, not NaN.
 * A &lt; 0 gives J = 0, C = 0, hue 0; t &lt; 0 gives C = 0, hue 0.
 */
class CamDomainTests {
    private static final String REGRESSION_SET = "/cam/domain-regression-145.tsv";

    /**
     * @return lines of the regression set: source, target, raw, model
     * @throws IOException if the resource cannot be read
     */
    private static List<String[]> regressionSet() throws IOException {
        List<String[]> rows = new ArrayList<>();

        try (InputStream in = CamDomainTests.class.getResourceAsStream(REGRESSION_SET)) {
            assertNotNull(in, REGRESSION_SET);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isEmpty()) {
                    rows.add(line.split("\t"));
                }
            }
        }

        return rows;
    }

    /**
     * @param name display name of a registered space
     * @return the space
     */
    private static ColorSpace byName(String name) {
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space.displayName().equals(name)) {
                return space;
            }
        }

        throw new IllegalArgumentException("No registered space named " + name);
    }

    /**
     * @param text values as printed by Arrays.toString
     * @return the values
     */
    private static double[] parse(String text) {
        String[] parts = text.substring(1, text.length() - 1).split(",");
        double[] values = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Double.parseDouble(parts[i].trim());
        }

        return values;
    }

    /**
     * @param values values to check
     * @return true if any value is NaN
     */
    private static boolean hasNaN(double[] values) {
        for (double v : values) {
            if (Double.isNaN(v)) {
                return true;
            }
        }

        return false;
    }

    @Test
    void regressionSetGivesNoNaN() throws IOException {
        List<String[]> rows = regressionSet();

        assertEquals(145, rows.size(), "entries");
        for (String[] row : rows) {
            ColorSpace source = byName(row[0]);
            ColorSpace target = byName(row[1]);
            double[] raw = parse(row[2]);
            String label = row[0] + " -> " + row[1] + " " + row[2];

            assertFalse(hasNaN(ColorConverter.convert(source, target, raw.clone())), "convert " + label);
            assertFalse(hasNaN(ColorConverter.convertRaw(source, target, raw.clone())), "convertRaw " + label);
        }
    }

    // HCT chroma 150 at tones 10 and 30: the color found has negative cone responses
    @Test
    void hctFarOutOfGamutGivesNoNaN() {
        for (double hue = 0.0; hue < 360.0; hue += 30.0) {
            for (double tone : new double[] {10.0, 30.0}) {
                double[] hct = {hue, 150.0, tone};
                double[] again = Hct.INSTANCE.fromParent(Hct.INSTANCE.toParent(hct));

                assertFalse(hasNaN(again), Arrays.toString(hct) + " -> " + Arrays.toString(again));
            }
        }
    }

    // NaN input is not outside the domain: it stays NaN
    @Test
    void nanStaysNaN() {
        double[] nan = {Double.NaN, 0.5, 0.5};

        for (String name : new String[] {"CIECAM02", "CAM16", "HCT"}) {
            ColorSpace space = byName(name);

            assertEquals(true, hasNaN(space.fromParent(nan.clone())), name);
        }
    }
}
