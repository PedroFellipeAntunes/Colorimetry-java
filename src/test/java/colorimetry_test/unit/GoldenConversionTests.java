package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry_test.utils.GoldenConversionSnapshot;
import colorimetry_test.utils.TestSpaces;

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
 * with the entries of each later release applied in order: a CHANGED line
 * replaces the line of the same key, an ADDED line covers a key the state
 * before that release does not have, and a REMOVED key leaves it.
 *
 * On a failure, the message names each operation, source and target that
 * differs; "GoldenConversionSnapshot dump OPERATION SOURCE TARGET" prints the
 * raw results of one line, to compare with the same command on v3.0.1.
 *
 * The samples are black, white, grays, the sRGB primaries and secondaries,
 * a grid over each channel's range including values just outside it,
 * interior points, and NaN and infinity in each channel. The operations are
 * convert and convertRaw to every other registered space (for a variant,
 * only to and from the registered spaces of its accepted parent type), the
 * space's own toParent and fromParent, normalize, denormalize and
 * formatRaw, and the public metadata. Exceptions are compared by class and
 * message.
 */
class GoldenConversionTests {
    private static Map<String, String> expected;

    @BeforeAll
    static void readSnapshot() throws IOException {
        expected = GoldenConversionSnapshot.expectedBefore(null);
    }

    /**
     * Supplies every registered space and every variant.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> snapshotSpaces() {
        return TestSpaces.snapshot();
    }

    /**
     * Supplies the releases with an entries file.
     *
     * @return releases in the order they apply
     */
    static Stream<String> entryReleases() {
        return GoldenConversionSnapshot.ENTRY_RELEASES.stream();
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("entryReleases")
    void addedKeysAreNotInTheStateBefore(String release) throws IOException {
        Set<String> both = new HashSet<>(GoldenConversionSnapshot.readAdded(release).keySet());
        both.retainAll(GoldenConversionSnapshot.expectedBefore(release).keySet());

        assertTrue(both.isEmpty(), "ADDED keys of " + release + " found in the state before it: " + both);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entryReleases")
    void changedKeysReplaceLinesWithAnotherHash(String release) throws IOException {
        Map<String, String> before = GoldenConversionSnapshot.expectedBefore(release);

        for (Map.Entry<String, String> line : GoldenConversionSnapshot.readChanged(release).entrySet()) {
            String key = line.getKey().replace('\t', ' ');

            assertTrue(before.containsKey(line.getKey()), "CHANGED key of " + release + " not in the state before it: " + key);
            assertNotEquals(before.get(line.getKey()), line.getValue(), "CHANGED key of " + release + " with its previous hash: " + key);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entryReleases")
    void removedKeysAreInTheStateBefore(String release) throws IOException {
        Map<String, String> before = GoldenConversionSnapshot.expectedBefore(release);

        for (String key : GoldenConversionSnapshot.readRemoved(release).keySet()) {
            assertTrue(before.containsKey(key), "REMOVED key of " + release + " not in the state before it: " + key.replace('\t', ' '));
        }
    }
}
