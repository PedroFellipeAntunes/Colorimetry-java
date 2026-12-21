package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every conversion, metadata and scaling method of every registered space,
 * and of every variant with a non-default parent, matches the golden
 * snapshot taken from v3.0.1, bit for bit (see {@link GoldenConversionSnapshot}).
 *
 * On a failure, the message names each operation, source and target that
 * differs; "GoldenConversionSnapshot dump OPERATION SOURCE TARGET" prints the
 * raw results of one line, to compare with the same command on v3.0.1.
 */
class GoldenConversionTests {
    private static Map<String, String> expected;

    @BeforeAll
    static void readSnapshot() throws IOException {
        expected = GoldenConversionSnapshot.readResource();
    }

    /**
     * Supplies every registered space and every variant.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> snapshotSpaces() {
        return GoldenConversionSnapshot.snapshotSpaces().stream().map(space -> Named.of(space.displayName(), space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("snapshotSpaces")
    void conversionsMatchSnapshot(ColorSpace source) {
        Map<String, String> actual = GoldenConversionSnapshot.lines(source, ColorSpaceRegistry.INSTANCE.getEntries());
        List<String> differences = new ArrayList<>();

        for (Map.Entry<String, String> line : actual.entrySet()) {
            String hash = expected.get(line.getKey());

            if (!line.getValue().equals(hash)) {
                differences.add(line.getKey().replace('\t', ' ') + (hash == null ? " (not in snapshot)" : ""));
            }
        }

        assertTrue(differences.isEmpty(), differences.size() + " lines differ from the snapshot: " + differences);
    }

    @Test
    void snapshotCoversExactlyTheSnapshotSpaces() {
        assertEquals(expected.keySet(), GoldenConversionSnapshot.allLines().keySet());
    }
}
