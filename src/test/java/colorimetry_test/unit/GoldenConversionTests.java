package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every conversion, metadata and scaling method of every registered space,
 * and of every variant with a non-default parent, matches the golden
 * snapshot bit for bit (see {@link GoldenConversionSnapshot}), and the
 * snapshot holds no key the code does not produce.
 *
 * On a failure, the message names each operation, source and target that
 * differs; "GoldenConversionSnapshot dump OPERATION SOURCE TARGET" prints the
 * raw results of one line, to compare with the same command on the commit
 * before the change.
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
        expected = GoldenConversionSnapshot.readResource();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("colorimetry_test.utils.TestSpaces#snapshot")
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
