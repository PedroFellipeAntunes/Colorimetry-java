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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every conversion, metadata and scaling method of every registered space,
 * and of every variant with a non-default parent, matches the golden
 * snapshot taken from v3.0.1, bit for bit (see {@link GoldenConversionSnapshot}),
 * except the lines the 3.1.0 entries declare: a CHANGED line replaces the
 * v3.0.1 line of the same key, and an ADDED line covers a key v3.0.1 does
 * not have.
 *
 * On a failure, the message names each operation, source and target that
 * differs; "GoldenConversionSnapshot dump OPERATION SOURCE TARGET" prints the
 * raw results of one line, to compare with the same command on v3.0.1.
 */
class GoldenConversionTests {
    private static Map<String, String> v301;
    private static Map<String, String> changed;
    private static Map<String, String> added;

    @BeforeAll
    static void readSnapshot() throws IOException {
        v301 = GoldenConversionSnapshot.readResource();
        changed = GoldenConversionSnapshot.readChanged();
        added = GoldenConversionSnapshot.readAdded();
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
            String hash = expectedHash(line.getKey());

            if (!line.getValue().equals(hash)) {
                differences.add(line.getKey().replace('\t', ' ') + (hash == null ? " (not in snapshot)" : ""));
            }
        }

        assertTrue(differences.isEmpty(), differences.size() + " lines differ from the snapshot: " + differences);
    }

    @Test
    void snapshotCoversExactlyTheSnapshotSpaces() {
        Set<String> covered = new HashSet<>(v301.keySet());
        covered.addAll(added.keySet());

        assertEquals(covered, GoldenConversionSnapshot.allLines().keySet());
    }

    @Test
    void addedKeysAreNotInTheV301Snapshot() {
        Set<String> both = new HashSet<>(added.keySet());
        both.retainAll(v301.keySet());

        assertTrue(both.isEmpty(), "ADDED keys found in the v3.0.1 snapshot: " + both);
    }

    @Test
    void changedKeysReplaceV301LinesWithAnotherHash() {
        for (Map.Entry<String, String> line : changed.entrySet()) {
            String key = line.getKey().replace('\t', ' ');

            assertTrue(v301.containsKey(line.getKey()), "CHANGED key not in the v3.0.1 snapshot: " + key);
            assertNotEquals(v301.get(line.getKey()), line.getValue(), "CHANGED key with its v3.0.1 hash: " + key);
        }
    }

    // CHANGED first, then the v3.0.1 snapshot, then ADDED; null if none has the key
    private static String expectedHash(String key) {
        if (changed.containsKey(key)) {
            return changed.get(key);
        }

        if (v301.containsKey(key)) {
            return v301.get(key);
        }

        return added.get(key);
    }
}
